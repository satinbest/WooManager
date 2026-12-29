package com.example.feature.reports

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.CurrencyFormatter
import com.example.core.common.ExternalActions
import com.example.core.designsystem.*
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.DateRangeFilter
import com.example.domain.model.OrderStatusHelper
import com.example.domain.usecase.AnalyticsCalculator
import com.example.ui.WooAppViewModel
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val dash by viewModel.dashboardState.collectAsStateWithLifecycle()
    val orderStatuses by viewModel.orderStatuses.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val couponsState by viewModel.couponsState.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val statusLabels = remember(orderStatuses) {
        orderStatuses.associate { OrderStatusHelper.normalizeSlug(it.slug) to it.label }
    }
    val currency = store?.currencyCode ?: "IRR"
    val m = dash.metrics

    fun money(v: java.math.BigDecimal) =
        CurrencyFormatter.format(v, currency, settings.convertIrrToToman, settings.language)

    LaunchedEffect(store?.id) {
        viewModel.loadCoupons()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.moreReports) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val csv = AnalyticsCalculator.buildOrdersCsv(ordersState.items)
                            val ok = ExternalActions.exportAndShareCsv(
                                context = context,
                                fileName = "woomanager_orders_report.csv",
                                csvContent = csv,
                                title = if (isFa) "خروجی CSV گزارش سفارش‌ها" else "Export Orders CSV",
                            )
                            if (!ok) {
                                viewModel.emitMessage(if (isFa) "خطا در اشتراک‌گذاری فایل CSV." else "Failed to share CSV.")
                            }
                        },
                        modifier = Modifier.testTag("export_csv_button"),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = if (isFa) "خروجی CSV" else "Export CSV")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            val isWide = maxWidth >= 700.dp
            val stackMoneyKpis = shouldStackPair(maxWidth - 32.dp, fontScale, 390f)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1140.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DateRangeFilter.entries.filter { it != DateRangeFilter.CUSTOM }) { range ->
                            FilterChip(
                                selected = dash.selectedRange == range,
                                onClick = { viewModel.setDashboardRange(range) },
                                label = { SingleLineLabel(if (isFa) range.labelFa else range.labelEn) },
                            )
                        }
                    }
                }

                if (isWide) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(strings.grossSales, money(m.grossSales), Icons.Outlined.Payments, PlumPrimary, Modifier.weight(1f))
                            MetricCard(strings.netSales, money(m.netSales), Icons.Outlined.TrendingUp, MintSecondary, Modifier.weight(1f))
                            MetricCard(strings.discount, money(m.discountTotal), Icons.Outlined.LocalOffer, AmberTertiary, Modifier.weight(1f))
                            MetricCard(strings.refunds, money(m.refundsTotal), Icons.Outlined.CurrencyExchange, CrimsonError, Modifier.weight(1f))
                        }
                    }
                } else if (stackMoneyKpis) {
                    item { MetricCard(strings.grossSales, money(m.grossSales), Icons.Outlined.Payments, PlumPrimary, Modifier.fillMaxWidth()) }
                    item { MetricCard(strings.netSales, money(m.netSales), Icons.Outlined.TrendingUp, MintSecondary, Modifier.fillMaxWidth()) }
                    item { MetricCard(strings.discount, money(m.discountTotal), Icons.Outlined.LocalOffer, AmberTertiary, Modifier.fillMaxWidth()) }
                    item { MetricCard(strings.refunds, money(m.refundsTotal), Icons.Outlined.CurrencyExchange, CrimsonError, Modifier.fillMaxWidth()) }
                } else {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(strings.grossSales, money(m.grossSales), Icons.Outlined.Payments, PlumPrimary, Modifier.weight(1f))
                            MetricCard(strings.netSales, money(m.netSales), Icons.Outlined.TrendingUp, MintSecondary, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(strings.discount, money(m.discountTotal), Icons.Outlined.LocalOffer, AmberTertiary, Modifier.weight(1f))
                            MetricCard(strings.refunds, money(m.refundsTotal), Icons.Outlined.CurrencyExchange, CrimsonError, Modifier.weight(1f))
                        }
                    }
                }

                if (m.salesSeries.isNotEmpty()) {
                    if (isWide) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                WooCard(modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        SectionHeader(title = if (isFa) "نمودار ستونی فروش دوره" else "Period Sales Bar Chart")
                                        WooBarChart(
                                            points = m.salesSeries.map { ChartPoint(it.label, it.grossSales.toFloat()) },
                                            barColor = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }
                                WooCard(modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        SectionHeader(title = if (isFa) "روند فروش خالص" else "Net Sales Trend")
                                        WooAreaLineChart(
                                            points = m.salesSeries.map { ChartPoint(it.label, it.netSales.toFloat()) },
                                            lineColor = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            WooCard {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    SectionHeader(title = if (isFa) "نمودار ستونی فروش دوره" else "Period Sales Bar Chart")
                                    WooBarChart(
                                        points = m.salesSeries.map { ChartPoint(it.label, it.grossSales.toFloat()) },
                                        barColor = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                        item {
                            WooCard {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    SectionHeader(title = if (isFa) "روند فروش خالص" else "Net Sales Trend")
                                    WooAreaLineChart(
                                        points = m.salesSeries.map { ChartPoint(it.label, it.netSales.toFloat()) },
                                        lineColor = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(title = if (isFa) "توزیع وضعیت سفارش‌ها" else "Orders by Status")
                        Spacer(Modifier.height(10.dp))
                        val reportSegments = if (m.statusCounts.isNotEmpty()) {
                            m.statusCounts.entries
                                .filter { it.value > 0 }
                                .sortedByDescending { it.value }
                                .map { (slug, count) ->
                                    val (label, color) = orderStatusStyle(slug, isFa, statusLabels[slug])
                                    DonutSegment(label, count.toFloat(), color)
                                }
                        } else {
                            listOf(
                                DonutSegment(if (isFa) "در انتظار" else "Pending", m.pendingCount.toFloat(), StatusPending),
                                DonutSegment(if (isFa) "در حال انجام" else "Processing", m.processingCount.toFloat(), StatusProcessing),
                                DonutSegment(if (isFa) "تکمیل‌شده" else "Completed", m.completedCount.toFloat(), StatusCompleted),
                                DonutSegment(if (isFa) "لغوشده" else "Cancelled", m.cancelledCount.toFloat(), StatusCancelled),
                                DonutSegment(if (isFa) "مستردشده" else "Refunded", m.refundedCount.toFloat(), StatusRefunded),
                            )
                        }
                        WooDonutChart(segments = reportSegments)
                    }
                }
            }

            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader(title = if (isFa) "خلاصه انبار و تخفیف‌ها" else "Inventory & Coupons Summary")
                        ReportLine(strings.productsCount, PersianNumbers.formatDigits(m.productsCount.toString(), isFa))
                        ReportLine(strings.outOfStock, PersianNumbers.formatDigits(m.outOfStockCount.toString(), isFa))
                        ReportLine(strings.lowStock, PersianNumbers.formatDigits(m.lowStockCount.toString(), isFa))
                        ReportLine(strings.moreCoupons, PersianNumbers.formatDigits(couponsState.items.size.toString(), isFa))
                        ReportLine(strings.customersCount, PersianNumbers.formatDigits(m.customersCount.toString(), isFa))
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val csv = AnalyticsCalculator.buildOrdersCsv(ordersState.items)
                        ExternalActions.exportAndShareCsv(
                            context,
                            "woomanager_orders_report.csv",
                            csv,
                            if (isFa) "اشتراک‌گذاری CSV" else "Share CSV",
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    SingleLineLabel(if (isFa) "خروجی و اشتراک CSV" else "Export & Share CSV")
                }
            }
        }
        }
    }
}

@Composable
private fun ReportLine(label: String, value: String) {
    AdaptiveKeyValueRow(
        label = label,
        value = value,
        labelStyle = MaterialTheme.typography.bodyMedium,
        valueStyle = MaterialTheme.typography.bodyMedium,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        valueColor = MaterialTheme.colorScheme.onSurface,
        valueFontWeight = FontWeight.Bold,
        minEffectiveWidthDp = 280f,
    )
}
