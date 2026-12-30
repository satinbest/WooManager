package com.example.feature.orders

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.common.CurrencyFormatter
import com.example.core.designsystem.AnimatedKpiText
import com.example.core.designsystem.FormattedMoneyText
import com.example.core.designsystem.OfflineBanner
import com.example.core.designsystem.OrderStatusBadge
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.SkeletonBox
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.orderStatusStyle
import com.example.core.designsystem.pressScale
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Order
import java.time.ZoneId

/**
 * Calm, Refined Commerce header for the Orders List screen.
 * Shows title, subtle tabular count pill, multi-select trigger, and direction-aware sort button.
 */
@Composable
internal fun OrdersListHeader(
    title: String,
    totalItems: Int,
    sortDir: String,
    isFa: Boolean,
    onEnterSelectionMode: () -> Unit,
    onToggleSort: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDescending = sortDir != "asc"
    val sortLabel = if (isFa) {
        if (isDescending) "مرتب‌سازی: جدیدترین" else "مرتب‌سازی: قدیمی‌ترین"
    } else {
        if (isDescending) "Sort: Newest first" else "Sort: Oldest first"
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (totalItems > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(WooRadius.pill),
                ) {
                    SingleLineLabel(
                        text = PersianNumbers.formatDigits(totalItems.toString(), isFa),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = onEnterSelectionMode,
                modifier = Modifier.testTag("orders_multiselect_toggle"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Checklist,
                    contentDescription = if (isFa) "انتخاب چندتایی" else "Multi-select",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Surface(
                onClick = onToggleSort,
                shape = RoundedCornerShape(WooRadius.pill),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = sortLabel }
                    .testTag("orders_sort_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (isDescending) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    SingleLineLabel(
                        text = if (isFa) {
                            if (isDescending) "جدیدترین" else "قدیمی‌ترین"
                        } else {
                            if (isDescending) "Newest" else "Oldest"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/**
 * Contextual Royal-Plum selection header shown during multi-select mode.
 */
@Composable
internal fun OrdersSelectionTopBar(
    selectedCount: Int,
    allLoadedSelected: Boolean,
    isFa: Boolean,
    onExitSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val countLabel = if (isFa) {
        "${PersianNumbers.formatDigits(selectedCount.toString(), true)} سفارش انتخاب شد"
    } else {
        if (selectedCount == 1) "1 selected" else "$selectedCount selected"
    }
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
        shape = RoundedCornerShape(WooRadius.card),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onExitSelection,
                modifier = Modifier.testTag("orders_exit_selection_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = if (isFa) "لغو انتخاب" else "Cancel selection",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            AnimatedKpiText(
                text = countLabel,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onToggleSelectAll,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("orders_select_all_button"),
            ) {
                SingleLineLabel(
                    text = if (allLoadedSelected) {
                        if (isFa) "پاک کردن" else "Clear"
                    } else {
                        if (isFa) "انتخاب همه" else "Select All"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * Refined elevated bottom bulk-actions bar for selected orders.
 * Stacks full-width buttons cleanly on narrow screens or large font scales.
 */
@Composable
internal fun OrdersBulkActionBar(
    canBulkStatus: Boolean,
    isFa: Boolean,
    onBulkStatus: () -> Unit,
    onBulkPdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontScale = LocalDensity.current.fontScale
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = WooSpacing.md, vertical = 10.dp),
            ) {
                val stackActions = shouldStackRow(maxWidth, fontScale, 320f)
                if (stackActions) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onBulkStatus,
                            enabled = canBulkStatus,
                            shape = RoundedCornerShape(WooRadius.control),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("orders_bulk_status_button"),
                        ) {
                            Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "تغییر وضعیت" else "Status")
                        }
                        OutlinedButton(
                            onClick = onBulkPdf,
                            shape = RoundedCornerShape(WooRadius.control),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("orders_bulk_pdf_button"),
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "PDF / برچسب" else "PDF / Labels")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onBulkStatus,
                            enabled = canBulkStatus,
                            shape = RoundedCornerShape(WooRadius.control),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("orders_bulk_status_button"),
                        ) {
                            Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "تغییر وضعیت" else "Status")
                        }
                        OutlinedButton(
                            onClick = onBulkPdf,
                            shape = RoundedCornerShape(WooRadius.control),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("orders_bulk_pdf_button"),
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            SingleLineLabel(if (isFa) "PDF / برچسب" else "PDF / Labels")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Calm tonal search bar matching the Refined Commerce aesthetic.
 */
@Composable
internal fun OrdersSearchBar(
    query: String,
    isFa: Boolean,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = if (isFa) "جستجو شماره سفارش یا نام مشتری..." else "Search order # or customer...",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = if (query.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = {
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)) + scaleIn(initialScale = 0.85f),
                exit = fadeOut(tween(if (reducedMotion) 0 else 120)) + scaleOut(targetScale = 0.85f),
            ) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("orders_search_clear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = if (isFa) "پاک کردن جستجو" else "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(WooRadius.control),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("orders_search_input"),
    )
}

/**
 * Refined Commerce pill filter chip with semantic status dot and tabular count.
 */
@Composable
internal fun OrdersStatusFilterChip(
    label: String,
    count: Int?,
    dotColor: Color?,
    selected: Boolean,
    isFa: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val reducedMotion = rememberReducedMotion()
    val duration = if (reducedMotion) 0 else WooMotion.FAST_MS
    val bg by animateColorAsState(
        targetValue = when {
            selected && enabled -> MaterialTheme.colorScheme.primary
            selected && !enabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(duration, easing = WooMotion.EmphasizedDecel),
        label = "order_filter_bg",
    )
    val fg by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.onPrimary
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(duration, easing = WooMotion.EmphasizedDecel),
        label = "order_filter_fg",
    )
    val border by animateColorAsState(
        targetValue = when {
            selected && enabled -> MaterialTheme.colorScheme.primary
            selected && !enabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(duration),
        label = "order_filter_border",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(WooRadius.pill),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                selected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                !enabled -> dotColor.copy(alpha = 0.45f)
                                else -> dotColor
                            },
                        ),
                )
            }
            SingleLineLabel(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
            )
            if (count != null && count > 0) {
                Surface(
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.20f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(WooRadius.pill),
                ) {
                    SingleLineLabel(
                        text = PersianNumbers.formatDigits(count.toString(), isFa),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

/**
 * Calm offline/sync timestamp strip beneath filters.
 */
@Composable
internal fun OrdersSyncStatusBar(
    isOnline: Boolean,
    lastSyncLabel: String?,
    isFa: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!isOnline) {
        OfflineBanner(lastSyncLabel = lastSyncLabel, modifier = modifier)
    } else if (!lastSyncLabel.isNullOrBlank()) {
        Text(
            text = if (isFa) "آخرین بروزرسانی: $lastSyncLabel" else "Updated: $lastSyncLabel",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            modifier = modifier,
        )
    }
}

/**
 * Refined Commerce order card.
 * Uses drawBehind for the full-height RTL/LTR-safe status stripe (zero IntrinsicSize usage).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun RefinedOrderListCard(
    order: Order,
    currency: String,
    isFa: Boolean,
    convertIrrToToman: Boolean,
    language: AppLanguage,
    calendarType: CalendarType,
    zoneId: ZoneId,
    customStatusLabel: String?,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onOpenOrder: () -> Unit,
    onOpenInvoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontScale = LocalDensity.current.fontScale
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reducedMotion = rememberReducedMotion()
    val duration = if (reducedMotion) 0 else WooMotion.FAST_MS
    val interaction = remember { MutableInteractionSource() }
    val statusColor = remember(order.status, isFa, customStatusLabel) {
        orderStatusStyle(order.status, isFa, customStatusLabel).second
    }
    val formattedTotal = remember(order.total, order.currency, currency, convertIrrToToman, language) {
        CurrencyFormatter.format(
            order.total,
            order.currency.ifBlank { currency },
            convertIrrToToman,
            language,
        )
    }
    val formattedDate = remember(order.dateCreated, zoneId, calendarType, language) {
        JalaliCalendar.formatDateTime(order.dateCreated, zoneId, calendarType, language)
    }
    val totalItemQty = remember(order.lineItems) {
        order.lineItems.sumOf { it.quantity }
    }
    val itemCountText = if (isFa) {
        "${PersianNumbers.formatDigits(totalItemQty.toString(), true)} قلم کالا"
    } else {
        if (totalItemQty == 1) "1 item" else "$totalItemQty items"
    }

    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(duration, easing = WooMotion.EmphasizedDecel),
        label = "order_card_border",
    )
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(duration, easing = WooMotion.EmphasizedDecel),
        label = "order_card_bg",
    )
    val borderWidth by animateFloatAsState(
        targetValue = if (isSelected) 1.6f else 1f,
        animationSpec = tween(duration),
        label = "order_card_border_w",
    )
    val shape = RoundedCornerShape(WooRadius.card)

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(borderWidth.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, reducedMotion, pressedScale = 0.985f)
            .clip(shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = { if (isSelectionMode) onToggleSelect() else onOpenOrder() },
                onLongClick = { onToggleSelect() },
            )
            .testTag("order_card_${order.id}"),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val stripeWidth = 3.dp.toPx()
                    val left = if (isRtl) size.width - stripeWidth else 0f
                    drawRect(
                        color = statusColor.copy(alpha = if (isSelected) 1f else 0.80f),
                        topLeft = Offset(left, 0f),
                        size = Size(stripeWidth, size.height),
                    )
                }
                .padding(start = 17.dp, end = 14.dp, top = 13.dp, bottom = 10.dp),
        ) {
            val stackPrice = shouldStackRow(maxWidth, fontScale, 320f)
            val badgesHeader: @Composable () -> Unit = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(
                        visible = isSelectionMode,
                        enter = fadeIn(tween(duration)) + expandHorizontally(tween(duration, easing = WooMotion.EmphasizedDecel)),
                        exit = fadeOut(tween(if (reducedMotion) 0 else 120)) + shrinkHorizontally(tween(if (reducedMotion) 0 else 120)),
                    ) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = null,
                            modifier = Modifier.testTag("order_checkbox_${order.id}"),
                        )
                    }
                    Text(
                        text = "#${PersianNumbers.formatDigits(order.number, isFa)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        softWrap = false,
                    )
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
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (stackPrice) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        badgesHeader()
                        FormattedMoneyText(
                            formatted = formattedTotal,
                            amountStyle = MaterialTheme.typography.titleMedium,
                            amountColor = MaterialTheme.colorScheme.onSurface,
                            unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            reducedMotion = reducedMotion,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            badgesHeader()
                        }
                        Spacer(Modifier.width(10.dp))
                        FormattedMoneyText(
                            formatted = formattedTotal,
                            amountStyle = MaterialTheme.typography.titleSmall,
                            amountColor = MaterialTheme.colorScheme.onSurface,
                            unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.wrapContentWidth(),
                        )
                    }
                }

                Text(
                    text = order.customerDisplayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = itemCountText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AnimatedVisibility(
                        visible = !isSelectionMode,
                        enter = fadeIn(tween(duration)),
                        exit = fadeOut(tween(if (reducedMotion) 0 else 120)),
                    ) {
                        IconButton(
                            onClick = onOpenInvoice,
                            modifier = Modifier.testTag("order_card_invoice_${order.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                contentDescription = if (isFa) "صدور فاکتور PDF" else "Invoice PDF",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shimmering loading placeholders matching the Refined Order card rhythm.
 */
@Composable
internal fun OrdersListLoadingSkeleton(
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 1200.dp)
            .padding(horizontal = WooSpacing.screenHorizontal),
    ) {
        val columns = if (maxWidth >= 660.dp) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(if (columns == 2) 4 else 5) {
                if (columns == 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SkeletonBox(heightDp = 128, modifier = Modifier.weight(1f))
                        SkeletonBox(heightDp = 128, modifier = Modifier.weight(1f))
                    }
                } else {
                    SkeletonBox(heightDp = 128)
                }
            }
        }
    }
}
