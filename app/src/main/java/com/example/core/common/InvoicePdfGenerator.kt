package com.example.core.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Order
import com.example.domain.model.OrderStatusHelper
import com.example.domain.model.StoreConnection
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.ZoneId

data class InvoiceSellerProfile(
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val postalCode: String = "",
    val taxId: String = "",
    val footerNote: String = "",
)

data class InvoiceDisplayOptions(
    val titleFa: String = "",
    val titleEn: String = "",
    val showQrCode: Boolean = true,
    val showSku: Boolean = true,
    val showStatus: Boolean = true,
    val showCustomerNote: Boolean = true,
    val showPaymentShipping: Boolean = true,
)

data class InvoiceLineRow(
    val index: Int,
    val name: String,
    val sku: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
    val total: BigDecimal,
)

data class InvoiceData(
    val orderNumber: String,
    val safeFileName: String,
    val dateLabel: String,
    val statusLabel: String,
    val statusSlug: String,
    val currencyCode: String,
    val sellerName: String,
    val sellerWebsite: String,
    val sellerQrUrl: String,
    val sellerPhone: String,
    val sellerAddress: String,
    val sellerPostalCode: String,
    val sellerTaxId: String,
    val customerName: String,
    val customerPhone: String,
    val customerEmail: String,
    val billingAddress: String,
    val shippingAddress: String?,
    val paymentMethod: String,
    val shippingMethod: String,
    val customerNote: String,
    val lines: List<InvoiceLineRow>,
    val subtotal: BigDecimal,
    val discountTotal: BigDecimal,
    val shippingTotal: BigDecimal,
    val taxTotal: BigDecimal,
    val grandTotal: BigDecimal,
    val refundedTotal: BigDecimal,
    val netPayable: BigDecimal,
    val footerNote: String,
    val invoiceTitle: String,
    val showQrCode: Boolean,
    val showSku: Boolean,
    val showStatus: Boolean,
    val language: AppLanguage,
    val convertIrrToToman: Boolean,
)

object InvoicePdfGenerator {
    // A4 at 72 DPI (standard PDF point units)
    const val PAGE_WIDTH = 595
    const val PAGE_HEIGHT = 842

    private const val MARGIN = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2f

    // Executive Royal Plum palette matching WooManager Theme (pure ARGB ints for JVM safety)
    private const val COLOR_PRIMARY = 0xFF4F2D7F.toInt()
    private const val COLOR_PRIMARY_SOFT = 0xFFEDE7F6.toInt()
    private const val COLOR_PRIMARY_DARK = 0xFF281047.toInt()
    private const val COLOR_TEXT = 0xFF1A1625.toInt()
    private const val COLOR_MUTED = 0xFF5B536A.toInt()
    private const val COLOR_CARD_BG = 0xFFF8F7FB.toInt()
    private const val COLOR_ROW_ALT = 0xFFFAF8FD.toInt()
    private const val COLOR_BORDER = 0xFFD9D1E6.toInt()
    private const val COLOR_SUCCESS = 0xFF0E9F6E.toInt()
    private const val COLOR_ERROR = 0xFFC53030.toInt()
    private const val COLOR_WHITE = 0xFFFFFFFF.toInt()

    fun sanitizeFileName(orderNumber: String): String {
        val clean = orderNumber.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .trim('_')
            .ifBlank { "order" }
        return "Invoice-$clean.pdf"
    }

