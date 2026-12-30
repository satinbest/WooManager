package com.example.feature.reports

import androidx.compose.ui.graphics.Color
import com.example.core.designsystem.DashboardVisualMath
import com.example.core.designsystem.orderStatusStyle
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.OrderStatusHelper
import com.example.domain.model.SalesBucket
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Sanitized, precision-preserving chart point for sales visualizations.
 * Stores exact [BigDecimal] values for currency tooltips alongside overflow-safe
 * normalized ratios in `[0f, 1f]` for Canvas rendering.
 */
data class ReportSeriesPoint(
    val label: String,
    val exactValue: BigDecimal,
    val normalizedRatio: Float,
    val ordersCount: Int,
)

data class ReportsStatusSegment(
    val slug: String,
    val label: String,
    val count: Int,
    val percentage: Int,
    val color: Color,
)

data class CsvExportScope(
    val loadedCount: Int,
    val knownTotalCount: Int?,
    val isPartial: Boolean,
    val isEmpty: Boolean,
    val isLoading: Boolean,
) {
    val canExport: Boolean get() = !isEmpty
}

enum class ReportsChartSeries {
    GROSS,
    NET,
}

object ReportsStateMath {

    /**
     * Guards raw floats against NaN, Infinity, and negative values.
     */
    fun sanitizeChartFloat(value: Float): Float =
        if (value.isFinite() && value > 0f) value else 0f

    /**
     * Converts a [BigDecimal] into a finite, non-negative [Float] safe for Canvas math.
     * Overflowing positive values clamp to [Float.MAX_VALUE] instead of Infinity.
     */
    fun sanitizeChartValue(value: BigDecimal): Float {
        if (value <= BigDecimal.ZERO) return 0f
        val converted = value.toFloat()
        return when {
            converted.isNaN() -> 0f
            converted.isInfinite() -> Float.MAX_VALUE
            converted < 0f -> 0f
            else -> converted
        }
    }

    /**
     * Builds overflow-safe, precision-preserving chart points from [SalesBucket] series.
     * Negative values are clamped to zero for bar/area plotting while preserving exact [BigDecimal]
     * magnitudes on the normalized scale even when totals exceed [Float.MAX_VALUE].
     */
    fun buildSeriesPoints(
        series: List<SalesBucket>,
        selector: (SalesBucket) -> BigDecimal,
    ): List<ReportSeriesPoint> {
        if (series.isEmpty()) return emptyList()
        val safeValues = series.map { bucket ->
            val raw = selector(bucket)
            if (raw > BigDecimal.ZERO) raw else BigDecimal.ZERO
        }
        val maxPositive = safeValues.maxOrNull()?.takeIf { it > BigDecimal.ZERO }
        return series.mapIndexed { index, bucket ->
            val exact = safeValues[index]
            val ratio = if (maxPositive != null && exact > BigDecimal.ZERO) {
                sanitizeChartFloat(
                    exact.divide(maxPositive, 6, RoundingMode.HALF_UP)
                        .toFloat()
                        .coerceIn(0f, 1f),
                )
            } else {
                0f
            }
            ReportSeriesPoint(
                label = bucket.label,
                exactValue = exact,
                normalizedRatio = ratio,
                ordersCount = bucket.ordersCount.coerceAtLeast(0),
            )
        }
    }

    fun hasPositiveSeriesData(points: List<ReportSeriesPoint>): Boolean =
        points.any { it.exactValue > BigDecimal.ZERO }

    fun findPeakIndex(points: List<ReportSeriesPoint>): Int? {
        if (points.isEmpty()) return null
        var bestIdx = -1
        var bestVal = BigDecimal.ZERO
        points.forEachIndexed { idx, point ->
            if (point.exactValue > bestVal) {
                bestVal = point.exactValue
                bestIdx = idx
            }
        }
        return bestIdx.takeIf { it >= 0 }
    }

    /**
     * Delegates directly to [DashboardVisualMath.computeFinancialShares] so Reports
     * and Dashboard share a single source of truth for net-vs-deductions ratios.
     */
    fun computeFinancialShares(metrics: DashboardMetrics): DashboardVisualMath.FinancialBarShares =
        DashboardVisualMath.computeFinancialShares(
            gross = metrics.grossSales,
            net = metrics.netSales,
            tax = metrics.taxTotal,
            shipping = metrics.shippingTotal,
            discount = metrics.discountTotal,
            refunds = metrics.refundsTotal,
        )

    /**
     * Builds dynamic order-status segments sorted descending by count, excluding zero counts.
     * Falls back to all legacy status counters (including on-hold and failed) when [DashboardMetrics.statusCounts]
     * is empty.
     */
    fun buildOrderStatusSegments(
        metrics: DashboardMetrics,
        statusLabels: Map<String, String>,
        isFa: Boolean,
    ): List<ReportsStatusSegment> {
        val rawCounts: Map<String, Int> = if (metrics.statusCounts.isNotEmpty()) {
            val normalized = linkedMapOf<String, Int>()
            metrics.statusCounts.forEach { (rawSlug, count) ->
                val slug = OrderStatusHelper.normalizeSlug(rawSlug)
                if (slug.isNotBlank() && count > 0) {
                    val existing = normalized[slug] ?: 0
                    normalized[slug] = (existing.toLong() + count.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                }
            }
            normalized
        } else {
            linkedMapOf(
                "pending" to metrics.pendingCount,
                "processing" to metrics.processingCount,
                "on-hold" to metrics.onHoldCount,
                "completed" to metrics.completedCount,
                "cancelled" to metrics.cancelledCount,
                "refunded" to metrics.refundedCount,
                "failed" to metrics.failedCount,
            ).filterValues { it > 0 }
        }

        if (rawCounts.isEmpty()) return emptyList()
        val total = rawCounts.values.sumOf { it.toLong() }.toFloat()
        if (!total.isFinite() || total <= 0f) return emptyList()

        return rawCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { (slug, count) ->
                val (label, color) = orderStatusStyle(slug, isFa, statusLabels[slug])
                ReportsStatusSegment(
                    slug = slug,
                    label = label,
                    count = count,
                    percentage = DashboardVisualMath.formatPercent(count.toFloat(), total),
                    color = color,
                )
            }
    }

    /**
     * Computes honest CSV export scope reflecting ONLY the currently loaded orders list.
     */
    fun computeCsvExportScope(
        loadedCount: Int,
        totalCount: Int,
        isLoading: Boolean = false,
    ): CsvExportScope {
        val safeLoaded = loadedCount.coerceAtLeast(0)
        val knownTotal = totalCount.takeIf { it > 0 && it >= safeLoaded }
        val isPartial = knownTotal != null && safeLoaded < knownTotal
        return CsvExportScope(
            loadedCount = safeLoaded,
            knownTotalCount = knownTotal,
            isPartial = isPartial,
            isEmpty = safeLoaded == 0,
            isLoading = isLoading,
        )
    }

    fun resolveCouponsCount(loadedCount: Int, totalItems: Int): Int {
        val safeLoaded = loadedCount.coerceAtLeast(0)
        val safeTotal = totalItems.coerceAtLeast(0)
        return maxOf(safeLoaded, safeTotal)
    }
}
