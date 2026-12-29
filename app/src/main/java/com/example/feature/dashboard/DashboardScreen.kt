package com.example.feature.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.CurrencyFormatter
import com.example.core.designsystem.*
import com.example.core.localization.AppLanguage
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.DateRangeFilter
import com.example.domain.model.Order
import com.example.domain.model.OrderStatusHelper
import com.example.ui.WooAppViewModel
import com.example.ui.theme.*
import java.time.ZoneId
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: WooAppViewModel,
    onOpenOrder: (Long) -> Unit,
    onNavigateOrders: () -> Unit,
    onNavigateInventory: () -> Unit,
    onNavigateStores: () -> Unit,
    onNavigateReports: () -> Unit,
    onOpenNotifications: () -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.dashboardState.collectAsStateWithLifecycle()
    val orderStatuses by viewModel.orderStatuses.collectAsStateWithLifecycle()
    val unreadNotifications by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val statusLabels = remember(orderStatuses) {
        orderStatuses.associate { OrderStatusHelper.normalizeSlug(it.slug) to it.label }
    }
    val currency = store?.currencyCode ?: "IRR"
    val toToman = settings.convertIrrToToman
    val metrics = state.metrics

    fun money(value: java.math.BigDecimal) =
        CurrencyFormatter.format(value, currency, toToman, settings.language)

    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)

    val lastSyncLabel = if (metrics.lastUpdatedAt > 0L) {
        JalaliCalendar.formatTimestamp(
            metrics.lastUpdatedAt,
            calendarType = settings.calendarType,
            language = settings.language,
        )
    } else null

    val zoneId = remember(store?.timezone) {
        runCatching { ZoneId.of(store?.timezone ?: "UTC") }.getOrDefault(ZoneId.systemDefault())
    }

    val calmEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Content pane width after NavigationRail on portrait tablets is ~580–650dp.
        val isWide = maxWidth >= 540.dp
        val isExpanded = maxWidth >= 860.dp
        val stackMoneyKpis = shouldStackPair(maxWidth - 32.dp, fontScale, 390f)
        val stackCountKpis = shouldStackPair(maxWidth - 32.dp, fontScale, 250f)

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.loadDashboard(refresh = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .widthIn(max = 1220.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
            // Top bar with active store selector
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StoreFaviconAvatar(
                            faviconUrl = store?.faviconUrl.orEmpty(),
                            contentDescription = store?.name ?: strings.appName,
                            size = 40.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = store?.name ?: strings.appName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isOnline) StatusCompleted else StatusPending),
                                )
                                Text(
                                    text = if (isOnline) {
                                        if (isFa) "متصل به API v3" else "Connected to API v3"
                                    } else {
                                        if (isFa) "آفلاین" else "Offline"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                if (!lastSyncLabel.isNullOrBlank()) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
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
                        val badgeLabel = remember(unreadNotifications, settings.language) {
                            com.example.feature.notifications.NotificationFormatter.badgeText(
                                unreadCount = unreadNotifications,
                                language = settings.language,
                            )
                        }
                        val bellDesc = if (unreadNotifications > 0) {
                            if (isFa) "مرکز اعلان‌ها، ${PersianNumbers.formatDigits(unreadNotifications.toString(), true)} اعلان خوانده‌نشده"
                            else "Notifications, $unreadNotifications unread"
                        } else {
                            if (isFa) "مرکز اعلان‌ها" else "Notifications"
                        }
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("dashboard_notifications_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (badgeLabel != null) {
                                        Badge(
                                            modifier = Modifier.testTag("dashboard_notifications_badge"),
                                        ) {
                                            Text(
                                                text = badgeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = if (unreadNotifications > 0) Icons.Outlined.NotificationsActive else Icons.Outlined.Notifications,
                                    contentDescription = bellDesc,
                                )
                            }
                        }
                        IconButton(
                            onClick = onNavigateStores,
                            modifier = Modifier.testTag("switch_store_button"),
                        ) {
                            Icon(Icons.Outlined.Storefront, contentDescription = strings.moreStores)
                        }
                        val refreshRotation = if (state.isRefreshing) {
                            val inf = rememberInfiniteTransition(label = "dash_refresh")
                            inf.animateFloat(
                                initialValue = 0f,
                                targetValue = 360f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(850, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart,
                                ),
                                label = "refresh_spin",
                            ).value
                        } else 0f
                        IconButton(
                            onClick = { viewModel.loadDashboard(refresh = true) },
                            modifier = Modifier.testTag("refresh_dashboard_button"),
                        ) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = strings.retry,
                                modifier = Modifier.rotate(refreshRotation),
                            )
                        }
                    }
                }
            }

            if (!isOnline || metrics.fromCache) {
                item {
                    OfflineBanner(
                        lastSyncLabel = lastSyncLabel,
                        onRetry = { viewModel.loadDashboard(refresh = true) },
                    )
                }
            }
            if (metrics.isPartial && !metrics.fromCache) {
                item {
                    PartialDataBanner(
                        metrics = metrics,
                        isFa = isFa,
                        num = ::num,
                        onRetry = { viewModel.loadDashboard(refresh = true) },
                    )
                }
            }

            // Date range filter chips
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(DateRangeFilter.entries.filter { it != DateRangeFilter.CUSTOM }) { range ->
                        val selected = state.selectedRange == range
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setDashboardRange(range) },
                            shape = RoundedCornerShape(12.dp),
                            label = {
                                SingleLineLabel(
                                    text = if (isFa) range.labelFa else range.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            modifier = Modifier.testTag("dashboard_range_${range.name.lowercase()}"),
                        )
                    }
                }
            }

            // Loading / Error States
            if (state.isLoading) {
                item { SkeletonBox(heightDp = 136) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SkeletonBox(modifier = Modifier.weight(1f), heightDp = 96)
                        SkeletonBox(modifier = Modifier.weight(1f), heightDp = 96)
                    }
                }
                item { SkeletonBox(heightDp = 190) }
            } else if (state.error != null) {
                item {
                    val err = state.error!!
                    ErrorStateView(
                        title = if (isFa) "خطا در دریافت داده‌های داشبورد" else "Failed to load dashboard",
                        message = err.message(settings.language),
                        hint = err.hint(settings.language),
                        onRetry = { viewModel.loadDashboard(refresh = true) },
                    )
                }
            } else {
                // Executive Hero + Financial Breakdown (paired side-by-side on tablets, stacked on phones)
                item {
                    AnimatedContent(
                        targetState = state.selectedRange,
                        transitionSpec = {
                            fadeIn(tween(340, easing = calmEase)) togetherWith
                                fadeOut(tween(200, easing = calmEase))
                        },
                        label = "dashboard_hero_range",
                    ) { activeRange ->
                        if (isWide) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                HeroRevenueCard(
                                    metrics = metrics,
                                    rangeLabel = if (isFa) activeRange.labelFa else activeRange.labelEn,
                                    isFa = isFa,
                                    strings = strings,
                                    money = ::money,
                                    num = ::num,
                                    modifier = Modifier
                                        .weight(1.12f)
                                        .fillMaxHeight(),
                                )
                                FinancialBreakdownCard(
                                    metrics = metrics,
                                    isFa = isFa,
                                    strings = strings,
                                    money = ::money,
                                    onNavigateReports = onNavigateReports,
                                    modifier = Modifier
                                        .weight(0.88f)
                                        .fillMaxHeight(),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HeroRevenueCard(
                                    metrics = metrics,
                                    rangeLabel = if (isFa) activeRange.labelFa else activeRange.labelEn,
                                    isFa = isFa,
                                    strings = strings,
                                    money = ::money,
                                    num = ::num,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                FinancialBreakdownCard(
                                    metrics = metrics,
                                    isFa = isFa,
                                    strings = strings,
                                    money = ::money,
                                    onNavigateReports = onNavigateReports,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                // Today / Yesterday / Week / Month strip (4-col on landscape tablet, crisp 2x2 on portrait tablet/phone)
                item {
                    if (isExpanded) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(
                                title = if (isFa) "فروش امروز" else "Today",
                                value = money(metrics.todaySales),
                                icon = Icons.Outlined.Today,
                                accentColor = MintSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            MetricCard(
                                title = if (isFa) "فروش دیروز" else "Yesterday",
                                value = money(metrics.yesterdaySales),
                                icon = Icons.Outlined.History,
                                accentColor = PlumPrimaryLight,
                                modifier = Modifier.weight(1f),
                            )
                            MetricCard(
                                title = if (isFa) "فروش هفته جاری" else "This Week",
                                value = money(metrics.weekSales),
                                icon = Icons.Outlined.DateRange,
                                accentColor = StatusProcessing,
                                modifier = Modifier.weight(1f),
                            )
                            MetricCard(
                                title = if (isFa) "فروش ماه جاری" else "This Month",
                                value = money(metrics.monthSales),
                                icon = Icons.Outlined.CalendarMonth,
                                accentColor = AmberTertiary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else if (stackMoneyKpis) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(
                                title = if (isFa) "فروش امروز" else "Today",
                                value = money(metrics.todaySales),
                                icon = Icons.Outlined.Today,
                                accentColor = MintSecondary,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            MetricCard(
                                title = if (isFa) "فروش دیروز" else "Yesterday",
                                value = money(metrics.yesterdaySales),
                                icon = Icons.Outlined.History,
                                accentColor = PlumPrimaryLight,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            MetricCard(
                                title = if (isFa) "فروش هفته جاری" else "This Week",
                                value = money(metrics.weekSales),
                                icon = Icons.Outlined.DateRange,
                                accentColor = StatusProcessing,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            MetricCard(
                                title = if (isFa) "فروش ماه جاری" else "This Month",
                                value = money(metrics.monthSales),
                                icon = Icons.Outlined.CalendarMonth,
                                accentColor = AmberTertiary,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricCard(
                                    title = if (isFa) "فروش امروز" else "Today",
                                    value = money(metrics.todaySales),
                                    icon = Icons.Outlined.Today,
                                    accentColor = MintSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricCard(
                                    title = if (isFa) "فروش دیروز" else "Yesterday",
                                    value = money(metrics.yesterdaySales),
                                    icon = Icons.Outlined.History,
                                    accentColor = PlumPrimaryLight,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricCard(
                                    title = if (isFa) "فروش هفته جاری" else "This Week",
                                    value = money(metrics.weekSales),
                                    icon = Icons.Outlined.DateRange,
                                    accentColor = StatusProcessing,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricCard(
                                    title = if (isFa) "فروش ماه جاری" else "This Month",
                                    value = money(metrics.monthSales),
                                    icon = Icons.Outlined.CalendarMonth,
                                    accentColor = AmberTertiary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Charts: side-by-side on tablet, stacked on phone
                if (isWide && metrics.salesSeries.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            WooCard(modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    SectionHeader(title = strings.salesTrend)
                                    Spacer(Modifier.height(6.dp))
                                    WooAreaLineChart(
                                        points = metrics.salesSeries.map {
                                            ChartPoint(it.label, it.netSales.toFloat())
                                        },
                                        lineColor = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            WooCard(modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    SectionHeader(
                                        title = if (isFa) "وضعیت سفارش‌ها" else "Order Statuses",
                                        actionText = strings.navOrders,
                                        onActionClick = onNavigateOrders,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    val segments = if (metrics.statusCounts.isNotEmpty()) {
                                        metrics.statusCounts.entries
                                            .filter { it.value > 0 }
                                            .sortedByDescending { it.value }
                                            .map { (slug, count) ->
                                                val (label, color) = orderStatusStyle(slug, isFa, statusLabels[slug])
                                                DonutSegment(label, count.toFloat(), color)
                                            }
                                    } else {
                                        listOf(
                                            DonutSegment(if (isFa) "در انتظار پرداخت" else "Pending", metrics.pendingCount.toFloat(), StatusPending),
                                            DonutSegment(if (isFa) "در حال انجام" else "Processing", metrics.processingCount.toFloat(), StatusProcessing),
                                            DonutSegment(if (isFa) "تکمیل‌شده" else "Completed", metrics.completedCount.toFloat(), StatusCompleted),
                                            DonutSegment(if (isFa) "لغوشده" else "Cancelled", metrics.cancelledCount.toFloat(), StatusCancelled),
                                            DonutSegment(if (isFa) "مستردشده" else "Refunded", metrics.refundedCount.toFloat(), StatusRefunded),
                                        )
                                    }
                                    if (segments.all { it.value == 0f }) {
                                        Text(
                                            text = if (isFa) "در این بازه زمانی سفارشی ثبت نشده است." else "No orders in this date range.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        WooDonutChart(segments = segments)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (metrics.salesSeries.isNotEmpty()) {
                        item {
                            WooCard {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    SectionHeader(title = strings.salesTrend)
                                    Spacer(Modifier.height(6.dp))
                                    WooAreaLineChart(
                                        points = metrics.salesSeries.map {
                                            ChartPoint(it.label, it.netSales.toFloat())
                                        },
                                        lineColor = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    // Order status donut breakdown
                    item {
                        WooCard {
                            Column(modifier = Modifier.padding(16.dp)) {
                                SectionHeader(
                                    title = if (isFa) "وضعیت سفارش‌ها" else "Order Statuses",
                                    actionText = strings.navOrders,
                                    onActionClick = onNavigateOrders,
                                )
                                Spacer(Modifier.height(10.dp))
                                val segments = if (metrics.statusCounts.isNotEmpty()) {
                                    metrics.statusCounts.entries
                                        .filter { it.value > 0 }
                                        .sortedByDescending { it.value }
                                        .map { (slug, count) ->
                                            val (label, color) = orderStatusStyle(slug, isFa, statusLabels[slug])
                                            DonutSegment(label, count.toFloat(), color)
                                        }
                                } else {
                                    listOf(
                                        DonutSegment(if (isFa) "در انتظار پرداخت" else "Pending", metrics.pendingCount.toFloat(), StatusPending),
                                        DonutSegment(if (isFa) "در حال انجام" else "Processing", metrics.processingCount.toFloat(), StatusProcessing),
                                        DonutSegment(if (isFa) "تکمیل‌شده" else "Completed", metrics.completedCount.toFloat(), StatusCompleted),
                                        DonutSegment(if (isFa) "لغوشده" else "Cancelled", metrics.cancelledCount.toFloat(), StatusCancelled),
                                        DonutSegment(if (isFa) "مستردشده" else "Refunded", metrics.refundedCount.toFloat(), StatusRefunded),
                                    )
                                }
                                if (segments.all { it.value == 0f }) {
                                    Text(
                                        text = if (isFa) "در این بازه زمانی سفارشی ثبت نشده است." else "No orders in this date range.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    WooDonutChart(segments = segments)
                                }
                            }
                        }
                    }
                }

                // Store catalog & customers KPIs (4-col on tablet, 2x2 on phone)
                val productsPartialSubtitle = if (metrics.isProductsPartial) {
                    if (metrics.productsExpectedCount > 0) {
                        if (isFa) {
                            "ناقص (${num(metrics.productsFetchedCount)}/${num(metrics.productsExpectedCount)})"
                        } else {
                            "Partial (${metrics.productsFetchedCount}/${metrics.productsExpectedCount})"
                        }
                    } else {
                        if (isFa) "ناقص" else "Partial"
                    }
                } else null
                if (isWide) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(
                                title = strings.productsCount,
                                value = num(metrics.productsCount),
                                icon = Icons.Outlined.Inventory2,
                                accentColor = PlumPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            MetricCard(
                                title = strings.customersCount,
                                value = num(metrics.customersCount),
                                icon = Icons.Outlined.People,
                                accentColor = MintSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            MetricCard(
                                title = strings.outOfStock,
                                value = num(metrics.outOfStockCount),
                                icon = Icons.Outlined.RemoveShoppingCart,
                                accentColor = CrimsonError,
                                subtitle = productsPartialSubtitle,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigateInventory() },
                            )
                            MetricCard(
                                title = strings.lowStock,
                                value = num(metrics.lowStockCount),
                                icon = Icons.Outlined.WarningAmber,
                                accentColor = AmberTertiary,
                                subtitle = productsPartialSubtitle,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigateInventory() },
                            )
                        }
                    }
                } else if (stackCountKpis) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(
                                title = strings.productsCount,
                                value = num(metrics.productsCount),
                                icon = Icons.Outlined.Inventory2,
                                accentColor = PlumPrimary,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            MetricCard(
                                title = strings.customersCount,
                                value = num(metrics.customersCount),
                                icon = Icons.Outlined.People,
                                accentColor = MintSecondary,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            MetricCard(
                                title = strings.outOfStock,
                                value = num(metrics.outOfStockCount),
                                icon = Icons.Outlined.RemoveShoppingCart,
                                accentColor = CrimsonError,
                                subtitle = productsPartialSubtitle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateInventory() },
                            )
                            MetricCard(
                                title = strings.lowStock,
                                value = num(metrics.lowStockCount),
                                icon = Icons.Outlined.WarningAmber,
                                accentColor = AmberTertiary,
                                subtitle = productsPartialSubtitle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateInventory() },
                            )
                        }
                    }
                } else {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(
                                title = strings.productsCount,
                                value = num(metrics.productsCount),
                                icon = Icons.Outlined.Inventory2,
                                accentColor = PlumPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            MetricCard(
                                title = strings.customersCount,
                                value = num(metrics.customersCount),
                                icon = Icons.Outlined.People,
                                accentColor = MintSecondary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(
                                title = strings.outOfStock,
                                value = num(metrics.outOfStockCount),
                                icon = Icons.Outlined.RemoveShoppingCart,
                                accentColor = CrimsonError,
                                subtitle = productsPartialSubtitle,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigateInventory() },
                            )
                            MetricCard(
                                title = strings.lowStock,
                                value = num(metrics.lowStockCount),
                                icon = Icons.Outlined.WarningAmber,
                                accentColor = AmberTertiary,
                                subtitle = productsPartialSubtitle,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigateInventory() },
                            )
                        }
                    }
                }

                // Top products
                if (metrics.topProducts.isNotEmpty()) {
                    item {
                        WooCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SectionHeader(title = strings.topProducts)
                                metrics.topProducts.forEachIndexed { index, item ->
                                    val priceText = money(item.total)
                                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                        val stackPrice = shouldStackRow(maxWidth, fontScale, 300f)
                                        if (stackPrice) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Text(
                                                            text = num(index + 1),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = item.name,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = if (isFa) "${num(item.quantity)} عدد فروخته‌شده" else "${item.quantity} sold",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = priceText,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(start = 38.dp),
                                                )
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Text(
                                                            text = num(index + 1),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = item.name,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = if (isFa) "${num(item.quantity)} عدد فروخته‌شده" else "${item.quantity} sold",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = priceText,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    }
                                    if (index < metrics.topProducts.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                // Latest orders
                item {
                    SectionHeader(
                        title = strings.latestOrders,
                        actionText = if (isFa) "مشاهده همه" else "See all",
                        onActionClick = onNavigateOrders,
                    )
                }
                if (metrics.latestOrders.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = if (isFa) "سفارشی یافت نشد" else "No orders yet",
                            subtitle = if (isFa) "سفارش‌های جدید فروشگاه شما در اینجا نمایش داده می‌شوند." else "New orders will appear here once placed.",
                        )
                    }
                } else if (isWide) {
                    val orderRows = metrics.latestOrders.chunked(2)
                    items(orderRows.size) { rowIdx ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            orderRows[rowIdx].forEach { order ->
                                Box(modifier = Modifier.weight(1f)) {
                                    OrderSummaryMiniRow(
                                        order = order,
                                        isFa = isFa,
                                        customStatusLabel = statusLabels[OrderStatusHelper.normalizeSlug(order.status)],
                                        formattedTotal = money(order.total),
                                        formattedDate = JalaliCalendar.formatDateTime(
                                            order.dateCreated, zoneId, settings.calendarType, settings.language,
                                        ),
                                        onClick = { onOpenOrder(order.id) },
                                    )
                                }
                            }
                            if (orderRows[rowIdx].size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(metrics.latestOrders, key = { it.id }) { order ->
                        OrderSummaryMiniRow(
                            order = order,
                            isFa = isFa,
                            customStatusLabel = statusLabels[OrderStatusHelper.normalizeSlug(order.status)],
                            formattedTotal = money(order.total),
                            formattedDate = JalaliCalendar.formatDateTime(
                                order.dateCreated, zoneId, settings.calendarType, settings.language,
                            ),
                            onClick = { onOpenOrder(order.id) },
                        )
                    }
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroRevenueCard(
    metrics: com.example.domain.model.DashboardMetrics,
    rangeLabel: String,
    isFa: Boolean,
    strings: com.example.core.localization.AppStrings,
    money: (java.math.BigDecimal) -> String,
    num: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val comparison = metrics.comparisonPercent
    val compText = comparison?.let {
        val sign = if (it >= 0) "+" else ""
        PersianNumbers.formatDigits(String.format(Locale.US, "%s%.1f%%", sign, it), isFa)
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        tonalElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(PlumPrimary, PlumPrimaryLight),
                    ),
                ),
        ) {
            // Subtle ambient orbs for refined executive depth
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.maxDimension * 0.42f,
                    center = Offset(size.width * 0.14f, size.height * 0.15f),
                )
                drawCircle(
                    color = MintSecondary.copy(alpha = 0.16f),
                    radius = size.maxDimension * 0.34f,
                    center = Offset(size.width * 0.92f, size.height * 0.95f),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${strings.netSales} ($rangeLabel)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (metrics.isOrdersPartial) {
                            Surface(
                                color = AmberTertiary.copy(alpha = 0.36f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("hero_partial_badge"),
                            ) {
                                SingleLineLabel(
                                    text = if (isFa) "ناقص" else "Partial",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        if (compText != null && comparison != null) {
                            Surface(
                                color = if (comparison >= 0) MintSecondary.copy(alpha = 0.34f) else CrimsonError.copy(alpha = 0.34f),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                SingleLineLabel(
                                    text = compText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = money(metrics.netSales),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    if (compText != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isFa) "$compText نسبت به دوره قبل" else "$compText vs previous period",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                }
                Column {
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                    Spacer(Modifier.height(12.dp))
                    val fontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackStats = shouldStackRow(maxWidth, fontScale, 340f)
                        if (stackStats) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroMiniStat(
                                    label = strings.grossSales,
                                    value = money(metrics.grossSales),
                                )
                                HeroMiniStat(
                                    label = strings.ordersCount,
                                    value = num(metrics.ordersCount),
                                )
                                HeroMiniStat(
                                    label = strings.avgOrderValue,
                                    value = money(metrics.averageOrderValue),
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                HeroMiniStat(
                                    label = strings.grossSales,
                                    value = money(metrics.grossSales),
                                    modifier = Modifier.weight(1f),
                                )
                                HeroMiniStat(
                                    label = strings.ordersCount,
                                    value = num(metrics.ordersCount),
                                    modifier = Modifier.weight(0.7f),
                                )
                                HeroMiniStat(
                                    label = strings.avgOrderValue,
                                    value = money(metrics.averageOrderValue),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinancialBreakdownCard(
    metrics: com.example.domain.model.DashboardMetrics,
    isFa: Boolean,
    strings: com.example.core.localization.AppStrings,
    money: (java.math.BigDecimal) -> String,
    onNavigateReports: () -> Unit,
    modifier: Modifier = Modifier,
) {
    WooCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionHeader(
                title = if (isFa) "تفکیک دقیق مالی" else "Financial Breakdown",
                actionText = strings.moreReports,
                onActionClick = onNavigateReports,
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                FinancialRow(strings.grossSales, money(metrics.grossSales), MaterialTheme.colorScheme.onSurface)
                FinancialRow(strings.netSales, money(metrics.netSales), StatusCompleted)
                FinancialRow(strings.tax, money(metrics.taxTotal), MaterialTheme.colorScheme.onSurfaceVariant)
                FinancialRow(strings.shipping, money(metrics.shippingTotal), MaterialTheme.colorScheme.onSurfaceVariant)
                FinancialRow(strings.discount, money(metrics.discountTotal), AmberTertiary)
                FinancialRow(strings.refunds, money(metrics.refundsTotal), CrimsonError)
            }
        }
    }
}

@Composable
private fun HeroMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun FinancialRow(label: String, value: String, valueColor: Color) {
    AdaptiveKeyValueRow(
        label = label,
        value = value,
        labelStyle = MaterialTheme.typography.bodyMedium,
        valueStyle = MaterialTheme.typography.bodyMedium,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        valueColor = valueColor,
        valueFontWeight = FontWeight.SemiBold,
        minEffectiveWidthDp = 280f,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderSummaryMiniRow(
    order: Order,
    isFa: Boolean,
    customStatusLabel: String?,
    formattedTotal: String,
    formattedDate: String,
    onClick: () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    WooCard(onClick = onClick) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            val stackPrice = shouldStackRow(maxWidth, fontScale, 320f)
            val orderHeader: @Composable () -> Unit = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#${PersianNumbers.formatDigits(order.number, isFa)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                    )
                    OrderStatusBadge(status = order.status, isFa = isFa, customLabel = customStatusLabel)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = order.customerDisplayName,
                    style = MaterialTheme.typography.bodyMedium,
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
                        style = MaterialTheme.typography.titleSmall,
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
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun PartialDataBanner(
    metrics: com.example.domain.model.DashboardMetrics,
    isFa: Boolean,
    num: (Int) -> String,
    onRetry: () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val countLines = buildList {
        if (metrics.isOrdersPartial) {
            add(
                if (metrics.ordersExpectedCount > 0) {
                    if (isFa) {
                        "سفارش‌ها: ${num(metrics.ordersFetchedCount)} از ${num(metrics.ordersExpectedCount)}"
                    } else {
                        "Orders: ${metrics.ordersFetchedCount} of ${metrics.ordersExpectedCount}"
                    }
                } else {
                    if (isFa) "سفارش‌ها: ${num(metrics.ordersFetchedCount)}" else "Orders: ${metrics.ordersFetchedCount}"
                }
            )
        }
        if (metrics.isProductsPartial) {
            add(
                if (metrics.productsExpectedCount > 0) {
                    if (isFa) {
                        "محصولات: ${num(metrics.productsFetchedCount)} از ${num(metrics.productsExpectedCount)}"
                    } else {
                        "Products: ${metrics.productsFetchedCount} of ${metrics.productsExpectedCount}"
                    }
                } else {
                    if (isFa) "محصولات: ${num(metrics.productsFetchedCount)}" else "Products: ${metrics.productsFetchedCount}"
                }
            )
        }
    }.joinToString(" • ")
    val reasonText = (if (isFa) metrics.partialReasonFa else metrics.partialReasonEn).trim()
    val strings = LocalAppStrings.current

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = AmberTertiary.copy(alpha = 0.14f),
        border = androidx.compose.foundation.BorderStroke(1.dp, AmberTertiary.copy(alpha = 0.4f)),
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
                        tint = AmberTertiary,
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
                    ) {
                        SingleLineLabel(strings.retry)
                    }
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
                    ) {
                        SingleLineLabel(strings.retry)
                    }
                }
            }
        }
    }
}
