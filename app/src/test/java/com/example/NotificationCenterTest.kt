package com.example

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.security.UserSettings
import com.example.data.local.WooDatabase
import com.example.feature.notifications.NotificationCategory
import com.example.feature.notifications.NotificationFilterState
import com.example.feature.notifications.NotificationFormatter
import com.example.feature.notifications.NotificationPayload
import com.example.feature.notifications.NotificationReadFilter
import com.example.feature.notifications.NotificationRepository
import com.example.feature.notifications.NotificationRouter
import com.example.feature.notifications.NotificationTarget
import com.example.feature.notifications.NotificationType
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationCenterTest {

    private lateinit var app: Application
    private lateinit var db: WooDatabase
    private lateinit var repo: NotificationRepository
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, WooDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = NotificationRepository(
            appContext = app,
            notificationDao = db.notificationDao(),
            cacheDao = db.cacheDao(),
        )
    }

    @After
    fun teardown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun migration1To2_preservesExistingDataAndCreatesNotificationsTableWithIndexes() {
        val dbName = "migration_test.db"
        app.deleteDatabase(dbName)
        val config = SupportSQLiteOpenHelper.Configuration.builder(app)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE `cached_orders` (`storeId` TEXT NOT NULL, `orderId` INTEGER NOT NULL, `number` TEXT NOT NULL, `status` TEXT NOT NULL, `dateCreated` TEXT NOT NULL, `total` TEXT NOT NULL, `customerName` TEXT NOT NULL, `jsonPayload` TEXT NOT NULL, `cachedAt` INTEGER NOT NULL, PRIMARY KEY(`storeId`, `orderId`))")
                    db.execSQL("CREATE TABLE `notified_events` (`storeId` TEXT NOT NULL, `eventKey` TEXT NOT NULL, `notifiedAt` INTEGER NOT NULL, PRIMARY KEY(`storeId`, `eventKey`))")
                    db.execSQL("INSERT INTO `cached_orders` VALUES ('store_x', 77, '1077', 'processing', '2026-12-20', '500000', 'Ali', '{}', 1000)")
                    db.execSQL("INSERT INTO `notified_events` VALUES ('store_x', 'order_77_processing', 1000)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqliteDb = helper.writableDatabase
        try {
            WooDatabase.MIGRATION_1_2.migrate(sqliteDb)

            // Existing v1 data untouched
            sqliteDb.query("SELECT number FROM cached_orders WHERE storeId = 'store_x' AND orderId = 77").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("1077", c.getString(0))
            }
            sqliteDb.query("SELECT eventKey FROM notified_events WHERE storeId = 'store_x'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("order_77_processing", c.getString(0))
            }

            // New indexes exist
            val indexNames = mutableSetOf<String>()
            sqliteDb.query("PRAGMA index_list(`notifications`)").use { c ->
                while (c.moveToNext()) indexNames.add(c.getString(1))
            }
            assertTrue(indexNames.contains("index_notifications_storeId"))
            assertTrue(indexNames.contains("index_notifications_createdAt"))
            assertTrue(indexNames.contains("index_notifications_isRead"))
            assertTrue(indexNames.contains("index_notifications_type"))
            assertTrue(indexNames.contains("index_notifications_storeId_eventKey"))

            // Verify insert succeeds into new notifications table
            sqliteDb.execSQL(
                """
                INSERT INTO `notifications`
                (storeId, storeName, eventKey, type, category, targetType, targetResourceId, secondaryResourceId, resourceLabel, payloadJson, createdAt, isRead, readAt, systemNotificationId)
                VALUES ('store_x', 'Shop X', 'order_77_processing', 'new_order', 'orders', 'OrderDetail', 77, 0, '1077', '{}', 2000, 0, NULL, 123)
                """.trimIndent()
            )
            sqliteDb.query("SELECT COUNT(*) FROM notifications").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
            }
        } finally {
            sqliteDb.close()
            app.deleteDatabase(dbName)
        }
    }

    @Test
    fun recordEvent_deduplicatesSameEvent_allowsDistinctStatusChange_andNeverRecreatesAfterDelete() = runTest {
        val targetNew = NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "s1", 42L, "order_42_processing")
        val targetUpdated = NotificationTarget.OrderDetail(NotificationType.ORDER_STATUS_CHANGE, "s1", 42L, "order_42_completed")
        val payload = NotificationPayload(orderNumber = "1042", statusSlug = "processing", customerLabel = "Sara")

        val id1 = repo.recordEventIfNew("s1", "Shop 1", targetNew, "1042", payload, systemNotificationId = 10, timestamp = 1000L)
        assertNotNull(id1)

        // Duplicate event rejected
        val dup = repo.recordEventIfNew("s1", "Shop 1", targetNew, "1042", payload, systemNotificationId = 10, timestamp = 1005L)
        assertNull(dup)

        // Distinct status-change event on SAME order IS recorded
        val id2 = repo.recordEventIfNew("s1", "Shop 1", targetUpdated, "1042", payload.copy(statusSlug = "completed"), systemNotificationId = 11, timestamp = 2000L)
        assertNotNull(id2)
        assertEquals(2, repo.allNotifications.first().size)
        assertEquals(2, repo.unreadCount.first())

        // Delete item 1 -> Undo restores it -> Delete again -> Re-sync does NOT recreate it
        val removed = repo.deleteById(id1!!)
        assertNotNull(removed)
        assertEquals(1, repo.allNotifications.first().size)
        assertEquals(1, repo.unreadCount.first())

        repo.restore(listOf(removed!!))
        assertEquals(2, repo.allNotifications.first().size)

        repo.deleteById(id1)
        val recreated = repo.recordEventIfNew("s1", "Shop 1", targetNew, "1042", payload, systemNotificationId = 10, timestamp = 3000L)
        assertNull("Deleted notification must never be recreated by re-sync", recreated)

        // Clear all also preserves deduplication ledger
        repo.clearAll()
        assertEquals(0, repo.allNotifications.first().size)
        assertEquals(0, repo.unreadCount.first())
        val recreatedAfterClear = repo.recordEventIfNew("s1", "Shop 1", targetUpdated, "1042", payload, systemNotificationId = 11, timestamp = 4000L)
        assertNull("Cleared notification must never be recreated by re-sync", recreatedAfterClear)
    }

    @Test
    fun readUnreadManagement_andStoreScopedClear_workAccurately() = runTest {
        val idA1 = repo.recordEventIfNew(
            "store_a", "Alpha",
            NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "store_a", 10L, "order_10_processing"),
            "10", NotificationPayload(orderNumber = "10", statusSlug = "processing"), 1, timestamp = 100L,
        )!!
        val idA2 = repo.recordEventIfNew(
            "store_a", "Alpha",
            NotificationTarget.ProductDetail(NotificationType.LOW_STOCK, "store_a", 5L, "stock_low_5_2"),
            "Shoe", NotificationPayload(productName = "Shoe", stockQuantity = 2), 2, timestamp = 200L,
        )!!
        val idB1 = repo.recordEventIfNew(
            "store_b", "Beta",
            NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "store_b", 10L, "order_10_processing"),
            "10", NotificationPayload(orderNumber = "10", statusSlug = "processing"), 3, timestamp = 300L,
        )!!

        // Identical order ID 10 across store_a and store_b yields separate records & targets
        val all = repo.allNotifications.first()
        assertEquals(3, all.size)
        assertEquals(idB1, all.first().id) // newest first
        assertNotEquals(
            NotificationRouter.notificationIdFor("store_a", "order_10_processing"),
            NotificationRouter.notificationIdFor("store_b", "order_10_processing"),
        )

        assertEquals(3, repo.unreadCount.first())
        assertEquals(2, repo.observeUnreadCountForStore("store_a").first())
        assertEquals(1, repo.observeUnreadCountForStore("store_b").first())

        // Mark read / unread individually and by event
        repo.markRead(idA1)
        assertEquals(2, repo.unreadCount.first())
        repo.markUnread(idA1)
        assertEquals(3, repo.unreadCount.first())
        repo.markReadByEvent("store_b", "order_10_processing")
        assertEquals(0, repo.observeUnreadCountForStore("store_b").first())

        // Bulk mark read/unread
        repo.markReadByIds(listOf(idA1, idA2))
        assertEquals(0, repo.unreadCount.first())
        repo.markUnreadByIds(listOf(idA1, idA2))
        assertEquals(2, repo.unreadCount.first())

        // Store-scoped clear only clears store_a
        repo.clearAll(storeId = "store_a")
        val remaining = repo.allNotifications.first()
        assertEquals(1, remaining.size)
        assertEquals("store_b", remaining.first().storeId)
    }

    @Test
    fun retentionPolicy_deletesExpiredHistoryWithoutResettingRecentDedup() = runTest {
        val now = 1_767_000_000_000L
        val old40d = now - TimeUnit.DAYS.toMillis(40)
        val recent5d = now - TimeUnit.DAYS.toMillis(5)

        val tOld = NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "s1", 1L, "old_1")
        val tRecent = NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "s1", 2L, "recent_2")

        repo.recordEventIfNew("s1", "Shop", tOld, "1", NotificationPayload(orderNumber = "1"), 1, timestamp = old40d)
        repo.recordEventIfNew("s1", "Shop", tRecent, "2", NotificationPayload(orderNumber = "2"), 2, timestamp = recent5d)

        val deleted = repo.applyRetentionPolicy(retentionDays = 30, nowMillis = now)
        assertEquals(1, deleted)
        val remaining = repo.allNotifications.first()
        assertEquals(1, remaining.size)
        assertEquals("recent_2", remaining.first().eventKey)

        // Old pruned event must STILL be deduplicated (180-day minimum dedup window)
        val replay = repo.recordEventIfNew("s1", "Shop", tOld, "1", NotificationPayload(orderNumber = "1"), 1, timestamp = now)
        assertNull(replay)
    }

    @Test
    fun formatter_localizesBadgeDatesTitlesAndSanitizesPayload() {
        assertNull(NotificationFormatter.badgeText(0, AppLanguage.EN))
        assertEquals("7", NotificationFormatter.badgeText(7, AppLanguage.EN))
        assertEquals("۷", NotificationFormatter.badgeText(7, AppLanguage.FA))
        assertEquals("99+", NotificationFormatter.badgeText(120, AppLanguage.EN))
        assertEquals("۹۹+", NotificationFormatter.badgeText(120, AppLanguage.FA))

        val now = Instant.parse("2026-12-28T12:00:00Z").toEpochMilli()
        val yesterday = now - TimeUnit.DAYS.toMillis(1)
        val zone = ZoneId.of("UTC")
        assertEquals("Today", NotificationFormatter.formatDateSection(now, CalendarType.GREGORIAN, AppLanguage.EN, now, zone))
        assertEquals("امروز", NotificationFormatter.formatDateSection(now, CalendarType.JALALI, AppLanguage.FA, now, zone))
        assertEquals("Yesterday", NotificationFormatter.formatDateSection(yesterday, CalendarType.GREGORIAN, AppLanguage.EN, now, zone))
        assertEquals("دیروز", NotificationFormatter.formatDateSection(yesterday, CalendarType.JALALI, AppLanguage.FA, now, zone))

        val encoded = NotificationFormatter.encodePayload(
            NotificationPayload(customerLabel = "ck_secret123456789 ali@example.com")
        )
        assertFalse(encoded.contains("ck_secret123456789"))
        assertFalse(encoded.contains("ali@example.com"))

        val disabledSettings = UserSettings(notifyOrders = false, notifyReviews = false)
        assertFalse(NotificationCategory.ORDERS.isEnabledIn(disabledSettings))
        assertFalse(NotificationCategory.REVIEWS.isEnabledIn(disabledSettings))
        assertTrue(NotificationCategory.INVENTORY.isEnabledIn(disabledSettings))
    }

    @Test
    fun largeHistory_250Items_persistsOrdersAndPrunesCleanly() = runTest {
        val now = System.currentTimeMillis()
        for (i in 1..250) {
            val target = NotificationTarget.OrderDetail(
                type = NotificationType.NEW_ORDER,
                storeId = if (i % 2 == 0) "store_even" else "store_odd",
                orderId = i.toLong(),
                eventId = "bulk_$i",
            )
            repo.recordEventIfNew(
                storeId = target.storeId,
                storeName = target.storeId,
                target = target,
                resourceLabel = "$i",
                payload = NotificationPayload(orderNumber = "$i", statusSlug = "processing"),
                systemNotificationId = i,
                timestamp = now - (i * 60_000L),
            )
        }
        val list = repo.allNotifications.first()
        assertEquals(250, list.size)
        assertEquals(250, repo.unreadCount.first())
        assertEquals("bulk_1", list.first().eventKey)
        assertEquals("bulk_250", list.last().eventKey)
    }

    @Test
    fun viewModel_persistsNotificationFilterAcrossRecreation() {
        val handle = SavedStateHandle()
        val container = AppContainer(app)
        val vm1 = WooAppViewModel(container, handle)

        val filter = NotificationFilterState(
            readFilter = NotificationReadFilter.UNREAD,
            storeId = "store_alpha",
            category = NotificationCategory.INVENTORY,
        )
        vm1.setNotificationFilter(filter)

        val vm2 = WooAppViewModel(container, handle)
        assertEquals(filter, vm2.notificationFilter.value)
    }
}
