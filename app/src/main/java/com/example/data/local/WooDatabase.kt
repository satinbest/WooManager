package com.example.data.local

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Multi-store isolated offline cache entities. Every primary key is scoped by (storeId, entityId)
 * so switching or clearing one store NEVER leaks or affects another store's cached data.
 */
@Entity(tableName = "cached_orders", primaryKeys = ["storeId", "orderId"])
data class CachedOrderEntity(
    val storeId: String,
    val orderId: Long,
    val number: String,
    val status: String,
    val dateCreated: String,
    val total: String,
    val customerName: String,
    val jsonPayload: String,
    val cachedAt: Long,
)

@Entity(tableName = "cached_products", primaryKeys = ["storeId", "productId"])
data class CachedProductEntity(
    val storeId: String,
    val productId: Long,
    val name: String,
    val sku: String,
    val status: String,
    val stockStatus: String,
    val stockQuantity: Int?,
    val jsonPayload: String,
    val cachedAt: Long,
)

@Entity(tableName = "cached_customers", primaryKeys = ["storeId", "customerId"])
data class CachedCustomerEntity(
    val storeId: String,
    val customerId: Long,
    val displayName: String,
    val email: String,
    val jsonPayload: String,
    val cachedAt: Long,
)

@Entity(tableName = "cached_reports", primaryKeys = ["storeId", "reportKey"])
data class CachedReportEntity(
    val storeId: String,
    val reportKey: String,
    val jsonPayload: String,
    val cachedAt: Long,
)

/**
 * Event deduplication ledger. Kept STRICTLY SEPARATE from [NotificationRecordEntity] so
 * deleting notifications, clearing history, or running retention cleanup NEVER resets
 * event processing state or causes old events to be re-notified.
 */
@Entity(
    tableName = "notified_events",
    primaryKeys = ["storeId", "eventKey"],
    indices = [Index(value = ["notifiedAt"], name = "index_notified_events_notifiedAt")],
)
data class NotifiedEventEntity(
    val storeId: String,
    val eventKey: String,
    val notifiedAt: Long,
)

/**
 * Persistent in-app notification history entity.
 * Stores structured non-sensitive event payload JSON so titles and descriptions render dynamically
 * in the user's currently selected app language (FA/EN) and calendar (Jalali/Gregorian).
 */
@Entity(
    tableName = "notifications",
    indices = [
        Index(value = ["storeId"], name = "index_notifications_storeId"),
        Index(value = ["createdAt"], name = "index_notifications_createdAt"),
        Index(value = ["isRead"], name = "index_notifications_isRead"),
        Index(value = ["type"], name = "index_notifications_type"),
        Index(value = ["storeId", "eventKey"], unique = true, name = "index_notifications_storeId_eventKey"),
    ],
)
data class NotificationRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val storeId: String,
    val storeName: String,
    val eventKey: String,
    val type: String,
    val category: String,
    val targetType: String,
    val targetResourceId: Long = 0L,
    val secondaryResourceId: Long = 0L,
    val resourceLabel: String = "",
    val payloadJson: String = "{}",
    val createdAt: Long,
    val isRead: Boolean = false,
    val readAt: Long? = null,
    val systemNotificationId: Int = 0,
)

@Dao
interface WooCacheDao {
    // Orders
    @Query("SELECT * FROM cached_orders WHERE storeId = :storeId ORDER BY orderId DESC")
    fun observeOrders(storeId: String): Flow<List<CachedOrderEntity>>

    @Query("SELECT * FROM cached_orders WHERE storeId = :storeId ORDER BY orderId DESC")
    suspend fun getOrders(storeId: String): List<CachedOrderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrders(items: List<CachedOrderEntity>)

    @Query("DELETE FROM cached_orders WHERE storeId = :storeId")
    suspend fun clearOrders(storeId: String)

    @Query("DELETE FROM cached_orders WHERE storeId = :storeId AND orderId = :orderId")
    suspend fun deleteOrderById(storeId: String, orderId: Long)

    // Products
    @Query("SELECT * FROM cached_products WHERE storeId = :storeId ORDER BY productId DESC")
    fun observeProducts(storeId: String): Flow<List<CachedProductEntity>>

    @Query("SELECT * FROM cached_products WHERE storeId = :storeId ORDER BY productId DESC")
    suspend fun getProducts(storeId: String): List<CachedProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(items: List<CachedProductEntity>)

    @Query("DELETE FROM cached_products WHERE storeId = :storeId")
    suspend fun clearProducts(storeId: String)

    @Query("DELETE FROM cached_products WHERE storeId = :storeId AND productId = :productId")
    suspend fun deleteProductById(storeId: String, productId: Long)

    // Customers
    @Query("SELECT * FROM cached_customers WHERE storeId = :storeId ORDER BY customerId DESC")
    fun observeCustomers(storeId: String): Flow<List<CachedCustomerEntity>>

