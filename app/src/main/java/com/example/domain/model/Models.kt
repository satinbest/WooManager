package com.example.domain.model

import java.math.BigDecimal

enum class ApiPermission {
    READ_ONLY,
    READ_WRITE,
}

data class StoreConnection(
    val id: String,
    val name: String,
    val baseUrl: String,
    val consumerKey: String,
    val consumerSecret: String,
    val wpUsername: String = "",
    val wpAppPassword: String = "",
    val permission: ApiPermission = ApiPermission.READ_WRITE,
    val currencyCode: String = "IRR",
    val timezone: String = "UTC",
    val wcVersion: String = "",
    val lastSyncTimestamp: Long = 0L,
    val faviconUrl: String = "",
) {
    val canWrite: Boolean get() = permission == ApiPermission.READ_WRITE
    val canUploadWpMedia: Boolean get() = wpUsername.isNotBlank() && wpAppPassword.isNotBlank()
}

data class Address(
    val firstName: String = "",
    val lastName: String = "",
    val company: String = "",
    val address1: String = "",
    val address2: String = "",
    val city: String = "",
    val state: String = "",
    val postcode: String = "",
    val country: String = "",
    val email: String = "",
    val phone: String = "",
) {
    val fullName: String get() = "$firstName $lastName".trim()
    val formattedAddress: String get() = formatLocalized(isFa = true)

    fun formatLocalized(isFa: Boolean): String {
        val resolvedState = com.example.core.localization.IranLocationFormatter.formatState(state, isFa)
        val resolvedCity = com.example.core.localization.IranLocationFormatter.formatCity(city, isFa)
        val resolvedCountry = com.example.core.localization.IranLocationFormatter.formatCountry(country, isFa)
        val parts = mutableListOf<String>()
        if (address1.isNotBlank()) parts.add(address1.trim())
        if (address2.isNotBlank()) parts.add(address2.trim())
        if (resolvedState.isNotBlank() && resolvedState !in parts) parts.add(resolvedState)
        if (resolvedCity.isNotBlank() && resolvedCity != resolvedState && resolvedCity !in parts) {
            parts.add(resolvedCity)
        }
        if (postcode.isNotBlank()) parts.add(postcode.trim())
        if (resolvedCountry.isNotBlank()) parts.add(resolvedCountry)
        val sep = if (isFa) "، " else ", "
        return parts.joinToString(sep)
    }
}

data class OrderLineItem(
    val id: Long = 0,
    val name: String,
    val productId: Long,
    val variationId: Long = 0,
    val quantity: Int,
    val subtotal: BigDecimal = BigDecimal.ZERO,
    val total: BigDecimal = BigDecimal.ZERO,
    val sku: String = "",
    val price: BigDecimal = BigDecimal.ZERO,
    val imageUrl: String = "",
)

data class OrderRefundSummary(
    val id: Long,
    val reason: String,
    val total: BigDecimal,
)

data class OrderNote(
    val id: Long,
    val author: String,
    val note: String,
    val dateCreated: String,
    val customerNote: Boolean,
)

data class Order(
    val id: Long,
    val number: String,
    val status: String,
    val currency: String,
    val dateCreated: String,
    val dateModified: String,
    val total: BigDecimal,
    val subtotal: BigDecimal,
    val discountTotal: BigDecimal,
    val shippingTotal: BigDecimal,
    val totalTax: BigDecimal,
    val customerId: Long,
    val billing: Address,
    val shipping: Address,
    val paymentMethod: String,
    val paymentMethodTitle: String,
    val shippingMethodTitle: String,
    val customerNote: String,
    val lineItems: List<OrderLineItem>,
    val refunds: List<OrderRefundSummary>,
    val totalRefunded: BigDecimal,
    val trackingCode: String = "",
    val trackingMetaId: Long? = null,
) {
    val isGuest: Boolean get() = customerId == 0L
    val customerDisplayName: String
        get() = billing.fullName.ifBlank { shipping.fullName }.ifBlank { billing.email }.ifBlank { "مهمان" }
}

data class ProductImage(
    val id: Long = 0,
    val src: String = "",
    val name: String = "",
    val alt: String = "",
)

