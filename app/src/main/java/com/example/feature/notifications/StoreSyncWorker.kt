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
import com.example.data.local.NotifiedEventEntity
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object StoreNotificationHelper {
    const val CHANNEL_ID = "woomanager_store_alerts"
    private const val WORK_NAME = "woomanager_periodic_store_sync"
    private const val IMMEDIATE_WORK_NAME = "woomanager_immediate_store_sync"
    const val KEY_MANUAL_CHECK = "manual_check"
    const val MIN_INTERVAL_MINUTES = 15
    const val MAX_INTERVAL_MINUTES = 10_080 // 7 days

    fun clampIntervalMinutes(intervalMinutes: Int): Int =
        intervalMinutes.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)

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
            .setInputData(workDataOf(KEY_MANUAL_CHECK to true))
            .build()
        workManager.enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun postNotification(context: Context, id: Int, title: String, content: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

/**
 * Battery-aware periodic WorkManager worker checking for new orders, status changes,
 * low stock, and out-of-stock products with Room-backed deduplication.
 * NOTE: This is periodic polling — NOT real-time push notifications.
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

        val activeStore = container.credentialStore.getById(settings.activeStoreId)
            ?: container.credentialStore.getAll().firstOrNull()
            ?: return Result.success()

        val dao = container.database.cacheDao()

        // 1. Check orders
        when (val ordersRes = container.repository.getOrders(activeStore, page = 1, perPage = 10)) {
            is AppResult.Success -> {
                for (order in ordersRes.data) {
                    val eventKey = "order_${order.id}_${order.status}"
                    if (dao.hasNotified(activeStore.id, eventKey) == 0) {
                        StoreNotificationHelper.postNotification(
                            applicationContext,
                            id = eventKey.hashCode(),
                            title = "${activeStore.name} • سفارش #${order.number}",
                            content = "وضعیت: ${order.status} • ${order.customerDisplayName}",
                        )
                        dao.markNotified(NotifiedEventEntity(activeStore.id, eventKey, System.currentTimeMillis()))
                    }
                }
            }
            is AppResult.Error -> return Result.retry()
        }

        // 2. Check low / out-of-stock products
        when (val prodRes = container.repository.getProducts(activeStore, page = 1, perPage = 30)) {
            is AppResult.Success -> {
                for (product in prodRes.data) {
                    val qty = product.stockQuantity
                    val key = when {
                        product.stockStatus == "outofstock" -> "stock_out_${product.id}"
                        product.manageStock && qty != null && qty in 1..settings.lowStockThreshold ->
                            "stock_low_${product.id}_$qty"
                        else -> null
                    }
                    if (key != null && dao.hasNotified(activeStore.id, key) == 0) {
                        val title = if (product.stockStatus == "outofstock") "اتمام موجودی کالا" else "هشدار کاهش موجودی"
                        val detail = if (qty != null) "${product.name} (موجودی: $qty)" else product.name
                        StoreNotificationHelper.postNotification(
                            applicationContext,
                            id = key.hashCode(),
                            title = "${activeStore.name} • $title",
                            content = detail,
                        )
                        dao.markNotified(NotifiedEventEntity(activeStore.id, key, System.currentTimeMillis()))
                    }
                }
            }
            is AppResult.Error -> Unit
        }
        return Result.success()
    }
}
