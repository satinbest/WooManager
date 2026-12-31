package com.example.feature.updates

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.R
import com.example.WooManagerApp
import com.example.core.localization.AppLanguage
import com.example.core.network.GitHubUpdateChecker
import com.example.core.network.UpdateCheckResult
import com.example.core.network.UpdateErrorKind
import com.example.feature.notifications.NotificationFormatter
import com.example.feature.notifications.NotificationPayload
import com.example.feature.notifications.NotificationRouter
import com.example.feature.notifications.NotificationTarget
import com.example.feature.notifications.NotificationType
import com.example.feature.notifications.StoreNotificationHelper
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Coordinates periodic background update checks independently of WooCommerce store sync.
 * Uses a distinct unique WorkManager job and notification channel.
 */
object AppUpdateScheduler {
    const val CHANNEL_ID = "woomanager_app_updates"
    const val WORK_NAME = "woomanager_periodic_app_update_check"
    const val REPEAT_INTERVAL_HOURS = 24L
    private const val MAX_RETRY_ATTEMPTS = 3

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.update_notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.update_notification_channel_desc)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    fun buildPeriodicRequest() = PeriodicWorkRequestBuilder<AppUpdateWorker>(
        REPEAT_INTERVAL_HOURS,
        TimeUnit.HOURS,
    )
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build(),
        )
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
        .addTag(WORK_NAME)
        .build()

    fun schedulePeriodicCheck(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            buildPeriodicRequest(),
        )
    }

    fun isScheduled(context: Context): Boolean = runCatching {
        val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(WORK_NAME).get()
        infos.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }
    }.getOrDefault(false)

    fun postUpdateNotification(
        context: Context,
        tagName: String,
        versionName: String,
        language: AppLanguage,
    ) {
        if (!StoreNotificationHelper.hasNotificationPermission(context)) return
        val cleanTag = tagName.trim()
        if (!GitHubUpdateChecker.isSafeTag(cleanTag)) return
        val eventKey = GitHubUpdateChecker.buildNotificationEventKey(cleanTag)
        val target = NotificationTarget.AppUpdate(
            versionTag = cleanTag,
            eventId = eventKey,
        )
        val notificationId = NotificationRouter.notificationIdFor(
            NotificationRouter.APP_SCOPE_STORE_ID,
            eventKey,
        )
        val payload = NotificationPayload(
            releaseTag = cleanTag,
            versionName = versionName.trim(),
        )
        val title = NotificationFormatter.titleFor(
            type = NotificationType.APP_UPDATE_AVAILABLE,
            payload = payload,
            resourceLabel = cleanTag,
            language = language,
        )
        val body = NotificationFormatter.bodyFor(
            type = NotificationType.APP_UPDATE_AVAILABLE,
            payload = payload,
            resourceLabel = cleanTag,
            language = language,
        )
        val bodyPendingIntent = NotificationRouter.buildPendingIntent(context, target, isAction = false)
        val actionPendingIntent = NotificationRouter.buildPendingIntent(context, target, isAction = true)
        val actionLabel = NotificationRouter.actionLabelFor(NotificationType.APP_UPDATE_AVAILABLE, language)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSilent(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(bodyPendingIntent)
            .addAction(0, actionLabel, actionPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    internal fun shouldRetry(kind: UpdateErrorKind, runAttemptCount: Int): Boolean =
        (kind == UpdateErrorKind.NETWORK || kind == UpdateErrorKind.HTTP) &&
            runAttemptCount < MAX_RETRY_ATTEMPTS
}

/**
 * Dedicated periodic WorkManager worker that checks the official WooManager GitHub Releases
 * approximately every 24 hours. Completely independent from WooCommerce store synchronization
 * and store notification category toggles.
 */
class AppUpdateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? WooManagerApp ?: return Result.success()
        val container = app.container
        val settings = container.preferences.settingsFlow.first()
        if (!settings.autoCheckUpdates) return Result.success()

        return when (val res = GitHubUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)) {
            is UpdateCheckResult.UpdateAvailable -> {
                val now = System.currentTimeMillis()
                container.preferences.setLastUpdateCheckAt(now)
                GitHubUpdateChecker.encodeCachedRelease(res.release)?.let { json ->
                    container.preferences.setCachedUpdateJson(json)
                }
                val isSkipped = res.release.tagName == settings.dismissedUpdateTag
                if (!isSkipped) {
                    val insertedId = container.notificationRepository.recordAppUpdateIfNew(
                        tagName = res.release.tagName,
                        versionName = res.release.versionName,
                        timestamp = now,
                    )
                    if (insertedId != null && insertedId > 0L) {
                        AppUpdateScheduler.postUpdateNotification(
                            context = applicationContext,
                            tagName = res.release.tagName,
                            versionName = res.release.versionName,
                            language = settings.language,
                        )
                    }
                }
                Result.success()
            }
            is UpdateCheckResult.UpToDate -> {
                container.preferences.setLastUpdateCheckAt(System.currentTimeMillis())
                container.preferences.setCachedUpdateJson("")
                Result.success()
            }
            is UpdateCheckResult.Error -> {
                if (AppUpdateScheduler.shouldRetry(res.kind, runAttemptCount)) {
                    Result.retry()
                } else {
                    Result.success()
                }
            }
        }
    }
}
