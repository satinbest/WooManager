package com.example.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.BuildConfig
import com.example.core.common.AppError
import com.example.core.common.AppResult
import com.example.core.common.UrlValidator
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.ThemeMode
import com.example.core.network.GitHubReleaseInfo
import com.example.core.network.GitHubUpdateChecker
import com.example.core.network.StoreHealthSnapshot
import com.example.core.network.UpdateCheckResult
import com.example.core.security.UserSettings
import com.example.domain.model.*
import com.example.feature.notifications.NotificationCategory
import com.example.feature.notifications.NotificationFilterState
import com.example.feature.notifications.NotificationReadFilter
import com.example.feature.notifications.NotificationRecord
import com.example.feature.notifications.NotificationRouter
import com.example.feature.notifications.NotificationTarget
import com.example.feature.notifications.NotificationType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate

data class AuthUiState(
    val isConnecting: Boolean = false,
    val error: AppError? = null,
    val urlError: String? = null,
    val editingStore: StoreConnection? = null,
)

data class ListUiState<T>(
    val items: List<T> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: AppError? = null,
    val page: Int = 1,
    val totalPages: Int = 1,
    val totalItems: Int = 0,
    val searchQuery: String = "",
    val statusFilter: String = "any",
    val stockFilter: String = "",
    val categoryFilter: Long? = null,
    val sortBy: String = "date",
    val sortDir: String = "desc",
    val lastUpdatedAt: Long = 0L,
)

data class DashboardUiState(
    val metrics: DashboardMetrics = DashboardMetrics(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: AppError? = null,
    val selectedRange: DateRangeFilter = DateRangeFilter.LAST_7_DAYS,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
)

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val availableRelease: GitHubReleaseInfo? = null,
    val releaseWithoutApk: GitHubReleaseInfo? = null,
    val upToDateTag: String? = null,
    val errorMessage: String? = null,
    val errorKind: com.example.core.network.UpdateErrorKind? = null,
    val bellAnimationTriggerTag: String? = null,
    val isStartingDownload: Boolean = false,
    val downloadProgress: com.example.core.common.ExternalActions.DownloadProgressSnapshot =
        com.example.core.common.ExternalActions.DownloadProgressSnapshot(),
)

