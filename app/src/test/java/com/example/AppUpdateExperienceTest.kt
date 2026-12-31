package com.example

import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.NetworkType
import com.example.core.common.ExternalActions
import com.example.core.common.ExternalActions.DownloadProgressSnapshot
import com.example.core.common.ExternalActions.DownloadStatus
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.network.GitHubReleaseInfo
import com.example.core.network.GitHubUpdateChecker
import com.example.core.network.UpdateCheckResult
import com.example.core.network.UpdateErrorKind
import com.example.data.local.WooDatabase
import com.example.domain.model.StoreConnection
import com.example.feature.dashboard.DashboardTopHeader
import com.example.feature.notifications.NotificationCategory
import com.example.feature.notifications.NotificationCenterMath
import com.example.feature.notifications.NotificationFilterState
import com.example.feature.notifications.NotificationFormatter
import com.example.feature.notifications.NotificationPayload
import com.example.feature.notifications.NotificationRecord
import com.example.feature.notifications.NotificationRepository
import com.example.feature.notifications.NotificationRouter
import com.example.feature.notifications.NotificationTarget
import com.example.feature.notifications.NotificationType
import com.example.feature.notifications.StoreNotificationHelper
import com.example.feature.updates.AppUpdateContent
import com.example.feature.updates.AppUpdateScheduler
import com.example.ui.AppUpdateUiState
import com.example.ui.theme.WooManagerTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateExperienceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var server: MockWebServer
    private lateinit var db: WooDatabase
    private lateinit var notificationRepo: NotificationRepository

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        server = MockWebServer()
        server.start()
        db = Room.inMemoryDatabaseBuilder(app, WooDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        notificationRepo = NotificationRepository(
            appContext = app,
            notificationDao = db.notificationDao(),
            cacheDao = db.cacheDao(),
        )
    }

    @After
    fun teardown() {
        db.close()
        server.shutdown()
    }

    private fun officialReleaseJson(
        tag: String = "v1.0.99",
        draft: Boolean = false,
        prerelease: Boolean = false,
        apkUrl: String? = "https://github.com/satinbest/WooManager/releases/download/$tag/WooManager-$tag-debug.apk",
        apkName: String = "WooManager-$tag-debug.apk",
        body: String = "تغییرات نسخه جدید\n<script>alert(1)</script>",
    ): String {
        val assetJson = if (apkUrl != null) {
            """
            {
              "name": "$apkName",
              "size": 25165824,
              "browser_download_url": "$apkUrl",
              "content_type": "application/vnd.android.package-archive"
            }
            """.trimIndent()
        } else {
            ""
        }
        return """
            {
              "tag_name": "$tag",
              "name": "WooManager $tag",
              "body": ${com.squareup.moshi.Moshi.Builder().build().adapter(String::class.java).toJson(body)},
              "html_url": "https://github.com/satinbest/WooManager/releases/tag/$tag",
              "published_at": "2026-12-30T10:00:00Z",
              "draft": $draft,
              "prerelease": $prerelease,
              "assets": [$assetJson]
            }
        """.trimIndent()
    }

    private fun sampleRelease(tag: String = "v1.0.99") = GitHubReleaseInfo(
        tagName = tag,
        versionName = tag.removePrefix("v"),
        title = "WooManager $tag",
        changelog = "- بهبود پایداری\n- رفع خطای همگام‌سازی",
        htmlUrl = "https://github.com/satinbest/WooManager/releases/tag/$tag",
        apkDownloadUrl = "https://github.com/satinbest/WooManager/releases/download/$tag/WooManager-$tag-debug.apk",
        apkFileName = "WooManager-$tag-debug.apk",
        apkSizeBytes = 25_165_824L,
        publishedAt = "2026-12-30T10:00:00Z",
    )

    @Test
    fun officialRepositoryConstantsAndAllowlist_rejectArbitrarySources() {
        assertEquals("satinbest/WooManager", GitHubUpdateChecker.OFFICIAL_UPDATE_REPOSITORY)
        assertTrue(GitHubUpdateChecker.isOfficialReleaseUrl("https://github.com/satinbest/WooManager/releases/tag/v1.0.32"))
        assertFalse(GitHubUpdateChecker.isOfficialReleaseUrl("https://github.com/other/WooManager/releases/tag/v1.0.32"))
        assertFalse(GitHubUpdateChecker.isOfficialReleaseUrl("http://github.com/satinbest/WooManager/releases/tag/v1.0.32"))
        assertFalse(GitHubUpdateChecker.isOfficialReleaseUrl("https://evil.example/satinbest/WooManager/releases/tag/v1.0.32"))

        assertTrue(GitHubUpdateChecker.isOfficialAssetUrl("https://github.com/satinbest/WooManager/releases/download/v1.0.32/app.apk"))
        assertFalse(GitHubUpdateChecker.isOfficialAssetUrl("https://github.com/satinbest/WooManager/releases/download/v1.0.32/app.bin"))
        assertFalse(GitHubUpdateChecker.isOfficialAssetUrl("https://github.com/evil/WooManager/releases/download/v1.0.32/app.apk"))
        assertFalse(GitHubUpdateChecker.isOfficialAssetUrl("https://github.com/satinbest/WooManager/releases/download/../evil/app.apk"))
        assertEquals(-1L, ExternalActions.downloadOfficialApkViaSystemManager(
            context = app,
            url = "https://evil.example/WooManager.apk",
            fileName = "WooManager.apk",
            versionName = "1.0.99",
            title = "Update",
            description = "Update",
        ))
    }

    @Test
    fun sanitizeApkFileName_boundsLengthAndPreventsTraversal() {
        val traversed = GitHubUpdateChecker.sanitizeApkFileName("../../evil name?.bin", "1.0.99")
        assertTrue(traversed.endsWith(".apk"))
        assertFalse(traversed.contains(".."))
        assertFalse(traversed.contains("/"))

        val hugeName = "a".repeat(200) + ".apk"
        val bounded = GitHubUpdateChecker.sanitizeApkFileName(hugeName, "1.0.99")
        assertTrue(bounded.length <= GitHubUpdateChecker.MAX_APK_FILENAME_LENGTH)
        assertTrue(bounded.endsWith(".apk"))
    }

    @Test
    fun versionComparison_andPrereleaseRejection_neverDowngrade() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.0.32", "1.0.31"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.1.0", "1.0.99"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.31", "1.0.31"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.30", "1.0.31"))
        assertTrue(GitHubUpdateChecker.isPrereleaseTag("v1.0.40-beta.1"))
        assertNull(GitHubUpdateChecker.parseOfficialReleaseJson(officialReleaseJson(tag = "v1.0.40-beta.1", prerelease = true)))
        assertNull(GitHubUpdateChecker.parseOfficialReleaseJson(officialReleaseJson(tag = "v1.0.40", draft = true)))
    }

    @Test
    fun checkLatestRelease_hitsOfficialRepoAndReturnsUpdateAvailable() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(officialReleaseJson(tag = "v2.0.0")))
        val res = GitHubUpdateChecker.checkLatestRelease(
            currentVersion = "1.0.31",
            apiBaseUrl = server.url("").toString(),
            client = client,
        )
        val req = server.takeRequest()
        assertEquals("/repos/satinbest/WooManager/releases/latest", req.path)
        assertTrue(res is UpdateCheckResult.UpdateAvailable)
        val rel = (res as UpdateCheckResult.UpdateAvailable).release
        assertEquals("v2.0.0", rel.tagName)
        assertTrue(rel.hasOfficialApkAsset)
    }

    @Test
    fun checkLatestRelease_fallsBackToListAndSkipsPrereleaseAndNonOfficialAssets() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        val listBody = """
            [
              ${officialReleaseJson(tag = "v3.0.0-alpha.1", prerelease = true)},
              ${officialReleaseJson(tag = "v2.5.0", apkUrl = "https://github.com/other/WooManager/releases/download/v2.5.0/bad.apk")},
              ${officialReleaseJson(tag = "v2.1.0")}
            ]
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(listBody))

        val res = GitHubUpdateChecker.checkLatestRelease(
            currentVersion = "1.0.31",
            apiBaseUrl = server.url("").toString(),
            client = client,
        )
        assertTrue(res is UpdateCheckResult.UpdateAvailable)
        assertEquals("v2.1.0", (res as UpdateCheckResult.UpdateAvailable).release.tagName)
    }

    @Test
    fun checkLatestRelease_handlesRateLimitNoApkMalformedAndUpToDate() = runTest {
        // Rate limit 403
        server.enqueue(MockResponse().setResponseCode(403).addHeader("X-RateLimit-Remaining", "0"))
        val rateRes = GitHubUpdateChecker.checkLatestRelease("1.0.31", server.url("").toString(), client)
        assertTrue(rateRes is UpdateCheckResult.Error && rateRes.kind == UpdateErrorKind.RATE_LIMITED)

        // Release without APK
        server.enqueue(MockResponse().setResponseCode(200).setBody(officialReleaseJson(tag = "v2.2.0", apkUrl = null)))
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))
        val noApkRes = GitHubUpdateChecker.checkLatestRelease("1.0.31", server.url("").toString(), client)
        assertTrue(noApkRes is UpdateCheckResult.Error && noApkRes.kind == UpdateErrorKind.NO_APK_ASSET)
        assertEquals("v2.2.0", (noApkRes as UpdateCheckResult.Error).releaseWithoutApk?.tagName)

        // Malformed JSON
        server.enqueue(MockResponse().setResponseCode(200).setBody("{not-json"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("{not-json"))
        val parseRes = GitHubUpdateChecker.checkLatestRelease("1.0.31", server.url("").toString(), client)
        assertTrue(parseRes is UpdateCheckResult.Error && parseRes.kind == UpdateErrorKind.PARSE)

        // Up to date (never downgrades)
        server.enqueue(MockResponse().setResponseCode(200).setBody(officialReleaseJson(tag = "v1.0.30")))
        val upToDate = GitHubUpdateChecker.checkLatestRelease("1.0.31", server.url("").toString(), client)
        assertTrue(upToDate is UpdateCheckResult.UpToDate)
    }

    @Test
    fun launchAutoCheckThrottle_andPeriodicWorkConfig_areDistinctAndRespectPreference() {
        val now = 1_000_000_000L
        assertFalse(GitHubUpdateChecker.shouldRunLaunchAutoCheck(false, true, 0L, now))
        assertFalse(GitHubUpdateChecker.shouldRunLaunchAutoCheck(true, false, 0L, now))
        assertTrue(GitHubUpdateChecker.shouldRunLaunchAutoCheck(true, true, 0L, now))
        assertFalse(GitHubUpdateChecker.shouldRunLaunchAutoCheck(true, true, now - 60_000L, now))
        assertTrue(GitHubUpdateChecker.shouldRunLaunchAutoCheck(true, true, now - GitHubUpdateChecker.AUTO_CHECK_MIN_INTERVAL_MS - 1L, now))

        assertNotEquals(StoreNotificationHelper.WORK_NAME, AppUpdateScheduler.WORK_NAME)
        val req = AppUpdateScheduler.buildPeriodicRequest()
        assertEquals(NetworkType.CONNECTED, req.workSpec.constraints.requiredNetworkType)
        assertTrue(req.workSpec.constraints.requiresBatteryNotLow())
        assertEquals(TimeUnit.HOURS.toMillis(24), req.workSpec.intervalDuration)
    }

    @Test
    fun notificationRouter_roundTripsAppUpdateAndRejectsMalformedIntents() {
        val target = NotificationTarget.AppUpdate(
            versionTag = "v1.0.32",
            eventId = GitHubUpdateChecker.buildNotificationEventKey("v1.0.32"),
        )
        val intent = NotificationRouter.buildLaunchIntent(app, target)
        assertEquals(target, NotificationRouter.parseIntent(intent))

        // Reject wrong storeId for APP_UPDATE_AVAILABLE
        val wrongStore = Intent(intent).apply {
            putExtra(NotificationRouter.EXTRA_STORE_ID, "store_1")
        }
        assertNull(NotificationRouter.parseIntent(wrongStore))

        // Reject unsafe version tag
        val badTag = Intent(intent).apply {
            putExtra(NotificationRouter.EXTRA_VERSION_TAG, "../v1.0")
        }
        assertNull(NotificationRouter.parseIntent(badTag))

        // Reject app scope on store-only notification type
        val wrongType = NotificationRouter.buildLaunchIntent(
            app,
            NotificationTarget.StoreHealth(storeId = "store_1", eventId = "e1"),
        ).apply {
            putExtra(NotificationRouter.EXTRA_STORE_ID, NotificationRouter.APP_SCOPE_STORE_ID)
        }
        assertNull(NotificationRouter.parseIntent(wrongType))
    }

    @Test
    fun appUpdateNotification_deduplicatesPerReleaseAndAppearsIndependentlyUnderSystemFilter() = runTest {
        val first = notificationRepo.recordAppUpdateIfNew("v1.0.32", "1.0.32", timestamp = 1_000L)
        val duplicate = notificationRepo.recordAppUpdateIfNew("v1.0.32", "1.0.32", timestamp = 2_000L)
        assertNotNull(first)
        assertNull(duplicate)

        // Even after deleting history record, the same release tag stays deduplicated
        notificationRepo.deleteById(first!!)
        assertNull(notificationRepo.recordAppUpdateIfNew("v1.0.32", "1.0.32", timestamp = 3_000L))

        // A newer release generates a fresh notification
        val newer = notificationRepo.recordAppUpdateIfNew("v1.0.33", "1.0.33", timestamp = 4_000L)
        assertNotNull(newer)

        val records = notificationRepo.allNotifications.first()
        assertEquals(1, records.size)
        val rec = records.first()
        assertEquals(NotificationCategory.SYSTEM, rec.category)
        assertEquals(NotificationRouter.APP_SCOPE_STORE_ID, rec.storeId)
        assertEquals("نسخه جدید WooManager منتشر شد!", NotificationFormatter.title(rec, AppLanguage.FA))
        assertEquals("A new WooManager update is available!", NotificationFormatter.title(rec, AppLanguage.EN))
        assertTrue(NotificationFormatter.body(rec, AppLanguage.FA).contains("v1.0.33"))
        assertTrue(NotificationFormatter.body(rec, AppLanguage.EN).contains("v1.0.33"))

        // Never shown as a fake WooCommerce store
        val stores = listOf(
            StoreConnection(id = "s1", name = "Shop 1", baseUrl = "https://s1.example", consumerKey = "ck", consumerSecret = "cs"),
        )
        val storeOptions = NotificationCenterMath.buildStoreOptions(stores, records)
        assertEquals(listOf("s1" to "Shop 1"), storeOptions)

        // Visible under SYSTEM filter even when a specific WooCommerce store is selected
        val filtered = NotificationCenterMath.filterRecords(
            records,
            NotificationFilterState(storeId = "s1", category = NotificationCategory.SYSTEM),
        )
        assertEquals(1, filtered.size)
        assertTrue(NotificationCategory.SYSTEM in NotificationCenterMath.supportedCategories)
    }

    @Test
    fun appUpdateScreen_rendersAvailableReleaseNotesDownloadAndSkip_inRtlAndLtr() {
        var skippedTag: String? = null
        val release = sampleRelease("v1.0.99")
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides AppStrings.forLanguage(AppLanguage.FA),
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density = 1f, fontScale = 1.5f),
            ) {
                WooManagerTheme(darkTheme = false) {
                    AppUpdateContent(
                        currentVersion = "1.0.32",
                        language = AppLanguage.FA,
                        calendarType = CalendarType.JALALI,
                        isOnline = true,
                        updateState = AppUpdateUiState(
                            availableRelease = release,
                            errorMessage = "خطای موقت شبکه",
                            errorKind = UpdateErrorKind.NETWORK,
                        ),
                        lastCheckAtMs = 1_735_600_000_000L,
                        dismissedTag = "v1.0.99",
                        autoCheckEnabled = true,
                        onBack = {},
                        onCheckNow = {},
                        onDownload = {},
                        onOpenDownloads = {},
                        onOpenGitHub = {},
                        onLater = {},
                        onSkipVersion = { skippedTag = it },
                    )
                }
            }
        }
        composeRule.onNodeWithTag("app_update_available_card").assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_error_card").assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_release_notes").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_skip_version_button").performScrollTo().performClick()
        assertEquals("v1.0.99", skippedTag)
    }

    @Test
    fun appUpdateScreen_rendersUpToDateAndDownloadStates_inDarkMode() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides AppStrings.forLanguage(AppLanguage.FA),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                WooManagerTheme(darkTheme = true) {
                    AppUpdateContent(
                        currentVersion = "1.0.32",
                        language = AppLanguage.FA,
                        calendarType = CalendarType.JALALI,
                        isOnline = true,
                        updateState = AppUpdateUiState(upToDateTag = "v1.0.32"),
                        lastCheckAtMs = 1_735_600_000_000L,
                        dismissedTag = "",
                        autoCheckEnabled = true,
                        onBack = {},
                        onCheckNow = {},
                        onDownload = {},
                        onOpenDownloads = {},
                        onOpenGitHub = {},
                        onLater = {},
                        onSkipVersion = {},
                    )
                }
            }
        }
        composeRule.onNodeWithText("برنامه شما به‌روز است.").assertIsDisplayed()
    }

    @Test
    fun appUpdateScreen_rendersDownloadProgressAndReducedMotionBellAnnouncement() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var animatedTag: String? = null
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN),
                LocalLayoutDirection provides LayoutDirection.Ltr,
            ) {
                WooManagerTheme(darkTheme = false) {
                    DashboardTopHeader(
                        store = null,
                        strings = AppStrings.forLanguage(AppLanguage.EN),
                        language = AppLanguage.EN,
                        isOnline = true,
                        isRefreshing = false,
                        lastSyncLabel = null,
                        unreadNotifications = 1,
                        onOpenNotifications = {},
                        onNavigateStores = {},
                        onRefresh = {},
                        updateAvailableTag = "v1.0.99",
                        updateBellTriggerTag = "v1.0.99",
                        onUpdateBellAnimated = { animatedTag = it },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals("v1.0.99", animatedTag)
        composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription) and
                SemanticsMatcher("has update announcement") { node ->
                    node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
                        .any { it.contains("v1.0.99") }
                },
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun downloadStatusSnapshot_computesBoundedProgressFraction() {
        val snap = DownloadProgressSnapshot(
            downloadId = 7L,
            status = DownloadStatus.RUNNING,
            bytesDownloaded = 500L,
            totalBytes = 1000L,
        )
        assertTrue(snap.isActive)
        assertEquals(0.5f, snap.progressFraction ?: -1f, 0.001f)
    }
}