data class ProductCategory(
    val id: Long,
    val name: String,
    val slug: String = "",
    val parent: Long = 0,
    val count: Int = 0,
    val description: String = "",
)

data class ProductTag(
    val id: Long,
    val name: String,
    val slug: String = "",
    val count: Int = 0,
)

data class ProductAttribute(
    val id: Long,
    val name: String,
    val options: List<String> = emptyList(),
    val visible: Boolean = true,
    val variation: Boolean = false,
)

data class ProductVariation(
    val id: Long,
    val sku: String,
    val price: String,
    val regularPrice: String,
    val salePrice: String,
    val manageStock: Boolean,
    val stockQuantity: Int?,
    val stockStatus: String,
    val imageUrl: String,
    val attributesSummary: String,
)

data class Product(
    val id: Long,
    val name: String,
    val slug: String = "",
    val type: String = "simple", // simple, variable, grouped, external
    val status: String = "publish", // publish, draft, pending, private
    val sku: String = "",
    val price: String = "",
    val regularPrice: String = "",
    val salePrice: String = "",
    val dateOnSaleFrom: String? = null,
    val dateOnSaleTo: String? = null,
    val description: String = "",
    val shortDescription: String = "",
    val manageStock: Boolean = false,
    val stockQuantity: Int? = null,
    val stockStatus: String = "instock", // instock, outofstock, onbackorder
    val backorders: String = "no", // no, notify, yes
    val weight: String = "",
    val length: String = "",
    val width: String = "",
    val height: String = "",
    val virtual: Boolean = false,
    val downloadable: Boolean = false,
    val externalUrl: String = "",
    val buttonText: String = "",
    val totalSales: Int = 0,
    val averageRating: String = "0",
    val ratingCount: Int = 0,
    val images: List<ProductImage> = emptyList(),
    val categories: List<ProductCategory> = emptyList(),
    val tags: List<ProductTag> = emptyList(),
    val attributes: List<ProductAttribute> = emptyList(),
    val variations: List<Long> = emptyList(),
    val upsellIds: List<Long> = emptyList(),
    val crossSellIds: List<Long> = emptyList(),
    val dateModified: String = "",
) {
    val primaryImageUrl: String get() = images.firstOrNull()?.src.orEmpty()
}

data class Customer(
    val id: Long,
    val email: String,
    val firstName: String,
    val lastName: String,
    val username: String,
    val billing: Address,
    val shipping: Address,
    val ordersCount: Int,
    val totalSpent: BigDecimal,
    val dateCreated: String,
    val avatarUrl: String = "",
) {
    val fullName: String get() = "$firstName $lastName".trim().ifBlank { username.ifBlank { email } }
}

data class Coupon(
    val id: Long,
    val code: String,
    val amount: String,
    val discountType: String, // percent, fixed_cart, fixed_product
    val description: String,
    val dateExpires: String?,
    val usageCount: Int,
    val usageLimit: Int?,
    val usageLimitPerUser: Int?,
    val minimumAmount: String,
    val maximumAmount: String,
    val productIds: List<Long>,
    val categoryIds: List<Long>,
    val freeShipping: Boolean,
    val individualUse: Boolean,
)

data class ProductReview(
    val id: Long,
    val productId: Long,
    val productName: String,
    val reviewer: String,
    val reviewerEmail: String,
    val review: String,
    val rating: Int,
    val status: String, // approved, hold, spam, trash
    val dateCreated: String,
)

data class ShippingClass(
    val id: Long,
    val name: String,
    val slug: String,
    val description: String,
    val count: Int,
)

data class StoreSystemInfo(
    val wcVersion: String,
    val wpVersion: String,
    val phpVersion: String,
    val serverSoftware: String,
    val memoryLimit: String,
    val httpsEnabled: Boolean,
    val timezone: String,
    val currencyCode: String,
)

enum class DateRangeFilter(val labelFa: String, val labelEn: String) {
    TODAY("امروز", "Today"),
    YESTERDAY("دیروز", "Yesterday"),
    LAST_7_DAYS("۷ روز گذشته", "Last 7 Days"),
    LAST_30_DAYS("۳۰ روز گذشته", "Last 30 Days"),
    THIS_MONTH("ماه جاری", "This Month"),
    THIS_YEAR("سال جاری", "This Year"),
    CUSTOM("بازه سفارشی", "Custom"),
}

