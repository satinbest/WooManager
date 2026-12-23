package com.example.domain.usecase

import com.example.domain.model.Customer
import com.example.domain.model.Order
import com.example.domain.model.OrderStatusHelper
import java.math.BigDecimal
import java.util.Locale

data class GuestBuyerSummary(
    val key: String,
    val displayName: String,
    val contact: String,
    val ordersCount: Int,
    val totalSpent: BigDecimal,
    val latestOrder: Order,
)

/**
 * Enriches customer order counts and total spent from real fetched/cached orders.
 * Fixes the common WooCommerce REST API v3 issue where /customers returns orders_count=0
 * and total_spent="0.00" (especially under HPOS, Persian plugins, or mismatched usermeta).
 * Matches by customerId, normalized email, or normalized last-10-digit phone number.
 */
object CustomerSpendEnricher {
    private val excludedStatuses = setOf("cancelled", "failed", "trash")

    fun normalizeEmail(raw: String): String = raw.trim().lowercase(Locale.US)

    fun normalizePhone(raw: String): String {
        val digits = raw
            .replace("۰", "0").replace("۱", "1").replace("۲", "2").replace("۳", "3").replace("۴", "4")
            .replace("۵", "5").replace("۶", "6").replace("۷", "7").replace("۸", "8").replace("۹", "9")
            .filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    private fun isCountableOrder(order: Order): Boolean =
        OrderStatusHelper.normalizeSlug(order.status) !in excludedStatuses

    private fun netOrderValue(order: Order): BigDecimal =
        order.total.subtract(order.totalRefunded.max(BigDecimal.ZERO)).max(BigDecimal.ZERO)

    fun ordersForCustomer(customer: Customer, orders: List<Order>): List<Order> {
        val email = normalizeEmail(customer.email.ifBlank { customer.billing.email })
        val phone = normalizePhone(customer.billing.phone.ifBlank { customer.shipping.phone })
        return orders.filter { order ->
            (customer.id > 0L && order.customerId == customer.id) ||
                (email.isNotBlank() && normalizeEmail(order.billing.email) == email) ||
                (phone.length >= 7 && (normalizePhone(order.billing.phone) == phone || normalizePhone(order.shipping.phone) == phone))
        }.distinctBy { it.id }
    }

    fun enrichCustomers(customers: List<Customer>, orders: List<Order>): List<Customer> {
        if (customers.isEmpty() || orders.isEmpty()) return customers
        val countableOrders = orders.filter(::isCountableOrder)
        if (countableOrders.isEmpty()) return customers

        return customers.map { customer ->
            val matched = ordersForCustomer(customer, countableOrders)
            if (matched.isEmpty()) return@map customer

            val derivedCount = matched.size
            val derivedTotal = matched.fold(BigDecimal.ZERO) { acc, o -> acc.add(netOrderValue(o)) }

            val finalCount = maxOf(customer.ordersCount, derivedCount)
            val finalTotal = if (customer.totalSpent > BigDecimal.ZERO && customer.totalSpent >= derivedTotal) {
                customer.totalSpent
            } else {
                derivedTotal
            }
            customer.copy(
                ordersCount = finalCount,
                totalSpent = finalTotal,
            )
        }
    }

    fun summarizeGuestBuyers(orders: List<Order>): List<GuestBuyerSummary> {
        val countableGuest = orders.filter { it.isGuest && isCountableOrder(it) }
        if (countableGuest.isEmpty()) return emptyList()

        return countableGuest.groupBy { o ->
            val phone = normalizePhone(o.billing.phone.ifBlank { o.shipping.phone })
            val email = normalizeEmail(o.billing.email)
            when {
                phone.length >= 7 -> "phone:$phone"
                email.isNotBlank() -> "email:$email"
                else -> "order:${o.id}"
            }
        }.map { (key, list) ->
            val latest = list.maxByOrNull { it.dateCreated } ?: list.first()
            GuestBuyerSummary(
                key = key,
                displayName = latest.customerDisplayName,
                contact = latest.billing.phone.ifBlank { latest.billing.email },
                ordersCount = list.size,
                totalSpent = list.fold(BigDecimal.ZERO) { acc, o -> acc.add(netOrderValue(o)) },
                latestOrder = latest,
            )
        }.sortedByDescending { it.totalSpent }
    }
}
