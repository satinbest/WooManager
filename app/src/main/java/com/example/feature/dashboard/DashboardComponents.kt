package com.example.feature.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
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
) {
    val isFa = language == AppLanguage.FA
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val badgeLabel = remember(unreadNotifications, language) {
        NotificationFormatter.badgeText(unreadNotifications, language)
    }
    val bellDesc = if (unreadNotifications > 0) {
        if (isFa) "مرکز اعلان‌ها، ${PersianNumbers.formatDigits(unreadNotifications.toString(), true)} اعلان خوانده‌نشده"
        else "Notifications, $unreadNotifications unread"
    } else {
        if (isFa) "مرکز اعلان‌ها" else "Notifications"
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WooSpacing.md),
        ) {
            Box {
                StoreFaviconAvatar(
                    faviconUrl = store?.faviconUrl.orEmpty(),
                    contentDescription = store?.name ?: strings.appName,
                    size = 44.dp,
                )
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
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
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (isOnline) {
                            if (isFa) "آنلاین • API v3" else "Online • API v3"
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
                            text = "•",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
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
                        imageVector = if (unreadNotifications > 0) Icons.Outlined.NotificationsActive else Icons.Outlined.Notifications,
                        contentDescription = bellDesc,
                        tint = MaterialTheme.colorScheme.onSurface,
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
                    tint = MaterialTheme.colorScheme.onSurface,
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
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.rotate(refreshRotation),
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
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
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
            // Subtle architectural gradient orbs
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.heroOrbPrimary, Color.Transparent),
                        center = Offset(size.width * 0.14f, size.height * 0.12f),
                        radius = size.maxDimension * 0.56f,
                    ),
                    radius = size.maxDimension * 0.56f,
                    center = Offset(size.width * 0.14f, size.height * 0.12f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.heroOrbAccent, Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.90f),
                        radius = size.maxDimension * 0.48f,
                    ),
                    radius = size.maxDimension * 0.48f,
                    center = Offset(size.width * 0.90f, size.height * 0.90f),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(WooSpacing.heroPadding),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(WooSpacing.sm)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${strings.netSales} • $rangeLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.heroMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (metrics.isOrdersPartial) {
                            Surface(
                                color = palette.warning.copy(alpha = 0.34f),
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

                    AnimatedKpiText(
                        text = money(metrics.netSales),
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.heroContent,
                        fontWeight = FontWeight.Bold,
                        reducedMotion = reducedMotion,
                    )

                    if (compText != null) {
                        Text(
                            text = if (isFa) "$compText نسبت به دوره قبل" else "$compText vs previous period",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.heroMuted.copy(alpha = 0.85f),
                        )
                    }

                    if (sparklineValues.size >= 2) {
                        Spacer(Modifier.height(2.dp))
                        MiniSparkline(
                            values = sparklineValues,
                            lineColor = palette.positive,
                            height = 40.dp,
                            reducedMotion = reducedMotion,
                        )
                    }
                }

                Column {
                    Spacer(Modifier.height(WooSpacing.md))
                    HorizontalDivider(color = palette.heroDivider)
                    Spacer(Modifier.height(WooSpacing.md))
                    val fontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackStats = shouldStackRow(maxWidth, fontScale, 340f)
                        if (stackStats) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroMiniStat(strings.grossSales, money(metrics.grossSales), palette.heroMuted, palette.heroContent)
                                HeroMiniStat(strings.ordersCount, num(metrics.ordersCount), palette.heroMuted, palette.heroContent)
                                HeroMiniStat(strings.avgOrderValue, money(metrics.averageOrderValue), palette.heroMuted, palette.heroContent)
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroMiniStat(strings.grossSales, money(metrics.grossSales), palette.heroMuted, palette.heroContent, Modifier.weight(1f))
                                HeroMiniStat(strings.ordersCount, num(metrics.ordersCount), palette.heroMuted, palette.heroContent, Modifier.weight(0.65f))
                                HeroMiniStat(strings.avgOrderValue, money(metrics.averageOrderValue), palette.heroMuted, palette.heroContent, Modifier.weight(1f))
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
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = valueColor,
            fontWeight = FontWeight.Bold,
        )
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

            // Proportional Net vs Deductions bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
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
                        text = if (isFa) "خالص vs کسورات" else "Net vs deductions",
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

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                FinancialRow(strings.grossSales, money(metrics.grossSales), MaterialTheme.colorScheme.onSurface)
                FinancialRow(strings.netSales, money(metrics.netSales), palette.positive)
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(if (reducedMotion) 0 else 200)) + expandVertically(),
                exit = fadeOut(tween(if (reducedMotion) 0 else 150)) + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        if (isFa) "نمایش مالیات، ارسال، تخفیف و مرجوعی" else "Show tax, shipping, discount & refunds"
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

