package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppError
import com.example.core.common.NetworkMonitor
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.network.AuthCheckState
import com.example.core.network.CheckState
import com.example.core.network.ConnectionHealthStatus
import com.example.core.network.DiagnosticReportBuilder
import com.example.core.network.DiagnosticSanitizer
import com.example.core.network.ErrorClassifier
import com.example.core.network.HealthErrorCategory
import com.example.core.network.PermissionCheckState
import com.example.core.network.StoreHealthSnapshot
import com.example.core.network.StoreHealthStore
import com.example.core.network.WooNetworkFactory
import com.example.core.security.StoreCredentialStore
import com.example.data.local.WooDatabase
import com.example.data.repository.WooRepository
import com.example.domain.model.StoreConnection
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConnectionHealthTest {

    private lateinit var context: Context
    private lateinit var db: WooDatabase
    private lateinit var healthStore: StoreHealthStore
    private lateinit var repository: WooRepository

    private val sampleStore = StoreConnection(
        id = "store_alpha",
        name = "Alpha Shop",
        baseUrl = "https://alpha.example.com/",
        consumerKey = "ck_supersecret1234567890",
        consumerSecret = "cs_supersecret0987654321",
        currencyCode = "IRR",
        timezone = "Asia/Tehran",
    )

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, WooDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        healthStore = StoreHealthStore(context).apply { clearAll() }
        repository = WooRepository(
            cacheDao = db.cacheDao(),
            credentialStore = StoreCredentialStore(context),
            networkMonitor = NetworkMonitor(context),
            healthStore = healthStore,
        )
    }

    @After
    fun teardown() {
        healthStore.clearAll()
        db.close()
    }

    @Test
    fun runHealthCheck_healthyReadOnlyProbe_measuresTimeAndNeverClaimsWritePermission() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("""[{"id":1,"name":"Test Product"}]""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("""[{"id":"woocommerce_currency","value":"IRR"}]""")
        )
        server.start()
        try {
            val api = WooNetworkFactory.createWooApiForTesting(
                server.url("/").toString(),
                sampleStore.consumerKey,
                sampleStore.consumerSecret,
            )
            val snap = repository.runHealthCheck(
                store = sampleStore,
                apiOverride = api,
                onlineOverride = true,
            )
            assertEquals(ConnectionHealthStatus.HEALTHY, snap.status)
            assertEquals(true, snap.internetAvailable)
            assertEquals(CheckState.AVAILABLE, snap.apiAvailable)
            assertEquals(AuthCheckState.AUTHENTICATED, snap.authStatus)
            assertEquals(PermissionCheckState.READ_VERIFIED_WRITE_UNTESTED, snap.permissionStatus)
            assertEquals(200, snap.lastHttpCode)
            assertNotNull(snap.responseTimeMs)
            assertTrue(snap.responseTimeMs!! >= 0L)
            assertTrue(snap.lastApiSuccessAt > 0L)

            // Ensure strictly read-only HTTP methods were used
            val req1 = server.takeRequest()
            val req2 = server.takeRequest()
            assertEquals("GET", req1.method)
            assertEquals("GET", req2.method)
            assertTrue(req1.path!!.contains("products"))
            assertTrue(req2.path!!.contains("settings/general"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun runHealthCheck_offline_setsOfflineAndUnknownMetrics() = runTest {
        val snap = repository.runHealthCheck(
            store = sampleStore,
            onlineOverride = false,
        )
        assertEquals(ConnectionHealthStatus.OFFLINE, snap.status)
        assertEquals(false, snap.internetAvailable)
        assertEquals(CheckState.UNKNOWN, snap.apiAvailable)
        assertEquals(AuthCheckState.UNKNOWN, snap.authStatus)
        assertEquals(PermissionCheckState.UNKNOWN, snap.permissionStatus)
        assertNull(snap.responseTimeMs)
        assertEquals(HealthErrorCategory.NO_INTERNET, snap.errorCategory)
    }

    @Test
    fun runHealthCheck_settings403_marksLimitedAndReadRestricted() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("""[]""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .addHeader("Content-Type", "application/json")
                .setBody("""{"code":"woocommerce_rest_cannot_view","message":"Sorry, you cannot list resources."}""")
        )
        server.start()
        try {
            val api = WooNetworkFactory.createWooApiForTesting(server.url("/").toString(), "ck_test", "cs_test")
            val snap = repository.runHealthCheck(sampleStore, apiOverride = api, onlineOverride = true)
            assertEquals(ConnectionHealthStatus.LIMITED, snap.status)
            assertEquals(PermissionCheckState.READ_RESTRICTED, snap.permissionStatus)
            assertEquals(HealthErrorCategory.HTTP_403_FORBIDDEN_OR_FIREWALL, snap.errorCategory)
            assertEquals(403, snap.lastHttpCode)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun errorClassifier_classifiesAllKeyFailureModesConservatively() {
        val cNoNet = ErrorClassifier.classify(AppError.NoInternet())
        assertEquals(ConnectionHealthStatus.OFFLINE, cNoNet.status)
        assertEquals(HealthErrorCategory.NO_INTERNET, cNoNet.category)

        val cDns = ErrorClassifier.classify(AppError.DnsError(), "https://bad.example.com")
        assertEquals(HealthErrorCategory.DNS_FAILURE, cDns.category)

        val cBadUrl = ErrorClassifier.classify(AppError.DnsError(), "invalid-url")
        assertEquals(HealthErrorCategory.INCORRECT_STORE_URL, cBadUrl.category)

        val cTimeout = ErrorClassifier.classify(AppError.Timeout(isRead = true))
        assertEquals(HealthErrorCategory.TIMEOUT, cTimeout.category)

        val cSsl = ErrorClassifier.classify(AppError.SslError())
        assertEquals(HealthErrorCategory.SSL_ERROR, cSsl.category)
        assertTrue(cSsl.hintEn.contains("never disables SSL"))

        val cJson = ErrorClassifier.classify(AppError.InvalidJson())
        assertEquals(HealthErrorCategory.INVALID_JSON, cJson.category)

        val c401 = ErrorClassifier.classify(AppError.Http(code = 401, serverMessage = "Unauthorized"))
        assertEquals(ConnectionHealthStatus.AUTH_REQUIRED, c401.status)
        assertEquals(HealthErrorCategory.HTTP_401_AUTH, c401.category)
        assertEquals(AuthCheckState.FAILED, c401.authState)

        val c403 = ErrorClassifier.classify(AppError.Http(code = 403, serverMessage = "Forbidden"))
        assertEquals(ConnectionHealthStatus.LIMITED, c403.status)
        assertEquals(HealthErrorCategory.HTTP_403_FORBIDDEN_OR_FIREWALL, c403.category)
        assertTrue(c403.hintEn.contains("cannot be determined definitively"))

        val c403Html = ErrorClassifier.classify(AppError.Http(code = 403, serverMessage = "WAF", htmlDetected = true))
        assertEquals(HealthErrorCategory.CDN_OR_FIREWALL, c403Html.category)

        val c200Html = ErrorClassifier.classify(AppError.Http(code = 200, serverMessage = "HTML", htmlDetected = true))
        assertEquals(HealthErrorCategory.UNEXPECTED_HTML, c200Html.category)

        val c404 = ErrorClassifier.classify(AppError.Http(code = 404, serverMessage = "Not found"))
        assertEquals(HealthErrorCategory.HTTP_404_ENDPOINT, c404.category)

        val c429 = ErrorClassifier.classify(AppError.Http(code = 429, serverMessage = "Too many requests"))
        assertEquals(HealthErrorCategory.HTTP_429_RATE_LIMIT, c429.category)

        val c503 = ErrorClassifier.classify(AppError.Http(code = 503, serverMessage = "Service unavailable"))
        assertEquals(HealthErrorCategory.HTTP_5XX_SERVER, c503.category)
    }

    @Test
    fun diagnosticSanitizer_andReportBuilder_stripAllSecretsAndPii() {
        val raw = "Failed calling https://shop.ir/?consumer_key=ck_abc123456789&consumer_secret=cs_xyz987654321 " +
            "Authorization: Basic YWRtaW46c2VjcmV0 Bearer eyJhbGciOiJIUzI1NiJ9.token password=mySecretPassword123 " +
            "customer=buyer@example.com"
        val cleaned = DiagnosticSanitizer.sanitize(raw)
        assertFalse(cleaned.contains("ck_abc123456789"))
        assertFalse(cleaned.contains("cs_xyz987654321"))
        assertFalse(cleaned.contains("YWRtaW46c2VjcmV0"))
        assertFalse(cleaned.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(cleaned.contains("mySecretPassword123"))
        assertFalse(cleaned.contains("buyer@example.com"))

        val snap = StoreHealthSnapshot(
            storeId = "s1",
            status = ConnectionHealthStatus.AUTH_REQUIRED,
            lastHttpCode = 401,
            errorCategory = HealthErrorCategory.HTTP_401_AUTH,
            responseTimeMs = 142L,
            lastSyncSuccessAt = 1700000000000L,
            sanitizedErrorEn = raw,
        )
        val report = DiagnosticReportBuilder.build(
            snapshot = snap,
            storeBaseUrl = "https://shop.example.com/wp-json/wc/v3/?consumer_key=ck_leaked12345",
            appVersion = "1.0.6",
            androidVersion = "Android 15 (API 35)",
            notificationPermissionGranted = true,
            workManagerStatus = "Scheduled",
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
        )
        assertTrue(report.contains("App Version: 1.0.6"))
        assertTrue(report.contains("Android Version: Android 15 (API 35)"))
        assertTrue(report.contains("Store Domain: shop.example.com"))
        assertTrue(report.contains("HTTP Status: 401"))
        assertTrue(report.contains("Response Duration: 142 ms"))
        assertTrue(report.contains("Notification Permission: Granted"))
        assertFalse(report.contains("ck_leaked12345"))
        assertFalse(report.contains("ck_abc123456789"))
        assertFalse(report.contains("cs_xyz987654321"))
        assertFalse(report.contains("buyer@example.com"))
        assertFalse(report.contains("mySecretPassword123"))
    }

    @Test
    fun storeHealthStore_isolatesMultipleStoresIndependently() {
        healthStore.recordSyncSuccess("store_a", timestamp = 1000L)
        healthStore.recordSyncFailure(
            storeId = "store_b",
            error = AppError.Http(code = 500, serverMessage = "Internal Error"),
            baseUrl = "https://b.example.com/",
            timestamp = 2000L,
        )
        val a = healthStore.get("store_a")
        val b = healthStore.get("store_b")

        assertEquals(ConnectionHealthStatus.HEALTHY, a.status)
        assertEquals(1000L, a.lastSyncSuccessAt)
        assertEquals(0L, a.lastSyncFailureAt)

        assertEquals(ConnectionHealthStatus.FAILED, b.status)
        assertEquals(HealthErrorCategory.HTTP_5XX_SERVER, b.errorCategory)
        assertEquals(2000L, b.lastSyncFailureAt)
        assertEquals(0L, b.lastSyncSuccessAt)

        healthStore.delete("store_a")
        assertEquals(ConnectionHealthStatus.NOT_CHECKED, healthStore.get("store_a").status)
        assertEquals(ConnectionHealthStatus.FAILED, healthStore.get("store_b").status)
    }
}
