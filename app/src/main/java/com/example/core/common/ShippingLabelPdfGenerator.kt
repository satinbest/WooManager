package com.example.core.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Order
import com.example.domain.model.StoreConnection
import java.io.File
import java.io.FileOutputStream
import java.time.ZoneId

enum class BulkPdfMode(
    val labelFa: String,
    val labelEn: String,
    val filePrefix: String,
) {
    INVOICES_A4("فاکتورها (A4)", "Invoices (A4)", "Invoices"),
    LABELS_A6("برچسب پستی (A6)", "Shipping Labels (A6)", "Labels-A6"),
    LABELS_A4_FOUR_UP("برچسب ۴تایی (A4)", "4-up Labels (A4)", "Labels-4up-A4"),
}

data class ShippingLabelData(
    val orderNumber: String,
    val dateLabel: String,
    val senderName: String,
    val senderPhone: String,
    val senderAddress: String,
    val senderPostalCode: String,
    val recipientName: String,
    val recipientPhone: String,
    val recipientAddress: String,
    val recipientPostalCode: String,
    val shippingMethod: String,
    val itemCount: Int,
    val trackingCode: String,
    val isCod: Boolean,
    val codAmountText: String,
    val customerNote: String,
    val qrContent: String,
    val language: AppLanguage,
)

data class LabelCellBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

data class LabelPlacement(
    val label: ShippingLabelData,
    val cell: LabelCellBounds,
    val translateX: Float,
    val translateY: Float,
    val scale: Float,
)

data class LabelPagePlan(
    val pageNumber: Int,
    val width: Int,
    val height: Int,
    val placements: List<LabelPlacement>,
    val drawCutGuides: Boolean,
)

data class CutGuideLines(
    val midX: Float,
    val midY: Float,
    val inset: Float,
)

/**
 * Generates crisp Persian RTL & English LTR shipping label PDFs in both
 * single-label A6 (105x148mm) and 4-up A4 (2x2 grid with dashed cut guides) formats,
 * using bundled Vazirmatn fonts and StaticLayout shaping.
 */
object ShippingLabelPdfGenerator {
    // A6 at 72 DPI (~105mm x 148mm)
    const val A6_WIDTH = 298
    const val A6_HEIGHT = 420

    // A4 at 72 DPI (~210mm x 297mm)
    const val A4_WIDTH = InvoicePdfGenerator.PAGE_WIDTH
    const val A4_HEIGHT = InvoicePdfGenerator.PAGE_HEIGHT

    private const val COLOR_PRIMARY = 0xFF4F2D7F.toInt()
    private const val COLOR_PRIMARY_DARK = 0xFF281047.toInt()
    private const val COLOR_PRIMARY_SOFT = 0xFFEDE7F6.toInt()
    private const val COLOR_TEXT = 0xFF1A1625.toInt()
    private const val COLOR_MUTED = 0xFF5B536A.toInt()
    private const val COLOR_CARD_BG = 0xFFF8F7FB.toInt()
    private const val COLOR_BORDER = 0xFFC8BFD8.toInt()
    private const val COLOR_GUIDE = 0xFF9F96B0.toInt()
    private const val COLOR_COD_BG = 0xFFFFF3E0.toInt()
    private const val COLOR_COD_TEXT = 0xFFB45309.toInt()
    private const val COLOR_WHITE = 0xFFFFFFFF.toInt()

