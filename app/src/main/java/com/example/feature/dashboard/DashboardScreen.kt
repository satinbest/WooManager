package com.example.feature.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.CurrencyFormatter
import com.example.core.designsystem.*
import com.example.core.localization.AppLanguage
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.core.security.UserSettings
import com.example.domain.model.DateRangeFilter
import com.example.domain.model.OrderStatusHelper
import com.example.domain.model.StoreConnection
import com.example.ui.DashboardUiState
import com.example.ui.WooAppViewModel
import com.example.ui.theme.*
import java.math.BigDecimal
import java.time.ZoneId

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
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.dashboardState.collectAsStateWithLifecycle()
    val orderStatuses by viewModel.orderStatuses.collectAsStateWithLifecycle()
    val unreadNotifications by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    val statusLabels = remember(orderStatuses) {
        orderStatuses.associate { OrderStatusHelper.normalizeSlug(it.slug) to it.label }
    }

    DashboardContent(
        settings = settings,
        store = store,
        state = state,
        statusLabels = statusLabels,
        unreadNotifications = unreadNotifications,
        isOnline = isOnline,
        onRefresh = { viewModel.loadDashboard(refresh = true) },
        onSelectRange = { viewModel.setDashboardRange(it) },
        onOpenOrder = onOpenOrder,
        onNavigateOrders = onNavigateOrders,
        onNavigateInventory = onNavigateInventory,
        onNavigateStores = onNavigateStores,
        onNavigateReports = onNavigateReports,
        onOpenNotifications = onOpenNotifications,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardContent(
    settings: UserSettings,
    store: StoreConnection?,
    state: DashboardUiState,
    statusLabels: Map<String, String>,
    unreadNotifications: Int,
    isOnline: Boolean,
    onRefresh: () -> Unit,
    onSelectRange: (DateRangeFilter) -> Unit,
    onOpenOrder: (Long) -> Unit,
    onNavigateOrders: () -> Unit,
    onNavigateInventory: () -> Unit,
    onNavigateStores: () -> Unit,
    onNavigateReports: () -> Unit,
    onOpenNotifications: () -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val isFa = settings.language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    val palette = rememberWooAnalyticsPalette()
    val currency = store?.currencyCode ?: "IRR"
    val toToman = settings.convertIrrToToman
    val metrics = state.metrics

    fun money(value: BigDecimal) =
        CurrencyFormatter.format(value, currency, toToman, settings.language)

    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)

    val lastSyncLabel = remember(metrics.lastUpdatedAt, settings.calendarType, settings.language) {
        if (metrics.lastUpdatedAt > 0L) {
            JalaliCalendar.formatTimestamp(
                metrics.lastUpdatedAt,
                calendarType = settings.calendarType,
                language = settings.language,
            )
        } else null
    }

    val zoneId = remember(store?.timezone) {
        runCatching { ZoneId.of(store?.timezone ?: "UTC") }.getOrDefault(ZoneId.systemDefault())
    }

    var showOrdersSeries by remember { mutableStateOf(false) }

    val donutSegments = remember(metrics, isFa, statusLabels) {
        if (metrics.statusCounts.isNotEmpty()) {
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
    }

    val productsPartialSubtitle = if (metrics.isProductsPartial) {
        if (metrics.productsExpectedCount > 0) {
            if (isFa) "ناقص (${num(metrics.productsFetchedCount)}/${num(metrics.productsExpectedCount)})"
            else "Partial (${metrics.productsFetchedCount}/${metrics.productsExpectedCount})"
        } else {
            if (isFa) "ناقص" else "Partial"
        }
    } else null

    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 540.dp
        val isExpanded = maxWidth >= 860.dp
        val stackMoneyKpis = shouldStackPair(maxWidth - 32.dp, fontScale, 390f)
        val stackCountKpis = shouldStackPair(maxWidth - 32.dp, fontScale, 250f)

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .widthIn(max = 1220.dp)
                    .align(Alignment.TopCenter)
                    .testTag("dashboard_list"),
                contentPadding = PaddingValues(
                    start = WooSpacing.screenHorizontal,
                    end = WooSpacing.screenHorizontal,
                    top = 12.dp,
                    bottom = 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
            ) {
                // 1. Top executive store header
                item(key = "header") {
                    DashboardTopHeader(
                        store = store,
                        strings = strings,
                        language = settings.language,
                        isOnline = isOnline,
                        isRefreshing = state.isRefreshing,
                        lastSyncLabel = lastSyncLabel,
                        unreadNotifications = unreadNotifications,
                        onOpenNotifications = onOpenNotifications,
                        onNavigateStores = onNavigateStores,
                        onRefresh = onRefresh,
                    )
                }

                // 2. Connectivity & partial data status banners
                if (!isOnline || metrics.fromCache) {
                    item(key = "offline_banner") {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn(tween(if (reducedMotion) 0 else 220)) + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            OfflineBanner(
                                lastSyncLabel = lastSyncLabel,
                                onRetry = onRefresh,
                            )
                        }
                    }
                }
                if (metrics.isPartial && !metrics.fromCache) {
                    item(key = "partial_banner") {
                        PartialDataBanner(
                            metrics = metrics,
                            isFa = isFa,
                            num = ::num,
                            onRetry = onRefresh,
                        )
                    }
                }

                // 3. Date range filter strip
                item(key = "range_filters") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WooSpacing.sm),
                    ) {
                        items(
                            items = DateRangeFilter.entries.filter { it != DateRangeFilter.CUSTOM },
                            key = { it.name },
                        ) { range ->
                            RangeFilterChip(
                                label = if (isFa) range.labelFa else range.labelEn,
                                selected = state.selectedRange == range,
                                onClick = { onSelectRange(range) },
                                modifier = Modifier.testTag("dashboard_range_${range.name.lowercase()}"),
                            )
                        }
                    }
                }

                // 4. Loading / Error / Loaded Content
                if (state.isLoading) {
                    item(key = "skeleton") {
                        DashboardLoadingSkeleton()
                    }
                } else if (state.error != null) {
                    item(key = "error") {
                        val err = state.error!!
                        ErrorStateView(
                            title = if (isFa) "خطا در دریافت داده‌های داشبورد" else "Failed to load dashboard",
                            message = err.message(settings.language),
                            hint = err.hint(settings.language),
                            onRetry = onRefresh,
                        )
                    }
                } else {
                    // Hero Revenue + Expandable Financial Breakdown
                    item(key = "hero_breakdown") {
                        AnimatedContent(
                            targetState = state.selectedRange,
                            transitionSpec = {
                                if (reducedMotion) {
                                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                } else {
                                    fadeIn(tween(WooMotion.STANDARD_MS, easing = WooMotion.EmphasizedDecel)) togetherWith
                                        fadeOut(tween(WooMotion.FAST_MS, easing = WooMotion.EmphasizedDecel))
                                }
                            },
                            modifier = Modifier.dashboardEnter(0, reducedMotion),
                            label = "dashboard_hero_range",
                        ) { activeRange ->
                            val rangeLabel = if (isFa) activeRange.labelFa else activeRange.labelEn
                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(WooSpacing.md),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    HeroRevenueCard(
                                        metrics = metrics,
                                        rangeLabel = rangeLabel,
                                        isFa = isFa,
                                        strings = strings,
                                        money = ::money,
                                        num = ::num,
                                        modifier = Modifier.weight(1.12f),
                                    )
                                    FinancialBreakdownCard(
                                        metrics = metrics,
                                        isFa = isFa,
                                        strings = strings,
                                        money = ::money,
                                        onNavigateReports = onNavigateReports,
                                        modifier = Modifier.weight(0.88f),
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(WooSpacing.md)) {
                                    HeroRevenueCard(
                                        metrics = metrics,
                                        rangeLabel = rangeLabel,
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

                    // Actionable quick links
                    item(key = "quick_actions") {
                        QuickActionsStrip(
                            isFa = isFa,
                            strings = strings,
                            onNavigateOrders = onNavigateOrders,
                            onNavigateInventory = onNavigateInventory,
                            onNavigateReports = onNavigateReports,
                            onNavigateStores = onNavigateStores,
                            modifier = Modifier.dashboardEnter(1, reducedMotion),
                        )
                    }

                    // Actionable inventory alert (shown only when real out-of-stock/low-stock items exist)
                    if (metrics.outOfStockCount > 0 || metrics.lowStockCount > 0) {
                        item(key = "inventory_alert") {
                            InventoryAttentionBanner(
                                outOfStockCount = metrics.outOfStockCount,
                                lowStockCount = metrics.lowStockCount,
                                isFa = isFa,
                                num = ::num,
                                onNavigateInventory = onNavigateInventory,
                                modifier = Modifier.dashboardEnter(2, reducedMotion),
                            )
                        }
                    }

                    // Today / Yesterday / Week / Month KPI cards
                    item(key = "time_kpis") {
                        val todayTitle = if (isFa) "فروش امروز" else "Today"
                        val yesterdayTitle = if (isFa) "فروش دیروز" else "Yesterday"
                        val weekTitle = if (isFa) "فروش هفته جاری" else "This Week"
                        val monthTitle = if (isFa) "فروش ماه جاری" else "This Month"
                        val mod = Modifier.dashboardEnter(2, reducedMotion)
                        if (isExpanded) {
                            Row(modifier = mod, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DashboardKpiCard(todayTitle, money(metrics.todaySales), Icons.Outlined.Today, palette.positive, Modifier.weight(1f))
                                DashboardKpiCard(yesterdayTitle, money(metrics.yesterdaySales), Icons.Outlined.History, PlumPrimaryLight, Modifier.weight(1f))
                                DashboardKpiCard(weekTitle, money(metrics.weekSales), Icons.Outlined.DateRange, StatusProcessing, Modifier.weight(1f))
                                DashboardKpiCard(monthTitle, money(metrics.monthSales), Icons.Outlined.CalendarMonth, palette.warning, Modifier.weight(1f))
                            }
                        } else if (stackMoneyKpis) {
                            Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                DashboardKpiCard(todayTitle, money(metrics.todaySales), Icons.Outlined.Today, palette.positive, Modifier.fillMaxWidth())
                                DashboardKpiCard(yesterdayTitle, money(metrics.yesterdaySales), Icons.Outlined.History, PlumPrimaryLight, Modifier.fillMaxWidth())
                                DashboardKpiCard(weekTitle, money(metrics.weekSales), Icons.Outlined.DateRange, StatusProcessing, Modifier.fillMaxWidth())
                                DashboardKpiCard(monthTitle, money(metrics.monthSales), Icons.Outlined.CalendarMonth, palette.warning, Modifier.fillMaxWidth())
                            }
                        } else {
                            Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    DashboardKpiCard(todayTitle, money(metrics.todaySales), Icons.Outlined.Today, palette.positive, Modifier.weight(1f))
                                    DashboardKpiCard(yesterdayTitle, money(metrics.yesterdaySales), Icons.Outlined.History, PlumPrimaryLight, Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    DashboardKpiCard(weekTitle, money(metrics.weekSales), Icons.Outlined.DateRange, StatusProcessing, Modifier.weight(1f))
                                    DashboardKpiCard(monthTitle, money(metrics.monthSales), Icons.Outlined.CalendarMonth, palette.warning, Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Interactive Sales/Orders Trend & Order Status Donut
                    val trendCard: @Composable (Modifier) -> Unit = { m ->
                        WooCard(modifier = m) {
                            Column(
                                modifier = Modifier.padding(WooSpacing.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    val stackHead = shouldStackRow(maxWidth, fontScale, 320f)
                                    if (stackHead) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SectionHeader(title = strings.salesTrend)
                                            ChartModeToggle(
                                                showOrders = showOrdersSeries,
                                                isFa = isFa,
                                                onSelectOrders = { showOrdersSeries = it },
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            SectionHeader(
                                                title = strings.salesTrend,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            ChartModeToggle(
                                                showOrders = showOrdersSeries,
                                                isFa = isFa,
                                                onSelectOrders = { showOrdersSeries = it },
                                            )
                                        }
                                    }
                                }
                                val chartPoints = remember(metrics.salesSeries, showOrdersSeries) {
                                    metrics.salesSeries.map { bucket ->
                                        val raw = if (showOrdersSeries) bucket.ordersCount.toFloat() else bucket.netSales.toFloat()
                                        ChartPoint(
                                            label = bucket.label,
                                            value = if (raw.isFinite()) raw.coerceAtLeast(0f) else 0f,
                                        )
                                    }
                                }
                                WooAreaLineChart(
                                    points = chartPoints,
                                    lineColor = if (showOrdersSeries) palette.chartOrders else palette.chartPrimary,
                                    valueFormatter = { v ->
                                        if (showOrdersSeries) {
                                            val countText = num(v.toInt())
                                            if (isFa) "$countText سفارش" else "$countText orders"
                                        } else {
                                            money(BigDecimal.valueOf(v.toDouble()))
                                        }
                                    },
                                )
                            }
                        }
                    }

                    val statusCard: @Composable (Modifier) -> Unit = { m ->
                        WooCard(modifier = m) {
                            Column(
                                modifier = Modifier.padding(WooSpacing.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SectionHeader(
                                    title = if (isFa) "وضعیت سفارش‌ها" else "Order Statuses",
                                    actionText = strings.navOrders,
                                    onActionClick = onNavigateOrders,
                                )
                                if (donutSegments.all { it.value == 0f }) {
                                    Text(
                                        text = if (isFa) "در این بازه زمانی سفارشی ثبت نشده است." else "No orders in this date range.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    WooDonutChart(
                                        segments = donutSegments,
                                        centerSubtitle = if (isFa) "سفارش" else "Orders",
                                        numberFormatter = ::num,
                                    )
                                }
                            }
                        }
                    }

                    if (isWide && metrics.salesSeries.isNotEmpty()) {
                        item(key = "charts_wide") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .dashboardEnter(3, reducedMotion),
                                horizontalArrangement = Arrangement.spacedBy(WooSpacing.md),
                            ) {
                                trendCard(Modifier.weight(1f))
                                statusCard(Modifier.weight(1f))
                            }
                        }
                    } else {
                        if (metrics.salesSeries.isNotEmpty()) {
                            item(key = "chart_trend") {
                                trendCard(Modifier.dashboardEnter(3, reducedMotion))
                            }
                        }
                        item(key = "chart_donut") {
                            statusCard(Modifier.dashboardEnter(4, reducedMotion))
                        }
                    }

                    // Store catalog & customers KPIs
                    item(key = "catalog_kpis") {
                        val mod = Modifier.dashboardEnter(4, reducedMotion)
                        if (isWide) {
                            Row(modifier = mod, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DashboardKpiCard(strings.productsCount, num(metrics.productsCount), Icons.Outlined.Inventory2, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                DashboardKpiCard(strings.customersCount, num(metrics.customersCount), Icons.Outlined.People, palette.positive, Modifier.weight(1f))
                                DashboardKpiCard(strings.outOfStock, num(metrics.outOfStockCount), Icons.Outlined.RemoveShoppingCart, palette.negative, Modifier.weight(1f), subtitle = productsPartialSubtitle, onClick = onNavigateInventory)
                                DashboardKpiCard(strings.lowStock, num(metrics.lowStockCount), Icons.Outlined.WarningAmber, palette.warning, Modifier.weight(1f), subtitle = productsPartialSubtitle, onClick = onNavigateInventory)
                            }
                        } else if (stackCountKpis) {
                            Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                DashboardKpiCard(strings.productsCount, num(metrics.productsCount), Icons.Outlined.Inventory2, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth())
                                DashboardKpiCard(strings.customersCount, num(metrics.customersCount), Icons.Outlined.People, palette.positive, Modifier.fillMaxWidth())
                                DashboardKpiCard(strings.outOfStock, num(metrics.outOfStockCount), Icons.Outlined.RemoveShoppingCart, palette.negative, Modifier.fillMaxWidth(), subtitle = productsPartialSubtitle, onClick = onNavigateInventory)
                                DashboardKpiCard(strings.lowStock, num(metrics.lowStockCount), Icons.Outlined.WarningAmber, palette.warning, Modifier.fillMaxWidth(), subtitle = productsPartialSubtitle, onClick = onNavigateInventory)
                            }
                        } else {
                            Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    DashboardKpiCard(strings.productsCount, num(metrics.productsCount), Icons.Outlined.Inventory2, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                    DashboardKpiCard(strings.customersCount, num(metrics.customersCount), Icons.Outlined.People, palette.positive, Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    DashboardKpiCard(strings.outOfStock, num(metrics.outOfStockCount), Icons.Outlined.RemoveShoppingCart, palette.negative, Modifier.weight(1f), subtitle = productsPartialSubtitle, onClick = onNavigateInventory)
                                    DashboardKpiCard(strings.lowStock, num(metrics.lowStockCount), Icons.Outlined.WarningAmber, palette.warning, Modifier.weight(1f), subtitle = productsPartialSubtitle, onClick = onNavigateInventory)
                                }
                            }
                        }
                    }

                    // Top products leaderboard
                    if (metrics.topProducts.isNotEmpty()) {
                        item(key = "top_products") {
                            TopProductsCard(
                                metrics = metrics,
                                isFa = isFa,
                                strings = strings,
                                money = ::money,
                                num = ::num,
                                modifier = Modifier.dashboardEnter(5, reducedMotion),
                            )
                        }
                    }

                    // Latest orders
                    item(key = "latest_orders_header") {
                        SectionHeader(
                            title = strings.latestOrders,
                            actionText = if (isFa) "مشاهده همه" else "See all",
                            onActionClick = onNavigateOrders,
                        )
                    }
                    if (metrics.latestOrders.isEmpty()) {
                        item(key = "latest_orders_empty") {
                            EmptyStateView(
                                title = if (isFa) "سفارشی یافت نشد" else "No orders yet",
                                subtitle = if (isFa) "سفارش‌های جدید فروشگاه شما در اینجا نمایش داده می‌شوند." else "New orders will appear here once placed.",
                                actionLabel = if (isFa) "مشاهده بخش سفارش‌ها" else "Go to Orders",
                                onAction = onNavigateOrders,
                            )
                        }
                    } else if (isWide) {
                        val orderRows = metrics.latestOrders.chunked(2)
                        items(orderRows.size, key = { "order_row_$it" }) { rowIdx ->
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
                        itemsIndexed(
                            items = metrics.latestOrders,
                            key = { idx, order -> "order_${order.id}_$idx" },
                        ) { _, order ->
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
