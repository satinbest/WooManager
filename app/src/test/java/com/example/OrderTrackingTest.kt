package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppError
import com.example.core.common.AppResult
import com.example.core.common.NetworkMonitor
import com.example.core.network.StoreHealthStore
import com.example.core.network.WooNetworkFactory
import com.example.core.security.AppPreferences
import com.example.core.security.StoreCredentialStore
import com.example.data.local.WooDatabase
import com.example.data.mapper.toDomain
import com.example.data.remote.dto.MetaDataDto
import com.example.data.remote.dto.OrderDto
import com.example.data.repository.WooRepository
import com.example.domain.model.StoreConnection
import com.example.domain.usecase.OrderTrackingHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OrderTrackingTest {

    private lateinit var context: Context
    private lateinit var db: WooDatabase
    private lateinit var healthStore: StoreHealthStore
    private lateinit var repository: WooRepository

    private val sampleStore = StoreConnection(
        id = "store_tracking",
        name = "فروشگاه نمونه",
        baseUrl = "https://shop.example.com/",
        consumerKey = "ck_tracking_test_123",
        consumerSecret = "cs_tracking_test_123",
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
    fun normalizeCode_convertsPersianAndArabicDigitsAndTrims() {
        assertEquals(
            "1234567890",
            OrderTrackingHelper.normalizeCode("  ۱۲۳۴۵۶۷۸۹۰  "),
        )
        assertEquals(
            "9876543210",
            OrderTrackingHelper.normalizeCode("٩٨٧٦٥٤٣٢١٠"),
        )
        assertEquals(
            "IR 1234-56",
            OrderTrackingHelper.normalizeCode("  IR   ۱۲۳۴-۵۶ "),
        )
        assertEquals("", OrderTrackingHelper.normalizeCode("   "))
    }

    @Test
    fun extractTrackingMeta_returnsLatestMatchingKeyAndHandlesNumericValues() {
        val meta = listOf(
            MetaDataDto(id = 1L, key = "other_key", value = "ignored"),
            MetaDataDto(id = 10L, key = OrderTrackingHelper.META_KEY, value = "OLD-111"),
            MetaDataDto(id = 11L, key = OrderTrackingHelper.META_KEY, value = 246810.0),
        )
        val (code, id) = OrderTrackingHelper.extractTrackingMeta(meta)
        assertEquals("246810", code)
        assertEquals(11L, id)

        val (emptyCode, emptyId) = OrderTrackingHelper.extractTrackingMeta(
            listOf(MetaDataDto(id = 5L, key = "complex", value = mapOf("nested" to true)))
        )
        assertEquals("", emptyCode)
        assertNull(emptyId)
    }

    @Test
    fun buildMetaUpdatePayload_includesIdOnlyWhenProvided() {
        @Suppress("UNCHECKED_CAST")
        val createPayload = OrderTrackingHelper.buildMetaUpdatePayload("۱۲۳۴۵")
        val createList = createPayload["meta_data"] as List<Map<String, Any?>>
        assertEquals(1, createList.size)
        assertFalse(createList.first().containsKey("id"))
        assertEquals(OrderTrackingHelper.META_KEY, createList.first()["key"])
        assertEquals("12345", createList.first()["value"])

        @Suppress("UNCHECKED_CAST")
        val updatePayload = OrderTrackingHelper.buildMetaUpdatePayload("67890", existingMetaId = 77L)
        val updateList = updatePayload["meta_data"] as List<Map<String, Any?>>
        assertEquals(77L, updateList.first()["id"])
        assertEquals(OrderTrackingHelper.META_KEY, updateList.first()["key"])
        assertEquals("67890", updateList.first()["value"])
    }

    @Test
    fun renderSmsTemplate_replacesAllPlaceholdersAndFallsBackOnBlankTemplate() {
        val rendered = OrderTrackingHelper.renderSmsTemplate(
            template = "سلام {customer_name}، سفارش {order_number} از {store_name} با کد {tracking_code} ارسال شد.",
            storeName = "فروشگاه گل",
            customerName = "علی رضایی",
            orderNumber = "۱۰۵۲",
            trackingCode = "۵۵۴۴۳۳۲۲۱۱",
        )
        assertEquals(
            "سلام علی رضایی، سفارش 1052 از فروشگاه گل با کد 5544332211 ارسال شد.",
            rendered,
        )

        val fallback = OrderTrackingHelper.renderSmsTemplate(
            template = "   ",
            storeName = "فروشگاه گل",
            customerName = "سارا",
            orderNumber = "42",
            trackingCode = "998877",
        )
        assertTrue(fallback.contains("سارا"))
        assertTrue(fallback.contains("42"))
        assertTrue(fallback.contains("فروشگاه گل"))
        assertTrue(fallback.contains("998877"))
        assertTrue(fallback.contains("tracking.post.ir"))
    }

    @Test
    fun formatCustomerNote_localizesFaAndEn() {
        val fa = OrderTrackingHelper.formatCustomerNote("۱۲۳۴", isFa = true)
        val en = OrderTrackingHelper.formatCustomerNote("۱۲۳۴", isFa = false)
        assertTrue(fa.contains("1234"))
        assertTrue(fa.contains("کد رهگیری پستی"))
        assertTrue(en.contains("1234"))
        assertTrue(en.contains("Postal tracking code"))
    }

    @Test
    fun orderDtoToDomain_handlesMixedPluginMetaDataSafely() {
        val json = """
            {
              "id": 99,
              "number": "99",
              "status": "processing",
              "total": "500000",
              "meta_data": [
                {"id": 1, "key": "_flag", "value": true},
                {"id": 2, "key": "_nested", "value": {"a": 1, "b": "x"}},
                {"id": 3, "key": "_arr", "value": ["p", "q"]},
                {"id": 4, "key": "_woomanager_tracking_code", "value": "TRK-990011"}
              ]
            }
        """.trimIndent()
        val adapter = WooNetworkFactory.moshi.adapter(OrderDto::class.java)
        val order = adapter.fromJson(json)!!.toDomain()
        assertEquals("TRK-990011", order.trackingCode)
        assertEquals(4L, order.trackingMetaId)
    }

    @Test
    fun updateOrderTrackingCode_sendsMetaDataKeyAndCachesUpdatedOrder() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "id": 42,
                      "number": "1042",
                      "status": "completed",
                      "total": "250000",
                      "currency": "IRR",
                      "meta_data": [
                        {"id": 321, "key": "_woomanager_tracking_code", "value": "12345678901234567890"}
                      ]
                    }
                    """.trimIndent()
                )
        )
        server.start()
        try {
            val api = WooNetworkFactory.createWooApiForTesting(
                server.url("/").toString(),
                sampleStore.consumerKey,
                sampleStore.consumerSecret,
            )
            val res = repository.updateOrderTrackingCode(
                store = sampleStore,
                orderId = 42L,
                trackingCode = "۱۲۳۴۵۶۷۸۹۰۱۲۳۴۵۶۷۸۹۰",
                existingMetaId = null,
                apiOverride = api,
                onlineOverride = true,
            )
            assertTrue(res is AppResult.Success)
            val updated = (res as AppResult.Success).data
            assertEquals("12345678901234567890", updated.trackingCode)
            assertEquals(321L, updated.trackingMetaId)

            val req = server.takeRequest()
            assertEquals("PUT", req.method)
            assertEquals("/orders/42", req.requestUrl!!.encodedPath)
            val body = req.body.readUtf8()
            assertTrue(body.contains(""""meta_data""""))
            assertTrue(body.contains(""""key":"_woomanager_tracking_code""""))
            assertTrue(body.contains(""""value":"12345678901234567890""""))

            // Verify Room cache retained the tracking code for offline access
            val cached = repository.getCachedOrder(sampleStore.id, 42L)
            assertEquals("12345678901234567890", cached?.trackingCode)
            assertEquals(321L, cached?.trackingMetaId)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun updateOrderTrackingCode_passesExistingMetaIdWhenUpdating() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "id": 42,
                      "number": "1042",
                      "status": "completed",
                      "total": "250000",
                      "currency": "IRR",
                      "meta_data": [
                        {"id": 321, "key": "_woomanager_tracking_code", "value": "9999999999"}
                      ]
                    }
                    """.trimIndent()
                )
        )
        server.start()
        try {
            val api = WooNetworkFactory.createWooApiForTesting(
                server.url("/").toString(),
                sampleStore.consumerKey,
                sampleStore.consumerSecret,
            )
            val res = repository.updateOrderTrackingCode(
                store = sampleStore,
                orderId = 42L,
                trackingCode = "9999999999",
                existingMetaId = 321L,
                apiOverride = api,
                onlineOverride = true,
            )
            assertTrue(res is AppResult.Success)
            val body = server.takeRequest().body.readUtf8()
            assertTrue(body.contains(""""id":321"""))
            assertTrue(body.contains(""""key":"_woomanager_tracking_code""""))
            assertTrue(body.contains(""""value":"9999999999""""))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun updateOrderTrackingCode_blockedWhenOffline() = runTest {
        val res = repository.updateOrderTrackingCode(
            store = sampleStore,
            orderId = 42L,
            trackingCode = "12345",
            onlineOverride = false,
        )
        assertTrue(res is AppResult.Error)
        assertTrue((res as AppResult.Error).error is AppError.OfflineBlocked)
    }

    @Test
    fun trackingSmsTemplate_persistsInAppPreferencesAndFallsBackToDefault() = runTest {
        val prefs = AppPreferences(context)
        val defaultVal = prefs.settingsFlow.first().trackingSmsTemplate
        assertEquals(OrderTrackingHelper.DEFAULT_SMS_TEMPLATE_FA, defaultVal)

        val custom = "سفارش {order_number} ارسال شد. کد: {tracking_code}"
        prefs.setTrackingSmsTemplate(custom)
        assertEquals(custom, prefs.settingsFlow.first().trackingSmsTemplate)

        prefs.setTrackingSmsTemplate("   ")
        assertEquals(
            OrderTrackingHelper.DEFAULT_SMS_TEMPLATE_FA,
            prefs.settingsFlow.first().trackingSmsTemplate,
        )
    }
}
