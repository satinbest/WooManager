package com.example.feature.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.MainActivity
import com.example.core.localization.AppLanguage
import java.security.MessageDigest

/**
 * Supported notification types mapped to deep-link destinations inside WooManager.
 */
enum class NotificationType(val wireValue: String) {
    NEW_ORDER("new_order"),
    ORDER_STATUS_CHANGE("order_status_change"),
    LOW_STOCK("low_stock"),
    OUT_OF_STOCK("out_of_stock"),
    PRODUCT_REVIEW("product_review"),
    STORE_CONNECTION_ERROR("store_connection_error"),
    APP_UPDATE_AVAILABLE("app_update_available");

    companion object {
        fun fromWireValue(raw: String?): NotificationType? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.wireValue.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

/**
 * Typed, validated deep-link destination parsed from a notification Intent or in-app Notification Center item.
 */
sealed class NotificationTarget {
    abstract val type: NotificationType
    abstract val storeId: String
    abstract val eventId: String

    data class OrderDetail(
        override val type: NotificationType,
        override val storeId: String,
        val orderId: Long,
        override val eventId: String,
    ) : NotificationTarget()

    data class ProductDetail(
        override val type: NotificationType,
        override val storeId: String,
        val productId: Long,
        override val eventId: String,
    ) : NotificationTarget()

    data class ProductReview(
        override val type: NotificationType,
        override val storeId: String,
        val reviewId: Long,
        val productId: Long = 0L,
        override val eventId: String,
    ) : NotificationTarget()

    data class StoreHealth(
        override val type: NotificationType = NotificationType.STORE_CONNECTION_ERROR,
        override val storeId: String,
        override val eventId: String,
    ) : NotificationTarget()

    data class AppUpdate(
        override val type: NotificationType = NotificationType.APP_UPDATE_AVAILABLE,
        override val storeId: String = NotificationRouter.APP_SCOPE_STORE_ID,
        val versionTag: String,
        override val eventId: String,
    ) : NotificationTarget()

    val primaryEntityId: Long
        get() = when (this) {
            is OrderDetail -> orderId
            is ProductDetail -> productId
            is ProductReview -> reviewId
            is StoreHealth -> 0L
            is AppUpdate -> 0L
        }
}

/**
 * Centralized, extensible notification deep-link router shared by BOTH Android system notifications
 * and the in-app Notification Center.
 *
 * Security & collision-prevention guarantees:
 * - Every Intent is explicit (targets [MainActivity]) and uses [PendingIntent.FLAG_IMMUTABLE].
 * - Every PendingIntent carries a unique scheme/path [Uri] AND deterministic store-scoped
 *   requestCode so multiple notifications (even identical order IDs across different stores)
 *   never overwrite each other's payload.
 * - Incoming Intents are strictly validated (known type, bounded non-blank storeId, positive ID
 *   for resource destinations). Invalid or tampered payloads are rejected silently without crashing.
 * - Authentication is NEVER bypassed: MainActivity queues the parsed target until unlocked.
 */
object NotificationRouter {
    const val ACTION_OPEN_TARGET = "com.example.woomanager.ACTION_OPEN_NOTIFICATION_TARGET"
    /** Explicit internal scope identifier for application-level events (never a WooCommerce store). */
    const val APP_SCOPE_STORE_ID = "__woomanager_app__"

    const val EXTRA_SOURCE = "wm_notif_source"
    const val EXTRA_TARGET_TYPE = "wm_notif_type"
    const val EXTRA_STORE_ID = "wm_notif_store_id"
    const val EXTRA_ENTITY_ID = "wm_notif_entity_id"
    const val EXTRA_SECONDARY_ID = "wm_notif_secondary_id"
    const val EXTRA_EVENT_ID = "wm_notif_event_id"
    const val EXTRA_VERSION_TAG = "wm_notif_version_tag"

    private const val SOURCE_VALUE = "woomanager_local_notification"
    private const val URI_SCHEME = "woomanager"
    private const val URI_HOST = "notification"
    private const val MAX_ID_LENGTH = 128

    /**
     * Generates a deterministic positive 31-bit integer ID scoped to (storeId, eventKey).
     * Using SHA-256 minimizes collision risk compared to String.hashCode().
     */
    fun notificationIdFor(storeId: String, eventKey: String): Int {
        val input = "${storeId.trim()}::${eventKey.trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val raw = ((digest[0].toInt() and 0x7F) shl 24) or
            ((digest[1].toInt() and 0xFF) shl 16) or
            ((digest[2].toInt() and 0xFF) shl 8) or
            (digest[3].toInt() and 0xFF)
        return if (raw == 0) 1 else raw
    }

    /**
     * Separate requestCode namespace for notification body vs action button PendingIntents.
     */
    fun requestCodeFor(storeId: String, eventKey: String, isAction: Boolean): Int {
        val suffix = if (isAction) "::action" else "::body"
        return notificationIdFor(storeId, "$eventKey$suffix")
    }

    fun buildTargetUri(target: NotificationTarget): Uri {
        val builder = Uri.Builder()
            .scheme(URI_SCHEME)
            .authority(URI_HOST)
            .appendPath(target.type.wireValue)
            .appendQueryParameter("store", target.storeId)
            .appendQueryParameter("entity", target.primaryEntityId.toString())
            .appendQueryParameter("event", target.eventId)
        if (target is NotificationTarget.ProductReview && target.productId > 0L) {
            builder.appendQueryParameter("product", target.productId.toString())
        }
        if (target is NotificationTarget.AppUpdate && target.versionTag.isNotBlank()) {
            builder.appendQueryParameter("version", target.versionTag)
        }
        return builder.build()
    }

    fun buildLaunchIntent(context: Context, target: NotificationTarget): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_TARGET
            data = buildTargetUri(target)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_SOURCE, SOURCE_VALUE)
            putExtra(EXTRA_TARGET_TYPE, target.type.wireValue)
            putExtra(EXTRA_STORE_ID, target.storeId)
            putExtra(EXTRA_ENTITY_ID, target.primaryEntityId)
            if (target is NotificationTarget.ProductReview) {
                putExtra(EXTRA_SECONDARY_ID, target.productId)
            }
            if (target is NotificationTarget.AppUpdate) {
                putExtra(EXTRA_VERSION_TAG, target.versionTag)
            }
            putExtra(EXTRA_EVENT_ID, target.eventId)
        }
    }

    fun buildPendingIntent(
        context: Context,
        target: NotificationTarget,
        isAction: Boolean = false,
    ): PendingIntent {
        val intent = buildLaunchIntent(context, target)
        val requestCode = requestCodeFor(target.storeId, target.eventId, isAction)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getActivity(context, requestCode, intent, flags)
    }

    /**
     * Parses and strictly validates an incoming Activity Intent.
     * Returns null for normal launcher intents, malformed payloads, or untrusted extras.
     */
    fun parseIntent(intent: Intent?): NotificationTarget? {
        if (intent == null) return null
        if (intent.action != ACTION_OPEN_TARGET) return null
        if (intent.getStringExtra(EXTRA_SOURCE) != SOURCE_VALUE) return null

        val type = NotificationType.fromWireValue(intent.getStringExtra(EXTRA_TARGET_TYPE)) ?: return null
        val storeId = intent.getStringExtra(EXTRA_STORE_ID)?.trim().orEmpty()
        if (storeId.isEmpty() || storeId.length > MAX_ID_LENGTH || !isSafeIdentifier(storeId)) return null

        val entityId = intent.getLongExtra(EXTRA_ENTITY_ID, -1L)
        val secondaryId = intent.getLongExtra(EXTRA_SECONDARY_ID, 0L).coerceAtLeast(0L)
        val eventId = intent.getStringExtra(EXTRA_EVENT_ID)?.trim().orEmpty()
            .ifBlank { "${type.wireValue}_${storeId}_${entityId}" }
            .take(MAX_ID_LENGTH)

        return when (type) {
            NotificationType.NEW_ORDER,
            NotificationType.ORDER_STATUS_CHANGE -> {
                if (entityId <= 0L) null
                else NotificationTarget.OrderDetail(
                    type = type,
                    storeId = storeId,
                    orderId = entityId,
                    eventId = eventId,
                )
            }
            NotificationType.LOW_STOCK,
            NotificationType.OUT_OF_STOCK -> {
                if (entityId <= 0L) null
                else NotificationTarget.ProductDetail(
                    type = type,
                    storeId = storeId,
                    productId = entityId,
                    eventId = eventId,
                )
            }
            NotificationType.PRODUCT_REVIEW -> {
                if (entityId <= 0L) null
                else NotificationTarget.ProductReview(
                    type = type,
                    storeId = storeId,
                    reviewId = entityId,
                    productId = secondaryId,
                    eventId = eventId,
                )
            }
            NotificationType.STORE_CONNECTION_ERROR -> {
                if (storeId == APP_SCOPE_STORE_ID) null
                else NotificationTarget.StoreHealth(
                    type = type,
                    storeId = storeId,
                    eventId = eventId,
                )
            }
            NotificationType.APP_UPDATE_AVAILABLE -> {
                val versionTag = intent.getStringExtra(EXTRA_VERSION_TAG)?.trim().orEmpty().take(64)
                if (storeId != APP_SCOPE_STORE_ID || versionTag.isBlank() ||
                    !com.example.core.network.GitHubUpdateChecker.isSafeTag(versionTag)
                ) {
                    null
                } else {
                    NotificationTarget.AppUpdate(
                        type = type,
                        storeId = APP_SCOPE_STORE_ID,
                        versionTag = versionTag,
                        eventId = eventId,
                    )
                }
            }
        }
    }

    /**
     * Clears notification routing extras from an Activity Intent once consumed so
     * configuration changes (rotation / theme change) never re-trigger navigation.
     */
    fun clearIntentExtras(intent: Intent?) {
        if (intent == null) return
        if (intent.action == ACTION_OPEN_TARGET) {
            intent.action = null
            intent.data = null
            intent.removeExtra(EXTRA_SOURCE)
            intent.removeExtra(EXTRA_TARGET_TYPE)
            intent.removeExtra(EXTRA_STORE_ID)
            intent.removeExtra(EXTRA_ENTITY_ID)
            intent.removeExtra(EXTRA_SECONDARY_ID)
            intent.removeExtra(EXTRA_EVENT_ID)
            intent.removeExtra(EXTRA_VERSION_TAG)
        }
    }

    fun actionLabelFor(type: NotificationType, language: AppLanguage): String {
        val isFa = language == AppLanguage.FA
        return when (type) {
            NotificationType.NEW_ORDER,
            NotificationType.ORDER_STATUS_CHANGE -> if (isFa) "مشاهده سفارش" else "View Order"
            NotificationType.LOW_STOCK,
            NotificationType.OUT_OF_STOCK -> if (isFa) "مشاهده محصول" else "View Product"
            NotificationType.PRODUCT_REVIEW -> if (isFa) "مشاهده دیدگاه" else "View Review"
            NotificationType.STORE_CONNECTION_ERROR -> if (isFa) "بررسی اتصال" else "View Health"
            NotificationType.APP_UPDATE_AVAILABLE -> if (isFa) "مشاهده بروزرسانی" else "View Update"
        }
    }

    private fun isSafeIdentifier(value: String): Boolean {
        return value.all { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '.' }
    }
}
