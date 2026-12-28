package com.example.data.repository

import com.example.core.common.AppError
import com.example.core.common.AppResult
import com.example.core.common.NetworkMonitor
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.network.WooNetworkFactory
import com.example.core.network.safeGetCall
import com.example.core.network.safeWriteCall
import com.example.core.security.StoreCredentialStore
import com.example.data.local.*
import com.example.data.mapper.toDomain
import com.example.data.remote.WooCommerceApi
import com.example.data.remote.dto.CustomerDto
import com.example.data.remote.dto.OrderDto
import com.example.data.remote.dto.ProductDto
import com.example.domain.model.*
import com.example.domain.usecase.AnalyticsCalculator
import com.example.domain.usecase.CustomerSpendEnricher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Single repository coordinating real WooCommerce REST API v3 calls with multi-store isolated Room cache.
 * Sensitive write operations are strictly blocked when offline.
 */
class WooRepository(
    private val cacheDao: WooCacheDao,
    private val credentialStore: StoreCredentialStore,
    private val networkMonitor: NetworkMonitor,
    private val healthStore: com.example.core.network.StoreHealthStore? = null,
) {
    private val orderAdapter = WooNetworkFactory.moshi.adapter(OrderDto::class.java)
    private val productAdapter = WooNetworkFactory.moshi.adapter(ProductDto::class.java)
    private val customerAdapter = WooNetworkFactory.moshi.adapter(CustomerDto::class.java)

    private data class StoreSnapshot(
        val orders: List<Order>,
        val products: List<Product>,
        val productsCount: Int,
        val customersCount: Int,
        val lowStockThreshold: Int,
        val fetchedAtMs: Long,
    )

    private val snapshots = ConcurrentHashMap<String, StoreSnapshot>()

    fun latestSnapshotOrders(storeId: String): List<Order> = snapshots[storeId]?.orders.orEmpty()
    fun latestSnapshotProducts(storeId: String): List<Product> = snapshots[storeId]?.products.orEmpty()

    fun recomputeDashboardFromSnapshot(
        store: StoreConnection,
        filter: DateRangeFilter,
        calendarType: CalendarType,
        language: AppLanguage,
        lowStockThreshold: Int,
        customStart: java.time.LocalDate? = null,
        customEnd: java.time.LocalDate? = null,
    ): DashboardMetrics? {
        val snap = snapshots[store.id] ?: return null
        val zoneId = runCatching { ZoneId.of(store.timezone) }.getOrDefault(ZoneId.systemDefault())
        return AnalyticsCalculator.computeDashboard(
            orders = snap.orders,
            productsCount = snap.productsCount,
            outOfStockCount = snap.products.count { it.stockStatus == "outofstock" },
            lowStockCount = snap.products.count {
                it.manageStock && it.stockQuantity != null && it.stockQuantity in 1..lowStockThreshold
            },
            customersCount = snap.customersCount,
            filter = filter,
            zoneId = zoneId,
            calendarType = calendarType,
            language = language,
            customStart = customStart,
            customEnd = customEnd,
            fromCache = false,
            lastUpdatedAt = snap.fetchedAtMs,
        )
    }

    private fun apiFor(store: StoreConnection): WooCommerceApi = WooNetworkFactory.createWooApi(store)

    fun isOnline(): Boolean = networkMonitor.isOnlineNow()

    private fun requireOnline(): AppError.OfflineBlocked? =
        if (!networkMonitor.isOnlineNow()) AppError.OfflineBlocked() else null

    /**
     * Real connection validation against WooCommerce REST API v3.
     * Detects store currency, timezone, WC version, and Read vs Read/Write permission hint.
     */
    suspend fun testAndVerifyConnection(
        storeName: String,
        normalizedBaseUrl: String,
        consumerKey: String,
        consumerSecret: String,
        wpUsername: String = "",
        wpAppPassword: String = "",
        existingId: String? = null,
    ): AppResult<StoreConnection> = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnlineNow()) return@withContext AppResult.Error(AppError.NoInternet())

        val candidate = StoreConnection(
            id = existingId ?: UUID.randomUUID().toString(),
            name = storeName.trim(),
            baseUrl = normalizedBaseUrl,
            consumerKey = consumerKey.trim(),
            consumerSecret = consumerSecret.trim(),
            wpUsername = wpUsername.trim(),
            wpAppPassword = wpAppPassword.trim(),
        )
        val api = apiFor(candidate)

        // Primary check: fetch products (page 1, per_page 1)
        when (val probe = safeGetCall(maxRetries = 1) { api.getProducts(page = 1, perPage = 1) }) {
            is AppResult.Error -> return@withContext probe
            is AppResult.Success -> Unit
        }

        var detectedCurrency = "IRR"
        var detectedTimezone = "UTC"
        var wcVersion = ""
        var permission = ApiPermission.READ_WRITE

        when (val settingsRes = safeGetCall(maxRetries = 0) { api.getGeneralSettings() }) {
            is AppResult.Success -> {
                val map = settingsRes.data.associate { (it.id ?: "") to (it.value?.toString() ?: "") }
                map["woocommerce_currency"]?.takeIf { it.isNotBlank() }?.let { detectedCurrency = it }
            }
            is AppResult.Error -> {
                if (settingsRes.error.httpCode == 403) permission = ApiPermission.READ_ONLY
            }
        }

        when (val statusRes = safeGetCall(maxRetries = 0) { api.getSystemStatus() }) {
            is AppResult.Success -> {
                statusRes.data.environment?.let { env ->
                    wcVersion = env.version.orEmpty()
                    if (!env.defaultTimezone.isNullOrBlank()) detectedTimezone = env.defaultTimezone
                }
            }
            is AppResult.Error -> Unit
        }

        val discoveredFavicon = runCatching {
            com.example.core.network.FaviconFetcher.discoverFaviconUrl(normalizedBaseUrl)
        }.getOrDefault("")

        val verified = candidate.copy(
            currencyCode = detectedCurrency,
            timezone = detectedTimezone,
            wcVersion = wcVersion,
            permission = permission,
            lastSyncTimestamp = System.currentTimeMillis(),
            faviconUrl = discoveredFavicon,
        )
        credentialStore.save(verified)
        AppResult.Success(verified)
    }

    /**
     * Lightweight, authenticated, strictly read-only connection health check.
     * NEVER modifies orders, products, prices, stock, customers, or store settings.
     * NEVER treats read success as proof of write permissions.
     */
    suspend fun runHealthCheck(
        store: StoreConnection,
        apiOverride: WooCommerceApi? = null,
        onlineOverride: Boolean? = null,
    ): com.example.core.network.StoreHealthSnapshot = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = healthStore?.get(store.id) ?: com.example.core.network.StoreHealthSnapshot(storeId = store.id)
        val online = onlineOverride ?: networkMonitor.isOnlineNow()

        if (!online) {
            val offlineSnapshot = existing.copy(
                storeId = store.id,
                status = com.example.core.network.ConnectionHealthStatus.OFFLINE,
                internetAvailable = false,
                apiAvailable = com.example.core.network.CheckState.UNKNOWN,
                authStatus = com.example.core.network.AuthCheckState.UNKNOWN,
                permissionStatus = com.example.core.network.PermissionCheckState.UNKNOWN,
                responseTimeMs = null,
                lastHttpCode = null,
                errorCategory = com.example.core.network.HealthErrorCategory.NO_INTERNET,
                sanitizedErrorFa = "دستگاه به اینترنت متصل نیست.",
                sanitizedErrorEn = "Device is offline.",
                hintFa = "اتصال وای‌فای یا اینترنت همراه را بررسی کنید.",
                hintEn = "Check your Wi-Fi or mobile data connection.",
                checkedAt = now,
            )
            healthStore?.save(offlineSnapshot)
            return@withContext offlineSnapshot
        }

        val api = apiOverride ?: apiFor(store)
        val startNanos = System.nanoTime()
        val probe = safeGetCall(maxRetries = 0) { api.getProducts(page = 1, perPage = 1) }
        val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)

        when (probe) {
            is AppResult.Error -> {
                val c = com.example.core.network.ErrorClassifier.classify(probe.error, store.baseUrl)
                val snap = existing.copy(
                    storeId = store.id,
                    status = c.status,
                    internetAvailable = if (c.category == com.example.core.network.HealthErrorCategory.NO_INTERNET) false else true,
                    apiAvailable = c.apiState,
                    authStatus = c.authState,
                    permissionStatus = c.permissionState,
                    responseTimeMs = elapsedMs,
                    lastHttpCode = c.httpCode,
                    errorCategory = c.category,
                    sanitizedErrorFa = c.messageFa,
                    sanitizedErrorEn = c.messageEn,
                    hintFa = c.hintFa,
                    hintEn = c.hintEn,
                    checkedAt = now,
                )
                healthStore?.save(snap)
                snap
            }
            is AppResult.Success -> {
                // Primary read-only endpoint succeeded; optionally inspect general settings read-only.
                var status = com.example.core.network.ConnectionHealthStatus.HEALTHY
                var permState = com.example.core.network.PermissionCheckState.READ_VERIFIED_WRITE_UNTESTED
                var errorCat = com.example.core.network.HealthErrorCategory.NONE
                var httpCode: Int? = 200
                var errFa = ""
                var errEn = ""
                var hintFa = "دسترسی خواندن API تأیید شد. مجوز نوشتن در این بررسی تست نمی‌شود تا هیچ داده‌ای در فروشگاه تغییر نکند."
                var hintEn = "Read access to the REST API succeeded. Write permissions are intentionally not tested to avoid modifying store data."

                when (val settingsRes = safeGetCall(maxRetries = 0) { api.getGeneralSettings() }) {
                    is AppResult.Success -> Unit
                    is AppResult.Error -> {
                        if (settingsRes.error.httpCode == 403) {
                            status = com.example.core.network.ConnectionHealthStatus.LIMITED
                            permState = com.example.core.network.PermissionCheckState.READ_RESTRICTED
                            errorCat = com.example.core.network.HealthErrorCategory.HTTP_403_FORBIDDEN_OR_FIREWALL
                            httpCode = 403
                            errFa = "خواندن محصولات موفق بود، اما دسترسی به تنظیمات عمومی رد شد (۴۰۳)."
                            errEn = "Products read succeeded, but access to general settings was forbidden (HTTP 403)."
                            hintFa = "ممکن است مجوز کلید API محدود باشد یا فایروال سرور مسیر settings/general را مسدود کرده باشد."
                            hintEn = "Your API key may have limited permissions or a server firewall may block settings/general."
                        }
                    }
                }

                val snap = existing.copy(
                    storeId = store.id,
                    status = status,
                    internetAvailable = true,
                    apiAvailable = com.example.core.network.CheckState.AVAILABLE,
                    authStatus = com.example.core.network.AuthCheckState.AUTHENTICATED,
                    permissionStatus = permState,
                    responseTimeMs = elapsedMs,
                    lastApiSuccessAt = now,
                    lastHttpCode = httpCode,
                    errorCategory = errorCat,
                    sanitizedErrorFa = errFa,
                    sanitizedErrorEn = errEn,
                    hintFa = hintFa,
                    hintEn = hintEn,
                    checkedAt = now,
                )
                healthStore?.save(snap)
                snap
            }
        }
    }

    suspend fun refreshStoreFavicon(store: StoreConnection): String = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnlineNow()) return@withContext store.faviconUrl
        val found = runCatching {
            com.example.core.network.FaviconFetcher.discoverFaviconUrl(store.baseUrl)
        }.getOrDefault("")
        if (found.isNotBlank() && found != store.faviconUrl) {
            credentialStore.updateFaviconUrl(store.id, found)
        }
        found.ifBlank { store.faviconUrl }
    }

    // ---------------- Dashboard ----------------
    suspend fun loadDashboard(
        store: StoreConnection,
        filter: DateRangeFilter,
        calendarType: CalendarType,
        language: AppLanguage,
        lowStockThreshold: Int,
        customStart: java.time.LocalDate? = null,
        customEnd: java.time.LocalDate? = null,
    ): AppResult<DashboardMetrics> = withContext(Dispatchers.IO) {
        val zoneId = runCatching { ZoneId.of(store.timezone) }.getOrDefault(ZoneId.systemDefault())
        if (!networkMonitor.isOnlineNow()) {
            val cachedOrders = getCachedOrders(store.id)
            val cachedProducts = getCachedProducts(store.id)
            val cachedCustomers = getCachedCustomers(store.id)
            val outCount = cachedProducts.count { it.stockStatus == "outofstock" }
            val lowCount = cachedProducts.count {
                it.manageStock && it.stockQuantity != null && it.stockQuantity in 1..lowStockThreshold
            }
            return@withContext AppResult.Success(
                AnalyticsCalculator.computeDashboard(
                    orders = cachedOrders,
                    productsCount = cachedProducts.size,
                    outOfStockCount = outCount,
                    lowStockCount = lowCount,
                    customersCount = cachedCustomers.size,
                    filter = filter,
                    zoneId = zoneId,
                    calendarType = calendarType,
                    language = language,
                    customStart = customStart,
                    customEnd = customEnd,
                    fromCache = true,
                    lastUpdatedAt = store.lastSyncTimestamp,
                )
            )
        }

        val api = apiFor(store)
        // Run independent lightweight requests in parallel for faster dashboard load
        val (ordersRes, productsTotalsRes, customersTotalsRes, productsRes) = coroutineScope {
            val ordersDef = async { safeGetCall { api.getOrders(page = 1, perPage = 100, status = "any") } }
            val prodTotalsDef = async { safeGetCall(maxRetries = 0) { api.getProductTotals() } }
            val custTotalsDef = async { safeGetCall(maxRetries = 0) { api.getCustomerTotals() } }
            val prodDef = async { safeGetCall(maxRetries = 0) { api.getProducts(page = 1, perPage = 50) } }
            Quad(ordersDef.await(), prodTotalsDef.await(), custTotalsDef.await(), prodDef.await())
        }

        if (ordersRes is AppResult.Error) {
            val cachedOrders = getCachedOrders(store.id)
            if (cachedOrders.isNotEmpty()) {
                val cachedProducts = getCachedProducts(store.id)
                return@withContext AppResult.Success(
                    AnalyticsCalculator.computeDashboard(
                        orders = cachedOrders,
                        productsCount = cachedProducts.size,
                        outOfStockCount = cachedProducts.count { it.stockStatus == "outofstock" },
                        lowStockCount = cachedProducts.count {
                            it.manageStock && it.stockQuantity != null && it.stockQuantity in 1..lowStockThreshold
                        },
                        customersCount = getCachedCustomers(store.id).size,
                        filter = filter,
                        zoneId = zoneId,
                        calendarType = calendarType,
                        language = language,
                        customStart = customStart,
                        customEnd = customEnd,
                        fromCache = true,
                        lastUpdatedAt = store.lastSyncTimestamp,
                    )
                )
            }
            return@withContext ordersRes
        }

        val orderDtos = (ordersRes as AppResult.Success).data
        cacheOrders(store.id, orderDtos)
        val orders = orderDtos.map { it.toDomain() }

        val productsList = if (productsRes is AppResult.Success) {
            cacheProducts(store.id, productsRes.data)
            productsRes.data.map { it.toDomain() }
        } else {
            getCachedProducts(store.id)
        }

        val productsCount = when {
            productsTotalsRes is AppResult.Success -> productsTotalsRes.data.sumOf { it.total ?: 0 }
            productsRes is AppResult.Success && productsRes.totalItems > 0 -> productsRes.totalItems
            else -> productsList.size
        }
        val customersCount = when {
            customersTotalsRes is AppResult.Success -> customersTotalsRes.data.sumOf { it.total ?: 0 }
            else -> getCachedCustomers(store.id).size
        }
        val outOfStock = productsList.count { it.stockStatus == "outofstock" }
        val lowStock = productsList.count {
            it.manageStock && it.stockQuantity != null && it.stockQuantity in 1..lowStockThreshold
        }

        val now = System.currentTimeMillis()
        snapshots[store.id] = StoreSnapshot(
            orders = orders,
            products = productsList,
            productsCount = productsCount,
            customersCount = customersCount,
            lowStockThreshold = lowStockThreshold,
            fetchedAtMs = now,
        )
        credentialStore.updateLastSync(store.id, now)
        healthStore?.recordSyncSuccess(store.id, now)

        AppResult.Success(
            AnalyticsCalculator.computeDashboard(
                orders = orders,
                productsCount = productsCount,
                outOfStockCount = outOfStock,
                lowStockCount = lowStock,
                customersCount = customersCount,
                filter = filter,
                zoneId = zoneId,
                calendarType = calendarType,
                language = language,
                customStart = customStart,
                customEnd = customEnd,
                fromCache = false,
                lastUpdatedAt = now,
            )
        )
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    // ---------------- Order Statuses (including Custom Plugin Statuses) ----------------
    suspend fun getOrderStatuses(store: StoreConnection, isFa: Boolean): AppResult<List<OrderStatusOption>> =
        withContext(Dispatchers.IO) {
            val cachedSlugs = getCachedOrders(store.id).map { it.status }
            if (!networkMonitor.isOnlineNow()) {
                return@withContext AppResult.Success(
                    OrderStatusHelper.mergeStatuses(emptyList(), cachedSlugs, isFa)
                )
            }
            when (val res = safeGetCall(maxRetries = 1) { apiFor(store).getOrderTotals() }) {
                is AppResult.Success -> {
                    val remote = res.data.mapNotNull { item ->
                        val slug = item.slug?.trim().orEmpty()
                        if (slug.isBlank()) return@mapNotNull null
                        val normalized = OrderStatusHelper.normalizeSlug(slug)
                        OrderStatusOption(
                            slug = normalized,
                            label = item.name?.trim().orEmpty().ifBlank { OrderStatusHelper.humanizeSlug(normalized) },
                            count = item.total ?: 0,
                            isCustom = normalized !in OrderStatusHelper.standardSlugs,
                        )
                    }
                    AppResult.Success(OrderStatusHelper.mergeStatuses(remote, cachedSlugs, isFa))
                }
                is AppResult.Error -> {
                    // Fallback gracefully to standard + statuses discovered on cached orders
                    AppResult.Success(OrderStatusHelper.mergeStatuses(emptyList(), cachedSlugs, isFa))
                }
            }
        }

    // ---------------- Orders ----------------
    suspend fun getOrders(
        store: StoreConnection,
        page: Int = 1,
        perPage: Int = 20,
        status: String? = null,
        search: String? = null,
        customerId: Long? = null,
        orderBy: String = "date",
        orderDir: String = "desc",
        after: String? = null,
        before: String? = null,
    ): AppResult<List<Order>> = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnlineNow()) {
            val cached = getCachedOrders(store.id)
                .filter { status.isNullOrBlank() || status == "any" || it.status == status }
                .filter { search.isNullOrBlank() || it.number.contains(search, true) || it.customerDisplayName.contains(search, true) }
            return@withContext AppResult.Success(cached, totalItems = cached.size, totalPages = 1)
        }
        val api = apiFor(store)
        when (
            val res = safeGetCall {
                api.getOrders(
                    page = page,
                    perPage = perPage,
                    status = status?.takeIf { it.isNotBlank() && it != "any" },
                    search = search?.takeIf { it.isNotBlank() },
                    after = after,
                    before = before,
                    customerId = customerId,
                    orderBy = orderBy,
                    order = orderDir,
                )
            }
        ) {
            is AppResult.Success -> {
                if (page == 1 && search.isNullOrBlank() && customerId == null) {
                    cacheOrders(store.id, res.data)
                }
                AppResult.Success(res.data.map { it.toDomain() }, res.totalItems, res.totalPages)
            }
            is AppResult.Error -> res
        }
    }

    suspend fun getOrder(store: StoreConnection, id: Long): AppResult<Order> = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnlineNow()) {
            val cached = getCachedOrder(store.id, id)
            return@withContext if (cached != null) AppResult.Success(cached) else AppResult.Error(AppError.NoInternet())
        }
        when (val res = safeGetCall { apiFor(store).getOrder(id) }) {
            is AppResult.Success -> {
                cacheOrders(store.id, listOf(res.data))
                healthStore?.recordApiSuccess(store.id)
                AppResult.Success(res.data.toDomain())
            }
            is AppResult.Error -> {
                healthStore?.recordSyncFailure(store.id, res.error, store.baseUrl)
                res
            }
        }
    }

    suspend fun getOrderNotes(store: StoreConnection, orderId: Long): AppResult<List<OrderNote>> =
        withContext(Dispatchers.IO) {
            when (val res = safeGetCall { apiFor(store).getOrderNotes(orderId) }) {
                is AppResult.Success -> AppResult.Success(res.data.map { it.toDomain() })
                is AppResult.Error -> res
            }
        }

    suspend fun addOrderNote(
        store: StoreConnection,
        orderId: Long,
        note: String,
        customerNote: Boolean,
    ): AppResult<OrderNote> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        val payload = mapOf("note" to note, "customer_note" to customerNote)
        when (val res = safeWriteCall { apiFor(store).createOrderNote(orderId, payload) }) {
            is AppResult.Success -> AppResult.Success(res.data.toDomain())
            is AppResult.Error -> res
        }
    }

    suspend fun updateOrderStatus(
        store: StoreConnection,
        orderId: Long,
        newStatus: String,
    ): AppResult<Order> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        val payload = mapOf("status" to newStatus)
        when (val res = safeWriteCall { apiFor(store).updateOrder(orderId, payload) }) {
            is AppResult.Success -> {
                cacheOrders(store.id, listOf(res.data))
                AppResult.Success(res.data.toDomain())
            }
            is AppResult.Error -> res
        }
    }

    suspend fun createOrder(
        store: StoreConnection,
        firstName: String,
        lastName: String,
        email: String,
        phone: String,
        address1: String,
        city: String,
        productId: Long,
        quantity: Int,
        status: String,
        customerNote: String,
    ): AppResult<Order> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        val payload = mapOf<String, Any?>(
            "status" to status,
            "customer_note" to customerNote,
            "billing" to mapOf(
                "first_name" to firstName,
                "last_name" to lastName,
                "email" to email,
                "phone" to phone,
                "address_1" to address1,
                "city" to city,
            ),
            "shipping" to mapOf(
                "first_name" to firstName,
                "last_name" to lastName,
                "address_1" to address1,
                "city" to city,
            ),
            "line_items" to listOf(
                mapOf("product_id" to productId, "quantity" to quantity)
            ),
        )
        when (val res = safeWriteCall { apiFor(store).createOrder(payload) }) {
            is AppResult.Success -> AppResult.Success(res.data.toDomain())
            is AppResult.Error -> res
        }
    }

    suspend fun createOrderRefund(
        store: StoreConnection,
        orderId: Long,
        amount: String,
        reason: String,
        apiRefund: Boolean,
    ): AppResult<OrderRefundSummary> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        val payload = mapOf(
            "amount" to amount,
            "reason" to reason,
            "api_refund" to apiRefund,
        )
        when (val res = safeWriteCall { apiFor(store).createOrderRefund(orderId, payload) }) {
            is AppResult.Success -> AppResult.Success(
                OrderRefundSummary(
                    id = res.data.id ?: 0L,
                    reason = res.data.reason.orEmpty(),
                    total = com.example.core.common.CurrencyFormatter.parseAmount(res.data.total).abs(),
                )
            )
            is AppResult.Error -> res
        }
    }

    suspend fun deleteOrder(store: StoreConnection, orderId: Long): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            requireOnline()?.let { return@withContext AppResult.Error(it) }
            when (val res = safeWriteCall { apiFor(store).deleteOrder(orderId, force = false) }) {
                is AppResult.Success -> AppResult.Success(Unit)
                is AppResult.Error -> res
            }
        }

    // ---------------- Products ----------------
    suspend fun getProducts(
        store: StoreConnection,
        page: Int = 1,
        perPage: Int = 20,
        search: String? = null,
        sku: String? = null,
        categoryId: Long? = null,
        status: String? = null,
        stockStatus: String? = null,
        orderBy: String = "date",
        orderDir: String = "desc",
    ): AppResult<List<Product>> = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnlineNow()) {
            val cached = getCachedProducts(store.id)
                .filter { search.isNullOrBlank() || it.name.contains(search, true) || it.sku.contains(search, true) }
                .filter { sku.isNullOrBlank() || it.sku.equals(sku, true) }
                .filter { stockStatus.isNullOrBlank() || it.stockStatus == stockStatus }
                .filter { status.isNullOrBlank() || status == "any" || it.status == status }
            return@withContext AppResult.Success(cached, totalItems = cached.size, totalPages = 1)
        }
        when (
            val res = safeGetCall {
                apiFor(store).getProducts(
                    page = page,
                    perPage = perPage,
                    search = search?.takeIf { it.isNotBlank() },
                    sku = sku?.takeIf { it.isNotBlank() },
                    categoryId = categoryId,
                    status = status?.takeIf { it.isNotBlank() && it != "any" },
                    stockStatus = stockStatus?.takeIf { it.isNotBlank() },
                    orderBy = orderBy,
                    order = orderDir,
                )
            }
        ) {
            is AppResult.Success -> {
                if (page == 1 && search.isNullOrBlank() && sku.isNullOrBlank() && categoryId == null) {
                    cacheProducts(store.id, res.data)
                }
                AppResult.Success(res.data.map { it.toDomain() }, res.totalItems, res.totalPages)
            }
            is AppResult.Error -> res
        }
    }

    suspend fun getProduct(store: StoreConnection, id: Long): AppResult<Product> =
        withContext(Dispatchers.IO) {
            if (!networkMonitor.isOnlineNow()) {
                val cached = getCachedProduct(store.id, id)
                return@withContext if (cached != null) AppResult.Success(cached) else AppResult.Error(AppError.NoInternet())
            }
            when (val res = safeGetCall { apiFor(store).getProduct(id) }) {
                is AppResult.Success -> {
                    cacheProducts(store.id, listOf(res.data))
                    healthStore?.recordApiSuccess(store.id)
                    AppResult.Success(res.data.toDomain())
                }
                is AppResult.Error -> res
            }
        }

    suspend fun saveProduct(
        store: StoreConnection,
        productId: Long?,
        payload: Map<String, Any?>,
    ): AppResult<Product> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        val api = apiFor(store)
        val res = if (productId == null || productId == 0L) {
            safeWriteCall { api.createProduct(payload) }
        } else {
            safeWriteCall { api.updateProduct(productId, payload) }
        }
        when (res) {
            is AppResult.Success -> {
                cacheProducts(store.id, listOf(res.data))
                AppResult.Success(res.data.toDomain())
            }
            is AppResult.Error -> res
        }
    }

    suspend fun deleteProduct(store: StoreConnection, productId: Long): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            requireOnline()?.let { return@withContext AppResult.Error(it) }
            when (val res = safeWriteCall { apiFor(store).deleteProduct(productId, force = false) }) {
                is AppResult.Success -> AppResult.Success(Unit)
                is AppResult.Error -> res
            }
        }

    suspend fun batchUpdateStock(
        store: StoreConnection,
        updates: List<Map<String, Any?>>,
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        val payload = mapOf("update" to updates)
        when (val res = safeWriteCall { apiFor(store).batchUpdateProducts(payload) }) {
            is AppResult.Success -> AppResult.Success(updates.size)
            is AppResult.Error -> res
        }
    }

    suspend fun getVariations(store: StoreConnection, productId: Long): AppResult<List<ProductVariation>> =
        withContext(Dispatchers.IO) {
            when (val res = safeGetCall { apiFor(store).getVariations(productId) }) {
                is AppResult.Success -> AppResult.Success(res.data.map { it.toDomain() })
                is AppResult.Error -> res
            }
        }

    suspend fun saveVariation(
        store: StoreConnection,
        productId: Long,
        variationId: Long?,
        payload: Map<String, Any?>,
    ): AppResult<ProductVariation> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        val api = apiFor(store)
        val res = if (variationId == null || variationId == 0L) {
            safeWriteCall { api.createVariation(productId, payload) }
        } else {
            safeWriteCall { api.updateVariation(productId, variationId, payload) }
        }
        when (res) {
            is AppResult.Success -> AppResult.Success(res.data.toDomain())
            is AppResult.Error -> res
        }
    }

    suspend fun deleteVariation(store: StoreConnection, productId: Long, variationId: Long): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            requireOnline()?.let { return@withContext AppResult.Error(it) }
            when (val res = safeWriteCall { apiFor(store).deleteVariation(productId, variationId, force = true) }) {
                is AppResult.Success -> AppResult.Success(Unit)
                is AppResult.Error -> res
            }
        }

    // ---------------- Optional WordPress Media Upload ----------------
    suspend fun uploadImageToWordPress(
        store: StoreConnection,
        jpegBytes: ByteArray,
        fileName: String,
    ): AppResult<ProductImage> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        if (!store.canUploadWpMedia) {
            return@withContext AppResult.Error(
                AppError.Http(
                    401,
                    serverMessage = "برای آپلود مستقیم تصویر، نام کاربری و رمز برنامه وردپرس (Application Password) را در تنظیمات فروشگاه ثبت کنید.",
                )
            )
        }
        val mediaApi = WooNetworkFactory.createWpMediaApi(store)
        val body = jpegBytes.toRequestBody("image/jpeg".toMediaType())
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        when (val res = safeWriteCall { mediaApi.uploadMedia("attachment; filename=\"$safeName\"", body) }) {
            is AppResult.Success -> AppResult.Success(
                ProductImage(id = res.data.id, src = res.data.sourceUrl.orEmpty(), name = safeName)
            )
            is AppResult.Error -> res
        }
    }

    // ---------------- Categories, Reviews, Shipping Classes ----------------
    suspend fun getCategories(store: StoreConnection): AppResult<List<ProductCategory>> =
        withContext(Dispatchers.IO) {
            when (val res = safeGetCall { apiFor(store).getCategories() }) {
                is AppResult.Success -> AppResult.Success(res.data.map { it.toDomain() })
                is AppResult.Error -> res
            }
        }

    suspend fun createCategory(
        store: StoreConnection,
        name: String,
        description: String,
    ): AppResult<ProductCategory> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        when (val res = safeWriteCall { apiFor(store).createCategory(mapOf("name" to name, "description" to description)) }) {
            is AppResult.Success -> AppResult.Success(res.data.toDomain())
            is AppResult.Error -> res
        }
    }

    suspend fun deleteCategory(store: StoreConnection, id: Long): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            requireOnline()?.let { return@withContext AppResult.Error(it) }
            when (val res = safeWriteCall { apiFor(store).deleteCategory(id) }) {
                is AppResult.Success -> AppResult.Success(Unit)
                is AppResult.Error -> res
            }
        }

    suspend fun getReviews(store: StoreConnection, status: String? = null): AppResult<List<ProductReview>> =
        withContext(Dispatchers.IO) {
            when (val res = safeGetCall { apiFor(store).getReviews(status = status) }) {
                is AppResult.Success -> AppResult.Success(res.data.map { it.toDomain() })
                is AppResult.Error -> res
            }
        }

    suspend fun updateReviewStatus(store: StoreConnection, id: Long, status: String): AppResult<ProductReview> =
        withContext(Dispatchers.IO) {
            requireOnline()?.let { return@withContext AppResult.Error(it) }
            when (val res = safeWriteCall { apiFor(store).updateReview(id, mapOf("status" to status)) }) {
                is AppResult.Success -> AppResult.Success(res.data.toDomain())
                is AppResult.Error -> res
            }
        }

    suspend fun deleteReview(store: StoreConnection, id: Long): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            requireOnline()?.let { return@withContext AppResult.Error(it) }
            when (val res = safeWriteCall { apiFor(store).deleteReview(id) }) {
                is AppResult.Success -> AppResult.Success(Unit)
                is AppResult.Error -> res
            }
        }

    suspend fun getShippingClasses(store: StoreConnection): AppResult<List<ShippingClass>> =
        withContext(Dispatchers.IO) {
            when (val res = safeGetCall { apiFor(store).getShippingClasses() }) {
                is AppResult.Success -> AppResult.Success(res.data.map { it.toDomain() })
                is AppResult.Error -> res
            }
        }

    suspend fun getSystemInfo(store: StoreConnection): AppResult<StoreSystemInfo> =
        withContext(Dispatchers.IO) {
            when (val res = safeGetCall { apiFor(store).getSystemStatus() }) {
                is AppResult.Success -> {
                    val env = res.data.environment
                    AppResult.Success(
                        StoreSystemInfo(
                            wcVersion = env?.version.orEmpty(),
                            wpVersion = env?.wpVersion.orEmpty(),
                            phpVersion = env?.phpVersion.orEmpty(),
                            serverSoftware = env?.serverInfo.orEmpty(),
                            memoryLimit = env?.wpMemoryLimit?.let { "${it / (1024 * 1024)} MB" }.orEmpty(),
                            httpsEnabled = store.baseUrl.startsWith("https://"),
                            timezone = env?.defaultTimezone ?: store.timezone,
                            currencyCode = store.currencyCode,
                        )
                    )
                }
                is AppResult.Error -> res
            }
        }

    // ---------------- Customers ----------------
    suspend fun getCustomers(
        store: StoreConnection,
        page: Int = 1,
        perPage: Int = 20,
        search: String? = null,
    ): AppResult<List<Customer>> = withContext(Dispatchers.IO) {
        val knownOrders = (snapshots[store.id]?.orders.orEmpty() + getCachedOrders(store.id)).distinctBy { it.id }
        if (!networkMonitor.isOnlineNow()) {
            val cached = getCachedCustomers(store.id)
                .filter { search.isNullOrBlank() || it.fullName.contains(search, true) || it.email.contains(search, true) }
            val enriched = CustomerSpendEnricher.enrichCustomers(cached, knownOrders)
            return@withContext AppResult.Success(enriched, totalItems = enriched.size, totalPages = 1)
        }
        when (val res = safeGetCall { apiFor(store).getCustomers(page = page, perPage = perPage, search = search?.takeIf { it.isNotBlank() }) }) {
            is AppResult.Success -> {
                if (page == 1 && search.isNullOrBlank()) cacheCustomers(store.id, res.data)
                val enriched = CustomerSpendEnricher.enrichCustomers(res.data.map { it.toDomain() }, knownOrders)
                AppResult.Success(enriched, res.totalItems, res.totalPages)
            }
            is AppResult.Error -> {
                val cached = getCachedCustomers(store.id)
                if (cached.isNotEmpty() && page == 1 && search.isNullOrBlank()) {
                    val enriched = CustomerSpendEnricher.enrichCustomers(cached, knownOrders)
                    AppResult.Success(enriched, totalItems = enriched.size, totalPages = 1)
                } else res
            }
        }
    }

    suspend fun saveCustomer(
        store: StoreConnection,
        customerId: Long?,
        payload: Map<String, Any?>,
    ): AppResult<Customer> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        val api = apiFor(store)
        val res = if (customerId == null || customerId == 0L) {
            safeWriteCall { api.createCustomer(payload) }
        } else {
            safeWriteCall { api.updateCustomer(customerId, payload) }
        }
        when (res) {
            is AppResult.Success -> {
                cacheCustomers(store.id, listOf(res.data))
                AppResult.Success(res.data.toDomain())
            }
            is AppResult.Error -> res
        }
    }

    suspend fun deleteCustomer(store: StoreConnection, customerId: Long): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            requireOnline()?.let { return@withContext AppResult.Error(it) }
            when (val res = safeWriteCall { apiFor(store).deleteCustomer(customerId, force = true) }) {
                is AppResult.Success -> AppResult.Success(Unit)
                is AppResult.Error -> res
            }
        }

    // ---------------- Coupons ----------------
    suspend fun getCoupons(store: StoreConnection, search: String? = null): AppResult<List<Coupon>> =
        withContext(Dispatchers.IO) {
            when (val res = safeGetCall { apiFor(store).getCoupons(search = search?.takeIf { it.isNotBlank() }) }) {
                is AppResult.Success -> AppResult.Success(res.data.map { it.toDomain() }, res.totalItems, res.totalPages)
                is AppResult.Error -> res
            }
        }

    suspend fun saveCoupon(
        store: StoreConnection,
        couponId: Long?,
        payload: Map<String, Any?>,
    ): AppResult<Coupon> = withContext(Dispatchers.IO) {
        requireOnline()?.let { return@withContext AppResult.Error(it) }
        val api = apiFor(store)
        val res = if (couponId == null || couponId == 0L) {
            safeWriteCall { api.createCoupon(payload) }
        } else {
            safeWriteCall { api.updateCoupon(couponId, payload) }
        }
        when (res) {
            is AppResult.Success -> AppResult.Success(res.data.toDomain())
            is AppResult.Error -> res
        }
    }

    suspend fun deleteCoupon(store: StoreConnection, couponId: Long): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            requireOnline()?.let { return@withContext AppResult.Error(it) }
            when (val res = safeWriteCall { apiFor(store).deleteCoupon(couponId, force = true) }) {
                is AppResult.Success -> AppResult.Success(Unit)
                is AppResult.Error -> res
            }
        }

    // ---------------- Cache Helpers ----------------
    suspend fun clearStoreCache(storeId: String) = withContext(Dispatchers.IO) {
        snapshots.remove(storeId)
        WooNetworkFactory.clearApiCache()
        healthStore?.delete(storeId)
        cacheDao.clearOrders(storeId)
        cacheDao.clearProducts(storeId)
        cacheDao.clearCustomers(storeId)
        cacheDao.clearReports(storeId)
        cacheDao.clearNotified(storeId)
    }

    suspend fun getCachedOrder(storeId: String, orderId: Long): Order? = withContext(Dispatchers.IO) {
        snapshots[storeId]?.orders?.firstOrNull { it.id == orderId }
            ?: getCachedOrders(storeId).firstOrNull { it.id == orderId }
    }

    suspend fun getCachedProduct(storeId: String, productId: Long): Product? = withContext(Dispatchers.IO) {
        snapshots[storeId]?.products?.firstOrNull { it.id == productId }
            ?: getCachedProducts(storeId).firstOrNull { it.id == productId }
    }

    suspend fun getCachedOrders(storeId: String): List<Order> = withContext(Dispatchers.IO) {
        cacheDao.getOrders(storeId).mapNotNull {
            runCatching { orderAdapter.fromJson(it.jsonPayload)?.toDomain() }.getOrNull()
        }
    }

    private suspend fun getCachedProducts(storeId: String): List<Product> =
        cacheDao.getProducts(storeId).mapNotNull {
            runCatching { productAdapter.fromJson(it.jsonPayload)?.toDomain() }.getOrNull()
        }

    private suspend fun getCachedCustomers(storeId: String): List<Customer> =
        cacheDao.getCustomers(storeId).mapNotNull {
            runCatching { customerAdapter.fromJson(it.jsonPayload)?.toDomain() }.getOrNull()
        }

    private suspend fun cacheOrders(storeId: String, dtos: List<OrderDto>) {
        val now = System.currentTimeMillis()
        cacheDao.upsertOrders(dtos.map { dto ->
            CachedOrderEntity(
                storeId = storeId,
                orderId = dto.id,
                number = dto.number ?: dto.id.toString(),
                status = dto.status ?: "pending",
                dateCreated = dto.dateCreated.orEmpty(),
                total = dto.total.orEmpty(),
                customerName = "${dto.billing?.firstName.orEmpty()} ${dto.billing?.lastName.orEmpty()}".trim(),
                jsonPayload = orderAdapter.toJson(dto),
                cachedAt = now,
            )
        })
    }

    private suspend fun cacheProducts(storeId: String, dtos: List<ProductDto>) {
        val now = System.currentTimeMillis()
        cacheDao.upsertProducts(dtos.map { dto ->
            CachedProductEntity(
                storeId = storeId,
                productId = dto.id,
                name = dto.name.orEmpty(),
                sku = dto.sku.orEmpty(),
                status = dto.status ?: "publish",
                stockStatus = dto.stockStatus ?: "instock",
                stockQuantity = dto.stockQuantity,
                jsonPayload = productAdapter.toJson(dto),
                cachedAt = now,
            )
        })
    }

    private suspend fun cacheCustomers(storeId: String, dtos: List<CustomerDto>) {
        val now = System.currentTimeMillis()
        cacheDao.upsertCustomers(dtos.map { dto ->
            CachedCustomerEntity(
                storeId = storeId,
                customerId = dto.id,
                displayName = "${dto.firstName.orEmpty()} ${dto.lastName.orEmpty()}".trim().ifBlank { dto.username.orEmpty() },
                email = dto.email.orEmpty(),
                jsonPayload = customerAdapter.toJson(dto),
                cachedAt = now,
            )
        })
    }
}