@OptIn(ExperimentalLayoutApi::class)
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
        Triple(if (isFa) "مدیریت انبار" else "Inventory", Icons.Outlined.Inventory2, onNavigateInventory),
        Triple(strings.moreReports, Icons.AutoMirrored.Outlined.TrendingUp, onNavigateReports),
        Triple(strings.moreStores, Icons.Outlined.Storefront, onNavigateStores),
    )
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.forEachIndexed { idx, (label, icon, onClick) ->
            val interaction = remember { MutableInteractionSource() }
            Surface(
                shape = RoundedCornerShape(WooRadius.control),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                onClick = onClick,
                interactionSource = interaction,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .pressScale(interaction)
                    .testTag("dashboard_quick_action_$idx"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    SingleLineLabel(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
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
        shape = RoundedCornerShape(WooRadius.card),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.34f)),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .testTag("dashboard_inventory_alert"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (outOfStockCount > 0) Icons.Outlined.RemoveShoppingCart else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isFa) "نیاز به بررسی موجودی انبار" else "Inventory needs attention",
                    style = MaterialTheme.typography.titleSmall,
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
                }.joinToString(" • ")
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
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardKpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val cardMod = if (onClick != null) {
        modifier.pressScale(interaction, reducedMotion)
    } else {
        modifier
    }

    val content: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            AnimatedKpiText(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                reducedMotion = reducedMotion,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(WooRadius.pill))
                    .background(accentColor.copy(alpha = 0.65f)),
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            shape = RoundedCornerShape(WooRadius.card),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.68f)),
            modifier = cardMod,
        ) { content() }
    } else {
        Surface(
            shape = RoundedCornerShape(WooRadius.card),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.68f)),
            modifier = cardMod,
        ) { content() }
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
                val rankBg = when (index) {
                    0 -> MaterialTheme.colorScheme.primary
                    1 -> MaterialTheme.colorScheme.secondary
                    2 -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val rankFg = when (index) {
                    0 -> MaterialTheme.colorScheme.onPrimary
                    1 -> MaterialTheme.colorScheme.onSecondary
                    2 -> MaterialTheme.colorScheme.onTertiary
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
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
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(rankBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = num(index + 1),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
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
                                        text = if (isFa) "${num(item.quantity)} عدد فروخته‌شده" else "${item.quantity} sold",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (stackPrice) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                infoRow(Modifier.fillMaxWidth())
                                Text(
                                    text = priceText,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 40.dp),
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
                                Text(
                                    text = priceText,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    AnimatedProportionBar(
                        fraction = share,
                        color = if (index == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        height = 5.dp,
                    )
                }
                if (index < metrics.topProducts.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.68f)),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction),
    ) {
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val stripeWidth = 4.dp.toPx()
                    val left = if (isRtl) size.width - stripeWidth else 0f
                    drawRect(
                        color = statusColor.copy(alpha = 0.85f),
                        topLeft = Offset(left, 0f),
                        size = Size(stripeWidth, size.height),
                    )
                }
                .padding(start = 17.dp, end = 13.dp, top = 12.dp, bottom = 12.dp),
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
                        Text(
                            text = formattedTotal,
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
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
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formattedTotal,
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }


@Composable
fun DashboardLoadingSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap)) {
        SkeletonBox(heightDp = 178)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SkeletonBox(modifier = Modifier.weight(1f), heightDp = 104)
            SkeletonBox(modifier = Modifier.weight(1f), heightDp = 104)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SkeletonBox(modifier = Modifier.weight(1f), heightDp = 104)
            SkeletonBox(modifier = Modifier.weight(1f), heightDp = 104)
        }
        SkeletonBox(heightDp = 220)
        SkeletonBox(heightDp = 160)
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
    }.joinToString(" • ")
    val reasonText = (if (isFa) metrics.partialReasonFa else metrics.partialReasonEn).trim()
    val strings = LocalAppStrings.current

    Surface(
        shape = RoundedCornerShape(WooRadius.card),
        color = palette.warning.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.42f)),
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
                        modifier = Modifier.padding(top = 2.dp),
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
        animationSpec = tween(WooMotion.FAST_MS),
        label = "range_chip_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(WooMotion.FAST_MS),
        label = "range_chip_fg",
    )
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(WooRadius.chip),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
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
            .clip(RoundedCornerShape(WooRadius.chip))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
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
                animationSpec = tween(WooMotion.FAST_MS),
                label = "chart_toggle_bg",
            )
            Surface(
                onClick = { onSelectOrders(isOrders) },
                color = bg,
                shape = RoundedCornerShape(9.dp),
                shadowElevation = if (selected) 1.dp else 0.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(if (isOrders) "dashboard_chart_orders_tab" else "dashboard_chart_sales_tab"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
