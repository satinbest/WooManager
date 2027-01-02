package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppError
import com.example.core.common.AppResult
import com.example.core.common.NetworkMonitor
import com.example.core.localization.AppLanguage
import com.example.core.network.MAX_INLINE_RETRY_AFTER_MS
import com.example.core.network.WooNetworkFactory
import com.example.core.network.extractWcErrorMessage
import com.example.core.network.parseRetryAfterSeconds
import com.example.core.network.safeGetCall
import com.example.core.network.safeWriteCall
import com.example.core.security.SecretCrypto
import com.example.core.security.StoreCredentialStore
import com.example.data.local.CachedCustomerEntity
import com.example.data.local.CachedOrderEntity
import com.example.data.local.CachedProductEntity
import com.example.data.local.WooDatabase
import com.example.data.repository.WooRepository
import com.example.domain.model.Address
import com.example.domain.model.ApiPermission
import com.example.domain.model.Order
import com.example.domain.model.StockUpdateItem
import com.example.domain.model.StoreConnection
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.math.BigDecimal
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineResilienceAndRecoveryTest {

    private lateinit var context: Context
    private lateinit var db: WooDatabase
    private lateinit var mockServer: MockWebServer

    private val fakeCrypto = object : SecretCrypto {
        override fun encrypt(plainText: String): String =
            Base64.getEncoder().encodeToString(plainText.toByteArray(Charsets.UTF_8))

        override fun decrypt(cipherText: String): String =
            String(Base64.getDecoder().decode(cipherText), Charsets.UTF_8)
    }

    private fun testStore(id: String = "store_1", baseUrl: String = "https://shop.example.com") =
        StoreConnection(
            id = id,
            name = "Test Store $id",
            baseUrl = baseUrl,
            consumerKey = "ck_test_${id}_123456",
            consumerSecret = "cs_test_${id}_654321",
            permission = ApiPermission.READ_WRITE,
        )

    private fun testOrder(id: Long, number: String = id.toString(), status: String = "processing") =
        Order(
            id = id,
            number = number,
            status = status,
            currency = "IRR",
            dateCreated = "2026-12-01T10:00:00",
            dateModified = "2026-12-01T10:00:00",
            total = BigDecimal("100000"),
            subtotal = BigDecimal("100000"),
            discountTotal = BigDecimal.ZERO,
            shippingTotal = BigDecimal.ZERO,
            totalTax = BigDecimal.ZERO,
            totalRefunded = BigDecimal.ZERO,
            paymentMethod = "bacs",
            paymentMethodTitle = "Card",
            shippingMethodTitle = "Post",
            customerNote = "",
            customerId = 1L,
            billing = Address(),
            shipping = Address(),
            lineItems = emptyList(),
            refunds = emptyList(),
            trackingCode = "",
        )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("woomanager_encrypted_stores", Context.MODE_PRIVATE)
            .edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, WooDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        mockServer = MockWebServer()
        mockServer.start()
        WooNetworkFactory.clearApiCache()
    }

    @After
    fun tearDown() {
        WooNetworkFactory.clearApiCache()
        mockServer.shutdown()
        db.close()
    }

    @Test
    fun extractWcErrorMessage_redactsSecretsTokensAndEmails() {
        val raw = """
            {
              "code": "woocommerce_rest_error",
              "message": "Auth failed for admin@example.com with ck_abcdef123456 cs_987654fedcba Bearer eyJhbGciOiJIUzI1NiJ9.token consumer_key=ck_raw999999"
            }
        """.trimIndent()
        val sanitized = extractWcErrorMessage(raw)
        assertNotNull(sanitized)
        assertFalse(sanitized!!.contains("admin@example.com"))
        assertFalse(sanitized.contains("ck_abcdef123456"))
        assertFalse(sanitized.contains("cs_987654fedcba"))
        assertFalse(sanitized.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(sanitized.contains("ck_raw999999"))
        assertTrue(sanitized.contains("[REDACTED"))
    }

    @Test
    fun extractWcErrorMessage_decodesUnicodeJsonAndEscapedQuotes() {
        val raw = """{"message":"\u0633\u0641\u0627\u0631\u0634 \"123\" \u067e\u06cc\u062f\u0627 \u0646\u0634\u062f"}"""
        val msg = extractWcErrorMessage(raw)
        assertEquals("""سفارش "123" پیدا نشد""", msg)
    }

    @Test
    fun parseRetryAfterSeconds_handlesValidBlankInvalidAndBounds() {
        assertNull(parseRetryAfterSeconds(null))
        assertNull(parseRetryAfterSeconds(""))
        assertNull(parseRetryAfterSeconds("0"))
        assertNull(parseRetryAfterSeconds("-5"))
        assertNull(parseRetryAfterSeconds("Wed, 21 Oct 2026 07:28:00 GMT"))
        assertEquals(2L, parseRetryAfterSeconds("2"))
        assertEquals(30L, parseRetryAfterSeconds(" 30 "))
        assertEquals(3600L, parseRetryAfterSeconds("99999"))
    }

    @Test
    fun safeGetCall_respectsShortRetryAfterAndSkipsImmediateRetryWhenLong() = runTest {
        val delaysShort = mutableListOf<Long>()
        var shortCalls = 0
        val shortRes = safeGetCall(
            maxRetries = 1,
            delayFn = { delaysShort += it },
        ) {
            shortCalls++
            if (shortCalls == 1) {
                val headers = okhttp3.Headers.headersOf("Retry-After", "1")
                Response.error<String>(
                    429,
                    """{"message":"Too many requests"}""".toResponseBody("application/json".toMediaType()),
                ).let {
                    Response.error(it.errorBody()!!, okhttp3.Response.Builder()
                        .code(429)
                        .message("Too Many Requests")
                        .protocol(okhttp3.Protocol.HTTP_1_1)
                        .request(okhttp3.Request.Builder().url("https://shop.example.com/").build())
                        .headers(headers)
                        .build())
                }
            } else {
                Response.success("ok")
            }
        }
        assertTrue(shortRes is AppResult.Success)
        assertEquals(2, shortCalls)
        assertEquals(listOf(1_000L), delaysShort)

        val delaysLong = mutableListOf<Long>()
        var longCalls = 0
        val longRes = safeGetCall(
            maxRetries = 2,
            delayFn = { delaysLong += it },
        ) {
            longCalls++
            val headers = okhttp3.Headers.headersOf("Retry-After", "30")
            val body = """{"message":"Rate limited"}""".toResponseBody("application/json".toMediaType())
            Response.error<String>(body, okhttp3.Response.Builder()
                .code(429)
                .message("Too Many Requests")
                .protocol(okhttp3.Protocol.HTTP_1_1)
                .request(okhttp3.Request.Builder().url("https://shop.example.com/").build())
                .headers(headers)
                .build())
        }
        assertTrue(longRes is AppResult.Error)
        assertEquals(1, longCalls)
        assertTrue(delaysLong.isEmpty())
        val httpErr = (longRes as AppResult.Error).error as AppError.Http
        assertEquals(30L, httpErr.retryAfterSeconds)
        assertTrue(httpErr.hint(AppLanguage.EN).contains("30"))
        assertTrue(httpErr.hint(AppLanguage.FA).contains("۳۰"))
        assertTrue(MAX_INLINE_RETRY_AFTER_MS == 2_000L)
    }

    @Test
    fun safeGetCall_retriesTransient503WithBackoffAndRecovers() = runTest {
        val delays = mutableListOf<Long>()
        var calls = 0
        val res = safeGetCall(maxRetries = 1, delayFn = { delays += it }) {
            calls++
            if (calls == 1) {
                Response.error<String>(503, """{"message":"Busy"}""".toResponseBody("application/json".toMediaType()))
            } else {
                Response.success("recovered")
            }
        }
        assertTrue(res is AppResult.Success)
        assertEquals("recovered", (res as AppResult.Success).data)
        assertEquals(2, calls)
        assertEquals(listOf(650L), delays)
    }

    @Test
    fun safeWriteCall_neverRetriesHttp500Or503Or429() = runTest {
        for (code in listOf(429, 500, 503)) {
            var calls = 0
            val res = safeWriteCall {
                calls++
                Response.error<String>(code, """{"message":"fail"}""".toResponseBody("application/json".toMediaType()))
            }
            assertTrue(res is AppResult.Error)
            assertEquals("safeWriteCall must never retry HTTP $code", 1, calls)
        }
    }

    @Test
    fun batchUpdateOrderStatus_emptyUpdateArrayMarksItemsAsUnconfirmedFailure() = runTest {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("""{"update":[]}""")
        )
        val credStore = StoreCredentialStore(context, fakeCrypto)
        val repo = WooRepository(db.cacheDao(), credStore, NetworkMonitor(context))
        val api = WooNetworkFactory.createWooApiForTesting(mockServer.url("/").toString(), "ck_test", "cs_test")

        val res = repo.batchUpdateOrderStatus(
            store = testStore(),
            orders = listOf(testOrder(101, "101"), testOrder(102, "102")),
            newStatus = "completed",
            language = AppLanguage.EN,
            apiOverride = api,
            onlineOverride = true,
        )
        assertTrue(res is AppResult.Success)
        val data = (res as AppResult.Success).data
        assertTrue("Empty server confirmation must NOT claim success", data.succeededOrderIds.isEmpty())
        assertEquals(2, data.failures.size)
        assertTrue(data.failures.all { it.reason.contains("No update confirmation") })
    }

    @Test
    fun batchUpdateOrderStatus_sanitizesServerErrorAndSeparatesPartialFailures() = runTest {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "update": [
                        {"id": 101, "number": "101", "status": "completed", "total": "100000"},
                        {"id": 102, "error": {"code": "wc_err", "message": "Forbidden for cs_secret999999 owner@shop.com", "data": {"status": 403}}}
                      ]
                    }
                    """.trimIndent()
                )
        )
        val credStore = StoreCredentialStore(context, fakeCrypto)
        val repo = WooRepository(db.cacheDao(), credStore, NetworkMonitor(context))
        val api = WooNetworkFactory.createWooApiForTesting(mockServer.url("/").toString(), "ck_test", "cs_test")

        val res = repo.batchUpdateOrderStatus(
            store = testStore(),
            orders = listOf(testOrder(101, "101"), testOrder(102, "102")),
            newStatus = "completed",
            language = AppLanguage.EN,
            apiOverride = api,
            onlineOverride = true,
        )
        assertTrue(res is AppResult.Success)
        val data = (res as AppResult.Success).data
        assertEquals(setOf(101L), data.succeededOrderIds)
        assertEquals(1, data.failures.size)
        val reason = data.failures.single().reason
        assertFalse(reason.contains("cs_secret999999"))
        assertFalse(reason.contains("owner@shop.com"))
        assertTrue(reason.contains("[REDACTED"))
    }

    @Test
    fun batchUpdateStock_emptyUpdateArrayMarksItemsAsUnconfirmedFailure() = runTest {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("""{}""")
        )
        val credStore = StoreCredentialStore(context, fakeCrypto)
        val repo = WooRepository(db.cacheDao(), credStore, NetworkMonitor(context))
        val api = WooNetworkFactory.createWooApiForTesting(mockServer.url("/").toString(), "ck_test", "cs_test")

        val res = repo.batchUpdateStock(
            store = testStore(),
            items = listOf(
                StockUpdateItem(productId = 10, label = "Item A", stockQuantity = 5, stockStatus = "instock"),
                StockUpdateItem(productId = 11, label = "Item B", stockQuantity = 0, stockStatus = "outofstock"),
            ),
            language = AppLanguage.FA,
            apiOverride = api,
            onlineOverride = true,
        )
        assertTrue(res is AppResult.Success)
        val data = (res as AppResult.Success).data
        assertTrue("Missing server confirmation must NOT claim success", data.succeededKeys.isEmpty())
        assertEquals(2, data.failures.size)
        assertTrue(data.failures.all { it.reason.contains("تأییدیه‌ای") })
    }

    @Test
    fun batchUpdateStock_sanitizesServerErrorAndSeparatesPartialFailures() = runTest {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "update": [
                        {"id": 10, "stock_quantity": 5},
                        {"id": 11, "error": {"message": "Bad key ck_leak123456 user@domain.ir", "data": {"status": 403}}}
                      ]
                    }
                    """.trimIndent()
                )
        )
        val credStore = StoreCredentialStore(context, fakeCrypto)
        val repo = WooRepository(db.cacheDao(), credStore, NetworkMonitor(context))
        val api = WooNetworkFactory.createWooApiForTesting(mockServer.url("/").toString(), "ck_test", "cs_test")

        val res = repo.batchUpdateStock(
            store = testStore(),
            items = listOf(
                StockUpdateItem(productId = 10, label = "Item A", stockQuantity = 5, stockStatus = "instock"),
                StockUpdateItem(productId = 11, label = "Item B", stockQuantity = 0, stockStatus = "outofstock"),
            ),
            language = AppLanguage.EN,
            apiOverride = api,
            onlineOverride = true,
        )
        assertTrue(res is AppResult.Success)
        val data = (res as AppResult.Success).data
        assertEquals(1, data.succeededKeys.size)
        assertEquals(1, data.failures.size)
        assertFalse(data.failures.single().reason.contains("ck_leak123456"))
        assertFalse(data.failures.single().reason.contains("user@domain.ir"))
    }

    @Test
    fun batchUpdates_blockOfflineWithoutCallingServer() = runTest {
        val credStore = StoreCredentialStore(context, fakeCrypto)
        val repo = WooRepository(db.cacheDao(), credStore, NetworkMonitor(context))
        val api = WooNetworkFactory.createWooApiForTesting(mockServer.url("/").toString(), "ck_test", "cs_test")

        val orderRes = repo.batchUpdateOrderStatus(
            store = testStore(),
            orders = listOf(testOrder(1)),
            newStatus = "completed",
            apiOverride = api,
            onlineOverride = false,
        )
        val stockRes = repo.batchUpdateStock(
            store = testStore(),
            items = listOf(StockUpdateItem(productId = 10, label = "A", stockQuantity = 2, stockStatus = "instock")),
            apiOverride = api,
            onlineOverride = false,
        )
        assertTrue((orderRes as AppResult.Error).error is AppError.OfflineBlocked)
        assertTrue((stockRes as AppResult.Error).error is AppError.OfflineBlocked)
        assertEquals(0, mockServer.requestCount)
    }

    @Test
    fun evictStore_removesOnlyTargetStoreClients() {
        val storeA = testStore("store_a", "https://a.example.com")
        val storeB = testStore("store_b", "https://b.example.com")
        val apiA1 = WooNetworkFactory.createWooApi(storeA)
        val apiB1 = WooNetworkFactory.createWooApi(storeB)

        WooNetworkFactory.evictStore("store_a")

        val apiA2 = WooNetworkFactory.createWooApi(storeA)
        val apiB2 = WooNetworkFactory.createWooApi(storeB)
        assertNotSame("Evicted store must rebuild client", apiA1, apiA2)
        assertSame("Other active store client must remain pooled", apiB1, apiB2)
    }

    @Test
    fun storeCredentialStore_refusesToOverwriteCorruptJsonOnSubsequentWrites() {
        val prefs = context.getSharedPreferences("woomanager_encrypted_stores", Context.MODE_PRIVATE)
        val corruptRaw = "{corrupt-not-valid-json"
        prefs.edit().putString("encrypted_store_records_v1", corruptRaw).commit()

        val credStore = StoreCredentialStore(context, fakeCrypto)
        assertTrue(credStore.getAll().isEmpty())

        assertFalse(credStore.save(testStore("new_store")))
        assertEquals(corruptRaw, prefs.getString("encrypted_store_records_v1", null))

        credStore.updateLastSync("new_store", 123456L)
        assertEquals(corruptRaw, prefs.getString("encrypted_store_records_v1", null))

        credStore.updateFaviconUrl("new_store", "https://shop.example.com/favicon.ico")
        assertEquals(corruptRaw, prefs.getString("encrypted_store_records_v1", null))

        assertFalse(credStore.delete("new_store"))
        assertEquals(corruptRaw, prefs.getString("encrypted_store_records_v1", null))

        // Explicit clearAll is still allowed to reset unreadable storage.
        credStore.clearAll()
        assertNull(prefs.getString("encrypted_store_records_v1", null))
        assertTrue(credStore.save(testStore("recovered_store")))
        assertEquals(1, credStore.getAll().size)
    }

    @Test
    fun wooCacheDao_singleEntityDeletesRemoveOnlyTargetedRowForStore() = runTest {
        val dao = db.cacheDao()
        dao.upsertOrders(
            listOf(
                CachedOrderEntity("s1", 10L, "10", "processing", "2026-12-01", "100", "Alice", "{}", 1L),
                CachedOrderEntity("s1", 20L, "20", "completed", "2026-12-01", "200", "Bob", "{}", 1L),
                CachedOrderEntity("s2", 10L, "10", "processing", "2026-12-01", "300", "Carol", "{}", 1L),
            )
        )
        dao.deleteOrderById("s1", 10L)
        assertEquals(listOf(20L), dao.getOrders("s1").map { it.orderId })
        assertEquals(listOf(10L), dao.getOrders("s2").map { it.orderId })

        dao.upsertProducts(
            listOf(
                CachedProductEntity("s1", 100L, "A", "skuA", "publish", "instock", 5, "{}", 1L),
                CachedProductEntity("s1", 101L, "B", "skuB", "publish", "instock", 3, "{}", 1L),
                CachedProductEntity("s2", 100L, "C", "skuC", "publish", "instock", 1, "{}", 1L),
            )
        )
        dao.deleteProductById("s1", 100L)
        assertEquals(listOf(101L), dao.getProducts("s1").map { it.productId })
        assertEquals(listOf(100L), dao.getProducts("s2").map { it.productId })

        dao.upsertCustomers(
            listOf(
                CachedCustomerEntity("s1", 50L, "Alice", "a@x.com", "{}", 1L),
                CachedCustomerEntity("s1", 51L, "Bob", "b@x.com", "{}", 1L),
                CachedCustomerEntity("s2", 50L, "Carol", "c@x.com", "{}", 1L),
            )
        )
        dao.deleteCustomerById("s1", 50L)
        assertEquals(listOf(51L), dao.getCustomers("s1").map { it.customerId })
        assertEquals(listOf(50L), dao.getCustomers("s2").map { it.customerId })
    }
}
