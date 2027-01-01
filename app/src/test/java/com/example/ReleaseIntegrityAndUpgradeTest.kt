package com.example

import android.app.Application
import android.app.DownloadManager
import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.ExternalActions
import com.example.core.common.ExternalActions.DownloadProgressSnapshot
import com.example.core.common.ExternalActions.DownloadStatus
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.ThemeMode
import com.example.core.network.GitHubReleaseInfo
import com.example.core.network.GitHubUpdateChecker
import com.example.core.network.ReleaseIntegrity
import com.example.core.network.UpdateCheckResult
import com.example.core.network.UpdateErrorKind
import com.example.core.security.AppPreferences
import com.example.data.local.WooDatabase
import com.example.feature.updates.AppUpdateContent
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseIntegrityAndUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var server: MockWebServer

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private val sampleSha256Plain = "A1B2C3D4E5F60718293A4B5C6D7E8F90A1B2C3D4E5F60718293A4B5C6D7E8F90"
    private val sampleSha256Colons = sampleSha256Plain.chunked(2).joinToString(":").lowercase()
    private val wrongSha256Plain = "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF"

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        server = MockWebServer()
        server.start()
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun appMetadata_matchesExpectedIdentityAndStrictSemver() {
        assertEquals(ReleaseIntegrity.EXPECTED_APPLICATION_ID, BuildConfig.APPLICATION_ID)
        assertTrue(ReleaseIntegrity.isValidReleaseVersion(BuildConfig.VERSION_NAME))
        assertTrue(ReleaseIntegrity.doesTagMatchVersion("v${BuildConfig.VERSION_NAME}", BuildConfig.VERSION_NAME))
        assertTrue(BuildConfig.VERSION_CODE >= 36)
    }

    @Test
    fun fingerprintValidation_normalizesAndFailsClosedOnMismatchOrInvalid() {
        assertEquals(sampleSha256Plain, ReleaseIntegrity.normalizeCertFingerprint(sampleSha256Colons))
        assertEquals(sampleSha256Plain, ReleaseIntegrity.normalizeCertFingerprint("  $sampleSha256Plain \n"))
        assertNull(ReleaseIntegrity.normalizeCertFingerprint(null))
        assertNull(ReleaseIntegrity.normalizeCertFingerprint(""))
        assertNull(ReleaseIntegrity.normalizeCertFingerprint("ABCD"))
        assertNull(ReleaseIntegrity.normalizeCertFingerprint("Z".repeat(64)))

        assertTrue(ReleaseIntegrity.matchesExpectedCertFingerprint(sampleSha256Colons, sampleSha256Plain))
        assertFalse(ReleaseIntegrity.matchesExpectedCertFingerprint(wrongSha256Plain, sampleSha256Plain))
        assertFalse(ReleaseIntegrity.matchesExpectedCertFingerprint("", sampleSha256Plain))
        assertFalse(ReleaseIntegrity.matchesExpectedCertFingerprint(sampleSha256Plain, ""))
        assertFalse(ReleaseIntegrity.matchesExpectedCertFingerprint("invalid", "invalid"))
    }

    @Test
    fun tagVersionAndDowngradeChecks_rejectMismatchesAndOlderCodes() {
        assertTrue(ReleaseIntegrity.doesTagMatchVersion("v1.0.35", "1.0.35"))
        assertTrue(ReleaseIntegrity.doesTagMatchVersion("1.0.35", "1.0.35"))
        assertFalse(ReleaseIntegrity.doesTagMatchVersion("v1.0.34", "1.0.35"))
        assertFalse(ReleaseIntegrity.doesTagMatchVersion("v1.0.35-beta.1", "1.0.35"))
        assertFalse(ReleaseIntegrity.doesTagMatchVersion("v1.0.35", "1.0.35-beta.1"))
        assertFalse(ReleaseIntegrity.doesTagMatchVersion("release-1.0.35", "1.0.35"))

        assertTrue(ReleaseIntegrity.isVersionCodeUpgrade(candidateVersionCode = 36, previousVersionCode = 35))
        assertFalse(ReleaseIntegrity.isVersionCodeUpgrade(candidateVersionCode = 35, previousVersionCode = 35))
        assertFalse(ReleaseIntegrity.isVersionCodeUpgrade(candidateVersionCode = 34, previousVersionCode = 35))
        assertFalse(ReleaseIntegrity.isVersionCodeUpgrade(candidateVersionCode = 0, previousVersionCode = 0))
    }

    @Test
    fun assetUrlTagMatching_andZeroByteAssetRejection_preventCrossTagMismatch() {
        assertTrue(
            ReleaseIntegrity.isAssetUrlMatchingTag(
                "https://github.com/satinbest/WooManager/releases/download/v1.0.35/WooManager-v1.0.35-debug.apk",
                "v1.0.35",
            )
        )
        assertFalse(
            ReleaseIntegrity.isAssetUrlMatchingTag(
                "https://github.com/satinbest/WooManager/releases/download/v1.0.34/WooManager-v1.0.35-debug.apk",
                "v1.0.35",
            )
        )
        assertFalse(
            ReleaseIntegrity.isAssetUrlMatchingTag(
                "https://github.com/satinbest/WooManager/releases/download/v1.0.35/sub/WooManager.apk",
                "v1.0.35",
            )
        )
        assertFalse(
            ReleaseIntegrity.isAssetUrlMatchingTag(
                "https://github.com/other/WooManager/releases/download/v1.0.35/WooManager.apk",
                "v1.0.35",
            )
        )

        val mismatchedJson = """
            {
              "tag_name": "v2.0.0",
              "name": "WooManager v2.0.0",
              "body": "notes",
              "html_url": "https://github.com/satinbest/WooManager/releases/tag/v2.0.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "WooManager-v2.0.0-debug.apk",
                  "size": 1000000,
                  "browser_download_url": "https://github.com/satinbest/WooManager/releases/download/v1.0.0/WooManager-v2.0.0-debug.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedMismatch = GitHubUpdateChecker.parseOfficialReleaseJson(mismatchedJson)
        assertNotNull(parsedMismatch)
        assertFalse(parsedMismatch!!.hasOfficialApkAsset)

        val zeroByteJson = """
            {
              "tag_name": "v2.0.0",
              "name": "WooManager v2.0.0",
              "body": "notes",
              "html_url": "https://github.com/satinbest/WooManager/releases/tag/v2.0.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "WooManager-v2.0.0-debug.apk",
                  "size": 0,
                  "browser_download_url": "https://github.com/satinbest/WooManager/releases/download/v2.0.0/WooManager-v2.0.0-debug.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedZero = GitHubUpdateChecker.parseOfficialReleaseJson(zeroByteJson)
        assertNotNull(parsedZero)
        assertFalse(parsedZero!!.hasOfficialApkAsset)
    }

    @Test
    fun rateLimitClassification_isConsistentAcrossEndpoints() = runTest {
        // 403 with remaining=50 is NOT rate-limited (should fall through to HTTP error)
        assertFalse(ReleaseIntegrity.isRateLimitResponse(403, "50", null))
        assertTrue(ReleaseIntegrity.isRateLimitResponse(403, "0", null))
        assertTrue(ReleaseIntegrity.isRateLimitResponse(403, "50", "60"))
        assertTrue(ReleaseIntegrity.isRateLimitResponse(429, null, null))

        // On /releases/latest: 403 with X-RateLimit-Remaining: 50 -> fallback -> 500 -> HTTP error (NOT RATE_LIMITED)
        server.enqueue(MockResponse().setResponseCode(403).addHeader("X-RateLimit-Remaining", "50"))
        server.enqueue(MockResponse().setResponseCode(500))
        val httpRes = GitHubUpdateChecker.checkLatestRelease("1.0.34", server.url("").toString(), client)
        assertTrue(httpRes is UpdateCheckResult.Error && httpRes.kind == UpdateErrorKind.HTTP)

        // On /releases/latest: 403 with Retry-After -> RATE_LIMITED immediately
        server.enqueue(MockResponse().setResponseCode(403).addHeader("Retry-After", "30"))
        val retryAfterRes = GitHubUpdateChecker.checkLatestRelease("1.0.34", server.url("").toString(), client)
        assertTrue(retryAfterRes is UpdateCheckResult.Error && retryAfterRes.kind == UpdateErrorKind.RATE_LIMITED)

        // On /releases list fallback: 403 with Retry-After -> RATE_LIMITED
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(403).addHeader("Retry-After", "60"))
        val fallbackRateRes = GitHubUpdateChecker.checkLatestRelease("1.0.34", server.url("").toString(), client)
        assertTrue(fallbackRateRes is UpdateCheckResult.Error && fallbackRateRes.kind == UpdateErrorKind.RATE_LIMITED)
    }

    @Test
    fun downloadSnapshotResolution_flagsPartialZeroByteAndMissingUriAsIntegrityFailure() {
        val complete = ExternalActions.resolveDownloadSnapshot(
            downloadId = 10L,
            rawStatus = DownloadManager.STATUS_SUCCESSFUL,
            bytesDownloaded = 25_000L,
            totalBytes = 25_000L,
            reason = 0,
            localUri = "content://downloads/my_downloads/10",
            hasLocalUriColumn = true,
        )
        assertEquals(DownloadStatus.SUCCESSFUL, complete.status)
        assertFalse(complete.integrityError)

        val partial = ExternalActions.resolveDownloadSnapshot(
            downloadId = 11L,
            rawStatus = DownloadManager.STATUS_SUCCESSFUL,
            bytesDownloaded = 12_500L,
            totalBytes = 25_000L,
            reason = 0,
            localUri = "content://downloads/my_downloads/11",
            hasLocalUriColumn = true,
        )
        assertEquals(DownloadStatus.FAILED, partial.status)
        assertTrue(partial.integrityError)

        val zeroBytes = ExternalActions.resolveDownloadSnapshot(
            downloadId = 12L,
            rawStatus = DownloadManager.STATUS_SUCCESSFUL,
            bytesDownloaded = 0L,
            totalBytes = 0L,
            reason = 0,
            localUri = "content://downloads/my_downloads/12",
            hasLocalUriColumn = true,
        )
        assertEquals(DownloadStatus.FAILED, zeroBytes.status)
        assertTrue(zeroBytes.integrityError)

        val missingUri = ExternalActions.resolveDownloadSnapshot(
            downloadId = 13L,
            rawStatus = DownloadManager.STATUS_SUCCESSFUL,
            bytesDownloaded = 25_000L,
            totalBytes = 25_000L,
            reason = 0,
            localUri = null,
            hasLocalUriColumn = true,
        )
        assertEquals(DownloadStatus.FAILED, missingUri.status)
        assertTrue(missingUri.integrityError)

        val networkFail = ExternalActions.resolveDownloadSnapshot(
            downloadId = 14L,
            rawStatus = DownloadManager.STATUS_FAILED,
            bytesDownloaded = 5_000L,
            totalBytes = 25_000L,
            reason = DownloadManager.ERROR_HTTP_DATA_ERROR,
        )
        assertEquals(DownloadStatus.FAILED, networkFail.status)
        assertFalse(networkFail.integrityError)
        assertEquals(DownloadManager.ERROR_HTTP_DATA_ERROR, networkFail.reason)
    }

    @Test
    fun legacyDownloadHelper_refusesNonOfficialUrls() {
        assertFalse(
            ExternalActions.downloadApkViaSystemManager(
                context = app,
                url = "https://evil.example/app.apk",
                fileName = "app.apk",
                title = "Evil",
                description = "Should be blocked",
            )
        )
        assertFalse(
            ExternalActions.downloadApkViaSystemManager(
                context = app,
                url = "http://github.com/satinbest/WooManager/releases/download/v1.0.35/app.apk",
                fileName = "app.apk",
                title = "Insecure HTTP",
                description = "Should be blocked",
            )
        )
    }

    @Test
    fun changelogExtraction_matchesExactVersionAndRejectsEmptyOrMissing() {
        val sample = """
            # Changelog

            ## 1.0.35 (2027-01-01)
            - نکته اول
            - نکته دوم

            ## 1.0.34 (2026-12-31)
            - قدیمی

            ## 1.0.33 (2026-12-31)
        """.trimIndent()

        val found = ReleaseIntegrity.extractChangelogSection(sample, "1.0.35")
        assertNotNull(found)
        assertTrue(found!!.contains("نکته اول"))
        assertFalse(found.contains("قدیمی"))
        assertNull(ReleaseIntegrity.extractChangelogSection(sample, "1.0.33"))
        assertNull(ReleaseIntegrity.extractChangelogSection(sample, "9.9.9"))
    }

    @Test
    fun roomMigration1To2_preservesAllExistingUserDataWithoutDestructiveFallback() = runTest {
        val dbName = "migration_test_${System.nanoTime()}.db"
        val dbFile = app.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create authentic v1 schema and seed all user/cache tables.
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(app)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `cached_orders` (
                                `storeId` TEXT NOT NULL,
                                `orderId` INTEGER NOT NULL,
                                `number` TEXT NOT NULL,
                                `status` TEXT NOT NULL,
                                `dateCreated` TEXT NOT NULL,
                                `total` TEXT NOT NULL,
                                `customerName` TEXT NOT NULL,
                                `jsonPayload` TEXT NOT NULL,
                                `cachedAt` INTEGER NOT NULL,
                                PRIMARY KEY(`storeId`, `orderId`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `cached_products` (
                                `storeId` TEXT NOT NULL,
                                `productId` INTEGER NOT NULL,
                                `name` TEXT NOT NULL,
                                `sku` TEXT NOT NULL,
                                `status` TEXT NOT NULL,
                                `stockStatus` TEXT NOT NULL,
                                `stockQuantity` INTEGER,
                                `jsonPayload` TEXT NOT NULL,
                                `cachedAt` INTEGER NOT NULL,
                                PRIMARY KEY(`storeId`, `productId`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `cached_customers` (
                                `storeId` TEXT NOT NULL,
                                `customerId` INTEGER NOT NULL,
                                `displayName` TEXT NOT NULL,
                                `email` TEXT NOT NULL,
                                `jsonPayload` TEXT NOT NULL,
                                `cachedAt` INTEGER NOT NULL,
                                PRIMARY KEY(`storeId`, `customerId`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `cached_reports` (
                                `storeId` TEXT NOT NULL,
                                `reportKey` TEXT NOT NULL,
                                `jsonPayload` TEXT NOT NULL,
                                `cachedAt` INTEGER NOT NULL,
                                PRIMARY KEY(`storeId`, `reportKey`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `notified_events` (
                                `storeId` TEXT NOT NULL,
                                `eventKey` TEXT NOT NULL,
                                `notifiedAt` INTEGER NOT NULL,
                                PRIMARY KEY(`storeId`, `eventKey`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("INSERT INTO cached_orders VALUES ('s1', 101, '1001', 'completed', '2026-12-01', '500000', 'Sara', '{}', 1000)")
                        db.execSQL("INSERT INTO cached_products VALUES ('s1', 201, 'Coffee', 'SKU-1', 'publish', 'instock', 12, '{}', 1000)")
                        db.execSQL("INSERT INTO cached_customers VALUES ('s1', 301, 'Ali Rezaei', 'ali@example.com', '{}', 1000)")
                        db.execSQL("INSERT INTO cached_reports VALUES ('s1', 'week', '{\"total\":1}', 1000)")
                        db.execSQL("INSERT INTO notified_events VALUES ('__app__', 'app_update_available:v1.0.34', 1000)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        // Reopen with Room v2 and explicit MIGRATION_1_2 (NO fallbackToDestructiveMigration!)
        val migratedDb = Room.databaseBuilder(app, WooDatabase::class.java, dbName)
            .addMigrations(WooDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val cacheDao = migratedDb.cacheDao()
            assertEquals("1001", cacheDao.getOrders("s1").single().number)
            assertEquals("Coffee", cacheDao.getProducts("s1").single().name)
            assertEquals("Ali Rezaei", cacheDao.getCustomers("s1").single().displayName)
            assertNotNull(cacheDao.getReport("s1", "week"))
            assertEquals(1, cacheDao.hasNotified("__app__", "app_update_available:v1.0.34"))

            // Verify notifications table & index exist by checking raw sqlite_master
            val rawCheck = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            rawCheck.use { sql ->
                sql.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='notifications'", null).use { c ->
                    assertTrue("notifications table must exist after MIGRATION_1_2", c.moveToFirst())
                }
                sql.rawQuery("SELECT name FROM sqlite_master WHERE type='index' AND name='index_notified_events_notifiedAt'", null).use { c ->
                    assertTrue("index_notified_events_notifiedAt must exist after MIGRATION_1_2", c.moveToFirst())
                }
            }
        } finally {
            migratedDb.close()
            File(dbFile.absolutePath).delete()
            File("${dbFile.absolutePath}-wal").delete()
            File("${dbFile.absolutePath}-shm").delete()
        }
    }

    @Test
    fun appPreferences_preservesSettingsAcrossReinstantiation() = runTest {
        val prefs1 = AppPreferences(app)
        prefs1.setLanguage(AppLanguage.EN)
        prefs1.setCalendarType(CalendarType.GREGORIAN)
        prefs1.setThemeMode(ThemeMode.DARK)
        prefs1.setBiometricLockEnabled(true)
        prefs1.setActiveStoreId("store_persist_1")
        prefs1.setDismissedUpdateTag("v1.0.34")
        prefs1.setLastUpdateDownload(42L, "v1.0.35")

        // Simulate reading after app upgrade with a fresh AppPreferences instance
        val prefs2 = AppPreferences(app)
        val loaded = prefs2.settingsFlow.first()
        assertEquals(AppLanguage.EN, loaded.language)
        assertEquals(CalendarType.GREGORIAN, loaded.calendarType)
        assertEquals(ThemeMode.DARK, loaded.themeMode)
        assertTrue(loaded.biometricLockEnabled)
        assertEquals("store_persist_1", loaded.activeStoreId)
        assertEquals("v1.0.34", loaded.dismissedUpdateTag)
        assertEquals(42L, loaded.lastUpdateDownloadId)
        assertEquals("v1.0.35", loaded.lastUpdateDownloadTag)
    }

    @Test
    fun appUpdateScreen_displaysIntegrityErrorAndHidesOpenDownloadsAction() {
        val release = GitHubReleaseInfo(
            tagName = "v1.0.99",
            versionName = "1.0.99",
            title = "WooManager v1.0.99",
            changelog = "Release notes",
            htmlUrl = "https://github.com/satinbest/WooManager/releases/tag/v1.0.99",
            apkDownloadUrl = "https://github.com/satinbest/WooManager/releases/download/v1.0.99/WooManager-v1.0.99-debug.apk",
            apkFileName = "WooManager-v1.0.99-debug.apk",
            apkSizeBytes = 25_000_000L,
            publishedAt = "2027-01-01T00:00:00Z",
        )
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN),
                LocalLayoutDirection provides LayoutDirection.Ltr,
            ) {
                WooManagerTheme(darkTheme = false) {
                    AppUpdateContent(
                        currentVersion = "1.0.35",
                        language = AppLanguage.EN,
                        calendarType = CalendarType.GREGORIAN,
                        isOnline = true,
                        updateState = AppUpdateUiState(
                            availableRelease = release,
                            downloadProgress = DownloadProgressSnapshot(
                                downloadId = 9L,
                                status = DownloadStatus.FAILED,
                                bytesDownloaded = 1000L,
                                totalBytes = 25_000_000L,
                                integrityError = true,
                            ),
                        ),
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
        composeRule.onNodeWithTag("app_update_download_status").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Downloaded APK is incomplete or invalid. Please retry.").assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_open_downloads_button").assertDoesNotExist()
    }
}
