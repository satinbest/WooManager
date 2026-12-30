package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.common.AppError
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.domain.model.Address
import com.example.domain.model.Order
import com.example.domain.model.OrderLineItem
import com.example.domain.model.OrderStatusOption
import com.example.feature.orders.OrdersListContent
import com.example.ui.ListUiState
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class OrdersListRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val defaultStatuses = listOf(
        OrderStatusOption(slug = "processing", label = "Processing", count = 12),
        OrderStatusOption(slug = "completed", label = "Completed", count = 48),
        OrderStatusOption(slug = "on-hold", label = "On Hold", count = 3),
        OrderStatusOption(slug = "courier-sent", label = "ارسال با پیک ویژه", count = 5, isCustom = true),
    )

    private fun sampleOrder(
        id: Long = 101L,
        number: String = "10101",
        status: String = "processing",
        total: String = "14500000",
        firstName: String = "سارا",
        lastName: String = "محمدی",
        customerId: Long = 7L,
        qty: Int = 2,
    ) = Order(
        id = id,
        number = number,
        status = status,
        currency = "IRR",
        dateCreated = "2026-12-28T14:22:00",
        dateModified = "2026-12-28T14:25:00",
        total = BigDecimal(total),
        subtotal = BigDecimal(total),
        discountTotal = BigDecimal.ZERO,
        shippingTotal = BigDecimal.ZERO,
        totalTax = BigDecimal.ZERO,
        customerId = customerId,
        billing = Address(firstName = firstName, lastName = lastName, phone = "09120000000"),
        shipping = Address(firstName = firstName, lastName = lastName),
        paymentMethod = "zarinpal",
        paymentMethodTitle = "زرین‌پال",
        shippingMethodTitle = "پست پیشتاز",
        customerNote = "",
        lineItems = listOf(OrderLineItem(id = 1L, name = "کفش چرمی", productId = 10L, quantity = qty)),
        refunds = emptyList(),
        totalRefunded = BigDecimal.ZERO,
    )

    private fun renderOrders(
        state: ListUiState<Order>,
        language: AppLanguage = AppLanguage.FA,
        darkTheme: Boolean = false,
        width: Dp = 360.dp,
        height: Dp = 800.dp,
        fontScale: Float = 1f,
        isOnline: Boolean = true,
        canWrite: Boolean = true,
        isSelectionMode: Boolean = false,
        selectedOrderIds: Set<Long> = emptySet(),
        isApplyingBulkStatus: Boolean = false,
        onRefresh: () -> Unit = {},
        onLoadMore: () -> Unit = {},
        onSearchChange: (String) -> Unit = {},
        onStatusFilterChange: (String) -> Unit = {},
        onResetFilters: () -> Unit = {},
        onToggleSort: () -> Unit = {},
        onEnterSelectionMode: () -> Unit = {},
        onExitSelectionMode: () -> Unit = {},
        onToggleSelectOrder: (Long) -> Unit = {},
        onToggleSelectAll: () -> Unit = {},
        onCreateOrderClick: () -> Unit = {},
        onOpenOrder: (Long) -> Unit = {},
        onOpenInvoice: (Order) -> Unit = {},
        onBulkStatusClick: () -> Unit = {},
        onBulkPdfClick: () -> Unit = {},
    ) {
        val isFa = language == AppLanguage.FA
        val layoutDir = if (isFa) LayoutDirection.Rtl else LayoutDirection.Ltr
        val calendarType = if (isFa) CalendarType.JALALI else CalendarType.GREGORIAN
        val strings = AppStrings.forLanguage(language)
        val statusLabels = defaultStatuses.associate { it.slug to it.label }

        composeTestRule.setContent {
            WooManagerTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides layoutDir,
                    LocalAppStrings provides strings,
                    LocalCalendarType provides calendarType,
                    LocalDensity provides Density(density = 1f, fontScale = fontScale),
                ) {
                    Box(modifier = Modifier.width(width).height(height)) {
                        OrdersListContent(
                            state = state,
                            orderStatuses = defaultStatuses,
                            statusLabels = statusLabels,
                            currency = "IRR",
                            language = language,
                            calendarType = calendarType,
                            convertIrrToToman = isFa,
                            zoneId = ZoneId.of("Asia/Tehran"),
                            isOnline = isOnline,
                            canWrite = canWrite,
                            isSelectionMode = isSelectionMode,
                            selectedOrderIds = selectedOrderIds,
                            isApplyingBulkStatus = isApplyingBulkStatus,
                            onRefresh = onRefresh,
                            onLoadMore = onLoadMore,
                            onSearchChange = onSearchChange,
                            onStatusFilterChange = onStatusFilterChange,
                            onResetFilters = onResetFilters,
                            onToggleSort = onToggleSort,
                            onEnterSelectionMode = onEnterSelectionMode,
                            onExitSelectionMode = onExitSelectionMode,
                            onToggleSelectOrder = onToggleSelectOrder,
                            onToggleSelectAll = onToggleSelectAll,
                            onCreateOrderClick = onCreateOrderClick,
                            onOpenOrder = onOpenOrder,
                            onOpenInvoice = onOpenInvoice,
                            onBulkStatusClick = onBulkStatusClick,
                            onBulkPdfClick = onBulkPdfClick,
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun searchFilterAndSortInteractionsTriggerCallbacks() {
        var lastQuery = ""
        var selectedStatus = "any"
        var sortToggled = 0

        val orders = listOf(sampleOrder(id = 1L, number = "5001"))
        renderOrders(
            state = ListUiState(
                items = orders,
                totalItems = 63,
                searchQuery = "5001",
                statusFilter = "any",
                sortDir = "desc",
                lastUpdatedAt = 1_767_000_000_000L,
            ),
            language = AppLanguage.EN,
            onSearchChange = { lastQuery = it },
            onStatusFilterChange = { selectedStatus = it },
            onToggleSort = { sortToggled += 1 },
        )

        composeTestRule.onNodeWithTag("orders_search_clear_button").assertIsDisplayed().performClick()
        assertEquals("", lastQuery)

        composeTestRule.onNodeWithTag("orders_search_input").performTextInput("Ali")
        assertTrue(lastQuery.contains("Ali"))

        composeTestRule.onNodeWithTag("orders_filter_processing").assertIsDisplayed().performClick()
        assertEquals("processing", selectedStatus)

        composeTestRule.onNodeWithTag("orders_sort_button").assertIsDisplayed().performClick()
        assertEquals(1, sortToggled)
        composeTestRule.onNodeWithText("Newest").assertIsDisplayed()
    }

    @Test
    fun multiSelectFlowShowsCheckboxesBulkBarAndSelectAll() {
        var bulkStatusClicks = 0
        var bulkPdfClicks = 0
        var invoiceClicks = 0

        val orders = listOf(
            sampleOrder(id = 11L, number = "20011", status = "processing"),
            sampleOrder(id = 12L, number = "20012", status = "completed", customerId = 0L),
        )

        composeTestRule.setContent {
            var isSelectionMode by remember { mutableStateOf(false) }
            var selectedIds by remember { mutableStateOf(setOf<Long>()) }
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                    LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN),
                    LocalCalendarType provides CalendarType.GREGORIAN,
                    LocalDensity provides Density(density = 1f, fontScale = 1f),
                ) {
                    Box(modifier = Modifier.width(360.dp).height(800.dp)) {
                        OrdersListContent(
                            state = ListUiState(items = orders, totalItems = 2),
                            orderStatuses = defaultStatuses,
                            statusLabels = defaultStatuses.associate { it.slug to it.label },
                            currency = "IRR",
                            language = AppLanguage.EN,
                            calendarType = CalendarType.GREGORIAN,
                            convertIrrToToman = false,
                            zoneId = ZoneId.of("UTC"),
                            isOnline = true,
                            canWrite = true,
                            isSelectionMode = isSelectionMode,
                            selectedOrderIds = selectedIds,
                            isApplyingBulkStatus = false,
                            onRefresh = {},
                            onLoadMore = {},
                            onSearchChange = {},
                            onStatusFilterChange = {},
                            onResetFilters = {},
                            onToggleSort = {},
                            onEnterSelectionMode = { isSelectionMode = true },
                            onExitSelectionMode = {
                                isSelectionMode = false
                                selectedIds = emptySet()
                            },
                            onToggleSelectOrder = { id ->
                                val next = if (id in selectedIds) selectedIds - id else selectedIds + id
                                selectedIds = next
                                isSelectionMode = next.isNotEmpty()
                            },
                            onToggleSelectAll = {
                                val allSelected = selectedIds.size == orders.size
                                selectedIds = if (allSelected) emptySet() else orders.map { it.id }.toSet()
                                if (selectedIds.isEmpty()) isSelectionMode = false
                            },
                            onCreateOrderClick = {},
                            onOpenOrder = {},
                            onOpenInvoice = { invoiceClicks += 1 },
                            onBulkStatusClick = { bulkStatusClicks += 1 },
                            onBulkPdfClick = { bulkPdfClicks += 1 },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Normal mode: FAB & invoice icon visible, bulk bar hidden
        composeTestRule.onNodeWithTag("create_order_fab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_card_invoice_11").assertIsDisplayed().performClick()
        assertEquals(1, invoiceClicks)

        // Enter multi-select mode
        composeTestRule.onNodeWithTag("orders_multiselect_toggle").performClick()
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("order_checkbox_11", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("order_card_invoice_11").fetchSemanticsNodes().let {
            assertTrue(it.isEmpty())
        }
        composeTestRule.onAllNodesWithTag("create_order_fab").fetchSemanticsNodes().let {
            assertTrue(it.isEmpty())
        }

        // Select one order -> bulk bar appears
        composeTestRule.onNodeWithTag("order_card_11").performClick()
        composeTestRule.mainClock.advanceTimeBy(350L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("orders_bulk_status_button").assertIsDisplayed().assertIsEnabled().performClick()
        composeTestRule.onNodeWithTag("orders_bulk_pdf_button").assertIsDisplayed().assertIsEnabled().performClick()
        assertEquals(1, bulkStatusClicks)
        assertEquals(1, bulkPdfClicks)
        composeTestRule.onNodeWithText("1 selected").assertIsDisplayed()

        // Select all -> count updates and button switches to Clear
        composeTestRule.onNodeWithTag("orders_select_all_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2 selected").assertIsDisplayed()
        composeTestRule.onNodeWithText("Clear").assertIsDisplayed()

        // Exit selection mode
        composeTestRule.onNodeWithTag("orders_exit_selection_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_order_fab").assertIsDisplayed()
    }

    @Test
    fun offlineModeHidesFabDisablesBulkStatusAndKeepsBulkPdfEnabled() {
        renderOrders(
            state = ListUiState(items = listOf(sampleOrder(id = 7L, number = "7007")), totalItems = 1),
            language = AppLanguage.FA,
            isOnline = false,
            canWrite = true,
            isSelectionMode = true,
            selectedOrderIds = setOf(7L),
        )

        composeTestRule.onAllNodesWithTag("create_order_fab").fetchSemanticsNodes().let {
            assertTrue(it.isEmpty())
        }
        composeTestRule.onNodeWithTag("orders_bulk_status_button").assertIsDisplayed().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("orders_bulk_pdf_button").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun readOnlyStoreHidesFabAndDisablesBulkStatus() {
        renderOrders(
            state = ListUiState(items = listOf(sampleOrder(id = 8L, number = "8008")), totalItems = 1),
            language = AppLanguage.EN,
            isOnline = true,
            canWrite = false,
            isSelectionMode = true,
            selectedOrderIds = setOf(8L),
        )

        composeTestRule.onAllNodesWithTag("create_order_fab").fetchSemanticsNodes().let {
            assertTrue(it.isEmpty())
        }
        composeTestRule.onNodeWithTag("orders_bulk_status_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("orders_bulk_pdf_button").assertIsEnabled()
    }

    @Test
    fun emptyWithActiveFilterShowsClearFiltersButton() {
        var resetClicks = 0
        renderOrders(
            state = ListUiState(items = emptyList(), statusFilter = "completed", searchQuery = "xyz"),
            language = AppLanguage.FA,
            onResetFilters = { resetClicks += 1 },
        )

        composeTestRule.onNodeWithTag("empty_state_action_button").assertIsDisplayed().performClick()
        assertEquals(1, resetClicks)
    }

    @Test
    fun errorStateShowsRetryButton() {
        var retries = 0
        renderOrders(
            state = ListUiState(items = emptyList(), error = AppError.NoInternet()),
            language = AppLanguage.EN,
            onRefresh = { retries += 1 },
        )
        composeTestRule.onNodeWithTag("error_retry_button").assertIsDisplayed().performClick()
        assertEquals(1, retries)
    }

    @Test
    fun paginationLoadMoreButtonTriggersCallback() {
        var loadMoreClicks = 0
        renderOrders(
            state = ListUiState(
                items = listOf(sampleOrder(id = 1L, number = "1001")),
                page = 1,
                totalPages = 3,
                totalItems = 45,
            ),
            language = AppLanguage.EN,
            onLoadMore = { loadMoreClicks += 1 },
        )
        composeTestRule.onNodeWithTag("orders_load_more_button").assertIsDisplayed().performClick()
        assertEquals(1, loadMoreClicks)
    }

    @Test
    fun responsive320dpLargeFontPersianRtlWithLongNameAndHugeMoney() {
        val extremeOrder = sampleOrder(
            id = 55L,
            number = "99887766",
            status = "courier-sent",
            total = "987654321000",
            firstName = "عبدالرحمن",
            lastName = "میرحسینی‌نژادطباطبایی‌اصل‌بروجردی",
            customerId = 0L,
            qty = 24,
        )
        renderOrders(
            state = ListUiState(
                items = listOf(extremeOrder),
                totalItems = 1280,
                sortDir = "asc",
                lastUpdatedAt = 1_767_000_000_000L,
            ),
            language = AppLanguage.FA,
            darkTheme = false,
            width = 320.dp,
            height = 760.dp,
            fontScale = 1.5f,
            isSelectionMode = true,
            selectedOrderIds = setOf(55L),
        )

        composeTestRule.onNodeWithTag("order_card_55").assertIsDisplayed()
        composeTestRule.onNodeWithTag("orders_bulk_status_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("orders_bulk_pdf_button").assertIsDisplayed()
    }

    @Test
    fun responsive360dpDarkPersianRendersCleanly() {
        val orders = listOf(
            sampleOrder(id = 1L, number = "3001", status = "processing"),
            sampleOrder(id = 2L, number = "3002", status = "completed", customerId = 0L),
            sampleOrder(id = 3L, number = "3003", status = "on-hold", firstName = "Nadia", lastName = "Karimi"),
        )
        renderOrders(
            state = ListUiState(items = orders, totalItems = 3),
            language = AppLanguage.FA,
            darkTheme = true,
            width = 360.dp,
            height = 800.dp,
            fontScale = 1f,
        )
        composeTestRule.onNodeWithTag("order_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_card_2").assertIsDisplayed()
    }

    @Test
    fun responsive393dpLightEnglishHandlesDuplicateIdsSafely() {
        val order = sampleOrder(id = 1L, number = "3001", status = "processing")
        renderOrders(
            state = ListUiState(items = listOf(order, order), totalItems = 2),
            language = AppLanguage.EN,
            darkTheme = false,
            width = 393.dp,
            height = 852.dp,
            fontScale = 1.3f,
        )
        composeTestRule.onNodeWithTag("orders_list").assertIsDisplayed()
    }

    @Test
    fun responsive840dpTabletTwoColumnGridDarkEnglish() {
        val orders = listOf(
            sampleOrder(id = 1L, number = "3001", status = "processing"),
            sampleOrder(id = 2L, number = "3002", status = "completed", customerId = 0L),
            sampleOrder(id = 3L, number = "3003", status = "on-hold", firstName = "Nadia", lastName = "Karimi"),
        )
        renderOrders(
            state = ListUiState(items = orders, totalItems = 3),
            language = AppLanguage.EN,
            darkTheme = true,
            width = 840.dp,
            height = 1024.dp,
            fontScale = 1f,
        )
        composeTestRule.onNodeWithTag("order_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_card_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_card_3").assertIsDisplayed()
    }

    @Test
    fun loadingStateRendersWithoutCrashing() {
        renderOrders(
            state = ListUiState(isLoading = true),
            language = AppLanguage.FA,
            darkTheme = true,
            width = 840.dp,
            height = 900.dp,
        )
        composeTestRule.onNodeWithTag("orders_search_input").assertIsDisplayed()
    }
}
