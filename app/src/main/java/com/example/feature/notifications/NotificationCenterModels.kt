package com.example.feature.notifications

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.core.network.DiagnosticSanitizer
import com.example.core.network.HealthErrorCategory
import com.example.core.network.WooNetworkFactory
import com.example.core.security.UserSettings
import com.example.data.local.NotificationDao
import com.example.data.local.NotificationRecordEntity
import com.example.data.local.NotifiedEventEntity
import com.example.data.local.WooCacheDao
import com.example.domain.model.OrderStatusHelper
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

enum class NotificationCategory(val wireValue: String) {
    ORDERS("orders"),
    INVENTORY("inventory"),
    REVIEWS("reviews"),
    CONNECTION("connection"),
    SYSTEM("system");

    fun label(language: AppLanguage): String {
        val isFa = language == AppLanguage.FA
        return when (this) {
            ORDERS -> if (isFa) "سفارش‌ها" else "Orders"
            INVENTORY -> if (isFa) "موجودی" else "Inventory"
            REVIEWS -> if (isFa) "دیدگاه‌ها" else "Reviews"
            CONNECTION -> if (isFa) "اتصال و همگام‌سازی" else "Connection"
            SYSTEM -> if (isFa) "سیستم" else "System"
        }
    }

    fun isEnabledIn(settings: UserSettings): Boolean = when (this) {
        ORDERS -> settings.notifyOrders
        INVENTORY -> settings.notifyInventory
        REVIEWS -> settings.notifyReviews
        CONNECTION -> settings.notifyConnectionErrors
        SYSTEM -> true
    }

