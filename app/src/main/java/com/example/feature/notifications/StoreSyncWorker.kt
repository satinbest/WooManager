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
import com.example.data.local.NotifiedEventEntity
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
     * Uses store-scoped deterministic IDs and unique PendingIntents to prevent collisions.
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
 * for new orders, order status changes, low stock, out-of-stock products, and pending reviews
 * with store-scoped Room deduplication.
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

            val language = settings.language
            val isFa = language == AppLanguage.FA
            val dao = container.database.cacheDao()
            var anyRetryableFailure = false

            for (store in stores) {
                try {
                    val syncOk = syncSingleStore(
                        container = container,
                        dao = dao,
                        store = store,
                        lowStockThreshold = settings.lowStockThreshold,
                        language = language,
                        isFa = isFa,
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

            return if (StoreNotificationHelper.shouldRetry(anyRetryableFailure, runAttemptCount)) {
                Result.retry()
            } else {
                Result.success()
            }
        } finally {
            SyncCoordinator.mutex.unlock()
        }
    }

    private suspend fun syncSingleStore(
        container: com.example.AppContainer,
        dao: com.example.data.local.WooCacheDao,
        store: com.example.domain.model.StoreConnection,
        lowStockThreshold: Int,
        language: AppLanguage,
        isFa: Boolean,
    ): Boolean {
        val now = System.currentTimeMillis()
        val existingCachedStatuses = container.repository.getCachedOrders(store.id)
            .associate { it.id to OrderStatusHelper.normalizeSlug(it.status) }
        var hadOrderSuccess = false
        var retryableError = false

        // 1. Check recent orders (distinguish NEW_ORDER vs ORDER_STATUS_CHANGE)
        when (val ordersRes = container.repository.getOrders(store, page = 1, perPage = 10)) {
            is AppResult.Success -> {
                hadOrderSuccess = true
                for (order in ordersRes.data) {
                    val normalizedStatus = OrderStatusHelper.normalizeSlug(order.status)
                    val eventKey = "order_${order.id}_$normalizedStatus"
                    if (dao.hasNotified(store.id, eventKey) == 0) {
                        val previousStatus = existingCachedStatuses[order.id]
                        val type = if (previousStatus != null && previousStatus != normalizedStatus) {
                            NotificationType.ORDER_STATUS_CHANGE
                        } else {
                            NotificationType.NEW_ORDER
                        }
                        val statusLabel = OrderStatusHelper.standardLabel(normalizedStatus, isFa)
                            ?: OrderStatusHelper.humanizeSlug(normalizedStatus)
                        val title = if (type == NotificationType.ORDER_STATUS_CHANGE) {
                            if (isFa) "${store.name} • تغییر وضعیت سفارش #${order.number}"
                            else "${store.name} • Order #${order.number} updated"
                        } else {
                            if (isFa) "${store.name} • سفارش جدید #${order.number}"
                            else "${store.name} • New order #${order.number}"
                        }
                        val content = if (isFa) {
                            "وضعیت: $statusLabel • ${order.customerDisplayName}"
                        } else {
                            "Status: $statusLabel • ${order.customerDisplayName}"
                        }
                        val target = NotificationTarget.OrderDetail(
                            type = type,
                            storeId = store.id,
                            orderId = order.id,
                            eventId = eventKey,
                        )
                        StoreNotificationHelper.postTargetNotification(
                            context = applicationContext,
                            target = target,
                            title = title,
                            content = content,
                            language = language,
                        )
                        dao.markNotified(NotifiedEventEntity(store.id, eventKey, now))
                    }
                }
            }
            is AppResult.Error -> {
                container.healthStore.recordSyncFailure(store.id, ordersRes.error, store.baseUrl, now)
                if (ordersRes.error.isRetryable) retryableError = true
            }
        }

        // 2. Check low / out-of-stock products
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
                    if (dao.hasNotified(store.id, eventKey) == 0) {
                        val title = when (type) {
                            NotificationType.OUT_OF_STOCK ->
                                if (isFa) "${store.name} • اتمام موجودی کالا" else "${store.name} • Out of stock"
                            else ->
                                if (isFa) "${store.name} • هشدار کاهش موجودی" else "${store.name} • Low stock alert"
                        }
                        val detail = if (qty != null) {
                            if (isFa) "${product.name} (موجودی: $qty)" else "${product.name} (Stock: $qty)"
                        } else {
                            product.name
                        }
                        val target = NotificationTarget.ProductDetail(
                            type = type,
                            storeId = store.id,
                            productId = product.id,
                            eventId = eventKey,
                        )
                        StoreNotificationHelper.postTargetNotification(
                            context = applicationContext,
                            target = target,
                            title = title,
                            content = detail,
                            language = language,
                        )
                        dao.markNotified(NotifiedEventEntity(store.id, eventKey, now))
                    }
                }
            }
            is AppResult.Error -> {
                if (prodRes.error.isRetryable) retryableError = true
            }
        }

        // 3. Check pending/new product reviews (best-effort, non-blocking)
        when (val reviewsRes = container.repository.getReviews(store, status = "hold")) {
            is AppResult.Success -> {
                for (review in reviewsRes.data.take(10)) {
                    val eventKey = "review_${review.id}"
                    if (dao.hasNotified(store.id, eventKey) == 0) {
                        val title = if (isFa) {
                            "${store.name} • دیدگاه جدید محصول"
                        } else {
                            "${store.name} • New product review"
                        }
                        val productLabel = review.productName.ifBlank { "#${review.productId}" }
                        val content = if (isFa) {
                            "${review.reviewer} روی $productLabel"
                        } else {
                            "${review.reviewer} on $productLabel"
                        }
                        val target = NotificationTarget.ProductReview(
                            type = NotificationType.PRODUCT_REVIEW,
                            storeId = store.id,
                            reviewId = review.id,
                            productId = review.productId,
                            eventId = eventKey,
                        )
                        StoreNotificationHelper.postTargetNotification(
                            context = applicationContext,
                            target = target,
                            title = title,
                            content = content,
                            language = language,
                        )
                        dao.markNotified(NotifiedEventEntity(store.id, eventKey, now))
                    }
                }
            }
            is AppResult.Error -> Unit // Optional endpoint; do not fail store sync
        }

        if (hadOrderSuccess) {
            container.healthStore.recordSyncSuccess(store.id, now)
        }
        return !retryableError
    }
}