class WooAppViewModel(
    val container: AppContainer,
    private val savedStateHandle: SavedStateHandle? = null,
) : ViewModel() {
    val settings: StateFlow<UserSettings> = container.preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val stores: StateFlow<List<StoreConnection>> = container.credentialStore.storesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, container.credentialStore.getAll())

    val isOnline: StateFlow<Boolean> = container.networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.Eagerly, container.networkMonitor.isOnlineNow())

    val activeStore: StateFlow<StoreConnection?> = combine(stores, settings) { list, prefs ->
        list.firstOrNull { it.id == prefs.activeStoreId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, container.credentialStore.getAll().firstOrNull())

    private val _isSettingsLoaded = MutableStateFlow(false)
    val isSettingsLoaded: StateFlow<Boolean> = _isSettingsLoaded.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _dashboardState = MutableStateFlow(DashboardUiState())
    val dashboardState: StateFlow<DashboardUiState> = _dashboardState.asStateFlow()

    private val _ordersState = MutableStateFlow(ListUiState<Order>())
    val ordersState: StateFlow<ListUiState<Order>> = _ordersState.asStateFlow()

    private val _productsState = MutableStateFlow(ListUiState<Product>())
    val productsState: StateFlow<ListUiState<Product>> = _productsState.asStateFlow()

    private val _customersState = MutableStateFlow(ListUiState<Customer>())
    val customersState: StateFlow<ListUiState<Customer>> = _customersState.asStateFlow()

    private val _couponsState = MutableStateFlow(ListUiState<Coupon>())
    val couponsState: StateFlow<ListUiState<Coupon>> = _couponsState.asStateFlow()

    private val _categories = MutableStateFlow<List<ProductCategory>>(emptyList())
    val categories: StateFlow<List<ProductCategory>> = _categories.asStateFlow()

    private val _categoriesState = MutableStateFlow(ListUiState<ProductCategory>())
    val categoriesState: StateFlow<ListUiState<ProductCategory>> = _categoriesState.asStateFlow()

    private val _reviewsState = MutableStateFlow(ListUiState<ProductReview>())
    val reviewsState: StateFlow<ListUiState<ProductReview>> = _reviewsState.asStateFlow()

    private val _shippingClasses = MutableStateFlow<List<ShippingClass>>(emptyList())
    val shippingClasses: StateFlow<List<ShippingClass>> = _shippingClasses.asStateFlow()

    private val _systemInfo = MutableStateFlow<StoreSystemInfo?>(null)
    val systemInfo: StateFlow<StoreSystemInfo?> = _systemInfo.asStateFlow()

    private val _orderStatuses = MutableStateFlow(OrderStatusHelper.standardStatuses(isFa = true))
    val orderStatuses: StateFlow<List<OrderStatusOption>> = _orderStatuses.asStateFlow()

    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _pendingNotificationTarget = MutableStateFlow<NotificationTarget?>(restorePendingTarget())
    val pendingNotificationTarget: StateFlow<NotificationTarget?> = _pendingNotificationTarget.asStateFlow()

    private val _healthStates = MutableStateFlow<Map<String, StoreHealthSnapshot>>(emptyMap())
    val healthStates: StateFlow<Map<String, StoreHealthSnapshot>> = _healthStates.asStateFlow()

    private val _checkingHealthStores = MutableStateFlow<Set<String>>(emptySet())
    val checkingHealthStores: StateFlow<Set<String>> = _checkingHealthStores.asStateFlow()

    val notificationRecords: StateFlow<List<NotificationRecord>> =
        container.notificationRepository.allNotifications
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationCount: StateFlow<Int> =
        container.notificationRepository.unreadCount
            .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _notificationFilter = MutableStateFlow(restoreNotificationFilter())
    val notificationFilter: StateFlow<NotificationFilterState> = _notificationFilter.asStateFlow()

    private var lastHandledNotificationEventId: String? =
        savedStateHandle?.get<String>(KEY_LAST_NOTIF_EVENT_ID)

    private var orderSearchJob: Job? = null
    private var productSearchJob: Job? = null
    private var customerSearchJob: Job? = null

    private val lastFetchedAt = mutableMapOf<String, Long>()
    private val inFlightJobs = mutableMapOf<String, Job>()
    private val activeHealthJobs = mutableMapOf<String, Job>()

    private fun isFresh(key: String, ttlMs: Long): Boolean {
        val ts = lastFetchedAt[key] ?: return false
        return (System.currentTimeMillis() - ts) < ttlMs
    }

    private fun markFetched(key: String) {
        lastFetchedAt[key] = System.currentTimeMillis()
    }

    private fun isActiveStore(storeId: String): Boolean = activeStore.value?.id == storeId

    private fun requireWritePermission(store: StoreConnection): Boolean {
        if (store.canWrite) return true
        emitMessage(
            if (settings.value.language == AppLanguage.FA) {
                "دسترسی فروشگاه فقط‌خواندنی است؛ این تغییر مجاز نیست."
            } else {
                "Read-only store access; this change is not allowed."
            }
        )
        return false
    }

    private fun launchDedup(key: String, force: Boolean = false, block: suspend () -> Unit) {
        val existing = inFlightJobs[key]
        if (!force && existing != null && existing.isActive) return
        if (force) existing?.cancel()
        val job = viewModelScope.launch {
            try {
                block()
            } finally {
                if (inFlightJobs[key] == kotlin.coroutines.coroutineContext[Job]) {
                    inFlightJobs.remove(key)
                }
            }
        }
        inFlightJobs[key] = job
    }

    companion object {
        private const val DASHBOARD_TTL_MS = 3 * 60_000L
        private const val LIST_TTL_MS = 2 * 60_000L
        private const val META_TTL_MS = 10 * 60_000L

        private const val KEY_PENDING_TYPE = "wm_pending_type"
        private const val KEY_PENDING_STORE_ID = "wm_pending_store_id"
        private const val KEY_PENDING_ENTITY_ID = "wm_pending_entity_id"
        private const val KEY_PENDING_SECONDARY_ID = "wm_pending_secondary_id"
        private const val KEY_PENDING_EVENT_ID = "wm_pending_event_id"
        private const val KEY_PENDING_VERSION_TAG = "wm_pending_version_tag"
        private const val KEY_LAST_NOTIF_EVENT_ID = "wm_last_notif_event_id"

        private const val KEY_ORDER_SEARCH = "wm_order_search"
        private const val KEY_ORDER_STATUS = "wm_order_status"
        private const val KEY_ORDER_SORT_DIR = "wm_order_sort_dir"
        private const val KEY_PRODUCT_SEARCH = "wm_product_search"
        private const val KEY_PRODUCT_STATUS = "wm_product_status"
        private const val KEY_PRODUCT_STOCK = "wm_product_stock"
        private const val KEY_PRODUCT_SORT_DIR = "wm_product_sort_dir"
        private const val KEY_CUSTOMER_SEARCH = "wm_customer_search"
        private const val KEY_NOTIF_READ_FILTER = "wm_notif_read_filter"
        private const val KEY_NOTIF_STORE_FILTER = "wm_notif_store_filter"
        private const val KEY_NOTIF_CATEGORY_FILTER = "wm_notif_category_filter"
    }

    private fun restoreNotificationFilter(): NotificationFilterState {
        val h = savedStateHandle ?: return NotificationFilterState()
        val readFilter = runCatching {
            NotificationReadFilter.valueOf(h.get<String>(KEY_NOTIF_READ_FILTER) ?: NotificationReadFilter.ALL.name)
        }.getOrDefault(NotificationReadFilter.ALL)
        val storeId = h.get<String>(KEY_NOTIF_STORE_FILTER)?.takeIf { it.isNotBlank() }
        val category = NotificationCategory.fromWireValue(h.get<String>(KEY_NOTIF_CATEGORY_FILTER))
        return NotificationFilterState(readFilter = readFilter, storeId = storeId, category = category)
    }

    private fun restorePendingTarget(): NotificationTarget? {
        val h = savedStateHandle ?: return null
        val type = NotificationType.fromWireValue(h.get<String>(KEY_PENDING_TYPE)) ?: return null
        val storeId = h.get<String>(KEY_PENDING_STORE_ID)?.takeIf { it.isNotBlank() } ?: return null
        val entityId = h.get<Long>(KEY_PENDING_ENTITY_ID) ?: -1L
        val secondaryId = h.get<Long>(KEY_PENDING_SECONDARY_ID) ?: 0L
        val eventId = h.get<String>(KEY_PENDING_EVENT_ID).orEmpty()
        return when (type) {
            NotificationType.NEW_ORDER, NotificationType.ORDER_STATUS_CHANGE ->
                if (entityId <= 0L) null else NotificationTarget.OrderDetail(type, storeId, entityId, eventId)
            NotificationType.LOW_STOCK, NotificationType.OUT_OF_STOCK ->
                if (entityId <= 0L) null else NotificationTarget.ProductDetail(type, storeId, entityId, eventId)
            NotificationType.PRODUCT_REVIEW ->
                if (entityId <= 0L) null else NotificationTarget.ProductReview(type, storeId, entityId, secondaryId, eventId)
            NotificationType.STORE_CONNECTION_ERROR ->
                if (storeId == NotificationRouter.APP_SCOPE_STORE_ID) null
                else NotificationTarget.StoreHealth(type, storeId, eventId)
            NotificationType.APP_UPDATE_AVAILABLE -> {
                val versionTag = h.get<String>(KEY_PENDING_VERSION_TAG).orEmpty().trim()
                if (storeId != NotificationRouter.APP_SCOPE_STORE_ID || versionTag.isBlank()) null
                else NotificationTarget.AppUpdate(
                    type = type,
                    storeId = NotificationRouter.APP_SCOPE_STORE_ID,
                    versionTag = versionTag,
                    eventId = eventId,
                )
            }
        }
    }

    private fun persistPendingTarget(target: NotificationTarget?) {
        val h = savedStateHandle ?: return
        if (target == null) {
            h.remove<String>(KEY_PENDING_TYPE)
            h.remove<String>(KEY_PENDING_STORE_ID)
            h.remove<Long>(KEY_PENDING_ENTITY_ID)
            h.remove<Long>(KEY_PENDING_SECONDARY_ID)
            h.remove<String>(KEY_PENDING_EVENT_ID)
            h.remove<String>(KEY_PENDING_VERSION_TAG)
        } else {
            h[KEY_PENDING_TYPE] = target.type.wireValue
            h[KEY_PENDING_STORE_ID] = target.storeId
            h[KEY_PENDING_ENTITY_ID] = target.primaryEntityId
            h[KEY_PENDING_SECONDARY_ID] = (target as? NotificationTarget.ProductReview)?.productId ?: 0L
            h[KEY_PENDING_EVENT_ID] = target.eventId
            val vTag = (target as? NotificationTarget.AppUpdate)?.versionTag
            if (vTag.isNullOrBlank()) h.remove<String>(KEY_PENDING_VERSION_TAG)
            else h[KEY_PENDING_VERSION_TAG] = vTag
        }
    }

    /**
     * Queues a validated notification deep-link target. Safely preserves it across
     * biometric locking and process recreation without bypassing authentication.
     */
    fun enqueueNotificationTarget(target: NotificationTarget, allowRepeat: Boolean = false) {
        if (!allowRepeat && target.eventId.isNotBlank() && target.eventId == lastHandledNotificationEventId) {
            return
        }
        _pendingNotificationTarget.value = target
        persistPendingTarget(target)
    }

    fun consumeNotificationTarget(eventId: String? = null) {
        val resolved = eventId ?: _pendingNotificationTarget.value?.eventId
        if (!resolved.isNullOrBlank()) {
            lastHandledNotificationEventId = resolved
            savedStateHandle?.set(KEY_LAST_NOTIF_EVENT_ID, resolved)
        }
        _pendingNotificationTarget.value = null
        persistPendingTarget(null)
    }

    // ---- Notification Center Management ----

    fun setNotificationFilter(filter: NotificationFilterState) {
        _notificationFilter.value = filter
        savedStateHandle?.let { h ->
            h[KEY_NOTIF_READ_FILTER] = filter.readFilter.name
            if (filter.storeId.isNullOrBlank()) h.remove<String>(KEY_NOTIF_STORE_FILTER)
            else h[KEY_NOTIF_STORE_FILTER] = filter.storeId
            if (filter.category == null) h.remove<String>(KEY_NOTIF_CATEGORY_FILTER)
            else h[KEY_NOTIF_CATEGORY_FILTER] = filter.category.wireValue
        }
    }

    fun openNotificationFromCenter(record: NotificationRecord) {
        viewModelScope.launch {
            if (!record.isRead) {
                container.notificationRepository.markRead(record.id)
            }
            val target = record.toTarget()
            if (target == null) {
                val isFa = settings.value.language == AppLanguage.FA
                emitMessage(
                    if (isFa) "مقصد این اعلان نامعتبر یا در دسترس نیست."
                    else "This notification does not have a valid destination."
                )
            } else {
                // Uses the EXACT same centralized routing pipeline as Android system notifications.
                enqueueNotificationTarget(target, allowRepeat = true)
            }
        }
    }

    fun markNotificationRead(id: Long) {
        viewModelScope.launch { container.notificationRepository.markRead(id) }
    }

    fun markNotificationUnread(id: Long) {
        viewModelScope.launch { container.notificationRepository.markUnread(id) }
    }

    fun markNotificationReadByEvent(storeId: String, eventKey: String) {
        viewModelScope.launch { container.notificationRepository.markReadByEvent(storeId, eventKey) }
    }

    fun markNotificationsReadByIds(ids: List<Long>) {
        viewModelScope.launch { container.notificationRepository.markReadByIds(ids) }
    }

    fun markNotificationsUnreadByIds(ids: List<Long>) {
        viewModelScope.launch { container.notificationRepository.markUnreadByIds(ids) }
    }

    fun markAllNotificationsRead(storeId: String? = null) {
        viewModelScope.launch { container.notificationRepository.markAllRead(storeId) }
    }

    fun deleteNotification(id: Long, onDeleted: (NotificationRecord) -> Unit = {}) {
        viewModelScope.launch {
            val removed = container.notificationRepository.deleteById(id)
            if (removed != null) onDeleted(removed)
        }
    }

    fun deleteNotifications(ids: List<Long>, onDeleted: (List<NotificationRecord>) -> Unit = {}) {
        viewModelScope.launch {
            val removed = container.notificationRepository.deleteByIds(ids)
            if (removed.isNotEmpty()) onDeleted(removed)
        }
    }

    fun restoreNotifications(records: List<NotificationRecord>) {
        viewModelScope.launch { container.notificationRepository.restore(records) }
    }

    fun clearNotifications(storeId: String? = null) {
        viewModelScope.launch { container.notificationRepository.clearAll(storeId) }
    }

    fun setNotificationRetentionDays(days: Int) {
        viewModelScope.launch {
            container.preferences.setNotificationRetentionDays(days)
            if (days > 0) {
                container.notificationRepository.applyRetentionPolicy(days)
            }
        }
    }

    fun setNotificationCategoryEnabled(category: String, enabled: Boolean) {
        viewModelScope.launch { container.preferences.setNotificationCategoryEnabled(category, enabled) }
    }

    fun applyNotificationRetentionNow() {
        viewModelScope.launch {
            val days = settings.value.notificationRetentionDays
            if (days > 0) {
                container.notificationRepository.applyRetentionPolicy(days)
            }
        }
    }

    init {
        savedStateHandle?.let { h ->
            _ordersState.update {
                it.copy(
                    searchQuery = h.get<String>(KEY_ORDER_SEARCH).orEmpty(),
                    statusFilter = h.get<String>(KEY_ORDER_STATUS) ?: "any",
                    sortDir = h.get<String>(KEY_ORDER_SORT_DIR) ?: "desc",
                )
            }
            _productsState.update {
                it.copy(
                    searchQuery = h.get<String>(KEY_PRODUCT_SEARCH).orEmpty(),
                    statusFilter = h.get<String>(KEY_PRODUCT_STATUS) ?: "any",
                    stockFilter = h.get<String>(KEY_PRODUCT_STOCK).orEmpty(),
                    sortDir = h.get<String>(KEY_PRODUCT_SORT_DIR) ?: "desc",
                )
            }
            _customersState.update {
                it.copy(searchQuery = h.get<String>(KEY_CUSTOMER_SEARCH).orEmpty())
            }
        }
        viewModelScope.launch {
            // Read directly from DataStore flow (NOT StateFlow default initialValue) to prevent biometric lock bypass
            val loadedSettings = container.preferences.settingsFlow.first()
            _isUnlocked.value = !loadedSettings.biometricLockEnabled
            _orderStatuses.value = OrderStatusHelper.mergeStatuses(
                remote = _orderStatuses.value,
                extraOrderSlugs = emptyList(),
                isFa = loadedSettings.language == AppLanguage.FA,
            )
            _isSettingsLoaded.value = true

            // Hydrate last verified official release from cache (never drops info when offline/error).
            val cachedRelease = GitHubUpdateChecker.decodeCachedRelease(loadedSettings.cachedUpdateJson)
                ?.takeIf { GitHubUpdateChecker.isNewerVersion(it.tagName, BuildConfig.VERSION_NAME) }
            if (cachedRelease != null) {
                _updateState.update { it.copy(availableRelease = cachedRelease) }
            }

            // Ensure dedicated 24-hour periodic background update check matches user preference.
            com.example.feature.updates.AppUpdateScheduler.schedulePeriodicCheck(
                context = container.appContext,
                enabled = loadedSettings.autoCheckUpdates,
            )

            // Automatically check official GitHub Releases once per app launch when online (throttled).
            if (GitHubUpdateChecker.shouldRunLaunchAutoCheck(
                    autoCheckEnabled = loadedSettings.autoCheckUpdates,
                    isOnline = container.networkMonitor.isOnlineNow(),
                    lastCheckAtMs = loadedSettings.lastUpdateCheckAt,
                )
            ) {
                checkForAppUpdates(manual = false)
            }
        }
        viewModelScope.launch {
            var previousStoreId: String? = null
            activeStore.filterNotNull().distinctUntilChangedBy { it.id }.collect { store ->
                if (previousStoreId != null && previousStoreId != store.id) {
                    resetTransientStoreData()
                }
                previousStoreId = store.id
                loadHealthSnapshot(store.id)
                refreshAllForActiveStore()
                if (store.faviconUrl.isBlank()) {
                    viewModelScope.launch { container.repository.refreshStoreFavicon(store) }
                }
            }
        }
    }

    /**
     * Immediately clears transient UI state belonging to the previously selected store
     * and cancels its in-flight jobs so stale cross-store data is never rendered.
     */
    private fun resetTransientStoreData() {
        orderSearchJob?.cancel()
        productSearchJob?.cancel()
        customerSearchJob?.cancel()
        inFlightJobs.values.forEach { it.cancel() }
        inFlightJobs.clear()
        _dashboardState.value = DashboardUiState(selectedRange = _dashboardState.value.selectedRange)
        _ordersState.value = ListUiState(sortDir = _ordersState.value.sortDir)
        _productsState.value = ListUiState(sortDir = _productsState.value.sortDir)
        _customersState.value = ListUiState()
        _couponsState.value = ListUiState()
        _categories.value = emptyList()
        _categoriesState.value = ListUiState()
        _reviewsState.value = ListUiState()
        _shippingClasses.value = emptyList()
        _systemInfo.value = null
        _orderStatuses.value = OrderStatusHelper.standardStatuses(isFa = settings.value.language == AppLanguage.FA)
        savedStateHandle?.let { h ->
            h[KEY_ORDER_SEARCH] = ""
            h[KEY_ORDER_STATUS] = "any"
            h[KEY_PRODUCT_SEARCH] = ""
            h[KEY_PRODUCT_STATUS] = "any"
            h[KEY_PRODUCT_STOCK] = ""
            h[KEY_CUSTOMER_SEARCH] = ""
        }
    }

    fun loadHealthSnapshot(storeId: String) {
        if (storeId.isBlank()) return
        val snap = container.healthStore.get(storeId)
        _healthStates.update { it + (storeId to snap) }
    }

    fun runStoreHealthCheck(store: StoreConnection) {
        if (_checkingHealthStores.value.contains(store.id)) return
        val existing = activeHealthJobs[store.id]
        if (existing != null && existing.isActive) return

        val job = viewModelScope.launch {
            _checkingHealthStores.update { it + store.id }
            try {
                val result = container.repository.runHealthCheck(store)
                _healthStates.update { it + (store.id to result) }
            } finally {
                _checkingHealthStores.update { it - store.id }
                activeHealthJobs.remove(store.id)
            }
        }
        activeHealthJobs[store.id] = job
    }

    fun unlockApp() {
        _isUnlocked.value = true
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch { _toastMessage.emit(msg) }
    }

    // ---------------- Store Auth & Multi-store ----------------
    fun beginEditStore(store: StoreConnection?) {
        _authState.value = AuthUiState(editingStore = store)
    }

    fun clearAuthError() {
        _authState.update { it.copy(error = null, urlError = null) }
    }

    fun connectStore(
        storeName: String,
        rawUrl: String,
        consumerKey: String,
        consumerSecret: String,
        wpUsername: String,
        wpAppPassword: String,
        existingId: String? = null,
        onConnected: () -> Unit,
    ) {
        if (_authState.value.isConnecting) return
        val lang = settings.value.language
        val validation = UrlValidator.normalizeStoreUrl(rawUrl)
        if (!validation.isValid) {
            _authState.update {
                it.copy(urlError = if (lang == AppLanguage.FA) validation.errorMessageFa else validation.errorMessageEn)
            }
            return
        }
        if (storeName.isBlank() || consumerKey.isBlank() || consumerSecret.isBlank()) {
            _authState.update {
                it.copy(
                    urlError = if (lang == AppLanguage.FA) {
                        "نام فروشگاه، Consumer Key و Consumer Secret الزامی هستند."
                    } else {
                        "Store name, Consumer Key and Consumer Secret are required."
                    }
                )
            }
            return
        }

        viewModelScope.launch {
            _authState.update { it.copy(isConnecting = true, error = null, urlError = null) }
            when (
                val res = container.repository.testAndVerifyConnection(
                    storeName = storeName,
                    normalizedBaseUrl = validation.normalizedBaseUrl,
                    consumerKey = consumerKey,
                    consumerSecret = consumerSecret,
                    wpUsername = wpUsername,
                    wpAppPassword = wpAppPassword,
                    existingId = existingId,
                )
            ) {
                is AppResult.Success -> {
                    container.preferences.setActiveStoreId(res.data.id)
                    _authState.value = AuthUiState()
                    emitMessage(
                        if (lang == AppLanguage.FA) "اتصال امن با فروشگاه برقرار شد." else "Connected securely to store."
                    )
                    onConnected()
                }
                is AppResult.Error -> {
                    _authState.update { it.copy(isConnecting = false, error = res.error) }
                }
            }
        }
    }

    fun selectActiveStore(storeId: String, silent: Boolean = false) {
        viewModelScope.launch {
            if (activeStore.value?.id == storeId) return@launch
            resetTransientStoreData()
            container.preferences.setActiveStoreId(storeId)
            if (!silent) {
                emitMessage(if (settings.value.language == AppLanguage.FA) "فروشگاه فعال تغییر کرد." else "Active store switched.")
            }
        }
    }

    fun deleteStore(storeId: String) {
        viewModelScope.launch {
            val deletingActive = isActiveStore(storeId)
            activeHealthJobs.remove(storeId)?.cancel()
            _checkingHealthStores.update { it - storeId }
            lastFetchedAt.keys.removeAll { it.startsWith("$storeId:") }
            if (deletingActive) {
                resetTransientStoreData()
            }
            container.repository.clearStoreCache(storeId)
            container.healthStore.delete(storeId)
            _healthStates.update { it - storeId }
            container.credentialStore.delete(storeId)
            val remaining = container.credentialStore.getAll()
            val currentActiveId = activeStore.value?.id
            if (deletingActive || remaining.none { it.id == currentActiveId }) {
                container.preferences.setActiveStoreId(remaining.firstOrNull()?.id.orEmpty())
            }
            emitMessage(if (settings.value.language == AppLanguage.FA) "فروشگاه و حافظه موقت آن حذف شد." else "Store removed securely.")
        }
    }

    fun logoutAllStores() {
        viewModelScope.launch {
            resetTransientStoreData()
            activeHealthJobs.values.forEach { it.cancel() }
            activeHealthJobs.clear()
            _checkingHealthStores.value = emptySet()
            _healthStates.value = emptyMap()
            lastFetchedAt.clear()
            consumeNotificationTarget()
            stores.value.forEach { container.repository.clearStoreCache(it.id) }
            container.healthStore.clearAll()
            container.credentialStore.clearAll()
            container.preferences.setActiveStoreId("")
        }
    }

    fun refreshAllForActiveStore() {
        val storeId = activeStore.value?.id ?: return
        lastFetchedAt.keys.removeAll { it.startsWith("$storeId:") }
        // Only fetch Dashboard (which returns latest 100 orders + 50 products) and Order Statuses.
        // Orders & Products lists hydrate directly from this single snapshot — zero duplicate requests!
        // Customers, Categories, Coupons, Reviews load lazily when the user opens those screens.
        loadOrderStatuses()
        loadDashboard(refresh = false)
    }

    private fun reEnrichCustomersFromOrders(extraOrders: List<Order>) {
        if (extraOrders.isEmpty() || _customersState.value.items.isEmpty()) return
        val combinedOrders = (_ordersState.value.items + extraOrders).distinctBy { it.id }
        _customersState.update { st ->
            st.copy(
                items = com.example.domain.usecase.CustomerSpendEnricher.enrichCustomers(st.items, combinedOrders)
            )
        }
    }

    fun loadOrderStatuses(force: Boolean = false) {
        val store = activeStore.value ?: return
        val cacheKey = "${store.id}:statuses"
        if (!force && isFresh(cacheKey, META_TTL_MS)) return
        val isFa = settings.value.language == AppLanguage.FA
        launchDedup(cacheKey, force = force) {
            when (val res = container.repository.getOrderStatuses(store, isFa)) {
                is AppResult.Success -> {
                    if (!isActiveStore(store.id)) return@launchDedup
                    markFetched(cacheKey)
                    val existingOrderSlugs = _ordersState.value.items.map { it.status } +
                        _dashboardState.value.metrics.statusCounts.keys
                    _orderStatuses.value = OrderStatusHelper.mergeStatuses(res.data, existingOrderSlugs, isFa)
                }
                is AppResult.Error -> Unit
            }
        }
    }

    private fun mergeStatusesFromSlugs(slugs: Collection<String>) {
        if (slugs.isEmpty()) return
        val isFa = settings.value.language == AppLanguage.FA
        _orderStatuses.value = OrderStatusHelper.mergeStatuses(_orderStatuses.value, slugs, isFa)
    }

    // ---------------- Dashboard ----------------
    fun setDashboardRange(range: DateRangeFilter, customStart: LocalDate? = null, customEnd: LocalDate? = null) {
        _dashboardState.update { it.copy(selectedRange = range, customStart = customStart, customEnd = customEnd) }
        val store = activeStore.value ?: return
        val prefs = settings.value
        // Recompute instantaneously from the already-fetched order snapshot (0 server requests!)
        val instant = container.repository.recomputeDashboardFromSnapshot(
            store = store,
            filter = range,
            calendarType = prefs.calendarType,
            language = prefs.language,
            lowStockThreshold = prefs.lowStockThreshold,
            customStart = customStart,
            customEnd = customEnd,
        )
        if (instant != null) {
            _dashboardState.update { it.copy(metrics = instant, isLoading = false, error = null) }
            return
        }
        loadDashboard(refresh = true)
    }

    fun loadDashboard(refresh: Boolean = true) {
        val store = activeStore.value ?: return
        val cacheKey = "${store.id}:dashboard"
        if (!refresh && isFresh(cacheKey, DASHBOARD_TTL_MS) && _dashboardState.value.metrics.lastUpdatedAt > 0L) {
            return
        }
        launchDedup(cacheKey, force = refresh) {
            _dashboardState.update {
                it.copy(isLoading = !refresh && it.metrics.lastUpdatedAt == 0L, isRefreshing = refresh, error = null)
            }
            val current = _dashboardState.value
            val prefs = settings.value
            when (
                val res = container.repository.loadDashboard(
                    store = store,
                    filter = current.selectedRange,
                    calendarType = prefs.calendarType,
                    language = prefs.language,
                    lowStockThreshold = prefs.lowStockThreshold,
                    customStart = current.customStart,
                    customEnd = current.customEnd,
                )
            ) {
                is AppResult.Success -> {
                    if (!isActiveStore(store.id)) return@launchDedup
                    if (!res.data.fromCache) markFetched(cacheKey)
                    mergeStatusesFromSlugs(res.data.statusCounts.keys)
                    _dashboardState.update {
                        it.copy(metrics = res.data, isLoading = false, isRefreshing = false, error = null)
                    }
                    // Hydrate Orders & Products lists directly from the single snapshot (zero extra HTTP calls!)
                    val snapOrders = container.repository.latestSnapshotOrders(store.id)
                    if (snapOrders.isNotEmpty()) {
                        val ordersSt = _ordersState.value
                        if (ordersSt.items.isEmpty() && ordersSt.searchQuery.isBlank() && ordersSt.statusFilter == "any") {
                            _ordersState.update {
                                it.copy(
                                    items = snapOrders.take(100),
                                    totalItems = maxOf(it.totalItems, snapOrders.size),
                                    isLoading = false,
                                    error = null,
                                )
                            }
                            markFetched("${store.id}:orders:1:any:")
                        }
                        reEnrichCustomersFromOrders(snapOrders)
                    }
                    val snapProducts = container.repository.latestSnapshotProducts(store.id)
                    if (snapProducts.isNotEmpty()) {
                        val prodSt = _productsState.value
                        if (prodSt.items.isEmpty() && prodSt.searchQuery.isBlank() && prodSt.statusFilter == "any" && prodSt.stockFilter.isBlank() && prodSt.categoryFilter == null) {
                            _productsState.update {
                                it.copy(
                                    items = snapProducts,
                                    totalItems = maxOf(it.totalItems, res.data.productsCount, snapProducts.size),
                                    isLoading = false,
                                    error = null,
                                )
                            }
                            markFetched("${store.id}:products:1:any::")
                        }
                    }
                }
                is AppResult.Error -> {
                    if (!isActiveStore(store.id)) return@launchDedup
                    _dashboardState.update {
                        it.copy(isLoading = false, isRefreshing = false, error = res.error)
                    }
                }
            }
        }
    }

    // ---------------- Orders ----------------
    fun updateOrderSearch(query: String) {
        _ordersState.update { it.copy(searchQuery = query) }
        savedStateHandle?.set(KEY_ORDER_SEARCH, query)
        orderSearchJob?.cancel()
        orderSearchJob = viewModelScope.launch {
            delay(550)
            loadOrders(page = 1, refresh = false)
        }
    }

    fun updateOrderFilter(status: String = _ordersState.value.statusFilter, sortBy: String = _ordersState.value.sortBy, sortDir: String = _ordersState.value.sortDir) {
        _ordersState.update { it.copy(statusFilter = status, sortBy = sortBy, sortDir = sortDir) }
        savedStateHandle?.set(KEY_ORDER_STATUS, status)
        savedStateHandle?.set(KEY_ORDER_SORT_DIR, sortDir)
        loadOrders(page = 1, refresh = false)
    }

    fun loadOrders(page: Int = 1, refresh: Boolean = false) {
        val store = activeStore.value ?: return
        val s = _ordersState.value
        val cacheKey = "${store.id}:orders:$page:${s.statusFilter}:${s.searchQuery.trim()}:${s.sortDir}"
        launchDedup(cacheKey, force = refresh) {
            _ordersState.update {
                it.copy(
                    isLoading = page == 1 && !refresh && it.items.isEmpty(),
                    isRefreshing = refresh,
                    isLoadingMore = page > 1,
                    error = if (page == 1) null else it.error,
                )
            }
            when (
                val res = container.repository.getOrders(
                    store = store,
                    page = page,
                    status = s.statusFilter,
                    search = s.searchQuery,
                    orderBy = s.sortBy,
                    orderDir = s.sortDir,
                )
            ) {
                is AppResult.Success -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    markFetched(cacheKey)
                    mergeStatusesFromSlugs(res.data.map { it.status })
                    val now = System.currentTimeMillis()
                    _ordersState.update {
                        it.copy(
                            items = if (page == 1) res.data else (it.items + res.data).distinctBy { o -> o.id },
                            page = page,
                            totalPages = res.totalPages.coerceAtLeast(1),
                            totalItems = res.totalItems,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            error = null,
                            lastUpdatedAt = now,
                        )
                    }
                }
                is AppResult.Error -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    _ordersState.update {
                        it.copy(isLoading = false, isRefreshing = false, isLoadingMore = false, error = res.error)
                    }
                }
            }
        }
    }

    fun updateOrderStatus(orderId: Long, newStatus: String, onDone: (Order?) -> Unit) {
        val store = activeStore.value ?: return
        if (!requireWritePermission(store)) {
            onDone(null)
            return
        }
        viewModelScope.launch {
            when (val res = container.repository.updateOrderStatus(store, orderId, newStatus)) {
                is AppResult.Success -> {
                    if (!isActiveStore(store.id)) return@launch
                    _ordersState.update { st ->
                        st.copy(items = st.items.map { if (it.id == orderId) res.data else it })
                    }
                    loadDashboard(refresh = false)
                    emitMessage(if (settings.value.language == AppLanguage.FA) "وضعیت سفارش به‌روزرسانی شد." else "Order status updated.")
                    onDone(res.data)
                }
                is AppResult.Error -> {
                    if (!isActiveStore(store.id)) return@launch
                    emitMessage(res.error.message(settings.value.language))
                    onDone(null)
                }
            }
        }
    }

    fun bulkUpdateOrderStatus(
        orders: List<Order>,
        newStatus: String,
        onDone: (AppResult<BatchOrderStatusResult>) -> Unit,
    ) {
        val store = activeStore.value ?: return
        if (!requireWritePermission(store)) {
            onDone(
                AppResult.Error(
                    AppError.Http(
                        code = 403,
                        serverMessage = "Read-only store access",
                    )
                )
            )
            return
        }
        val normalizedStatus = OrderStatusHelper.normalizeSlug(newStatus)
        viewModelScope.launch {
            when (
                val res = container.repository.batchUpdateOrderStatus(
                    store = store,
                    orders = orders,
                    newStatus = normalizedStatus,
                    language = settings.value.language,
                )
            ) {
                is AppResult.Success -> {
                    if (!isActiveStore(store.id)) return@launch
                    val result = res.data
                    if (result.succeededOrderIds.isNotEmpty()) {
                        val updatedById = result.updatedOrders.associateBy { it.id }
                        _ordersState.update { st ->
                            st.copy(
                                items = st.items.map { existing ->
                                    if (existing.id in result.succeededOrderIds) {
                                        updatedById[existing.id] ?: existing.copy(status = normalizedStatus)
                                    } else {
                                        existing
                                    }
                                }
                            )
                        }
                        loadDashboard(refresh = false)
                    }
                    onDone(res)
                }
                is AppResult.Error -> {
                    if (!isActiveStore(store.id)) return@launch
                    emitMessage(res.error.message(settings.value.language))
                    onDone(res)
                }
            }
        }
    }

    fun updateOrderTrackingCode(
        orderId: Long,
        trackingCode: String,
        existingMetaId: Long?,
        onDone: (Order?) -> Unit,
    ) {
        val store = activeStore.value ?: return
        if (!requireWritePermission(store)) {
            onDone(null)
            return
        }
        viewModelScope.launch {
            when (
                val res = container.repository.updateOrderTrackingCode(
                    store = store,
                    orderId = orderId,
                    trackingCode = trackingCode,
                    existingMetaId = existingMetaId,
                )
            ) {
                is AppResult.Success -> {
                    if (!isActiveStore(store.id)) return@launch
                    _ordersState.update { st ->
                        st.copy(items = st.items.map { if (it.id == orderId) res.data else it })
                    }
                    emitMessage(
                        if (settings.value.language == AppLanguage.FA) "کد رهگیری پستی ذخیره شد."
                        else "Postal tracking code saved."
                    )
                    onDone(res.data)
                }
                is AppResult.Error -> {
                    if (!isActiveStore(store.id)) return@launch
                    emitMessage(res.error.message(settings.value.language))
                    onDone(null)
                }
            }
        }
    }

    fun updateTrackingSmsTemplate(template: String) {
        viewModelScope.launch {
            container.preferences.setTrackingSmsTemplate(template)
        }
    }

    fun deleteOrder(orderId: Long, onSuccess: () -> Unit) {
        val store = activeStore.value ?: return
        if (!requireWritePermission(store)) return
        viewModelScope.launch {
            when (val res = container.repository.deleteOrder(store, orderId)) {
                is AppResult.Success -> {
                    if (!isActiveStore(store.id)) return@launch
                    _ordersState.update { st -> st.copy(items = st.items.filterNot { it.id == orderId }) }
                    emitMessage(if (settings.value.language == AppLanguage.FA) "سفارش حذف شد." else "Order deleted.")
                    onSuccess()
                }
                is AppResult.Error -> {
                    if (!isActiveStore(store.id)) return@launch
                    emitMessage(res.error.message(settings.value.language))
                }
            }
        }
    }

    // ---------------- Products ----------------
    fun updateProductSearch(query: String) {
        _productsState.update { it.copy(searchQuery = query) }
        savedStateHandle?.set(KEY_PRODUCT_SEARCH, query)
        productSearchJob?.cancel()
        productSearchJob = viewModelScope.launch {
            delay(550)
            loadProducts(page = 1, refresh = false)
        }
    }

    fun updateProductFilters(
        status: String = _productsState.value.statusFilter,
        stock: String = _productsState.value.stockFilter,
        categoryId: Long? = _productsState.value.categoryFilter,
        sortBy: String = _productsState.value.sortBy,
        sortDir: String = _productsState.value.sortDir,
    ) {
        _productsState.update {
            it.copy(statusFilter = status, stockFilter = stock, categoryFilter = categoryId, sortBy = sortBy, sortDir = sortDir)
        }
        savedStateHandle?.set(KEY_PRODUCT_STATUS, status)
        savedStateHandle?.set(KEY_PRODUCT_STOCK, stock)
        savedStateHandle?.set(KEY_PRODUCT_SORT_DIR, sortDir)
        loadProducts(page = 1, refresh = false)
    }

    fun loadProducts(page: Int = 1, refresh: Boolean = false) {
        val store = activeStore.value ?: return
        val s = _productsState.value
        val cacheKey = "${store.id}:products:$page:${s.statusFilter}:${s.stockFilter}:${s.categoryFilter ?: ""}:${s.searchQuery.trim()}:${s.sortDir}"
        launchDedup(cacheKey, force = refresh) {
            _productsState.update {
                it.copy(
                    isLoading = page == 1 && !refresh && it.items.isEmpty(),
                    isRefreshing = refresh,
                    isLoadingMore = page > 1,
                    error = if (page == 1) null else it.error,
                )
            }
            when (
                val res = container.repository.getProducts(
                    store = store,
                    page = page,
                    perPage = 25,
                    search = s.searchQuery,
                    categoryId = s.categoryFilter,
                    status = s.statusFilter,
                    stockStatus = s.stockFilter,
                    orderBy = s.sortBy,
                    orderDir = s.sortDir,
                )
            ) {
                is AppResult.Success -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    markFetched(cacheKey)
                    val now = System.currentTimeMillis()
                    _productsState.update {
                        it.copy(
                            items = if (page == 1) res.data else (it.items + res.data).distinctBy { p -> p.id },
                            page = page,
                            totalPages = res.totalPages.coerceAtLeast(1),
                            totalItems = res.totalItems,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            error = null,
                            lastUpdatedAt = now,
                        )
                    }
                }
                is AppResult.Error -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    _productsState.update {
                        it.copy(isLoading = false, isRefreshing = false, isLoadingMore = false, error = res.error)
                    }
                }
            }
        }
    }

    fun quickAdjustStock(product: Product, newQuantity: Int, onDone: (Boolean) -> Unit = {}) {
        val store = activeStore.value ?: return
        if (!requireWritePermission(store)) {
            onDone(false)
            return
        }
        val safeQty = newQuantity.coerceAtLeast(0)
        val payload = mapOf(
            "manage_stock" to true,
            "stock_quantity" to safeQty,
            "stock_status" to if (safeQty > 0) "instock" else "outofstock",
        )
        viewModelScope.launch {
            when (val res = container.repository.saveProduct(store, product.id, payload)) {
                is AppResult.Success -> {
                    if (!isActiveStore(store.id)) return@launch
                    _productsState.update { st ->
                        st.copy(items = st.items.map { if (it.id == product.id) res.data else it })
                    }
                    emitMessage(if (settings.value.language == AppLanguage.FA) "موجودی ${product.name} ذخیره شد." else "Stock updated.")
                    onDone(true)
                }
                is AppResult.Error -> {
                    if (!isActiveStore(store.id)) return@launch
                    emitMessage(res.error.message(settings.value.language))
                    onDone(false)
                }
            }
        }
    }

    fun deleteProduct(productId: Long, onSuccess: () -> Unit) {
        val store = activeStore.value ?: return
        if (!requireWritePermission(store)) return
        viewModelScope.launch {
            when (val res = container.repository.deleteProduct(store, productId)) {
                is AppResult.Success -> {
                    if (!isActiveStore(store.id)) return@launch
                    _productsState.update { st -> st.copy(items = st.items.filterNot { it.id == productId }) }
                    emitMessage(if (settings.value.language == AppLanguage.FA) "محصول حذف شد." else "Product deleted.")
                    onSuccess()
                }
                is AppResult.Error -> {
                    if (!isActiveStore(store.id)) return@launch
                    emitMessage(res.error.message(settings.value.language))
                }
            }
        }
    }

    // ---------------- Customers ----------------
    fun ensureCustomersLoaded() {
        val store = activeStore.value ?: return
        val cacheKey = "${store.id}:customers:1:${_customersState.value.searchQuery.trim()}"
        if (_customersState.value.items.isNotEmpty() && isFresh(cacheKey, LIST_TTL_MS)) return
        loadCustomers(page = 1, refresh = false)
    }

    fun ensureCategoriesLoaded() {
        val store = activeStore.value ?: return
        if (_categories.value.isNotEmpty() && isFresh("${store.id}:categories", META_TTL_MS)) return
        loadCategories()
    }

    fun updateCustomerSearch(query: String) {
        _customersState.update { it.copy(searchQuery = query) }
        savedStateHandle?.set(KEY_CUSTOMER_SEARCH, query)
        customerSearchJob?.cancel()
        customerSearchJob = viewModelScope.launch {
            delay(550)
            loadCustomers(page = 1, refresh = false)
        }
    }

    fun loadCustomers(page: Int = 1, refresh: Boolean = false) {
        val store = activeStore.value ?: return
        val s = _customersState.value
        val cacheKey = "${store.id}:customers:$page:${s.searchQuery.trim()}"
        if (!refresh && page == 1 && s.items.isNotEmpty() && isFresh(cacheKey, LIST_TTL_MS)) {
            reEnrichCustomersFromOrders(_ordersState.value.items)
            return
        }
        launchDedup(cacheKey, force = refresh) {
            _customersState.update {
                it.copy(
                    isLoading = page == 1 && !refresh && it.items.isEmpty(),
                    isRefreshing = refresh,
                    isLoadingMore = page > 1,
                    error = if (page == 1) null else it.error,
                )
            }
            when (val res = container.repository.getCustomers(store, page = page, search = s.searchQuery)) {
                is AppResult.Success -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    markFetched(cacheKey)
                    val enriched = com.example.domain.usecase.CustomerSpendEnricher.enrichCustomers(
                        customers = res.data,
                        orders = (_ordersState.value.items + container.repository.latestSnapshotOrders(store.id)).distinctBy { it.id },
                    )
                    _customersState.update {
                        it.copy(
                            items = if (page == 1) enriched else (it.items + enriched).distinctBy { c -> c.id },
                            page = page,
                            totalPages = res.totalPages.coerceAtLeast(1),
                            totalItems = res.totalItems,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            error = null,
                            lastUpdatedAt = System.currentTimeMillis(),
                        )
                    }
                }
                is AppResult.Error -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    _customersState.update {
                        it.copy(isLoading = false, isRefreshing = false, isLoadingMore = false, error = res.error)
                    }
                }
            }
        }
    }

    // ---------------- Coupons, Categories, Reviews, System ----------------
    fun loadCoupons(search: String = "", force: Boolean = false) {
        val store = activeStore.value ?: return
        val cacheKey = "${store.id}:coupons:${search.trim()}"
        if (!force && search.isBlank() && _couponsState.value.items.isNotEmpty() && isFresh(cacheKey, LIST_TTL_MS)) return
        launchDedup(cacheKey, force = force) {
            _couponsState.update { it.copy(isLoading = true, error = null, searchQuery = search) }
            when (val res = container.repository.getCoupons(store, search = search)) {
                is AppResult.Success -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    markFetched(cacheKey)
                    _couponsState.update { it.copy(items = res.data, isLoading = false, totalItems = res.totalItems) }
                }
                is AppResult.Error -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    _couponsState.update { it.copy(isLoading = false, error = res.error) }
                }
            }
        }
    }

    fun loadCategories(force: Boolean = false) {
        val store = activeStore.value ?: return
        val cacheKey = "${store.id}:categories"
        if (!force && _categories.value.isNotEmpty() && isFresh(cacheKey, META_TTL_MS)) return
        launchDedup(cacheKey, force = force) {
            _categoriesState.update {
                it.copy(
                    isLoading = it.items.isEmpty(),
                    isRefreshing = force && it.items.isNotEmpty(),
                    error = null,
                )
            }
            when (val res = container.repository.getCategories(store)) {
                is AppResult.Success -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    markFetched(cacheKey)
                    _categories.value = res.data
                    _categoriesState.update {
                        it.copy(
                            items = res.data,
                            totalItems = res.data.size,
                            isLoading = false,
                            isRefreshing = false,
                            error = null,
                            lastUpdatedAt = System.currentTimeMillis(),
                        )
                    }
                }
                is AppResult.Error -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    _categoriesState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = res.error,
                        )
                    }
                }
            }
        }
    }

    fun loadReviews(status: String? = null, force: Boolean = false) {
        val store = activeStore.value ?: return
        val filter = status ?: "any"
        val cacheKey = "${store.id}:reviews:$filter"
        launchDedup(cacheKey, force = force) {
            _reviewsState.update {
                val filterChanged = it.statusFilter != filter
                it.copy(
                    isLoading = it.items.isEmpty() || filterChanged,
                    isRefreshing = force && !filterChanged && it.items.isNotEmpty(),
                    error = null,
                    statusFilter = filter,
                )
            }
            when (val res = container.repository.getReviews(store, status = filter.takeIf { it != "any" })) {
                is AppResult.Success -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    markFetched(cacheKey)
                    _reviewsState.update {
                        it.copy(
                            items = res.data,
                            totalItems = res.data.size,
                            isLoading = false,
                            isRefreshing = false,
                            error = null,
                            lastUpdatedAt = System.currentTimeMillis(),
                        )
                    }
                }
                is AppResult.Error -> {
                    if (activeStore.value?.id != store.id) return@launchDedup
                    _reviewsState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = res.error,
                        )
                    }
                }
            }
        }
    }

    fun loadShippingClassesAndSystemInfo() {
        val store = activeStore.value ?: return
        launchDedup("${store.id}:system_meta", force = true) {
            when (val res = container.repository.getShippingClasses(store)) {
                is AppResult.Success -> {
                    if (!isActiveStore(store.id)) return@launchDedup
                    _shippingClasses.value = res.data
                }
                is AppResult.Error -> Unit
            }
            when (val res = container.repository.getSystemInfo(store)) {
                is AppResult.Success -> {
                    if (!isActiveStore(store.id)) return@launchDedup
                    _systemInfo.value = res.data
                }
                is AppResult.Error -> Unit
            }
        }
    }

    // ---------------- Settings ----------------
    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            container.preferences.setLanguage(lang)
            _orderStatuses.value = OrderStatusHelper.mergeStatuses(
                remote = _orderStatuses.value,
                extraOrderSlugs = emptyList(),
                isFa = lang == AppLanguage.FA,
            )
        }
    }
    fun setCalendarType(type: CalendarType) { viewModelScope.launch { container.preferences.setCalendarType(type) } }
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { container.preferences.setThemeMode(mode) } }
    fun setConvertIrrToToman(enabled: Boolean) { viewModelScope.launch { container.preferences.setConvertIrrToToman(enabled) } }
    fun setBiometricLock(enabled: Boolean) { viewModelScope.launch { container.preferences.setBiometricLockEnabled(enabled) } }
    fun setLowStockThreshold(threshold: Int) { viewModelScope.launch { container.preferences.setLowStockThreshold(threshold) } }
    fun setNotificationSettings(enabled: Boolean, intervalMinutes: Int) {
        viewModelScope.launch {
            container.preferences.setNotificationsEnabled(enabled)
            container.preferences.setNotificationIntervalMinutes(intervalMinutes)
        }
    }

    fun saveInvoiceSellerProfile(
        sellerName: String,
        phone: String,
        address: String,
        postalCode: String,
        taxId: String,
        footerNote: String,
    ) {
        viewModelScope.launch {
            container.preferences.setInvoiceSellerProfile(
                sellerName = sellerName,
                phone = phone,
                address = address,
                postalCode = postalCode,
                taxId = taxId,
                footerNote = footerNote,
            )
            emitMessage(
                if (settings.value.language == AppLanguage.FA) "اطلاعات فروشنده روی فاکتور ذخیره شد."
                else "Invoice seller details saved."
            )
        }
    }

    fun saveInvoiceBuilderSettings(
        sellerName: String,
        phone: String,
        address: String,
        postalCode: String,
        taxId: String,
        footerNote: String,
        defaultLanguage: String,
        defaultToman: Boolean,
        titleFa: String,
        titleEn: String,
        showQrCode: Boolean,
        showSku: Boolean,
        showStatus: Boolean,
        showCustomerNote: Boolean,
        showPaymentShipping: Boolean,
    ) {
        viewModelScope.launch {
            container.preferences.setInvoiceBuilderSettings(
                sellerName = sellerName,
                phone = phone,
                address = address,
                postalCode = postalCode,
                taxId = taxId,
                footerNote = footerNote,
                defaultLanguage = defaultLanguage,
                defaultToman = defaultToman,
                titleFa = titleFa,
                titleEn = titleEn,
                showQrCode = showQrCode,
                showSku = showSku,
                showStatus = showStatus,
                showCustomerNote = showCustomerNote,
                showPaymentShipping = showPaymentShipping,
            )
            emitMessage(
                if (settings.value.language == AppLanguage.FA) "تنظیمات فاکتور ساز ذخیره شد."
                else "Invoice builder settings saved."
            )
        }
    }

    // ---------------- Official GitHub Releases Updater ----------------
    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            container.preferences.setAutoCheckUpdates(enabled)
            com.example.feature.updates.AppUpdateScheduler.schedulePeriodicCheck(
                context = container.appContext,
                enabled = enabled,
            )
        }
    }

    fun checkForAppUpdates(manual: Boolean = true) {
        if (_updateState.value.isChecking) return
        val prefs = settings.value
        val isFa = prefs.language == AppLanguage.FA

        if (!container.networkMonitor.isOnlineNow()) {
            if (manual) {
                _updateState.update {
                    it.copy(
                        isChecking = false,
                        errorKind = com.example.core.network.UpdateErrorKind.OFFLINE,
                        errorMessage = if (isFa) "برای بررسی بروزرسانی نیاز به اتصال اینترنت است."
                        else "Internet connection is required to check for updates.",
                    )
                }
            }
            return
        }

        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isChecking = true,
                    errorMessage = null,
                    errorKind = null,
                    releaseWithoutApk = null,
                )
            }
            when (val res = GitHubUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val now = System.currentTimeMillis()
                    container.preferences.setLastUpdateCheckAt(now)
                    GitHubUpdateChecker.encodeCachedRelease(res.release)?.let { json ->
                        container.preferences.setCachedUpdateJson(json)
                    }
                    val currentSettings = settings.value
                    val isSkipped = res.release.tagName == currentSettings.dismissedUpdateTag
                    val shouldAnimateBell = !isSkipped && res.release.tagName != currentSettings.lastSeenUpdateTag

                    // Persist at most one app-level Notification Center record per release tag (no modal popup!).
                    if (!isSkipped) {
                        val insertedId = container.notificationRepository.recordAppUpdateIfNew(
                            tagName = res.release.tagName,
                            versionName = res.release.versionName,
                            timestamp = now,
                        )
                        if (insertedId != null && insertedId > 0L) {
                            com.example.feature.updates.AppUpdateScheduler.postUpdateNotification(
                                context = container.appContext,
                                tagName = res.release.tagName,
                                versionName = res.release.versionName,
                                language = currentSettings.language,
                            )
                        }
                    }

                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            availableRelease = res.release,
                            releaseWithoutApk = null,
                            upToDateTag = null,
                            errorMessage = null,
                            errorKind = null,
                            bellAnimationTriggerTag = if (shouldAnimateBell) res.release.tagName else it.bellAnimationTriggerTag,
                        )
                    }
                    if (manual) {
                        emitMessage(
                            if (isFa) "نسخه جدید ${res.release.tagName} در دسترس است!"
                            else "New version ${res.release.tagName} available!"
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    container.preferences.setLastUpdateCheckAt(System.currentTimeMillis())
                    container.preferences.setCachedUpdateJson("")
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            availableRelease = null,
                            releaseWithoutApk = null,
                            upToDateTag = res.latestTag,
                            errorMessage = null,
                            errorKind = null,
                            bellAnimationTriggerTag = null,
                        )
                    }
                    if (manual) {
                        emitMessage(
                            if (isFa) "برنامه شما به‌روز است (${res.currentVersion})."
                            else "Your app is up to date (${res.currentVersion})."
                        )
                    }
                }
                is UpdateCheckResult.Error -> {
                    // Never clear last verified availableRelease on transient network/API errors.
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            releaseWithoutApk = res.releaseWithoutApk,
                            errorKind = if (manual) res.kind else it.errorKind,
                            errorMessage = if (manual) (if (isFa) res.messageFa else res.messageEn) else null,
                        )
                    }
                }
            }
        }
    }

    fun markUpdateBellAnimated(tagName: String) {
        val cleanTag = tagName.trim()
        if (cleanTag.isBlank()) return
        _updateState.update {
            if (it.bellAnimationTriggerTag == cleanTag) it.copy(bellAnimationTriggerTag = null) else it
        }
        viewModelScope.launch {
            container.preferences.setLastSeenUpdateTag(cleanTag)
        }
    }

    fun skipUpdateVersion(tagName: String) {
        val cleanTag = tagName.trim()
        if (cleanTag.isBlank()) return
        val isFa = settings.value.language == AppLanguage.FA
        _updateState.update { it.copy(bellAnimationTriggerTag = null) }
        viewModelScope.launch {
            container.preferences.setDismissedUpdateTag(cleanTag)
            container.preferences.setLastSeenUpdateTag(cleanTag)
            emitMessage(
                if (isFa) "اعلان‌های نسخه $cleanTag رد شد."
                else "Alerts for $cleanTag skipped."
            )
        }
    }

    fun startUpdateDownload(release: GitHubReleaseInfo) {
        val isFa = settings.value.language == AppLanguage.FA
        val state = _updateState.value
        if (state.isStartingDownload || state.downloadProgress.isActive) return

        // Strictly refuse downgrades or same-version re-downloads from the updater.
        if (!GitHubUpdateChecker.isNewerVersion(release.tagName, BuildConfig.VERSION_NAME)) {
            emitMessage(
                if (isFa) "نسخه ${release.tagName} جدیدتر از نسخه نصب‌شده نیست."
                else "Release ${release.tagName} is not newer than the installed version."
            )
            return
        }

        val url = release.apkDownloadUrl
        val validTagAndAsset = !url.isNullOrBlank() &&
            release.hasOfficialApkAsset &&
            com.example.core.network.ReleaseIntegrity.isAssetUrlMatchingTag(url, release.tagName)
        if (!validTagAndAsset) {
            emitMessage(
                if (isFa) "فایل APK معتبر و هم‌خوان با این نسخه در مخزن رسمی یافت نشد."
                else "No valid official APK asset matching this release tag was found."
            )
            return
        }

        _updateState.update { it.copy(isStartingDownload = true) }
        viewModelScope.launch {
            val downloadId = com.example.core.common.ExternalActions.downloadOfficialApkViaSystemManager(
                context = container.appContext,
                url = url,
                fileName = release.safeApkFileName,
                versionName = release.versionName,
                title = release.safeApkFileName,
                description = if (isFa) "در حال دانلود فایل APK نسخه ${release.versionName}"
                else "Downloading WooManager ${release.versionName} APK",
            )
            if (downloadId > 0L) {
                container.preferences.setLastUpdateDownload(downloadId, release.tagName)
                val snapshot = com.example.core.common.ExternalActions.queryDownloadStatus(container.appContext, downloadId)
                _updateState.update {
                    it.copy(
                        isStartingDownload = false,
                        downloadProgress = snapshot.copy(
                            downloadId = downloadId,
                            status = if (snapshot.status == com.example.core.common.ExternalActions.DownloadStatus.NONE) {
                                com.example.core.common.ExternalActions.DownloadStatus.PENDING
                            } else snapshot.status,
                        ),
                    )
                }
                emitMessage(
                    if (isFa) "دانلود ${release.safeApkFileName} آغاز شد."
                    else "Downloading ${release.safeApkFileName} started."
                )
            } else {
                _updateState.update {
                    it.copy(
                        isStartingDownload = false,
                        downloadProgress = com.example.core.common.ExternalActions.DownloadProgressSnapshot(
                            status = com.example.core.common.ExternalActions.DownloadStatus.FAILED,
                        ),
                    )
                }
                emitMessage(
                    if (isFa) "آغاز دانلود فایل APK ناموفق بود."
                    else "Could not start APK download."
                )
            }
        }
    }

    fun refreshUpdateDownloadProgress() {
        val currentId = _updateState.value.downloadProgress.downloadId.takeIf { it > 0L }
            ?: settings.value.lastUpdateDownloadId.takeIf { it > 0L }
            ?: return
        val activeTag = _updateState.value.availableRelease?.tagName
        val storedTag = settings.value.lastUpdateDownloadTag
        if (storedTag.isNotBlank() && !GitHubUpdateChecker.isNewerVersion(storedTag, BuildConfig.VERSION_NAME)) {
            _updateState.update { it.copy(downloadProgress = com.example.core.common.ExternalActions.DownloadProgressSnapshot()) }
            return
        }
        if (activeTag != null && storedTag.isNotBlank() && storedTag != activeTag) {
            _updateState.update { it.copy(downloadProgress = com.example.core.common.ExternalActions.DownloadProgressSnapshot()) }
            return
        }

        val snapshot = com.example.core.common.ExternalActions.queryDownloadStatus(container.appContext, currentId)
        _updateState.update { it.copy(downloadProgress = snapshot) }
    }

    fun clearActiveStoreCache() {
        val store = activeStore.value ?: return
        viewModelScope.launch {
            lastFetchedAt.keys.removeAll { it.startsWith("${store.id}:") }
            container.repository.clearStoreCache(store.id)
            emitMessage(if (settings.value.language == AppLanguage.FA) "حافظه موقت این فروشگاه پاک شد." else "Store cache cleared.")
        }
    }
}
