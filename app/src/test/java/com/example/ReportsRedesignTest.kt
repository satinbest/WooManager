package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import android.provider.Settings
import com.example.core.common.AppError
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.core.security.UserSettings
import com.example.domain.model.Address
import com.example.domain.model.Coupon
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.DateRangeFilter
import com.example.domain.model.Order
import com.example.domain.model.SalesBucket
import com.example.domain.model.StoreConnection
import com.example.domain.usecase.AnalyticsCalculator
import com.example.feature.reports.ReportsContent
import com.example.feature.reports.ReportsExportFeedback
import com.example.feature.reports.ReportsStateMath
import com.example.ui.DashboardUiState
import com.example.ui.ListUiState
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class ReportsRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleStore = StoreConnection(
        id = "store-1",
        name = "فروشگاه نمونه",
        baseUrl = "https://shop.example.com",
        consumerKey = "ck_test",
        consumerSecret = "cs_test",
        currencyCode = "IRR",
        timezone = "Asia/Tehran",
    )

    private fun sampleOrder(
        id: Long,
        number: String = id.toString(),
        status: String = "completed",
        customerName: String = "سارا احمدی",
        total: BigDecimal = BigDecimal("1000000"),
        tax: BigDecimal = BigDecimal("90000"),
        shipping: BigDecimal = BigDecimal("50000"),
        discount: BigDecimal = BigDecimal("100000"),
        refunded: BigDecimal = BigDecimal.ZERO,
        dateCreated: String = "2026-12-28T10:00:00",
    ): Order = Order(
        id = id,
        number = number,
        status = status,
        currency = "IRR",
        dateCreated = dateCreated,
        dateModified = dateCreated,
        total = total,
        subtotal = total,
        discountTotal = discount,
        shippingTotal = shipping,
        totalTax = tax,
        customerId = id,
        billing = Address(firstName = customerName, email = "sara@example.com", phone = "09120000000"),
        shipping = Address(firstName = customerName),
        paymentMethod = "zarinpal",
        paymentMethodTitle = "زرین‌پال",
        shippingMethodTitle = "پست پیشتاز",
        customerNote = "",
        lineItems = emptyList(),
        refunds = emptyList(),
        totalRefunded = refunded,
    )

    private fun sampleCoupon(id: Long, code: String = "OFF$id") = Coupon(
        id = id,
        code = code,
        amount = "10",
        discountType = "percent",
        description = "",
        dateExpires = null,
        usageCount = 2,
        usageLimit = 10,
        usageLimitPerUser = 1,
        minimumAmount = "",
        maximumAmount = "",
        productIds = emptyList(),
        categoryIds = emptyList(),
        freeShipping = false,
        individualUse = false,
    )

    private val populatedMetrics = DashboardMetrics(
        grossSales = BigDecimal("12500000"),
        netSales = BigDecimal("10200000"),
        taxTotal = BigDecimal("900000"),
        shippingTotal = BigDecimal("400000"),
        discountTotal = BigDecimal("700000"),
        refundsTotal = BigDecimal("300000"),
        previousPeriodNetSales = BigDecimal("8500000"),
        averageOrderValue = BigDecimal("2500000"),
        ordersCount = 5,
        statusCounts = mapOf("completed" to 3, "processing" to 1, "wc-custom-pack" to 1),
        productsCount = 42,
        outOfStockCount = 3,
        lowStockCount = 6,
        customersCount = 18,
        salesSeries = listOf(
            SalesBucket("۰۶ دی", BigDecimal("2000000"), BigDecimal("1600000"), 1),
            SalesBucket("۰۷ دی", BigDecimal("5500000"), BigDecimal("4600000"), 2),
            SalesBucket("۰۸ دی", BigDecimal("5000000"), BigDecimal("4000000"), 2),
        ),
        lastUpdatedAt = 1_767_000_000_000L,
    )

    private fun renderReports(
        settings: UserSettings = UserSettings(language = AppLanguage.FA, convertIrrToToman = true),
        dash: DashboardUiState = DashboardUiState(metrics = populatedMetrics, selectedRange = DateRangeFilter.LAST_7_DAYS),
        ordersState: ListUiState<Order> = ListUiState(items = listOf(sampleOrder(1), sampleOrder(2)), totalItems = 10),
        couponsState: ListUiState<Coupon> = ListUiState(items = listOf(sampleCoupon(1)), totalItems = 4),
        statusLabels: Map<String, String> = mapOf("custom-pack" to "در حال بسته‌بندی"),
        isOnline: Boolean = true,
        exportFeedback: ReportsExportFeedback? = null,
        width: Dp = 393.dp,
        height: Dp = 900.dp,
        darkTheme: Boolean = false,
        fontScale: Float = 1f,
        reducedMotion: Boolean = true,
        onSelectRange: (DateRangeFilter) -> Unit = {},
        onRefresh: () -> Unit = {},
        onRetryCoupons: () -> Unit = {},
        onExportCsv: () -> Unit = {},
    ) {
        val isFa = settings.language == AppLanguage.FA
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        Settings.Global.putFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            if (reducedMotion) 0f else 1f,
        )
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalAppStrings provides AppStrings.forLanguage(settings.language),
                    LocalCalendarType provides if (isFa) CalendarType.JALALI else CalendarType.GREGORIAN,
                    LocalLayoutDirection provides if (isFa) LayoutDirection.Rtl else LayoutDirection.Ltr,
                    LocalDensity provides Density(density = LocalDensity.current.density, fontScale = fontScale),
                ) {
                    Box(modifier = Modifier.width(width).height(height)) {
                        ReportsContent(
                            settings = settings,
                            store = sampleStore,
                            dash = dash,
                            ordersState = ordersState,
                            couponsState = couponsState,
                            statusLabels = statusLabels,
                            isOnline = isOnline,
                            exportFeedback = exportFeedback,
                            onBack = {},
                            onSelectRange = onSelectRange,
                            onRefresh = onRefresh,
                            onRetryCoupons = onRetryCoupons,
                            onExportCsv = onExportCsv,
                        )
                    }
                }
            }
        }
    }

    // ---- Pure unit tests ----

    @Test
    fun sanitizeChartValues_guardsNaNInfinityNegativeAndOverflow() {
        assertEquals(0f, ReportsStateMath.sanitizeChartFloat(Float.NaN), 0f)
        assertEquals(0f, ReportsStateMath.sanitizeChartFloat(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0f, ReportsStateMath.sanitizeChartFloat(Float.NEGATIVE_INFINITY), 0f)
        assertEquals(0f, ReportsStateMath.sanitizeChartFloat(-42.5f), 0f)
        assertEquals(12.5f, ReportsStateMath.sanitizeChartFloat(12.5f), 0.001f)

        assertEquals(0f, ReportsStateMath.sanitizeChartValue(BigDecimal("-100")), 0f)
        assertEquals(0f, ReportsStateMath.sanitizeChartValue(BigDecimal.ZERO), 0f)
        val huge = BigDecimal("1e60")
        val sanitizedHuge = ReportsStateMath.sanitizeChartValue(huge)
        assertTrue(sanitizedHuge.isFinite())
        assertEquals(Float.MAX_VALUE, sanitizedHuge, 0f)
    }

    @Test
    fun buildSeriesPoints_handlesHugeValuesAllZeroAndNegativeSafely() {
        val hugeSeries = listOf(
            SalesBucket("D1", BigDecimal("1e50"), BigDecimal("-500"), 1),
            SalesBucket("D2", BigDecimal("2e50"), BigDecimal.ZERO, 2),
        )
        val grossPoints = ReportsStateMath.buildSeriesPoints(hugeSeries) { it.grossSales }
        assertEquals(2, grossPoints.size)
        assertEquals(0.5f, grossPoints[0].normalizedRatio, 0.001f)
        assertEquals(1.0f, grossPoints[1].normalizedRatio, 0.001f)
        assertEquals(BigDecimal("2e50"), grossPoints[1].exactValue)
        assertTrue(ReportsStateMath.hasPositiveSeriesData(grossPoints))
        assertEquals(1, ReportsStateMath.findPeakIndex(grossPoints))

        val netPoints = ReportsStateMath.buildSeriesPoints(hugeSeries) { it.netSales }
        assertEquals(0f, netPoints[0].normalizedRatio, 0f)
        assertEquals(BigDecimal.ZERO, netPoints[0].exactValue)
        assertFalse(ReportsStateMath.hasPositiveSeriesData(netPoints))
        assertNull(ReportsStateMath.findPeakIndex(netPoints))
        assertTrue(ReportsStateMath.buildSeriesPoints(emptyList()) { it.grossSales }.isEmpty())
    }

    @Test
    fun buildOrderStatusSegments_normalizesSortsAndUsesLegacyFallback() {
        val dynamicMetrics = DashboardMetrics(
            statusCounts = mapOf(
                "wc-processing" to 2,
                "processing" to 1,
                "completed" to 5,
                "cancelled" to 0,
                "custom-ready" to 2,
            ),
        )
        val segments = ReportsStateMath.buildOrderStatusSegments(
            metrics = dynamicMetrics,
            statusLabels = mapOf("custom-ready" to "آماده ارسال"),
            isFa = true,
        )
        assertEquals(listOf("completed", "processing", "custom-ready"), segments.map { it.slug })
        assertEquals(listOf(5, 3, 2), segments.map { it.count })
        assertEquals(listOf(50, 30, 20), segments.map { it.percentage })
        assertEquals("آماده ارسال", segments.last().label)

        val legacyMetrics = DashboardMetrics(
            onHoldCount = 2,
            failedCount = 1,
            completedCount = 1,
        )
        val legacySegments = ReportsStateMath.buildOrderStatusSegments(legacyMetrics, emptyMap(), isFa = false)
        assertEquals(listOf("on-hold", "completed", "failed"), legacySegments.map { it.slug })

        assertTrue(ReportsStateMath.buildOrderStatusSegments(DashboardMetrics(), emptyMap(), isFa = true).isEmpty())
    }

    @Test
    fun csvScopeAndCouponsCount_reportHonestBounds() {
        val emptyScope = ReportsStateMath.computeCsvExportScope(loadedCount = 0, totalCount = 0)
        assertTrue(emptyScope.isEmpty)
        assertFalse(emptyScope.canExport)
        assertFalse(emptyScope.isPartial)

        val partialScope = ReportsStateMath.computeCsvExportScope(loadedCount = 20, totalCount = 145)
        assertTrue(partialScope.isPartial)
        assertEquals(145, partialScope.knownTotalCount)
        assertTrue(partialScope.canExport)

        val unknownTotalScope = ReportsStateMath.computeCsvExportScope(loadedCount = 12, totalCount = 0)
        assertFalse(unknownTotalScope.isPartial)
        assertNull(unknownTotalScope.knownTotalCount)

        assertEquals(25, ReportsStateMath.resolveCouponsCount(loadedCount = 10, totalItems = 25))
        assertEquals(10, ReportsStateMath.resolveCouponsCount(loadedCount = 10, totalItems = 0))
    }

    @Test
    fun buildOrdersCsv_preservesHeaderColumnsAndEscapesQuotes() {
        val csv = AnalyticsCalculator.buildOrdersCsv(
            listOf(sampleOrder(id = 99, number = "99", customerName = "Ali \"The Boss\", Jr.")),
        )
        val lines = csv.trim().lines()
        assertEquals(
            "OrderNumber,Status,Date,Customer,Email,Phone,Total,Tax,Shipping,Discount,Refunded,Currency,PaymentMethod",
            lines[0],
        )
        assertTrue(lines[1].contains("\"Ali \"\"The Boss\"\", Jr.\""))

        val emptyCsv = AnalyticsCalculator.buildOrdersCsv(emptyList())
        assertEquals(1, emptyCsv.trim().lines().size)
    }

    @Test
    fun analyticsCalculator_preservesFinancialAndYearlySeriesSemantics() {
        val orders = listOf(
            sampleOrder(id = 1, status = "completed", total = BigDecimal("1000"), tax = BigDecimal("100"), shipping = BigDecimal("50"), discount = BigDecimal("20"), refunded = BigDecimal("100"), dateCreated = "2026-12-28T12:00:00"),
            sampleOrder(id = 2, status = "cancelled", total = BigDecimal("500"), tax = BigDecimal("0"), shipping = BigDecimal("0"), discount = BigDecimal("0"), refunded = BigDecimal("200"), dateCreated = "2026-12-28T14:00:00"),
        )
        val metrics = AnalyticsCalculator.computeDashboard(
            orders = orders,
            productsCount = 10,
            outOfStockCount = 1,
            lowStockCount = 2,
            customersCount = 5,
            filter = DateRangeFilter.THIS_YEAR,
            zoneId = ZoneId.of("UTC"),
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            nowDate = LocalDate.of(2026, 12, 30),
        )
        assertEquals(BigDecimal("1000"), metrics.grossSales)
        assertEquals(BigDecimal("750"), metrics.netSales)
        // refundsTotal sums across ALL period orders (including cancelled)
        assertEquals(BigDecimal("300"), metrics.refundsTotal)
        // rangeDays > 31 skips zero-filling, emitting sparse buckets only for dates with valid sales
        assertEquals(1, metrics.salesSeries.size)
        assertEquals(BigDecimal("1000"), metrics.salesSeries.first().grossSales)
        assertEquals(BigDecimal("750"), metrics.salesSeries.first().netSales)
        assertEquals(1, metrics.salesSeries.first().ordersCount)
    }

    // ---- Robolectric Compose tests ----

    @Test
    fun rangeChipClick_triggersCallback() {
        var selected: DateRangeFilter? = null
        renderReports(onSelectRange = { selected = it })

        composeTestRule.onNodeWithTag("reports_range_last_30_days").performClick()
        assertEquals(DateRangeFilter.LAST_30_DAYS, selected)
    }

    @Test
    fun financialOverview_displaysMetricsAndExpandsAdditionalDetails() {
        renderReports(
            settings = UserSettings(language = AppLanguage.EN, convertIrrToToman = false),
        )
        composeTestRule.onNodeWithTag("reports_financial_overview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_financial_details_toggle").performClick()
        composeTestRule.onNodeWithText("Tax").assertIsDisplayed()
        composeTestRule.onNodeWithText("Shipping").assertIsDisplayed()
        composeTestRule.onNodeWithText("Avg Order Value").assertIsDisplayed()
    }

    @Test
    fun charts_populated_displayTooltipsAndCanvases() {
        renderReports()
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_bar_chart_card"))
        composeTestRule.onNodeWithTag("reports_bar_chart_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_bar_chart_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_bar_chart_tooltip").assertIsDisplayed()

        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_trend_chart_card"))
        composeTestRule.onNodeWithTag("reports_trend_chart_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_trend_chart_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_trend_chart_tooltip").assertIsDisplayed()
    }

    @Test
    fun charts_thisYearEmptySeries_showsReadableExplanation() {
        val yearlyMetrics = populatedMetrics.copy(salesSeries = emptyList())
        renderReports(
            settings = UserSettings(language = AppLanguage.EN),
            dash = DashboardUiState(metrics = yearlyMetrics, selectedRange = DateRangeFilter.THIS_YEAR),
        )
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_charts_empty"))
        composeTestRule.onNodeWithTag("reports_charts_empty").assertIsDisplayed()
        composeTestRule.onNodeWithText("Daily charts unavailable for This Year").assertIsDisplayed()
    }

    @Test
    fun charts_allZeroSeries_showsInlineEmptyStatesWithoutCrashing() {
        val zeroSeries = listOf(
            SalesBucket("D1", BigDecimal.ZERO, BigDecimal.ZERO, 0),
            SalesBucket("D2", BigDecimal.ZERO, BigDecimal.ZERO, 0),
        )
        renderReports(
            settings = UserSettings(language = AppLanguage.EN),
            dash = DashboardUiState(metrics = populatedMetrics.copy(salesSeries = zeroSeries)),
        )
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_bar_chart_card"))
        composeTestRule.onNodeWithText("No gross sales recorded in this period.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_trend_chart_card"))
        composeTestRule.onNodeWithText("Net sales remained zero across this period.").assertIsDisplayed()
    }

    @Test
    fun orderStatusCard_showsEmptyStateWhenNoOrders() {
        renderReports(
            settings = UserSettings(language = AppLanguage.EN),
            dash = DashboardUiState(metrics = populatedMetrics.copy(statusCounts = emptyMap())),
        )
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_status_empty"))
        composeTestRule.onNodeWithTag("reports_status_empty").assertIsDisplayed()
    }

    @Test
    fun cachedAndPartialBanners_showDataTransparencyNotices() {
        renderReports(
            settings = UserSettings(language = AppLanguage.EN),
            dash = DashboardUiState(
                metrics = populatedMetrics.copy(
                    fromCache = false,
                    isOrdersPartial = true,
                    ordersFetchedCount = 200,
                    ordersExpectedCount = 500,
                ),
            ),
        )
        composeTestRule.onNodeWithTag("dashboard_partial_banner").assertIsDisplayed()
    }

    @Test
    fun couponsError_showsRetryButtonAndInvokesCallback() {
        var retried = false
        renderReports(
            settings = UserSettings(language = AppLanguage.EN),
            couponsState = ListUiState(error = AppError.NoInternet()),
            onRetryCoupons = { retried = true },
        )
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_coupons_retry_button"))
        composeTestRule.onNodeWithTag("reports_coupons_retry_button").performClick()
        assertTrue(retried)
    }

    @Test
    fun csvExportCard_disclosesPartialScopeAndDisablesWhenEmpty() {
        var exportClicks = 0
        renderReports(
            settings = UserSettings(language = AppLanguage.EN),
            ordersState = ListUiState(items = emptyList(), totalItems = 0),
            exportFeedback = ReportsExportFeedback("No loaded orders are available to export as CSV.", isError = true),
            onExportCsv = { exportClicks++ },
        )
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_export_scope_card"))
        composeTestRule.onNodeWithText("No loaded orders available to export").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_export_feedback_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_export_csv_footer_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("export_csv_button").performClick()
        assertEquals(1, exportClicks)
    }

    @Test
    fun csvExportCard_partialDataset_enabledAndShowsScope() {
        var exported = 0
        renderReports(
            settings = UserSettings(language = AppLanguage.EN),
            ordersState = ListUiState(items = listOf(sampleOrder(1), sampleOrder(2)), totalItems = 40),
            onExportCsv = { exported++ },
        )
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_export_csv_footer_button"))
        composeTestRule.onNodeWithText("Includes 2 loaded orders of 40 total").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_export_csv_footer_button").assertIsEnabled().performClick()
        assertEquals(1, exported)
    }

    @Test
    fun compact320dpRtlDarkLargeFont_rendersWithoutCrash() {
        renderReports(
            settings = UserSettings(language = AppLanguage.FA, convertIrrToToman = true),
            width = 320.dp,
            height = 720.dp,
            darkTheme = true,
            fontScale = 1.5f,
            reducedMotion = true,
        )
        composeTestRule.onNodeWithTag("reports_financial_overview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_export_scope_card"))
        composeTestRule.onNodeWithTag("reports_export_scope_card").assertIsDisplayed()
    }

    @Test
    fun expanded840dpLtrLight_rendersSideBySideChartsAndBusinessOverview() {
        renderReports(
            settings = UserSettings(language = AppLanguage.EN, convertIrrToToman = false),
            width = 840.dp,
            height = 960.dp,
            darkTheme = false,
            fontScale = 1f,
            reducedMotion = false,
        )
        composeTestRule.onNodeWithTag("reports_financial_overview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_bar_chart_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_trend_chart_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_business_overview"))
        composeTestRule.onNodeWithTag("reports_business_overview").assertIsDisplayed()
    }

    @Test
    fun hugeMonetaryValues_360dp_renderCleanlyWithoutOverflowCrash() {
        val hugeMetrics = populatedMetrics.copy(
            grossSales = BigDecimal("98765432109876543210"),
            netSales = BigDecimal("87654321098765432109"),
            salesSeries = listOf(
                SalesBucket("D1", BigDecimal("1e42"), BigDecimal("8e41"), 2),
                SalesBucket("D2", BigDecimal("3e42"), BigDecimal("2e42"), 5),
            ),
        )
        renderReports(
            settings = UserSettings(language = AppLanguage.EN, convertIrrToToman = false),
            dash = DashboardUiState(metrics = hugeMetrics),
            width = 360.dp,
            height = 800.dp,
        )
        composeTestRule.onNodeWithTag("reports_financial_overview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_bar_chart_card"))
        composeTestRule.onNodeWithTag("reports_bar_chart_card").assertIsDisplayed()
    }
}
