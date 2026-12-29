package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppError
import com.example.core.common.AppResult
import com.example.core.common.InvoiceDisplayOptions
import com.example.core.common.InvoicePdfGenerator
import com.example.core.common.InvoiceSellerProfile
import com.example.core.common.NetworkMonitor
import com.example.core.common.ShippingLabelPdfGenerator
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.network.StoreHealthStore
import com.example.core.network.WooNetworkFactory
import com.example.core.security.StoreCredentialStore
import com.example.data.local.WooDatabase
import com.example.data.repository.WooRepository
import com.example.domain.model.Address
import com.example.domain.model.Order
import com.example.domain.model.OrderLineItem
import com.example.domain.model.StoreConnection
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OrdersBulkAndPdfTest {

    private lateinit var context: Context
    private lateinit var db: WooDatabase
    private lateinit var healthStore: StoreHealthStore
    private lateinit var repository: WooRepository

    private val sampleStore = StoreConnection(
        id = "store_bulk_test",
        name = "فروشگاه تستی",
        baseUrl = "https://shop.example.com/",
        consumerKey = "ck_bulk_123",
        consumerSecret = "cs_bulk_123",
        currencyCode = "IRR",
        timezone = "Asia/Tehran",
    )

    private val sellerProfile = InvoiceSellerProfile(
        name = "فروشگاه پوشاک مهر",
        phone = "02188001122",
        address = "تهران، خیابان ولیعصر، پلاک ۱۲۳",
        postalCode = "1415566778",
        taxId = "1234567890",
        footerNote = "با تشکر از خرید شما",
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

    private fun makeOrder(
        id: Long,
        number: String = id.toString(),
        status: String = "processing",
        paymentMethod: String = "zarinpal",
        paymentMethodTitle: String = "پرداخت آنلاین",
        trackingCode: String = "",
        shipping: Address = Address(
            firstName = "علی",
            lastName = "رضایی",
            address1 = "بلوار کشاورز، پلاک ۴۵",
            city = "تهران",
            state = "THR",
            postcode = "1416612345",
            country = "IR",
            phone = "09121234567",
        ),
    ): Order = Order(
        id = id,
        number = number,
        status = status,
        currency = "IRR",
        dateCreated = "2026-12-20T10:30:00",
        dateModified = "2026-12-20T10:35:00",
        total = BigDecimal("2500000"),
        subtotal = BigDecimal("2300000"),
        discountTotal = BigDecimal.ZERO,
        shippingTotal = BigDecimal("200000"),
        totalTax = BigDecimal.ZERO,
        customerId = 42L,
        billing = Address(
            firstName = "سارا",
            lastName = "محمدی",
            address1 = "خیابان آزادی، پلاک ۱۲",
            city = "تهران",
            state = "THR",
            postcode = "1311112345",
            country = "IR",
            email = "sara@example.com",
            phone = "09120001111",
        ),
        shipping = shipping,
        paymentMethod = paymentMethod,
        paymentMethodTitle = paymentMethodTitle,
        shippingMethodTitle = "پست پیشتاز",
        customerNote = "لطفاً در بسته‌بندی دقت شود",
        lineItems = listOf(
            OrderLineItem(
                id = 1L,
                name = "پیراهن نخی مردانه سایز لارج",
                productId = 100L,
                quantity = 2,
                subtotal = BigDecimal("2300000"),
                total = BigDecimal("2300000"),
                sku = "SHIRT-L",
                price = BigDecimal("1150000"),
            )
        ),
        refunds = emptyList(),
        totalRefunded = BigDecimal.ZERO,
        trackingCode = trackingCode,
    )

    @Test
    fun batchUpdateOrderStatus_chunksBy100AndReportsPerItemErrors() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val orders = (1L..150L).map { makeOrder(it, number = "10$it") }
            val chunk1Entries = (1L..100L).joinToString(",") { id ->
                if (id == 5L) {
                    """{"id":5,"error":{"code":"woocommerce_rest_order_invalid_id","message":"Invalid order ID","data":{"status":404}}}"""
                } else {
                    """{"id":$id,"number":"10$id","status":"completed","total":"2500000","date_created":"2026-12-20T10:30:00"}"""
                }
            }
            val chunk2Entries = (101L..150L).joinToString(",") { id ->
                if (id == 120L) {
                    """{"id":120,"error":{"code":"cannot_update","message":"Permission denied","data":{"status":403}}}"""
                } else {
                    """{"id":$id,"number":"10$id","status":"completed","total":"2500000","date_created":"2026-12-20T10:30:00"}"""
                }
            }
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"update":[$chunk1Entries]}"""))
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"update":[$chunk2Entries]}"""))

            val api = WooNetworkFactory.createWooApiForTesting(
                server.url("/").toString(),
                sampleStore.consumerKey,
                sampleStore.consumerSecret,
            )
            val res = repository.batchUpdateOrderStatus(
                store = sampleStore,
                orders = orders,
                newStatus = "completed",
                language = AppLanguage.FA,
                apiOverride = api,
                onlineOverride = true,
            )

            assertTrue(res is AppResult.Success)
            val data = (res as AppResult.Success).data
            assertEquals(2, server.requestCount)
            assertEquals(2, data.chunksAttempted)
            assertEquals(0, data.chunksFailed)
            assertEquals(148, data.succeededCount)
            assertEquals(2, data.failedCount)
            assertTrue(data.isPartialSuccess)
            assertEquals(setOf(5L, 120L), data.failures.map { it.orderId }.toSet())
            assertEquals("105", data.failures.first { it.orderId == 5L }.orderNumber)
            assertEquals(404, data.failures.first { it.orderId == 5L }.httpCode)

            val req1 = server.takeRequest()
            assertTrue(req1.path!!.contains("orders/batch"))
            assertTrue(req1.body.readUtf8().contains(""""status":"completed""""))

            val cached = db.cacheDao().getOrders(sampleStore.id)
            assertEquals(148, cached.size)
            assertTrue(cached.all { it.status == "completed" })
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun batchUpdateOrderStatus_continuesAfterChunkFailure() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val orders = (1L..120L).map { makeOrder(it, number = "20$it") }
            server.enqueue(MockResponse().setResponseCode(500).setBody("""{"message":"Server error"}"""))
            val chunk2Entries = (101L..120L).joinToString(",") { id ->
                """{"id":$id,"number":"20$id","status":"on-hold","total":"100000"}"""
            }
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"update":[$chunk2Entries]}"""))

            val api = WooNetworkFactory.createWooApiForTesting(
                server.url("/").toString(),
                sampleStore.consumerKey,
                sampleStore.consumerSecret,
            )
            val res = repository.batchUpdateOrderStatus(
                store = sampleStore,
                orders = orders,
                newStatus = "on-hold",
                language = AppLanguage.EN,
                apiOverride = api,
                onlineOverride = true,
            )

            assertTrue(res is AppResult.Success)
            val data = (res as AppResult.Success).data
            assertEquals(2, data.chunksAttempted)
            assertEquals(1, data.chunksFailed)
            assertEquals(20, data.succeededCount)
            assertEquals(100, data.failedCount)
            assertTrue(data.isPartialSuccess)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun batchUpdateOrderStatus_marksOmittedIdsAsFailures() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val orders = listOf(makeOrder(10L), makeOrder(20L), makeOrder(30L))
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """{"update":[{"id":10,"number":"10","status":"cancelled","total":"1000"},{"id":30,"number":"30","status":"cancelled","total":"1000"}]}"""
                )
            )
            val api = WooNetworkFactory.createWooApiForTesting(
                server.url("/").toString(),
                sampleStore.consumerKey,
                sampleStore.consumerSecret,
            )
            val res = repository.batchUpdateOrderStatus(
                store = sampleStore,
                orders = orders,
                newStatus = "cancelled",
                language = AppLanguage.FA,
                apiOverride = api,
                onlineOverride = true,
            )
            assertTrue(res is AppResult.Success)
            val data = (res as AppResult.Success).data
            assertEquals(2, data.succeededCount)
            assertEquals(1, data.failedCount)
            assertEquals(20L, data.failures.first().orderId)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun batchUpdateOrderStatus_blockedWhenOffline() = runTest {
        val res = repository.batchUpdateOrderStatus(
            store = sampleStore,
            orders = listOf(makeOrder(1L)),
            newStatus = "completed",
            onlineOverride = false,
        )
        assertTrue(res is AppResult.Error)
        assertTrue((res as AppResult.Error).error is AppError.OfflineBlocked)
    }

    @Test
    fun computeFourUpCells_respectsRtlAndLtrOrderingAndFitsA4() {
        val rtlCells = ShippingLabelPdfGenerator.computeFourUpCells(isRtl = true)
        assertEquals(4, rtlCells.size)
        // Top-right -> Top-left -> Bottom-right -> Bottom-left
        assertTrue(rtlCells[0].left > rtlCells[1].left)
        assertEquals(rtlCells[0].top, rtlCells[1].top, 0.01f)
        assertTrue(rtlCells[2].left > rtlCells[3].left)
        assertTrue(rtlCells[2].top > rtlCells[0].bottom)

        val ltrCells = ShippingLabelPdfGenerator.computeFourUpCells(isRtl = false)
        assertEquals(4, ltrCells.size)
        // Top-left -> Top-right -> Bottom-left -> Bottom-right
        assertTrue(ltrCells[0].left < ltrCells[1].left)
        assertTrue(ltrCells[2].left < ltrCells[3].left)

        (rtlCells + ltrCells).forEach { cell ->
            assertTrue(cell.left >= 0f && cell.top >= 0f)
            assertTrue(cell.right <= ShippingLabelPdfGenerator.A4_WIDTH.toFloat())
            assertTrue(cell.bottom <= ShippingLabelPdfGenerator.A4_HEIGHT.toFloat())
            assertTrue(cell.width > 200f && cell.height > 300f)
        }
    }

    @Test
    fun buildLabelData_usesShippingAddressDetectsCodAndIncludesTrackingCode() {
        val codOrder = makeOrder(
            id = 77L,
            number = "1077",
            paymentMethod = "cod",
            paymentMethodTitle = "پرداخت در محل",
            trackingCode = "12345678901234567890",
        )
        val label = ShippingLabelPdfGenerator.buildLabelData(
            order = codOrder,
            store = sampleStore,
            sellerProfile = sellerProfile,
            calendarType = CalendarType.JALALI,
            language = AppLanguage.FA,
            convertIrrToToman = true,
        )
        assertEquals("علی رضایی", label.recipientName)
        assertEquals("09121234567", label.recipientPhone)
        assertEquals("1416612345", label.recipientPostalCode)
        assertEquals("12345678901234567890", label.trackingCode)
        assertEquals("12345678901234567890", label.qrContent)
        assertEquals(2, label.itemCount)
        assertTrue(label.isCod)
        assertTrue(label.codAmountText.contains("تومان"))
    }

    @Test
    fun buildLabelData_fallsBackToBillingWhenShippingEmpty() {
        val order = makeOrder(id = 88L, shipping = Address())
        val label = ShippingLabelPdfGenerator.buildLabelData(
            order = order,
            store = sampleStore,
            sellerProfile = sellerProfile,
            calendarType = CalendarType.JALALI,
            language = AppLanguage.FA,
            convertIrrToToman = true,
        )
        assertEquals("سارا محمدی", label.recipientName)
        assertEquals("09120001111", label.recipientPhone)
        assertEquals("1311112345", label.recipientPostalCode)
        assertFalse(label.isCod)
    }

    @Test
    fun sanitizeBulkFileName_sanitizesPrefixesAndAppendsOrderCount() {
        assertEquals(
            "Labels-4up-A4-5-orders.pdf",
            ShippingLabelPdfGenerator.sanitizeBulkFileName("Labels-4up-A4", 5),
        )
        assertEquals(
            "Invoices-12-orders.pdf",
            ShippingLabelPdfGenerator.sanitizeBulkFileName("Invoices", 12),
        )
        assertEquals(
            "Orders-3-orders.pdf",
            ShippingLabelPdfGenerator.sanitizeBulkFileName("///", 3),
        )
    }

    @Test
    fun combinedInvoices_preparePersianRtlDataAndGuardEmptyList() {
        val orders = listOf(makeOrder(1L, number = "1001"), makeOrder(2L, number = "1002"))
        val invoices = orders.map {
            InvoicePdfGenerator.buildInvoiceData(
                order = it,
                store = sampleStore,
                sellerProfile = sellerProfile,
                customStatusLabel = "در حال انجام",
                calendarType = CalendarType.JALALI,
                language = AppLanguage.FA,
                convertIrrToToman = true,
                displayOptions = InvoiceDisplayOptions(),
            )
        }
        assertEquals(2, invoices.size)
        assertTrue(invoices.all { it.language == AppLanguage.FA && it.convertIrrToToman })
        assertEquals("1001", invoices[0].orderNumber)
        assertEquals("1002", invoices[1].orderNumber)
        assertEquals("فروشگاه پوشاک مهر", invoices[0].sellerName)

        var threwForEmpty = false
        try {
            InvoicePdfGenerator.generateCombinedPdfFile(context, emptyList(), "empty.pdf")
        } catch (_: IllegalArgumentException) {
            threwForEmpty = true
        }
        assertTrue(threwForEmpty)
    }

    @Test
    fun shippingLabels_guardEmptyListAndComputeA6AndFourUpDimensions() {
        var threwForEmpty = false
        try {
            ShippingLabelPdfGenerator.generateLabelsPdfFile(context, emptyList(), fourUpA4 = true)
        } catch (_: IllegalArgumentException) {
            threwForEmpty = true
        }
        assertTrue(threwForEmpty)

        // Verify A6 and A4 dimensions (72 DPI)
        assertEquals(298, ShippingLabelPdfGenerator.A6_WIDTH)
        assertEquals(420, ShippingLabelPdfGenerator.A6_HEIGHT)
        assertEquals(InvoicePdfGenerator.PAGE_WIDTH, ShippingLabelPdfGenerator.A4_WIDTH)
        assertEquals(InvoicePdfGenerator.PAGE_HEIGHT, ShippingLabelPdfGenerator.A4_HEIGHT)

        // 5 labels => 5 A6 pages or 2 A4 4-up sheets (4 + 1)
        val orders = (1L..5L).map { makeOrder(it, number = "200$it", trackingCode = "TRK00$it") }
        val labels = orders.map {
            ShippingLabelPdfGenerator.buildLabelData(
                order = it,
                store = sampleStore,
                sellerProfile = sellerProfile,
                calendarType = CalendarType.JALALI,
                language = AppLanguage.FA,
                convertIrrToToman = true,
            )
        }
        val fourUpSheets = labels.chunked(4)
        assertEquals(2, fourUpSheets.size)
        assertEquals(4, fourUpSheets[0].size)
        assertEquals(1, fourUpSheets[1].size)
        assertEquals("TRK005", fourUpSheets[1].first().trackingCode)

        // Each scaled A6 cell fits cleanly inside A4 with aspect ratio preserved
        val cells = ShippingLabelPdfGenerator.computeFourUpCells(isRtl = true)
        cells.forEach { cell ->
            val scale = minOf(
                cell.width / ShippingLabelPdfGenerator.A6_WIDTH.toFloat(),
                cell.height / ShippingLabelPdfGenerator.A6_HEIGHT.toFloat(),
            )
            assertTrue(ShippingLabelPdfGenerator.A6_WIDTH * scale <= cell.width + 0.01f)
            assertTrue(ShippingLabelPdfGenerator.A6_HEIGHT * scale <= cell.height + 0.01f)
        }
    }
}
