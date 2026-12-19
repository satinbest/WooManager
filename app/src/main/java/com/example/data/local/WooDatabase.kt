package com.example.data.local

import androidx.room.*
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

@Entity(tableName = "notified_events", primaryKeys = ["storeId", "eventKey"])
data class NotifiedEventEntity(
    val storeId: String,
    val eventKey: String,
    val notifiedAt: Long,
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

    // Products
    @Query("SELECT * FROM cached_products WHERE storeId = :storeId ORDER BY productId DESC")
    fun observeProducts(storeId: String): Flow<List<CachedProductEntity>>

    @Query("SELECT * FROM cached_products WHERE storeId = :storeId ORDER BY productId DESC")
    suspend fun getProducts(storeId: String): List<CachedProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(items: List<CachedProductEntity>)

    @Query("DELETE FROM cached_products WHERE storeId = :storeId")
    suspend fun clearProducts(storeId: String)

    // Customers
    @Query("SELECT * FROM cached_customers WHERE storeId = :storeId ORDER BY customerId DESC")
    fun observeCustomers(storeId: String): Flow<List<CachedCustomerEntity>>

    @Query("SELECT * FROM cached_customers WHERE storeId = :storeId ORDER BY customerId DESC")
    suspend fun getCustomers(storeId: String): List<CachedCustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomers(items: List<CachedCustomerEntity>)

    @Query("DELETE FROM cached_customers WHERE storeId = :storeId")
    suspend fun clearCustomers(storeId: String)

    // Reports
    @Query("SELECT * FROM cached_reports WHERE storeId = :storeId AND reportKey = :key LIMIT 1")
    suspend fun getReport(storeId: String, key: String): CachedReportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReport(item: CachedReportEntity)

    @Query("DELETE FROM cached_reports WHERE storeId = :storeId")
    suspend fun clearReports(storeId: String)

    // Notification deduplication
    @Query("SELECT COUNT(*) FROM notified_events WHERE storeId = :storeId AND eventKey = :eventKey")
    suspend fun hasNotified(storeId: String, eventKey: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markNotified(event: NotifiedEventEntity)

    @Query("DELETE FROM notified_events WHERE storeId = :storeId")
    suspend fun clearNotified(storeId: String)
}

@Database(
    entities = [
        CachedOrderEntity::class,
        CachedProductEntity::class,
        CachedCustomerEntity::class,
        CachedReportEntity::class,
        NotifiedEventEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class WooDatabase : RoomDatabase() {
    abstract fun cacheDao(): WooCacheDao
}
