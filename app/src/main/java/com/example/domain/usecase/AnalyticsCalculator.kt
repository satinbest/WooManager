package com.example.domain.usecase

import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.domain.model.*
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Computes real financial analytics from actual WooCommerce orders using the store's timezone.
 * Clearly separates gross sales, net sales, tax, shipping, discount, and refunds.
 */
object AnalyticsCalculator {
    private val validSaleStatuses = setOf("processing", "completed", "on-hold")

    fun parseOrderDate(isoString: String, zoneId: ZoneId): LocalDate? {
        if (isoString.isBlank()) return null
        return runCatching {
            when {
                isoString.endsWith("Z") || isoString.contains("+") ->
                    Instant.parse(isoString).atZone(zoneId).toLocalDate()
                isoString.contains("T") ->
                    LocalDateTime.parse(isoString.take(19)).toLocalDate()
                else -> LocalDate.parse(isoString.take(10))
            }
        }.getOrNull()
    }

    fun dateRangeBounds(
        filter: DateRangeFilter,
        today: LocalDate,
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null,
    ): Pair<LocalDate, LocalDate> = when (filter) {
        DateRangeFilter.TODAY -> today to today
        DateRangeFilter.YESTERDAY -> today.minusDays(1) to today.minusDays(1)
        DateRangeFilter.LAST_7_DAYS -> today.minusDays(6) to today
        DateRangeFilter.LAST_30_DAYS -> today.minusDays(29) to today
        DateRangeFilter.THIS_MONTH -> today.withDayOfMonth(1) to today
        DateRangeFilter.THIS_YEAR -> today.withDayOfYear(1) to today
        DateRangeFilter.CUSTOM -> {
            val start = customStart ?: today.minusDays(6)
            val end = customEnd ?: today
            if (start.isAfter(end)) end to start else start to end
        }
    }

