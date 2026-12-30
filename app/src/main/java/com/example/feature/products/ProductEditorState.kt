package com.example.feature.products

import com.example.core.common.CurrencyFormatter
import com.example.domain.model.Product
import com.example.domain.model.ProductImage
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Immutable presentation snapshot of all editable Product Editor fields.
 * Values remain raw strings so WooCommerce currency amounts, dates, and HTML descriptions
 * are never silently rewritten or converted during editing/saving.
 */
internal data class ProductEditorForm(
    val name: String = "",
    val type: String = "simple",
    val status: String = "publish",
    val sku: String = "",
    val regularPrice: String = "",
    val salePrice: String = "",
    val saleFrom: String = "",
    val saleTo: String = "",
    val manageStock: Boolean = false,
    val stockQty: String = "",
    val stockStatus: String = "instock",
    val backorders: String = "no",
    val shortDesc: String = "",
    val desc: String = "",
    val weight: String = "",
    val length: String = "",
    val width: String = "",
    val height: String = "",
    val virtual: Boolean = false,
    val downloadable: Boolean = false,
    val externalUrl: String = "",
    val buttonText: String = "",
    val selectedCategoryIds: Set<Long> = emptySet(),
    val images: List<ProductImage> = emptyList(),
) {
    companion object {
        fun fromProduct(product: Product): ProductEditorForm = ProductEditorForm(
            name = product.name,
            type = product.type,
            status = product.status,
            sku = product.sku,
            regularPrice = product.regularPrice,
            salePrice = product.salePrice,
            saleFrom = product.dateOnSaleFrom.orEmpty(),
            saleTo = product.dateOnSaleTo.orEmpty(),
            manageStock = product.manageStock,
            stockQty = product.stockQuantity?.toString().orEmpty(),
            stockStatus = product.stockStatus,
            backorders = product.backorders,
            shortDesc = product.shortDescription,
            desc = product.description,
            weight = product.weight,
            length = product.length,
            width = product.width,
            height = product.height,
            virtual = product.virtual,
            downloadable = product.downloadable,
            externalUrl = product.externalUrl,
            buttonText = product.buttonText,
            selectedCategoryIds = product.categories.map { it.id }.toSet(),
            images = product.images,
        )
    }
}

internal data class ProductFormValidation(
    val nameError: String? = null,
    val regularPriceError: String? = null,
    val salePriceError: String? = null,
    val salePriceWarning: String? = null,
    val saleDateError: String? = null,
    val stockQtyError: String? = null,
    val externalUrlError: String? = null,
) {
    val hasBlockingError: Boolean
        get() = nameError != null ||
            regularPriceError != null ||
            salePriceError != null ||
            saleDateError != null ||
            stockQtyError != null ||
            externalUrlError != null
}

private val DATE_PREFIX_REGEX = Regex("""^\d{4}-\d{2}-\d{2}""")

internal fun parseRawDecimalOrNull(raw: String): BigDecimal? {
    val trimmed = raw.trim().replace(",", "")
    if (trimmed.isEmpty()) return null
    val normalized = trimmed
        .replace('۰', '0').replace('۱', '1').replace('۲', '2').replace('۳', '3').replace('۴', '4')
        .replace('۵', '5').replace('۶', '6').replace('۷', '7').replace('۸', '8').replace('۹', '9')
        .replace('٠', '0').replace('١', '1').replace('٢', '2').replace('٣', '3').replace('٤', '4')
        .replace('٥', '5').replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')
    return normalized.toBigDecimalOrNull()
}

private fun parseIsoDatePrefix(raw: String): LocalDate? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val match = DATE_PREFIX_REGEX.find(trimmed) ?: return null
    return runCatching { LocalDate.parse(match.value) }.getOrNull()
}