    fun sanitizeBulkFileName(prefix: String, count: Int): String {
        val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "-").trim('-').ifBlank { "Orders" }
        return "$safePrefix-$count-orders.pdf"
    }

    /**
     * Computes 4 cell bounds for a 2x2 grid on an A4 page.
     * In RTL (Persian), slots fill Top-Right, Top-Left, Bottom-Right, Bottom-Left.
     */
    fun computeFourUpCells(
        pageWidth: Float = A4_WIDTH.toFloat(),
        pageHeight: Float = A4_HEIGHT.toFloat(),
        outerMargin: Float = 16f,
        gutter: Float = 16f,
        isRtl: Boolean = true,
    ): List<LabelCellBounds> {
        val cellW = (pageWidth - outerMargin * 2f - gutter) / 2f
        val cellH = (pageHeight - outerMargin * 2f - gutter) / 2f
        val leftCol = outerMargin
        val rightCol = outerMargin + cellW + gutter
        val topRow = outerMargin
        val bottomRow = outerMargin + cellH + gutter
        val cols = if (isRtl) listOf(rightCol, leftCol) else listOf(leftCol, rightCol)
        return buildList {
            for (rowTop in listOf(topRow, bottomRow)) {
                for (colLeft in cols) {
                    add(
                        LabelCellBounds(
                            left = colLeft,
                            top = rowTop,
                            right = colLeft + cellW,
                            bottom = rowTop + cellH,
                        )
                    )
                }
            }
        }
    }

    fun buildLabelData(
        order: Order,
        store: StoreConnection?,
        sellerProfile: InvoiceSellerProfile,
        calendarType: CalendarType,
        language: AppLanguage,
        convertIrrToToman: Boolean,
    ): ShippingLabelData {
        val isFa = language == AppLanguage.FA
        val zoneId = runCatching { ZoneId.of(store?.timezone ?: "UTC") }
            .getOrDefault(ZoneId.systemDefault())
        val formattedDate = JalaliCalendar.formatDateTime(order.dateCreated, zoneId, calendarType, language)

        val useShipping = order.shipping.address1.isNotBlank() ||
            order.shipping.city.isNotBlank() ||
            order.shipping.postcode.isNotBlank()
        val dest = if (useShipping) order.shipping else order.billing
        val recipientName = dest.fullName.ifBlank { order.customerDisplayName }
        val recipientPhone = dest.phone.ifBlank { order.billing.phone }.trim()
        val recipientAddress = dest.formatLocalized(isFa)
            .ifBlank { order.billing.formatLocalized(isFa) }
        val recipientPostalCode = dest.postcode.ifBlank { order.billing.postcode }.trim()

        val isCod = order.paymentMethod.equals("cod", ignoreCase = true) ||
            order.paymentMethodTitle.contains("محل", ignoreCase = true) ||
            order.paymentMethodTitle.contains("cash on delivery", ignoreCase = true)
        val currency = order.currency.ifBlank { store?.currencyCode ?: "IRR" }
        val codAmountText = if (isCod) {
            CurrencyFormatter.format(order.total, currency, convertIrrToToman, language)
        } else ""

        val orderNum = order.number.ifBlank { order.id.toString() }
        val qrContent = order.trackingCode.ifBlank {
            val base = store?.baseUrl.orEmpty().trim().trimEnd('/')
            if (base.startsWith("https://", ignoreCase = true)) "$base/?order=$orderNum" else orderNum
        }

        return ShippingLabelData(
            orderNumber = orderNum,
            dateLabel = formattedDate,
            senderName = sellerProfile.name.ifBlank { store?.name.orEmpty() }
                .ifBlank { if (isFa) "فروشگاه" else "Store" },
            senderPhone = sellerProfile.phone.trim(),
            senderAddress = sellerProfile.address.trim(),
            senderPostalCode = sellerProfile.postalCode.trim(),
            recipientName = recipientName,
            recipientPhone = recipientPhone,
            recipientAddress = recipientAddress,
            recipientPostalCode = recipientPostalCode,
            shippingMethod = order.shippingMethodTitle.trim(),
            itemCount = order.lineItems.sumOf { it.quantity.coerceAtLeast(1) },
            trackingCode = order.trackingCode.trim(),
            isCod = isCod,
            codAmountText = codAmountText,
            customerNote = order.customerNote.trim(),
            qrContent = qrContent,
            language = language,
        )
    }

    fun computeFourUpCutGuides(
        pageWidth: Float = A4_WIDTH.toFloat(),
        pageHeight: Float = A4_HEIGHT.toFloat(),
        inset: Float = 8f,
    ): CutGuideLines = CutGuideLines(
        midX = pageWidth / 2f,
        midY = pageHeight / 2f,
        inset = inset,
    )

    fun computeLabelPlacement(
        label: ShippingLabelData,
        cell: LabelCellBounds,
        sourceWidth: Float = A6_WIDTH.toFloat(),
        sourceHeight: Float = A6_HEIGHT.toFloat(),
    ): LabelPlacement {
        val scale = minOf(cell.width / sourceWidth, cell.height / sourceHeight)
        val dx = (cell.width - sourceWidth * scale) / 2f
        val dy = (cell.height - sourceHeight * scale) / 2f
        return LabelPlacement(
            label = label,
            cell = cell,
            translateX = cell.left + dx,
            translateY = cell.top + dy,
            scale = scale,
        )
    }

    fun planLabelPages(
        labels: List<ShippingLabelData>,
        fourUpA4: Boolean,
    ): List<LabelPagePlan> {
        require(labels.isNotEmpty()) { "At least one shipping label is required" }
        return if (fourUpA4) {
            val isRtl = labels.first().language == AppLanguage.FA
            val cells = computeFourUpCells(isRtl = isRtl)
            labels.chunked(4).mapIndexed { sheetIdx, sheetLabels ->
                LabelPagePlan(
                    pageNumber = sheetIdx + 1,
                    width = A4_WIDTH,
                    height = A4_HEIGHT,
                    placements = sheetLabels.mapIndexed { slotIdx, label ->
                        computeLabelPlacement(label, cells[slotIdx])
                    },
                    drawCutGuides = true,
                )
            }
        } else {
            val fullA6Cell = LabelCellBounds(0f, 0f, A6_WIDTH.toFloat(), A6_HEIGHT.toFloat())
            labels.mapIndexed { idx, label ->
                LabelPagePlan(
                    pageNumber = idx + 1,
                    width = A6_WIDTH,
                    height = A6_HEIGHT,
                    placements = listOf(
                        LabelPlacement(
                            label = label,
                            cell = fullA6Cell,
                            translateX = 0f,
                            translateY = 0f,
                            scale = 1f,
                        )
                    ),
                    drawCutGuides = false,
                )
            }
        }
    }

    fun generateLabelsPdfFile(
        context: Context,
        labels: List<ShippingLabelData>,
        fourUpA4: Boolean,
        fileName: String = sanitizeBulkFileName(
            if (fourUpA4) BulkPdfMode.LABELS_A4_FOUR_UP.filePrefix else BulkPdfMode.LABELS_A6.filePrefix,
            labels.size,
        ),
    ): File {
        val pagePlans = planLabelPages(labels, fourUpA4)
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(25)?.forEach {
            runCatching { it.delete() }
        }
        val safeName = InvoicePdfGenerator.sanitizePdfFileName(fileName, "Labels.pdf")
        val outputFile = File(dir, safeName)

        val regularTf = InvoicePdfGenerator.loadFont(context, R.font.vazirmatn_regular, Typeface.NORMAL)
        val mediumTf = InvoicePdfGenerator.loadFont(context, R.font.vazirmatn_medium, Typeface.NORMAL)
        val boldTf = InvoicePdfGenerator.loadFont(context, R.font.vazirmatn_bold, Typeface.BOLD)

        val renderer = ShippingLabelRenderer(regularTf, mediumTf, boldTf)
        val doc = PdfDocument()
        try {
            pagePlans.forEach { plan ->
                val pageInfo = PdfDocument.PageInfo.Builder(plan.width, plan.height, plan.pageNumber).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                if (plan.drawCutGuides) {
                    drawFourUpCutGuides(canvas)
                }
                plan.placements.forEach { placement ->
                    if (placement.scale == 1f && placement.translateX == 0f && placement.translateY == 0f) {
                        renderer.drawSingleA6Label(canvas, placement.label)
                    } else {
                        canvas.save()
                        canvas.translate(placement.translateX, placement.translateY)
                        canvas.scale(placement.scale, placement.scale)
                        renderer.drawSingleA6Label(canvas, placement.label)
                        canvas.restore()
                    }
                }
                doc.finishPage(page)
            }
            FileOutputStream(outputFile).use { out ->
                doc.writeTo(out)
            }
        } finally {
            doc.close()
        }
        return outputFile
    }

    private fun drawFourUpCutGuides(canvas: Canvas) {
        val guides = computeFourUpCutGuides()
        val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
            color = COLOR_GUIDE
            pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        canvas.drawLine(guides.midX, guides.inset, guides.midX, A4_HEIGHT - guides.inset, guidePaint)
        canvas.drawLine(guides.inset, guides.midY, A4_WIDTH - guides.inset, guides.midY, guidePaint)
    }

    private class ShippingLabelRenderer(
        private val regularTf: Typeface,
        private val mediumTf: Typeface,
        private val boldTf: Typeface,
    ) {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }

        private fun textPaint(size: Float, color: Int = COLOR_TEXT, tf: Typeface = regularTf) =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = tf
            }

        private fun buildLayout(
            text: String,
            paint: TextPaint,
            width: Float,
            isFa: Boolean,
            alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
            rtlOverride: Boolean = isFa,
            lineSpacingMult: Float = 1.16f,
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

        fun drawSingleA6Label(canvas: Canvas, data: ShippingLabelData) {
            val isFa = data.language == AppLanguage.FA
            fun digits(s: String) = PersianNumbers.formatDigits(s, isFa)

            val pad = 12f
            val innerW = A6_WIDTH - pad * 2f

            // White background + outer rounded border
            fillPaint.color = COLOR_WHITE
            canvas.drawRect(0f, 0f, A6_WIDTH.toFloat(), A6_HEIGHT.toFloat(), fillPaint)

            val outerRect = RectF(6f, 6f, A6_WIDTH - 6f, A6_HEIGHT - 6f)
            strokePaint.color = COLOR_PRIMARY
            strokePaint.strokeWidth = 1.3f
            strokePaint.pathEffect = null
            canvas.drawRoundRect(outerRect, 10f, 10f, strokePaint)

            // 1. Header bar
            val headerH = 44f
            val headerRect = RectF(10f, 10f, A6_WIDTH - 10f, 10f + headerH)
            fillPaint.color = COLOR_PRIMARY
            canvas.drawRoundRect(headerRect, 8f, 8f, fillPaint)

            val orderNumText = "#${digits(data.orderNumber)}"
            val pillW = 78f
            val pillX = if (isFa) headerRect.left + 6f else headerRect.right - 6f - pillW
            val titleX = if (isFa) pillX + pillW + 8f else headerRect.left + 8f
            val titleW = headerRect.width() - pillW - 22f

            val titleLayout = buildLayout(
                data.senderName,
                textPaint(10.5f, COLOR_WHITE, boldTf),
                titleW,
                isFa,
            )
            val subLayout = buildLayout(
                if (isFa) "برچسب ارسال پستی" else "Shipping Label",
                textPaint(7.2f, Color.rgb(225, 214, 246), mediumTf),
                titleW,
                isFa,
            )
            val titleBlockH = titleLayout.height + 2f + subLayout.height
            val titleTop = headerRect.top + (headerH - titleBlockH) / 2f
            drawLayout(canvas, titleLayout, titleX, titleTop)
            drawLayout(canvas, subLayout, titleX, titleTop + titleLayout.height + 2f)

            val pillRect = RectF(pillX, headerRect.top + 8f, pillX + pillW, headerRect.bottom - 8f)
            fillPaint.color = Color.argb(56, 255, 255, 255)
            canvas.drawRoundRect(pillRect, 6f, 6f, fillPaint)
            val numLayout = buildLayout(
                orderNumText,
                textPaint(10f, COLOR_WHITE, boldTf),
                pillW - 8f,
                isFa,
                alignment = Layout.Alignment.ALIGN_CENTER,
                rtlOverride = false,
            )
            drawLayout(canvas, numLayout, pillRect.left + 4f, pillRect.top + (pillRect.height() - numLayout.height) / 2f)

            var y = headerRect.bottom + 9f

            // 2. Sender box (compact)
            val senderHeading = if (isFa) "فرستنده" else "FROM (SENDER)"
            val senderLines = buildList {
                add(data.senderName)
                if (data.senderAddress.isNotBlank()) add(data.senderAddress)
                val phoneAndPost = buildList {
                    if (data.senderPhone.isNotBlank()) add((if (isFa) "تلفن: " else "Tel: ") + digits(data.senderPhone))
                    if (data.senderPostalCode.isNotBlank()) add((if (isFa) "کد پستی: " else "Postal: ") + digits(data.senderPostalCode))
                }.joinToString("  •  ")
                if (phoneAndPost.isNotBlank()) add(phoneAndPost)
            }
            y = drawSectionBox(
                canvas = canvas,
                top = y,
                left = pad,
                width = innerW,
                heading = senderHeading,
                lines = senderLines,
                isFa = isFa,
                fillBg = COLOR_CARD_BG,
                borderColor = COLOR_BORDER,
                headingColor = COLOR_PRIMARY,
                nameSize = 8.4f,
                bodySize = 7.4f,
            )

            y += 9f

            // 3. Dashed divider
            strokePaint.color = COLOR_BORDER
            strokePaint.strokeWidth = 0.8f
            strokePaint.pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
            canvas.drawLine(pad, y, A6_WIDTH - pad, y, strokePaint)
            strokePaint.pathEffect = null
            y += 9f

            // 4. Recipient box (prominent!)
            val recipHeading = if (isFa) "گیرنده" else "TO (RECIPIENT)"
            val recipTop = y
            val recipNameL = buildLayout(data.recipientName, textPaint(11.5f, COLOR_TEXT, boldTf), innerW - 18f, isFa)
            val recipPhoneL = if (data.recipientPhone.isNotBlank()) {
                buildLayout(
                    "${if (isFa) "تلفن: " else "Tel: "}${digits(data.recipientPhone)}",
                    textPaint(9.2f, COLOR_PRIMARY_DARK, boldTf),
                    innerW - 18f,
                    isFa,
                )
            } else null
            val recipAddrL = if (data.recipientAddress.isNotBlank()) {
                buildLayout(data.recipientAddress, textPaint(8.6f, COLOR_TEXT, mediumTf), innerW - 18f, isFa)
            } else null
            val recipPostalL = if (data.recipientPostalCode.isNotBlank()) {
                buildLayout(
                    "${if (isFa) "کد پستی: " else "Postal Code: "}${digits(data.recipientPostalCode)}",
                    textPaint(9.4f, COLOR_PRIMARY_DARK, boldTf),
                    innerW - 26f,
                    isFa,
                )
            } else null

            val headL = buildLayout(recipHeading, textPaint(7.6f, COLOR_PRIMARY, boldTf), innerW - 18f, isFa)
            var estRecipH = 8f + headL.height + 4f + 4f + recipNameL.height + 5f
            if (recipPhoneL != null) estRecipH += recipPhoneL.height + 4f
            if (recipAddrL != null) estRecipH += recipAddrL.height + 5f
            if (recipPostalL != null) estRecipH += recipPostalL.height + 14f
            estRecipH += 8f

            val recipRect = RectF(pad, recipTop, pad + innerW, recipTop + estRecipH)
            fillPaint.color = COLOR_WHITE
            canvas.drawRoundRect(recipRect, 8f, 8f, fillPaint)
            strokePaint.color = COLOR_PRIMARY
            strokePaint.strokeWidth = 1.1f
            canvas.drawRoundRect(recipRect, 8f, 8f, strokePaint)

            var ry = recipTop + 8f
            drawLayout(canvas, headL, pad + 9f, ry); ry += headL.height + 4f
            strokePaint.color = COLOR_PRIMARY_SOFT
            strokePaint.strokeWidth = 0.8f
            canvas.drawLine(pad + 9f, ry, pad + innerW - 9f, ry, strokePaint)
            ry += 4f
            drawLayout(canvas, recipNameL, pad + 9f, ry); ry += recipNameL.height + 5f
            if (recipPhoneL != null) {
                drawLayout(canvas, recipPhoneL, pad + 9f, ry); ry += recipPhoneL.height + 4f
            }
            if (recipAddrL != null) {
                drawLayout(canvas, recipAddrL, pad + 9f, ry); ry += recipAddrL.height + 5f
            }
            if (recipPostalL != null) {
                val pRect = RectF(pad + 8f, ry, pad + innerW - 8f, ry + recipPostalL.height + 10f)
                fillPaint.color = COLOR_PRIMARY_SOFT
                canvas.drawRoundRect(pRect, 6f, 6f, fillPaint)
                drawLayout(canvas, recipPostalL, pad + 13f, ry + 5f)
            }

            y = recipRect.bottom + 8f

            // 5. Optional COD banner
            if (data.isCod) {
                val codText = if (isFa) {
                    "پرداخت در محل: ${data.codAmountText}"
                } else {
                    "Cash on Delivery: ${data.codAmountText}"
                }
                val codL = buildLayout(codText, textPaint(8.6f, COLOR_COD_TEXT, boldTf), innerW - 16f, isFa, Layout.Alignment.ALIGN_CENTER)
                val codH = codL.height + 10f
                val codRect = RectF(pad, y, pad + innerW, y + codH)
                fillPaint.color = COLOR_COD_BG
                canvas.drawRoundRect(codRect, 6f, 6f, fillPaint)
                strokePaint.color = COLOR_COD_TEXT
                strokePaint.strokeWidth = 0.8f
                canvas.drawRoundRect(codRect, 6f, 6f, strokePaint)
                drawLayout(canvas, codL, pad + 8f, y + 5f)
                y = codRect.bottom + 8f
            }

            // 6. Bottom meta strip + QR code (anchored to bottom of A6 label)
            val footerH = 68f
            val footerTop = (A6_HEIGHT - 12f - footerH).coerceAtLeast(y + 4f)
            val footerBottom = A6_HEIGHT - 12f
            val footerRect = RectF(pad, footerTop, pad + innerW, footerBottom)
            fillPaint.color = COLOR_CARD_BG
            canvas.drawRoundRect(footerRect, 8f, 8f, fillPaint)
            strokePaint.color = COLOR_BORDER
            strokePaint.strokeWidth = 0.7f
            canvas.drawRoundRect(footerRect, 8f, 8f, strokePaint)

            val qrSize = 52f
            val qrBmp = InvoicePdfGenerator.createQrBitmap(data.qrContent, 160)
            if (qrBmp != null) {
                val qrX = if (isFa) footerRect.left + 8f else footerRect.right - 8f - qrSize
                val qrY = footerRect.top + (footerRect.height() - qrSize) / 2f
                canvas.drawBitmap(qrBmp, null, RectF(qrX, qrY, qrX + qrSize, qrY + qrSize), null)
                qrBmp.recycle()
            }

            val metaX = if (isFa && qrBmp != null) footerRect.left + qrSize + 14f else footerRect.left + 8f
            val metaW = if (qrBmp != null) footerRect.width() - qrSize - 22f else footerRect.width() - 16f

            val metaLines = buildList {
                if (data.trackingCode.isNotBlank()) {
                    add((if (isFa) "کد رهگیری: " else "Tracking: ") + digits(data.trackingCode))
                }
                val qtyLabel = if (isFa) "${digits(data.itemCount.toString())} قلم کالا" else "${data.itemCount} items"
                add(if (data.shippingMethod.isNotBlank()) "$qtyLabel • ${data.shippingMethod}" else qtyLabel)
                add(data.dateLabel)
            }
            var my = footerRect.top + 8f
            metaLines.forEachIndexed { i, line ->
                val p = if (i == 0 && data.trackingCode.isNotBlank()) {
                    textPaint(7.8f, COLOR_PRIMARY_DARK, boldTf)
                } else {
                    textPaint(7.2f, COLOR_MUTED, regularTf)
                }
                val l = buildLayout(line, p, metaW, isFa)
                if (my + l.height <= footerRect.bottom - 4f) {
                    drawLayout(canvas, l, metaX, my)
                    my += l.height + 3f
                }
            }
        }

        private fun drawSectionBox(
            canvas: Canvas,
            top: Float,
            left: Float,
            width: Float,
            heading: String,
            lines: List<String>,
            isFa: Boolean,
            fillBg: Int,
            borderColor: Int,
            headingColor: Int,
            nameSize: Float,
            bodySize: Float,
        ): Float {
            val headL = buildLayout(heading, textPaint(7.2f, headingColor, boldTf), width - 16f, isFa)
            val layouts = lines.mapIndexed { i, line ->
                val p = if (i == 0) textPaint(nameSize, COLOR_TEXT, boldTf) else textPaint(bodySize, COLOR_MUTED, regularTf)
                buildLayout(line, p, width - 16f, isFa)
            }
            val totalH = 7f + headL.height + 3f + layouts.sumOf { (it.height + 2.5f).toDouble() }.toFloat() + 6f
            val rect = RectF(left, top, left + width, top + totalH)
            fillPaint.color = fillBg
            canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
            strokePaint.color = borderColor
            strokePaint.strokeWidth = 0.7f
            canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

            var cy = top + 7f
            drawLayout(canvas, headL, left + 8f, cy)
            cy += headL.height + 3f
            layouts.forEach { l ->
                drawLayout(canvas, l, left + 8f, cy)
                cy += l.height + 2.5f
            }
            return rect.bottom
        }
    }
}
