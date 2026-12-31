package com.example.feature.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.*
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.Order
import com.example.domain.model.StoreConnection
import com.example.feature.notifications.NotificationFormatter
import java.math.BigDecimal
import java.util.Locale

data class MetricCellData(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val accentColor: Color,
    val isMoney: Boolean = false,
    val subtitle: String? = null,
    val onClick: (() -> Unit)? = null,
)

@Composable
fun DashboardTopHeader(
    store: StoreConnection?,
    strings: AppStrings,
    language: AppLanguage,
    isOnline: Boolean,
    isRefreshing: Boolean,
    lastSyncLabel: String?,
    unreadNotifications: Int,
    onOpenNotifications: () -> Unit,
    onNavigateStores: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    updateAvailableTag: String? = null,
    updateBellTriggerTag: String? = null,
    onUpdateBellAnimated: (String) -> Unit = {},
) {
    val isFa = language == AppLanguage.FA
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val bellRotation = remember { Animatable(0f) }

    // Restrained two-oscillation rotation when a newly discovered release arrives while visible.
    LaunchedEffect(updateBellTriggerTag, reducedMotion) {
        val tag = updateBellTriggerTag?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (reducedMotion) {
            bellRotation.snapTo(0f)
        } else {
            bellRotation.snapTo(0f)
            bellRotation.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 680
                    12f at 110
                    -10f at 240
                    7f at 380
                    -5f at 520
                    0f at 680
                },
            )
        }
        onUpdateBellAnimated(tag)
    }

    val badgeLabel = remember(unreadNotifications, language) {
        NotificationFormatter.badgeText(unreadNotifications, language)
    }
    val hasUpdate = !updateAvailableTag.isNullOrBlank()
    val bellDesc = buildString {
        if (unreadNotifications > 0) {
            append(
                if (isFa) "مرکز اعلان‌ها، ${PersianNumbers.formatDigits(unreadNotifications.toString(), true)} اعلان خوانده‌نشده"
                else "Notifications, $unreadNotifications unread",
            )
        } else {
            append(if (isFa) "مرکز اعلان‌ها" else "Notifications")
        }
        if (hasUpdate) {
            append(
                if (isFa) "، بروزرسانی جدید برنامه ($updateAvailableTag) موجود است"
                else ", new app update ($updateAvailableTag) available",
            )
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box {
                StoreFaviconAvatar(
                    faviconUrl = store?.faviconUrl.orEmpty(),
                    contentDescription = store?.name ?: strings.appName,
                    size = 40.dp,
                )
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .align(Alignment.BottomEnd)
                        .offset(x = 1.dp, y = 1.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(if (isOnline) palette.positive else palette.warning),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = store?.name ?: strings.appName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = if (isOnline) {
                            if (isFa) "آنلاین" else "Online"
                        } else {
                            if (isFa) "آفلاین" else "Offline"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOnline) palette.positive else palette.warning,
                        maxLines = 1,
                    )
                    if (!lastSyncLabel.isNullOrBlank()) {
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        )
                        Text(
                            text = lastSyncLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenNotifications,
                modifier = Modifier.testTag("dashboard_notifications_button"),
            ) {
                BadgedBox(
                    badge = {
                        if (badgeLabel != null) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.testTag("dashboard_notifications_badge"),
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (unreadNotifications > 0 || hasUpdate) Icons.Outlined.NotificationsActive else Icons.Outlined.Notifications,
                        contentDescription = bellDesc,
                        tint = if (hasUpdate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(bellRotation.value),
                    )
                }
            }
            IconButton(
                onClick = onNavigateStores,
                modifier = Modifier.testTag("switch_store_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Storefront,
                    contentDescription = strings.moreStores,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            val refreshRotation = if (isRefreshing && !reducedMotion) {
                val inf = rememberInfiniteTransition(label = "dash_refresh")
                inf.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(820, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "refresh_spin",
                ).value
            } else 0f
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("refresh_dashboard_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = strings.retry,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(refreshRotation),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeroRevenueCard(
    metrics: DashboardMetrics,
    rangeLabel: String,
    isFa: Boolean,
    strings: AppStrings,
    money: (BigDecimal) -> String,
    num: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val comparison = metrics.comparisonPercent
    val compText = comparison?.let {
        val sign = if (it > 0) "+" else ""
        PersianNumbers.formatDigits(String.format(Locale.US, "%s%.1f%%", sign, it), isFa)
    }
    val sparklineValues = remember(metrics.salesSeries) {
        metrics.salesSeries.map { bucket ->
            val v = bucket.netSales.toFloat()
            if (v.isFinite()) v.coerceAtLeast(0f) else 0f
        }
    }

    Surface(
        modifier = modifier.border(
            width = 1.dp,
            color = palette.heroBorder,
            shape = RoundedCornerShape(WooRadius.hero),
        ),
        shape = RoundedCornerShape(WooRadius.hero),
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(palette.heroStart, palette.heroMid, palette.heroEnd),
                    ),
                ),
        ) {
            // Restrained atmospheric tonal sheen (no neon glow orbs)
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.heroOrbPrimary, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.0f),
                        radius = size.maxDimension * 0.62f,
                    ),
                    radius = size.maxDimension * 0.62f,
                    center = Offset(size.width * 0.12f, size.height * 0.0f),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${strings.netSales} · $rangeLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.heroMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (metrics.isOrdersPartial) {
                            Surface(
                                color = palette.warning.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(WooRadius.pill),
                                modifier = Modifier.testTag("hero_partial_badge"),
                            ) {
                                SingleLineLabel(
                                    text = if (isFa) "ناقص" else "Partial",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.heroContent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        if (compText != null) {
                            TrendPill(
                                label = compText,
                                trendValue = comparison,
                                onDarkSurface = true,
                            )
                        }
                    }

                    FormattedMoneyText(
                        formatted = money(metrics.netSales),
                        amountStyle = MaterialTheme.typography.displayMedium,
                        amountColor = palette.heroContent,
                        unitColor = palette.heroMuted,
                        animated = true,
                        reducedMotion = reducedMotion,
                    )

                    if (compText != null) {
                        Text(
                            text = if (isFa) "$compText نسبت به دوره قبل" else "$compText vs previous period",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.heroMuted.copy(alpha = 0.80f),
                        )
                    }
                }

                if (sparklineValues.size >= 2) {
                    MiniSparkline(
                        values = sparklineValues,
                        lineColor = palette.positive,
                        height = 34.dp,
                        reducedMotion = reducedMotion,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = palette.heroDivider)
                    val fontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackStats = shouldStackRow(maxWidth, fontScale, 330f)
                        if (stackStats) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroMiniStat(strings.grossSales, money(metrics.grossSales), palette.heroMuted, palette.heroContent, isMoney = true)
                                HeroMiniStat(strings.ordersCount, num(metrics.ordersCount), palette.heroMuted, palette.heroContent)
                                HeroMiniStat(strings.avgOrderValue, money(metrics.averageOrderValue), palette.heroMuted, palette.heroContent, isMoney = true)
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                HeroMiniStat(strings.grossSales, money(metrics.grossSales), palette.heroMuted, palette.heroContent, isMoney = true, modifier = Modifier.weight(1f))
                                HeroMiniStat(strings.ordersCount, num(metrics.ordersCount), palette.heroMuted, palette.heroContent, modifier = Modifier.weight(0.55f))
                                HeroMiniStat(strings.avgOrderValue, money(metrics.averageOrderValue), palette.heroMuted, palette.heroContent, isMoney = true, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    isMoney: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (isMoney) {
            FormattedMoneyText(
                formatted = value,
                amountStyle = MaterialTheme.typography.titleSmall,
                amountColor = valueColor,
                unitColor = labelColor,
            )
        } else {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = valueColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Unified, calm metric surface holding 4 KPI cells separated by hairline dividers.
 * Eliminates the clutter of 4 separate identical bordered cards and uses zero IntrinsicSize.
 */
@Composable
fun RefinedMetricGroupCard(
    cells: List<MetricCellData>,
    forceStack: Boolean,
    singleRow: Boolean,
    modifier: Modifier = Modifier,
) {
    if (cells.isEmpty()) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WooRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
        when {
            singleRow -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    cells.forEachIndexed { idx, cell ->
                        if (idx > 0) {
                            Box(
                                modifier = Modifier
                                    .padding(vertical = 12.dp)
                                    .width(1.dp)
                                    .height(48.dp)
                                    .background(dividerColor),
                            )
                        }
                        RefinedMetricCell(cell = cell, modifier = Modifier.weight(1f))
                    }
                }
            }
            forceStack -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    cells.forEachIndexed { idx, cell ->
                        if (idx > 0) HorizontalDivider(color = dividerColor)
                        RefinedMetricCell(cell = cell, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            else -> {
                val rows = cells.chunked(2)
                Column(modifier = Modifier.fillMaxWidth()) {
                    rows.forEachIndexed { rowIdx, pair ->
                        if (rowIdx > 0) HorizontalDivider(color = dividerColor)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                        ) {
                            pair.forEachIndexed { colIdx, cell ->
                                if (colIdx > 0) {
                                    Box(
                                        modifier = Modifier
                                            .padding(vertical = 12.dp)
                                            .width(1.dp)
                                            .height(48.dp)
                                            .background(dividerColor),
                                    )
                                }
                                RefinedMetricCell(cell = cell, modifier = Modifier.weight(1f))
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RefinedMetricCell(
    cell: MetricCellData,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val baseMod = modifier
        .then(
            if (cell.onClick != null) {
                Modifier
                    .pressScale(interaction, reducedMotion, pressedScale = 0.98f)
                    .clickable(interactionSource = interaction, indication = ripple()) { cell.onClick.invoke() }
            } else Modifier
        )
        .padding(horizontal = 14.dp, vertical = 13.dp)

    Column(
        modifier = baseMod,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = cell.icon,
                contentDescription = null,
                tint = cell.accentColor,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = cell.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (cell.isMoney) {
            FormattedMoneyText(
                formatted = cell.value,
                amountStyle = MaterialTheme.typography.titleMedium,
                amountColor = MaterialTheme.colorScheme.onSurface,
                unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                animated = true,
                reducedMotion = reducedMotion,
            )
        } else {
            AnimatedKpiText(
                text = cell.value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                reducedMotion = reducedMotion,
            )
        }
        if (!cell.subtitle.isNullOrBlank()) {
            Text(
                text = cell.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FinancialBreakdownCard(
    metrics: DashboardMetrics,
    isFa: Boolean,
    strings: AppStrings,
    money: (BigDecimal) -> String,
    onNavigateReports: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    var expanded by remember { mutableStateOf(false) }

    val shares = remember(
        metrics.grossSales, metrics.netSales, metrics.taxTotal,
        metrics.shippingTotal, metrics.discountTotal, metrics.refundsTotal,
    ) {
        DashboardVisualMath.computeFinancialShares(
            gross = metrics.grossSales,
            net = metrics.netSales,
            tax = metrics.taxTotal,
            shipping = metrics.shippingTotal,
            discount = metrics.discountTotal,
            refunds = metrics.refundsTotal,
        )
    }

    WooCard(
        modifier = modifier.animateContentSize(
            animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring(),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader(
                title = if (isFa) "تفکیک دقیق مالی" else "Financial Breakdown",
                actionText = strings.moreReports,
                onActionClick = onNavigateReports,
            )

            // Calm proportional Net vs Deductions bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(WooRadius.pill))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    if (shares.netShare > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(shares.netShare)
                                .background(palette.positive),
                        )
                    }
                    if (shares.discountShare > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(shares.discountShare)
                                .background(palette.warning),
                        )
                    }
                    if (shares.refundsShare > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(shares.refundsShare)
                                .background(palette.negative),
                        )
                    }
                    val remaining = (1f - shares.netShare - shares.discountShare - shares.refundsShare).coerceAtLeast(0f)
                    if (remaining > 0.01f) {
                        Spacer(modifier = Modifier.weight(remaining))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isFa) "خالص در برابر کسورات" else "Net vs deductions",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val netPct = PersianNumbers.formatDigits("${(shares.netShare * 100f).toInt()}%", isFa)
                    Text(
                        text = if (isFa) "$netPct خالص" else "$netPct net",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.positive,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FinancialRow(strings.grossSales, money(metrics.grossSales), MaterialTheme.colorScheme.onSurface)
                FinancialRow(strings.netSales, money(metrics.netSales), palette.positive)
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)) + expandVertically(),
                exit = fadeOut(tween(if (reducedMotion) 0 else 130)) + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f))
                    FinancialRow(strings.tax, money(metrics.taxTotal), MaterialTheme.colorScheme.onSurfaceVariant)
                    FinancialRow(strings.shipping, money(metrics.shippingTotal), MaterialTheme.colorScheme.onSurfaceVariant)
                    FinancialRow(strings.discount, money(metrics.discountTotal), palette.warning)
                    FinancialRow(strings.refunds, money(metrics.refundsTotal), palette.negative)
                }
            }

            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("dashboard_breakdown_toggle"),
            ) {
                SingleLineLabel(
                    text = if (expanded) {
                        if (isFa) "بستن جزئیات مالی" else "Hide details"
                    } else {
                        if (isFa) "مالیات، ارسال، تخفیف و مرجوعی" else "Tax, shipping, discount & refunds"
                    },
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun FinancialRow(label: String, value: String, valueColor: Color) {
    AdaptiveKeyValueRow(
        label = label,
        value = value,
        labelStyle = MaterialTheme.typography.bodyMedium,
        valueStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        valueColor = valueColor,
        valueFontWeight = FontWeight.SemiBold,
        minEffectiveWidthDp = 280f,
    )
}

/**
 * Refined single-surface quick actions bar (4-column icon-above-label, or 2x2 when narrow/large font).
 * Preserves dashboard_quick_action_0..3 test tags and 48dp+ accessible targets.
 */
@Composable
fun QuickActionsStrip(
    isFa: Boolean,
    strings: AppStrings,
    onNavigateOrders: () -> Unit,
    onNavigateInventory: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateStores: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions = listOf(
        Triple(strings.navOrders, Icons.Outlined.ShoppingBag, onNavigateOrders),
        Triple(if (isFa) "انبار" else "Inventory", Icons.Outlined.Inventory2, onNavigateInventory),
        Triple(strings.moreReports, Icons.AutoMirrored.Outlined.TrendingUp, onNavigateReports),
        Triple(strings.moreStores, Icons.Outlined.Storefront, onNavigateStores),
    )
    val fontScale = LocalDensity.current.fontScale
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WooRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
            val useTwoByTwo = shouldStackRow(maxWidth, fontScale, 320f)
            if (useTwoByTwo) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf(0 to 1, 2 to 3).forEach { (a, b) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            QuickActionTile(actions[a], a, Modifier.weight(1f))
                            QuickActionTile(actions[b], b, Modifier.weight(1f))
                        }
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    actions.forEachIndexed { idx, action ->
                        QuickActionTile(action, idx, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    action: Triple<String, ImageVector, () -> Unit>,
    idx: Int,
    modifier: Modifier = Modifier,
) {
    val (label, icon, onClick) = action
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(WooRadius.control))
            .pressScale(interaction, reducedMotion, pressedScale = 0.96f)
            .clickable(interactionSource = interaction, indication = ripple(), onClick = onClick)
            .testTag("dashboard_quick_action_$idx")
            .padding(horizontal = 6.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        SingleLineLabel(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun InventoryAttentionBanner(
    outOfStockCount: Int,
    lowStockCount: Int,
    isFa: Boolean,
    num: (Int) -> String,
    onNavigateInventory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (outOfStockCount <= 0 && lowStockCount <= 0) return
    val palette = rememberWooAnalyticsPalette()
    val accent = if (outOfStockCount > 0) palette.negative else palette.warning
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onNavigateInventory,
        interactionSource = interaction,
        shape = RoundedCornerShape(WooRadius.control),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.26f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pressScale(interaction)
            .testTag("dashboard_inventory_alert"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Icon(
                imageVector = if (outOfStockCount > 0) Icons.Outlined.RemoveShoppingCart else Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = if (isFa) "نیاز به بررسی موجودی" else "Inventory needs attention",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val summary = buildList {
                    if (outOfStockCount > 0) {
                        add(if (isFa) "${num(outOfStockCount)} ناموجود" else "$outOfStockCount out of stock")
                    }
                    if (lowStockCount > 0) {
                        add(if (isFa) "${num(lowStockCount)} کم‌موجود" else "$lowStockCount low stock")
                    }
                }.joinToString(" · ")
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = if (isFa) "رفتن به انبار" else "Open inventory",
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun TopProductsCard(
    metrics: DashboardMetrics,
    isFa: Boolean,
    strings: AppStrings,
    money: (BigDecimal) -> String,
    num: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val maxTotal = remember(metrics.topProducts) {
        metrics.topProducts.maxOfOrNull { it.total } ?: BigDecimal.ONE
    }
    val fontScale = LocalDensity.current.fontScale
    WooCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(title = strings.topProducts)
            metrics.topProducts.forEachIndexed { index, item ->
                val priceText = money(item.total)
                val share = DashboardVisualMath.computeShare(item.total, maxTotal)
                val isFirst = index == 0
                val rankBg = if (isFirst) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                val rankFg = if (isFirst) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackPrice = shouldStackRow(maxWidth, fontScale, 300f)
                        val infoRow: @Composable (Modifier) -> Unit = { m ->
                            Row(
                                modifier = m,
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(rankBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = num(index + 1),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = rankFg,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = if (stackPrice) 2 else 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (isFa) "${num(item.quantity)} فروش" else "${item.quantity} sold",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (stackPrice) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                infoRow(Modifier.fillMaxWidth())
                                FormattedMoneyText(
                                    formatted = priceText,
                                    amountStyle = MaterialTheme.typography.labelLarge,
                                    amountColor = MaterialTheme.colorScheme.onSurface,
                                    unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 36.dp),
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                infoRow(Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                FormattedMoneyText(
                                    formatted = priceText,
                                    amountStyle = MaterialTheme.typography.labelLarge,
                                    amountColor = MaterialTheme.colorScheme.onSurface,
                                    unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    AnimatedProportionBar(
                        fraction = share,
                        color = if (isFirst) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        height = 4.dp,
                    )
                }
                if (index < metrics.topProducts.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrderSummaryMiniRow(
    order: Order,
    isFa: Boolean,
    customStatusLabel: String?,
    formattedTotal: String,
    formattedDate: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontScale = LocalDensity.current.fontScale
    val (_, statusColor) = orderStatusStyle(order.status, isFa, customStatusLabel)
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(WooRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction),
    ) {
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val stripeWidth = 3.dp.toPx()
                    val left = if (isRtl) size.width - stripeWidth else 0f
                    drawRect(
                        color = statusColor.copy(alpha = 0.82f),
                        topLeft = Offset(left, 0f),
                        size = Size(stripeWidth, size.height),
                    )
                }
                .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        ) {
            val stackPrice = shouldStackRow(maxWidth, fontScale, 310f)
            val orderHeader: @Composable () -> Unit = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#${PersianNumbers.formatDigits(order.number, isFa)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                    )
                    OrderStatusBadge(status = order.status, isFa = isFa, customLabel = customStatusLabel)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = order.customerDisplayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = if (stackPrice) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (stackPrice) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    orderHeader()
                    FormattedMoneyText(
                        formatted = formattedTotal,
                        amountStyle = MaterialTheme.typography.titleSmall,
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
                    Column(modifier = Modifier.weight(1f)) {
                        orderHeader()
                    }
                    Spacer(Modifier.width(10.dp))
                    FormattedMoneyText(
                        formatted = formattedTotal,
                        amountStyle = MaterialTheme.typography.titleSmall,
                        amountColor = MaterialTheme.colorScheme.onSurface,
                        unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.wrapContentWidth(),
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardLoadingSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap)) {
        SkeletonBox(heightDp = 186)
        SkeletonBox(heightDp = 72)
        SkeletonBox(heightDp = 152)
        SkeletonBox(heightDp = 224)
        SkeletonBox(heightDp = 148)
    }
}

@Composable
fun PartialDataBanner(
    metrics: DashboardMetrics,
    isFa: Boolean,
    num: (Int) -> String,
    onRetry: () -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    val fontScale = LocalDensity.current.fontScale
    val countLines = buildList {
        if (metrics.isOrdersPartial) {
            add(
                if (metrics.ordersExpectedCount > 0) {
                    if (isFa) "سفارش‌ها: ${num(metrics.ordersFetchedCount)} از ${num(metrics.ordersExpectedCount)}"
                    else "Orders: ${metrics.ordersFetchedCount} of ${metrics.ordersExpectedCount}"
                } else {
                    if (isFa) "سفارش‌ها: ${num(metrics.ordersFetchedCount)}" else "Orders: ${metrics.ordersFetchedCount}"
                }
            )
        }
        if (metrics.isProductsPartial) {
            add(
                if (metrics.productsExpectedCount > 0) {
                    if (isFa) "محصولات: ${num(metrics.productsFetchedCount)} از ${num(metrics.productsExpectedCount)}"
                    else "Products: ${metrics.productsFetchedCount} of ${metrics.productsExpectedCount}"
                } else {
                    if (isFa) "محصولات: ${num(metrics.productsFetchedCount)}" else "Products: ${metrics.productsFetchedCount}"
                }
            )
        }
    }.joinToString(" · ")
    val reasonText = (if (isFa) metrics.partialReasonFa else metrics.partialReasonEn).trim()
    val strings = LocalAppStrings.current

    Surface(
        shape = RoundedCornerShape(WooRadius.control),
        color = palette.warning.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_partial_banner"),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            val stack = shouldStackRow(maxWidth, fontScale, 320f)
            val textBlock: @Composable (Modifier) -> Unit = { m ->
                Row(
                    modifier = m,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = palette.warning,
                        modifier = Modifier.padding(top = 2.dp).size(18.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (isFa) "نتایج ناقص است" else "Partial results",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (countLines.isNotBlank()) {
                            Text(
                                text = countLines,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (reasonText.isNotBlank()) {
                            Text(
                                text = reasonText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (stack) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    textBlock(Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_partial_retry_button"),
                    ) { SingleLineLabel(strings.retry) }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    textBlock(Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_partial_retry_button"),
                    ) { SingleLineLabel(strings.retry) }
                }
            }
        }
    }
}

@Composable
fun RangeFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        animationSpec = tween(WooMotion.FAST_MS, easing = WooMotion.EmphasizedDecel),
        label = "range_chip_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(WooMotion.FAST_MS, easing = WooMotion.EmphasizedDecel),
        label = "range_chip_fg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(WooMotion.FAST_MS),
        label = "range_chip_border",
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(WooRadius.pill),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
        ) {
            SingleLineLabel(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
            )
        }
    }
}

@Composable
fun ChartModeToggle(
    showOrders: Boolean,
    isFa: Boolean,
    onSelectOrders: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(WooRadius.pill))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(
            false to (if (isFa) "فروش خالص" else "Sales"),
            true to (if (isFa) "سفارش‌ها" else "Orders"),
        ).forEach { (isOrders, label) ->
            val selected = showOrders == isOrders
            val bg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                animationSpec = tween(WooMotion.FAST_MS, easing = WooMotion.EmphasizedDecel),
                label = "chart_toggle_bg",
            )
            Surface(
                onClick = { onSelectOrders(isOrders) },
                color = bg,
                shape = RoundedCornerShape(WooRadius.pill),
                shadowElevation = if (selected) 1.dp else 0.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(if (isOrders) "dashboard_chart_orders_tab" else "dashboard_chart_sales_tab"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    SingleLineLabel(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
