package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ChartPoint
import com.example.core.designsystem.DashboardVisualMath
import com.example.core.designsystem.DonutSegment
import com.example.core.designsystem.WooAreaLineChart
import com.example.core.designsystem.WooDonutChart
import com.example.core.localization.AppStrings
import com.example.core.localization.LocalAppStrings
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.SalesBucket
import com.example.feature.dashboard.ChartModeToggle
import com.example.feature.dashboard.FinancialBreakdownCard
import com.example.feature.dashboard.HeroRevenueCard
import com.example.feature.dashboard.InventoryAttentionBanner
import com.example.feature.dashboard.QuickActionsStrip
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.PlumPrimary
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DashboardRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // --- Pure math tests ---

    @Test
    fun `computeFinancialShares returns accurate ratios for normal metrics`() {
        val shares = DashboardVisualMath.computeFinancialShares(
            gross = BigDecimal("1000"),
            net = BigDecimal("800"),
            tax = BigDecimal("90"),
            shipping = BigDecimal("50"),
            discount = BigDecimal("120"),
            refunds = BigDecimal("80"),
        )
        assertEquals(0.8f, shares.netShare, 0.001f)
        assertEquals(0.12f, shares.discountShare, 0.001f)
        assertEquals(0.08f, shares.refundsShare, 0.001f)
        assertEquals(0.20f, shares.deductionsShare, 0.001f)
        assertEquals(0.09f, shares.taxShare, 0.001f)
        assertEquals(0.05f, shares.shippingShare, 0.001f)
    }

    @Test
    fun `computeFinancialShares returns zeros when gross and components are zero`() {
        val shares = DashboardVisualMath.computeFinancialShares(
            gross = BigDecimal.ZERO,
            net = BigDecimal.ZERO,
            tax = BigDecimal.ZERO,
            shipping = BigDecimal.ZERO,
            discount = BigDecimal.ZERO,
            refunds = BigDecimal.ZERO,
        )
        assertEquals(0f, shares.netShare, 0.0001f)
        assertEquals(0f, shares.deductionsShare, 0.0001f)
        assertEquals(0f, shares.taxShare, 0.0001f)
        assertEquals(0f, shares.shippingShare, 0.0001f)
        assertEquals(0f, shares.discountShare, 0.0001f)
        assertEquals(0f, shares.refundsShare, 0.0001f)
    }

    @Test
    fun `computeFinancialShares clamps negative inputs and handles deductions exceeding gross`() {
        val shares = DashboardVisualMath.computeFinancialShares(
            gross = BigDecimal("100"),
            net = BigDecimal("60"),
            tax = BigDecimal("-10"),
            shipping = BigDecimal("-5"),
            discount = BigDecimal("80"),
            refunds = BigDecimal("60"),
        )
        // Effective denominator is max(100, 60 + 80 + 60) = 200
        assertEquals(0.30f, shares.netShare, 0.001f)
        assertEquals(0.40f, shares.discountShare, 0.001f)
        assertEquals(0.30f, shares.refundsShare, 0.001f)
        assertEquals(0.70f, shares.deductionsShare, 0.001f)
        assertEquals(0f, shares.taxShare, 0.001f)
        assertEquals(0f, shares.shippingShare, 0.001f)
    }

    @Test
    fun `computeShare handles normal zero negative and overflow values`() {
        assertEquals(0.5f, DashboardVisualMath.computeShare(BigDecimal("50"), BigDecimal("100")), 0.001f)
        assertEquals(0f, DashboardVisualMath.computeShare(BigDecimal("50"), BigDecimal.ZERO), 0.001f)
        assertEquals(0f, DashboardVisualMath.computeShare(BigDecimal("-10"), BigDecimal("100")), 0.001f)
        assertEquals(1f, DashboardVisualMath.computeShare(BigDecimal("250"), BigDecimal("100")), 0.001f)
    }

    @Test
    fun `computePeakIndex returns highest positive index or null`() {
        assertNull(DashboardVisualMath.computePeakIndex(emptyList()))
        assertNull(DashboardVisualMath.computePeakIndex(listOf(0f, 0f, -1f)))
        assertEquals(2, DashboardVisualMath.computePeakIndex(listOf(10f, 45f, 90f, 30f)))
        assertEquals(0, DashboardVisualMath.computePeakIndex(listOf(100f, 20f, 10f)))
    }

    @Test
    fun `formatPercent clamps cleanly between 0 and 100`() {
        assertEquals(0, DashboardVisualMath.formatPercent(0f, 100f))
        assertEquals(0, DashboardVisualMath.formatPercent(25f, 0f))
        assertEquals(0, DashboardVisualMath.formatPercent(-5f, 100f))
        assertEquals(25, DashboardVisualMath.formatPercent(25f, 100f))
        assertEquals(100, DashboardVisualMath.formatPercent(180f, 100f))
    }

    @Test
    fun `computeNearestChartIndex maps touch coordinates accurately`() {
        assertEquals(0, DashboardVisualMath.computeNearestChartIndex(0f, 300f, 1))
        assertEquals(0, DashboardVisualMath.computeNearestChartIndex(100f, 0f, 4))
        assertEquals(0, DashboardVisualMath.computeNearestChartIndex(-20f, 300f, 4))
        assertEquals(1, DashboardVisualMath.computeNearestChartIndex(100f, 300f, 4))
        assertEquals(2, DashboardVisualMath.computeNearestChartIndex(205f, 300f, 4))
        assertEquals(3, DashboardVisualMath.computeNearestChartIndex(450f, 300f, 4))
    }

    // --- Compose UI tests ---

    private fun sampleMetrics(partial: Boolean = false) = DashboardMetrics(
        grossSales = BigDecimal("1250000"),
        netSales = BigDecimal("1000000"),
        taxTotal = BigDecimal("90000"),
        shippingTotal = BigDecimal("60000"),
        discountTotal = BigDecimal("150000"),
        refundsTotal = BigDecimal("100000"),
        previousPeriodNetSales = BigDecimal("800000"),
        ordersCount = 14,
        averageOrderValue = BigDecimal("71428"),
        isOrdersPartial = partial,
        salesSeries = listOf(
            SalesBucket("D1", BigDecimal("200000"), BigDecimal("180000"), 3),
            SalesBucket("D2", BigDecimal("450000"), BigDecimal("360000"), 5),
            SalesBucket("D3", BigDecimal("600000"), BigDecimal("460000"), 6),
        ),
    )

    @Test
    fun `hero and financial breakdown expand in Light mode FA RTL`() {
        val strings = AppStrings.Persian
        val metrics = sampleMetrics(partial = true)
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalAppStrings provides strings,
            ) {
                WooManagerTheme(darkTheme = false) {
                    Column(
                        modifier = Modifier
                            .width(360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        HeroRevenueCard(
                            metrics = metrics,
                            rangeLabel = "۷ روز گذشته",
                            isFa = true,
                            strings = strings,
                            money = { "${it.toPlainString()} تومان" },
                            num = { it.toString() },
                        )
                        FinancialBreakdownCard(
                            metrics = metrics,
                            isFa = true,
                            strings = strings,
                            money = { "${it.toPlainString()} تومان" },
                            onNavigateReports = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hero_partial_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_breakdown_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.tax).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.shipping).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.discount).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.refunds).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `hero and financial breakdown expand in Dark mode EN LTR`() {
        val strings = AppStrings.English
        val metrics = sampleMetrics(partial = false)
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalAppStrings provides strings,
            ) {
                WooManagerTheme(darkTheme = true) {
                    Column(
                        modifier = Modifier
                            .width(360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        HeroRevenueCard(
                            metrics = metrics,
                            rangeLabel = "Last 7 Days",
                            isFa = false,
                            strings = strings,
                            money = { "$${it.toPlainString()}" },
                            num = { it.toString() },
                        )
                        FinancialBreakdownCard(
                            metrics = metrics,
                            isFa = false,
                            strings = strings,
                            money = { "$${it.toPlainString()}" },
                            onNavigateReports = {},
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hero_partial_badge").assertDoesNotExist()
        // Net sales appears in both HeroRevenueCard and FinancialBreakdownCard
        composeTestRule.onAllNodesWithText("$1000000").assertCountEquals(2)
        composeTestRule.onNodeWithTag("dashboard_breakdown_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.tax).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.refunds).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `chart mode toggle switches between sales and orders tabs`() {
        var selectedOrders = false
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                var showOrders by remember { mutableStateOf(false) }
                ChartModeToggle(
                    showOrders = showOrders,
                    isFa = false,
                    onSelectOrders = {
                        showOrders = it
                        selectedOrders = it
                    },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_chart_sales_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_chart_orders_tab").performClick()
        composeTestRule.waitForIdle()
        assertTrue(selectedOrders)
        composeTestRule.onNodeWithTag("dashboard_chart_sales_tab").performClick()
        composeTestRule.waitForIdle()
        assertFalse(selectedOrders)
    }

    @Test
    fun `inventory attention banner hides when zero and displays when non-zero`() {
        var showAlert by mutableStateOf(false)
        var clicked = false
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = true) {
                InventoryAttentionBanner(
                    outOfStockCount = if (showAlert) 3 else 0,
                    lowStockCount = if (showAlert) 5 else 0,
                    isFa = false,
                    num = { it.toString() },
                    onNavigateInventory = { clicked = true },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_inventory_alert").assertDoesNotExist()

        composeTestRule.runOnUiThread { showAlert = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_inventory_alert").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(clicked)
    }

    @Test
    fun `quick actions strip triggers callbacks and charts render interactively`() {
        var lastAction = -1
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                Column(modifier = Modifier.width(360.dp)) {
                    QuickActionsStrip(
                        isFa = false,
                        strings = AppStrings.English,
                        onNavigateOrders = { lastAction = 0 },
                        onNavigateInventory = { lastAction = 1 },
                        onNavigateReports = { lastAction = 2 },
                        onNavigateStores = { lastAction = 3 },
                    )
                    WooAreaLineChart(
                        points = listOf(ChartPoint("D1", 10f), ChartPoint("D2", 25f), ChartPoint("D3", 15f)),
                        lineColor = PlumPrimary,
                        interactive = true,
                    )
                    WooDonutChart(
                        segments = listOf(
                            DonutSegment("Processing", 4f, PlumPrimary),
                            DonutSegment("Completed", 6f, MintSecondary),
                        ),
                        interactive = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_quick_action_1").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, lastAction)
        composeTestRule.onNodeWithText("Processing").assertIsDisplayed()
        composeTestRule.onNodeWithText("Completed").assertIsDisplayed()
    }
}
