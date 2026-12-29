package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppResult
import com.example.core.common.NetworkMonitor
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.network.StoreHealthStore
import com.example.core.network.WooNetworkFactory
import com.example.core.security.StoreCredentialStore
import com.example.data.local.WooDatabase
import com.example.data.repository.WooRepository
import com.example.domain.model.DateRangeFilter
import com.example.domain.model.StockUpdateItem
import com.example.domain.model.StoreConnection
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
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
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DashboardPaginationAndBatchStockTest {

    private lateinit var context: Context
    private lateinit var db: WooDatabase
    private lateinit var healthStore: StoreHealthStore
    private lateinit var repository: WooRepository

    private val sampleStore = StoreConnection(
        id = "store_pagination",
        name = "Pagination Shop",
        baseUrl = "https://shop.example.com/",
        consumerKey = "ck_test_key_123456",
        consumerSecret = "cs_test_secret_123456",
        currencyCode = "IRR",
        timezone = "UTC",
    )

    private val fixedToday = LocalDate.of(2026, 12, 29)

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

    private fun orderJson(id: Long, dateCreated: String, total: String, status: String = "completed"): String =
        """{"id":$id,"number":"$id","status":"$status","date_created":"$dateCreated","total":"$total","total_tax":"0","shipping_total":"0","discount_total":"0","currency":"IRR","line_items":[],"refunds":[]}"""

    private fun productJson(
        id: Long,
        manageStock: Boolean = true,
        stockQuantity: Int? = 10,
        stockStatus: String = "instock",
    ): String {
        val qtyToken = stockQuantity?.toString() ?: "null"
        return """{"id":$id,"name":"Product $id","type":"simple","status":"publish","sku":"SKU-$id","price":"1000","manage_stock":$manageStock,"stock_quantity":$qtyToken,"stock_status":"$stockStatus"}"""
    }

    private fun variationJson(
        id: Long,
        manageStock: Boolean = true,
        stockQuantity: Int? = 5,
        stockStatus: String = "instock",
    ): String {
        val qtyToken = stockQuantity?.toString() ?: "null"
        return """{"id":$id,"sku":"VAR-$id","price":"500","manage_stock":$manageStock,"stock_quantity":$qtyToken,"stock_status":"$stockStatus","attributes":[{"name":"Size","option":"M"}]}"""
    }

    private fun jsonResponse(
        body: String,
        total: Int? = null,
        totalPages: Int? = null,
        code: Int = 200,
    ): MockResponse = MockResponse()
        .setResponseCode(code)
        .addHeader("Content-Type", "application/json")
        .apply {
            if (total != null) addHeader("X-WP-Total", total.toString())
            if (totalPages != null) addHeader("X-WP-TotalPages", totalPages.toString())
        }
        .setBody(body)

    private fun withServer(
        dispatcher: (RecordedRequest) -> MockResponse,
        block: suspend (WooRepository, com.example.data.remote.WooCommerceApi) -> Unit,
    ) = runTest {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = dispatcher(request)
        }
        server.start()
        try {
            val api = WooNetworkFactory.createWooApiForTesting(
                server.url("/").toString(),
                sampleStore.consumerKey,
                sampleStore.consumerSecret,
            )
            block(repository, api)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun loadDashboard_paginatesAllOrdersWithAfterBeforeAndPerPage100() = withServer({ req ->
        val url = req.requestUrl!!
        when {
            url.encodedPath.endsWith("/orders") -> {
                assertEquals("100", url.queryParameter("per_page"))
                assertEquals("any", url.queryParameter("status"))
                assertNotNull(url.queryParameter("after"))
                assertNotNull(url.queryParameter("before"))
                when (url.queryParameter("page")?.toIntOrNull() ?: 1) {
                    1 -> jsonResponse(
                        body = (1L..100L).joinToString(",", "[", "]") {
                            orderJson(it, "2026-12-29T10:00:00", "100")
                        },
                        total = 250,
                        totalPages = 3,
                    )
                    2 -> jsonResponse(
                        // Include duplicate ID 100 to verify deduplication
                        body = (100L..199L).joinToString(",", "[", "]") {
                            orderJson(it, "2026-12-29T11:00:00", "100")
                        },
                        total = 250,
                        totalPages = 3,
                    )
                    else -> jsonResponse(
                        body = (200L..249L).joinToString(",", "[", "]") {
                            orderJson(it, "2026-12-29T12:00:00", "100")
                        },
                        total = 250,
                        totalPages = 3,
                    )
                }
            }
            url.encodedPath.endsWith("/products") -> jsonResponse("[]", total = 0, totalPages = 1)
            url.encodedPath.endsWith("/reports/products/totals") -> jsonResponse("[]")
            url.encodedPath.endsWith("/reports/customers/totals") -> jsonResponse("[]")
            else -> MockResponse().setResponseCode(404)
        }
    }) { repo, api ->
        val res = repo.loadDashboard(
            store = sampleStore,
            filter = DateRangeFilter.TODAY,
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            lowStockThreshold = 5,
            nowDateOverride = fixedToday,
            apiOverride = api,
            onlineOverride = true,
        )
        assertTrue(res is AppResult.Success)
        val m = (res as AppResult.Success).data
        assertFalse(m.isOrdersPartial)
        assertFalse(m.isPartial)
        assertEquals(249, m.ordersFetchedCount)
        assertEquals(249, m.ordersCount)
        assertEquals(0, m.grossSales.compareTo(BigDecimal("24900")))
    }

    @Test
    fun loadDashboard_paginatesAllProductsForStockCounts() = withServer({ req ->
        val url = req.requestUrl!!
        when {
            url.encodedPath.endsWith("/orders") -> jsonResponse("[]", total = 0, totalPages = 1)
            url.encodedPath.endsWith("/products") -> {
                assertEquals("100", url.queryParameter("per_page"))
                when (url.queryParameter("page")?.toIntOrNull() ?: 1) {
                    1 -> jsonResponse(
                        body = (1L..100L).joinToString(",", "[", "]") { productJson(it, stockQuantity = 20) },
                        total = 250,
                        totalPages = 3,
                    )
                    2 -> {
                        val list = (101L..200L).map { id ->
                            when {
                                id == 150L -> productJson(id, manageStock = true, stockQuantity = 0, stockStatus = "instock")
                                id == 151L -> productJson(id, manageStock = false, stockQuantity = null, stockStatus = "outofstock")
                                id in 160L..162L -> productJson(id, manageStock = true, stockQuantity = 3, stockStatus = "instock")
                                else -> productJson(id, stockQuantity = 20)
                            }
                        }
                        jsonResponse(list.joinToString(",", "[", "]"), total = 250, totalPages = 3)
                    }
                    else -> {
                        val list = (201L..250L).map { id ->
                            when (id) {
                                249L -> productJson(id, manageStock = true, stockQuantity = 0, stockStatus = "outofstock")
                                250L -> productJson(id, manageStock = true, stockQuantity = 5, stockStatus = "instock")
                                else -> productJson(id, stockQuantity = 20)
                            }
                        }
                        jsonResponse(list.joinToString(",", "[", "]"), total = 250, totalPages = 3)
                    }
                }
            }
            url.encodedPath.endsWith("/reports/products/totals") -> jsonResponse("""[{"slug":"simple","total":250}]""")
            url.encodedPath.endsWith("/reports/customers/totals") -> jsonResponse("""[{"slug":"paying","total":10}]""")
            else -> MockResponse().setResponseCode(404)
        }
    }) { repo, api ->
        val res = repo.loadDashboard(
            store = sampleStore,
            filter = DateRangeFilter.TODAY,
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            lowStockThreshold = 5,
            nowDateOverride = fixedToday,
            apiOverride = api,
            onlineOverride = true,
        )
        assertTrue(res is AppResult.Success)
        val m = (res as AppResult.Success).data
        assertFalse(m.isProductsPartial)
        assertEquals(250, m.productsCount)
        assertEquals(250, m.productsFetchedCount)
        // Out of stock: 150 (manageStock=true, qty=0), 151 (outofstock), 249 (outofstock)
        assertEquals(3, m.outOfStockCount)
        // Low stock (1..5): 160, 161, 162, 250
        assertEquals(4, m.lowStockCount)
    }

    @Test
    fun loadDashboard_continuesWhenTotalPagesHeaderMissing() = withServer({ req ->
        val url = req.requestUrl!!
        when {
            url.encodedPath.endsWith("/orders") -> {
                when (url.queryParameter("page")?.toIntOrNull() ?: 1) {
                    1 -> jsonResponse(
                        body = (1L..100L).joinToString(",", "[", "]") {
                            orderJson(it, "2026-12-29T09:00:00", "50")
                        },
                        // No X-WP-TotalPages header!
                    )
                    2 -> jsonResponse(
                        body = (101L..120L).joinToString(",", "[", "]") {
                            orderJson(it, "2026-12-29T09:00:00", "50")
                        },
                    )
                    else -> jsonResponse("[]")
                }
            }
            url.encodedPath.endsWith("/products") -> jsonResponse("[]")
            url.encodedPath.endsWith("/reports/products/totals") -> jsonResponse("[]")
            url.encodedPath.endsWith("/reports/customers/totals") -> jsonResponse("[]")
            else -> MockResponse().setResponseCode(404)
        }
    }) { repo, api ->
        val res = repo.loadDashboard(
            store = sampleStore,
            filter = DateRangeFilter.TODAY,
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            lowStockThreshold = 5,
            nowDateOverride = fixedToday,
            apiOverride = api,
            onlineOverride = true,
        )
        assertTrue(res is AppResult.Success)
        val m = (res as AppResult.Success).data
        assertFalse(m.isOrdersPartial)
        assertEquals(120, m.ordersFetchedCount)
        assertEquals(120, m.ordersCount)
    }

    @Test
    fun loadDashboard_marksPartialWhenLaterOrderPageFails() = withServer({ req ->
        val url = req.requestUrl!!
        when {
            url.encodedPath.endsWith("/orders") -> {
                when (url.queryParameter("page")?.toIntOrNull() ?: 1) {
                    1 -> jsonResponse(
                        body = (1L..100L).joinToString(",", "[", "]") {
                            orderJson(it, "2026-12-29T09:00:00", "10")
                        },
                        total = 200,
                        totalPages = 2,
                    )
                    else -> MockResponse().setResponseCode(500).setBody("""{"message":"boom"}""")
                }
            }
            url.encodedPath.endsWith("/products") -> jsonResponse("[]", total = 0, totalPages = 1)
            url.encodedPath.endsWith("/reports/products/totals") -> jsonResponse("[]")
            url.encodedPath.endsWith("/reports/customers/totals") -> jsonResponse("[]")
            else -> MockResponse().setResponseCode(404)
        }
    }) { repo, api ->
        val res = repo.loadDashboard(
            store = sampleStore,
            filter = DateRangeFilter.TODAY,
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            lowStockThreshold = 5,
            nowDateOverride = fixedToday,
            apiOverride = api,
            onlineOverride = true,
        )
        assertTrue(res is AppResult.Success)
        val m = (res as AppResult.Success).data
        assertTrue(m.isPartial)
        assertTrue(m.isOrdersPartial)
        assertFalse(m.isProductsPartial)
        assertEquals(100, m.ordersFetchedCount)
        assertEquals(200, m.ordersExpectedCount)
        assertEquals(100, m.ordersCount)
    }

    @Test
    fun loadDashboard_marksPartialWhenMaxPagesCapReached() = withServer({ req ->
        val url = req.requestUrl!!
        when {
            url.encodedPath.endsWith("/orders") -> {
                val page = url.queryParameter("page")?.toIntOrNull() ?: 1
                val start = (page - 1) * 100L + 1L
                jsonResponse(
                    body = (start until start + 100L).joinToString(",", "[", "]") {
                        orderJson(it, "2026-12-29T08:00:00", "10")
                    },
                    total = 500,
                    totalPages = 5,
                )
            }
            url.encodedPath.endsWith("/products") -> jsonResponse("[]", total = 0, totalPages = 1)
            url.encodedPath.endsWith("/reports/products/totals") -> jsonResponse("[]")
            url.encodedPath.endsWith("/reports/customers/totals") -> jsonResponse("[]")
            else -> MockResponse().setResponseCode(404)
        }
    }) { repo, api ->
        val res = repo.loadDashboard(
            store = sampleStore,
            filter = DateRangeFilter.TODAY,
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            lowStockThreshold = 5,
            nowDateOverride = fixedToday,
            apiOverride = api,
            onlineOverride = true,
            maxOrderPages = 2,
        )
        assertTrue(res is AppResult.Success)
        val m = (res as AppResult.Success).data
        assertTrue(m.isOrdersPartial)
        assertEquals(200, m.ordersFetchedCount)
        assertEquals(500, m.ordersExpectedCount)
    }

    @Test
    fun loadDashboard_marksPartialWhenProductPageFails() = withServer({ req ->
        val url = req.requestUrl!!
        when {
            url.encodedPath.endsWith("/orders") -> jsonResponse("[]", total = 0, totalPages = 1)
            url.encodedPath.endsWith("/products") -> {
                when (url.queryParameter("page")?.toIntOrNull() ?: 1) {
                    1 -> jsonResponse(
                        body = (1L..100L).joinToString(",", "[", "]") { productJson(it, stockQuantity = 10) },
                        total = 200,
                        totalPages = 2,
                    )
                    else -> MockResponse().setResponseCode(500).setBody("""{"message":"server error"}""")
                }
            }
            url.encodedPath.endsWith("/reports/products/totals") -> jsonResponse("""[{"slug":"simple","total":200}]""")
            url.encodedPath.endsWith("/reports/customers/totals") -> jsonResponse("[]")
            else -> MockResponse().setResponseCode(404)
        }
    }) { repo, api ->
        val res = repo.loadDashboard(
            store = sampleStore,
            filter = DateRangeFilter.TODAY,
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            lowStockThreshold = 5,
            nowDateOverride = fixedToday,
            apiOverride = api,
            onlineOverride = true,
        )
        assertTrue(res is AppResult.Success)
        val m = (res as AppResult.Success).data
        assertTrue(m.isPartial)
        assertFalse(m.isOrdersPartial)
        assertTrue(m.isProductsPartial)
        assertEquals(100, m.productsFetchedCount)
        assertEquals(200, m.productsExpectedCount)
    }

    @Test
    fun recomputeDashboardFromSnapshot_returnsNullWhenRangeNotCovered() = withServer({ req ->
        val url = req.requestUrl!!
        when {
            url.encodedPath.endsWith("/orders") -> jsonResponse(
                body = "[${orderJson(1, "2026-12-29T10:00:00", "100")}]",
                total = 1,
                totalPages = 1,
            )
            url.encodedPath.endsWith("/products") -> jsonResponse("[]", total = 0, totalPages = 1)
            url.encodedPath.endsWith("/reports/products/totals") -> jsonResponse("[]")
            url.encodedPath.endsWith("/reports/customers/totals") -> jsonResponse("[]")
            else -> MockResponse().setResponseCode(404)
        }
    }) { repo, api ->
        val loadRes = repo.loadDashboard(
            store = sampleStore,
            filter = DateRangeFilter.TODAY,
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            lowStockThreshold = 5,
            nowDateOverride = fixedToday,
            apiOverride = api,
            onlineOverride = true,
        )
        assertTrue(loadRes is AppResult.Success)

        // Month starts Dec 1, so LAST_7_DAYS (needs prev 7 days = Dec 16..29) is covered
        val covered = repo.recomputeDashboardFromSnapshot(
            store = sampleStore,
            filter = DateRangeFilter.LAST_7_DAYS,
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            lowStockThreshold = 5,
            nowDate = fixedToday,
        )
        assertNotNull(covered)

        // THIS_YEAR needs far earlier than Dec 1 -> must return null to trigger API fetch
        val uncovered = repo.recomputeDashboardFromSnapshot(
            store = sampleStore,
            filter = DateRangeFilter.THIS_YEAR,
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            lowStockThreshold = 5,
            nowDate = fixedToday,
        )
        assertNull(uncovered)
    }

    @Test
    fun batchUpdateStock_splitsProductsIntoChunksOf100AndReportsPerItemErrors() {
        val chunkSizes = Collections.synchronizedList(mutableListOf<Int>())
        withServer({ req ->
            val body = req.body.readUtf8()
            val ids = Regex(""""id"\s*:\s*(\d+)""").findAll(body).map { it.groupValues[1].toLong() }.toList()
            chunkSizes += ids.size
            val updates = ids.joinToString(",", "[", "]") { id ->
                if (id == 50L || id == 215L) {
                    """{"id":$id,"error":{"code":"cannot_edit","message":"Permission denied for $id","data":{"status":403}}}"""
                } else {
                    """{"id":$id}"""
                }
            }
            jsonResponse("""{"update":$updates}""")
        }) { repo, api ->
            val items = (1L..230L).map { id ->
                StockUpdateItem(productId = id, stockQuantity = id.toInt(), label = "Item $id")
            }
            val res = repo.batchUpdateStock(
                store = sampleStore,
                items = items,
                language = AppLanguage.EN,
                apiOverride = api,
                onlineOverride = true,
            )
            assertTrue(res is AppResult.Success)
            val report = (res as AppResult.Success).data
            assertEquals(listOf(100, 100, 30), chunkSizes)
            assertEquals(3, report.chunksAttempted)
            assertEquals(0, report.chunksFailed)
            assertEquals(228, report.succeededCount)
            assertEquals(2, report.failedCount)
            assertTrue(report.isPartialSuccess)
            assertFalse(report.succeededKeys.contains("p:50"))
            assertFalse(report.succeededKeys.contains("p:215"))
            assertTrue(report.succeededKeys.contains("p:1"))
            assertEquals(setOf(50L, 215L), report.failures.map { it.productId }.toSet())
        }
    }

    @Test
    fun batchUpdateStock_handlesChunkFailureWithoutAbortingRemainingChunks() {
        var callIndex = 0
        withServer({ req ->
            val idx = ++callIndex
            val body = req.body.readUtf8()
            val ids = Regex(""""id"\s*:\s*(\d+)""").findAll(body).map { it.groupValues[1].toLong() }.toList()
            if (idx == 1) {
                MockResponse().setResponseCode(500).setBody("""{"message":"Chunk 1 boom"}""")
            } else {
                val updates = ids.joinToString(",", "[", "]") { """{"id":$it}""" }
                jsonResponse("""{"update":$updates}""")
            }
        }) { repo, api ->
            val items = (1L..150L).map { id ->
                StockUpdateItem(productId = id, stockQuantity = 5, label = "Item $id")
            }
            val res = repo.batchUpdateStock(
                store = sampleStore,
                items = items,
                language = AppLanguage.EN,
                apiOverride = api,
                onlineOverride = true,
            )
            assertTrue(res is AppResult.Success)
            val report = (res as AppResult.Success).data
            assertEquals(2, report.chunksAttempted)
            assertEquals(1, report.chunksFailed)
            assertEquals(50, report.succeededCount)
            assertEquals(100, report.failedCount)
            assertTrue(report.isPartialSuccess)
            assertTrue(report.succeededKeys.contains("p:101"))
            assertFalse(report.succeededKeys.contains("p:1"))
        }
    }

    @Test
    fun batchUpdateStock_supportsVariationsGroupedAndChunkedBy100() {
        val callsByPath = ConcurrentHashMap<String, MutableList<Int>>()
        withServer({ req ->
            val path = req.requestUrl!!.encodedPath
            val body = req.body.readUtf8()
            val ids = Regex(""""id"\s*:\s*(\d+)""").findAll(body).map { it.groupValues[1].toLong() }.toList()
            callsByPath.computeIfAbsent(path) { Collections.synchronizedList(mutableListOf()) }.add(ids.size)
            val updates = ids.joinToString(",", "[", "]") { id ->
                if (path.endsWith("/products/10/variations/batch") && id == 1005L) {
                    """{"id":$id,"error":{"code":"invalid_variation","message":"Variation locked","data":{"status":400}}}"""
                } else {
                    """{"id":$id}"""
                }
            }
            jsonResponse("""{"update":$updates}""")
        }) { repo, api ->
            val items = buildList {
                add(StockUpdateItem(productId = 1L, stockQuantity = 10, label = "Simple 1"))
                add(StockUpdateItem(productId = 2L, stockQuantity = 0, label = "Simple 2"))
                for (v in 1001L..1120L) {
                    add(StockUpdateItem(productId = 10L, variationId = v, stockQuantity = 3, label = "P10 V$v"))
                }
                for (v in 2001L..2003L) {
                    add(StockUpdateItem(productId = 20L, variationId = v, stockQuantity = 7, label = "P20 V$v"))
                }
            }
            val res = repo.batchUpdateStock(
                store = sampleStore,
                items = items,
                language = AppLanguage.EN,
                apiOverride = api,
                onlineOverride = true,
            )
            assertTrue(res is AppResult.Success)
            val report = (res as AppResult.Success).data
            assertEquals(listOf(2), callsByPath["/products/batch"])
            assertEquals(listOf(100, 20), callsByPath["/products/10/variations/batch"])
            assertEquals(listOf(3), callsByPath["/products/20/variations/batch"])
            assertEquals(4, report.chunksAttempted)
            assertEquals(124, report.succeededCount)
            assertEquals(1, report.failedCount)
            val failure = report.failures.single()
            assertEquals(10L, failure.productId)
            assertEquals(1005L, failure.variationId)
            assertEquals("Variation locked", failure.reason)
            assertFalse(report.succeededKeys.contains("v:10:1005"))
            assertTrue(report.succeededKeys.contains("p:1"))
            assertTrue(report.succeededKeys.contains("v:20:2001"))
        }
    }

    @Test
    fun getVariations_paginatesAllPages() = withServer({ req ->
        val url = req.requestUrl!!
        assertEquals("100", url.queryParameter("per_page"))
        when (url.queryParameter("page")?.toIntOrNull() ?: 1) {
            1 -> jsonResponse(
                body = (1L..100L).joinToString(",", "[", "]") { variationJson(it) },
                total = 125,
                totalPages = 2,
            )
            else -> jsonResponse(
                body = (101L..125L).joinToString(",", "[", "]") { variationJson(it) },
                total = 125,
                totalPages = 2,
            )
        }
    }) { repo, api ->
        val res = repo.getVariations(sampleStore, productId = 10L, apiOverride = api)
        assertTrue(res is AppResult.Success)
        val vars = (res as AppResult.Success).data
        assertEquals(125, vars.size)
        assertEquals(1L, vars.first().id)
        assertEquals(125L, vars.last().id)
    }
}
