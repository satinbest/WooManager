package com.example.feature.customers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.CurrencyFormatter
import com.example.core.designsystem.AdaptiveKeyValueRow
import com.example.core.designsystem.AdaptiveTwoButtonRow
import com.example.core.designsystem.FormattedMoneyText
import com.example.core.designsystem.OrderStatusBadge
import com.example.core.designsystem.ResponsiveFormDialog
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackPair
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Customer
import com.example.domain.model.Order
import com.example.domain.model.OrderStatusHelper
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomerDetailPane(
    item: CustomerDisplayItem,
    ordersScope: OrdersScopeSummary,
    currency: String,
    toToman: Boolean,
    language: AppLanguage,
    calendarType: CalendarType,
    zoneId: ZoneId,
    statusLabels: Map<String, String>,
    canEdit: Boolean,
    isOnline: Boolean,
    isSubmitting: Boolean,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onEmail: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenOrder: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFa = language == AppLanguage.FA
    val strings = LocalAppStrings.current
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val fontScale = LocalDensity.current.fontScale
    val customer = item.enriched
    val customerOrders = item.matchedOrders

    val localizedBilling = customer.billing.formatLocalized(isFa)
    val localizedShipping = customer.shipping.formatLocalized(isFa)
        .takeIf { it.isNotBlank() && it != localizedBilling }
    val memberSince = remember(customer.dateCreated, zoneId, calendarType, language) {
        customer.dateCreated.takeIf { it.isNotBlank() }?.let {
            JalaliCalendar.formatDateTime(it, zoneId, calendarType, language)
        }?.takeIf { it.isNotBlank() }
    }
    var showMetadata by remember(customer.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring())
            .testTag("customer_detail_pane"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Identity header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = item.displayInitial,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = customer.fullName.ifBlank { if (isFa) "مشتری بی‌نام" else "Unnamed Customer" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = palette.positive.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(WooRadius.pill),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = palette.positive,
                                modifier = Modifier.size(12.dp),
                            )
                            SingleLineLabel(
                                text = if (isFa) "مشتری ثبت‌نام‌شده" else "Registered",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.positive,
                            )
                        }
                    }
                    if (customer.username.isNotBlank()) {
                        Text(
                            text = "@${customer.username}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 2. Activity summary (unified hairline surface + honest data source caption)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
            shape = RoundedCornerShape(WooRadius.control),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackStats = shouldStackPair(maxWidth, fontScale, 320f)
                    val spentBlock: @Composable (Modifier) -> Unit = { m ->
                        Column(modifier = m, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (isFa) "مجموع خرید" else "Total Spent",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FormattedMoneyText(
                                formatted = CurrencyFormatter.format(customer.totalSpent, currency, toToman, language),
                                amountStyle = MaterialTheme.typography.titleMedium,
                                amountColor = MaterialTheme.colorScheme.onSurface,
                                unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val ordersBlock: @Composable (Modifier) -> Unit = { m ->
                        Column(modifier = m, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (isFa) "تعداد سفارش" else "Orders",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = PersianNumbers.formatDigits(customer.ordersCount.toString(), isFa),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (stackStats) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            spentBlock(Modifier.fillMaxWidth())
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            ordersBlock(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            spentBlock(Modifier.weight(1.35f))
                            ordersBlock(Modifier.weight(0.65f))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                val sourceMessage = when (item.statsSource) {
                    CustomerStatsSource.SUPPLEMENTED_BY_LOADED_ORDERS -> if (isFa) {
                        "آمار با سفارش‌های بارگذاری‌شده/کش‌شده تکمیل شده است و ممکن است شامل تمام تاریخچه فروشگاه نباشد."
                    } else {
                        "Figures are supplemented by loaded/cached orders and may not reflect full store history."
                    }
                    CustomerStatsSource.WOOCOMMERCE_AND_ORDERS -> if (isFa) {
                        "مقادیر شامل آمار ووکامرس و تطبیق با سفارش‌های بارگذاری‌شده است."
                    } else {
                        "Figures reflect WooCommerce stats and/or cached orders matched locally."
                    }
                    CustomerStatsSource.WOOCOMMERCE -> if (isFa) {
                        "منبع آمار: گزارش ووکامرس"
                    } else {
                        "Source: WooCommerce customer statistics"
                    }
                    CustomerStatsSource.NONE -> if (isFa) {
                        "هنوز سفارش ثبت‌شده‌ای برای این مشتری گزارش نشده است."
                    } else {
                        "No order activity reported by WooCommerce or loaded orders yet."
                    }
                }
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("customer_stats_source_caption"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = if (item.statsSource == CustomerStatsSource.SUPPLEMENTED_BY_LOADED_ORDERS) {
                            palette.warning
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(top = 1.dp).size(14.dp),
                    )
                    Text(
                        text = sourceMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 3. Contact actions
        val hasPhone = customer.billing.phone.isNotBlank()
        val hasEmail = customer.email.isNotBlank()
        if (hasPhone || hasEmail) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (hasPhone) {
                    FilledTonalButton(
                        onClick = onCall,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("customer_call_button"),
                    ) {
                        Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "تماس" else "Call")
                    }
                    FilledTonalButton(
                        onClick = onSms,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("customer_sms_button"),
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "پیامک" else "SMS")
                    }
                }
                if (hasEmail) {
                    FilledTonalButton(
                        onClick = onEmail,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("customer_email_button"),
                    ) {
                        Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "ایمیل" else "Email")
                    }
                }
            }
        }

        // 4. Customer Information & progressive disclosure metadata
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hasEmail) {
                AdaptiveKeyValueRow(
                    label = if (isFa) "ایمیل" else "Email",
                    value = customer.email,
                    labelStyle = MaterialTheme.typography.bodySmall,
                    valueStyle = MaterialTheme.typography.bodySmall,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    valueFontWeight = FontWeight.Medium,
                    minEffectiveWidthDp = 280f,
                )
            }
            if (hasPhone) {
                AdaptiveKeyValueRow(
                    label = if (isFa) "تلفن" else "Phone",
                    value = customer.billing.phone,
                    labelStyle = MaterialTheme.typography.bodySmall,
                    valueStyle = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    valueFontWeight = FontWeight.Medium,
                    minEffectiveWidthDp = 280f,
                )
            }
            if (localizedBilling.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp).size(16.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isFa) "آدرس صورتحساب" else "Billing address",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = localizedBilling,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            val hasExtraMeta = localizedShipping != null || memberSince != null || customer.id > 0L
            if (hasExtraMeta) {
                AnimatedVisibility(
                    visible = showMetadata,
                    enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)) + expandVertically(),
                    exit = fadeOut(tween(if (reducedMotion) 0 else 120)) + shrinkVertically(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        if (localizedShipping != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isFa) "آدرس ارسال" else "Shipping address",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = localizedShipping,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (memberSince != null) {
                            AdaptiveKeyValueRow(
                                label = if (isFa) "تاریخ عضویت" else "Member since",
                                value = memberSince,
                                labelStyle = MaterialTheme.typography.bodySmall,
                                valueStyle = MaterialTheme.typography.bodySmall,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                minEffectiveWidthDp = 280f,
                            )
                        }
                        if (customer.id > 0L) {
                            AdaptiveKeyValueRow(
                                label = if (isFa) "شناسه مشتری" else "Customer ID",
                                value = "#${PersianNumbers.formatDigits(customer.id.toString(), isFa)}",
                                labelStyle = MaterialTheme.typography.bodySmall,
                                valueStyle = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                minEffectiveWidthDp = 280f,
                            )
                        }
                    }
                }
                TextButton(
                    onClick = { showMetadata = !showMetadata },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("customer_info_expand_toggle"),
                ) {
                    SingleLineLabel(
                        text = if (showMetadata) {
                            if (isFa) "بستن اطلاعات تکمیلی" else "Hide extra info"
                        } else {
                            if (isFa) "اطلاعات تکمیلی و آدرس ارسال" else "More details & shipping"
                        },
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showMetadata) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // 5. Associated Order History (loaded orders only)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(title = if (isFa) "سفارش‌های این مشتری" else "Customer Orders")
            val historyScopeText = if (isFa) {
                "نمایش ${PersianNumbers.formatDigits(customerOrders.size.toString(), true)} سفارش مطابق از ${PersianNumbers.formatDigits(ordersScope.loadedCount.toString(), true)} سفارش بارگذاری‌شده."
            } else {
                "Showing ${customerOrders.size} matching orders from ${ordersScope.loadedCount} loaded orders."
            }
            Text(
                text = historyScopeText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (customerOrders.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                    shape = RoundedCornerShape(WooRadius.control),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isFa) "در میان سفارش‌های بارگذاری‌شده، سفارشی برای این مشتری یافت نشد."
                        else "No orders matched this customer in the currently loaded orders list.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                customerOrders.take(8).forEach { ord ->
                    CustomerOrderHistoryRow(
                        order = ord,
                        fallbackCurrency = currency,
                        toToman = toToman,
                        language = language,
                        calendarType = calendarType,
                        zoneId = zoneId,
                        statusLabels = statusLabels,
                        onOpenOrder = onOpenOrder,
                    )
                }
            }
        }

        // 6. Management Actions (separated cleanly from daily contact actions)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        if (canEdit) {
            AdaptiveTwoButtonRow(
                spacing = 10.dp,
                minEffectivePerButtonDp = 128f,
                primaryFirstWhenStacked = false,
                secondary = { m ->
                    OutlinedButton(
                        onClick = onEdit,
                        enabled = !isSubmitting,
                        modifier = m.testTag("customer_edit_button"),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(strings.edit)
                    }
                },
                primary = { m ->
                    Button(
                        onClick = onDelete,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = m.testTag("customer_delete_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(strings.delete)
                    }
                },
            )
        } else {
            Text(
                text = if (!isOnline) {
                    if (isFa) "در حالت آفلاین امکان ویرایش یا حذف مشتری وجود ندارد."
                    else "Editing or deleting customers is unavailable offline."
                } else {
                    if (isFa) "کلید API این فروشگاه فقط‌خواندنی است."
                    else "This store's API key is read-only."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerOrderHistoryRow(
    order: Order,
    fallbackCurrency: String,
    toToman: Boolean,
    language: AppLanguage,
    calendarType: CalendarType,
    zoneId: ZoneId,
    statusLabels: Map<String, String>,
    onOpenOrder: (Long) -> Unit,
) {
    val isFa = language == AppLanguage.FA
    val fontScale = LocalDensity.current.fontScale
    val ordTotal = CurrencyFormatter.format(order.total, order.currency.ifBlank { fallbackCurrency }, toToman, language)

    Surface(
        onClick = { onOpenOrder(order.id) },
        shape = RoundedCornerShape(WooRadius.control),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.60f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("customer_order_row_${order.id}"),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            val stackOrdPrice = shouldStackRow(maxWidth, fontScale, 320f)
            val ordHeader: @Composable () -> Unit = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#${PersianNumbers.formatDigits(order.number, isFa)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                    )
                    OrderStatusBadge(
                        status = order.status,
                        isFa = isFa,
                        customLabel = statusLabels[OrderStatusHelper.normalizeSlug(order.status)],
                    )
                }
                Text(
                    text = JalaliCalendar.formatDateTime(order.dateCreated, zoneId, calendarType, language),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (stackOrdPrice) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ordHeader()
                    FormattedMoneyText(
                        formatted = ordTotal,
                        amountStyle = MaterialTheme.typography.labelLarge,
                        amountColor = MaterialTheme.colorScheme.onSurface,
                        unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ordHeader()
                    }
                    Spacer(Modifier.width(8.dp))
                    FormattedMoneyText(
                        formatted = ordTotal,
                        amountStyle = MaterialTheme.typography.labelLarge,
                        amountColor = MaterialTheme.colorScheme.onSurface,
                        unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = if (isFa) "باز کردن سفارش" else "Open order",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CustomerEditorDialog(
    storeId: String,
    initial: Customer?,
    isFa: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Map<String, Any?>) -> Unit,
) {
    var firstName by remember(storeId, initial?.id) { mutableStateOf(initial?.firstName.orEmpty()) }
    var lastName by remember(storeId, initial?.id) { mutableStateOf(initial?.lastName.orEmpty()) }
    var email by remember(storeId, initial?.id) { mutableStateOf(initial?.email.orEmpty()) }
    var phone by remember(storeId, initial?.id) { mutableStateOf(initial?.billing?.phone.orEmpty()) }
    var city by remember(storeId, initial?.id) { mutableStateOf(initial?.billing?.city.orEmpty()) }
    var address by remember(storeId, initial?.id) { mutableStateOf(initial?.billing?.address1.orEmpty()) }
    var emailError by remember(storeId, initial?.id) { mutableStateOf(false) }

    ResponsiveFormDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = if (initial == null) {
                    if (isFa) "افزودن مشتری جدید" else "New Customer"
                } else {
                    if (isFa) "ویرایش مشتری" else "Edit Customer"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            OutlinedTextField(
                value = firstName,
                onValueChange = { firstName = it },
                label = { Text(if (isFa) "نام" else "First name") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = lastName,
                onValueChange = { lastName = it },
                label = { Text(if (isFa) "نام خانوادگی" else "Last name") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    if (emailError && CustomersStateMath.validateCustomerEmail(it)) emailError = false
                },
                label = { Text(if (isFa) "ایمیل *" else "Email *") },
                isError = emailError,
                supportingText = if (emailError) {
                    {
                        Text(
                            if (isFa) "لطفاً یک نشانی ایمیل معتبر وارد کنید." else "Please enter a valid email address.",
                        )
                    }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().testTag("customer_editor_email_input"),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(if (isFa) "تلفن" else "Phone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text(if (isFa) "شهر" else "City") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(if (isFa) "آدرس" else "Address") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = {
                    if (!CustomersStateMath.validateCustomerEmail(email)) {
                        emailError = true
                        return@Button
                    }
                    val payload = mapOf<String, Any?>(
                        "first_name" to firstName.trim(),
                        "last_name" to lastName.trim(),
                        "email" to email.trim(),
                        "billing" to mapOf(
                            "first_name" to firstName.trim(),
                            "last_name" to lastName.trim(),
                            "phone" to phone.trim(),
                            "email" to email.trim(),
                            "city" to city.trim(),
                            "address_1" to address.trim(),
                        ),
                    )
                    onSave(payload)
                },
                enabled = !isSaving,
                modifier = btnModifier.testTag("customer_editor_save_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                SingleLineLabel(if (isFa) "ذخیره" else "Save")
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = btnModifier,
            ) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}
