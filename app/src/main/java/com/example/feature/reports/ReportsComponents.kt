package com.example.feature.reports

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.RemoveShoppingCart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.CurrencyFormatter
import com.example.core.designsystem.AdaptiveKeyValueRow
import com.example.core.designsystem.AnimatedKpiText
import com.example.core.designsystem.ErrorStateView
import com.example.core.designsystem.FormattedMoneyText
import com.example.core.designsystem.OfflineBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.SkeletonBox
import com.example.core.designsystem.TrendPill
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackPair
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.core.security.UserSettings
import com.example.domain.model.Coupon
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.DateRangeFilter
import com.example.domain.model.Order
import com.example.domain.model.StoreConnection
import com.example.feature.dashboard.PartialDataBanner
import com.example.feature.dashboard.RangeFilterChip
import com.example.ui.DashboardUiState
import com.example.ui.ListUiState
import java.math.BigDecimal
import java.util.Locale

data class ReportsExportFeedback(
    val message: String,
    val isError: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReportsContent(
    settings: UserSettings,
    store: StoreConnection?,
    dash: DashboardUiState,
    ordersState: ListUiState<Order>,
    couponsState: ListUiState<Coupon>,
    statusLabels: Map<String, String>,
    isOnline: Boolean,
    exportFeedback: ReportsExportFeedback?,
    onBack: () -> Unit,
    onSelectRange: (DateRangeFilter) -> Unit,
    onRefresh: () -> Unit,
    onRetryCoupons: () -> Unit,
    onExportCsv: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isFa = settings.language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    val currency = store?.currencyCode ?: "IRR"
    val m = dash.metrics

    fun money(value: BigDecimal) =
        CurrencyFormatter.format(value, currency, settings.convertIrrToToman, settings.language)

    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)

    val lastSyncLabel = remember(m.lastUpdatedAt, settings.calendarType, settings.language) {
        if (m.lastUpdatedAt > 0L) {
            JalaliCalendar.formatTimestamp(
                m.lastUpdatedAt,
                calendarType = settings.calendarType,
                language = settings.language,
            )
        } else null
    }

    val rangeLabel = if (isFa) dash.selectedRange.labelFa else dash.selectedRange.labelEn
    val csvScope = remember(ordersState.items.size, ordersState.totalItems, ordersState.isLoading) {
        ReportsStateMath.computeCsvExportScope(
            loadedCount = ordersState.items.size,
            totalCount = ordersState.totalItems,
            isLoading = ordersState.isLoading,
        )
    }

    val grossPoints = remember(m.salesSeries) {
        ReportsStateMath.buildSeriesPoints(m.salesSeries) { it.grossSales }
    }
    val netPoints = remember(m.salesSeries) {
        ReportsStateMath.buildSeriesPoints(m.salesSeries) { it.netSales }
    }
    val statusSegments = remember(m, statusLabels, isFa) {
        ReportsStateMath.buildOrderStatusSegments(m, statusLabels, isFa)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = strings.moreReports,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        ReportsFreshnessSubtitle(
                            isOnline = isOnline,
                            fromCache = m.fromCache,
                            lastSyncLabel = lastSyncLabel,
                            isFa = isFa,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onExportCsv,
                        modifier = Modifier.testTag("export_csv_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = if (isFa) "خروجی CSV" else "Export CSV",
                            tint = if (csvScope.canExport) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            },
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val isWide = maxWidth >= 700.dp
            val stackMoneyKpis = shouldStackPair(maxWidth - 32.dp, fontScale, 390f)
            val stackBusiness = shouldStackPair(maxWidth - 32.dp, fontScale, 260f)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1160.dp)
                    .align(Alignment.TopCenter)
                    .testTag("reports_list"),
                contentPadding = PaddingValues(
                    start = WooSpacing.screenHorizontal,
                    end = WooSpacing.screenHorizontal,
                    top = 8.dp,
                    bottom = 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap),
            ) {
                // 1. Date range filter strip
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
                                selected = dash.selectedRange == range,
                                onClick = { onSelectRange(range) },
                                modifier = Modifier.testTag("reports_range_${range.name.lowercase()}"),
                            )
                        }
                    }
                }

                // 2. Freshness / Cache / Partial transparency banners
                if (!isOnline || m.fromCache) {
                    item(key = "offline_banner") {
                        OfflineBanner(
                            lastSyncLabel = lastSyncLabel,
                            onRetry = onRefresh,
                        )
                    }
                }
                if (m.isPartial && !m.fromCache) {
                    item(key = "partial_banner") {
                        PartialDataBanner(
                            metrics = m,
                            isFa = isFa,
                            num = ::num,
                            onRetry = onRefresh,
                        )
                    }
                }

                if (dash.isLoading && m.lastUpdatedAt == 0L) {
                    item(key = "loading_skeleton") {
                        ReportsLoadingSkeleton()
                    }
                } else if (dash.error != null && m.lastUpdatedAt == 0L) {
                    item(key = "error_state") {
                        ErrorStateView(
                            title = if (isFa) "خطا در دریافت گزارش‌ها" else "Failed to load reports",
                            message = dash.error.message(settings.language),
                            hint = dash.error.hint(settings.language),
                            onRetry = onRefresh,
                        )
                    }
                } else {
                    // 3. Financial Overview (Hero Net Sales + Gross / Discounts / Refunds + expandable Tax/Shipping/AOV)
                    item(key = "financial_overview") {
                        AnimatedContent(
                            targetState = dash.selectedRange,
                            transitionSpec = {
                                if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                else fadeIn(tween(WooMotion.STANDARD_MS, easing = WooMotion.EmphasizedDecel)) togetherWith
                                    fadeOut(tween(WooMotion.FAST_MS, easing = WooMotion.EmphasizedDecel))
                            },
                            label = "reports_financial_range",
                        ) { activeRange ->
                            ReportsFinancialOverviewCard(
                                metrics = m,
                                rangeLabel = if (isFa) activeRange.labelFa else activeRange.labelEn,
                                isFa = isFa,
                                strings = strings,
                                money = ::money,
                                num = ::num,
                                isWide = isWide,
                                stackPairs = stackMoneyKpis,
                            )
                        }
                    }

                    // 4. Period Sales Charts
                    if (m.salesSeries.isEmpty()) {
                        item(key = "charts_empty") {
                            ReportsChartsEmptyStateCard(
                                rangeLabel = rangeLabel,
                                isYearlyOrExtended = dash.selectedRange == DateRangeFilter.THIS_YEAR,
                                isFa = isFa,
                            )
                        }
                    } else if (isWide) {
                        item(key = "charts_wide") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(WooSpacing.md),
                                verticalAlignment = Alignment.Top,
                            ) {
                                ReportsGrossSalesBarChartCard(
                                    points = grossPoints,
                                    isFa = isFa,
                                    rangeLabel = rangeLabel,
                                    money = ::money,
                                    num = ::num,
                                    modifier = Modifier.weight(1f),
                                )
                                ReportsNetSalesTrendCard(
                                    points = netPoints,
                                    isFa = isFa,
                                    rangeLabel = rangeLabel,
                                    money = ::money,
                                    num = ::num,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else {
                        item(key = "bar_chart") {
                            ReportsGrossSalesBarChartCard(
                                points = grossPoints,
                                isFa = isFa,
                                rangeLabel = rangeLabel,
                                money = ::money,
                                num = ::num,
                            )
                        }
                        item(key = "trend_chart") {
                            ReportsNetSalesTrendCard(
                                points = netPoints,
                                isFa = isFa,
                                rangeLabel = rangeLabel,
                                money = ::money,
                                num = ::num,
                            )
                        }
                    }

                    // 5. Order Status Distribution + Business Overview
                    if (isWide) {
                        item(key = "status_and_business_wide") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(WooSpacing.md),
                                verticalAlignment = Alignment.Top,
                            ) {
                                ReportsOrderStatusCard(
                                    segments = statusSegments,
                                    isFa = isFa,
                                    num = ::num,
                                    modifier = Modifier.weight(1f),
                                )
                                ReportsBusinessOverviewCard(
                                    metrics = m,
                                    couponsState = couponsState,
                                    strings = strings,
                                    isFa = isFa,
                                    num = ::num,
                                    stackPairs = false,
                                    onRetryCoupons = onRetryCoupons,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else {
                        item(key = "order_status_card") {
                            ReportsOrderStatusCard(
                                segments = statusSegments,
                                isFa = isFa,
                                num = ::num,
                            )
                        }
                        item(key = "business_overview") {
                            ReportsBusinessOverviewCard(
                                metrics = m,
                                couponsState = couponsState,
                                strings = strings,
                                isFa = isFa,
                                num = ::num,
                                stackPairs = stackBusiness,
                                onRetryCoupons = onRetryCoupons,
                            )
                        }
                    }

                    // 6. Honest CSV Export Scope Card
                    item(key = "csv_export_card") {
                        ReportsCsvExportCard(
                            scope = csvScope,
                            feedback = exportFeedback,
                            isFa = isFa,
                            num = ::num,
                            onExportCsv = onExportCsv,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportsFreshnessSubtitle(
    isOnline: Boolean,
    fromCache: Boolean,
    lastSyncLabel: String?,
    isFa: Boolean,
) {
    val palette = rememberWooAnalyticsPalette()
    val statusColor = when {
        !isOnline || fromCache -> palette.warning
        lastSyncLabel != null -> palette.positive
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusIcon = if (!isOnline || fromCache) Icons.Outlined.CloudOff else Icons.Outlined.CloudDone
    val statusText = when {
        !isOnline -> if (isFa) "آفلاین" else "Offline"
        fromCache -> if (isFa) "داده کش‌شده" else "Cached data"
        lastSyncLabel != null -> if (isFa) "به‌روز" else "Live"
        else -> if (isFa) "گزارش تحلیلی" else "Analytics"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.testTag("reports_freshness_badge"),
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            color = statusColor,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        if (!lastSyncLabel.isNullOrBlank()) {
            Text(
                text = "·",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportsFinancialOverviewCard(
    metrics: DashboardMetrics,
    rangeLabel: String,
    isFa: Boolean,
    strings: AppStrings,
    money: (BigDecimal) -> String,
    num: (Int) -> String,
    isWide: Boolean,
    stackPairs: Boolean,
) {
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    var showDetails by remember { mutableStateOf(false) }

    val shares = remember(
        metrics.grossSales,
        metrics.netSales,
        metrics.taxTotal,
        metrics.shippingTotal,
        metrics.discountTotal,
        metrics.refundsTotal,
    ) {
        ReportsStateMath.computeFinancialShares(metrics)
    }

    val comparison = metrics.comparisonPercent
    val compText = comparison?.let {
        val sign = if (it > 0) "+" else ""
        PersianNumbers.formatDigits(String.format(Locale.US, "%s%.1f%%", sign, it), isFa)
    }

    WooCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring())
            .testTag("reports_financial_overview"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero Net Sales summary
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (metrics.isOrdersPartial) {
                        Surface(
                            color = palette.warning.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(WooRadius.pill),
                        ) {
                            SingleLineLabel(
                                text = if (isFa) "ناقص" else "Partial",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.warning,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (compText != null) {
                        TrendPill(
                            label = compText,
                            trendValue = comparison,
                            onDarkSurface = false,
                        )
                    }
                }

                FormattedMoneyText(
                    formatted = money(metrics.netSales),
                    amountStyle = MaterialTheme.typography.headlineMedium,
                    amountColor = MaterialTheme.colorScheme.onSurface,
                    unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    animated = true,
                    reducedMotion = reducedMotion,
                )

                if (compText != null) {
                    Text(
                        text = if (isFa) "$compText نسبت به دوره قبل" else "$compText vs previous period",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Proportional Net vs Deductions bar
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
                        text = if (isFa) "نسبت خالص به کسورات" else "Net vs deductions",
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

            // Secondary financial metrics: Gross, Discounts, Refunds
            val items = listOf(
                Triple(strings.grossSales, money(metrics.grossSales), Icons.Outlined.Payments to MaterialTheme.colorScheme.primary),
                Triple(strings.discount, money(metrics.discountTotal), Icons.Outlined.LocalOffer to palette.warning),
                Triple(strings.refunds, money(metrics.refundsTotal), Icons.Outlined.CurrencyExchange to palette.negative),
            )

            when {
                isWide -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items.forEach { (label, value, iconPair) ->
                            ReportsMetricTile(
                                label = label,
                                value = value,
                                icon = iconPair.first,
                                accentColor = iconPair.second,
                                isMoney = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                stackPairs -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items.forEach { (label, value, iconPair) ->
                            ReportsMetricTile(
                                label = label,
                                value = value,
                                icon = iconPair.first,
                                accentColor = iconPair.second,
                                isMoney = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReportsMetricTile(
                                label = items[0].first,
                                value = items[0].second,
                                icon = items[0].third.first,
                                accentColor = items[0].third.second,
                                isMoney = true,
                                modifier = Modifier.weight(1f),
                            )
                            ReportsMetricTile(
                                label = items[1].first,
                                value = items[1].second,
                                icon = items[1].third.first,
                                accentColor = items[1].third.second,
                                isMoney = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        ReportsMetricTile(
                            label = items[2].first,
                            value = items[2].second,
                            icon = items[2].third.first,
                            accentColor = items[2].third.second,
                            isMoney = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Expandable Tax, Shipping, AOV & Orders count
            AnimatedVisibility(
                visible = showDetails,
                enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)) + expandVertically(),
                exit = fadeOut(tween(if (reducedMotion) 0 else 130)) + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    ReportsDetailRow(strings.tax, money(metrics.taxTotal), MaterialTheme.colorScheme.onSurface)
                    ReportsDetailRow(strings.shipping, money(metrics.shippingTotal), MaterialTheme.colorScheme.onSurface)
                    ReportsDetailRow(strings.avgOrderValue, money(metrics.averageOrderValue), MaterialTheme.colorScheme.onSurface)
                    ReportsDetailRow(strings.ordersCount, num(metrics.ordersCount), MaterialTheme.colorScheme.onSurface)
                }
            }

            TextButton(
                onClick = { showDetails = !showDetails },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("reports_financial_details_toggle"),
            ) {
                SingleLineLabel(
                    text = if (showDetails) {
                        if (isFa) "بستن جزئیات تکمیلی" else "Hide additional details"
                    } else {
                        if (isFa) "مالیات، ارسال و میانگین سبد خرید" else "Tax, shipping & avg order value"
                    },
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (showDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ReportsMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    isMoney: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        shape = RoundedCornerShape(WooRadius.control),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            if (isMoney) {
                FormattedMoneyText(
                    formatted = value,
                    amountStyle = MaterialTheme.typography.titleSmall,
                    amountColor = MaterialTheme.colorScheme.onSurface,
                    unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                AnimatedKpiText(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ReportsDetailRow(label: String, value: String, valueColor: Color) {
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

@Composable
private fun ReportsBusinessOverviewCard(
    metrics: DashboardMetrics,
    couponsState: ListUiState<Coupon>,
    strings: AppStrings,
    isFa: Boolean,
    num: (Int) -> String,
    stackPairs: Boolean,
    onRetryCoupons: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberWooAnalyticsPalette()
    val couponsCount = remember(couponsState.items.size, couponsState.totalItems) {
        ReportsStateMath.resolveCouponsCount(couponsState.items.size, couponsState.totalItems)
    }
    val productsPartialSubtitle = if (metrics.isProductsPartial) {
        if (metrics.productsExpectedCount > 0) {
            if (isFa) "ناقص (${num(metrics.productsFetchedCount)}/${num(metrics.productsExpectedCount)})"
            else "Partial (${metrics.productsFetchedCount}/${metrics.productsExpectedCount})"
        } else {
            if (isFa) "ناقص" else "Partial"
        }
    } else null

    val cells = listOf(
        Triple(strings.productsCount, num(metrics.productsCount), Triple(Icons.Outlined.Inventory2, MaterialTheme.colorScheme.primary, null)),
        Triple(strings.customersCount, num(metrics.customersCount), Triple(Icons.Outlined.People, palette.positive, null)),
        Triple(strings.outOfStock, num(metrics.outOfStockCount), Triple(Icons.Outlined.RemoveShoppingCart, palette.negative, productsPartialSubtitle)),
        Triple(strings.lowStock, num(metrics.lowStockCount), Triple(Icons.Outlined.WarningAmber, palette.warning, productsPartialSubtitle)),
    )

    WooCard(modifier = modifier.fillMaxWidth().testTag("reports_business_overview")) {
        Column(
            modifier = Modifier.padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(title = if (isFa) "نمای کلی کسب‌وکار" else "Business Overview")

            if (stackPairs) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cells.forEach { (label, valText, meta) ->
                        ReportsMetricTile(
                            label = label,
                            value = valText,
                            icon = meta.first,
                            accentColor = meta.second,
                            isMoney = false,
                            subtitle = meta.third,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cells.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { (label, valText, meta) ->
                                ReportsMetricTile(
                                    label = label,
                                    value = valText,
                                    icon = meta.first,
                                    accentColor = meta.second,
                                    isMoney = false,
                                    subtitle = meta.third,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

            // Coupons summary row with loading / error handling
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ConfirmationNumber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.moreCoupons,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                    if (couponsState.error != null) {
                        Text(
                            text = if (isFa) "خطا در دریافت تعداد کوپن‌ها" else "Failed to load coupons count",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (couponsState.totalItems > couponsState.items.size && couponsState.items.isNotEmpty()) {
                        Text(
                            text = if (isFa) "${num(couponsState.items.size)} بارگذاری‌شده از ${num(couponsState.totalItems)}"
                            else "${couponsState.items.size} loaded of ${couponsState.totalItems}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                when {
                    couponsState.isLoading && couponsCount == 0 -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                    couponsState.error != null -> {
                        TextButton(
                            onClick = onRetryCoupons,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reports_coupons_retry_button"),
                        ) {
                            SingleLineLabel(strings.retry, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    else -> {
                        Text(
                            text = num(couponsCount),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportsCsvExportCard(
    scope: CsvExportScope,
    feedback: ReportsExportFeedback?,
    isFa: Boolean,
    num: (Int) -> String,
    onExportCsv: () -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    val scopeHeadline = when {
        scope.isEmpty -> {
            if (isFa) "سفارشی برای خروجی CSV بارگذاری نشده است" else "No loaded orders available to export"
        }
        scope.isPartial && scope.knownTotalCount != null -> {
            if (isFa) "شامل ${num(scope.loadedCount)} سفارش بارگذاری‌شده از کل ${num(scope.knownTotalCount)} سفارش"
            else "Includes ${scope.loadedCount} loaded orders of ${scope.knownTotalCount} total"
        }
        else -> {
            if (isFa) "شامل ${num(scope.loadedCount)} سفارش بارگذاری‌شده در لیست فعلی"
            else "Includes ${scope.loadedCount} currently loaded orders"
        }
    }

    WooCard(modifier = Modifier.fillMaxWidth().testTag("reports_export_scope_card")) {
        Column(
            modifier = Modifier.padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader(title = if (isFa) "خروجی CSV سفارش‌ها" else "Orders CSV Export")
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = if (scope.isPartial || scope.isEmpty) palette.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp).size(16.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = scopeHeadline,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isFa) {
                            "این فایل فقط سفارش‌های بارگذاری‌شده در بخش سفارش‌ها را صادر می‌کند و ممکن است با بازه زمانی انتخاب‌شده در گزارش یکی نباشد."
                        } else {
                            "This export covers only the currently loaded orders list and may not reflect the entire store history or selected date range."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (feedback != null) {
                val fbColor = if (feedback.isError) MaterialTheme.colorScheme.error else palette.positive
                Surface(
                    color = fbColor.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, fbColor.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(WooRadius.control),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_export_feedback_banner"),
                ) {
                    Text(
                        text = feedback.message,
                        style = MaterialTheme.typography.labelMedium,
                        color = fbColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            Button(
                onClick = onExportCsv,
                enabled = scope.canExport,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("reports_export_csv_footer_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.FileDownload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                SingleLineLabel(
                    if (isFa) "خروجی و اشتراک CSV" else "Export & Share CSV",
                )
            }
        }
    }
}

@Composable
private fun ReportsLoadingSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(WooSpacing.sectionGap)) {
        SkeletonBox(heightDp = 196)
        SkeletonBox(heightDp = 216)
        SkeletonBox(heightDp = 180)
        SkeletonBox(heightDp = 156)
    }
}