data class SalesBucket(
    val label: String,
    val grossSales: BigDecimal,
    val netSales: BigDecimal,
    val ordersCount: Int,
)

data class TopSellerItem(
    val productId: Long,
    val name: String,
    val quantity: Int,
    val total: BigDecimal,
)

data class OrderStatusOption(
    val slug: String,
    val label: String,
    val count: Int = 0,
    val isCustom: Boolean = false,
)

object OrderStatusHelper {
    val standardSlugs = listOf("pending", "processing", "on-hold", "completed", "cancelled", "refunded", "failed")

    fun normalizeSlug(raw: String): String =
        raw.trim().lowercase().removePrefix("wc-")

    fun humanizeSlug(slug: String): String {
        val clean = normalizeSlug(slug)
        if (clean.isBlank()) return slug
        return clean.split('-', '_')
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
    }

    fun standardLabel(slug: String, isFa: Boolean): String? = when (normalizeSlug(slug)) {
        "pending" -> if (isFa) "در انتظار پرداخت" else "Pending"
        "processing" -> if (isFa) "در حال انجام" else "Processing"
        "on-hold" -> if (isFa) "در انتظار بررسی" else "On Hold"
        "completed" -> if (isFa) "تکمیل‌شده" else "Completed"
        "cancelled" -> if (isFa) "لغوشده" else "Cancelled"
        "refunded" -> if (isFa) "مستردشده" else "Refunded"
        "failed" -> if (isFa) "ناموفق" else "Failed"
        "trash" -> if (isFa) "زباله‌دان" else "Trash"
        else -> null
    }

    fun standardStatuses(isFa: Boolean): List<OrderStatusOption> =
        standardSlugs.map { slug ->
            OrderStatusOption(
                slug = slug,
                label = standardLabel(slug, isFa) ?: humanizeSlug(slug),
                count = 0,
                isCustom = false,
            )
        }

    fun mergeStatuses(
        remote: List<OrderStatusOption>,
        extraOrderSlugs: Collection<String>,
        isFa: Boolean,
    ): List<OrderStatusOption> {
        val merged = linkedMapOf<String, OrderStatusOption>()
        // 1. Seed standard statuses so core filters are always present
        for (std in standardStatuses(isFa)) {
            merged[std.slug] = std
        }
        // 2. Merge store-reported statuses (includes custom plugin statuses with exact store labels)
        for (opt in remote) {
            val slug = normalizeSlug(opt.slug)
            if (slug.isBlank() || slug == "trash" || slug == "checkout-draft" || slug == "auto-draft") continue
            val isCustom = slug !in standardSlugs
            val label = if (!isCustom) {
                standardLabel(slug, isFa) ?: opt.label.ifBlank { humanizeSlug(slug) }
            } else {
                opt.label.ifBlank { humanizeSlug(slug) }
            }
            val existing = merged[slug]
            merged[slug] = OrderStatusOption(
                slug = slug,
                label = label,
                count = if (opt.count > 0) opt.count else (existing?.count ?: 0),
                isCustom = isCustom,
            )
        }
        // 3. Merge any unseen status slugs discovered directly on fetched orders
        for (rawSlug in extraOrderSlugs) {
            val slug = normalizeSlug(rawSlug)
            if (slug.isBlank() || slug == "trash" || slug == "any") continue
            if (slug !in merged) {
                merged[slug] = OrderStatusOption(
                    slug = slug,
                    label = standardLabel(slug, isFa) ?: humanizeSlug(slug),
                    count = 0,
                    isCustom = slug !in standardSlugs,
                )
            }
        }
        return merged.values.toList()
    }
}

