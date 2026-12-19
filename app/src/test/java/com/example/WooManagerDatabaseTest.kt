package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CachedOrderEntity
import com.example.data.local.WooDatabase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WooManagerDatabaseTest {
    private lateinit var db: WooDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, WooDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun roomCache_strictlyIsolatesMultipleStores() = runTest {
        val dao = db.cacheDao()
        dao.upsertOrders(
            listOf(
                CachedOrderEntity("store_a", 1, "101", "completed", "2026-12-19", "100", "Ali", "{}", 1L),
                CachedOrderEntity("store_b", 1, "201", "pending", "2026-12-19", "200", "Sara", "{}", 2L),
            )
        )
        val storeAOrders = dao.getOrders("store_a")
        val storeBOrders = dao.getOrders("store_b")
        assertEquals(1, storeAOrders.size)
        assertEquals("101", storeAOrders.first().number)
        assertEquals(1, storeBOrders.size)
        assertEquals("201", storeBOrders.first().number)

        dao.clearOrders("store_a")
        assertEquals(0, dao.getOrders("store_a").size)
        assertEquals(1, dao.getOrders("store_b").size)
    }

    @Test
    fun appNameMatchesWooManager() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("WooManager", context.getString(R.string.app_name))
    }
}
