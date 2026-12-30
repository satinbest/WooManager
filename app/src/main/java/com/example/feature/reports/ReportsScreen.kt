package com.example.feature.reports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.ExternalActions
import com.example.core.localization.AppLanguage
import com.example.core.localization.PersianNumbers
import com.example.domain.model.OrderStatusHelper
import com.example.domain.usecase.AnalyticsCalculator
import com.example.ui.WooAppViewModel

@Composable
fun ReportsScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val dash by viewModel.dashboardState.collectAsStateWithLifecycle()
    val orderStatuses by viewModel.orderStatuses.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val couponsState by viewModel.couponsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    val isFa = settings.language == AppLanguage.FA
    val statusLabels = remember(orderStatuses) {
        orderStatuses.associate { OrderStatusHelper.normalizeSlug(it.slug) to it.label }
    }
    var exportFeedback by remember(store?.id) { mutableStateOf<ReportsExportFeedback?>(null) }

    LaunchedEffect(store?.id) {
        viewModel.loadCoupons()
    }

    fun handleExportCsv() {
        val loaded = ordersState.items
        if (loaded.isEmpty()) {
            val msg = if (isFa) {
                "سفارشی برای صدور فایل CSV بارگذاری نشده است."
            } else {
                "No loaded orders are available to export as CSV."
            }
            exportFeedback = ReportsExportFeedback(msg, isError = true)
            viewModel.emitMessage(msg)
            return
        }

        val csv = AnalyticsCalculator.buildOrdersCsv(loaded)
        val ok = ExternalActions.exportAndShareCsv(
            context = context,
            fileName = "woomanager_orders_report.csv",
            csvContent = csv,
            title = if (isFa) "خروجی CSV گزارش سفارش‌ها" else "Export Orders CSV",
        )
        val msg = if (ok) {
            val countStr = PersianNumbers.formatDigits(loaded.size.toString(), isFa)
            if (isFa) {
                "فایل CSV برای $countStr سفارش بارگذاری‌شده آماده اشتراک‌گذاری شد."
            } else {
                "CSV prepared for ${loaded.size} loaded orders."
            }
        } else {
            if (isFa) "خطا در اشتراک‌گذاری فایل CSV." else "Failed to share CSV."
        }
        exportFeedback = ReportsExportFeedback(msg, isError = !ok)
        viewModel.emitMessage(msg)
    }

    ReportsContent(
        settings = settings,
        store = store,
        dash = dash,
        ordersState = ordersState,
        couponsState = couponsState,
        statusLabels = statusLabels,
        isOnline = isOnline,
        exportFeedback = exportFeedback,
        onBack = onBack,
        onSelectRange = { viewModel.setDashboardRange(it) },
        onRefresh = { viewModel.loadDashboard(refresh = true) },
        onRetryCoupons = { viewModel.loadCoupons() },
        onExportCsv = ::handleExportCsv,
    )
}
