package com.example.feature.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.example.R
import com.example.WooManagerApp
import com.example.core.common.AppResult
import com.example.core.localization.AppLanguage
import com.example.core.network.ErrorClassifier
import com.example.core.security.UserSettings
import com.example.domain.model.OrderStatusHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.TimeUnit

/**
 * Coordinates manual and background store synchronizations to prevent conflicting runs.
 */
object SyncCoordinator {
    val mutex = Mutex()
}

object StoreNotificationHelper {
    const val CHANNEL_ID = "woomanager_store_alerts"
    const val WORK_NAME = "woomanager_periodic_store_sync"
    const val IMMEDIATE_WORK_NAME = "woomanager_immediate_store_sync"
    const val KEY_MANUAL_CHECK = "manual_check"
    const val MIN_INTERVAL_MINUTES = 15
    const val MAX_INTERVAL_MINUTES = 10_080 // 7 days
    private const val MAX_RETRY_ATTEMPTS = 4

    fun clampIntervalMinutes(intervalMinutes: Int): Int =
        intervalMinutes.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)

    fun hasNotificationPermission(context: Context): Boolean {
        val managerEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!managerEnabled) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    fun schedulePeriodicCheck(context: Context, enabled: Boolean, intervalMinutes: Int) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val safeMinutes = clampIntervalMinutes(intervalMinutes).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<StoreSyncWorker>(safeMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(WORK_NAME)
            .build()
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun runImmediateCheck(context: Context) {
        val workManager = WorkManager.getInstance(context)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<StoreSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInputData(workDataOf(KEY_MANUAL_CHECK to true))
            .addTag(IMMEDIATE_WORK_NAME)
            .build()
        // KEEP prevents stacking conflicting duplicate manual sync workers when tapped repeatedly.
        workManager.enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun queryBackgroundSyncStatus(context: Context, enabled: Boolean, language: AppLanguage): String {
        val isFa = language == AppLanguage.FA
        if (!enabled) {
            return if (isFa) "غیرفعال" else "Disabled"
        }
        return runCatching {
            val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(WORK_NAME).get()
            val state = infos.firstOrNull()?.state
            when (state) {
                WorkInfo.State.RUNNING -> if (isFa) "در حال اجرا" else "Running"
                WorkInfo.State.ENQUEUED -> if (isFa) "زمان‌بندی‌شده (در انتظار شرایط شبکه/باتری)" else "Scheduled (waiting for constraints)"
                WorkInfo.State.BLOCKED -> if (isFa) "متوقف به دلیل پیش‌نیازها" else "Blocked"
                WorkInfo.State.FAILED -> if (isFa) "آخرین اجرا ناموفق" else "Last run failed"
                WorkInfo.State.CANCELLED -> if (isFa) "لغو شده" else "Cancelled"
                WorkInfo.State.SUCCEEDED -> if (isFa) "اجرای اخیر موفق" else "Last run succeeded"
                null -> if (isFa) "زمان‌بندی نشده" else "Not scheduled"
            }
        }.getOrElse {
            if (isFa) "نامشخص" else "Unknown"
        }
    }

    /**
     * Posts a deep-linkable notification whose body AND action button open the exact target screen.
     * Uses store-scoped deterministic IDs, unique immutable PendingIntents, and PRIVATE lock-screen visibility.
     */
    fun postTargetNotification(
        context: Context,
        target: NotificationTarget,
        title: String,
        content: String,
        language: AppLanguage,
        storeGroupKey: String = "wm_store_${target.storeId}",
    ) {
        if (!hasNotificationPermission(context)) return

        val notificationId = NotificationRouter.notificationIdFor(target.storeId, target.eventId)
        val bodyPendingIntent = NotificationRouter.buildPendingIntent(context, target, isAction = false)
        val actionPendingIntent = NotificationRouter.buildPendingIntent(context, target, isAction = true)
        val actionLabel = NotificationRouter.actionLabelFor(target.type, language)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setGroup(storeGroupKey)
            .setContentIntent(bodyPendingIntent)
            .addAction(0, actionLabel, actionPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    internal fun shouldRetry(hasRetryableFailure: Boolean, runAttemptCount: Int): Boolean =
        hasRetryableFailure && runAttemptCount < MAX_RETRY_ATTEMPTS
}

/**
 * Battery-aware periodic WorkManager worker checking all connected WooCommerce stores independently
 * and routing every event through the unified Notification Center + system notification pipeline.
 *
 * NOTE: Subject to Android Doze, App Standby Buckets, battery saver, and manufacturer restrictions.
 * Periodic polling does NOT guarantee exact execution intervals or real-time push delivery.
 */
class StoreSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? WooManagerApp ?: return Result.success()
        val container = app.container
        val settings = container.preferences.settingsFlow.first()
        val isManual = inputData.getBoolean(StoreNotificationHelper.KEY_MANUAL_CHECK, false)
        if (!settings.notificationsEnabled && !isManual) return Result.success()

        // Avoid overlapping manual and background sync passes.
        if (!SyncCoordinator.mutex.tryLock()) {
            return Result.success()
        }

        try {
            val stores = container.credentialStore.getAll()
            if (stores.isEmpty()) return Result.success()

            var anyRetryableFailure = false

            for (store in stores) {
                if (container.credentialStore.getById(store.id) == null) continue
                try {
                    val syncOk = syncSingleStore(
                        container = container,
                        store = store,
                        settings = settings,
                    )
                    if (!syncOk) {
                        anyRetryableFailure = true
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Isolate unexpected per-store failures so other stores continue syncing cleanly.
                }
            }

            // Lightweight retention cleanup once per sync run (never resets deduplication ledger).
            runCatching {
                container.notificationRepository.applyRetentionPolicy(settings.notificationRetentionDays)
            }

            return if (StoreNotificationHelper.shouldRetry(anyRetryableFailure, runAttemptCount)) {
                Result.retry()
            } else {
                Result.success()
            }
        } finally {
            SyncCoordinator.mutex.unlock()
        }
    }

    /**
     * Unified 8-step notification dispatch pipeline:
     * 1) Validate event & category toggle
     * 2) Compute deterministic store-scoped system notification ID
     * 3) Atomically deduplicate & persist in Room notification history (even if OS permission denied)
     * 4) Deliver Android system notification when permitted
     */
    private suspend fun dispatchEvent(
        container: com.example.AppContainer,
        settings: UserSettings,
        storeName: String,
        target: NotificationTarget,
        resourceLabel: String,
        payload: NotificationPayload,
        timestamp: Long,
    ) {
        val category = NotificationCategory.forType(target.type)
        if (!category.isEnabledIn(settings)) return
        if (container.credentialStore.getById(target.storeId) == null) return

        val systemId = NotificationRouter.notificationIdFor(target.storeId, target.eventId)
        val insertedId = container.notificationRepository.recordEventIfNew(
            storeId = target.storeId,
            storeName = storeName,
            target = target,
            resourceLabel = resourceLabel,
            payload = payload,
            systemNotificationId = systemId,
            timestamp = timestamp,
        ) ?: return // Already processed; prevent duplicate history & duplicate system alert.

        if (insertedId > 0L) {
            val lang = settings.language
            val title = "$storeName • ${NotificationFormatter.titleFor(target.type, payload, resourceLabel, lang)}"
            val body = NotificationFormatter.bodyFor(target.type, payload, resourceLabel, lang)
            StoreNotificationHelper.postTargetNotification(
                context = applicationContext,
                target = target,
                title = title,
                content = body,
                language = lang,
            )
        }
    }

    private suspend fun syncSingleStore(
        container: com.example.AppContainer,
        store: com.example.domain.model.StoreConnection,
        settings: UserSettings,
    ): Boolean {
        val now = System.currentTimeMillis()
        val lowStockThreshold = settings.lowStockThreshold
        val existingCachedStatuses = container.repository.getCachedOrders(store.id)
            .associate { it.id to OrderStatusHelper.normalizeSlug(it.status) }
        var hadOrderSuccess = false
        var retryableError = false

        // 1. Check recent orders (distinguish NEW_ORDER vs ORDER_STATUS_CHANGE)
        if (settings.notifyOrders) {
            when (val ordersRes = container.repository.getOrders(store, page = 1, perPage = 10)) {
                is AppResult.Success -> {
                    hadOrderSuccess = true
                    for (order in ordersRes.data) {
                        val normalizedStatus = OrderStatusHelper.normalizeSlug(order.status)
                        val eventKey = "order_${order.id}_$normalizedStatus"
                        val previousStatus = existingCachedStatuses[order.id]
                        val type = if (previousStatus != null && previousStatus != normalizedStatus) {
                            NotificationType.ORDER_STATUS_CHANGE
                        } else {
                            NotificationType.NEW_ORDER
                        }
                        val target = NotificationTarget.OrderDetail(
                            type = type,
                            storeId = store.id,
                            orderId = order.id,
                            eventId = eventKey,
                        )
                        // Minimized payload: no email, phone, or shipping address stored.
                        val payload = NotificationPayload(
                            orderNumber = order.number,
                            statusSlug = normalizedStatus,
                            customerLabel = order.customerDisplayName.take(40),
                        )
                        dispatchEvent(
                            container = container,
                            settings = settings,
                            storeName = store.name,
                            target = target,
                            resourceLabel = order.number,
                            payload = payload,
                            timestamp = now,
                        )
                    }
                }
                is AppResult.Error -> {
                    if (container.credentialStore.getById(store.id) == null) return false
                    container.healthStore.recordSyncFailure(store.id, ordersRes.error, store.baseUrl, now)
                    if (ordersRes.error.isRetryable) retryableError = true

                    // Record a throttled (hourly per category) connection error event if enabled.
                    if (settings.notifyConnectionErrors) {
                        val classification = ErrorClassifier.classify(ordersRes.error, store.baseUrl)
                        val hourBucket = TimeUnit.MILLISECONDS.toHours(now)
                        val eventKey = "conn_err_${classification.category.name}_$hourBucket"
                        dispatchEvent(
                            container = container,
                            settings = settings,
                            storeName = store.name,
                            target = NotificationTarget.StoreHealth(
                                type = NotificationType.STORE_CONNECTION_ERROR,
                                storeId = store.id,
                                eventId = eventKey,
                            ),
                            resourceLabel = classification.httpCode?.toString().orEmpty(),
                            payload = NotificationPayload(
                                errorCategory = classification.category.name,
                                httpCode = classification.httpCode,
                                fallbackBody = classification.messageEn,
                            ),
                            timestamp = now,
                        )
                    }
                }
            }
        } else {
            // Still record basic health when order alerts are disabled? Respect disabled monitoring: skip order alert generation.
        }

        // 2. Check low / out-of-stock products
        if (settings.notifyInventory) {
            when (val prodRes = container.repository.getProducts(store, page = 1, perPage = 30)) {
                is AppResult.Success -> {
                    for (product in prodRes.data) {
                        val qty = product.stockQuantity
                        val (type, eventKey) = when {
                            product.stockStatus == "outofstock" ->
                                NotificationType.OUT_OF_STOCK to "stock_out_${product.id}"
                            product.manageStock && qty != null && qty in 1..lowStockThreshold ->
                                NotificationType.LOW_STOCK to "stock_low_${product.id}_$qty"
                            else -> continue
                        }
                        val target = NotificationTarget.ProductDetail(
                            type = type,
                            storeId = store.id,
                            productId = product.id,
                            eventId = eventKey,
                        )
                        dispatchEvent(
                            container = container,
                            settings = settings,
                            storeName = store.name,
                            target = target,
                            resourceLabel = product.name.take(60),
                            payload = NotificationPayload(
                                productName = product.name.take(80),
                                stockQuantity = qty,
                            ),
                            timestamp = now,
                        )
                    }
                }
                is AppResult.Error -> {
                    if (prodRes.error.isRetryable) retryableError = true
                }
            }
        }

        // 3. Check pending/new product reviews (best-effort, non-blocking)
        if (settings.notifyReviews) {
            when (val reviewsRes = container.repository.getReviews(store, status = "hold")) {
                is AppResult.Success -> {
                    for (review in reviewsRes.data.take(10)) {
                        val eventKey = "review_${review.id}"
                        val productLabel = review.productName.ifBlank { "#${review.productId}" }
                        val target = NotificationTarget.ProductReview(
                            type = NotificationType.PRODUCT_REVIEW,
                            storeId = store.id,
                            reviewId = review.id,
                            productId = review.productId,
                            eventId = eventKey,
                        )
                        dispatchEvent(
                            container = container,
                            settings = settings,
                            storeName = store.name,
                            target = target,
                            resourceLabel = productLabel.take(60),
                            payload = NotificationPayload(
                                productName = productLabel.take(80),
                                reviewerName = review.reviewer.take(40),
                            ),
                            timestamp = now,
                        )
                    }
                }
                is AppResult.Error -> Unit // Optional endpoint; do not fail store sync
            }
        }

        if (hadOrderSuccess && container.credentialStore.getById(store.id) != null) {
            container.healthStore.recordSyncSuccess(store.id, now)
        }
        return !retryableError
    }
}
