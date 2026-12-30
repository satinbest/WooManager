package com.example.feature.inventory

import com.example.domain.model.Product
import com.example.domain.model.ProductVariation
import com.example.domain.model.StockUpdateItem

internal enum class InventoryFilter(val key: String) {
    ALL("all"),
    INSTOCK("instock"),
    LOW("low"),
    OUT("out"),
}

internal data class InventorySummary(
    val totalCount: Int,
    val inStockCount: Int,
    val lowStockCount: Int,
    val outOfStockCount: Int,
)

/**
 * Pure inventory quantity math clamped strictly to [0, Int.MAX_VALUE] to prevent negative values
 * and integer overflow/wraparound on rapid increments or extreme stock counts.
 */
internal fun safeDecrementStock(current: Int): Int =
    (current.toLong() - 1L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

internal fun safeIncrementStock(current: Int): Int =
    (current.toLong() + 1L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

internal fun normalizeStockQty(raw: Int?): Int =
    (raw ?: 0).coerceIn(0, Int.MAX_VALUE)

internal fun computeStockDelta(
    savedManageStock: Boolean,
    savedQty: Int?,
    pendingQty: Int,
): Int? {
    if (!savedManageStock || savedQty == null) return null
    val delta = pendingQty.toLong() - savedQty.toLong()
    return delta.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
}

/**
 * Produces a pending update entry, or returns null when the user steps back to the exact
 * already-saved quantity on a stock-managed item so no-op entries never clutter the batch.
 */
internal fun buildPendingStockUpdateOrNull(
    productId: Long,
    variationId: Long? = null,
    savedManageStock: Boolean,
    savedQty: Int?,
    newQty: Int,
    label: String,
): StockUpdateItem? {
    val clamped = newQty.coerceIn(0, Int.MAX_VALUE)
    if (savedManageStock && savedQty != null && clamped == savedQty) {
        return null
    }
    return StockUpdateItem(
        productId = productId,
        variationId = variationId,
        manageStock = true,
        stockQuantity = clamped,
        stockStatus = if (clamped > 0) "instock" else "outofstock",
        label = label,
    )
}

internal fun computeInventorySummary(
    products: List<Product>,
    lowStockThreshold: Int,
): InventorySummary {
    val safeThreshold = lowStockThreshold.coerceAtLeast(0)
    var inStock = 0
    var low = 0
    var out = 0
    for (p in products) {
        val qty = p.stockQuantity
        val isOut = p.stockStatus == "outofstock" || (p.manageStock && qty == 0)
        val isLow = p.manageStock && qty != null && qty in 1..safeThreshold
        when {
            isOut -> out++
            isLow -> {
                low++
                if (p.stockStatus == "instock") inStock++
            }
            p.stockStatus == "instock" -> inStock++
        }
    }
    return InventorySummary(
        totalCount = products.size,
        inStockCount = inStock,
        lowStockCount = low,
        outOfStockCount = out,
    )
}

internal fun filterInventoryProducts(
    products: List<Product>,
    skuSearch: String,
    filter: InventoryFilter,
    lowStockThreshold: Int,
): List<Product> {
    val query = skuSearch.trim()
    val safeThreshold = lowStockThreshold.coerceAtLeast(0)
    return products.filter { p ->
        val matchSearch = query.isEmpty() ||
            p.sku.contains(query, ignoreCase = true) ||
            p.name.contains(query, ignoreCase = true)
        val qty = p.stockQuantity
        val matchFilter = when (filter) {
            InventoryFilter.INSTOCK -> p.stockStatus == "instock"
            InventoryFilter.LOW -> p.manageStock && qty != null && qty in 1..safeThreshold
            InventoryFilter.OUT -> p.stockStatus == "outofstock" || (p.manageStock && qty == 0)
            InventoryFilter.ALL -> true
        }
        matchSearch && matchFilter
    }
}

internal fun filterInventoryVariations(
    variations: List<ProductVariation>,
    parentName: String,
    skuSearch: String,
    filter: InventoryFilter,
    lowStockThreshold: Int,
): List<ProductVariation> {
    val query = skuSearch.trim()
    val safeThreshold = lowStockThreshold.coerceAtLeast(0)
    return variations.filter { v ->
        val matchSearch = query.isEmpty() ||
            v.sku.contains(query, ignoreCase = true) ||
            v.attributesSummary.contains(query, ignoreCase = true) ||
            parentName.contains(query, ignoreCase = true)
        val vQty = v.stockQuantity
        val matchFilter = when (filter) {
            InventoryFilter.INSTOCK -> v.stockStatus == "instock"
            InventoryFilter.LOW -> v.manageStock && vQty != null && vQty in 1..safeThreshold
            InventoryFilter.OUT -> v.stockStatus == "outofstock" || (v.manageStock && vQty == 0)
            InventoryFilter.ALL -> true
        }
        matchSearch && matchFilter
    }
}

/**
 * Strict pre-flight guard for dispatching a stock batch mutation.
 */
internal fun canSubmitInventoryBatch(
    originStoreId: String?,
    currentStoreId: String?,
    isOnline: Boolean,
    canWrite: Boolean,
    isBusy: Boolean,
    pendingCount: Int,
): Boolean = originStoreId != null &&
    originStoreId == currentStoreId &&
    isOnline &&
    canWrite &&
    !isBusy &&
    pendingCount > 0

/**
 * Returns only the pending keys that are confirmed successful AND whose current pending quantity
 * still matches the exact submitted snapshot value, guaranteeing failed items or newer edits
 * remain available for retry.
 */
internal fun computeConfirmedRemovals(
    currentPending: Map<String, StockUpdateItem>,
    submittedSnapshot: List<StockUpdateItem>,
    succeededKeys: Set<String>,
): Set<String> {
    if (succeededKeys.isEmpty()) return emptySet()
    val submittedByKey = submittedSnapshot.associateBy { it.key }
    return succeededKeys.filterTo(linkedSetOf()) { key ->
        val submitted = submittedByKey[key] ?: return@filterTo false
        val current = currentPending[key] ?: return@filterTo false
        current.stockQuantity == submitted.stockQuantity && current.manageStock == submitted.manageStock
    }
}

internal fun hasValidBatchItems(items: List<StockUpdateItem>): Boolean =
    items.isNotEmpty() && items.all { it.stockQuantity >= 0 && it.productId > 0L && (!it.isVariation || (it.variationId ?: 0L) > 0L) }

/**
 * Synchronous single-flight gate ensuring rapid repeated taps cannot dispatch duplicate batch
 * updates. Must always be released inside a `finally` block so failures/cancellations cannot
 * wedge the UI. Resetting on store switch prevents a stale job from unlocking a newer store's job.
 */
internal class InventorySubmissionGate {
    private var nextToken: Long = 1L
    var activeToken: Long? = null
        private set

    val isBusy: Boolean get() = activeToken != null

    fun tryAcquire(): Long? {
        if (activeToken != null) return null
        val token = nextToken++
        activeToken = token
        return token
    }

    fun release(token: Long): Boolean {
        if (activeToken != token) return false
        activeToken = null
        return true
    }

    fun reset() {
        activeToken = null
    }
}

internal data class PendingReviewRow(
    val key: String,
    val label: String,
    val isVariation: Boolean,
    val savedQty: Int?,
    val pendingQty: Int,
)
