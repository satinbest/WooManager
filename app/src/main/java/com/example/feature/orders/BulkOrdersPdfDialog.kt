package com.example.feature.orders

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.BulkPdfMode
import com.example.core.common.ExternalActions
import com.example.core.common.InvoiceDisplayOptions
import com.example.core.common.InvoicePdfGenerator
import com.example.core.common.InvoiceSellerProfile
import com.example.core.common.ShippingLabelPdfGenerator
import com.example.core.designsystem.AdaptiveChipFlowRow
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.shouldStackButtons
import com.example.core.localization.AppLanguage
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Order
import com.example.domain.model.OrderStatusHelper
import com.example.domain.model.StoreConnection
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun BulkOrdersPdfDialog(
    orders: List<Order>,
    store: StoreConnection?,
    statusLabels: Map<String, String>,
    viewModel: WooAppViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val appIsFa = settings.language == AppLanguage.FA

    val initialLang = when (settings.invoiceDefaultLanguage) {
        "FA" -> AppLanguage.FA
        "EN" -> AppLanguage.EN
        else -> settings.language
    }

    var selectedMode by remember { mutableStateOf(BulkPdfMode.LABELS_A4_FOUR_UP) }
    var docLang by remember(initialLang) { mutableStateOf(initialLang) }
    var convertToToman by remember(settings.invoiceDefaultToman) { mutableStateOf(settings.invoiceDefaultToman) }

    var generatedFile by remember { mutableStateOf<File?>(null) }
    var renderedPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var totalPdfPages by remember { mutableIntStateOf(0) }
    var isGenerating by remember { mutableStateOf(true) }
    var generationError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(renderedPages) {
        val current = renderedPages
        onDispose {
            current.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    val hasIrrOrder = remember(orders, store?.currencyCode) {
        orders.any { it.currency.ifBlank { store?.currencyCode ?: "IRR" }.equals("IRR", ignoreCase = true) }
    }
    val showTomanToggle = hasIrrOrder && selectedMode != BulkPdfMode.LABELS_A6

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { targetUri ->
        val file = generatedFile
        if (targetUri != null && file != null) {
            val ok = ExternalActions.copyFileToUri(context, file, targetUri)
            viewModel.emitMessage(
                if (ok) {
                    if (appIsFa) "فایل PDF تجمیعی ذخیره شد." else "Combined PDF saved."
                } else {
                    if (appIsFa) "ذخیره فایل PDF انجام نشد." else "Failed to save PDF."
                }
            )
        }
    }

    val ordersKey = remember(orders) { orders.map { it.id } }

    LaunchedEffect(ordersKey, selectedMode, docLang, convertToToman) {
        if (orders.isEmpty()) {
            generatedFile = null
            renderedPages = emptyList()
            totalPdfPages = 0
            isGenerating = false
            return@LaunchedEffect
        }
        isGenerating = true
        generationError = null
        try {
            val profile = InvoiceSellerProfile(
                name = settings.invoiceSellerName.ifBlank { store?.name.orEmpty() },
                phone = settings.invoiceSellerPhone,
                address = settings.invoiceSellerAddress,
                postalCode = settings.invoiceSellerPostalCode,
                taxId = settings.invoiceSellerTaxId,
                footerNote = settings.invoiceFooterNote,
            )
            val displayOptions = InvoiceDisplayOptions(
                titleFa = settings.invoiceTitleFa,
                titleEn = settings.invoiceTitleEn,
                showQrCode = settings.invoiceShowQrCode,
                showSku = settings.invoiceShowSku,
                showStatus = settings.invoiceShowStatus,
                showCustomerNote = settings.invoiceShowCustomerNote,
                showPaymentShipping = settings.invoiceShowPaymentShipping,
            )
            val fileName = ShippingLabelPdfGenerator.sanitizeBulkFileName(selectedMode.filePrefix, orders.size)

            val result = withContext(Dispatchers.IO) {
                val pdfFile = when (selectedMode) {
                    BulkPdfMode.INVOICES_A4 -> {
                        val invoices = orders.map { order ->
                            InvoicePdfGenerator.buildInvoiceData(
                                order = order,
                                store = store,
                                sellerProfile = profile,
                                customStatusLabel = statusLabels[OrderStatusHelper.normalizeSlug(order.status)],
                                calendarType = settings.calendarType,
                                language = docLang,
                                convertIrrToToman = convertToToman,
                                displayOptions = displayOptions,
                            )
                        }
                        InvoicePdfGenerator.generateCombinedPdfFile(context, invoices, fileName)
                    }
                    BulkPdfMode.LABELS_A6,
                    BulkPdfMode.LABELS_A4_FOUR_UP -> {
                        val labels = orders.map { order ->
                            ShippingLabelPdfGenerator.buildLabelData(
                                order = order,
                                store = store,
                                sellerProfile = profile,
                                calendarType = settings.calendarType,
                                language = docLang,
                                convertIrrToToman = convertToToman,
                            )
                        }
                        ShippingLabelPdfGenerator.generateLabelsPdfFile(
                            context = context,
                            labels = labels,
                            fourUpA4 = selectedMode == BulkPdfMode.LABELS_A4_FOUR_UP,
                            fileName = fileName,
                        )
                    }
                }
                val (bitmaps, pageCount) = renderPdfPagesWithCount(pdfFile, maxPreviewPages = 12)
                Triple(pdfFile, bitmaps, pageCount)
            }
            generatedFile = result.first
            renderedPages = result.second
            totalPdfPages = result.third
        } catch (e: Exception) {
            generationError = e.message ?: if (appIsFa) "خطا در تولید فایل PDF" else "Failed to generate PDF"
        } finally {
            isGenerating = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1040.dp)
                .fillMaxHeight(0.92f)
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = if (appIsFa) {
                                    "PDF تجمیعی (${PersianNumbers.formatDigits(orders.size.toString(), true)} سفارش)"
                                } else {
                                    "Combined PDF (${orders.size} orders)"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            if (totalPdfPages > 0 && !isGenerating) {
                                Text(
                                    text = if (appIsFa) {
                                        "${PersianNumbers.formatDigits(totalPdfPages.toString(), true)} صفحه آماده چاپ"
                                    } else {
                                        "$totalPdfPages page(s) ready"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_bulk_pdf_dialog_button"),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = if (appIsFa) "بستن" else "Close")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Options & Preview
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Format selector
                    AdaptiveChipFlowRow {
                        BulkPdfMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = {
                                    SingleLineLabel(
                                        if (appIsFa) mode.labelFa else mode.labelEn,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                modifier = Modifier.testTag("bulk_pdf_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }

                    // Language & currency toggles
                    AdaptiveChipFlowRow {
                        FilterChip(
                            selected = docLang == AppLanguage.FA,
                            onClick = { docLang = AppLanguage.FA },
                            label = { SingleLineLabel(if (appIsFa) "فارسی" else "Persian") },
                            modifier = Modifier.testTag("bulk_pdf_lang_fa_chip"),
                        )
                        FilterChip(
                            selected = docLang == AppLanguage.EN,
                            onClick = { docLang = AppLanguage.EN },
                            label = { SingleLineLabel("English") },
                            modifier = Modifier.testTag("bulk_pdf_lang_en_chip"),
                        )
                        if (showTomanToggle) {
                            FilterChip(
                                selected = convertToToman,
                                onClick = { convertToToman = !convertToToman },
                                label = {
                                    SingleLineLabel(
                                        if (appIsFa) (if (convertToToman) "تومان" else "ریال")
                                        else (if (convertToToman) "Toman" else "IRR")
                                    )
                                },
                                modifier = Modifier.testTag("bulk_pdf_toman_chip"),
                            )
                        }
                    }

                    // Preview area
                    when {
                        isGenerating -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    CircularProgressIndicator()
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = if (appIsFa) "در حال ساخت PDF فارسی..." else "Generating PDF...",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                        generationError != null -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Text(
                                        text = generationError.orEmpty(),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        else -> {
                            renderedPages.forEachIndexed { idx, bitmap ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = if (appIsFa) {
                                            "صفحه ${PersianNumbers.formatDigits((idx + 1).toString(), true)} از ${PersianNumbers.formatDigits(totalPdfPages.toString(), true)}"
                                        } else {
                                            "Page ${idx + 1} of $totalPdfPages"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant,
                                                RoundedCornerShape(12.dp),
                                            )
                                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                    ) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = if (appIsFa) "پیش‌نمایش صفحه ${idx + 1}" else "Preview page ${idx + 1}",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            if (totalPdfPages > renderedPages.size) {
                                Text(
                                    text = if (appIsFa) {
                                        "پیش‌نمایش ${PersianNumbers.formatDigits(renderedPages.size.toString(), true)} صفحه اول نمایش داده شده است. هنگام ذخیره یا چاپ، تمام ${PersianNumbers.formatDigits(totalPdfPages.toString(), true)} صفحه خروجی گرفته می‌شود."
                                    } else {
                                        "Showing first ${renderedPages.size} pages. Save/Print exports all $totalPdfPages pages."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Action Bar
                val enabled = !isGenerating && generatedFile != null
                val onShareClick: () -> Unit = {
                    val file = generatedFile
                    if (file != null) {
                        val title = if (appIsFa) selectedMode.labelFa else selectedMode.labelEn
                        val ok = ExternalActions.sharePdf(context, file, title)
                        if (!ok) {
                            viewModel.emitMessage(
                                if (appIsFa) "اشتراک‌گذاری PDF انجام نشد." else "Failed to share PDF."
                            )
                        }
                    }
                }
                val onSaveClick: () -> Unit = {
                    val file = generatedFile
                    if (file != null) saveLauncher.launch(file.name)
                }
                val onPrintClick: () -> Unit = {
                    val file = generatedFile
                    if (file != null) {
                        val jobName = "WooManager-${selectedMode.filePrefix}-${orders.size}"
                        val ok = ExternalActions.printPdf(context, file, jobName)
                        if (!ok) {
                            viewModel.emitMessage(
                                if (appIsFa) "ارسال به چاپگر انجام نشد." else "Failed to open print dialog."
                            )
                        }
                    }
                }
                val onOpenClick: () -> Unit = {
                    val file = generatedFile
                    if (file != null) {
                        val ok = ExternalActions.openPdf(context, file)
                        if (!ok) {
                            viewModel.emitMessage(
                                if (appIsFa) "برنامه‌ای برای باز کردن PDF یافت نشد." else "No PDF viewer app found."
                            )
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    val fontScale = LocalDensity.current.fontScale
                    val stackButtons = shouldStackButtons(maxWidth, fontScale, buttonCount = 3)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onShareClick,
                            enabled = enabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("share_bulk_pdf_button"),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            SingleLineLabel(if (appIsFa) "اشتراک‌گذاری PDF" else "Share PDF")
                        }
                        if (stackButtons) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onSaveClick,
                                    enabled = enabled,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("save_bulk_pdf_button"),
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    SingleLineLabel(if (appIsFa) "ذخیره" else "Save")
                                }
                                OutlinedButton(
                                    onClick = onPrintClick,
                                    enabled = enabled,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("print_bulk_pdf_button"),
                                ) {
                                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    SingleLineLabel(if (appIsFa) "چاپ" else "Print")
                                }
                                OutlinedButton(
                                    onClick = onOpenClick,
                                    enabled = enabled,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("open_bulk_pdf_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    SingleLineLabel(if (appIsFa) "باز کردن" else "Open")
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onSaveClick,
                                    enabled = enabled,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("save_bulk_pdf_button"),
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    SingleLineLabel(if (appIsFa) "ذخیره" else "Save")
                                }
                                OutlinedButton(
                                    onClick = onPrintClick,
                                    enabled = enabled,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("print_bulk_pdf_button"),
                                ) {
                                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    SingleLineLabel(if (appIsFa) "چاپ" else "Print")
                                }
                                OutlinedButton(
                                    onClick = onOpenClick,
                                    enabled = enabled,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("open_bulk_pdf_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    SingleLineLabel(if (appIsFa) "باز کردن" else "Open")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
