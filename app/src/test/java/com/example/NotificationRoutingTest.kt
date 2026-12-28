package com.example

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.content.res.Configuration
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.AppLanguage
import com.example.feature.notifications.NotificationRouter
import com.example.feature.notifications.NotificationTarget
import com.example.feature.notifications.NotificationType
import com.example.feature.notifications.StoreNotificationHelper
import com.example.feature.notifications.SyncCoordinator
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationRoutingTest {

    private lateinit var app: Application
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
    }

    @After
    fun teardown() {
        if (SyncCoordinator.mutex.isLocked) {
            SyncCoordinator.mutex.unlock()
        }
        Dispatchers.resetMain()
    }

    @Test
    fun parseIntent_roundTripsAllNotificationTypes() {
        val targets = listOf(
            NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "store_a", 101L, "order_101_processing"),
            NotificationTarget.OrderDetail(NotificationType.ORDER_STATUS_CHANGE, "store_a", 102L, "order_102_completed"),
            NotificationTarget.ProductDetail(NotificationType.LOW_STOCK, "store_b", 55L, "stock_low_55_3"),
            NotificationTarget.ProductDetail(NotificationType.OUT_OF_STOCK, "store_b", 56L, "stock_out_56"),
            NotificationTarget.ProductReview(NotificationType.PRODUCT_REVIEW, "store_c", 901L, productId = 77L, eventId = "review_901"),
            NotificationTarget.StoreHealth(NotificationType.STORE_CONNECTION_ERROR, "store_d", eventId = "conn_err_HTTP_401_AUTH_100"),
        )
        for (expected in targets) {
            val intent = NotificationRouter.buildLaunchIntent(app, expected)
            assertEquals(MainActivity::class.java.name, intent.component?.className)
            assertEquals(NotificationRouter.ACTION_OPEN_TARGET, intent.action)
            assertNotNull(intent.data)
            val parsed = NotificationRouter.parseIntent(intent)
            assertEquals(expected, parsed)
        }
    }

    @Test
    fun identicalOrderIdAcrossStores_hasUniqueIdsRequestCodesAndUris() {
        val targetA = NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "store_one", 42L, "order_42_processing")
        val targetB = NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "store_two", 42L, "order_42_processing")

        val notifIdA = NotificationRouter.notificationIdFor(targetA.storeId, targetA.eventId)
        val notifIdB = NotificationRouter.notificationIdFor(targetB.storeId, targetB.eventId)
        assertTrue(notifIdA > 0)
        assertTrue(notifIdB > 0)
        assertNotEquals(notifIdA, notifIdB)

        val bodyReqA = NotificationRouter.requestCodeFor(targetA.storeId, targetA.eventId, isAction = false)
        val bodyReqB = NotificationRouter.requestCodeFor(targetB.storeId, targetB.eventId, isAction = false)
        val actionReqA = NotificationRouter.requestCodeFor(targetA.storeId, targetA.eventId, isAction = true)
        assertNotEquals(bodyReqA, bodyReqB)
        assertNotEquals(bodyReqA, actionReqA)

        assertNotEquals(NotificationRouter.buildTargetUri(targetA), NotificationRouter.buildTargetUri(targetB))
    }

    @Test
    fun pendingIntents_areImmutableExplicitAndResolveToSameTargetForBodyAndAction() {
        val target = NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "store_main", 777L, "order_777_processing")
        val bodyPi = NotificationRouter.buildPendingIntent(app, target, isAction = false)
        val actionPi = NotificationRouter.buildPendingIntent(app, target, isAction = true)

        val bodyShadow = shadowOf(bodyPi)
        val actionShadow = shadowOf(actionPi)

        assertTrue((bodyShadow.flags and PendingIntent.FLAG_IMMUTABLE) != 0)
        assertTrue((actionShadow.flags and PendingIntent.FLAG_IMMUTABLE) != 0)
        assertNotEquals(bodyShadow.requestCode, actionShadow.requestCode)

        assertEquals(target, NotificationRouter.parseIntent(bodyShadow.savedIntent))
        assertEquals(target, NotificationRouter.parseIntent(actionShadow.savedIntent))
    }

    @Test
    fun parseIntent_rejectsInvalidAndTamperedPayloads() {
        assertNull(NotificationRouter.parseIntent(null))
        assertNull(NotificationRouter.parseIntent(Intent(Intent.ACTION_MAIN)))

        val valid = NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "store_ok", 10L, "ev_10")

        // Missing source marker
        val missingSource = NotificationRouter.buildLaunchIntent(app, valid).apply {
            removeExtra(NotificationRouter.EXTRA_SOURCE)
        }
        assertNull(NotificationRouter.parseIntent(missingSource))

        // Unknown type
        val badType = NotificationRouter.buildLaunchIntent(app, valid).apply {
            putExtra(NotificationRouter.EXTRA_TARGET_TYPE, "delete_store")
        }
        assertNull(NotificationRouter.parseIntent(badType))

        // Unsafe storeId (path traversal / whitespace)
        val badStore = NotificationRouter.buildLaunchIntent(app, valid).apply {
            putExtra(NotificationRouter.EXTRA_STORE_ID, "../evil store")
        }
        assertNull(NotificationRouter.parseIntent(badStore))

        // Overlong storeId
        val longStore = NotificationRouter.buildLaunchIntent(app, valid).apply {
            putExtra(NotificationRouter.EXTRA_STORE_ID, "a".repeat(200))
        }
        assertNull(NotificationRouter.parseIntent(longStore))

        // Non-positive entityId
        val badEntity = NotificationRouter.buildLaunchIntent(app, valid).apply {
            putExtra(NotificationRouter.EXTRA_ENTITY_ID, 0L)
        }
        assertNull(NotificationRouter.parseIntent(badEntity))
    }

    @Test
    fun clearIntentExtras_preventsReNavigationOnRecompositionOrConfigChange() {
        val target = NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "store_a", 99L, "ev_99")
        val intent = NotificationRouter.buildLaunchIntent(app, target)
        assertEquals(target, NotificationRouter.parseIntent(intent))

        NotificationRouter.clearIntentExtras(intent)
        assertNull(intent.action)
        assertNull(intent.data)
        assertNull(NotificationRouter.parseIntent(intent))
    }

    @Test
    fun localizedActionLabels_matchSpecificationInPersianAndEnglish() {
        assertEquals("مشاهده سفارش", NotificationRouter.actionLabelFor(NotificationType.NEW_ORDER, AppLanguage.FA))
        assertEquals("View Order", NotificationRouter.actionLabelFor(NotificationType.NEW_ORDER, AppLanguage.EN))
        assertEquals("مشاهده سفارش", NotificationRouter.actionLabelFor(NotificationType.ORDER_STATUS_CHANGE, AppLanguage.FA))
        assertEquals("View Order", NotificationRouter.actionLabelFor(NotificationType.ORDER_STATUS_CHANGE, AppLanguage.EN))
        assertEquals("مشاهده محصول", NotificationRouter.actionLabelFor(NotificationType.LOW_STOCK, AppLanguage.FA))
        assertEquals("View Product", NotificationRouter.actionLabelFor(NotificationType.OUT_OF_STOCK, AppLanguage.EN))
        assertEquals("مشاهده دیدگاه", NotificationRouter.actionLabelFor(NotificationType.PRODUCT_REVIEW, AppLanguage.FA))
        assertEquals("View Review", NotificationRouter.actionLabelFor(NotificationType.PRODUCT_REVIEW, AppLanguage.EN))
        assertEquals("بررسی اتصال", NotificationRouter.actionLabelFor(NotificationType.STORE_CONNECTION_ERROR, AppLanguage.FA))
        assertEquals("View Health", NotificationRouter.actionLabelFor(NotificationType.STORE_CONNECTION_ERROR, AppLanguage.EN))

        // Verify Android string resources in default (FA) and values-en (EN)
        val faConfig = Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag("fa")) }
        val faContext = app.createConfigurationContext(faConfig)
        assertEquals("مشاهده سفارش", faContext.getString(R.string.notif_action_view_order))
        assertEquals("بررسی اتصال", faContext.getString(R.string.notif_action_view_health))
        val enConfig = Configuration(app.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val enContext = app.createConfigurationContext(enConfig)
        assertEquals("View Order", enContext.getString(R.string.notif_action_view_order))
        assertEquals("View Health", enContext.getString(R.string.notif_action_view_health))
    }

    @Test
    fun shouldRetry_respectsMaxAttemptCap() {
        assertTrue(StoreNotificationHelper.shouldRetry(hasRetryableFailure = true, runAttemptCount = 0))
        assertTrue(StoreNotificationHelper.shouldRetry(hasRetryableFailure = true, runAttemptCount = 3))
        assertFalse(StoreNotificationHelper.shouldRetry(hasRetryableFailure = true, runAttemptCount = 4))
        assertFalse(StoreNotificationHelper.shouldRetry(hasRetryableFailure = false, runAttemptCount = 0))
    }

    @Test
    fun syncCoordinator_preventsOverlappingRuns() = runTest {
        assertTrue(SyncCoordinator.mutex.tryLock())
        assertFalse(SyncCoordinator.mutex.tryLock())
        SyncCoordinator.mutex.unlock()
        assertTrue(SyncCoordinator.mutex.tryLock())
        SyncCoordinator.mutex.unlock()
    }

    @Test
    fun viewModel_preservesPendingTargetAcrossRecreationAndDeduplicatesEventId() {
        val handle = SavedStateHandle()
        val container = AppContainer(app)
        val vm1 = WooAppViewModel(container, handle)

        val target = NotificationTarget.OrderDetail(NotificationType.NEW_ORDER, "store_1", 555L, "ev_555")
        vm1.enqueueNotificationTarget(target)
        assertEquals(target, vm1.pendingNotificationTarget.value)

        // Simulate process recreation before biometric unlock: new ViewModel reads same SavedStateHandle
        val vm2 = WooAppViewModel(container, handle)
        assertEquals(target, vm2.pendingNotificationTarget.value)
        assertFalse("Must never bypass authentication", vm2.isUnlocked.value)

        // After user unlocks and consumes the target, re-enqueuing same eventId is ignored
        vm2.consumeNotificationTarget(target.eventId)
        assertNull(vm2.pendingNotificationTarget.value)

        vm2.enqueueNotificationTarget(target)
        assertNull(vm2.pendingNotificationTarget.value)

        // A genuinely new eventId IS accepted
        val nextTarget = NotificationTarget.OrderDetail(NotificationType.ORDER_STATUS_CHANGE, "store_1", 555L, "ev_555_completed")
        vm2.enqueueNotificationTarget(nextTarget)
        assertEquals(nextTarget, vm2.pendingNotificationTarget.value)
    }
}
