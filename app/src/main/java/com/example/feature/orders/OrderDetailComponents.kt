package com.example.feature.orders

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.common.AppError
import com.example.core.common.CurrencyFormatter
import com.example.core.designsystem.ErrorStateView
import com.example.core.designsystem.FormattedMoneyText
import com.example.core.designsystem.OrderStatusBadge
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.SkeletonBox
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.orderStatusStyle
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Order
import com.example.domain.model.OrderNote
import com.example.domain.model.OrderStatusHelper
import com.example.domain.model.OrderStatusOption
import java.math.BigDecimal
import java.time.ZoneId

private enum class OrderDetailViewState {
    Loading, Error, Populated
}

/**
 * Pure UI shell for Order Details, decoupled from ViewModel/repository for clean Robolectric testing.
 * Uses the WooManager — Refined Commerce design system established by Dashboard and Orders List.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrderDetailContent(
    order: Order?,
    notes: List<OrderNote>,
    isLoading: Boolean,
    isFromCache: Boolean,
    loadError: AppError?,
    isOnline: Boolean,
    canWrite: Boolean,
    orderStatuses: List<OrderStatusOption>,
    statusLabels: Map<String, String>,
    currencyFallback: String,
    convertIrrToToman: Boolean,
    language: AppLanguage,
    calendarType: CalendarType,
    zoneId: ZoneId,
    trackingInput: String,
    isSavingTracking: Boolean,
    noteText: String,
    isCustomerNote: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onShare: (Order) -> Unit,
    onOpenInvoice: () -> Unit,
    onOpenRefund: () -> Unit,
    onRequestDelete: () -> Unit,
    onChangeStatus: (String) -> Unit,
    onDialPhone: (String) -> Unit,
    onQuickSmsCustomer: (Order) -> Unit,
    onEmailCustomer: (Order) -> Unit,
    onTrackingInputChange: (String) -> Unit,
    onSaveTracking: () -> Unit,
    onAddTrackingAsCustomerNote: () -> Unit,
    onOpenTrackingSmsDialog: () -> Unit,
    onCopyTracking: (String) -> Unit,
    onNoteTextChange: (String) -> Unit,
    onCustomerNoteChange: (Boolean) -> Unit,
    onSendNote: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isFa = language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    var pendingStatusSlug by remember(order?.id) { mutableStateOf<String?>(null) }

    val viewState = when {
        isLoading -> OrderDetailViewState.Loading
        order == null -> OrderDetailViewState.Error
        else -> OrderDetailViewState.Populated
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (order != null) {
                            "${if (isFa) "سفارش" else "Order"} #${PersianNumbers.formatDigits(order.number, isFa)}"
                        } else {
                            if (isFa) "جزئیات سفارش" else "Order Detail"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("order_detail_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
                actions = {
                    if (order != null) {
                        IconButton(
                            onClick = onOpenInvoice,
                            modifier = Modifier.testTag("order_detail_invoice_icon"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                contentDescription = if (isFa) "صدور فاکتور PDF" else "Invoice PDF",
                            )
                        }
                        IconButton(
                            onClick = { onShare(order) },
                            modifier = Modifier.testTag("order_detail_share_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = if (isFa) "اشتراک‌گذاری" else "Share",
                            )
                        }
                        if (isOnline && canWrite) {
                            IconButton(
                                onClick = onRequestDelete,
                                modifier = Modifier.testTag("order_detail_delete_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        AnimatedContent(
            targetState = viewState,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    fadeIn(tween(WooMotion.STANDARD_MS, easing = WooMotion.EmphasizedDecel)) togetherWith
                        fadeOut(tween(140))
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            label = "order_detail_view_state",
        ) { currentState ->
            when (currentState) {
                OrderDetailViewState.Loading -> OrderDetailLoadingSkeleton()
                OrderDetailViewState.Error -> {
                    val isNotFound = loadError?.httpCode == 404
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(WooSpacing.screenHorizontal),
                        contentAlignment = Alignment.Center,
                    ) {
                        ErrorStateView(
                            title = when {
                                isNotFound -> if (isFa) "این سفارش حذف شده یا یافت نشد" else "Order deleted or not found"
                                !isOnline -> if (isFa) "این سفارش در حافظه محلی موجود نیست" else "Order not available offline"
                                else -> if (isFa) "خطا در دریافت سفارش" else "Failed to load order"
                            },
                            message = loadError?.message(language)
                                ?: if (isFa) "امکان دریافت اطلاعات این سفارش وجود ندارد." else "Unable to retrieve this order.",
                            hint = loadError?.hint(language).orEmpty(),
                            onRetry = onRetry,
                        )
                    }
                }
                OrderDetailViewState.Populated -> {
                    val o = order ?: return@AnimatedContent
                    val currency = o.currency.ifBlank { currencyFallback }
                    val money: (BigDecimal) -> String = { v ->
                        CurrencyFormatter.format(v, currency, convertIrrToToman, language)
                    }
                    val statusBlock: @Composable () -> Unit = {
                        OrderDetailHeroCard(
                            order = o,
                            isFa = isFa,
                            isOnline = isOnline,
                            canWrite = canWrite,
                            orderStatuses = orderStatuses,
                            statusLabels = statusLabels,
                            zoneId = zoneId,
                            calendarType = calendarType,
                            language = language,
                            money = money,
                            onSelectStatus = { slug -> pendingStatusSlug = slug },
                            onOpenInvoice = onOpenInvoice,
                            onShare = { onShare(o) },
                            onOpenRefund = onOpenRefund,
                        )
                    }
                    val customerBlock: @Composable () -> Unit = {
                        OrderDetailCustomerCard(
                            order = o,
                            isFa = isFa,
                            onDialPhone = onDialPhone,
                            onQuickSms = { onQuickSmsCustomer(o) },
                            onEmail = { onEmailCustomer(o) },
                        )
                    }
                    val trackingBlock: @Composable () -> Unit = {
                        OrderDetailTrackingCard(
                            order = o,
                            isFa = isFa,
                            isOnline = isOnline,
                            canWrite = canWrite,
                            trackingInput = trackingInput,
                            onTrackingInputChange = onTrackingInputChange,
                            isSaving = isSavingTracking,
                            onSaveTracking = onSaveTracking,
                            onAddAsCustomerNote = onAddTrackingAsCustomerNote,
                            onOpenSmsDialog = onOpenTrackingSmsDialog,
                            onCopyTracking = onCopyTracking,
                        )
                    }
                    val ledgerBlock: @Composable () -> Unit = {
                        OrderDetailLedgerCard(
                            order = o,
                            isFa = isFa,
                            strings = strings,
                            money = money,
                        )
                    }
                    val notesBlock: @Composable () -> Unit = {
                        OrderDetailNotesCard(
                            order = o,
                            notes = notes,
                            isFa = isFa,
                            isOnline = isOnline,
                            canWrite = canWrite,
                            zoneId = zoneId,
                            calendarType = calendarType,
                            language = language,
                            noteText = noteText,
                            onNoteTextChange = onNoteTextChange,
                            isCustomerNote = isCustomerNote,
                            onCustomerNoteChange = onCustomerNoteChange,
                            onSendNote = onSendNote,
                        )
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isWide = maxWidth >= 820.dp
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 1140.dp)
                                .align(Alignment.TopCenter)
                                .testTag("order_detail_list"),
                            contentPadding = PaddingValues(
                                start = WooSpacing.screenHorizontal,
                                end = WooSpacing.screenHorizontal,
                                top = WooSpacing.xs,
                                bottom = WooSpacing.xxl,
                            ),
                            verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                        ) {
                            if (isFromCache || !isOnline || loadError != null) {
                                item(key = "cache_banner") {
                                    OrderDetailCacheBanner(
                                        isOnline = isOnline,
                                        hasLoadError = loadError != null,
                                        isFa = isFa,
                                        retryLabel = strings.retry,
                                        onRetry = onRetry,
                                    )
                                }
                            }
                            if (isWide) {
                                item(key = "wide_columns") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                                        ) {
                                            statusBlock()
                                            customerBlock()
                                            trackingBlock()
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                                        ) {
                                            ledgerBlock()
                                            notesBlock()
                                        }
                                    }
                                }
                            } else {
                                item(key = "hero_status") { statusBlock() }
                                item(key = "ledger") { ledgerBlock() }
                                item(key = "tracking") { trackingBlock() }
                                item(key = "customer") { customerBlock() }
                                item(key = "notes") { notesBlock() }
                            }
                        }
                    }
                }
            }
        }
    }

    val targetSlug = pendingStatusSlug
    if (order != null && targetSlug != null) {
        val currentSlugNorm = OrderStatusHelper.normalizeSlug(order.status)
        OrderStatusConfirmDialog(
            orderNumber = order.number,
            currentStatus = order.status,
            currentStatusLabel = statusLabels[currentSlugNorm],
            targetStatus = targetSlug,
            targetStatusLabel = statusLabels[OrderStatusHelper.normalizeSlug(targetSlug)],
            isFa = isFa,
            onDismiss = { pendingStatusSlug = null },
            onConfirm = {
                pendingStatusSlug = null
                onChangeStatus(targetSlug)
            },
        )
    }
}

@Composable
private fun OrderDetailCacheBanner(
    isOnline: Boolean,
    hasLoadError: Boolean,
    isFa: Boolean,
    retryLabel: String,
    onRetry: () -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    val accent = if (!isOnline || hasLoadError) palette.warning else MaterialTheme.colorScheme.primary
    val fontScale = LocalDensity.current.fontScale
    Surface(
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(WooRadius.control),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_detail_cache_banner"),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WooSpacing.md, vertical = 10.dp),
        ) {
            val stackAction = hasLoadError && isOnline && shouldStackRow(maxWidth, fontScale, 320f)
            val textContent: @Composable (Modifier) -> Unit = { m ->
                Row(
                    modifier = m,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (!isOnline) Icons.Outlined.CloudOff else Icons.Outlined.Info,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = when {
                            !isOnline -> if (isFa) "حالت آفلاین • نمایش نسخه ذخیره‌شده سفارش" else "Offline • Showing cached order"
                            hasLoadError -> if (isFa) "نمایش نسخه کش‌شده • خطا در بروزرسانی" else "Showing cached copy • Refresh failed"
                            else -> if (isFa) "در حال بروزرسانی از سرور..." else "Refreshing from store..."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            if (stackAction) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    textContent(Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("order_detail_cache_retry_button"),
                    ) {
                        SingleLineLabel(retryLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    textContent(Modifier.weight(1f))
                    if (hasLoadError && isOnline) {
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("order_detail_cache_retry_button"),
                        ) {
                            SingleLineLabel(retryLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Refined Order identity, prominent total, safe status selector, and hierarchically separated actions.
 * Uses drawBehind for the full-height RTL/LTR-safe status stripe (zero IntrinsicSize usage).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderDetailHeroCard(
    order: Order,
    isFa: Boolean,
    isOnline: Boolean,
    canWrite: Boolean,
    orderStatuses: List<OrderStatusOption>,
    statusLabels: Map<String, String>,
    zoneId: ZoneId,
    calendarType: CalendarType,
    language: AppLanguage,
    money: (BigDecimal) -> String,
    onSelectStatus: (String) -> Unit,
    onOpenInvoice: () -> Unit,
    onShare: () -> Unit,
    onOpenRefund: () -> Unit,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fontScale = LocalDensity.current.fontScale
    val reducedMotion = rememberReducedMotion()
    val currentStatusSlug = OrderStatusHelper.normalizeSlug(order.status)
    val customStatusLabel = statusLabels[currentStatusSlug]
    val targetStripeColor = remember(order.status, isFa, customStatusLabel) {
        orderStatusStyle(order.status, isFa, customStatusLabel).second
    }
    val statusColor by animateColorAsState(
        targetValue = targetStripeColor,
        animationSpec = tween(if (reducedMotion) 0 else WooMotion.STANDARD_MS),
        label = "order_hero_stripe_color",
    )
    val formattedDate = remember(order.dateCreated, zoneId, calendarType, language) {
        JalaliCalendar.formatDateTime(order.dateCreated, zoneId, calendarType, language)
    }
    val totalItemQty = remember(order.lineItems) { order.lineItems.sumOf { it.quantity } }
    val itemQtyLabel = if (isFa) {
        "${PersianNumbers.formatDigits(totalItemQty.toString(), true)} قلم کالا"
    } else {
        if (totalItemQty == 1) "1 item" else "$totalItemQty items"
    }

    Surface(
        shape = RoundedCornerShape(WooRadius.hero),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_detail_hero_card"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val stripeWidth = 4.dp.toPx()
                        val left = if (isRtl) size.width - stripeWidth else 0f
                        drawRect(
                            color = statusColor.copy(alpha = 0.88f),
                            topLeft = Offset(left, 0f),
                            size = Size(stripeWidth, size.height),
                        )
                    }
                    .padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Identity & Date row
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OrderStatusBadge(
                            status = order.status,
                            isFa = isFa,
                            customLabel = customStatusLabel,
                        )
                        if (order.isGuest) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(WooRadius.pill),
                            ) {
                                SingleLineLabel(
                                    text = if (isFa) "مهمان" else "Guest",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Total Amount hero readout
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isFa) "مبلغ کل سفارش" else "Order Total",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FormattedMoneyText(
                        formatted = money(order.total),
                        amountStyle = MaterialTheme.typography.headlineMedium,
                        amountColor = MaterialTheme.colorScheme.onSurface,
                        unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        animated = true,
                        reducedMotion = reducedMotion,
                    )
                    val metaSummary = buildList {
                        add(itemQtyLabel)
                        if (order.paymentMethodTitle.isNotBlank()) add(order.paymentMethodTitle)
                        if (order.shippingMethodTitle.isNotBlank()) add(order.shippingMethodTitle)
                    }.joinToString(" · ")
                    Text(
                        text = metaSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f))

                // Status selector with confirmation guard
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isFa) "تغییر وضعیت سفارش" else "Update Status",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!isOnline || !canWrite) {
                            Text(
                                text = if (!isOnline) {
                                    if (isFa) "آفلاین" else "Offline"
                                } else {
                                    if (isFa) "فقط‌خواندنی" else "Read-only"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(
                            items = orderStatuses,
                            key = { idx, opt -> "${opt.slug}_$idx" },
                        ) { _, opt ->
                            val (label, dotColor) = orderStatusStyle(opt.slug, isFa, opt.label)
                            val isSelected = currentStatusSlug == opt.slug
                            OrdersStatusFilterChip(
                                label = label,
                                count = null,
                                dotColor = dotColor,
                                selected = isSelected,
                                enabled = isOnline && canWrite,
                                isFa = isFa,
                                onClick = { if (!isSelected) onSelectStatus(opt.slug) },
                                modifier = Modifier.testTag("order_status_chip_${opt.slug}"),
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f))

                // Routine actions lead the hierarchy cleanly
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackPrimary = shouldStackRow(maxWidth, fontScale, 320f)
                    val invoiceBtn: @Composable (Modifier) -> Unit = { m ->
                        Button(
                            onClick = onOpenInvoice,
                            shape = RoundedCornerShape(WooRadius.control),
                            modifier = m
                                .heightIn(min = 48.dp)
                                .testTag("open_invoice_dialog_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "صدور فاکتور PDF" else "PDF Invoice")
                        }
                    }
                    val shareBtn: @Composable (Modifier) -> Unit = { m ->
                        FilledTonalButton(
                            onClick = onShare,
                            shape = RoundedCornerShape(WooRadius.control),
                            modifier = m
                                .heightIn(min = 48.dp)
                                .testTag("order_detail_hero_share_button"),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "اشتراک‌گذاری" else "Share")
                        }
                    }
                    if (stackPrimary) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            invoiceBtn(Modifier.fillMaxWidth())
                            shareBtn(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            invoiceBtn(Modifier.weight(1f))
                            shareBtn(Modifier.weight(0.75f))
                        }
                    }
                }
            }

            // Quiet, visually separated destructive footer so Refund never competes with routine actions
            if (isOnline && canWrite) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isFa) "اقدام مالی حساس" else "Financial action",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    TextButton(
                        onClick = onOpenRefund,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_refund_dialog_button"),
                    ) {
                        Icon(Icons.Outlined.CurrencyExchange, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "ثبت بازپرداخت" else "Register Refund", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SectionTitleRow(
    title: String,
    icon: ImageVector,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
internal fun OrderDetailCardSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(WooRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderDetailCustomerCard(
    order: Order,
    isFa: Boolean,
    onDialPhone: (String) -> Unit,
    onQuickSms: () -> Unit,
    onEmail: () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val billingLocalized = remember(order.billing, isFa) { order.billing.formatLocalized(isFa) }
    val shippingLocalized = remember(order.shipping, isFa) { order.shipping.formatLocalized(isFa) }
    val initial = remember(order.customerDisplayName) {
        order.customerDisplayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    }
    val hasAnyContact = order.billing.phone.isNotBlank() ||
        order.billing.email.isNotBlank() ||
        billingLocalized.isNotBlank() ||
        shippingLocalized.isNotBlank()

    OrderDetailCardSurface(modifier = Modifier.testTag("order_detail_customer_card")) {
        Column(
            modifier = Modifier.padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitleRow(
                title = if (isFa) "اطلاعات مشتری" else "Customer",
                icon = Icons.Outlined.Person,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = order.customerDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (order.billing.phone.isNotBlank()) {
                        Text(
                            text = order.billing.phone,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (order.billing.email.isNotBlank()) {
                        Text(
                            text = order.billing.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (order.billing.phone.isNotBlank() || order.billing.email.isNotBlank()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (order.billing.phone.isNotBlank()) {
                        FilledTonalButton(
                            onClick = { onDialPhone(order.billing.phone) },
                            shape = RoundedCornerShape(WooRadius.pill),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("order_contact_call_button"),
                        ) {
                            Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "تماس" else "Call")
                        }
                        FilledTonalButton(
                            onClick = onQuickSms,
                            shape = RoundedCornerShape(WooRadius.pill),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("order_contact_sms_button"),
                        ) {
                            Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "پیامک" else "SMS")
                        }
                    }
                    if (order.billing.email.isNotBlank()) {
                        FilledTonalButton(
                            onClick = onEmail,
                            shape = RoundedCornerShape(WooRadius.pill),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("order_contact_email_button"),
                        ) {
                            Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "ایمیل" else "Email")
                        }
                    }
                }
            }

            if (!hasAnyContact) {
                Text(
                    text = if (isFa) "اطلاعات تماس یا آدرس ثبت نشده است." else "No contact details or addresses on file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (billingLocalized.isNotBlank() || shippingLocalized.isNotBlank()) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val sideBySide = billingLocalized.isNotBlank() &&
                        shippingLocalized.isNotBlank() &&
                        !shouldStackRow(maxWidth, fontScale, 440f)
                    if (sideBySide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AddressWell(
                                label = if (isFa) "آدرس صورتحساب" else "Billing Address",
                                address = billingLocalized,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("order_billing_address"),
                            )
                            AddressWell(
                                label = if (isFa) "آدرس ارسال" else "Shipping Address",
                                address = shippingLocalized,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("order_shipping_address"),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (billingLocalized.isNotBlank()) {
                                AddressWell(
                                    label = if (isFa) "آدرس صورتحساب" else "Billing Address",
                                    address = billingLocalized,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("order_billing_address"),
                                )
                            }
                            if (shippingLocalized.isNotBlank()) {
                                AddressWell(
                                    label = if (isFa) "آدرس ارسال" else "Shipping Address",
                                    address = shippingLocalized,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("order_shipping_address"),
                                )
                            }
                        }
                    }
                }
            }

            if (order.paymentMethodTitle.isNotBlank() || order.shippingMethodTitle.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (order.paymentMethodTitle.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CreditCard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${if (isFa) "پرداخت:" else "Payment:"} ${order.paymentMethodTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (order.shippingMethodTitle.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalShipping,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${if (isFa) "ارسال:" else "Shipping:"} ${order.shippingMethodTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddressWell(
    label: String,
    address: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
        shape = RoundedCornerShape(WooRadius.control),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = address,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun OrderDetailLoadingSkeleton() {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = WooSpacing.screenHorizontal, vertical = WooSpacing.xs),
    ) {
        val isWide = maxWidth >= 820.dp
        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1140.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                ) {
                    SkeletonBox(heightDp = 248)
                    SkeletonBox(heightDp = 176)
                    SkeletonBox(heightDp = 152)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
                ) {
                    SkeletonBox(heightDp = 320)
                    SkeletonBox(heightDp = 180)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1140.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
            ) {
                SkeletonBox(heightDp = 248)
                SkeletonBox(heightDp = 290)
                SkeletonBox(heightDp = 156)
                SkeletonBox(heightDp = 172)
            }
        }
    }
}