internal fun validateProductForm(form: ProductEditorForm, isFa: Boolean): ProductFormValidation {
    val nameErr = if (form.name.trim().isEmpty()) {
        if (isFa) "نام محصول الزامی است." else "Product name is required."
    } else null

    val regParsed = if (form.regularPrice.isNotBlank()) parseRawDecimalOrNull(form.regularPrice) else null
    val regErr = when {
        form.regularPrice.isNotBlank() && regParsed == null ->
            if (isFa) "فرمت قیمت اصلی نامعتبر است." else "Invalid regular price format."
        regParsed != null && regParsed < BigDecimal.ZERO ->
            if (isFa) "قیمت اصلی نمی‌تواند منفی باشد." else "Regular price cannot be negative."
        else -> null
    }

    val saleParsed = if (form.salePrice.isNotBlank()) parseRawDecimalOrNull(form.salePrice) else null
    val saleErr = when {
        form.salePrice.isNotBlank() && saleParsed == null ->
            if (isFa) "فرمت قیمت ویژه نامعتبر است." else "Invalid sale price format."
        saleParsed != null && saleParsed < BigDecimal.ZERO ->
            if (isFa) "قیمت ویژه نمی‌تواند منفی باشد." else "Sale price cannot be negative."
        else -> null
    }

    val saleWarn = if (regParsed != null && saleParsed != null && regParsed > BigDecimal.ZERO && saleParsed >= regParsed) {
        if (isFa) "قیمت ویژه باید کمتر از قیمت اصلی باشد تا تخفیف اعمال شود."
        else "Sale price should be lower than regular price to show a discount."
    } else null

    val fromDate = if (form.saleFrom.isNotBlank()) parseIsoDatePrefix(form.saleFrom) else null
    val toDate = if (form.saleTo.isNotBlank()) parseIsoDatePrefix(form.saleTo) else null
    val dateErr = when {
        form.saleFrom.isNotBlank() && fromDate == null ->
            if (isFa) "تاریخ شروع نامعتبر است (مثال: 2026-12-30)." else "Invalid start date (e.g. 2026-12-30)."
        form.saleTo.isNotBlank() && toDate == null ->
            if (isFa) "تاریخ پایان نامعتبر است (مثال: 2026-12-31)." else "Invalid end date (e.g. 2026-12-31)."
        fromDate != null && toDate != null && toDate.isBefore(fromDate) ->
            if (isFa) "تاریخ پایان نمی‌تواند قبل از تاریخ شروع باشد." else "End date cannot be before start date."
        else -> null
    }

    val stockErr = if (form.manageStock && form.stockQty.isNotBlank()) {
        val qty = form.stockQty.trim().toIntOrNull()
        when {
            qty == null -> if (isFa) "مقدار موجودی باید عدد صحیح باشد." else "Stock quantity must be a whole number."
            qty < 0 -> if (isFa) "مقدار موجودی نمی‌تواند منفی باشد." else "Stock quantity cannot be negative."
            else -> null
        }
    } else null

    val extUrlErr = if (form.type == "external" && form.externalUrl.isNotBlank()) {
        val lower = form.externalUrl.trim().lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
            if (isFa) "لینک خارجی باید با http:// یا https:// شروع شود." else "External URL must start with http:// or https://."
        } else null
    } else null

    return ProductFormValidation(
        nameError = nameErr,
        regularPriceError = regErr,
        salePriceError = saleErr,
        salePriceWarning = saleWarn,
        saleDateError = dateErr,
        stockQtyError = stockErr,
        externalUrlError = extUrlErr,
    )
}

/**
 * Pure WooCommerce REST API v3 payload builder preserving raw prices, HTML descriptions,
 * image IDs/URLs/order, and category IDs exactly as entered.
 */
internal fun buildProductSavePayload(form: ProductEditorForm): Map<String, Any?> {
    val payload = mutableMapOf<String, Any?>(
        "name" to form.name.trim(),
        "type" to form.type,
        "status" to form.status,
        "regular_price" to form.regularPrice.trim(),
        "sale_price" to form.salePrice.trim(),
        "sku" to form.sku.trim(),
        "manage_stock" to form.manageStock,
        "stock_status" to form.stockStatus,
        "backorders" to form.backorders,
        "short_description" to form.shortDesc,
        "description" to form.desc,
        "weight" to form.weight.trim(),
        "dimensions" to mapOf(
            "length" to form.length.trim(),
            "width" to form.width.trim(),
            "height" to form.height.trim(),
        ),
        "virtual" to form.virtual,
        "downloadable" to form.downloadable,
        "categories" to form.selectedCategoryIds.map { mapOf("id" to it) },
        "images" to form.images.map { img ->
            if (img.id > 0L) mapOf("id" to img.id) else mapOf("src" to img.src)
        },
    )
    if (form.saleFrom.isNotBlank()) payload["date_on_sale_from"] = form.saleFrom.trim()
    if (form.saleTo.isNotBlank()) payload["date_on_sale_to"] = form.saleTo.trim()
    if (form.manageStock && form.stockQty.isNotBlank()) {
        form.stockQty.trim().toIntOrNull()?.let { payload["stock_quantity"] = it }
    }
    if (form.type == "external") {
        payload["external_url"] = form.externalUrl.trim()
        payload["button_text"] = form.buttonText.trim()
    }
    return payload
}

internal fun localizeStockStatus(status: String, isFa: Boolean): String = when (status.lowercase()) {
    "instock" -> if (isFa) "موجود" else "In Stock"
    "outofstock" -> if (isFa) "ناموجود" else "Out of Stock"
    "onbackorder" -> if (isFa) "پیش‌فروش" else "Backorder"
    else -> status
}

internal fun localizeBackorders(mode: String, isFa: Boolean): String = when (mode.lowercase()) {
    "no" -> if (isFa) "غیرمجاز" else "Do not allow"
    "notify" -> if (isFa) "مجاز (با اطلاع‌رسانی)" else "Allow, notify"
    "yes" -> if (isFa) "مجاز" else "Allow"
    else -> mode
}

internal fun formatEditorPricePreview(
    raw: String,
    currency: String,
    convertIrrToToman: Boolean,
): String? {
    val parsed = parseRawDecimalOrNull(raw) ?: return null
    if (parsed <= BigDecimal.ZERO) return null
    val formatted = CurrencyFormatter.format(
        amount = parsed,
        storeCurrencyCode = currency,
        convertIrrToToman = convertIrrToToman,
        language = if (convertIrrToToman) com.example.core.localization.AppLanguage.FA else com.example.core.localization.AppLanguage.EN,
    )
    return formatted
}
