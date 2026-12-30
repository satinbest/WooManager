package com.example.feature.customers

import com.example.domain.model.Customer
import com.example.domain.model.Order
import com.example.domain.model.OrderStatusHelper
import com.example.domain.usecase.CustomerSpendEnricher
import java.math.BigDecimal
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Communicates where a customer's displayed order count and spending figures originate.
 */
enum class CustomerStatsSource {
    /** Stats match WooCommerce values with no loaded orders matched locally. */
    WOOCOMMERCE,

    /** Loaded/cached orders increased the displayed count or spend beyond raw input. */
    SUPPLEMENTED_BY_LOADED_ORDERS,

    /** Loaded/cached orders matched this customer; figures reflect WooCommerce and/or enriched cache. */
    WOOCOMMERCE_AND_ORDERS,

    /** Neither WooCommerce nor loaded orders report activity yet. */
    NONE,
}

data class CustomerDisplayItem(
    val raw: Customer,
    val enriched: Customer,
    val matchedOrders: List<Order>,
    val statsSource: CustomerStatsSource,
    val displayInitial: String,
)

data class OrdersScopeSummary(
    val loadedCount: Int,
    val knownTotalCount: Int?,
    val isPartial: Boolean,
)

/**
 * Synchronous single-flight guard preventing duplicate create/update/delete customer requests.
 */
class CustomerSubmissionGate {
    private val inFlight = AtomicBoolean(false)

    val isBusy: Boolean get() = inFlight.get()

    fun tryAcquire(): Boolean = inFlight.compareAndSet(false, true)

    fun release() {
        inFlight.set(false)
    }

    suspend fun <T> runExclusive(block: suspend () -> T): T? {
        if (!tryAcquire()) return null
        return try {
            block()
        } finally {
            release()
        }
    }
}

object CustomersStateMath {
    private val excludedStatuses = setOf("cancelled", "failed", "trash")

    fun safeInitial(name: String, fallback: String = "؟"): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return fallback
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, 1)).uppercase()
    }

    fun computeOrdersScope(loadedCount: Int, totalCount: Int): OrdersScopeSummary {
        val safeLoaded = loadedCount.coerceAtLeast(0)
        val knownTotal = totalCount.takeIf { it > 0 && it >= safeLoaded }
        val isPartial = knownTotal != null && safeLoaded < knownTotal
        return OrdersScopeSummary(
            loadedCount = safeLoaded,
            knownTotalCount = knownTotal,
            isPartial = isPartial,
        )
    }

    /**
     * Delegates matching and enrichment strictly to [CustomerSpendEnricher] while preserving
     * transparent provenance metadata for the UI.
     */
    fun buildDisplayItems(
        customers: List<Customer>,
        orders: List<Order>,
        fallbackInitial: String = "؟",
    ): List<CustomerDisplayItem> {
        if (customers.isEmpty()) return emptyList()
        val enrichedList = CustomerSpendEnricher.enrichCustomers(customers, orders)
        return customers.mapIndexed { idx, raw ->
            val enriched = enrichedList.getOrElse(idx) { raw }
            val matchedOrders = CustomerSpendEnricher.ordersForCustomer(raw, orders)
                .sortedByDescending { it.dateCreated }
            val countableMatched = matchedOrders.filter {
                OrderStatusHelper.normalizeSlug(it.status) !in excludedStatuses
            }
            val wasSupplemented = enriched.ordersCount > raw.ordersCount || enriched.totalSpent > raw.totalSpent
            val hasPositiveStats = enriched.ordersCount > 0 || enriched.totalSpent > BigDecimal.ZERO
            val source = when {
                wasSupplemented -> CustomerStatsSource.SUPPLEMENTED_BY_LOADED_ORDERS
                countableMatched.isNotEmpty() -> CustomerStatsSource.WOOCOMMERCE_AND_ORDERS
                hasPositiveStats -> CustomerStatsSource.WOOCOMMERCE
                else -> CustomerStatsSource.NONE
            }
            CustomerDisplayItem(
                raw = raw,
                enriched = enriched,
                matchedOrders = matchedOrders,
                statsSource = source,
                displayInitial = safeInitial(enriched.fullName, fallbackInitial),
            )
        }
    }

    /**
     * Guards against showing a customer selected under a previous active store.
     */
    fun resolveSelectedItem(
        selectedCustomerId: Long?,
        selectedStoreId: String?,
        activeStoreId: String?,
        items: List<CustomerDisplayItem>,
        fallbackToFirst: Boolean,
    ): CustomerDisplayItem? {
        if (selectedCustomerId != null && selectedStoreId == activeStoreId) {
            val match = items.firstOrNull { it.enriched.id == selectedCustomerId }
            if (match != null) return match
        }
        return if (fallbackToFirst) items.firstOrNull() else null
    }

    fun validateCustomerEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.isNotEmpty() && trimmed.contains('@') && !trimmed.contains(' ')
    }
}
