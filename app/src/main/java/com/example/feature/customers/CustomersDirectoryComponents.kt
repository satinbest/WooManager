package com.example.feature.customers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.CurrencyFormatter
import com.example.core.designsystem.FormattedMoneyText
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.SkeletonBox
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.pressScale
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.PersianNumbers
import com.example.domain.usecase.GuestBuyerSummary

@Composable
internal fun CustomersDirectoryHeader(
    title: String,
    totalItems: Int,
    loadedRegisteredCount: Int,
    guestCount: Int,
    lastSyncLabel: String?,
    isOnline: Boolean,
    isFa: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val badgeCount = if (totalItems > 0) totalItems else loadedRegisteredCount
                if (badgeCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(WooRadius.pill),
                        modifier = Modifier.testTag("customers_total_badge"),
                    ) {
                        SingleLineLabel(
                            text = PersianNumbers.formatDigits(badgeCount.toString(), isFa),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            if (guestCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(WooRadius.pill),
                ) {
                    SingleLineLabel(
                        text = if (isFa) "${PersianNumbers.formatDigits(guestCount.toString(), true)} مهمان"
                        else "$guestCount guests",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
        if (isOnline && !lastSyncLabel.isNullOrBlank()) {
            Text(
                text = if (isFa) "آخرین بروزرسانی: $lastSyncLabel" else "Updated: $lastSyncLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun CustomersSearchBar(
    query: String,
    isFa: Boolean,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = if (isFa) "جستجو نام یا ایمیل مشتری..." else "Search customer name or email...",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)),
                exit = fadeOut(tween(if (reducedMotion) 0 else 110)),
            ) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("customers_clear_search_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = if (isFa) "پاک کردن جستجو" else "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(WooRadius.control),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("customers_search_input"),
    )
}

@Composable
internal fun CustomersPartialErrorBanner(
    message: String,
    retryLabel: String,
    isFa: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberWooAnalyticsPalette()
    val fontScale = LocalDensity.current.fontScale
    Surface(
        shape = RoundedCornerShape(WooRadius.control),
        color = palette.warning.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.30f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("customers_partial_error_banner"),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            val stack = shouldStackRow(maxWidth, fontScale, 320f)
            val info: @Composable (Modifier) -> Unit = { m ->
                Row(
                    modifier = m,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = palette.warning,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFa) "بروزرسانی ناقص بود" else "Refresh failed",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = message,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (stack) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    info(Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("customers_partial_retry_button"),
                    ) { SingleLineLabel(retryLabel) }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    info(Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("customers_partial_retry_button"),
                    ) { SingleLineLabel(retryLabel) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RefinedCustomerCard(
    item: CustomerDisplayItem,
    selected: Boolean,
    currency: String,
    toToman: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFa = language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    val palette = rememberWooAnalyticsPalette()
    val customer = item.enriched
    val fontScale = LocalDensity.current.fontScale
    val spentText = CurrencyFormatter.format(customer.totalSpent, currency, toToman, language)
    val interaction = remember { MutableInteractionSource() }

    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
        animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
        label = "customer_card_border",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 1.8.dp else 1.dp,
        animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
        label = "customer_card_border_w",
    )
    val cardBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surface,
        animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
        label = "customer_card_bg",
    )
    val avatarBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.80f),
        animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
        label = "customer_avatar_bg",
    )
    val avatarFg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
        animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
        label = "customer_avatar_fg",
    )

    val secondaryContact = customer.email.ifBlank { customer.billing.phone }

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(WooRadius.card),
        color = cardBg,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, reducedMotion)
            .semantics { this.selected = selected }
            .testTag("customer_card_${customer.id}"),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            val stackPrice = shouldStackRow(maxWidth, fontScale, 320f)
            val identityRow: @Composable (Modifier) -> Unit = { m ->
                Row(
                    modifier = m,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(avatarBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.displayInitial,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = avatarFg,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = customer.fullName.ifBlank { if (isFa) "مشتری بی‌نام" else "Unnamed Customer" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (secondaryContact.isNotBlank()) {
                            Text(
                                text = secondaryContact,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isFa) "${PersianNumbers.formatDigits(customer.ordersCount.toString(), true)} سفارش"
                                else "${customer.ordersCount} orders",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            if (item.statsSource == CustomerStatsSource.SUPPLEMENTED_BY_LOADED_ORDERS) {
                                Text(
                                    text = if (isFa) "· تکمیل‌شده از سفارش‌های بارگذاری‌شده" else "· + loaded orders",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.warning,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (stackPrice) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    identityRow(Modifier.fillMaxWidth())
                    FormattedMoneyText(
                        formatted = spentText,
                        amountStyle = MaterialTheme.typography.labelLarge,
                        amountColor = MaterialTheme.colorScheme.onSurface,
                        unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 56.dp),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    identityRow(Modifier.weight(1f))
                    FormattedMoneyText(
                        formatted = spentText,
                        amountStyle = MaterialTheme.typography.labelLarge,
                        amountColor = MaterialTheme.colorScheme.onSurface,
                        unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GuestBuyersSectionHeader(
    guestCount: Int,
    ordersScope: OrdersScopeSummary,
    isFa: Boolean,
    modifier: Modifier = Modifier,
) {
    val scopeNote = when {
        ordersScope.isPartial && ordersScope.knownTotalCount != null -> {
            if (isFa) {
                "استخراج‌شده از ${PersianNumbers.formatDigits(ordersScope.loadedCount.toString(), true)} سفارش بارگذاری‌شده (از کل ${PersianNumbers.formatDigits(ordersScope.knownTotalCount.toString(), true)}) · حساب کاربری ثبت‌شده نیستند"
            } else {
                "Derived from ${ordersScope.loadedCount} loaded orders (of ${ordersScope.knownTotalCount} total) · not registered accounts"
            }
        }
        else -> {
            if (isFa) {
                "استخراج‌شده از ${PersianNumbers.formatDigits(ordersScope.loadedCount.toString(), true)} سفارش بارگذاری‌شده · حساب کاربری ثبت‌شده نیستند"
            } else {
                "Derived from ${ordersScope.loadedCount} currently loaded orders · not registered accounts"
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("guest_buyers_section_header"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (isFa) "خریداران مهمان" else "Guest Buyers",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(WooRadius.pill),
            ) {
                SingleLineLabel(
                    text = PersianNumbers.formatDigits(guestCount.toString(), isFa),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 1.dp).size(14.dp),
            )
            Text(
                text = scopeNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RefinedGuestBuyerCard(
    summary: GuestBuyerSummary,
    currency: String,
    toToman: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFa = language == AppLanguage.FA
    val fontScale = LocalDensity.current.fontScale
    val spentText = CurrencyFormatter.format(summary.totalSpent, currency, toToman, language)
    val orderNumText = "#${PersianNumbers.formatDigits(summary.latestOrder.number, isFa)}"
    val interaction = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(WooRadius.card),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, reducedMotion)
            .testTag("guest_buyer_card_${summary.key}"),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            val stackPrice = shouldStackRow(maxWidth, fontScale, 320f)
            val infoRow: @Composable (Modifier) -> Unit = { m ->
                Row(
                    modifier = m,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = if (isFa) "خریدار مهمان" else "Guest buyer",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = summary.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                SingleLineLabel(
                                    text = if (isFa) "مهمان" else "Guest",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                        Text(
                            text = listOfNotNull(
                                summary.contact.takeIf { it.isNotBlank() },
                                if (isFa) "${PersianNumbers.formatDigits(summary.ordersCount.toString(), true)} سفارش بارگذاری‌شده"
                                else "${summary.ordersCount} loaded orders",
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (stackPrice) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    infoRow(Modifier.fillMaxWidth())
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = orderNumText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            softWrap = false,
                        )
                        FormattedMoneyText(
                            formatted = spentText,
                            amountStyle = MaterialTheme.typography.labelLarge,
                            amountColor = MaterialTheme.colorScheme.onSurface,
                            unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    infoRow(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        FormattedMoneyText(
                            formatted = spentText,
                            amountStyle = MaterialTheme.typography.labelLarge,
                            amountColor = MaterialTheme.colorScheme.onSurface,
                            unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = orderNumText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            softWrap = false,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = if (isFa) "مشاهده آخرین سفارش مهمان" else "Open latest guest order",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CustomersLoadingSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = WooSpacing.screenHorizontal, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(5) { SkeletonBox(heightDp = 82) }
    }
}