    companion object {
        fun forType(type: NotificationType): NotificationCategory = when (type) {
            NotificationType.NEW_ORDER,
            NotificationType.ORDER_STATUS_CHANGE -> ORDERS
            NotificationType.LOW_STOCK,
            NotificationType.OUT_OF_STOCK -> INVENTORY
            NotificationType.PRODUCT_REVIEW -> REVIEWS
            NotificationType.STORE_CONNECTION_ERROR -> CONNECTION
            NotificationType.APP_UPDATE_AVAILABLE -> SYSTEM
        }

        fun fromWireValue(raw: String?): NotificationCategory? =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class NotificationReadFilter {
    ALL,
    UNREAD,
    READ,
}

data class NotificationFilterState(
    val readFilter: NotificationReadFilter = NotificationReadFilter.ALL,
    val storeId: String? = null, // null = all stores
    val category: NotificationCategory? = null, // null = all categories
)

/**
 * Structured, minimized, non-sensitive event payload stored as JSON in Room so notification
 * titles and descriptions localize dynamically when the user switches FA <-> EN.
 * NEVER stores API keys, secrets, auth headers, emails, phones, or full addresses.
 */
@JsonClass(generateAdapter = true)
data class NotificationPayload(
    val orderNumber: String = "",
    val statusSlug: String = "",
    val customerLabel: String = "",
    val productName: String = "",
    val stockQuantity: Int? = null,
    val reviewerName: String = "",
    val errorCategory: String = "",
    val httpCode: Int? = null,
    val releaseTag: String = "",
    val versionName: String = "",
    val fallbackTitle: String = "",
    val fallbackBody: String = "",
)

data class NotificationRecord(
    val id: Long,
    val storeId: String,
    val storeName: String,
    val eventKey: String,
    val type: NotificationType,
    val category: NotificationCategory,
    val targetType: String,
    val targetResourceId: Long,
    val secondaryResourceId: Long,
    val resourceLabel: String,
    val payload: NotificationPayload,
    val createdAt: Long,
    val isRead: Boolean,
    val readAt: Long?,
    val systemNotificationId: Int,
) {
    fun toTarget(): NotificationTarget? {
        if (storeId.isBlank()) return null
        return when (type) {
            NotificationType.NEW_ORDER,
            NotificationType.ORDER_STATUS_CHANGE -> {
                if (targetResourceId <= 0L) null
                else NotificationTarget.OrderDetail(type, storeId, targetResourceId, eventKey)
            }
            NotificationType.LOW_STOCK,
            NotificationType.OUT_OF_STOCK -> {
                if (targetResourceId <= 0L) null
                else NotificationTarget.ProductDetail(type, storeId, targetResourceId, eventKey)
            }
            NotificationType.PRODUCT_REVIEW -> {
                if (targetResourceId <= 0L) null
                else NotificationTarget.ProductReview(type, storeId, targetResourceId, secondaryResourceId, eventKey)
            }
            NotificationType.STORE_CONNECTION_ERROR -> {
                if (storeId == NotificationRouter.APP_SCOPE_STORE_ID) null
                else NotificationTarget.StoreHealth(type, storeId, eventKey)
            }
            NotificationType.APP_UPDATE_AVAILABLE -> {
                val tag = payload.releaseTag.ifBlank { resourceLabel }.trim()
                if (tag.isBlank()) null
                else NotificationTarget.AppUpdate(
                    type = type,
                    storeId = NotificationRouter.APP_SCOPE_STORE_ID,
                    versionTag = tag,
                    eventId = eventKey,
                )
            }
        }
    }
}

object NotificationFormatter {
    private val payloadAdapter = WooNetworkFactory.moshi.adapter(NotificationPayload::class.java)

    fun encodePayload(payload: NotificationPayload): String =
        runCatching {
            val sanitized = payload.copy(
                customerLabel = DiagnosticSanitizer.sanitize(payload.customerLabel).take(60),
                productName = DiagnosticSanitizer.sanitize(payload.productName).take(100),
                reviewerName = DiagnosticSanitizer.sanitize(payload.reviewerName).take(60),
                releaseTag = payload.releaseTag.trim().take(64),
                versionName = payload.versionName.trim().take(64),
                fallbackTitle = DiagnosticSanitizer.sanitize(payload.fallbackTitle).take(120),
                fallbackBody = DiagnosticSanitizer.sanitize(payload.fallbackBody).take(220),
            )
            payloadAdapter.toJson(sanitized)
        }.getOrDefault("{}")

    fun decodePayload(json: String): NotificationPayload =
        runCatching { payloadAdapter.fromJson(json) }.getOrNull() ?: NotificationPayload()

    fun title(record: NotificationRecord, language: AppLanguage): String =
        titleFor(record.type, record.payload, record.resourceLabel, language)

    fun titleFor(
        type: NotificationType,
        payload: NotificationPayload,
        resourceLabel: String,
        language: AppLanguage,
    ): String {
        val isFa = language == AppLanguage.FA
        val orderNum = payload.orderNumber.ifBlank { resourceLabel }
        return when (type) {
            NotificationType.NEW_ORDER ->
                if (isFa) "سفارش جدید #$orderNum" else "New order #$orderNum"
            NotificationType.ORDER_STATUS_CHANGE ->
                if (isFa) "تغییر وضعیت سفارش #$orderNum" else "Order #$orderNum updated"
            NotificationType.LOW_STOCK ->
                if (isFa) "هشدار کاهش موجودی" else "Low stock alert"
            NotificationType.OUT_OF_STOCK ->
                if (isFa) "اتمام موجودی کالا" else "Out of stock"
            NotificationType.PRODUCT_REVIEW ->
                if (isFa) "دیدگاه جدید محصول" else "New product review"
            NotificationType.STORE_CONNECTION_ERROR ->
                if (isFa) "خطای اتصال فروشگاه" else "Store connection issue"
            NotificationType.APP_UPDATE_AVAILABLE ->
                if (isFa) "نسخه جدید WooManager منتشر شد!" else "A new WooManager update is available!"
        }.ifBlank { payload.fallbackTitle }
    }

    fun body(record: NotificationRecord, language: AppLanguage): String =
        bodyFor(record.type, record.payload, record.resourceLabel, language)

    fun bodyFor(
        type: NotificationType,
        payload: NotificationPayload,
        resourceLabel: String,
        language: AppLanguage,
    ): String {
        val isFa = language == AppLanguage.FA
        return when (type) {
            NotificationType.NEW_ORDER,
            NotificationType.ORDER_STATUS_CHANGE -> {
                val slug = OrderStatusHelper.normalizeSlug(payload.statusSlug)
                val statusLabel = OrderStatusHelper.standardLabel(slug, isFa)
                    ?: OrderStatusHelper.humanizeSlug(slug)
                val parts = buildList {
                    if (statusLabel.isNotBlank()) {
                        add(if (isFa) "وضعیت: $statusLabel" else "Status: $statusLabel")
                    }
                    if (payload.customerLabel.isNotBlank()) {
                        add(payload.customerLabel)
                    }
                }
                parts.joinToString(" • ").ifBlank { payload.fallbackBody }
            }
            NotificationType.LOW_STOCK,
            NotificationType.OUT_OF_STOCK -> {
                val name = payload.productName.ifBlank { resourceLabel }
                val qty = payload.stockQuantity
                if (qty != null && type == NotificationType.LOW_STOCK) {
                    val qtyText = PersianNumbers.formatDigits(qty.toString(), isFa)
                    if (isFa) "$name (موجودی: $qtyText)" else "$name (Stock: $qtyText)"
                } else {
                    name.ifBlank { payload.fallbackBody }
                }
            }
            NotificationType.PRODUCT_REVIEW -> {
                val productLabel = payload.productName.ifBlank { resourceLabel }
                val reviewer = payload.reviewerName
                when {
                    reviewer.isNotBlank() && productLabel.isNotBlank() ->
                        if (isFa) "$reviewer روی $productLabel" else "$reviewer on $productLabel"
                    productLabel.isNotBlank() -> productLabel
                    else -> payload.fallbackBody
                }
            }
            NotificationType.STORE_CONNECTION_ERROR -> {
                val cat = HealthErrorCategory.entries.firstOrNull {
                    it.name.equals(payload.errorCategory, ignoreCase = true)
                }
                val label = cat?.label(language) ?: payload.fallbackBody
                val codePart = payload.httpCode?.let { " (HTTP $it)" }.orEmpty()
                "$label$codePart".trim()
            }
            NotificationType.APP_UPDATE_AVAILABLE -> {
                val tag = payload.releaseTag.ifBlank { resourceLabel }.trim()
                val displayTag = if (tag.isNotBlank()) tag else payload.versionName
                if (displayTag.isNotBlank()) {
                    if (isFa) "نسخه $displayTag آماده بررسی و دانلود است."
                    else "Version $displayTag is ready to review and download."
                } else {
                    payload.fallbackBody.ifBlank {
                        if (isFa) "نسخه جدید برنامه آماده است." else "A new version is ready."
                    }
                }
            }
        }
    }

    fun formatDateSection(
        epochMillis: Long,
        calendarType: CalendarType,
        language: AppLanguage,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val isFa = language == AppLanguage.FA
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val targetDate = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
        return when (targetDate) {
            today -> if (isFa) "امروز" else "Today"
            today.minusDays(1) -> if (isFa) "دیروز" else "Yesterday"
            else -> JalaliCalendar.format(targetDate, calendarType, language)
        }
    }

    fun dateGroupKey(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()

    fun formatRelativeTime(
        epochMillis: Long,
        calendarType: CalendarType,
        language: AppLanguage,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val isFa = language == AppLanguage.FA
        val diffMs = (nowMillis - epochMillis).coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs)
        val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
        val days = TimeUnit.MILLISECONDS.toDays(diffMs)
        return when {
            minutes < 1 -> if (isFa) "لحظاتی پیش" else "Just now"
            minutes < 60 -> {
                val m = PersianNumbers.formatDigits(minutes.toString(), isFa)
                if (isFa) "$m دقیقه پیش" else "$m min ago"
            }
            hours < 24 -> {
                val h = PersianNumbers.formatDigits(hours.toString(), isFa)
                if (isFa) "$h ساعت پیش" else "$h h ago"
            }
            days == 1L -> if (isFa) "دیروز" else "Yesterday"
            else -> JalaliCalendar.formatTimestamp(epochMillis, calendarType = calendarType, language = language)
        }
    }

    fun toDomain(entity: NotificationRecordEntity): NotificationRecord {
        val type = NotificationType.fromWireValue(entity.type) ?: NotificationType.NEW_ORDER
        val category = NotificationCategory.fromWireValue(entity.category) ?: NotificationCategory.forType(type)
        return NotificationRecord(
            id = entity.id,
            storeId = entity.storeId,
            storeName = entity.storeName,
            eventKey = entity.eventKey,
            type = type,
            category = category,
            targetType = entity.targetType,
            targetResourceId = entity.targetResourceId,
            secondaryResourceId = entity.secondaryResourceId,
            resourceLabel = entity.resourceLabel,
            payload = decodePayload(entity.payloadJson),
            createdAt = entity.createdAt,
            isRead = entity.isRead,
            readAt = entity.readAt,
            systemNotificationId = entity.systemNotificationId,
        )
    }

    fun toEntity(record: NotificationRecord): NotificationRecordEntity = NotificationRecordEntity(
        id = record.id,
        storeId = record.storeId,
        storeName = record.storeName,
        eventKey = record.eventKey,
        type = record.type.wireValue,
        category = record.category.wireValue,
        targetType = record.targetType,
        targetResourceId = record.targetResourceId,
        secondaryResourceId = record.secondaryResourceId,
        resourceLabel = record.resourceLabel,
        payloadJson = encodePayload(record.payload),
        createdAt = record.createdAt,
        isRead = record.isRead,
        readAt = record.readAt,
        systemNotificationId = record.systemNotificationId,
    )

    fun badgeText(unreadCount: Int, language: AppLanguage): String? {
        if (unreadCount <= 0) return null
        val isFa = language == AppLanguage.FA
        return if (unreadCount > 99) {
            if (isFa) "۹۹+" else "99+"
        } else {
            PersianNumbers.formatDigits(unreadCount.toString(), isFa)
        }
    }
}

/**
 * Single repository backing the in-app Notification Center and unified notification pipeline.
 * Ensures deleting or pruning history NEVER clears the deduplication ledger (`notified_events`),
 * and automatically cancels matching Android system notifications when deleted.
 */
class NotificationRepository(
    private val appContext: Context,
    private val notificationDao: NotificationDao,
    private val cacheDao: WooCacheDao,
) {
    val allNotifications: Flow<List<NotificationRecord>> =
        notificationDao.observeAll().map { rows -> rows.map(NotificationFormatter::toDomain) }

    val unreadCount: Flow<Int> = notificationDao.observeUnreadCount()

    fun observeUnreadCountForStore(storeId: String): Flow<Int> =
        notificationDao.observeUnreadCountForStore(storeId)

    /**
     * Atomically checks the deduplication ledger and inserts a new notification history record.
     * Returns the inserted record ID (> 0) if this is a brand-new event, or null if already processed.
     */
    suspend fun recordEventIfNew(
        storeId: String,
        storeName: String,
        target: NotificationTarget,
        resourceLabel: String,
        payload: NotificationPayload,
        systemNotificationId: Int,
        timestamp: Long = System.currentTimeMillis(),
    ): Long? {
        if (storeId.isBlank() || target.eventId.isBlank()) return null
        if (cacheDao.hasNotified(storeId, target.eventId) > 0) return null

        val entity = NotificationRecordEntity(
            storeId = storeId,
            storeName = storeName.ifBlank { storeId },
            eventKey = target.eventId,
            type = target.type.wireValue,
            category = NotificationCategory.forType(target.type).wireValue,
            targetType = target::class.simpleName.orEmpty(),
            targetResourceId = target.primaryEntityId,
            secondaryResourceId = (target as? NotificationTarget.ProductReview)?.productId ?: 0L,
            resourceLabel = resourceLabel.take(80),
            payloadJson = NotificationFormatter.encodePayload(payload),
            createdAt = timestamp,
            isRead = false,
            readAt = null,
            systemNotificationId = systemNotificationId,
        )
        val insertedId = notificationDao.insertIgnore(entity)
        cacheDao.markNotified(NotifiedEventEntity(storeId, target.eventId, timestamp))
        return if (insertedId > 0L) insertedId else null
    }

    /**
     * Records an application-level update notification strictly once per release tag.
     * Uses [NotificationRouter.APP_SCOPE_STORE_ID] so it is never tied to a WooCommerce store.
     */
    suspend fun recordAppUpdateIfNew(
        tagName: String,
        versionName: String,
        timestamp: Long = System.currentTimeMillis(),
    ): Long? {
        val cleanTag = tagName.trim()
        if (!com.example.core.network.GitHubUpdateChecker.isSafeTag(cleanTag)) return null
        val eventKey = com.example.core.network.GitHubUpdateChecker.buildNotificationEventKey(cleanTag)
        val target = NotificationTarget.AppUpdate(
            versionTag = cleanTag,
            eventId = eventKey,
        )
        val systemId = NotificationRouter.notificationIdFor(NotificationRouter.APP_SCOPE_STORE_ID, eventKey)
        return recordEventIfNew(
            storeId = NotificationRouter.APP_SCOPE_STORE_ID,
            storeName = "WooManager",
            target = target,
            resourceLabel = cleanTag,
            payload = NotificationPayload(
                releaseTag = cleanTag,
                versionName = versionName.trim(),
            ),
            systemNotificationId = systemId,
            timestamp = timestamp,
        )
    }

    suspend fun markRead(id: Long, readAt: Long = System.currentTimeMillis()) {
        notificationDao.markRead(id, readAt)
    }

    suspend fun markUnread(id: Long) {
        notificationDao.markUnread(id)
    }

    suspend fun markReadByEvent(storeId: String, eventKey: String, readAt: Long = System.currentTimeMillis()) {
        if (storeId.isBlank() || eventKey.isBlank()) return
        notificationDao.markReadByEvent(storeId, eventKey, readAt)
    }

    suspend fun markReadByIds(ids: List<Long>, readAt: Long = System.currentTimeMillis()) {
        if (ids.isEmpty()) return
        notificationDao.markReadByIds(ids, readAt)
    }

    suspend fun markUnreadByIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        notificationDao.markUnreadByIds(ids)
    }

    suspend fun markAllRead(storeId: String? = null, readAt: Long = System.currentTimeMillis()) {
        if (storeId.isNullOrBlank()) {
            notificationDao.markAllRead(readAt)
        } else {
            notificationDao.markAllReadForStore(storeId, readAt)
        }
    }

    /**
     * Deletes a single notification from history and cancels its Android system notification.
     * Returns the deleted [NotificationRecord] so callers can offer an immediate Undo Snackbar.
     * NEVER touches WooCommerce API or the `notified_events` deduplication table.
     */
    suspend fun deleteById(id: Long): NotificationRecord? {
        val existing = notificationDao.getById(id) ?: return null
        val domain = NotificationFormatter.toDomain(existing)
        notificationDao.deleteById(id)
        cancelSystemNotification(existing.systemNotificationId)
        return domain
    }

    suspend fun deleteByIds(ids: List<Long>): List<NotificationRecord> {
        if (ids.isEmpty()) return emptyList()
        val existing = notificationDao.getByIds(ids)
        notificationDao.deleteByIds(ids)
        existing.forEach { cancelSystemNotification(it.systemNotificationId) }
        return existing.map(NotificationFormatter::toDomain)
    }

    suspend fun clearAll(storeId: String? = null) {
        if (storeId.isNullOrBlank()) {
            notificationDao.deleteAll()
            runCatching { NotificationManagerCompat.from(appContext).cancelAll() }
        } else {
            notificationDao.deleteAllForStore(storeId)
        }
    }

    suspend fun restore(records: List<NotificationRecord>) {
        if (records.isEmpty()) return
        notificationDao.restoreAll(records.map(NotificationFormatter::toEntity))
    }

    /**
     * Applies retention policy cleanly on history records ONLY.
     * Deduplication records in `notified_events` are retained far longer (180 days minimum) so
     * deleting expired history never causes old alerts to be re-delivered.
     */
    suspend fun applyRetentionPolicy(retentionDays: Int, nowMillis: Long = System.currentTimeMillis()): Int {
        val deletedHistory = if (retentionDays in setOf(7, 30, 90)) {
            val cutoff = nowMillis - TimeUnit.DAYS.toMillis(retentionDays.toLong())
            notificationDao.deleteOlderThan(cutoff)
        } else {
            0
        }
        // Safe upper-bound maintenance for deduplication ledger (never less than 180 days).
        val dedupCutoff = nowMillis - TimeUnit.DAYS.toMillis(maxOf(180, retentionDays + 90).toLong())
        cacheDao.pruneExpiredNotifiedEvents(dedupCutoff)
        return deletedHistory
    }

    private fun cancelSystemNotification(systemNotificationId: Int) {
        if (systemNotificationId > 0) {
            runCatching {
                NotificationManagerCompat.from(appContext).cancel(systemNotificationId)
            }
        }
    }
}
