package com.example

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.SignatureLaunchConfig
import com.example.core.designsystem.SignatureLaunchScreen
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.LocalAppStrings
import com.example.feature.notifications.NotificationRouter
import com.example.feature.notifications.NotificationTarget
import com.example.feature.notifications.NotificationType
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SignatureLaunchTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val app: Application
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun manifestAndThemes_configureNativeStartingThemeWithoutSeparateSplashActivity() {
        val pm = app.packageManager
        val pkgInfo = pm.getPackageInfo(app.packageName, PackageManager.GET_ACTIVITIES)
        val activities = pkgInfo.activities.orEmpty()
        val appActivities = activities.filter { it.name.startsWith("com.example.") }
        assertEquals(1, appActivities.size)
        val mainActivity = appActivities.single()
        assertEquals(MainActivity::class.java.name, mainActivity.name)

        // Ensure MainActivity uses Theme.WooManager.Starting (postSplashScreenTheme switches back to Theme.MyApplication)
        val startingThemeId = app.resources.getIdentifier("Theme.WooManager.Starting", "style", app.packageName)
        assertTrue("Theme.WooManager.Starting must exist", startingThemeId != 0)
        assertEquals(startingThemeId, mainActivity.themeResource)

        val appThemeId = app.resources.getIdentifier("Theme.MyApplication", "style", app.packageName)
        assertTrue("Theme.MyApplication must exist", appThemeId != 0)
        assertNotEquals(startingThemeId, appThemeId)
        assertEquals(appThemeId, app.applicationInfo.theme)

        val splashBgLight = app.resources.getColor(R.color.woo_splash_bg_light, null)
        val splashBgDark = app.resources.getColor(R.color.woo_splash_bg_dark, null)
        assertNotEquals("Light and dark splash backgrounds must differ to prevent flash", splashBgLight, splashBgDark)
        assertNotEquals(0, app.resources.getIdentifier("ic_splash_logo", "drawable", app.packageName))
    }

    @Test
    fun gateStateRouting_preservesLoadingLockFirstRunAndMainTransitions() {
        // Loading takes highest priority (never shows protected data)
        assertEquals(
            SignatureLaunchConfig.GATE_LOADING,
            SignatureLaunchConfig.resolveGateState(
                isSettingsLoaded = false,
                biometricLockEnabled = true,
                isUnlocked = true,
                hasStores = true,
            ),
        )
        // Biometric lock blocks access to connected stores when locked
        assertEquals(
            SignatureLaunchConfig.GATE_LOCKED,
            SignatureLaunchConfig.resolveGateState(
                isSettingsLoaded = true,
                biometricLockEnabled = true,
                isUnlocked = false,
                hasStores = true,
            ),
        )
        // First-run user with zero stores goes to connect even if biometric toggle exists
        assertEquals(
            SignatureLaunchConfig.GATE_CONNECT,
            SignatureLaunchConfig.resolveGateState(
                isSettingsLoaded = true,
                biometricLockEnabled = true,
                isUnlocked = false,
                hasStores = false,
            ),
        )
        // Authenticated/unlocked user with stores enters main shell immediately (no repeated launch screen)
        assertEquals(
            SignatureLaunchConfig.GATE_MAIN,
            SignatureLaunchConfig.resolveGateState(
                isSettingsLoaded = true,
                biometricLockEnabled = true,
                isUnlocked = true,
                hasStores = true,
            ),
        )
        // Activity recreation / warm start with loaded settings never re-enters GATE_LOADING
        assertEquals(
            SignatureLaunchConfig.GATE_MAIN,
            SignatureLaunchConfig.resolveGateState(
                isSettingsLoaded = true,
                biometricLockEnabled = false,
                isUnlocked = true,
                hasStores = true,
            ),
        )
    }

    @Test
    fun versionFooter_formatsDynamicallyFromVersionName() {
        assertEquals(
            "WooManager · v${BuildConfig.VERSION_NAME}",
            SignatureLaunchConfig.formatVersionFooter("WooManager", BuildConfig.VERSION_NAME),
        )
        assertEquals(
            "WooManager · v2.3.4",
            SignatureLaunchConfig.formatVersionFooter("WooManager", "v2.3.4"),
        )
        assertTrue(SignatureLaunchConfig.formatVersionFooter().contains(BuildConfig.VERSION_NAME))
    }

    @Test
    fun signatureLaunchScreen_rendersPersianRtlLightModeWithDynamicVersion() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides AppStrings.forLanguage(AppLanguage.FA),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                WooManagerTheme(darkTheme = false) {
                    SignatureLaunchScreen(
                        isDarkTheme = false,
                        isPersian = true,
                        versionName = BuildConfig.VERSION_NAME,
                        reducedMotionOverride = true,
                    )
                }
            }
        }
        composeRule.onNodeWithTag("signature_launch_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("signature_launch_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("signature_launch_title").assertIsDisplayed()
        composeRule.onNodeWithText(SignatureLaunchConfig.SUBTITLE_FA).assertIsDisplayed()
        composeRule.onNodeWithTag("signature_launch_accent").assertIsDisplayed()
        composeRule.onNodeWithTag("signature_launch_version_footer").assertIsDisplayed()
        composeRule.onNodeWithText("WooManager · v${BuildConfig.VERSION_NAME}").assertIsDisplayed()
    }

    @Test
    fun signatureLaunchScreen_rendersEnglishLtrDarkModeWithLargeFontScale() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN),
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalDensity provides Density(density = 1f, fontScale = 1.5f),
            ) {
                WooManagerTheme(darkTheme = true) {
                    SignatureLaunchScreen(
                        isDarkTheme = true,
                        isPersian = false,
                        versionName = "9.8.7",
                        reducedMotionOverride = true,
                    )
                }
            }
        }
        composeRule.onNodeWithTag("signature_launch_screen").assertIsDisplayed()
        composeRule.onNodeWithText(SignatureLaunchConfig.SUBTITLE_EN).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("WooManager · v9.8.7").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(SignatureLaunchConfig.BRAND_SIGNATURE).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun reducedMotion_disablesEntranceChoreographyAndShowsImmediately() {
        assertFalse(SignatureLaunchConfig.shouldPlayEntranceAnimation(reducedMotion = true))
        assertTrue(SignatureLaunchConfig.shouldPlayEntranceAnimation(reducedMotion = false))

        val previousScale = Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        try {
            Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
            composeRule.setContent {
                WooManagerTheme(darkTheme = true) {
                    SignatureLaunchScreen(
                        isDarkTheme = true,
                        isPersian = true,
                    )
                }
            }
            composeRule.onNodeWithTag("signature_launch_logo").assertIsDisplayed()
            composeRule.onNodeWithTag("signature_launch_version_footer").assertIsDisplayed()
        } finally {
            Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp-land")
    fun signatureLaunchScreen_remainsAccessibleOnCompactLandscapePhone() {
        composeRule.setContent {
            WooManagerTheme(darkTheme = false) {
                SignatureLaunchScreen(
                    isDarkTheme = false,
                    isPersian = false,
                    versionName = BuildConfig.VERSION_NAME,
                    reducedMotionOverride = true,
                )
            }
        }
        composeRule.onNodeWithTag("signature_launch_logo").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("signature_launch_version_footer").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun notificationDeepLinks_arePreservedThroughStartupRouting() {
        val updateTarget = NotificationTarget.AppUpdate(
            versionTag = "v1.0.99",
            eventId = "app_update_available:v1.0.99",
        )
        val launchIntent: Intent = NotificationRouter.buildLaunchIntent(app, updateTarget)
        val parsed = NotificationRouter.parseIntent(launchIntent)
        assertNotNull(parsed)
        assertEquals(updateTarget, parsed)

        val orderTarget = NotificationTarget.OrderDetail(
            type = NotificationType.NEW_ORDER,
            storeId = "store_1",
            orderId = 555L,
            eventId = "order_new:555",
        )
        val orderIntent = NotificationRouter.buildLaunchIntent(app, orderTarget)
        assertEquals(orderTarget, NotificationRouter.parseIntent(orderIntent))
    }
}
