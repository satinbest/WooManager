package com.example.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.InvoiceDisplayOptions
import com.example.core.common.InvoiceSellerProfile
import com.example.core.designsystem.AdaptiveChipFlowRow
import com.example.core.designsystem.AdaptiveTwoButtonRow
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.shouldStackPair
import com.example.core.localization.AppLanguage
import com.example.domain.model.Address
import com.example.domain.model.Order
import com.example.domain.model.OrderLineItem
import com.example.feature.orders.InvoicePreviewDialog
import com.example.ui.WooAppViewModel
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceSettingsScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA

    var sellerName by remember(settings.invoiceSellerName) { mutableStateOf(settings.invoiceSellerName) }
    var sellerPhone by remember(settings.invoiceSellerPhone) { mutableStateOf(settings.invoiceSellerPhone) }
    var sellerAddress by remember(settings.invoiceSellerAddress) { mutableStateOf(settings.invoiceSellerAddress) }
    var sellerPostalCode by remember(settings.invoiceSellerPostalCode) { mutableStateOf(settings.invoiceSellerPostalCode) }
    var sellerTaxId by remember(settings.invoiceSellerTaxId) { mutableStateOf(settings.invoiceSellerTaxId) }
    var footerNote by remember(settings.invoiceFooterNote) { mutableStateOf(settings.invoiceFooterNote) }

    var defaultLanguage by remember(settings.invoiceDefaultLanguage) { mutableStateOf(settings.invoiceDefaultLanguage) }
    var defaultToman by remember(settings.invoiceDefaultToman) { mutableStateOf(settings.invoiceDefaultToman) }
    var titleFa by remember(settings.invoiceTitleFa) { mutableStateOf(settings.invoiceTitleFa) }
    var titleEn by remember(settings.invoiceTitleEn) { mutableStateOf(settings.invoiceTitleEn) }

    var showQrCode by remember(settings.invoiceShowQrCode) { mutableStateOf(settings.invoiceShowQrCode) }
    var showSku by remember(settings.invoiceShowSku) { mutableStateOf(settings.invoiceShowSku) }
    var showStatus by remember(settings.invoiceShowStatus) { mutableStateOf(settings.invoiceShowStatus) }
    var showCustomerNote by remember(settings.invoiceShowCustomerNote) { mutableStateOf(settings.invoiceShowCustomerNote) }
    var showPaymentShipping by remember(settings.invoiceShowPaymentShipping) { mutableStateOf(settings.invoiceShowPaymentShipping) }

    var showSamplePreview by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isFa) "مدیریت و تنظیمات فاکتور ساز" else "Invoice Builder Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("invoice_settings_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showSamplePreview = true },
                        modifier = Modifier.testTag("invoice_settings_preview_icon"),
                    ) {
                        Icon(Icons.Outlined.Visibility, contentDescription = if (isFa) "پیش‌نمایش" else "Preview")
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Box(
                    modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars),
                    contentAlignment = Alignment.Center,
                ) {
                    AdaptiveTwoButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 780.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        spacing = 10.dp,
                        minEffectivePerButtonDp = 152f,
                        primaryFirstWhenStacked = true,
                        secondary = { btnMod ->
                            OutlinedButton(
                                onClick = { showSamplePreview = true },
                                modifier = btnMod.testTag("invoice_settings_preview_button"),
                            ) {
                                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                SingleLineLabel(if (isFa) "پیش‌نمایش نمونه" else "Preview")
                            }
                        },
                        primary = { btnMod ->
                            Button(
                                onClick = {
                                    viewModel.saveInvoiceBuilderSettings(
                                        sellerName = sellerName,
                                        phone = sellerPhone,
                                        address = sellerAddress,
                                        postalCode = sellerPostalCode,
                                        taxId = sellerTaxId,
                                        footerNote = footerNote,
                                        defaultLanguage = defaultLanguage,
                                        defaultToman = defaultToman,
                                        titleFa = titleFa,
                                        titleEn = titleEn,
                                        showQrCode = showQrCode,
                                        showSku = showSku,
                                        showStatus = showStatus,
                                        showCustomerNote = showCustomerNote,
                                        showPaymentShipping = showPaymentShipping,
                                    )
                                },
                                modifier = btnMod.testTag("invoice_settings_save_button"),
                            ) {
                                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                SingleLineLabel(if (isFa) "ذخیره تنظیمات" else "Save")
                            }
                        },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 780.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            // Seller Profile
            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(if (isFa) "مشخصات فروشنده" else "Seller Details")
                        OutlinedTextField(
                            value = sellerName,
                            onValueChange = { sellerName = it },
                            label = { Text(if (isFa) "نام فروشگاه / فروشنده (خالی = نام سایت)" else "Store / Seller Name") },
                            placeholder = { Text(store?.name.orEmpty()) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("invoice_seller_name_input"),
                        )
                        OutlinedTextField(
                            value = sellerPhone,
                            onValueChange = { sellerPhone = it },
                            label = { Text(if (isFa) "شماره تماس فروشگاه" else "Seller Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("invoice_seller_phone_input"),
                        )
                        OutlinedTextField(
                            value = sellerAddress,
                            onValueChange = { sellerAddress = it },
                            label = { Text(if (isFa) "نشانی کامل فروشگاه" else "Store Address") },
                            modifier = Modifier.fillMaxWidth().testTag("invoice_seller_address_input"),
                        )
                        val fontScale = LocalDensity.current.fontScale
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            if (shouldStackPair(maxWidth, fontScale, 320f)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = sellerPostalCode,
                                        onValueChange = { sellerPostalCode = it },
                                        label = { Text(if (isFa) "کد پستی" else "Postal Code") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = sellerTaxId,
                                        onValueChange = { sellerTaxId = it },
                                        label = { Text(if (isFa) "کد اقتصادی / ملی" else "Tax ID") },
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
                                        label = { Text(if (isFa) "کد پستی" else "Postal Code") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        value = sellerTaxId,
                                        onValueChange = { sellerTaxId = it },
                                        label = { Text(if (isFa) "کد اقتصادی / ملی" else "Tax ID") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Defaults & Titles
            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(if (isFa) "زبان، واحد پول و عنوان فاکتور" else "Defaults & Titles")
                        Text(
                            text = if (isFa) "زبان پیش‌فرض فاکتور PDF" else "Default PDF language",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        AdaptiveChipFlowRow {
                            FilterChip(
                                selected = defaultLanguage == "APP",
                                onClick = { defaultLanguage = "APP" },
                                label = { SingleLineLabel(if (isFa) "مطابق برنامه" else "App") },
                            )
                            FilterChip(
                                selected = defaultLanguage == "FA",
                                onClick = { defaultLanguage = "FA" },
                                label = { SingleLineLabel("فارسی") },
                            )
                            FilterChip(
                                selected = defaultLanguage == "EN",
                                onClick = { defaultLanguage = "EN" },
                                label = { SingleLineLabel("English") },
                            )
                        }
                        InvoiceToggleRow(
                            title = if (isFa) "نمایش پیش‌فرض مبلغ به تومان" else "Show IRR as Toman by default",
                            subtitle = if (isFa) "فقط برای فروشگاه‌هایی که ارز آن‌ها ریال (IRR) است" else "Applies only when store currency is IRR",
                            checked = defaultToman,
                            onCheckedChange = { defaultToman = it },
                        )
                        OutlinedTextField(
                            value = titleFa,
                            onValueChange = { titleFa = it },
                            label = { Text(if (isFa) "عنوان فارسی سربرگ (پیش‌فرض: فاکتور رسمی فروش)" else "Persian Invoice Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = titleEn,
                            onValueChange = { titleEn = it },
                            label = { Text(if (isFa) "عنوان انگلیسی سربرگ (پیش‌فرض: SALES INVOICE)" else "English Invoice Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = footerNote,
                            onValueChange = { footerNote = it },
                            label = { Text(if (isFa) "یادداشت پایین فاکتور (تشکر / شرایط گارانتی)" else "Footer note / Warranty terms") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Section Visibility Toggles
            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(if (isFa) "اجزای نمایش‌داده‌شده در فاکتور" else "Invoice Sections")
                        InvoiceToggleRow(
                            title = if (isFa) "QR کد فروشگاه در پایین فاکتور" else "Store QR code in footer",
                            subtitle = if (isFa) "مشتری با اسکن کردن مستقیم وارد سایت می‌شود" else "Customers scan to revisit your store",
                            checked = showQrCode,
                            onCheckedChange = { showQrCode = it },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InvoiceToggleRow(
                            title = if (isFa) "نمایش کد کالا (SKU)" else "Show product SKU",
                            subtitle = if (isFa) "زیر نام هر محصول در جدول اقلام" else "Shown under each line item",
                            checked = showSku,
                            onCheckedChange = { showSku = it },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InvoiceToggleRow(
                            title = if (isFa) "نمایش وضعیت سفارش در سربرگ" else "Show order status in header",
                            subtitle = if (isFa) "مثلاً در حال انجام یا تکمیل‌شده" else "e.g. Processing or Completed",
                            checked = showStatus,
                            onCheckedChange = { showStatus = it },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InvoiceToggleRow(
                            title = if (isFa) "نمایش روش پرداخت و ارسال" else "Show payment & shipping method",
                            subtitle = if (isFa) "در بخش جزئیات کنار جمع کل" else "Shown alongside invoice totals",
                            checked = showPaymentShipping,
                            onCheckedChange = { showPaymentShipping = it },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InvoiceToggleRow(
                            title = if (isFa) "نمایش یادداشت مشتری" else "Show customer note",
                            subtitle = if (isFa) "در صورت ثبت توضیح توسط خریدار" else "Included when provided on order",
                            checked = showCustomerNote,
                            onCheckedChange = { showCustomerNote = it },
                        )
                    }
                }
            }
        }
        }
    }

    if (showSamplePreview) {
        val sampleOrder = remember(store?.currencyCode) {
            buildSamplePreviewOrder(store?.currencyCode ?: "IRR")
        }
        val previewLang = when (defaultLanguage) {
            "FA" -> AppLanguage.FA
            "EN" -> AppLanguage.EN
            else -> settings.language
        }
        InvoicePreviewDialog(
            order = sampleOrder,
            store = store,
            customStatusLabel = null,
            viewModel = viewModel,
            onDismiss = { showSamplePreview = false },
            overrideSellerProfile = InvoiceSellerProfile(
                name = sellerName,
                phone = sellerPhone,
                address = sellerAddress,
                postalCode = sellerPostalCode,
                taxId = sellerTaxId,
                footerNote = footerNote,
            ),
            overrideDisplayOptions = InvoiceDisplayOptions(
                titleFa = titleFa,
                titleEn = titleEn,
                showQrCode = showQrCode,
                showSku = showSku,
                showStatus = showStatus,
                showCustomerNote = showCustomerNote,
                showPaymentShipping = showPaymentShipping,
            ),
            overrideDefaultLanguage = previewLang,
            overrideDefaultToman = defaultToman,
        )
    }
}

@Composable
private fun InvoiceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun buildSamplePreviewOrder(currencyCode: String): Order {
    val isIrr = currencyCode.equals("IRR", ignoreCase = true)
    val unit1 = if (isIrr) BigDecimal("1850000") else BigDecimal("49")
    val unit2 = if (isIrr) BigDecimal("950000") else BigDecimal("25")
    val sub = unit1.multiply(BigDecimal("2")).add(unit2)
    val shipping = if (isIrr) BigDecimal("450000") else BigDecimal("8")
    val discount = if (isIrr) BigDecimal("200000") else BigDecimal("5")
    val total = sub.add(shipping).subtract(discount)
    val sampleAddress = Address(
        firstName = "مریم",
        lastName = "احمدی",
        address1 = "خیابان چهارباغ بالا، پلاک ۴۲",
        city = "اصفهان",
        state = "ISF",
        postcode = "8163712345",
        country = "IR",
        email = "customer@example.com",
        phone = "09131234567",
    )
    return Order(
        id = 0,
        number = "1084",
        status = "processing",
        currency = currencyCode.ifBlank { "IRR" },
        dateCreated = "2026-12-23T10:30:00",
        dateModified = "2026-12-23T10:30:00",
        total = total,
        subtotal = sub,
        discountTotal = discount,
        shippingTotal = shipping,
        totalTax = BigDecimal.ZERO,
        customerId = 1,
        billing = sampleAddress,
        shipping = sampleAddress,
        paymentMethod = "online",
        paymentMethodTitle = "پرداخت آنلاین بانکی",
        shippingMethodTitle = "پست پیشتاز",
        customerNote = "لطفاً قبل از ارسال هماهنگ شود.",
        lineItems = listOf(
            OrderLineItem(
                id = 1,
                name = "کوله پشتی مسافرتی ضدآب",
                productId = 101,
                quantity = 2,
                subtotal = unit1.multiply(BigDecimal("2")),
                total = unit1.multiply(BigDecimal("2")),
                sku = "BAG-204",
                price = unit1,
            ),
            OrderLineItem(
                id = 2,
                name = "بطری دوجداره استیل",
                productId = 102,
                quantity = 1,
                subtotal = unit2,
                total = unit2,
                sku = "BTL-088",
                price = unit2,
            ),
        ),
        refunds = emptyList(),
        totalRefunded = BigDecimal.ZERO,
    )
}
