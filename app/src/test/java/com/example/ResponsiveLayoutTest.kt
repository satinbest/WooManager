package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AdaptiveKeyValueRow
import com.example.core.designsystem.AdaptiveTwoButtonRow
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.designsystem.MetricCard
import com.example.core.designsystem.OfflineBanner
import com.example.core.designsystem.OrderStatusBadge
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.dimensionFieldColumns
import com.example.core.designsystem.effectiveWidthDp
import com.example.core.designsystem.shouldShowAllBottomBarLabels
import com.example.core.designsystem.shouldStackButtons
import com.example.core.designsystem.shouldStackPair
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppStrings
import com.example.core.localization.LocalAppStrings
import com.example.ui.theme.StatusCompleted
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResponsiveLayoutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `effectiveWidthDp scales width inversely with fontScale`() {
        assertEquals(320f, effectiveWidthDp(320.dp, 1.0f), 0.01f)
        assertEquals(360f, effectiveWidthDp(360.dp, 1.0f), 0.01f)
        assertEquals(246.15f, effectiveWidthDp(320.dp, 1.3f), 0.05f)
        assertEquals(213.33f, effectiveWidthDp(320.dp, 1.5f), 0.05f)
        assertEquals(240f, effectiveWidthDp(360.dp, 1.5f), 0.05f)
        // Guard against scale < 1f
        assertEquals(360f, effectiveWidthDp(360.dp, 0.8f), 0.01f)
    }

    @Test
    fun `shouldStackPair triggers on 320dp and 360dp with enlarged font`() {
        assertTrue(shouldStackPair(320.dp, 1.0f, 360f))
        assertTrue(shouldStackPair(320.dp, 1.5f, 360f))
        assertFalse(shouldStackPair(360.dp, 1.0f, 360f))
        assertTrue(shouldStackPair(360.dp, 1.3f, 360f))
        assertTrue(shouldStackPair(360.dp, 1.5f, 360f))
        assertFalse(shouldStackPair(600.dp, 1.5f, 360f))
    }

    @Test
    fun `shouldStackButtons triggers when two buttons cannot fit comfortably`() {
        // Default 2 * 148 + 8 = 304dp required
        assertTrue(shouldStackButtons(288.dp, 1.0f, buttonCount = 2))
        assertFalse(shouldStackButtons(328.dp, 1.0f, buttonCount = 2))
        assertTrue(shouldStackButtons(328.dp, 1.3f, buttonCount = 2))
        assertTrue(shouldStackButtons(328.dp, 1.5f, buttonCount = 2))
        assertFalse(shouldStackButtons(600.dp, 1.5f, buttonCount = 2))
    }

    @Test
    fun `shouldStackRow triggers for narrow widths and high font scales`() {
        assertTrue(shouldStackRow(280.dp, 1.0f, 300f))
        assertFalse(shouldStackRow(320.dp, 1.0f, 300f))
        assertTrue(shouldStackRow(320.dp, 1.3f, 300f))
        assertTrue(shouldStackRow(360.dp, 1.5f, 300f))
        assertFalse(shouldStackRow(412.dp, 1.0f, 300f))
    }

    @Test
    fun `shouldShowAllBottomBarLabels hides inactive labels when cramped`() {
        assertFalse(shouldShowAllBottomBarLabels(320.dp, tabCount = 5, fontScale = 1.0f))
        assertTrue(shouldShowAllBottomBarLabels(360.dp, tabCount = 5, fontScale = 1.0f))
        assertFalse(shouldShowAllBottomBarLabels(360.dp, tabCount = 5, fontScale = 1.3f))
        assertFalse(shouldShowAllBottomBarLabels(360.dp, tabCount = 5, fontScale = 1.5f))
        assertTrue(shouldShowAllBottomBarLabels(600.dp, tabCount = 5, fontScale = 1.5f))
    }

    @Test
    fun `dimensionFieldColumns adapts from 4 to 2 to 1`() {
        assertEquals(4, dimensionFieldColumns(600.dp, 1.0f))
        assertEquals(2, dimensionFieldColumns(360.dp, 1.0f))
        assertEquals(2, dimensionFieldColumns(320.dp, 1.0f))
        assertEquals(1, dimensionFieldColumns(320.dp, 1.3f))
        assertEquals(1, dimensionFieldColumns(320.dp, 1.5f))
        assertEquals(1, dimensionFieldColumns(360.dp, 1.5f))
    }

    @Test
    fun `AdaptiveTwoButtonRow stacks vertically at 320dp 1_5x FA RTL`() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 2f, fontScale = 1.5f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalAppStrings provides AppStrings.Persian,
            ) {
                WooManagerTheme {
                    Box(modifier = Modifier.width(320.dp)) {
                        AdaptiveTwoButtonRow(
                            primary = { mod ->
                                Button(onClick = {}, modifier = mod.testTag("primary_btn")) {
                                    SingleLineLabel("ذخیره تنظیمات")
                                }
                            },
                            secondary = { mod ->
                                OutlinedButton(onClick = {}, modifier = mod.testTag("secondary_btn")) {
                                    SingleLineLabel("پیش‌نمایش نمونه")
                                }
                            },
                        )
                    }
                }
            }
        }

        val primaryBounds = composeTestRule.onNodeWithTag("primary_btn").getUnclippedBoundsInRoot()
        val secondaryBounds = composeTestRule.onNodeWithTag("secondary_btn").getUnclippedBoundsInRoot()
        // When stacked vertically, primary renders above secondary.
        assertTrue(
            "Expected primary button to be stacked above secondary at 320dp / 1.5x fontScale",
            primaryBounds.bottom <= secondaryBounds.top,
        )
        composeTestRule.onNodeWithText("ذخیره تنظیمات").assertIsDisplayed()
        composeTestRule.onNodeWithText("پیش‌نمایش نمونه").assertIsDisplayed()
    }

    @Test
    fun `AdaptiveKeyValueRow stacks price below label at 320dp 1_5x EN LTR`() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 2f, fontScale = 1.5f),
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalAppStrings provides AppStrings.English,
            ) {
                WooManagerTheme {
                    Box(modifier = Modifier.width(320.dp)) {
                        AdaptiveKeyValueRow(
                            label = "Order #10849203 Total Amount",
                            value = "12,450,000 Toman",
                        )
                    }
                }
            }
        }

        val labelBounds = composeTestRule.onNodeWithText("Order #10849203 Total Amount").getUnclippedBoundsInRoot()
        val valueBounds = composeTestRule.onNodeWithText("12,450,000 Toman").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected value to stack below label at 320dp / 1.5x fontScale",
            labelBounds.bottom <= valueBounds.top,
        )
    }

    @Test
    fun `MetricCard OrderStatusBadge OfflineBanner render cleanly at 360dp 1_5x FA RTL`() {
        val fullPrice = "۳,۱۴۰,۰۰۰ تومان"
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 2f, fontScale = 1.5f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalAppStrings provides AppStrings.Persian,
            ) {
                WooManagerTheme {
                    Column(modifier = Modifier.width(360.dp)) {
                        MetricCard(
                            title = "فروش خالص ۷ روز گذشته",
                            value = fullPrice,
                            icon = Icons.Outlined.Payments,
                            accentColor = StatusCompleted,
                            deltaLabel = "+۲۲٫۵٪",
                            deltaPositive = true,
                        )
                        OrderStatusBadge(status = "processing", isFa = true)
                        OfflineBanner(lastSyncLabel = "۱۴۰۵/۱۰/۰۲ ۱۴:۱۱", onRetry = {})
                    }
                }
            }
        }

        composeTestRule.onNodeWithText(fullPrice).assertIsDisplayed()
        composeTestRule.onNodeWithText("در حال انجام").assertIsDisplayed()
        composeTestRule.onNodeWithText(AppStrings.Persian.retry).assertIsDisplayed()
    }

    @Test
    fun `ConfirmActionDialog renders stacked actions at 320dp 1_5x EN LTR`() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 2f, fontScale = 1.5f),
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalAppStrings provides AppStrings.English,
            ) {
                WooManagerTheme {
                    Box(modifier = Modifier.width(320.dp)) {
                        ConfirmActionDialog(
                            title = "Delete Order #98765",
                            message = "This will permanently remove the selected order.",
                            confirmText = "Delete Order",
                            isDestructive = true,
                            onConfirm = {},
                            onDismiss = {},
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithText("Delete Order #98765").assertIsDisplayed()
        composeTestRule.onNodeWithText("Delete Order").assertIsDisplayed()
        composeTestRule.onNodeWithText(AppStrings.English.cancel).assertIsDisplayed()
    }
}