    fun computeDashboard(
        orders: List<Order>,
        productsCount: Int,
        outOfStockCount: Int,
        lowStockCount: Int,
        customersCount: Int,
        filter: DateRangeFilter,
        zoneId: ZoneId,
        calendarType: CalendarType,
        language: AppLanguage,
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null,
        nowDate: LocalDate = LocalDate.now(zoneId),
        fromCache: Boolean = false,
        lastUpdatedAt: Long = System.currentTimeMillis(),
        isOrdersPartial: Boolean = false,
        isProductsPartial: Boolean = false,
        ordersFetchedCount: Int = orders.size,
        ordersExpectedCount: Int = 0,
        productsFetchedCount: Int = productsCount,
        productsExpectedCount: Int = 0,
        partialReasonFa: String = "",
        partialReasonEn: String = "",
    ): DashboardMetrics {
        val (rangeStart, rangeEnd) = dateRangeBounds(filter, nowDate, customStart, customEnd)
        val rangeDays = (java.time.temporal.ChronoUnit.DAYS.between(rangeStart, rangeEnd) + 1).coerceAtLeast(1)
        val prevEnd = rangeStart.minusDays(1)
        val prevStart = prevEnd.minusDays(rangeDays - 1)

        val today = nowDate
        val yesterday = nowDate.minusDays(1)
        val weekStart = nowDate.minusDays(6)
        val monthStart = nowDate.withDayOfMonth(1)

        var todaySales = BigDecimal.ZERO
        var yesterdaySales = BigDecimal.ZERO
        var weekSales = BigDecimal.ZERO
        var monthSales = BigDecimal.ZERO

        var grossSales = BigDecimal.ZERO
        var netSales = BigDecimal.ZERO
        var taxTotal = BigDecimal.ZERO
        var shippingTotal = BigDecimal.ZERO
        var discountTotal = BigDecimal.ZERO
        var refundsTotal = BigDecimal.ZERO
        var prevNetSales = BigDecimal.ZERO

        var pendingCount = 0
        var processingCount = 0
        var onHoldCount = 0
        var completedCount = 0
        var cancelledCount = 0
        var refundedCount = 0
        var failedCount = 0
        var periodOrdersCount = 0
        val statusCountsMap = linkedMapOf<String, Int>()

        val dailyBuckets = linkedMapOf<LocalDate, Triple<BigDecimal, BigDecimal, Int>>()
        if (rangeDays <= 31) {
            var cursor = rangeStart
            while (!cursor.isAfter(rangeEnd)) {
                dailyBuckets[cursor] = Triple(BigDecimal.ZERO, BigDecimal.ZERO, 0)
                cursor = cursor.plusDays(1)
            }
        }

        val topProductsMap = mutableMapOf<Long, TopSellerItem>()

        for (order in orders) {
            val date = parseOrderDate(order.dateCreated, zoneId) ?: continue
            val isSale = order.status.lowercase() in validSaleStatuses
            val orderNet = (order.total - order.totalTax - order.shippingTotal - order.totalRefunded)
                .coerceAtLeast(BigDecimal.ZERO)

            if (isSale) {
                if (date == today) todaySales += order.total
                if (date == yesterday) yesterdaySales += order.total
                if (!date.isBefore(weekStart) && !date.isAfter(today)) weekSales += order.total
                if (!date.isBefore(monthStart) && !date.isAfter(today)) monthSales += order.total
                if (!date.isBefore(prevStart) && !date.isAfter(prevEnd)) prevNetSales += orderNet
            }

            if (!date.isBefore(rangeStart) && !date.isAfter(rangeEnd)) {
                periodOrdersCount++
                val normalizedStatus = OrderStatusHelper.normalizeSlug(order.status)
                statusCountsMap[normalizedStatus] = (statusCountsMap[normalizedStatus] ?: 0) + 1
                when (normalizedStatus) {
                    "pending" -> pendingCount++
                    "processing" -> processingCount++
                    "on-hold" -> onHoldCount++
                    "completed" -> completedCount++
                    "cancelled" -> cancelledCount++
                    "refunded" -> refundedCount++
                    "failed" -> failedCount++
                }
                refundsTotal += order.totalRefunded
                if (isSale) {
                    grossSales += order.total
                    netSales += orderNet
                    taxTotal += order.totalTax
                    shippingTotal += order.shippingTotal
                    discountTotal += order.discountTotal

                    val existing = dailyBuckets[date] ?: Triple(BigDecimal.ZERO, BigDecimal.ZERO, 0)
                    dailyBuckets[date] = Triple(
                        existing.first + order.total,
                        existing.second + orderNet,
                        existing.third + 1,
                    )

                    for (line in order.lineItems) {
                        val key = if (line.productId > 0) line.productId else line.name.hashCode().toLong()
                        val prev = topProductsMap[key]
                        if (prev == null) {
                            topProductsMap[key] = TopSellerItem(
                                productId = line.productId,
                                name = line.name,
                                quantity = line.quantity,
                                total = line.total,
                            )
                        } else {
                            topProductsMap[key] = prev.copy(
                                quantity = prev.quantity + line.quantity,
                                total = prev.total + line.total,
                            )
                        }
                    }
                }
            }
        }

        val validCount = processingCount + completedCount + onHoldCount
        val aov = if (validCount > 0) {
            grossSales.divide(BigDecimal.valueOf(validCount.toLong()), 2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }

        val series = dailyBuckets.entries.sortedBy { it.key }.map { (date, values) ->
            SalesBucket(
                label = JalaliCalendar.formatShort(date, calendarType, language),
                grossSales = values.first,
                netSales = values.second,
                ordersCount = values.third,
            )
        }

        return DashboardMetrics(
            grossSales = grossSales,
            netSales = netSales,
            taxTotal = taxTotal,
            shippingTotal = shippingTotal,
            discountTotal = discountTotal,
            refundsTotal = refundsTotal,
            previousPeriodNetSales = prevNetSales,
            todaySales = todaySales,
            yesterdaySales = yesterdaySales,
            weekSales = weekSales,
            monthSales = monthSales,
            ordersCount = periodOrdersCount,
            pendingCount = pendingCount,
            processingCount = processingCount,
            onHoldCount = onHoldCount,
            completedCount = completedCount,
            cancelledCount = cancelledCount,
            refundedCount = refundedCount,
            failedCount = failedCount,
            statusCounts = statusCountsMap,
            averageOrderValue = aov,
            productsCount = productsCount,
            outOfStockCount = outOfStockCount,
            lowStockCount = lowStockCount,
            customersCount = customersCount,
            salesSeries = series,
            topProducts = topProductsMap.values.sortedByDescending { it.quantity }.take(5),
            latestOrders = orders.take(6),
            lastUpdatedAt = lastUpdatedAt,
            fromCache = fromCache,
            isOrdersPartial = isOrdersPartial,
            isProductsPartial = isProductsPartial,
            ordersFetchedCount = ordersFetchedCount,
            ordersExpectedCount = ordersExpectedCount,
            productsFetchedCount = productsFetchedCount,
            productsExpectedCount = productsExpectedCount,
            partialReasonFa = partialReasonFa,
            partialReasonEn = partialReasonEn,
        )
    }

    fun buildOrdersCsv(orders: List<Order>): String {
        val sb = StringBuilder()
        sb.appendLine("OrderNumber,Status,Date,Customer,Email,Phone,Total,Tax,Shipping,Discount,Refunded,Currency,PaymentMethod")
        for (o in orders) {
            fun esc(v: String) = "\"${v.replace("\"", "\"\"")}\""
            sb.appendLine(
                listOf(
                    esc(o.number),
                    esc(o.status),
                    esc(o.dateCreated),
                    esc(o.customerDisplayName),
                    esc(o.billing.email),
                    esc(o.billing.phone),
                    o.total.toPlainString(),
                    o.totalTax.toPlainString(),
                    o.shippingTotal.toPlainString(),
                    o.discountTotal.toPlainString(),
                    o.totalRefunded.toPlainString(),
                    esc(o.currency),
                    esc(o.paymentMethodTitle),
                ).joinToString(",")
            )
        }
        return sb.toString()
    }
}