    fun buildInvoiceData(
        order: Order,
        store: StoreConnection?,
        sellerProfile: InvoiceSellerProfile,
        customStatusLabel: String?,
        calendarType: CalendarType,
        language: AppLanguage,
        convertIrrToToman: Boolean,
        displayOptions: InvoiceDisplayOptions = InvoiceDisplayOptions(),
    ): InvoiceData {
        val isFa = language == AppLanguage.FA
        val zoneId = runCatching { ZoneId.of(store?.timezone ?: "UTC") }
            .getOrDefault(ZoneId.systemDefault())
        val formattedDate = JalaliCalendar.formatDateTime(order.dateCreated, zoneId, calendarType, language)
        val slug = OrderStatusHelper.normalizeSlug(order.status)
        val statusLabel = customStatusLabel?.takeIf { it.isNotBlank() }
            ?: OrderStatusHelper.standardLabel(slug, isFa)
            ?: OrderStatusHelper.humanizeSlug(slug)

        val rawUrl = store?.baseUrl.orEmpty().trim().trimEnd('/')
        val cleanHost = rawUrl
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
        val qrUrl = if (rawUrl.startsWith("https://", ignoreCase = true)) rawUrl else ""

        val lines = order.lineItems.mapIndexed { idx, line ->
            val qty = line.quantity.coerceAtLeast(1)
            val lineTotal = when {
                line.total > BigDecimal.ZERO -> line.total
                line.subtotal > BigDecimal.ZERO -> line.subtotal
                line.price > BigDecimal.ZERO -> line.price.multiply(BigDecimal.valueOf(qty.toLong()))
                else -> BigDecimal.ZERO
            }
            val unitPrice = when {
                line.price > BigDecimal.ZERO -> line.price
                line.subtotal > BigDecimal.ZERO -> line.subtotal.divide(BigDecimal.valueOf(qty.toLong()), 2, RoundingMode.HALF_UP)
                lineTotal > BigDecimal.ZERO -> lineTotal.divide(BigDecimal.valueOf(qty.toLong()), 2, RoundingMode.HALF_UP)
                else -> BigDecimal.ZERO
            }
            InvoiceLineRow(
                index = idx + 1,
                name = line.name.ifBlank { if (isFa) "کالای بدون نام" else "Unnamed item" },
                sku = line.sku.trim(),
                quantity = qty,
                unitPrice = unitPrice,
                total = lineTotal,
            )
        }

        val computedSubtotal = when {
            order.subtotal > BigDecimal.ZERO -> order.subtotal
            lines.isNotEmpty() -> lines.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.total) }
            else -> order.total
        }

        val billingAddr = order.billing.formatLocalized(isFa)
        val rawShippingAddr = order.shipping.formatLocalized(isFa)
        val distinctShipping = rawShippingAddr.takeIf { it.isNotBlank() && it != billingAddr }

        val refunded = order.totalRefunded.max(BigDecimal.ZERO)
        val netPayable = order.total.subtract(refunded).max(BigDecimal.ZERO)

        val defaultFooter = if (isFa) {
            "از خرید و اعتماد شما سپاسگزاریم."
        } else {
            "Thank you for shopping with us!"
        }
        val invoiceTitle = if (isFa) {
            displayOptions.titleFa.ifBlank { "فاکتور رسمی فروش" }
        } else {
            displayOptions.titleEn.ifBlank { "SALES INVOICE" }
        }

        return InvoiceData(
            orderNumber = order.number.ifBlank { order.id.toString() },
            safeFileName = sanitizeFileName(order.number.ifBlank { order.id.toString() }),
            dateLabel = formattedDate,
            statusLabel = statusLabel,
            statusSlug = slug,
            currencyCode = order.currency.ifBlank { store?.currencyCode ?: "IRR" },
            sellerName = sellerProfile.name.ifBlank { store?.name.orEmpty() }
                .ifBlank { if (isFa) "فروشگاه" else "Store" },
            sellerWebsite = cleanHost,
            sellerQrUrl = qrUrl,
            sellerPhone = sellerProfile.phone.trim(),
            sellerAddress = sellerProfile.address.trim(),
            sellerPostalCode = sellerProfile.postalCode.trim(),
            sellerTaxId = sellerProfile.taxId.trim(),
            customerName = order.customerDisplayName,
            customerPhone = order.billing.phone.ifBlank { order.shipping.phone }.trim(),
            customerEmail = order.billing.email.trim(),
            billingAddress = billingAddr,
            shippingAddress = distinctShipping,
            paymentMethod = if (displayOptions.showPaymentShipping) order.paymentMethodTitle.trim() else "",
            shippingMethod = if (displayOptions.showPaymentShipping) order.shippingMethodTitle.trim() else "",
            customerNote = if (displayOptions.showCustomerNote) order.customerNote.trim() else "",
            lines = lines.map { row -> if (displayOptions.showSku) row else row.copy(sku = "") },
            subtotal = computedSubtotal,
            discountTotal = order.discountTotal.max(BigDecimal.ZERO),
            shippingTotal = order.shippingTotal.max(BigDecimal.ZERO),
            taxTotal = order.totalTax.max(BigDecimal.ZERO),
            grandTotal = order.total.max(BigDecimal.ZERO),
            refundedTotal = refunded,
            netPayable = netPayable,
            footerNote = sellerProfile.footerNote.ifBlank { defaultFooter },
            invoiceTitle = invoiceTitle,
            showQrCode = displayOptions.showQrCode,
            showSku = displayOptions.showSku,
            showStatus = displayOptions.showStatus,
            language = language,
            convertIrrToToman = convertIrrToToman,
        )
    }

    fun generatePdfFile(
        context: Context,
        data: InvoiceData,
    ): File {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        // Clean up very old cached invoices (> 25 files) so cache stays tiny
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(25)?.forEach {
            runCatching { it.delete() }
        }
        val outputFile = File(dir, data.safeFileName)

        val regularTf = loadFont(context, R.font.vazirmatn_regular, Typeface.NORMAL)
        val mediumTf = loadFont(context, R.font.vazirmatn_medium, Typeface.NORMAL)
        val boldTf = loadFont(context, R.font.vazirmatn_bold, Typeface.BOLD)

        val renderer = InvoiceCanvasRenderer(
            data = data,
            regularTf = regularTf,
            mediumTf = mediumTf,
            boldTf = boldTf,
        )

        val doc = PdfDocument()
        try {
            renderer.renderAllPages(doc)
            FileOutputStream(outputFile).use { out ->
                doc.writeTo(out)
            }
        } finally {
            doc.close()
        }
        return outputFile
    }

    fun sanitizePdfFileName(fileName: String, fallback: String = "Invoices.pdf"): String {
        val cleaned = fileName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").trim('_', '.')
        val base = cleaned.ifBlank { fallback.removeSuffix(".pdf").ifBlank { "Invoices" } }
        return if (base.lowercase().endsWith(".pdf")) base else "$base.pdf"
    }

    fun generateCombinedPdfFile(
        context: Context,
        invoices: List<InvoiceData>,
        fileName: String = "Invoices-${System.currentTimeMillis()}.pdf",
    ): File {
        require(invoices.isNotEmpty()) { "At least one invoice is required" }
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(25)?.forEach {
            runCatching { it.delete() }
        }
        val safeName = sanitizePdfFileName(fileName)
        val outputFile = File(dir, safeName)

        val regularTf = loadFont(context, R.font.vazirmatn_regular, Typeface.NORMAL)
        val mediumTf = loadFont(context, R.font.vazirmatn_medium, Typeface.NORMAL)
        val boldTf = loadFont(context, R.font.vazirmatn_bold, Typeface.BOLD)

        val doc = PdfDocument()
        try {
            var nextPageNumber = 1
            invoices.forEach { invoiceData ->
                val renderer = InvoiceCanvasRenderer(
                    data = invoiceData,
                    regularTf = regularTf,
                    mediumTf = mediumTf,
                    boldTf = boldTf,
                )
                nextPageNumber = renderer.renderAllPages(doc, startPageNumber = nextPageNumber) + 1
            }
            FileOutputStream(outputFile).use { out ->
                doc.writeTo(out)
            }
        } finally {
            doc.close()
        }
        return outputFile
    }

    internal fun loadFont(context: Context, resId: Int, fallbackStyle: Int): Typeface {
        return runCatching {
            ResourcesCompat.getFont(context, resId)
        }.getOrNull() ?: Typeface.defaultFromStyle(fallbackStyle)
    }

    internal fun createQrBitmap(content: String, sizePx: Int = 180): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) COLOR_PRIMARY_DARK else COLOR_WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    private class InvoiceCanvasRenderer(
        private val data: InvoiceData,
        private val regularTf: Typeface,
        private val mediumTf: Typeface,
        private val boldTf: Typeface,
    ) {
        private val isFa = data.language == AppLanguage.FA
        private val dirHeuristic = if (isFa) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR
        private val startAlign = if (isFa) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_NORMAL

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            color = COLOR_BORDER
        }

        private fun textPaint(
            size: Float,
            color: Int = COLOR_TEXT,
            typeface: Typeface = regularTf,
        ) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            this.typeface = typeface
        }

        private fun formatMoney(amount: BigDecimal): String =
            CurrencyFormatter.format(amount, data.currencyCode, data.convertIrrToToman, data.language)

        private fun formatDigits(text: String): String =
            PersianNumbers.formatDigits(text, isFa)

        private fun buildLayout(
            text: String,
            paint: TextPaint,
            width: Float,
            alignment: Layout.Alignment = startAlign,
            rtlOverride: Boolean = isFa,
            lineSpacingMult: Float = 1.18f,
        ): StaticLayout {
            val safeWidth = width.toInt().coerceAtLeast(16)
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
                .setAlignment(alignment)
                .setTextDirection(if (rtlOverride) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
                .setIncludePad(false)
                .setLineSpacing(0f, lineSpacingMult)
                .build()
        }

        private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
        }

        fun renderAllPages(doc: PdfDocument, startPageNumber: Int = 1): Int {
            // Column widths (sum = CONTENT_WIDTH = 531f)
            val colIndexW = 34f
            val colQtyW = 46f
            val colUnitW = 104f
            val colTotalW = 108f
            val colNameW = CONTENT_WIDTH - colIndexW - colQtyW - colUnitW - colTotalW

            val footerReservedH = 74f
            val maxContentY = PAGE_HEIGHT - MARGIN - footerReservedH

            val pagesList = mutableListOf<PdfDocument.Page>()
            var pageNumber = startPageNumber
            var page = startNewPage(doc, pageNumber)
            pagesList.add(page)
            var canvas = page.canvas
            var y = drawFirstPageHeader(canvas)

            // Draw Seller & Customer info cards
            y = drawPartiesCards(canvas, y)
            y += 14f

            // Table header
            y = drawTableHeader(canvas, y, colIndexW, colNameW, colQtyW, colUnitW, colTotalW)

            val itemNamePaint = textPaint(9.2f, COLOR_TEXT, mediumTf)
            val skuPaint = textPaint(7.6f, COLOR_MUTED, regularTf)
            val numPaint = textPaint(8.8f, COLOR_TEXT, regularTf)
            val totalPaint = textPaint(9f, COLOR_TEXT, boldTf)

            if (data.lines.isEmpty()) {
                val emptyText = if (isFa) "هیچ قلم کالایی برای این سفارش ثبت نشده است." else "No line items recorded."
                val emptyLayout = buildLayout(emptyText, skuPaint, CONTENT_WIDTH - 24f, Layout.Alignment.ALIGN_CENTER)
                val rowH = emptyLayout.height + 24f
                fillPaint.color = COLOR_CARD_BG
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, fillPaint)
                strokePaint.color = COLOR_BORDER
                canvas.drawLine(MARGIN, y + rowH, PAGE_WIDTH - MARGIN, y + rowH, strokePaint)
                drawLayout(canvas, emptyLayout, MARGIN + 12f, y + 12f)
                y += rowH
            } else {
                data.lines.forEachIndexed { idx, row ->
                    val nameLayout = buildLayout(row.name, itemNamePaint, colNameW - 14f)
                    val skuLayout = if (row.sku.isNotBlank()) {
                        buildLayout("SKU: ${row.sku}", skuPaint, colNameW - 14f, rtlOverride = false)
                    } else null
                    val contentH = nameLayout.height + (skuLayout?.let { it.height + 3f } ?: 0f)
                    val rowH = (contentH + 16f).coerceAtLeast(32f)

                    if (y + rowH > maxContentY) {
                        pageNumber++
                        page = startNewPage(doc, pageNumber)
                        pagesList.add(page)
                        canvas = page.canvas
                        y = drawContinuationHeader(canvas)
                        y = drawTableHeader(canvas, y, colIndexW, colNameW, colQtyW, colUnitW, colTotalW)
                    }

                    // Alternating background
                    fillPaint.color = if (idx % 2 == 1) COLOR_ROW_ALT else COLOR_WHITE
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, fillPaint)

                    // Bottom hairline divider
                    strokePaint.color = COLOR_BORDER
                    strokePaint.strokeWidth = 0.6f
                    canvas.drawLine(MARGIN, y + rowH, PAGE_WIDTH - MARGIN, y + rowH, strokePaint)

                    // Compute RTL vs LTR column X coordinates
                    val cols = computeColumnBounds(colIndexW, colNameW, colQtyW, colUnitW, colTotalW)

                    // Index
                    val idxLayout = buildLayout(
                        formatDigits(row.index.toString()),
                        numPaint,
                        colIndexW - 4f,
                        Layout.Alignment.ALIGN_CENTER,
                    )
                    drawLayout(canvas, idxLayout, cols.indexX + 2f, y + (rowH - idxLayout.height) / 2f)

                    // Item Name + SKU
                    val textTop = y + (rowH - contentH) / 2f
                    drawLayout(canvas, nameLayout, cols.nameX + 7f, textTop)
                    if (skuLayout != null) {
                        val skuAlign = if (isFa) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
                        val skuAlignedLayout = buildLayout("SKU: ${row.sku}", skuPaint, colNameW - 14f, skuAlign, rtlOverride = false)
                        drawLayout(canvas, skuAlignedLayout, cols.nameX + 7f, textTop + nameLayout.height + 3f)
                    }

                    // Qty
                    val qtyLayout = buildLayout(
                        formatDigits(row.quantity.toString()),
                        numPaint,
                        colQtyW - 6f,
                        Layout.Alignment.ALIGN_CENTER,
                    )
                    drawLayout(canvas, qtyLayout, cols.qtyX + 3f, y + (rowH - qtyLayout.height) / 2f)

                    // Unit price
                    val unitLayout = buildLayout(
                        formatMoney(row.unitPrice),
                        numPaint,
                        colUnitW - 10f,
                        Layout.Alignment.ALIGN_CENTER,
                    )
                    drawLayout(canvas, unitLayout, cols.unitX + 5f, y + (rowH - unitLayout.height) / 2f)

                    // Row Total
                    val totalLayout = buildLayout(
                        formatMoney(row.total),
                        totalPaint,
                        colTotalW - 10f,
                        Layout.Alignment.ALIGN_CENTER,
                    )
                    drawLayout(canvas, totalLayout, cols.totalX + 5f, y + (rowH - totalLayout.height) / 2f)

                    y += rowH
                }
            }

            // Outer bottom border for table
            strokePaint.color = COLOR_PRIMARY
            strokePaint.strokeWidth = 1.2f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
            y += 16f

            // Estimate summary block height
            val summaryEstimatedH = estimateTotalsSectionHeight()
            if (y + summaryEstimatedH > maxContentY) {
                pageNumber++
                page = startNewPage(doc, pageNumber)
                pagesList.add(page)
                canvas = page.canvas
                y = drawContinuationHeader(canvas)
            }

            drawTotalsAndMetaSection(canvas, y)

            // Draw footers with accurate total page count by finishing pages?
            // Note: PdfDocument finishes pages sequentially, so we draw footers right before finishing!
            // If we want exact "Page X of Y", we pre-calculate totalPages OR simply finish cleanly.
            // Wait: in PdfDocument, we cannot draw back on an earlier page after finishPage().
            // So draw the clean footer on every page right before starting the next page!
            drawFooter(canvas, pageNumber, isLastPage = true)
            doc.finishPage(page)
            activePage = null
            return pageNumber
        }

        private var activePage: PdfDocument.Page? = null

        private fun startNewPage(doc: PdfDocument, pageNumber: Int): PdfDocument.Page {
            activePage?.let { prev ->
                drawFooter(prev.canvas, pageNumber - 1, isLastPage = false)
                doc.finishPage(prev)
            }
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val newPage = doc.startPage(info)
            activePage = newPage
            return newPage
        }

        private data class ColBounds(
            val indexX: Float,
            val nameX: Float,
            val qtyX: Float,
            val unitX: Float,
            val totalX: Float,
        )

        private fun computeColumnBounds(
            colIndexW: Float,
            colNameW: Float,
            colQtyW: Float,
            colUnitW: Float,
            colTotalW: Float,
        ): ColBounds {
            return if (isFa) {
                // RTL order from right to left: Index | Item | Qty | Unit | Total
                val indexX = PAGE_WIDTH - MARGIN - colIndexW
                val nameX = indexX - colNameW
                val qtyX = nameX - colQtyW
                val unitX = qtyX - colUnitW
                val totalX = MARGIN
                ColBounds(indexX, nameX, qtyX, unitX, totalX)
            } else {
                val indexX = MARGIN
                val nameX = indexX + colIndexW
                val qtyX = nameX + colNameW
                val unitX = qtyX + colQtyW
                val totalX = unitX + colUnitW
                ColBounds(indexX, nameX, qtyX, unitX, totalX)
            }
        }

        private fun drawFirstPageHeader(canvas: Canvas): Float {
            // Top rounded executive brand banner
            val bannerTop = MARGIN
            val bannerH = 88f
            val bannerRect = RectF(MARGIN, bannerTop, PAGE_WIDTH - MARGIN, bannerTop + bannerH)
            fillPaint.color = COLOR_PRIMARY
            canvas.drawRoundRect(bannerRect, 14f, 14f, fillPaint)

            // Subtle decorative mint accent bar at bottom edge of banner
            fillPaint.color = Color.rgb(14, 159, 110)
            canvas.drawRoundRect(
                RectF(MARGIN + 18f, bannerTop + bannerH - 4f, PAGE_WIDTH - MARGIN - 18f, bannerTop + bannerH),
                2f,
                2f,
                fillPaint,
            )

            // Split banner into Store Title side & Invoice Number/Meta side
            val metaBoxW = 190f
            val titleBoxW = CONTENT_WIDTH - metaBoxW - 44f

            val titleX = if (isFa) PAGE_WIDTH - MARGIN - 20f - titleBoxW else MARGIN + 20f
            val metaX = if (isFa) MARGIN + 18f else PAGE_WIDTH - MARGIN - 18f - metaBoxW

            val storeTitlePaint = textPaint(16.5f, COLOR_WHITE, boldTf)
            val subtitlePaint = textPaint(9.5f, Color.rgb(225, 214, 246), mediumTf)
            val invoiceTypeText = data.invoiceTitle
            val storeLayout = buildLayout(data.sellerName, storeTitlePaint, titleBoxW)
            val subLayout = buildLayout(
                if (data.sellerWebsite.isNotBlank()) "$invoiceTypeText  •  ${data.sellerWebsite}" else invoiceTypeText,
                subtitlePaint,
                titleBoxW,
            )
            val titleBlockH = storeLayout.height + 5f + subLayout.height
            val titleY = bannerTop + (bannerH - titleBlockH) / 2f - 1f
            drawLayout(canvas, storeLayout, titleX, titleY)
            drawLayout(canvas, subLayout, titleX, titleY + storeLayout.height + 5f)

            // Inner frosted pill for Invoice # / Date / Status
            val metaRect = RectF(metaX, bannerTop + 12f, metaX + metaBoxW, bannerTop + bannerH - 14f)
            fillPaint.color = Color.argb(46, 255, 255, 255)
            canvas.drawRoundRect(metaRect, 10f, 10f, fillPaint)

            val numLabelPaint = textPaint(11.5f, COLOR_WHITE, boldTf)
            val metaDetailPaint = textPaint(8.1f, Color.rgb(240, 234, 252), regularTf)
            val invNumText = if (isFa) {
                "شماره فاکتور: #${formatDigits(data.orderNumber)}"
            } else {
                "Invoice #${data.orderNumber}"
            }

            val numL = buildLayout(invNumText, numLabelPaint, metaBoxW - 18f, Layout.Alignment.ALIGN_CENTER)
            val dateL = buildLayout(data.dateLabel, metaDetailPaint, metaBoxW - 18f, Layout.Alignment.ALIGN_CENTER)
            val statL = if (data.showStatus) {
                val statusText = if (isFa) "وضعیت: ${data.statusLabel}" else "Status: ${data.statusLabel}"
                buildLayout(statusText, metaDetailPaint, metaBoxW - 18f, Layout.Alignment.ALIGN_CENTER)
            } else null
            val metaH = numL.height + dateL.height + (statL?.let { it.height + 3f } ?: 0f) + 3f
            var my = metaRect.top + (metaRect.height() - metaH) / 2f
            drawLayout(canvas, numL, metaRect.left + 9f, my); my += numL.height + 3f
            drawLayout(canvas, dateL, metaRect.left + 9f, my); my += dateL.height + 3f
            if (statL != null) drawLayout(canvas, statL, metaRect.left + 9f, my)

            return bannerTop + bannerH + 14f
        }

        private fun drawContinuationHeader(canvas: Canvas): Float {
            val top = MARGIN
            val barH = 34f
            fillPaint.color = COLOR_PRIMARY_SOFT
            canvas.drawRoundRect(RectF(MARGIN, top, PAGE_WIDTH - MARGIN, top + barH), 8f, 8f, fillPaint)
            val label = if (isFa) {
                "ادامه فاکتور #${formatDigits(data.orderNumber)} — ${data.sellerName}"
            } else {
                "Invoice #${data.orderNumber} (cont.) — ${data.sellerName}"
            }
            val p = textPaint(9.5f, COLOR_PRIMARY_DARK, boldTf)
            val l = buildLayout(label, p, CONTENT_WIDTH - 24f)
            drawLayout(canvas, l, MARGIN + 12f, top + (barH - l.height) / 2f)
            return top + barH + 12f
        }

        private fun drawPartiesCards(canvas: Canvas, startY: Float): Float {
            val gap = 12f
            val cardW = (CONTENT_WIDTH - gap) / 2f
            val sellerX = if (isFa) PAGE_WIDTH - MARGIN - cardW else MARGIN
            val customerX = if (isFa) MARGIN else MARGIN + cardW + gap

            val sellerLines = buildList {
                add(data.sellerName)
                if (data.sellerPhone.isNotBlank()) add((if (isFa) "تلفن: " else "Phone: ") + formatDigits(data.sellerPhone))
                if (data.sellerAddress.isNotBlank()) add((if (isFa) "آدرس: " else "Address: ") + data.sellerAddress)
                if (data.sellerPostalCode.isNotBlank()) add((if (isFa) "کد پستی: " else "Postal Code: ") + formatDigits(data.sellerPostalCode))
                if (data.sellerTaxId.isNotBlank()) add((if (isFa) "کد اقتصادی / شناسه ملی: " else "Tax ID: ") + formatDigits(data.sellerTaxId))
                if (data.sellerWebsite.isNotBlank()) add((if (isFa) "وب‌سایت: " else "Website: ") + data.sellerWebsite)
            }

            val customerLines = buildList {
                add(data.customerName)
                if (data.customerPhone.isNotBlank()) add((if (isFa) "تلفن: " else "Phone: ") + formatDigits(data.customerPhone))
                if (data.customerEmail.isNotBlank()) add((if (isFa) "ایمیل: " else "Email: ") + data.customerEmail)
                if (data.billingAddress.isNotBlank()) add((if (isFa) "نشانی: " else "Address: ") + data.billingAddress)
                if (!data.shippingAddress.isNullOrBlank()) {
                    add((if (isFa) "نشانی ارسال: " else "Shipping: ") + data.shippingAddress)
                }
            }

            val headingPaint = textPaint(8.6f, COLOR_PRIMARY, boldTf)
            val bodyBoldPaint = textPaint(9.4f, COLOR_TEXT, boldTf)
            val bodyPaint = textPaint(8.3f, COLOR_MUTED, regularTf)

            fun measureCardHeight(lines: List<String>): Float {
                var h = 28f // top padding + heading
                lines.forEachIndexed { i, txt ->
                    val p = if (i == 0) bodyBoldPaint else bodyPaint
                    val l = buildLayout(txt, p, cardW - 24f)
                    h += l.height + 3.5f
                }
                return (h + 10f).coerceAtLeast(86f)
            }

            val cardH = maxOf(measureCardHeight(sellerLines), measureCardHeight(customerLines))

            fun drawCard(x: Float, title: String, lines: List<String>) {
                val rect = RectF(x, startY, x + cardW, startY + cardH)
                fillPaint.color = COLOR_CARD_BG
                canvas.drawRoundRect(rect, 10f, 10f, fillPaint)
                strokePaint.color = COLOR_BORDER
                strokePaint.strokeWidth = 0.8f
                canvas.drawRoundRect(rect, 10f, 10f, strokePaint)

                // Accent pill bar on inner top
                val hL = buildLayout(title, headingPaint, cardW - 24f)
                var cy = startY + 10f
                drawLayout(canvas, hL, x + 12f, cy)
                cy += hL.height + 5f

                strokePaint.color = COLOR_BORDER
                strokePaint.strokeWidth = 0.5f
                canvas.drawLine(x + 12f, cy, x + cardW - 12f, cy, strokePaint)
                cy += 6f

                lines.forEachIndexed { i, txt ->
                    val p = if (i == 0) bodyBoldPaint else bodyPaint
                    val l = buildLayout(txt, p, cardW - 24f)
                    drawLayout(canvas, l, x + 12f, cy)
                    cy += l.height + 3.5f
                }
            }

            drawCard(sellerX, if (isFa) "مشخصات فروشنده" else "SELLER DETAILS", sellerLines)
            drawCard(customerX, if (isFa) "مشخصات خریدار" else "CUSTOMER DETAILS", customerLines)

            return startY + cardH
        }

        private fun drawTableHeader(
            canvas: Canvas,
            y: Float,
            colIndexW: Float,
            colNameW: Float,
            colQtyW: Float,
            colUnitW: Float,
            colTotalW: Float,
        ): Float {
            val h = 28f
            val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + h)
            fillPaint.color = COLOR_PRIMARY
            canvas.drawRoundRect(rect, 6f, 6f, fillPaint)
            // Square off bottom corners neatly
            canvas.drawRect(MARGIN, y + h - 8f, PAGE_WIDTH - MARGIN, y + h, fillPaint)

            val hp = textPaint(8.6f, COLOR_WHITE, boldTf)
            val cols = computeColumnBounds(colIndexW, colNameW, colQtyW, colUnitW, colTotalW)

            val headers = if (isFa) {
                listOf("ردیف", "شرح کالا / محصول", "تعداد", "قیمت واحد", "مبلغ کل")
            } else {
                listOf("#", "Item Description", "Qty", "Unit Price", "Total")
            }

            fun put(text: String, x: Float, w: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER) {
                val l = buildLayout(text, hp, w - 6f, align)
                drawLayout(canvas, l, x + 3f, y + (h - l.height) / 2f)
            }

            put(headers[0], cols.indexX, colIndexW)
            put(headers[1], cols.nameX, colNameW, Layout.Alignment.ALIGN_NORMAL)
            put(headers[2], cols.qtyX, colQtyW)
            put(headers[3], cols.unitX, colUnitW)
            put(headers[4], cols.totalX, colTotalW)

            return y + h
        }

        private fun estimateTotalsSectionHeight(): Float {
            var rows = 2 // subtotal + grand total
            if (data.discountTotal > BigDecimal.ZERO) rows++
            if (data.shippingTotal > BigDecimal.ZERO) rows++
            if (data.taxTotal > BigDecimal.ZERO) rows++
            if (data.refundedTotal > BigDecimal.ZERO) rows += 2
            return (rows * 24f + 46f).coerceAtLeast(130f)
        }

        private fun drawTotalsAndMetaSection(canvas: Canvas, startY: Float) {
            val gap = 14f
            val totalsW = 248f
            val metaW = CONTENT_WIDTH - totalsW - gap

            // In RTL Persian, place Totals card on the LEFT (visual end of row) and Meta on the RIGHT
            val totalsX = if (isFa) MARGIN else PAGE_WIDTH - MARGIN - totalsW
            val metaX = if (isFa) MARGIN + totalsW + gap else MARGIN

            // Build totals rows
            data class SumRow(val label: String, val value: String, val color: Int = COLOR_TEXT, val isGrand: Boolean = false)
            val rows = buildList {
                add(SumRow(if (isFa) "جمع اقلام" else "Subtotal", formatMoney(data.subtotal)))
                if (data.discountTotal > BigDecimal.ZERO) {
                    add(SumRow(if (isFa) "تخفیف" else "Discount", "-${formatMoney(data.discountTotal)}", COLOR_SUCCESS))
                }
                if (data.shippingTotal > BigDecimal.ZERO) {
                    add(SumRow(if (isFa) "هزینه ارسال" else "Shipping", formatMoney(data.shippingTotal)))
                }
                if (data.taxTotal > BigDecimal.ZERO) {
                    add(SumRow(if (isFa) "مالیات / عوارض" else "Tax", formatMoney(data.taxTotal)))
                }
                add(
                    SumRow(
                        label = if (isFa) "جمع کل فاکتور" else "Grand Total",
                        value = formatMoney(data.grandTotal),
                        color = COLOR_PRIMARY_DARK,
                        isGrand = data.refundedTotal <= BigDecimal.ZERO,
                    )
                )
                if (data.refundedTotal > BigDecimal.ZERO) {
                    add(SumRow(if (isFa) "مبلغ بازپرداخت‌شده" else "Refunded", "-${formatMoney(data.refundedTotal)}", COLOR_ERROR))
                    add(
                        SumRow(
                            label = if (isFa) "مبلغ خالص پرداختی" else "Net Payable",
                            value = formatMoney(data.netPayable),
                            color = COLOR_PRIMARY_DARK,
                            isGrand = true,
                        )
                    )
                }
            }

            // Compute exact totals box height
            val rowH = 22f
            val grandH = 30f
            val totalsH = rows.sumOf { (if (it.isGrand) grandH else rowH).toDouble() }.toFloat() + 20f

            // Totals Card
            val totalsRect = RectF(totalsX, startY, totalsX + totalsW, startY + totalsH)
            fillPaint.color = COLOR_CARD_BG
            canvas.drawRoundRect(totalsRect, 10f, 10f, fillPaint)
            strokePaint.color = COLOR_BORDER
            strokePaint.strokeWidth = 0.8f
            canvas.drawRoundRect(totalsRect, 10f, 10f, strokePaint)

            var ty = startY + 10f
            rows.forEachIndexed { idx, row ->
                val currentH = if (row.isGrand) grandH else rowH
                if (row.isGrand) {
                    fillPaint.color = COLOR_PRIMARY_SOFT
                    canvas.drawRoundRect(
                        RectF(totalsX + 6f, ty + 2f, totalsX + totalsW - 6f, ty + currentH - 2f),
                        7f,
                        7f,
                        fillPaint,
                    )
                } else if (idx > 0) {
                    strokePaint.color = COLOR_BORDER
                    strokePaint.strokeWidth = 0.5f
                    canvas.drawLine(totalsX + 12f, ty, totalsX + totalsW - 12f, ty, strokePaint)
                }

                val labelP = textPaint(if (row.isGrand) 9.8f else 8.8f, if (row.isGrand) COLOR_PRIMARY_DARK else COLOR_MUTED, if (row.isGrand) boldTf else regularTf)
                val valP = textPaint(if (row.isGrand) 10.2f else 9f, row.color, if (row.isGrand) boldTf else mediumTf)

                val halfW = (totalsW - 28f) / 2f
                val lblX = if (isFa) totalsX + totalsW - 14f - halfW else totalsX + 14f
                val valX = if (isFa) totalsX + 14f else totalsX + totalsW - 14f - halfW

                val lblL = buildLayout(row.label, labelP, halfW, Layout.Alignment.ALIGN_NORMAL)
                val valL = buildLayout(row.value, valP, halfW, Layout.Alignment.ALIGN_OPPOSITE)

                drawLayout(canvas, lblL, lblX, ty + (currentH - lblL.height) / 2f)
                drawLayout(canvas, valL, valX, ty + (currentH - valL.height) / 2f)
                ty += currentH
            }

            // Payment / Shipping / Customer Note Card
            val metaLines = buildList {
                if (data.paymentMethod.isNotBlank()) {
                    add((if (isFa) "روش پرداخت: " else "Payment Method: ") to data.paymentMethod)
                }
                if (data.shippingMethod.isNotBlank()) {
                    add((if (isFa) "روش ارسال: " else "Shipping Method: ") to data.shippingMethod)
                }
                if (data.customerNote.isNotBlank()) {
                    add((if (isFa) "یادداشت مشتری: " else "Customer Note: ") to data.customerNote)
                }
            }

            if (metaLines.isNotEmpty()) {
                val headP = textPaint(8.6f, COLOR_PRIMARY, boldTf)
                val kP = textPaint(8.2f, COLOR_MUTED, mediumTf)
                val vP = textPaint(8.5f, COLOR_TEXT, regularTf)

                var mh = 28f
                metaLines.forEach { (k, v) ->
                    mh += buildLayout("$k$v", vP, metaW - 24f).height + 5f
                }
                mh = (mh + 10f).coerceAtLeast(totalsH)

                val metaRect = RectF(metaX, startY, metaX + metaW, startY + mh)
                fillPaint.color = COLOR_WHITE
                canvas.drawRoundRect(metaRect, 10f, 10f, fillPaint)
                strokePaint.color = COLOR_BORDER
                strokePaint.strokeWidth = 0.8f
                canvas.drawRoundRect(metaRect, 10f, 10f, strokePaint)

                var my = startY + 10f
                val headL = buildLayout(if (isFa) "جزئیات پرداخت و ارسال" else "PAYMENT & SHIPPING", headP, metaW - 24f)
                drawLayout(canvas, headL, metaX + 12f, my)
                my += headL.height + 6f

                metaLines.forEach { (k, v) ->
                    val kl = buildLayout(k, kP, metaW - 24f)
                    val vl = buildLayout(v, vP, metaW - 24f)
                    drawLayout(canvas, kl, metaX + 12f, my)
                    my += kl.height + 1f
                    drawLayout(canvas, vl, metaX + 12f, my)
                    my += vl.height + 6f
                }
            }
        }

        private fun drawFooter(canvas: Canvas, pageNumber: Int, isLastPage: Boolean) {
            val footerTop = PAGE_HEIGHT - MARGIN - 62f
            strokePaint.color = COLOR_BORDER
            strokePaint.strokeWidth = 0.8f
            canvas.drawLine(MARGIN, footerTop, PAGE_WIDTH - MARGIN, footerTop, strokePaint)

            val qrSize = 48f
            val qrBmp = if (isLastPage && data.showQrCode && data.sellerQrUrl.isNotBlank()) {
                createQrBitmap(data.sellerQrUrl, 160)
            } else null

            if (qrBmp != null) {
                val qrX = if (isFa) MARGIN else PAGE_WIDTH - MARGIN - qrSize
                val qrRect = RectF(qrX, footerTop + 8f, qrX + qrSize, footerTop + 8f + qrSize)
                canvas.drawBitmap(qrBmp, null, qrRect, null)
                qrBmp.recycle()
            }

            val textW = if (qrBmp != null) CONTENT_WIDTH - qrSize - 18f else CONTENT_WIDTH
            val textX = if (isFa && qrBmp != null) MARGIN + qrSize + 18f else MARGIN

            val noteP = textPaint(8.8f, COLOR_PRIMARY_DARK, mediumTf)
            val subP = textPaint(7.6f, COLOR_MUTED, regularTf)

            val noteLayout = buildLayout(data.footerNote, noteP, textW)
            drawLayout(canvas, noteLayout, textX, footerTop + 12f)

            val pageLabel = if (isFa) {
                "صفحه ${formatDigits(pageNumber.toString())}  •  ${data.sellerName}"
            } else {
                "Page $pageNumber  •  ${data.sellerName}"
            }
            val subText = if (qrBmp != null && data.sellerWebsite.isNotBlank()) {
                val scanHint = if (isFa) "برای بازدید از فروشگاه اسکن کنید" else "Scan to visit store"
                "$pageLabel  •  $scanHint (${data.sellerWebsite})"
            } else {
                pageLabel
            }
            val subLayout = buildLayout(subText, subP, textW)
            drawLayout(canvas, subLayout, textX, footerTop + 12f + noteLayout.height + 5f)
        }
    }
}
