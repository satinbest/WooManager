package com.example.feature.orders

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.ExternalActions
import com.example.core.common.InvoiceDisplayOptions
import com.example.core.common.InvoicePdfGenerator
import com.example.core.common.InvoiceSellerProfile
import com.example.core.designsystem.AdaptiveChipFlowRow
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.shouldStackButtons
import com.example.core.designsystem.shouldStackPair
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
fun InvoicePreviewDialog(
    order: Order,
    store: StoreConnection?,
    customStatusLabel: String?,
    viewModel: WooAppViewModel,
    onDismiss: () -> Unit,
    overrideSellerProfile: InvoiceSellerProfile? = null,
    overrideDisplayOptions: InvoiceDisplayOptions? = null,
    overrideDefaultLanguage: AppLanguage? = null,
    overrideDefaultToman: Boolean? = null,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val appIsFa = settings.language == AppLanguage.FA

    val initialLang = overrideDefaultLanguage ?: when (settings.invoiceDefaultLanguage) {
        "FA" -> AppLanguage.FA
        "EN" -> AppLanguage.EN
        else -> settings.language
    }
    var invoiceLang by remember(order.id, initialLang) { mutableStateOf(initialLang) }
    var convertToToman by remember(order.id, overrideDefaultToman, settings.invoiceDefaultToman) {
        mutableStateOf(overrideDefaultToman ?: settings.invoiceDefaultToman)
    }
    var showSellerEditor by remember { mutableStateOf(false) }

    val baseSeller = overrideSellerProfile ?: InvoiceSellerProfile(
        name = settings.invoiceSellerName,
        phone = settings.invoiceSellerPhone,
        address = settings.invoiceSellerAddress,
        postalCode = settings.invoiceSellerPostalCode,
        taxId = settings.invoiceSellerTaxId,
        footerNote = settings.invoiceFooterNote,
    )
    var sellerName by remember(baseSeller.name, store?.name) {
        mutableStateOf(baseSeller.name.ifBlank { store?.name.orEmpty() })
    }
    var sellerPhone by remember(baseSeller.phone) { mutableStateOf(baseSeller.phone) }
    var sellerAddress by remember(baseSeller.address) { mutableStateOf(baseSeller.address) }
    var sellerPostalCode by remember(baseSeller.postalCode) { mutableStateOf(baseSeller.postalCode) }
    var sellerTaxId by remember(baseSeller.taxId) { mutableStateOf(baseSeller.taxId) }
    var footerNote by remember(baseSeller.footerNote) { mutableStateOf(baseSeller.footerNote) }

    var generatedFile by remember { mutableStateOf<File?>(null) }
    var renderedPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isGenerating by remember { mutableStateOf(true) }
    var generationError by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val orderCurrency = order.currency.ifBlank { store?.currencyCode ?: "IRR" }
    val showTomanToggle = orderCurrency.equals("IRR", ignoreCase = true)

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { targetUri ->
        val file = generatedFile
        if (targetUri != null && file != null) {
            val ok = ExternalActions.copyFileToUri(context, file, targetUri)
            viewModel.emitMessage(
                if (ok) {
                    if (appIsFa) "فاکتور PDF با موفقیت ذخیره شد." else "Invoice PDF saved."
                } else {
                    if (appIsFa) "ذخیره فایل PDF انجام نشد." else "Failed to save PDF."
                }
            )
        }
    }

    LaunchedEffect(order.id, invoiceLang, convertToToman, refreshTrigger) {
        isGenerating = true
        generationError = null
        try {
            val profile = InvoiceSellerProfile(
                name = sellerName,
                phone = sellerPhone,
                address = sellerAddress,
                postalCode = sellerPostalCode,
                taxId = sellerTaxId,
                footerNote = footerNote,
            )
            val displayOptions = overrideDisplayOptions ?: InvoiceDisplayOptions(
                titleFa = settings.invoiceTitleFa,
                titleEn = settings.invoiceTitleEn,
                showQrCode = settings.invoiceShowQrCode,
                showSku = settings.invoiceShowSku,
                showStatus = settings.invoiceShowStatus,
                showCustomerNote = settings.invoiceShowCustomerNote,
                showPaymentShipping = settings.invoiceShowPaymentShipping,
            )
            val data = InvoicePdfGenerator.buildInvoiceData(
                order = order,
                store = store,
                sellerProfile = profile,
                customStatusLabel = customStatusLabel,
                calendarType = settings.calendarType,
                language = invoiceLang,
                convertIrrToToman = convertToToman,
                displayOptions = displayOptions,
            )
            val result = withContext(Dispatchers.IO) {
                val pdfFile = InvoicePdfGenerator.generatePdfFile(context, data)
                val bitmaps = renderPdfPages(pdfFile)
                pdfFile to bitmaps
            }
            generatedFile = result.first
            renderedPages = result.second
        } catch (e: Exception) {
            generationError = e.message ?: (if (appIsFa) "خطا در تولید فاکتور PDF" else "Failed to generate PDF")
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
                .widthIn(max = 1060.dp)
                .fillMaxHeight(0.92f)
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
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
                            Icons.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = if (appIsFa) {
                                    "فاکتور PDF سفارش #${PersianNumbers.formatDigits(order.number, true)}"
                                } else {
                                    "Invoice PDF #${order.number}"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = order.customerDisplayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_invoice_dialog_button"),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = if (appIsFa) "بستن" else "Close")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                val controlsSection: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier.animateContentSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Quick option chips
                        AdaptiveChipFlowRow {
                            FilterChip(
                                selected = invoiceLang == AppLanguage.FA,
                                onClick = { invoiceLang = AppLanguage.FA },
                                label = { SingleLineLabel(if (appIsFa) "فاکتور فارسی" else "Persian") },
                                modifier = Modifier.testTag("invoice_lang_fa_chip"),
                            )
                            FilterChip(
                                selected = invoiceLang == AppLanguage.EN,
                                onClick = { invoiceLang = AppLanguage.EN },
                                label = { SingleLineLabel("English") },
                                modifier = Modifier.testTag("invoice_lang_en_chip"),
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
                                    modifier = Modifier.testTag("invoice_toman_chip"),
                                )
                            }
                        }

                        // Toggle Seller Info Editor
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Storefront,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = if (appIsFa) "مشخصات فروشنده روی فاکتور" else "Seller Details on Invoice",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    TextButton(
                                        onClick = { showSellerEditor = !showSellerEditor },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("toggle_invoice_seller_editor"),
                                    ) {
                                        SingleLineLabel(
                                            if (showSellerEditor) {
                                                if (appIsFa) "بستن" else "Hide"
                                            } else {
                                                if (appIsFa) "ویرایش" else "Edit"
                                            }
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = showSellerEditor) {
                                    val fontScale = LocalDensity.current.fontScale
                                    Column(
                                        modifier = Modifier.padding(top = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = sellerName,
                                            onValueChange = { sellerName = it },
                                            label = { Text(if (appIsFa) "نام فروشگاه / فروشنده" else "Seller / Store Name") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        OutlinedTextField(
                                            value = sellerPhone,
                                            onValueChange = { sellerPhone = it },
                                            label = { Text(if (appIsFa) "شماره تماس" else "Phone") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        OutlinedTextField(
                                            value = sellerAddress,
                                            onValueChange = { sellerAddress = it },
                                            label = { Text(if (appIsFa) "نشانی فروشگاه" else "Address") },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                            if (shouldStackPair(maxWidth, fontScale, 320f)) {
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedTextField(
                                                        value = sellerPostalCode,
                                                        onValueChange = { sellerPostalCode = it },
                                                        label = { Text(if (appIsFa) "کد پستی" else "Postal Code") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                    OutlinedTextField(
                                                        value = sellerTaxId,
                                                        onValueChange = { sellerTaxId = it },
                                                        label = { Text(if (appIsFa) "کد اقتصادی / ملی" else "Tax ID") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            } else {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    OutlinedTextField(
                                                        value = sellerPostalCode,
                                                        onValueChange = { sellerPostalCode = it },
                                                        label = { Text(if (appIsFa) "کد پستی" else "Postal Code") },
                                                        singleLine = true,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    OutlinedTextField(
                                                        value = sellerTaxId,
                                                        onValueChange = { sellerTaxId = it },
                                                        label = { Text(if (appIsFa) "کد اقتصادی / ملی" else "Tax ID") },
                                                        singleLine = true,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                            }
                                        }
                                        OutlinedTextField(
                                            value = footerNote,
                                            onValueChange = { footerNote = it },
                                            label = { Text(if (appIsFa) "متن پایین فاکتور (تشکر / گارانتی)" else "Footer note") },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Button(
                                            onClick = {
                                                viewModel.saveInvoiceSellerProfile(
                                                    sellerName = sellerName,
                                                    phone = sellerPhone,
                                                    address = sellerAddress,
                                                    postalCode = sellerPostalCode,
                                                    taxId = sellerTaxId,
                                                    footerNote = footerNote,
                                                )
                                                showSellerEditor = false
                                                refreshTrigger++
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("save_invoice_seller_button"),
                                        ) {
                                            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            SingleLineLabel(if (appIsFa) "ذخیره و بروزرسانی" else "Save & Refresh")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val previewSection: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when {
                            isGenerating -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(340.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        CircularProgressIndicator()
                                        Text(
                                            text = if (appIsFa) "در حال ساخت فاکتور PDF..." else "Generating PDF invoice...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            generationError != null -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = generationError.orEmpty(),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                            else -> {
                                renderedPages.forEachIndexed { idx, bmp ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (renderedPages.size > 1) {
                                            Text(
                                                text = if (appIsFa) {
                                                    "صفحه ${PersianNumbers.formatDigits((idx + 1).toString(), true)} از ${PersianNumbers.formatDigits(renderedPages.size.toString(), true)}"
                                                } else {
                                                    "Page ${idx + 1} of ${renderedPages.size}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = if (appIsFa) "پیش‌نمایش صفحه ${idx + 1} فاکتور" else "Invoice page ${idx + 1} preview",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                                .background(androidx.compose.ui.graphics.Color.White),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Adaptive Body: Side-by-side on tablets, stacked on phones
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val isWide = maxWidth >= 700.dp
                    if (isWide) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(340.dp)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                controlsSection()
                            }
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                previewSection()
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp)
                                .animateContentSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            controlsSection()
                            previewSection()
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Bottom Export Actions
                val file = generatedFile
                val enabled = file != null && !isGenerating
                val barFontScale = LocalDensity.current.fontScale
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                ) {
                    val isWideBar = maxWidth >= 640.dp
                    val stackSecondary = shouldStackButtons(maxWidth, barFontScale, buttonCount = 3, minEffectivePerButtonDp = 112f)
                    val onShareClick = {
                        if (file != null) {
                            val title = if (appIsFa) "فاکتور سفارش #${order.number}" else "Invoice #${order.number}"
                            val ok = ExternalActions.sharePdf(context, file, title)
                            if (!ok) {
                                viewModel.emitMessage(if (appIsFa) "امکان اشتراک‌گذاری فایل PDF وجود ندارد." else "Unable to share PDF.")
                            }
                        }
                    }
                    val onSaveClick = { if (file != null) saveLauncher.launch(file.name) }
                    val onPrintClick = {
                        if (file != null) {
                            val job = if (appIsFa) "فاکتور سفارش #${order.number}" else "Invoice #${order.number}"
                            val ok = ExternalActions.printPdf(context, file, job)
                            if (!ok) viewModel.emitMessage(if (appIsFa) "سرویس چاپ در دسترس نیست." else "Printing unavailable.")
                        }
                    }
                    val onOpenClick = {
                        if (file != null) {
                            val ok = ExternalActions.openPdf(context, file)
                            if (!ok) {
                                viewModel.emitMessage(
                                    if (appIsFa) "برنامه نمایش PDF روی گوشی نصب نیست. می‌توانید فایل را ذخیره یا ارسال کنید."
                                    else "No PDF viewer installed. Save or share the file instead."
                                )
                            }
                        }
                    }
                    if (isWideBar) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onShareClick,
                                enabled = enabled,
                                modifier = Modifier
                                    .weight(1.6f)
                                    .heightIn(min = 48.dp)
                                    .testTag("share_invoice_pdf_button"),
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                SingleLineLabel(if (appIsFa) "ارسال فاکتور PDF" else "Share Invoice PDF")
                            }
                            OutlinedButton(
                                onClick = onSaveClick,
                                enabled = enabled,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_invoice_pdf_button"),
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                SingleLineLabel(if (appIsFa) "ذخیره" else "Save")
                            }
                            OutlinedButton(
                                onClick = onPrintClick,
                                enabled = enabled,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("print_invoice_pdf_button"),
                            ) {
                                Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                SingleLineLabel(if (appIsFa) "چاپ" else "Print")
                            }
                            OutlinedButton(
                                onClick = onOpenClick,
                                enabled = enabled,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_invoice_pdf_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                SingleLineLabel(if (appIsFa) "باز کردن" else "Open")
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onShareClick,
                                enabled = enabled,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("share_invoice_pdf_button"),
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                SingleLineLabel(if (appIsFa) "ارسال فاکتور PDF" else "Share Invoice PDF")
                            }

                            if (stackSecondary) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = onSaveClick,
                                        enabled = enabled,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_invoice_pdf_button"),
                                    ) {
                                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        SingleLineLabel(if (appIsFa) "ذخیره" else "Save")
                                    }
                                    OutlinedButton(
                                        onClick = onPrintClick,
                                        enabled = enabled,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("print_invoice_pdf_button"),
                                    ) {
                                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        SingleLineLabel(if (appIsFa) "چاپ" else "Print")
                                    }
                                    OutlinedButton(
                                        onClick = onOpenClick,
                                        enabled = enabled,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_invoice_pdf_button"),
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
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_invoice_pdf_button"),
                                    ) {
                                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        SingleLineLabel(if (appIsFa) "ذخیره" else "Save")
                                    }
                                    OutlinedButton(
                                        onClick = onPrintClick,
                                        enabled = enabled,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("print_invoice_pdf_button"),
                                    ) {
                                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        SingleLineLabel(if (appIsFa) "چاپ" else "Print")
                                    }
                                    OutlinedButton(
                                        onClick = onOpenClick,
                                        enabled = enabled,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_invoice_pdf_button"),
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
}

internal fun renderPdfPages(pdfFile: File, maxPreviewPages: Int = 8): List<Bitmap> =
    renderPdfPagesWithCount(pdfFile, maxPreviewPages).first

internal fun renderPdfPagesWithCount(pdfFile: File, maxPreviewPages: Int = 12): Pair<List<Bitmap>, Int> {
    val result = mutableListOf<Bitmap>()
    var totalPages = 0
    val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY) ?: return result to 0
    pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            totalPages = renderer.pageCount
            val limit = totalPages.coerceAtMost(maxPreviewPages)
            for (i in 0 until limit) {
                renderer.openPage(i).use { page ->
                    val targetWidth = 1080
                    val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                    val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    result.add(bitmap)
                }
            }
        }
    }
    return result to totalPages
}