data class DashboardMetrics(
    val grossSales: BigDecimal = BigDecimal.ZERO,
    val netSales: BigDecimal = BigDecimal.ZERO,
    val taxTotal: BigDecimal = BigDecimal.ZERO,
    val shippingTotal: BigDecimal = BigDecimal.ZERO,
    val discountTotal: BigDecimal = BigDecimal.ZERO,
    val refundsTotal: BigDecimal = BigDecimal.ZERO,
    val previousPeriodNetSales: BigDecimal = BigDecimal.ZERO,
    val todaySales: BigDecimal = BigDecimal.ZERO,
    val yesterdaySales: BigDecimal = BigDecimal.ZERO,
    val weekSales: BigDecimal = BigDecimal.ZERO,
    val monthSales: BigDecimal = BigDecimal.ZERO,
    val ordersCount: Int = 0,
    val pendingCount: Int = 0,
    val processingCount: Int = 0,
    val onHoldCount: Int = 0,
    val completedCount: Int = 0,
    val cancelledCount: Int = 0,
    val refundedCount: Int = 0,
    val failedCount: Int = 0,
    val statusCounts: Map<String, Int> = emptyMap(),
    val averageOrderValue: BigDecimal = BigDecimal.ZERO,
    val productsCount: Int = 0,
    val outOfStockCount: Int = 0,
    val lowStockCount: Int = 0,
    val customersCount: Int = 0,
    val salesSeries: List<SalesBucket> = emptyList(),
    val topProducts: List<TopSellerItem> = emptyList(),
    val latestOrders: List<Order> = emptyList(),
    val lastUpdatedAt: Long = 0L,
    val fromCache: Boolean = false,
    val isOrdersPartial: Boolean = false,
    val isProductsPartial: Boolean = false,
    val ordersFetchedCount: Int = 0,
    val ordersExpectedCount: Int = 0,
    val productsFetchedCount: Int = 0,
    val productsExpectedCount: Int = 0,
    val partialReasonFa: String = "",
    val partialReasonEn: String = "",
) {
    val isPartial: Boolean get() = isOrdersPartial || isProductsPartial

    val comparisonPercent: Double?
        get() {
            if (previousPeriodNetSales <= BigDecimal.ZERO) return null
            val diff = netSales.subtract(previousPeriodNetSales)
            return diff.toDouble() / previousPeriodNetSales.toDouble() * 100.0
        }
}

data class StockUpdateItem(
    val productId: Long,
    val variationId: Long? = null,
    val manageStock: Boolean = true,
    val stockQuantity: Int,
    val stockStatus: String = if (stockQuantity > 0) "instock" else "outofstock",
    val label: String = "",
) {
    val isVariation: Boolean get() = variationId != null && variationId > 0L
    val targetId: Long get() = if (isVariation) variationId!! else productId
    val key: String get() = if (isVariation) "v:$productId:$variationId" else "p:$productId"
}

data class StockUpdateFailure(
    val productId: Long,
    val variationId: Long? = null,
    val label: String = "",
    val reason: String,
    val httpCode: Int? = null,
)

data class BatchStockUpdateResult(
    val requestedCount: Int,
    val succeededCount: Int,
    val succeededKeys: Set<String> = emptySet(),
    val failures: List<StockUpdateFailure> = emptyList(),
    val chunksAttempted: Int = 0,
    val chunksFailed: Int = 0,
) {
    val failedCount: Int get() = failures.size
    val isFullSuccess: Boolean get() = failedCount == 0 && succeededCount == requestedCount
    val isPartialSuccess: Boolean get() = succeededCount > 0 && failedCount > 0
    val isTotalFailure: Boolean get() = requestedCount > 0 && succeededCount == 0 && failedCount > 0
}

data class OrderBatchFailure(
    val orderId: Long,
    val orderNumber: String = "",
    val reason: String,
    val httpCode: Int? = null,
)

data class BatchOrderStatusResult(
    val requestedCount: Int,
    val succeededOrderIds: Set<Long> = emptySet(),
    val updatedOrders: List<Order> = emptyList(),
    val failures: List<OrderBatchFailure> = emptyList(),
    val chunksAttempted: Int = 0,
    val chunksFailed: Int = 0,
) {
    val succeededCount: Int get() = succeededOrderIds.size
    val failedCount: Int get() = failures.size
    val isFullSuccess: Boolean get() = failedCount == 0 && succeededCount == requestedCount
    val isPartialSuccess: Boolean get() = succeededCount > 0 && failedCount > 0
}
