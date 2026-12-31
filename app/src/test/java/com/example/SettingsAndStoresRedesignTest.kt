package com.example

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.core.localization.ThemeMode
import com.example.core.security.UserSettings
import com.example.domain.model.ApiPermission
import com.example.domain.model.StoreConnection
import com.example.feature.settings.IntervalValidationResult
import com.example.feature.settings.ManageStoresContent
import com.example.feature.settings.MoreMenuContent
import com.example.feature.settings.SettingsContent
import com.example.feature.settings.SettingsMath
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class SettingsAndStoresRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val storeA = StoreConnection(
        id = "store-a",
        name = "فروشگاه الف",
        baseUrl = "https://alpha.example.com",
        consumerKey = "ck_super_secret_do_not_expose",
        consumerSecret = "cs_super_secret_do_not_expose",
        wpAppPassword = "wp_app_password_secret",
        permission = ApiPermission.READ_WRITE,
        currencyCode = "IRR",
        timezone = "Asia/Tehran",
        wcVersion = "9.4.0",
    )

    private val storeB = StoreConnection(
        id = "store-b",
        name = "Beta Commerce Store With Very Long Display Name",
        baseUrl = "https://beta-very-long-domain.example.com/shop",
        consumerKey = "ck_other_secret",
        consumerSecret = "cs_other_secret",
        permission = ApiPermission.READ_ONLY,
        currencyCode = "USD",
        timezone = "UTC",
        wcVersion = "9.3.1",
    )

    private fun renderThemed(
        language: AppLanguage = AppLanguage.FA,
        darkTheme: Boolean = false,
        fontScale: Float = 1f,
        widthDp: Dp = 412.dp,
        heightDp: Dp = 1000.dp,
        reducedMotion: Boolean = false,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            if (reducedMotion) 0f else 1f,
        )
        val strings = AppStrings.forLanguage(language)
        val layoutDirection = if (language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr
        val baseDensity = context.resources.displayMetrics.density
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides strings,
                LocalCalendarType provides if (language == AppLanguage.FA) CalendarType.JALALI else CalendarType.GREGORIAN,
                LocalLayoutDirection provides layoutDirection,
                LocalDensity provides Density(density = baseDensity, fontScale = fontScale),
            ) {
                WooManagerTheme(darkTheme = darkTheme) {
                    Box(modifier = Modifier.width(widthDp).height(heightDp)) {
                        content()
                    }
                }
            }
        }
    }

    // ---- Pure unit tests: Interval overflow & boundary safety ----

    @Test
    fun validateCustomInterval_preventsOverflowAndEnforcesExactBounds() {
        // Huge values that would overflow Int * 60 or even Long!
        assertTrue(SettingsMath.validateCustomInterval("99999999", unitIsHours = true) is IntervalValidationResult.Invalid)
        assertTrue(SettingsMath.validateCustomInterval("99999999999999999999999", unitIsHours = true) is IntervalValidationResult.Invalid)
        assertTrue(SettingsMath.validateCustomInterval("2147483647", unitIsHours = true) is IntervalValidationResult.Invalid)
        assertTrue(SettingsMath.validateCustomInterval("35791395", unitIsHours = true) is IntervalValidationResult.Invalid)

        // Blank, zero, negative, non-numeric
        assertTrue(SettingsMath.validateCustomInterval("", unitIsHours = false) is IntervalValidationResult.Invalid)
        assertTrue(SettingsMath.validateCustomInterval("0", unitIsHours = false) is IntervalValidationResult.Invalid)
        assertTrue(SettingsMath.validateCustomInterval("-15", unitIsHours = false) is IntervalValidationResult.Invalid)
        assertTrue(SettingsMath.validateCustomInterval("abc", unitIsHours = true) is IntervalValidationResult.Invalid)

        // Exact lower & upper boundaries
        assertTrue(SettingsMath.validateCustomInterval("14", unitIsHours = false) is IntervalValidationResult.Invalid)
        assertEquals(IntervalValidationResult.Valid(15), SettingsMath.validateCustomInterval("15", unitIsHours = false))
        assertEquals(IntervalValidationResult.Valid(10080), SettingsMath.validateCustomInterval("10080", unitIsHours = false))
        assertTrue(SettingsMath.validateCustomInterval("10081", unitIsHours = false) is IntervalValidationResult.Invalid)

        // Hours boundaries (168h = 10,080m)
        assertEquals(IntervalValidationResult.Valid(60), SettingsMath.validateCustomInterval("1", unitIsHours = true))
        assertEquals(IntervalValidationResult.Valid(10080), SettingsMath.validateCustomInterval("168", unitIsHours = true))
        assertTrue(SettingsMath.validateCustomInterval("169", unitIsHours = true) is IntervalValidationResult.Invalid)

        // Persian digits
        assertEquals(IntervalValidationResult.Valid(120), SettingsMath.validateCustomInterval("۲", unitIsHours = true))
        assertEquals("12345", SettingsMath.sanitizePositiveIntegerInput("۱a۲b۳۴۵۶۷", maxDigits = 5))
    }

    @Test
    fun reconcilePendingStore_dropsRemovedStoreAndUpdatesRenamedStore() {
        assertNull(SettingsMath.reconcilePendingStore(null, listOf(storeA)))
        assertNull(SettingsMath.reconcilePendingStore(storeB, listOf(storeA)))
        val renamed = storeA.copy(name = "فروشگاه الف جدید")
        assertEquals(renamed, SettingsMath.reconcilePendingStore(storeA, listOf(renamed, storeB)))
        assertEquals(1, SettingsMath.clampLowStockThreshold(0))
        assertEquals(999, SettingsMath.clampLowStockThreshold(5000))
    }

    // ---- Robolectric Compose tests: MoreMenu ----

    @Test
    fun moreMenu_triggersAllNavigationCallbacksAndShowsActiveStore() {
        val clicked = mutableListOf<String>()
        renderThemed(language = AppLanguage.EN, widthDp = 412.dp, heightDp = 1200.dp) {
            MoreMenuContent(
                language = AppLanguage.EN,
                activeStore = storeA,
                onOpenReports = { clicked += "reports" },
                onOpenInventory = { clicked += "inventory" },
                onOpenCoupons = { clicked += "coupons" },
                onOpenCategories = { clicked += "categories" },
                onOpenReviews = { clicked += "reviews" },
                onOpenStores = { clicked += "stores" },
                onOpenSettings = { clicked += "settings" },
                onOpenAbout = { clicked += "about" },
            )
        }

        composeTestRule.onNodeWithTag("more_active_store_card").assertIsDisplayed()
        listOf(
            "more_reports_item",
            "more_inventory_item",
            "more_coupons_item",
            "more_categories_item",
            "more_reviews_item",
            "more_stores_item",
            "more_settings_item",
            "more_about_item",
        ).forEach { tag ->
            composeTestRule.onNodeWithTag(tag).performScrollTo().performClick()
        }
        assertEquals(
            listOf("reports", "inventory", "coupons", "categories", "reviews", "stores", "settings", "about"),
            clicked,
        )
    }

    // ---- Robolectric Compose tests: Settings ----

    @Test
    fun settings_languageCalendarThemeCurrencyLowStockAndBiometricStatesWork() {
        var current by mutableStateOf(
            UserSettings(
                language = AppLanguage.EN,
                calendarType = CalendarType.GREGORIAN,
                themeMode = ThemeMode.LIGHT,
                convertIrrToToman = true,
                lowStockThreshold = 5,
                notificationsEnabled = true,
                notificationIntervalMinutes = 60,
            ),
        )
        var appliedInterval: Int? = null
        var checkNowCount = 0
        var invoiceOpened = false
        var healthStoreId: String? = null
        var cacheCleared = false

        renderThemed(language = AppLanguage.EN, widthDp = 412.dp, heightDp = 2400.dp) {
            SettingsContent(
                settings = current,
                activeStore = storeA,
                canUseBiometrics = false,
                onBack = {},
                onLanguageChange = { current = current.copy(language = it) },
                onCalendarChange = { current = current.copy(calendarType = it) },
                onThemeChange = { current = current.copy(themeMode = it) },
                onConvertIrrToTomanChange = { current = current.copy(convertIrrToToman = it) },
                onLowStockThresholdChange = { current = current.copy(lowStockThreshold = it) },
                onBiometricToggle = {},
                onNotificationsToggle = { current = current.copy(notificationsEnabled = it) },
                onApplyIntervalMinutes = { appliedInterval = it },
                onCheckNotificationsNow = { checkNowCount++ },
                onToggleCategory = { _, _ -> },
                onRetentionChange = { _, _ -> },
                onOpenInvoiceSettings = { invoiceOpened = true },
                onOpenStoreHealth = { healthStoreId = it },
                onClearActiveStoreCache = { cacheCleared = true },
            )
        }

        // Language, calendar, theme
        composeTestRule.onNodeWithTag("settings_lang_fa").performScrollTo().performClick()
        assertEquals(AppLanguage.FA, current.language)
        composeTestRule.onNodeWithTag("settings_cal_jalali").performScrollTo().performClick()
        assertEquals(CalendarType.JALALI, current.calendarType)
        composeTestRule.onNodeWithTag("settings_theme_dark").performScrollTo().performClick()
        assertEquals(ThemeMode.DARK, current.themeMode)

        // Currency & low stock threshold
        composeTestRule.onNodeWithTag("settings_toman_switch").performScrollTo().performClick()
        assertFalse(current.convertIrrToToman)
        composeTestRule.onNodeWithTag("settings_low_stock_plus").performScrollTo().performClick()
        assertEquals(6, current.lowStockThreshold)

        // Biometric unavailable state disables switch
        composeTestRule.onNodeWithTag("settings_biometric_unavailable").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_biometric_switch").assertIsNotEnabled()

        // Invalid custom interval (> 168h) shows error and never applies
        composeTestRule.onNodeWithTag("interval_unit_hours").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("custom_interval_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("custom_interval_input").performTextInput("200")
        composeTestRule.onNodeWithTag("apply_custom_interval_button").performScrollTo().performClick()
        assertNull(appliedInterval)
        composeTestRule.onNodeWithTag("settings_interval_error").performScrollTo().assertIsDisplayed()

        // Valid custom interval (4h = 240m) applies cleanly
        composeTestRule.onNodeWithTag("custom_interval_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("custom_interval_input").performTextInput("4")
        composeTestRule.onNodeWithTag("apply_custom_interval_button").performScrollTo().performClick()
        assertEquals(240, appliedInterval)

        // Check now + additional entries
        composeTestRule.onNodeWithTag("check_notifications_now_button").performScrollTo().performClick()
        assertEquals(1, checkNowCount)
        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_open_invoice_builder"))
        composeTestRule.onNodeWithTag("settings_open_invoice_builder").performClick()
        assertTrue(invoiceOpened)
        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_open_store_health"))
        composeTestRule.onNodeWithTag("settings_open_store_health").performClick()
        assertEquals(storeA.id, healthStoreId)
        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_clear_cache_button"))
        composeTestRule.onNodeWithTag("settings_clear_cache_button").performClick()
        assertTrue(cacheCleared)
    }

    // ---- Robolectric Compose tests: ManageStores ----

    @Test
    fun manageStores_hidesSecretsShowsActiveStateAndTriggersCallbacks() {
        var selectedId: String? = null
        var editedId: String? = null
        var healthId: String? = null
        var deleteId: String? = null
        var logoutRequested = false

        renderThemed(language = AppLanguage.EN, widthDp = 412.dp, heightDp = 1200.dp) {
            ManageStoresContent(
                language = AppLanguage.EN,
                stores = listOf(storeA, storeB),
                activeStoreId = storeA.id,
                onBack = {},
                onSelectStore = { selectedId = it.id },
                onAddStore = {},
                onEditStore = { editedId = it.id },
                onOpenHealth = { healthId = it },
                onRequestDeleteStore = { deleteId = it.id },
                onRequestLogoutAll = { logoutRequested = true },
            )
        }

        // Credentials must NEVER be displayed in ManageStores UI
        composeTestRule.onNodeWithText("ck_super_secret_do_not_expose").assertDoesNotExist()
        composeTestRule.onNodeWithText("cs_super_secret_do_not_expose").assertDoesNotExist()
        composeTestRule.onNodeWithText("wp_app_password_secret").assertDoesNotExist()

        composeTestRule.onNodeWithTag("store_active_badge_store-a", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("store_card_store-b").performClick()
        assertEquals(storeB.id, selectedId)

        composeTestRule.onNodeWithTag("store_health_button_store-a").performClick()
        assertEquals(storeA.id, healthId)
        composeTestRule.onNodeWithTag("store_edit_button_store-a").performClick()
        assertEquals(storeA.id, editedId)
        composeTestRule.onNodeWithTag("store_delete_button_store-b").performClick()
        assertEquals(storeB.id, deleteId)
        composeTestRule.onNodeWithTag("stores_logout_all_button").performScrollTo().performClick()
        assertTrue(logoutRequested)
    }

    @Test
    fun responsiveMatrix_320FaRtlDarkLargeFontReducedMotion() {
        renderThemed(
            language = AppLanguage.FA,
            darkTheme = true,
            fontScale = 1.5f,
            widthDp = 320.dp,
            heightDp = 1000.dp,
            reducedMotion = true,
        ) {
            ManageStoresContent(
                language = AppLanguage.FA,
                stores = listOf(storeA, storeB),
                activeStoreId = storeA.id,
                onBack = {},
                onSelectStore = {},
                onAddStore = {},
                onEditStore = {},
                onOpenHealth = {},
                onRequestDeleteStore = {},
                onRequestLogoutAll = {},
            )
        }

        composeTestRule.onNodeWithTag("store_card_store-a").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_store_fab").assertIsDisplayed()
    }

    @Test
    fun responsiveMatrix_840SettingsEnLtrLight() {
        renderThemed(
            language = AppLanguage.EN,
            darkTheme = false,
            fontScale = 1f,
            widthDp = 840.dp,
            heightDp = 1200.dp,
        ) {
            SettingsContent(
                settings = UserSettings(language = AppLanguage.EN, notificationsEnabled = true),
                activeStore = storeB,
                canUseBiometrics = true,
                onBack = {},
                onLanguageChange = {},
                onCalendarChange = {},
                onThemeChange = {},
                onConvertIrrToTomanChange = {},
                onLowStockThresholdChange = {},
                onBiometricToggle = {},
                onNotificationsToggle = {},
                onApplyIntervalMinutes = {},
                onCheckNotificationsNow = {},
                onToggleCategory = { _, _ -> },
                onRetentionChange = { _, _ -> },
                onOpenInvoiceSettings = {},
                onOpenStoreHealth = {},
                onClearActiveStoreCache = {},
            )
        }

        composeTestRule.onNodeWithTag("settings_lang_en").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_notifications_switch").assertIsDisplayed()
    }
}
