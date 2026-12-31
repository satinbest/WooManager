package com.example

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.domain.model.ApiPermission
import com.example.domain.model.StoreConnection
import com.example.feature.notifications.NotificationCategory
import com.example.feature.notifications.NotificationCenterContent
import com.example.feature.notifications.NotificationCenterMath
import com.example.feature.notifications.NotificationFilterState
import com.example.feature.notifications.NotificationPayload
import com.example.feature.notifications.NotificationReadFilter
import com.example.feature.notifications.NotificationRecord
import com.example.feature.notifications.NotificationType
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class NotificationCenterRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val nowMillis = Instant.parse("2026-12-30T12:00:00Z").toEpochMilli()
    private val utcZone = ZoneId.of("UTC")

    private val storeA = StoreConnection(
        id = "store-a",
        name = "فروشگاه الف",
        baseUrl = "https://a.example.com",
        consumerKey = "ck_a",
        consumerSecret = "cs_a",
        permission = ApiPermission.READ_WRITE,
    )

    private val storeB = StoreConnection(
        id = "store-b",
        name = "Beta Commerce Store",
        baseUrl = "https://b.example.com",
        consumerKey = "ck_b",
        consumerSecret = "cs_b",
        permission = ApiPermission.READ_WRITE,
    )

    private fun makeRecord(
        id: Long,
        storeId: String = storeA.id,
        storeName: String = storeA.name,
        type: NotificationType = NotificationType.NEW_ORDER,
        isRead: Boolean = false,
        createdAt: Long = nowMillis - TimeUnit.MINUTES.toMillis(id),
        orderNum: String = (1000 + id).toString(),
        productName: String = "کفش ورزشی نایکی",
    ) = NotificationRecord(
        id = id,
        storeId = storeId,
        storeName = storeName,
        eventKey = "ev_$id",
        type = type,
        category = NotificationCategory.forType(type),
        targetType = "OrderDetail",
        targetResourceId = id,
        secondaryResourceId = 0L,
        resourceLabel = orderNum,
        payload = NotificationPayload(
            orderNumber = orderNum,
            statusSlug = "processing",
            customerLabel = "مشتری نمونه",
            productName = productName,
            stockQuantity = 2,
            reviewerName = "سارا",
            errorCategory = "TIMEOUT",
            httpCode = 504,
        ),
        createdAt = createdAt,
        isRead = isRead,
        readAt = if (isRead) createdAt + 1000L else null,
        systemNotificationId = id.toInt(),
    )

    private fun sampleRecords(): List<NotificationRecord> = listOf(
        makeRecord(1L, storeA.id, storeA.name, NotificationType.NEW_ORDER, isRead = false, createdAt = nowMillis - 60_000L),
        makeRecord(2L, storeA.id, storeA.name, NotificationType.LOW_STOCK, isRead = true, createdAt = nowMillis - 120_000L),
        makeRecord(3L, storeB.id, storeB.name, NotificationType.PRODUCT_REVIEW, isRead = false, createdAt = nowMillis - TimeUnit.DAYS.toMillis(1)),
        makeRecord(4L, "removed-store", "فروشگاه حذف‌شده قدیمی", NotificationType.STORE_CONNECTION_ERROR, isRead = false, createdAt = nowMillis - TimeUnit.DAYS.toMillis(2)),
    )

    private fun renderThemed(
        language: AppLanguage = AppLanguage.FA,
        darkTheme: Boolean = false,
        fontScale: Float = 1f,
        widthDp: Dp = 412.dp,
        heightDp: Dp = 900.dp,
        reducedMotion: Boolean = false,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            if (reducedMotion) 0f else 1f,
        )
        val strings = AppStrings.forLanguage(language)
        val layoutDirection = if (language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr
        val baseDensity = context.resources.displayMetrics.density
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides strings,
                LocalCalendarType provides if (language == AppLanguage.FA) CalendarType.JALALI else CalendarType.GREGORIAN,
                LocalLayoutDirection provides layoutDirection,
                LocalDensity provides Density(density = baseDensity, fontScale = fontScale),
            ) {
                WooManagerTheme(darkTheme = darkTheme) {
                    Box(modifier = Modifier.width(widthDp).height(heightDp)) {
                        content()
                    }
                }
            }
        }
    }

    // ---- Pure unit tests: Selection correctness & filtering ----

    @Test
    fun selectAll_usesExplicitSetEqualityNotSizeComparison() {
        // Hidden items {1, 2} selected while visible items are {3, 4} (EQUAL SIZE = 2!)
        val hiddenSelected = setOf(1L, 2L)
        val visibleIds = setOf(3L, 4L)

        // Old buggy logic compared sizes (2 == 2) and returned emptySet()!
        assertFalse(NotificationCenterMath.areAllVisibleSelected(hiddenSelected, visibleIds))
        assertEquals(visibleIds, NotificationCenterMath.toggleSelectAll(hiddenSelected, visibleIds))

        // Only when the EXACT visible set is selected does toggleSelectAll deselect all
        assertTrue(NotificationCenterMath.areAllVisibleSelected(setOf(3L, 4L), visibleIds))
        assertEquals(emptySet<Long>(), NotificationCenterMath.toggleSelectAll(setOf(3L, 4L), visibleIds))

        // Partial selection selects all visible
        assertEquals(visibleIds, NotificationCenterMath.toggleSelectAll(setOf(3L), visibleIds))

        // Empty visible set always yields emptySet
        assertEquals(emptySet<Long>(), NotificationCenterMath.toggleSelectAll(setOf(1L), emptySet()))
    }

    @Test
    fun reconcileSelection_prunesHiddenFilteredOutAndStaleIds() {
        val records = sampleRecords()
        // Initially user selects items from Store A (1, 2) and Store B (3)
        val initialSelection = setOf(1L, 2L, 3L, 999L) // 999 is stale/deleted

        // Switch filter to Store B only
        val storeBVisible = NotificationCenterMath.filterRecords(
            records,
            NotificationFilterState(storeId = storeB.id),
        ).map { it.id }.toSet()
        assertEquals(setOf(3L), storeBVisible)

        val reconciled = NotificationCenterMath.reconcileSelection(initialSelection, storeBVisible)
        assertEquals(setOf(3L), reconciled) // Store A items & stale 999 are pruned

        // Toggle item outside visible set is ignored
        assertEquals(
            setOf(3L),
            NotificationCenterMath.toggleItemSelection(initialSelection, 1L, storeBVisible),
        )
    }

    @Test
    fun filters_workForReadStatusStoreAndCategory() {
        val records = sampleRecords()

        val unread = NotificationCenterMath.filterRecords(
            records,
            NotificationFilterState(readFilter = NotificationReadFilter.UNREAD),
        )
        assertEquals(listOf(1L, 3L, 4L), unread.map { it.id })

        val read = NotificationCenterMath.filterRecords(
            records,
            NotificationFilterState(readFilter = NotificationReadFilter.READ),
        )
        assertEquals(listOf(2L), read.map { it.id })

        val storeAInventory = NotificationCenterMath.filterRecords(
            records,
            NotificationFilterState(storeId = storeA.id, category = NotificationCategory.INVENTORY),
        )
        assertEquals(listOf(2L), storeAInventory.map { it.id })

        val connOnly = NotificationCenterMath.filterRecords(
            records,
            NotificationFilterState(category = NotificationCategory.CONNECTION),
        )
        assertEquals(listOf(4L), connOnly.map { it.id })

        assertEquals(1, NotificationCenterMath.unreadCountForStore(records, storeA.id))
        assertEquals(3, NotificationCenterMath.unreadCountForStore(records, null))
    }

    @Test
    fun storeOptionsAndScopeSummary_preserveRemovedStores() {
        val records = sampleRecords()
        val options = NotificationCenterMath.buildStoreOptions(listOf(storeA, storeB), records)
        assertEquals(3, options.size)
        assertEquals("removed-store", options.last().first)

        val singleStoreScope = NotificationCenterMath.formatBulkDeleteScopeSummary(listOf(records[0]), isFa = false)
        assertTrue(singleStoreScope.contains(storeA.name))

        val multiStoreScope = NotificationCenterMath.formatBulkDeleteScopeSummary(records.take(3), isFa = false)
        assertTrue(multiStoreScope.contains(storeA.name))
        assertTrue(multiStoreScope.contains(storeB.name))
    }

    @Test
    fun chronologicalGrouping_groupsDescendingWithLabels() {
        val records = sampleRecords()
        val sections = NotificationCenterMath.groupByDate(
            records = records,
            calendarType = CalendarType.GREGORIAN,
            language = AppLanguage.EN,
            nowMillis = nowMillis,
            zoneId = utcZone,
        )
        assertEquals(3, sections.size)
        assertEquals("Today", sections[0].label)
        assertEquals(2, sections[0].items.size)
        assertEquals("Yesterday", sections[1].label)
        assertEquals(1, sections[2].items.size)
    }

    // ---- Robolectric Compose tests ----

    @Test
    fun screen_rendersUnreadBadgeFiltersGroupsRemovedStoreAndHandlesClick() {
        val records = sampleRecords()
        var opened: NotificationRecord? = null
        var lastFilter = NotificationFilterState()

        renderThemed(language = AppLanguage.EN, widthDp = 412.dp, heightDp = 1200.dp) {
            var filter by remember { mutableStateOf(NotificationFilterState()) }
            val filtered = NotificationCenterMath.filterRecords(records, filter)
            val sections = NotificationCenterMath.groupByDate(filtered, CalendarType.GREGORIAN, AppLanguage.EN, nowMillis, utcZone)
            NotificationCenterContent(
                language = AppLanguage.EN,
                calendarType = CalendarType.GREGORIAN,
                stores = listOf(storeA, storeB),
                allRecords = records,
                filteredRecords = filtered,
                groupedSections = sections,
                filter = filter,
                selectedIds = emptySet(),
                isOnline = true,
                nowMillis = nowMillis,
                snackbarHostState = remember { SnackbarHostState() },
                onBack = {},
                onFilterChange = {
                    filter = it
                    lastFilter = it
                },
                onResetFilters = { filter = NotificationFilterState() },
                onMarkAllRead = {},
                onRequestClearStore = {},
                onRequestClearAll = {},
                onExitSelection = {},
                onToggleSelectAll = {},
                onBulkMarkRead = {},
                onBulkMarkUnread = {},
                onRequestBulkDelete = {},
                onOpenRecord = { opened = it },
                onToggleSelectRecord = {},
                onToggleReadRecord = {},
                onDeleteRecord = {},
            )
        }

        composeTestRule.onNodeWithTag("notif_unread_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notif_date_header_2026-12-30").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notif_date_header_2026-12-29").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notif_item_1").performClick()
        assertEquals(1L, opened?.id)

        // Removed store badge visible (unmerged tree because card merges descendants for TalkBack)
        composeTestRule.onNodeWithTag("notif_list").performScrollToNode(hasTestTag("notif_item_4"))
        composeTestRule.onNodeWithTag("notif_store_badge_4", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("notif_item_4").assertIsDisplayed()

        // Filter to Unread
        composeTestRule.onNodeWithTag("notif_filter_unread").performClick()
        assertEquals(NotificationReadFilter.UNREAD, lastFilter.readFilter)
        composeTestRule.onNodeWithTag("notif_item_2").assertDoesNotExist()
    }

    @Test
    fun screen_selectionMode_selectAllAndBulkActionsWorkAfterFilterChange() {
        val records = sampleRecords()
        var bulkReadIds: List<Long> = emptyList()
        var bulkDeleteRequested = false

        renderThemed(language = AppLanguage.EN, widthDp = 640.dp, heightDp = 1200.dp) {
            var filter by remember { mutableStateOf(NotificationFilterState()) }
            var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
            val filtered = NotificationCenterMath.filterRecords(records, filter)
            val visibleIds = filtered.map { it.id }.toSet()
            val sections = NotificationCenterMath.groupByDate(filtered, CalendarType.GREGORIAN, AppLanguage.EN, nowMillis, utcZone)

            NotificationCenterContent(
                language = AppLanguage.EN,
                calendarType = CalendarType.GREGORIAN,
                stores = listOf(storeA, storeB),
                allRecords = records,
                filteredRecords = filtered,
                groupedSections = sections,
                filter = filter,
                selectedIds = selected,
                isOnline = true,
                nowMillis = nowMillis,
                snackbarHostState = remember { SnackbarHostState() },
                onBack = {},
                onFilterChange = { next ->
                    filter = next
                    val nextVisible = NotificationCenterMath.filterRecords(records, next).map { it.id }.toSet()
                    selected = NotificationCenterMath.reconcileSelection(selected, nextVisible)
                },
                onResetFilters = { filter = NotificationFilterState() },
                onMarkAllRead = {},
                onRequestClearStore = {},
                onRequestClearAll = {},
                onExitSelection = { selected = emptySet() },
                onToggleSelectAll = { selected = NotificationCenterMath.toggleSelectAll(selected, visibleIds) },
                onBulkMarkRead = {
                    bulkReadIds = NotificationCenterMath.reconcileSelection(selected, visibleIds).toList()
                    selected = emptySet()
                },
                onBulkMarkUnread = {},
                onRequestBulkDelete = { bulkDeleteRequested = true },
                onOpenRecord = {},
                onToggleSelectRecord = { id -> selected = NotificationCenterMath.toggleItemSelection(selected, id, visibleIds) },
                onToggleReadRecord = {},
                onDeleteRecord = {},
            )
        }

        // Long-press item 1 enters selection mode
        composeTestRule.onNodeWithTag("notif_item_1").performTouchInput { longClick() }
        composeTestRule.onNodeWithTag("notif_selection_count").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 selected").assertIsDisplayed()

        // Select All selects all 4 visible items
        composeTestRule.onNodeWithTag("notif_select_all_button").performClick()
        composeTestRule.onNodeWithText("4 selected").assertIsDisplayed()

        // Switching to Read filter reconciles selection down to {2}
        composeTestRule.onNodeWithTag("notif_filter_read").performClick()
        composeTestRule.onNodeWithText("1 selected").assertIsDisplayed()

        // Inline Mark Read button visible at 640dp
        composeTestRule.onNodeWithTag("notif_bulk_mark_read_button").performClick()
        assertEquals(listOf(2L), bulkReadIds)

        // Re-select and trigger bulk delete request
        composeTestRule.onNodeWithTag("notif_item_2").performTouchInput { longClick() }
        composeTestRule.onNodeWithTag("notif_bulk_delete_button").performClick()
        assertTrue(bulkDeleteRequested)
    }

    @Test
    fun screen_swipeToDeleteInvokesDeleteCallback() {
        val records = listOf(makeRecord(10L, storeA.id, storeA.name, NotificationType.NEW_ORDER))
        var deletedId: Long? = null

        renderThemed(language = AppLanguage.EN, widthDp = 412.dp, heightDp = 900.dp) {
            val sections = NotificationCenterMath.groupByDate(records, CalendarType.GREGORIAN, AppLanguage.EN, nowMillis, utcZone)
            NotificationCenterContent(
                language = AppLanguage.EN,
                calendarType = CalendarType.GREGORIAN,
                stores = listOf(storeA),
                allRecords = records,
                filteredRecords = records,
                groupedSections = sections,
                filter = NotificationFilterState(),
                selectedIds = emptySet(),
                isOnline = true,
                nowMillis = nowMillis,
                snackbarHostState = remember { SnackbarHostState() },
                onBack = {},
                onFilterChange = {},
                onResetFilters = {},
                onMarkAllRead = {},
                onRequestClearStore = {},
                onRequestClearAll = {},
                onExitSelection = {},
                onToggleSelectAll = {},
                onBulkMarkRead = {},
                onBulkMarkUnread = {},
                onRequestBulkDelete = {},
                onOpenRecord = {},
                onToggleSelectRecord = {},
                onToggleReadRecord = {},
                onDeleteRecord = { deletedId = it.id },
            )
        }

        composeTestRule.onNodeWithTag("notif_item_10").performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()
        assertEquals(10L, deletedId)
    }

    @Test
    fun screen_emptyAndFilteredEmptyStatesAndResetButton() {
        var resetClicked = false
        var showFiltered by mutableStateOf(false)
        val records = sampleRecords()

        renderThemed(language = AppLanguage.EN, widthDp = 412.dp, heightDp = 900.dp) {
            val activeRecords = if (showFiltered) records else emptyList()
            val filter = if (showFiltered) {
                NotificationFilterState(readFilter = NotificationReadFilter.READ, category = NotificationCategory.REVIEWS)
            } else {
                NotificationFilterState()
            }
            NotificationCenterContent(
                language = AppLanguage.EN,
                calendarType = CalendarType.GREGORIAN,
                stores = listOf(storeA, storeB),
                allRecords = activeRecords,
                filteredRecords = emptyList(),
                groupedSections = emptyList(),
                filter = filter,
                selectedIds = emptySet(),
                isOnline = true,
                nowMillis = nowMillis,
                snackbarHostState = remember { SnackbarHostState() },
                onBack = {},
                onFilterChange = {},
                onResetFilters = { resetClicked = true },
                onMarkAllRead = {},
                onRequestClearStore = {},
                onRequestClearAll = {},
                onExitSelection = {},
                onToggleSelectAll = {},
                onBulkMarkRead = {},
                onBulkMarkUnread = {},
                onRequestBulkDelete = {},
                onOpenRecord = {},
                onToggleSelectRecord = {},
                onToggleReadRecord = {},
                onDeleteRecord = {},
            )
        }

        composeTestRule.onNodeWithTag("notif_empty_state").assertIsDisplayed()

        showFiltered = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notif_filtered_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notif_reset_filters_button").performClick()
        assertTrue(resetClicked)
    }

    @Test
    fun screen_clearStoreVsClearAllOverflowMenuScope() {
        var clearStoreRequested = false
        var clearAllRequested = false
        val records = sampleRecords()

        renderThemed(language = AppLanguage.EN, widthDp = 412.dp, heightDp = 900.dp) {
            val filter = NotificationFilterState(storeId = storeA.id)
            val filtered = NotificationCenterMath.filterRecords(records, filter)
            NotificationCenterContent(
                language = AppLanguage.EN,
                calendarType = CalendarType.GREGORIAN,
                stores = listOf(storeA, storeB),
                allRecords = records,
                filteredRecords = filtered,
                groupedSections = NotificationCenterMath.groupByDate(filtered, CalendarType.GREGORIAN, AppLanguage.EN, nowMillis, utcZone),
                filter = filter,
                selectedIds = emptySet(),
                isOnline = true,
                nowMillis = nowMillis,
                snackbarHostState = remember { SnackbarHostState() },
                onBack = {},
                onFilterChange = {},
                onResetFilters = {},
                onMarkAllRead = {},
                onRequestClearStore = { clearStoreRequested = true },
                onRequestClearAll = { clearAllRequested = true },
                onExitSelection = {},
                onToggleSelectAll = {},
                onBulkMarkRead = {},
                onBulkMarkUnread = {},
                onRequestBulkDelete = {},
                onOpenRecord = {},
                onToggleSelectRecord = {},
                onToggleReadRecord = {},
                onDeleteRecord = {},
            )
        }

        composeTestRule.onNodeWithTag("notif_overflow_menu_button").performClick()
        composeTestRule.onNodeWithTag("notif_clear_store_menu_item").performClick()
        assertTrue(clearStoreRequested)

        composeTestRule.onNodeWithTag("notif_overflow_menu_button").performClick()
        composeTestRule.onNodeWithTag("notif_clear_all_menu_item").performClick()
        assertTrue(clearAllRequested)
    }

    @Test
    fun screen_responsiveMatrix_320FaRtlDarkLargeFontReducedMotionAndLongText() {
        val longRecord = makeRecord(
            id = 77L,
            storeId = "long-store",
            storeName = "فروشگاه اینترنتی محصولات دیجیتال و لوازم خانگی هوشمند ایران",
            type = NotificationType.LOW_STOCK,
            isRead = false,
            productName = "هدفون بی‌سیم حرفه‌ای با حذف نویز فعال و شارژدهی طولانی مدت برای سفر و کار",
        )
        renderThemed(
            language = AppLanguage.FA,
            darkTheme = true,
            fontScale = 1.5f,
            widthDp = 320.dp,
            heightDp = 960.dp,
            reducedMotion = true,
        ) {
            NotificationCenterContent(
                language = AppLanguage.FA,
                calendarType = CalendarType.JALALI,
                stores = listOf(storeA),
                allRecords = listOf(longRecord),
                filteredRecords = listOf(longRecord),
                groupedSections = NotificationCenterMath.groupByDate(listOf(longRecord), CalendarType.JALALI, AppLanguage.FA, nowMillis, utcZone),
                filter = NotificationFilterState(),
                selectedIds = emptySet(),
                isOnline = false,
                nowMillis = nowMillis,
                snackbarHostState = remember { SnackbarHostState() },
                onBack = {},
                onFilterChange = {},
                onResetFilters = {},
                onMarkAllRead = {},
                onRequestClearStore = {},
                onRequestClearAll = {},
                onExitSelection = {},
                onToggleSelectAll = {},
                onBulkMarkRead = {},
                onBulkMarkUnread = {},
                onRequestBulkDelete = {},
                onOpenRecord = {},
                onToggleSelectRecord = {},
                onToggleReadRecord = {},
                onDeleteRecord = {},
            )
        }

        composeTestRule.onNodeWithTag("notif_item_77").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notif_unread_badge").assertIsDisplayed()
    }

    @Test
    fun screen_largeHistory_andWideLayout840EnLtrLight() {
        val records = (1L..120L).map { idx ->
            makeRecord(
                id = idx,
                storeId = if (idx % 2L == 0L) storeA.id else storeB.id,
                storeName = if (idx % 2L == 0L) storeA.name else storeB.name,
                type = if (idx % 3L == 0L) NotificationType.ORDER_STATUS_CHANGE else NotificationType.NEW_ORDER,
                isRead = idx % 4L == 0L,
                createdAt = nowMillis - (idx * 60_000L),
            )
        }
        renderThemed(
            language = AppLanguage.EN,
            darkTheme = false,
            fontScale = 1f,
            widthDp = 840.dp,
            heightDp = 1000.dp,
        ) {
            NotificationCenterContent(
                language = AppLanguage.EN,
                calendarType = CalendarType.GREGORIAN,
                stores = listOf(storeA, storeB),
                allRecords = records,
                filteredRecords = records,
                groupedSections = NotificationCenterMath.groupByDate(records, CalendarType.GREGORIAN, AppLanguage.EN, nowMillis, utcZone),
                filter = NotificationFilterState(),
                selectedIds = emptySet(),
                isOnline = true,
                nowMillis = nowMillis,
                snackbarHostState = remember { SnackbarHostState() },
                onBack = {},
                onFilterChange = {},
                onResetFilters = {},
                onMarkAllRead = {},
                onRequestClearStore = {},
                onRequestClearAll = {},
                onExitSelection = {},
                onToggleSelectAll = {},
                onBulkMarkRead = {},
                onBulkMarkUnread = {},
                onRequestBulkDelete = {},
                onOpenRecord = {},
                onToggleSelectRecord = {},
                onToggleReadRecord = {},
                onDeleteRecord = {},
            )
        }

        composeTestRule.onNodeWithTag("notif_item_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notif_unread_badge").assertIsDisplayed()
    }
}
