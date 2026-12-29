package com.example.domain.usecase

import com.example.data.remote.dto.MetaDataDto
import com.example.domain.model.Order
import java.math.BigDecimal

/**
 * Plugin-free postal tracking helpers backed by WooCommerce order meta_data.
 * Stores tracking codes under [_woomanager_tracking_code] and renders an editable
 * Persian SMS template for zero-permission ACTION_SENDTO (`smsto:`) handoff.
 */
object OrderTrackingHelper {
    const val META_KEY = "_woomanager_tracking_code"

    const val PLACEHOLDER_CUSTOMER_NAME = "{customer_name}"
    const val PLACEHOLDER_ORDER_NUMBER = "{order_number}"
    const val PLACEHOLDER_STORE_NAME = "{store_name}"
    const val PLACEHOLDER_TRACKING_CODE = "{tracking_code}"

    val PLACEHOLDERS = listOf(
        PLACEHOLDER_CUSTOMER_NAME,
        PLACEHOLDER_ORDER_NUMBER,
        PLACEHOLDER_STORE_NAME,
        PLACEHOLDER_TRACKING_CODE,
    )

    const val DEFAULT_SMS_TEMPLATE_FA =
        "{customer_name} عزیز، سفارش شماره #{order_number} شما از {store_name} ارسال شد.\nکد رهگیری پستی: {tracking_code}\nپیگیری مرسوله: https://tracking.post.ir"

    /**
     * Trims whitespace and normalizes Persian/Arabic-Indic digits to ASCII digits
     * so tracking codes entered with a Persian keyboard work everywhere.
     */
    fun normalizeCode(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder(trimmed.length)
        for (ch in trimmed) {
            when (ch) {
                in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    /**
     * Extracts the latest valid tracking code and its WooCommerce meta entry ID from `meta_data`.
     */
    fun extractTrackingMeta(metaData: List<MetaDataDto>?): Pair<String, Long?> {
        if (metaData.isNullOrEmpty()) return "" to null
        val match = metaData.lastOrNull { it.key == META_KEY } ?: return "" to null
        val code = decodeMetaValue(match.value)
        return code to match.id
    }

    private fun decodeMetaValue(raw: Any?): String = when (raw) {
        null -> ""
        is String -> normalizeCode(raw)
        is Number -> {
            val bd = runCatching { BigDecimal(raw.toString()).stripTrailingZeros() }.getOrNull()
            val text = bd?.toPlainString() ?: raw.toString()
            normalizeCode(text)
        }
        else -> ""
    }

    /**
     * Builds the minimal WooCommerce REST API v3 payload to upsert `_woomanager_tracking_code`
     * without overwriting unrelated plugin metadata entries.
     */
    fun buildMetaUpdatePayload(
        trackingCode: String,
        existingMetaId: Long? = null,
    ): Map<String, Any?> {
        val normalized = normalizeCode(trackingCode)
        val entry = buildMap<String, Any?> {
            if (existingMetaId != null && existingMetaId > 0L) {
                put("id", existingMetaId)
            }
            put("key", META_KEY)
            put("value", normalized)
        }
        return mapOf("meta_data" to listOf(entry))
    }

    fun formatCustomerNote(trackingCode: String, isFa: Boolean): String {
        val code = normalizeCode(trackingCode)
        return if (isFa) {
            "سفارش شما ارسال شد. کد رهگیری پستی: $code"
        } else {
            "Your order has shipped. Postal tracking code: $code"
        }
    }

    fun renderSmsTemplate(
        template: String,
        order: Order,
        storeName: String,
        trackingCode: String = order.trackingCode,
    ): String = renderSmsTemplate(
        template = template,
        storeName = storeName,
        customerName = order.customerDisplayName,
        orderNumber = order.number,
        trackingCode = trackingCode,
    )

    fun renderSmsTemplate(
        template: String,
        storeName: String,
        customerName: String,
        orderNumber: String,
        trackingCode: String,
    ): String {
        val effectiveTemplate = template.ifBlank { DEFAULT_SMS_TEMPLATE_FA }
        val resolvedStore = storeName.trim().ifBlank { "فروشگاه" }
        val resolvedCustomer = customerName.trim().ifBlank { "مشتری" }
        val resolvedOrderNumber = normalizeCode(orderNumber)
        val resolvedCode = normalizeCode(trackingCode)
        return effectiveTemplate
            .replace(PLACEHOLDER_CUSTOMER_NAME, resolvedCustomer)
            .replace(PLACEHOLDER_ORDER_NUMBER, resolvedOrderNumber)
            .replace(PLACEHOLDER_STORE_NAME, resolvedStore)
            .replace(PLACEHOLDER_TRACKING_CODE, resolvedCode)
            .trim()
    }
}
