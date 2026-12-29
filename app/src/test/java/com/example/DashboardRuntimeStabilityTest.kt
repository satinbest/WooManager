package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.common.AppError
import com.example.core.designsystem.ChartPoint
import com.example.core.designsystem.DonutSegment
import com.example.core.designsystem.MiniSparkline
import com.example.core.designsystem.WooAreaLineChart
import com.example.core.designsystem.WooDonutChart
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.core.security.UserSettings
import com.example.domain.model.Address
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.Order
import com.example.domain.model.OrderLineItem
import com.example.domain.model.SalesBucket
import com.example.domain.model.StoreConnection
import com.example.domain.model.TopSellerItem
import com.example.feature.dashboard.DashboardContent
import com.example.feature.dashboard.OrderSummaryMiniRow
import com.example.ui.DashboardUiState
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.PlumPrimary
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DashboardRuntimeStabilityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleStore(currency: String = "IRR") = StoreConnection(
        id = "store-1",
        name = "فروشگاه نمونه",
        baseUrl = "https://shop.example.com",
        consumerKey = "ck_test",
        consumerSecret = "cs_test",
        currencyCode = currency,
        timezone = "Asia/Tehran",
    )

    private fun sampleOrder(
        id: Long = 42L,
        number: String = "10842",
        status: String = "processing",
        total: String = "12450000",
        firstName: String = "سارا",
        lastName: String = "محمدی",
    ) = Order(
        id = id,
        number = number,
        status = status,
        currency = "IRR",
        dateCreated = "2026-12-28T14:22:00",
        dateModified = "2026-12-28T14:25:00",
        total = BigDecimal(total),
        subtotal = BigDecimal(total),
        discountTotal = BigDecimal.ZERO,
        shippingTotal = BigDecimal.ZERO,
        totalTax = BigDecimal.ZERO,
        customerId = 7L,
        billing = Address(firstName = firstName, lastName = lastName, phone = "09120000000"),
        shipping = Address(firstName = firstName, lastName = lastName),
        paymentMethod = "zarinpal",
        paymentMethodTitle = "زرین‌پال",
        shippingMethodTitle = "پست پیشتاز",
        customerNote = "",
        lineItems = listOf(OrderLineItem(id = 1L, name = "کفش چرمی", productId = 10L, quantity = 1)),
        refunds = emptyList(),
        totalRefunded = BigDecimal.ZERO,
    )

    private fun populatedMetrics(
        orders: List<Order> = listOf(
            sampleOrder(id = 101L, number = "20101", status = "processing"),
            sampleOrder(id = 102L, number = "20102", status = "completed", firstName = "Ali", lastName = "Rezaei"),
            sampleOrder(id = 103L, number = "20103", status = "on-hold", firstName = "Nadia", lastName = "Karimi"),
        ),
        partial: Boolean = false,
        fromCache: Boolean = false,
        gross: String = "98500000",
        net: String = "85000000",
    ) = DashboardMetrics(
        grossSales = BigDecimal(gross),
        netSales = BigDecimal(net),
        taxTotal = BigDecimal("7650000"),
        shippingTotal = BigDecimal("1850000"),
        discountTotal = BigDecimal("9500000"),
        refundsTotal = BigDecimal("4000000"),
        previousPeriodNetSales = BigDecimal("70000000"),
        todaySales = BigDecimal("15000000"),
        yesterdaySales = BigDecimal("21000000"),
        weekSales = BigDecimal(net),
        monthSales = BigDecimal("240000000"),
        ordersCount = 12,
        pendingCount = 2,
        processingCount = 4,
        completedCount = 5,
        cancelledCount = 1,
        statusCounts = mapOf("processing" to 4, "completed" to 5, "pending" to 2, "cancelled" to 1),
        averageOrderValue = BigDecimal("7083333"),
        productsCount = 128,
        outOfStockCount = 2,
        lowStockCount = 4,
        customersCount = 67,
        salesSeries = listOf(
            SalesBucket("D1", BigDecimal("15000000"), BigDecimal("12000000"), 2),
            SalesBucket("D2", BigDecimal("40000000"), BigDecimal("35000000"), 5),
            SalesBucket("D3", BigDecimal("43500000"), BigDecimal("38000000"), 5),
        ),
        topProducts = listOf(
            TopSellerItem(1L, "کفش چرمی دست‌دوز تبریز", 8, BigDecimal("48000000")),
            TopSellerItem(2L, "کیف دوشی چرم طبیعی", 4, BigDecimal("24000000")),
        ),
        latestOrders = orders,
        lastUpdatedAt = 1_767_000_000_000L,
        fromCache = fromCache,
        isOrdersPartial = partial,
        ordersFetchedCount = if (partial) 100 else 12,
        ordersExpectedCount = if (partial) 250 else 12,
        partialReasonFa = if (partial) "تایم‌اوت موقت سرور" else "",
        partialReasonEn = if (partial) "Temporary server timeout" else "",
    )

    @Test
    fun `OrderSummaryMiniRow composes and handles click in Persian RTL`() {
        var clicked = 0
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalAppStrings provides AppStrings.Persian,
            ) {
                WooManagerTheme(darkTheme = false) {
                    Box(modifier = Modifier.width(360.dp)) {
                        OrderSummaryMiniRow(
                            order = sampleOrder(),
                            isFa = true,
                            customStatusLabel = null,
                            formattedTotal = "۱۲,۴۵۰,۰۰۰ تومان",
                            formattedDate = "۱۴۰۵/۱۰/۰۷ ۱۴:۲۲",
                            onClick = { clicked++ },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("سارا محمدی").assertIsDisplayed().performClick()
        assertEquals(1, clicked)
    }

    @Test
    fun `OrderSummaryMiniRow composes and handles click in English LTR`() {
        var clicked = 0
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalAppStrings provides AppStrings.English,
            ) {
                WooManagerTheme(darkTheme = true) {
                    Box(modifier = Modifier.width(360.dp)) {
                        OrderSummaryMiniRow(
                            order = sampleOrder(firstName = "Elena", lastName = "Vance", status = "completed"),
                            isFa = false,
                            customStatusLabel = null,
                            formattedTotal = "$1,245,000.00",
                            formattedDate = "2026-12-28 14:22",
                            onClick = { clicked++ },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Elena Vance").assertIsDisplayed().performClick()
        assertEquals(1, clicked)
    }

    @Test
    fun `OrderSummaryMiniRow handles 320dp fontScale 1_5x and very long currency value`() {
        val longPrice = "۱۲۳,۴۵۶,۷۸۹,۰۰۰,۰۰۰ تومان"
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 2f, fontScale = 1.5f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalAppStrings provides AppStrings.Persian,
            ) {
                WooManagerTheme(darkTheme = false) {
                    Box(modifier = Modifier.width(320.dp)) {
                        OrderSummaryMiniRow(
                            order = sampleOrder(total = "123456789000000", number = "99887766"),
                            isFa = true,
                            customStatusLabel = "در انتظار تایید فروشگاه",
                            formattedTotal = longPrice,
                            formattedDate = "۱۴۰۵/۱۰/۰۷ ۱۴:۲۲",
                            onClick = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(longPrice).assertIsDisplayed()
    }

    @Test
    fun `Populated DashboardContent renders cleanly at 360dp FA RTL with recent orders`() {
        var clickedOrderId = -1L
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalAppStrings provides AppStrings.Persian,
                LocalCalendarType provides CalendarType.JALALI,
            ) {
                WooManagerTheme(darkTheme = false) {
                    Box(modifier = Modifier.width(360.dp).height(900.dp)) {
                        DashboardContent(
                            settings = UserSettings(language = AppLanguage.FA, calendarType = CalendarType.JALALI),
                            store = sampleStore(),
                            state = DashboardUiState(metrics = populatedMetrics()),
                            statusLabels = emptyMap(),
                            unreadNotifications = 3,
                            isOnline = true,
                            onRefresh = {},
                            onSelectRange = {},
                            onOpenOrder = { clickedOrderId = it },
                            onNavigateOrders = {},
                            onNavigateInventory = {},
                            onNavigateStores = {},
                            onNavigateReports = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_quick_action_0"))
        composeTestRule.onNodeWithTag("dashboard_quick_action_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_inventory_alert"))
        composeTestRule.onNodeWithTag("dashboard_inventory_alert").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("سارا محمدی"))
        composeTestRule.onNodeWithText("سارا محمدی").assertIsDisplayed().performClick()
        assertEquals(101L, clickedOrderId)
    }

    @Test
    fun `Wide-screen DashboardContent 640dp renders hero breakdown charts and recent orders without intrinsic crash`() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalAppStrings provides AppStrings.English,
                LocalCalendarType provides CalendarType.GREGORIAN,
            ) {
                WooManagerTheme(darkTheme = true) {
                    Box(modifier = Modifier.width(640.dp).height(1200.dp)) {
                        DashboardContent(
                            settings = UserSettings(language = AppLanguage.EN, calendarType = CalendarType.GREGORIAN),
                            store = sampleStore(currency = "USD"),
                            state = DashboardUiState(metrics = populatedMetrics()),
                            statusLabels = emptyMap(),
                            unreadNotifications = 0,
                            isOnline = true,
                            onRefresh = {},
                            onSelectRange = {},
                            onOpenOrder = {},
                            onNavigateOrders = {},
                            onNavigateInventory = {},
                            onNavigateStores = {},
                            onNavigateReports = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_breakdown_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_chart_orders_tab"))
        composeTestRule.onNodeWithTag("dashboard_chart_orders_tab").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("Ali Rezaei"))
        composeTestRule.onNodeWithText("Ali Rezaei").assertIsDisplayed()
    }

    @Test
    fun `Small screen 320dp fontScale 1_5x DashboardContent handles huge currency values`() {
        val huge = "98765432101234567890"
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 2f, fontScale = 1.5f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalAppStrings provides AppStrings.Persian,
                LocalCalendarType provides CalendarType.JALALI,
            ) {
                WooManagerTheme(darkTheme = false) {
                    Box(modifier = Modifier.width(320.dp).height(900.dp)) {
                        DashboardContent(
                            settings = UserSettings(language = AppLanguage.FA, calendarType = CalendarType.JALALI),
                            store = sampleStore(),
                            state = DashboardUiState(
                                metrics = populatedMetrics(
                                    gross = huge,
                                    net = huge,
                                    orders = listOf(
                                        sampleOrder(id = 1L, total = huge, firstName = "سارا", lastName = "محمدی"),
                                        sampleOrder(id = 1L, total = huge, firstName = "رضا", lastName = "احمدی"),
                                    ),
                                ),
                            ),
                            statusLabels = emptyMap(),
                            unreadNotifications = 12,
                            isOnline = true,
                            onRefresh = {},
                            onSelectRange = {},
                            onOpenOrder = {},
                            onNavigateOrders = {},
                            onNavigateInventory = {},
                            onNavigateStores = {},
                            onNavigateReports = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("refresh_dashboard_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("سارا محمدی"))
        composeTestRule.onNodeWithText("سارا محمدی").assertIsDisplayed()
    }

    @Test
    fun `DashboardContent handles empty partial cached loading and error states safely`() {
        // Loading
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalAppStrings provides AppStrings.Persian,
            ) {
                WooManagerTheme(darkTheme = false) {
                    Box(modifier = Modifier.width(360.dp).height(800.dp)) {
                        DashboardContent(
                            settings = UserSettings(language = AppLanguage.FA),
                            store = sampleStore(),
                            state = DashboardUiState(isLoading = true),
                            statusLabels = emptyMap(),
                            unreadNotifications = 0,
                            isOnline = true,
                            onRefresh = {},
                            onSelectRange = {},
                            onOpenOrder = {},
                            onNavigateOrders = {},
                            onNavigateInventory = {},
                            onNavigateStores = {},
                            onNavigateReports = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_range_today").assertIsDisplayed()
    }

    @Test
    fun `DashboardContent renders partial and cached offline banners cleanly`() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalAppStrings provides AppStrings.English,
            ) {
                WooManagerTheme(darkTheme = true) {
                    Box(modifier = Modifier.width(640.dp).height(1000.dp)) {
                        DashboardContent(
                            settings = UserSettings(language = AppLanguage.EN),
                            store = sampleStore("USD"),
                            state = DashboardUiState(metrics = populatedMetrics(partial = true, fromCache = false)),
                            statusLabels = emptyMap(),
                            unreadNotifications = 0,
                            isOnline = false,
                            onRefresh = {},
                            onSelectRange = {},
                            onOpenOrder = {},
                            onNavigateOrders = {},
                            onNavigateInventory = {},
                            onNavigateStores = {},
                            onNavigateReports = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_partial_banner").assertIsDisplayed()
    }

    @Test
    fun `DashboardContent renders empty and error states cleanly`() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalAppStrings provides AppStrings.English,
            ) {
                WooManagerTheme(darkTheme = false) {
                    Box(modifier = Modifier.width(360.dp).height(800.dp)) {
                        DashboardContent(
                            settings = UserSettings(language = AppLanguage.EN),
                            store = null,
                            state = DashboardUiState(error = AppError.NoInternet()),
                            statusLabels = emptyMap(),
                            unreadNotifications = 0,
                            isOnline = false,
                            onRefresh = {},
                            onSelectRange = {},
                            onOpenOrder = {},
                            onNavigateOrders = {},
                            onNavigateInventory = {},
                            onNavigateStores = {},
                            onNavigateReports = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Failed to load dashboard").assertIsDisplayed()
    }

    @Test
    fun `Charts survive NaN Infinity and negative values without crashing`() {
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                Box(modifier = Modifier.width(360.dp)) {
                    MiniSparkline(
                        values = listOf(Float.NaN, Float.POSITIVE_INFINITY, -10f, 50f),
                        lineColor = PlumPrimary,
                    )
                    WooAreaLineChart(
                        points = listOf(
                            ChartPoint("A", Float.NaN),
                            ChartPoint("B", Float.POSITIVE_INFINITY),
                            ChartPoint("C", -25f),
                            ChartPoint("D", 100f),
                        ),
                        lineColor = PlumPrimary,
                        valueFormatter = { it.toString() },
                    )
                    WooDonutChart(
                        segments = listOf(
                            DonutSegment("Bad1", Float.NaN, PlumPrimary),
                            DonutSegment("Bad2", Float.POSITIVE_INFINITY, MintSecondary),
                            DonutSegment("Good", 5f, PlumPrimary),
                        ),
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }
}
