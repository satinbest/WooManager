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
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
import com.example.core.common.UrlValidator
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.core.network.AuthCheckState
import com.example.core.network.CheckState
import com.example.core.network.ConnectionHealthStatus
import com.example.core.network.DiagnosticReportBuilder
import com.example.core.network.HealthErrorCategory
import com.example.core.network.PermissionCheckState
import com.example.core.network.StoreHealthSnapshot
import com.example.domain.model.ApiPermission
import com.example.domain.model.StoreConnection
import com.example.feature.authentication.StoreConnectContent
import com.example.feature.authentication.StoreConnectMath
import com.example.feature.settings.HealthTone
import com.example.feature.settings.StoreHealthContent
import com.example.feature.settings.StoreHealthViewMath
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class StoreConnectAndHealthRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val storeA = StoreConnection(
        id = "store-a",
        name = "Alpha Shop",
        baseUrl = "https://alpha.example.com",
        consumerKey = "ck_alpha_secret_123456",
        consumerSecret = "cs_alpha_secret_123456",
        wpUsername = "admin_a",
        wpAppPassword = "wp_pass_alpha_secret",
        permission = ApiPermission.READ_WRITE,
    )

    private val storeB = StoreConnection(
        id = "store-b",
        name = "Beta Shop Very Long Subdomain Store Name",
        baseUrl = "https://very-long-commerce-subdomain.beta-example.com:8443/shop",
        consumerKey = "ck_beta_secret_654321",
        consumerSecret = "cs_beta_secret_654321",
        wpUsername = "",
        wpAppPassword = "",
        permission = ApiPermission.READ_ONLY,
    )

    private fun renderHarness(
        language: AppLanguage = AppLanguage.EN,
        darkTheme: Boolean = false,
        widthDp: Dp = 412.dp,
        fontScale: Float = 1f,
        reducedMotion: Boolean = false,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            if (reducedMotion) 0f else 1f,
        )
        val layoutDirection = if (language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr
        val strings = AppStrings.forLanguage(language)
        val calendarType = if (language == AppLanguage.FA) CalendarType.JALALI else CalendarType.GREGORIAN
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDirection,
                LocalAppStrings provides strings,
                LocalCalendarType provides calendarType,
                LocalDensity provides Density(density = 1f, fontScale = fontScale),
            ) {
                WooManagerTheme(darkTheme = darkTheme) {
                    Box(modifier = Modifier.width(widthDp).height(900.dp)) {
                        content()
                    }
                }
            }
        }
    }

    // ---------------- Pure Unit Tests ----------------

    @Test
    fun storeConnectMath_validatesRequiredFieldsWhitespaceAndUrlSemantics() {
        val emptyHints = StoreConnectMath.inspect("", "", "", "", showRequiredErrors = true)
        assertTrue(emptyHints.storeNameMissing)
        assertTrue(emptyHints.isConsumerKeyBlank)
        assertTrue(emptyHints.isConsumerSecretBlank)
        assertFalse(emptyHints.urlValidation!!.isValid)

        assertTrue(StoreConnectMath.hasOuterWhitespace(" ck_123456"))
        assertTrue(StoreConnectMath.hasOuterWhitespace("cs_123456 "))
        assertFalse(StoreConnectMath.hasOuterWhitespace("ck_123456"))

        assertTrue(UrlValidator.normalizeStoreUrl("https://shop.example.com/sub").isValid)
        assertTrue(UrlValidator.normalizeStoreUrl("https://shop.example.com:8443/wc/").isValid)
        assertFalse(UrlValidator.normalizeStoreUrl("http://shop.example.com").isValid)
        assertFalse(UrlValidator.normalizeStoreUrl("https://localhost/shop").isValid)
        assertFalse(UrlValidator.normalizeStoreUrl("not a url").isValid)
    }

    @Test
    fun storeHealthViewMath_neverMarksUnknownOrFailedAsPositive() {
        assertEquals(HealthTone.POSITIVE, StoreHealthViewMath.resolveStatusTone(ConnectionHealthStatus.HEALTHY))
        assertEquals(HealthTone.WARNING, StoreHealthViewMath.resolveStatusTone(ConnectionHealthStatus.LIMITED))
        assertEquals(HealthTone.ERROR, StoreHealthViewMath.resolveStatusTone(ConnectionHealthStatus.AUTH_REQUIRED))
        assertEquals(HealthTone.ERROR, StoreHealthViewMath.resolveStatusTone(ConnectionHealthStatus.FAILED))
        assertEquals(HealthTone.WARNING, StoreHealthViewMath.resolveStatusTone(ConnectionHealthStatus.OFFLINE))
        assertEquals(HealthTone.NEUTRAL, StoreHealthViewMath.resolveStatusTone(ConnectionHealthStatus.NOT_CHECKED))

        assertNotEquals(HealthTone.POSITIVE, StoreHealthViewMath.resolveApiTone(CheckState.UNKNOWN))
        assertNotEquals(HealthTone.POSITIVE, StoreHealthViewMath.resolveApiTone(CheckState.UNAVAILABLE))
        assertNotEquals(HealthTone.POSITIVE, StoreHealthViewMath.resolveAuthTone(AuthCheckState.UNKNOWN))
        assertNotEquals(HealthTone.POSITIVE, StoreHealthViewMath.resolveAuthTone(AuthCheckState.FAILED))
        assertNotEquals(HealthTone.POSITIVE, StoreHealthViewMath.resolvePermissionTone(PermissionCheckState.UNKNOWN))
        assertNotEquals(HealthTone.POSITIVE, StoreHealthViewMath.resolveSyncSuccessTone(0L))
        assertEquals(HealthTone.POSITIVE, StoreHealthViewMath.resolveSyncSuccessTone(1_700_000_000_000L))
        assertEquals(HealthTone.NEUTRAL, StoreHealthViewMath.resolveNotificationPermissionTone(null))
        assertEquals(HealthTone.WARNING, StoreHealthViewMath.resolveNotificationPermissionTone(false))
        assertEquals(HealthTone.POSITIVE, StoreHealthViewMath.resolveNotificationPermissionTone(true))
    }

    @Test
    fun storeHealthViewMath_isolatesSnapshotsStrictlyByStoreId() {
        val snapA = StoreHealthSnapshot(
            storeId = "store-a",
            status = ConnectionHealthStatus.HEALTHY,
            checkedAt = 1000L,
        )
        // Deliberately mis-keyed snapshot must NOT leak to store-b
        val map = mapOf(
            "store-a" to snapA,
            "store-b" to snapA,
        )
        val resolvedA = StoreHealthViewMath.resolveSnapshotForStore("store-a", map)
        val resolvedB = StoreHealthViewMath.resolveSnapshotForStore("store-b", map)
        assertEquals(ConnectionHealthStatus.HEALTHY, resolvedA.status)
        assertEquals("store-b", resolvedB.storeId)
        assertEquals(ConnectionHealthStatus.NOT_CHECKED, resolvedB.status)

        assertEquals("HTTP 403", StoreHealthViewMath.formatHttpBadge(403, isFa = false))
        assertEquals("HTTP ۴۰۳", StoreHealthViewMath.formatHttpBadge(403, isFa = true))
        assertNull(StoreHealthViewMath.formatHttpBadge(null, isFa = false))
        assertNull(StoreHealthViewMath.formatHttpBadge(999, isFa = false))
    }

    @Test
    fun diagnosticReport_stripsAllCredentialsAndPii() {
        val snapshot = StoreHealthSnapshot(
            storeId = storeA.id,
            status = ConnectionHealthStatus.AUTH_REQUIRED,
            errorCategory = HealthErrorCategory.HTTP_401_AUTH,
            lastHttpCode = 401,
            sanitizedErrorEn = "Failed with ck_alpha_secret_123456 and cs_alpha_secret_123456 for user@example.com",
        )
        val report = DiagnosticReportBuilder.build(
            snapshot = snapshot,
            storeBaseUrl = "${storeA.baseUrl}?consumer_key=ck_alpha_secret_123456&consumer_secret=cs_alpha_secret_123456",
            appVersion = "1.0.29 (30)",
            androidVersion = "Android 15 (API 35)",
            notificationPermissionGranted = true,
            workManagerStatus = "Scheduled",
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
        )
        assertFalse(report.contains("ck_alpha_secret_123456"))
        assertFalse(report.contains("cs_alpha_secret_123456"))
        assertFalse(report.contains("wp_pass_alpha_secret"))
        assertFalse(report.contains("user@example.com"))
    }

    // ---------------- StoreConnectScreen Compose Tests ----------------

    @Test
    fun storeConnect_resetsSecretVisibilityAndOptionalWpWhenSwitchingStore() {
        var currentEditing by mutableStateOf<StoreConnection?>(storeA)

        renderHarness(language = AppLanguage.EN, widthDp = 412.dp, reducedMotion = true) {
            StoreConnectContent(
                editingStore = currentEditing,
                language = AppLanguage.EN,
                isConnecting = false,
                errorText = null,
                errorHint = "",
                onToggleLanguage = {},
                onClearError = {},
                onConnect = { _, _, _, _, _, _ -> },
            )
        }

        // Edit Store A: secret starts hidden, WP section expanded because storeA has WP credentials
        composeTestRule.onNode(hasContentDescription("Show API secret")).assertExists()
        composeTestRule.onNodeWithTag("wp_username_input").assertExists()

        // Unmask secret & open guide dialog on Store A
        composeTestRule.onNodeWithTag("toggle_secret_visibility_button").performScrollTo().performClick()
        composeTestRule.onNode(hasContentDescription("Hide API secret")).assertExists()
        composeTestRule.onNodeWithTag("api_guide_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("api_guide_dismiss_button").assertIsDisplayed()

        // Switch to Edit(Store B) -> must reset showSecret=false, collapse WP, dismiss guide dialog
        composeTestRule.runOnIdle { currentEditing = storeB }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("api_guide_dismiss_button").assertDoesNotExist()
        composeTestRule.onNode(hasContentDescription("Show API secret")).assertExists()
        composeTestRule.onNodeWithTag("wp_username_input").assertDoesNotExist()

        // Switch to New Store (null) -> still hidden & collapsed
        composeTestRule.runOnIdle { currentEditing = null }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasContentDescription("Show API secret")).assertExists()
        composeTestRule.onNodeWithTag("wp_username_input").assertDoesNotExist()
    }

    @Test
    fun storeConnect_disablesSubmitWhileConnectingAndPreservesInputOnError() {
        var isConnecting by mutableStateOf(false)
        var errorText by mutableStateOf<String?>(null)
        var toggleLangCount = 0

        renderHarness(language = AppLanguage.EN, widthDp = 412.dp, reducedMotion = true) {
            StoreConnectContent(
                editingStore = null,
                language = AppLanguage.EN,
                isConnecting = isConnecting,
                errorText = errorText,
                errorHint = "Check HTTPS certificate and REST API key permissions.",
                onToggleLanguage = { toggleLangCount++ },
                onClearError = { errorText = null },
                onConnect = { _, _, _, _, _, _ -> },
            )
        }

        composeTestRule.onNodeWithTag("store_name_input").performScrollTo().performTextInput("My Shop")
        composeTestRule.onNodeWithTag("consumer_key_input").performScrollTo().performTextInput(" ck_trimmed_test ")
        composeTestRule.onNodeWithTag("auth_whitespace_warning").performScrollTo().assertIsDisplayed()

        composeTestRule.runOnIdle { errorText = "Authentication failed (HTTP 401)" }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_error_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("My Shop").assertExists()

        composeTestRule.runOnIdle { isConnecting = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("connect_store_button").performScrollTo().assertIsNotEnabled()

        composeTestRule.onNodeWithTag("auth_language_toggle").performScrollTo().performClick()
        assertEquals(1, toggleLangCount)
    }

    @Test
    fun storeConnect_responsiveMatrix_320dpFaRtlDarkLargeFont() {
        renderHarness(
            language = AppLanguage.FA,
            darkTheme = true,
            widthDp = 320.dp,
            fontScale = 1.5f,
            reducedMotion = true,
        ) {
            StoreConnectContent(
                editingStore = storeB,
                language = AppLanguage.FA,
                isConnecting = false,
                errorText = "خطا در برقراری ارتباط با فروشگاه دارای دامنه بسیار طولانی",
                errorHint = "لطفاً اتصال اینترنت و کلیدهای API را بررسی کنید.",
                onToggleLanguage = {},
                onClearError = {},
                onConnect = { _, _, _, _, _, _ -> },
                onCancel = {},
            )
        }

        composeTestRule.onNodeWithTag("store_url_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_error_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("connect_store_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("api_guide_button").performScrollTo().assertIsDisplayed()
    }

    // ---------------- StoreHealthScreen Compose Tests ----------------

    @Test
    fun storeHealth_rendersStatusesCheckingDisabledAndCopyReport() {
        var isChecking by mutableStateOf(false)
        var copyCount = 0
        var snapshot by mutableStateOf(
            StoreHealthSnapshot(
                storeId = storeA.id,
                status = ConnectionHealthStatus.LIMITED,
                apiAvailable = CheckState.LIMITED,
                authStatus = AuthCheckState.AUTHENTICATED,
                permissionStatus = PermissionCheckState.ACCESS_DENIED_OR_FIREWALL,
                errorCategory = HealthErrorCategory.HTTP_403_FORBIDDEN_OR_FIREWALL,
                lastHttpCode = 403,
                responseTimeMs = 245L,
                sanitizedErrorEn = "Possible firewall or permission restriction.",
                hintEn = "Verify WAF rules allow WooCommerce REST API requests.",
                checkedAt = 1_700_000_000_000L,
            )
        )

        renderHarness(language = AppLanguage.EN, widthDp = 640.dp, reducedMotion = true) {
            StoreHealthContent(
                targetStore = storeA,
                snapshot = snapshot,
                isOnline = true,
                isChecking = isChecking,
                notifPermissionGranted = true,
                bgSyncStatus = "Scheduled",
                calendarType = CalendarType.GREGORIAN,
                language = AppLanguage.EN,
                onBack = {},
                onTestConnection = { isChecking = true },
                onCopyReport = { copyCount++ },
            )
        }

        composeTestRule.onNodeWithTag("health_overall_status_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Limited functionality").assertIsDisplayed()
        composeTestRule.onNodeWithText("HTTP 403").assertIsDisplayed()
        composeTestRule.onNodeWithTag("health_copy_report_button").performClick()
        assertEquals(1, copyCount)

        composeTestRule.onNodeWithTag("health_test_connection_button").performClick()
        composeTestRule.onNodeWithTag("health_test_connection_button").assertIsNotEnabled()

        // NOT_CHECKED never labels as Healthy
        composeTestRule.runOnIdle {
            isChecking = false
            snapshot = StoreHealthSnapshot(storeId = storeA.id, status = ConnectionHealthStatus.NOT_CHECKED)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Not checked").assertIsDisplayed()
        composeTestRule.onNodeWithText("Healthy").assertDoesNotExist()
    }

    @Test
    fun storeHealth_missingStoreShowsEmptyState_on840dp() {
        renderHarness(language = AppLanguage.EN, widthDp = 840.dp, reducedMotion = true) {
            StoreHealthContent(
                targetStore = null,
                snapshot = StoreHealthSnapshot(storeId = ""),
                isOnline = false,
                isChecking = false,
                notifPermissionGranted = null,
                bgSyncStatus = "Unknown",
                calendarType = CalendarType.GREGORIAN,
                language = AppLanguage.EN,
                onBack = {},
                onTestConnection = {},
                onCopyReport = {},
            )
        }

        composeTestRule.onNodeWithTag("health_missing_store_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("Store not found").assertIsDisplayed()
    }

    @Test
    fun storeHealth_responsiveMatrix_320dpFaRtlDarkLargeFont() {
        renderHarness(
            language = AppLanguage.FA,
            darkTheme = true,
            widthDp = 320.dp,
            fontScale = 1.5f,
            reducedMotion = true,
        ) {
            StoreHealthContent(
                targetStore = storeB,
                snapshot = StoreHealthSnapshot(
                    storeId = storeB.id,
                    status = ConnectionHealthStatus.OFFLINE,
                    errorCategory = HealthErrorCategory.NO_INTERNET,
                    sanitizedErrorFa = "دسترسی به اینترنت در دسترس نیست.",
                    hintFa = "اتصال شبکه دستگاه را بررسی کنید.",
                ),
                isOnline = false,
                isChecking = false,
                notifPermissionGranted = false,
                bgSyncStatus = "غیرفعال",
                calendarType = CalendarType.JALALI,
                language = AppLanguage.FA,
                onBack = {},
                onTestConnection = {},
                onCopyReport = {},
            )
        }

        composeTestRule.onNodeWithTag("health_list").performScrollToNode(hasTestTag("health_api_details"))
        composeTestRule.onNodeWithTag("health_list").performScrollToNode(hasTestTag("health_sync_notifications"))
    }
}