    @Query("SELECT * FROM cached_customers WHERE storeId = :storeId ORDER BY customerId DESC")
    suspend fun getCustomers(storeId: String): List<CachedCustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomers(items: List<CachedCustomerEntity>)

    @Query("DELETE FROM cached_customers WHERE storeId = :storeId")
    suspend fun clearCustomers(storeId: String)

    @Query("DELETE FROM cached_customers WHERE storeId = :storeId AND customerId = :customerId")
    suspend fun deleteCustomerById(storeId: String, customerId: Long)

    // Reports
    @Query("SELECT * FROM cached_reports WHERE storeId = :storeId AND reportKey = :key LIMIT 1")
    suspend fun getReport(storeId: String, key: String): CachedReportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReport(item: CachedReportEntity)

    @Query("DELETE FROM cached_reports WHERE storeId = :storeId")
    suspend fun clearReports(storeId: String)

    // Notification deduplication ledger (kept separate from Notification history!)
    @Query("SELECT COUNT(*) FROM notified_events WHERE storeId = :storeId AND eventKey = :eventKey")
    suspend fun hasNotified(storeId: String, eventKey: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markNotified(event: NotifiedEventEntity): Long

    @Query("DELETE FROM notified_events WHERE storeId = :storeId")
    suspend fun clearNotified(storeId: String)

    @Query("DELETE FROM notified_events WHERE notifiedAt < :olderThanMs")
    suspend fun pruneExpiredNotifiedEvents(olderThanMs: Long): Int
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<NotificationRecordEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0 AND storeId = :storeId")
    fun observeUnreadCountForStore(storeId: String): Flow<Int>

    @Query("SELECT * FROM notifications WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NotificationRecordEntity?

    @Query("SELECT * FROM notifications WHERE storeId = :storeId AND eventKey = :eventKey LIMIT 1")
    suspend fun getByEvent(storeId: String, eventKey: String): NotificationRecordEntity?

    @Query("SELECT * FROM notifications WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<NotificationRecordEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: NotificationRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreAll(items: List<NotificationRecordEntity>)

    @Query("UPDATE notifications SET isRead = 1, readAt = :readAt WHERE id = :id")
    suspend fun markRead(id: Long, readAt: Long)

    @Query("UPDATE notifications SET isRead = 0, readAt = NULL WHERE id = :id")
    suspend fun markUnread(id: Long)

    @Query("UPDATE notifications SET isRead = 1, readAt = :readAt WHERE storeId = :storeId AND eventKey = :eventKey AND isRead = 0")
    suspend fun markReadByEvent(storeId: String, eventKey: String, readAt: Long)

    @Query("UPDATE notifications SET isRead = 1, readAt = :readAt WHERE id IN (:ids)")
    suspend fun markReadByIds(ids: List<Long>, readAt: Long)

    @Query("UPDATE notifications SET isRead = 0, readAt = NULL WHERE id IN (:ids)")
    suspend fun markUnreadByIds(ids: List<Long>)

    @Query("UPDATE notifications SET isRead = 1, readAt = :readAt WHERE isRead = 0")
    suspend fun markAllRead(readAt: Long)

    @Query("UPDATE notifications SET isRead = 1, readAt = :readAt WHERE storeId = :storeId AND isRead = 0")
    suspend fun markAllReadForStore(storeId: String, readAt: Long)

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notifications WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM notifications WHERE storeId = :storeId")
    suspend fun deleteAllForStore(storeId: String)

    @Query("DELETE FROM notifications")
    suspend fun deleteAll()

    @Query("DELETE FROM notifications WHERE createdAt < :cutoffMs")
    suspend fun deleteOlderThan(cutoffMs: Long): Int
}

@Database(
    entities = [
        CachedOrderEntity::class,
        CachedProductEntity::class,
        CachedCustomerEntity::class,
        CachedReportEntity::class,
        NotifiedEventEntity::class,
        NotificationRecordEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class WooDatabase : RoomDatabase() {
    abstract fun cacheDao(): WooCacheDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        /**
         * Non-destructive migration from v1 to v2:
         * - Creates persistent `notifications` history table and indexes.
         * - Adds timestamp index on `notified_events` for efficient retention pruning.
         * - Leaves all existing cached orders, products, customers, reports, and notified events untouched.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notifications` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `storeId` TEXT NOT NULL,
                        `storeName` TEXT NOT NULL,
                        `eventKey` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `targetType` TEXT NOT NULL,
                        `targetResourceId` INTEGER NOT NULL,
                        `secondaryResourceId` INTEGER NOT NULL,
                        `resourceLabel` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        `readAt` INTEGER,
                        `systemNotificationId` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notifications_storeId` ON `notifications` (`storeId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notifications_createdAt` ON `notifications` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notifications_isRead` ON `notifications` (`isRead`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notifications_type` ON `notifications` (`type`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_notifications_storeId_eventKey` ON `notifications` (`storeId`, `eventKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notified_events_notifiedAt` ON `notified_events` (`notifiedAt`)")
            }
        }
    }
}
