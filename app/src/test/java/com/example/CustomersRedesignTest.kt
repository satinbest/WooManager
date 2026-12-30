package com.example

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppError
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.core.security.UserSettings
import com.example.domain.model.Address
import com.example.domain.model.ApiPermission
import com.example.domain.model.Customer
import com.example.domain.model.Order
import com.example.domain.model.StoreConnection
import com.example.domain.usecase.CustomerSpendEnricher
import com.example.feature.customers.CustomerEditorDialog
import com.example.feature.customers.CustomerStatsSource
import com.example.feature.customers.CustomerSubmissionGate
import com.example.feature.customers.CustomersDirectoryContent
import com.example.feature.customers.CustomersStateMath
import com.example.ui.ListUiState
import com.example.ui.theme.WooManagerTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class CustomersRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val storeA = StoreConnection(
        id = "store-a",
        name = "فروشگاه الف",
        baseUrl = "https://a.example.com",
        consumerKey = "ck_a",
        consumerSecret = "cs_a",
        permission = ApiPermission.READ_WRITE,
        currencyCode = "IRR",
        timezone = "Asia/Tehran",
    )

    private val sara = Customer(
        id = 10L,
        email = "sara@example.com",
        firstName = "سارا",
        lastName = "محمدی",
        username = "sara_m",
        billing = Address(
            firstName = "سارا",
            lastName = "محمدی",
            address1 = "خیابان ولیعصر، پلاک ۱۲",
            city = "تهران",
            phone = "09121112233",
            email = "sara@example.com",
        ),
        shipping = Address(
            firstName = "سارا",
            lastName = "محمدی",
            address1 = "بلوار میرداماد، واحد ۴",
            city = "تهران",
        ),
        ordersCount = 0,
        totalSpent = BigDecimal.ZERO,
        dateCreated = "2026-06-15T10:00:00",
    )

    private val ali = Customer(
        id = 20L,
        email = "ali@example.com",
        firstName = "علی",
        lastName = "رضایی",
        username = "ali_r",
        billing = Address(firstName = "علی", lastName = "رضایی", phone = "09134445566", email = "ali@example.com"),
        shipping = Address(),
        ordersCount = 4,
        totalSpent = BigDecimal("8500000"),
        dateCreated = "2026-02-01T10:00:00",
    )

    private val saraOrder = Order(
        id = 501L,
        number = "501",
        status = "completed",
        currency = "IRR",
        dateCreated = "2026-12-20T12:00:00",
        dateModified = "2026-12-20T12:00:00",
        total = BigDecimal("1200000"),
        subtotal = BigDecimal("1200000"),
        discountTotal = BigDecimal.ZERO,
        shippingTotal = BigDecimal.ZERO,
        totalTax = BigDecimal.ZERO,
        customerId = 10L,
        billing = Address(firstName = "سارا", lastName = "محمدی", email = "sara@example.com", phone = "09121112233"),
        shipping = Address(),
        paymentMethod = "zarinpal",
        paymentMethodTitle = "زرین‌پال",
        shippingMethodTitle = "پست",
        customerNote = "",
        lineItems = emptyList(),
        refunds = emptyList(),
        totalRefunded = BigDecimal.ZERO,
    )

    private val guestOrder = Order(
        id = 701L,
        number = "701",
        status = "processing",
        currency = "IRR",
        dateCreated = "2026-12-25T15:00:00",
        dateModified = "2026-12-25T15:00:00",
        total = BigDecimal("650000"),
        subtotal = BigDecimal("650000"),
        discountTotal = BigDecimal.ZERO,
        shippingTotal = BigDecimal.ZERO,
        totalTax = BigDecimal.ZERO,
        customerId = 0L,
        billing = Address(firstName = "مریم", lastName = "نوری", phone = "09151234567"),
        shipping = Address(),
        paymentMethod = "zarinpal",
        paymentMethodTitle = "زرین‌پال",
        shippingMethodTitle = "پست",
        customerNote = "",
        lineItems = emptyList(),
        refunds = emptyList(),
        totalRefunded = BigDecimal.ZERO,
    )

    private fun renderDirectory(
        settings: UserSettings = UserSettings(language = AppLanguage.FA, convertIrrToToman = true),
        store: StoreConnection? = storeA,
        state: ListUiState<Customer> = ListUiState(items = listOf(sara, ali), totalItems = 12, page = 1, totalPages = 2, lastUpdatedAt = 1_767_000_000_000L),
        ordersState: ListUiState<Order> = ListUiState(items = listOf(saraOrder, guestOrder), totalItems = 50),
        isOnline: Boolean = true,
        isSubmitting: Boolean = false,
        selectedCustomerId: Long? = null,
        selectedStoreId: String? = store?.id,
        width: Dp = 393.dp,
        height: Dp = 900.dp,
        darkTheme: Boolean = false,
        fontScale: Float = 1f,
        reducedMotion: Boolean = true,
        onSearchChange: (String) -> Unit = {},
        onClearSearch: () -> Unit = {},
        onRefresh: () -> Unit = {},
        onLoadMore: () -> Unit = {},
        onSelectCustomer: (Customer) -> Unit = {},
        onDismissDetail: () -> Unit = {},
        onCreateCustomer: () -> Unit = {},
        onCall: (Customer) -> Unit = {},
        onSms: (Customer) -> Unit = {},
        onEmail: (Customer) -> Unit = {},
        onEditCustomer: (Customer) -> Unit = {},
        onDeleteCustomer: (Customer) -> Unit = {},
        onOpenOrder: (Long) -> Unit = {},
    ) {
        val isFa = settings.language == AppLanguage.FA
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            if (reducedMotion) 0f else 1f,
        )
        val displayItems = CustomersStateMath.buildDisplayItems(state.items, ordersState.items, if (isFa) "؟" else "?")
        val guests = CustomerSpendEnricher.summarizeGuestBuyers(ordersState.items)
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalAppStrings provides AppStrings.forLanguage(settings.language),
                    LocalCalendarType provides if (isFa) CalendarType.JALALI else CalendarType.GREGORIAN,
                    LocalLayoutDirection provides if (isFa) LayoutDirection.Rtl else LayoutDirection.Ltr,
                    LocalDensity provides Density(density = LocalDensity.current.density, fontScale = fontScale),
                ) {
                    Box(modifier = Modifier.width(width).height(height)) {
                        CustomersDirectoryContent(
                            settings = settings,
                            store = store,
                            state = state,
                            ordersState = ordersState,
                            displayItems = displayItems,
                            guestBuyers = guests,
                            statusLabels = emptyMap(),
                            zoneId = ZoneId.of("Asia/Tehran"),
                            isOnline = isOnline,
                            isSubmitting = isSubmitting,
                            selectedCustomerId = selectedCustomerId,
                            selectedStoreId = selectedStoreId,
                            onSearchChange = onSearchChange,
                            onClearSearch = onClearSearch,
                            onRefresh = onRefresh,
                            onLoadMore = onLoadMore,
                            onSelectCustomer = onSelectCustomer,
                            onDismissDetail = onDismissDetail,
                            onCreateCustomer = onCreateCustomer,
                            onCall = onCall,
                            onSms = onSms,
                            onEmail = onEmail,
                            onEditCustomer = onEditCustomer,
                            onDeleteCustomer = onDeleteCustomer,
                            onOpenOrder = onOpenOrder,
                        )
                    }
                }
            }
        }
    }

    // ---- Pure unit & coroutine tests ----

    @Test
    fun buildDisplayItems_classifiesStatsProvenanceAccurately() {
        val noActivity = ali.copy(id = 30L, email = "zero@example.com", billing = Address(), ordersCount = 0, totalSpent = BigDecimal.ZERO)
        val items = CustomersStateMath.buildDisplayItems(
            customers = listOf(sara, ali, noActivity),
            orders = listOf(saraOrder),
        )
        val saraItem = items.first { it.raw.id == 10L }
        assertEquals(CustomerStatsSource.SUPPLEMENTED_BY_LOADED_ORDERS, saraItem.statsSource)
        assertEquals(1, saraItem.enriched.ordersCount)
        assertEquals(BigDecimal("1200000"), saraItem.enriched.totalSpent)

        val aliItem = items.first { it.raw.id == 20L }
        assertEquals(CustomerStatsSource.WOOCOMMERCE, aliItem.statsSource)

        val zeroItem = items.first { it.raw.id == 30L }
        assertEquals(CustomerStatsSource.NONE, zeroItem.statsSource)
    }

    @Test
    fun resolveSelectedItem_preventsCrossStoreLeakage() {
        val items = CustomersStateMath.buildDisplayItems(listOf(sara, ali), listOf(saraOrder))
        // Stale selection from store-a when store-b is active must NOT match
        val stale = CustomersStateMath.resolveSelectedItem(
            selectedCustomerId = 10L,
            selectedStoreId = "store-a",
            activeStoreId = "store-b",
            items = items,
            fallbackToFirst = false,
        )
        assertNull(stale)

        // Matching store returns the exact customer
        val valid = CustomersStateMath.resolveSelectedItem(
            selectedCustomerId = 20L,
            selectedStoreId = "store-b",
            activeStoreId = "store-b",
            items = items,
            fallbackToFirst = false,
        )
        assertNotNull(valid)
        assertEquals(20L, valid?.enriched?.id)
    }

    @Test
    fun safeInitial_emailValidation_andOrdersScope_handleEdgeCases() {
        assertEquals("؟", CustomersStateMath.safeInitial("   ", "؟"))
        assertEquals("س", CustomersStateMath.safeInitial("سارا", "?"))
        assertEquals("A", CustomersStateMath.safeInitial("alice", "?"))

        assertFalse(CustomersStateMath.validateCustomerEmail(""))
        assertFalse(CustomersStateMath.validateCustomerEmail("not-an-email"))
        assertFalse(CustomersStateMath.validateCustomerEmail("a b@example.com"))
        assertTrue(CustomersStateMath.validateCustomerEmail("user@example.com"))

        val partial = CustomersStateMath.computeOrdersScope(loadedCount = 20, totalCount = 100)
        assertTrue(partial.isPartial)
        assertEquals(100, partial.knownTotalCount)

        val unknown = CustomersStateMath.computeOrdersScope(loadedCount = 12, totalCount = 0)
        assertFalse(unknown.isPartial)
        assertNull(unknown.knownTotalCount)
    }

    @Test
    fun customerSubmissionGate_blocksConcurrentAndReleasesOnCancellation() = runTest {
        val gate = CustomerSubmissionGate()
        val started = CompletableDeferred<Unit>()
        val proceed = CompletableDeferred<Unit>()
        var calls = 0

        val job1 = launch {
            try {
                gate.runExclusive {
                    calls++
                    started.complete(Unit)
                    proceed.await()
                }
            } catch (_: CancellationException) {
                // Expected cancellation
            }
        }
        started.await()
        assertFalse(gate.tryAcquire())
        assertEquals(1, calls)

        job1.cancel()
        proceed.complete(Unit)
        advanceUntilIdle()
        assertFalse(gate.isBusy)
        assertTrue(gate.tryAcquire())
        gate.release()
    }

    // ---- Robolectric Compose tests ----

    @Test
    fun directory_showsRegisteredCustomersAndGuestBuyersWithScope() {
        renderDirectory(settings = UserSettings(language = AppLanguage.EN, convertIrrToToman = false))
        composeTestRule.onNodeWithTag("customer_card_10").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customer_card_20").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customers_total_badge").assertIsDisplayed()

        composeTestRule.onNodeWithTag("customers_list").performScrollToNode(hasTestTag("guest_buyers_section_header"))
        composeTestRule.onNodeWithTag("guest_buyers_section_header").assertIsDisplayed()
        composeTestRule.onNodeWithText("Guest Buyers").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customers_list").performScrollToNode(hasTestTag("guest_buyer_card_phone:9151234567"))
        composeTestRule.onNodeWithTag("guest_buyer_card_phone:9151234567").assertIsDisplayed()
    }

    @Test
    fun searchClearAndEmptyState_triggerCallbacks() {
        var cleared = false
        renderDirectory(
            settings = UserSettings(language = AppLanguage.EN),
            state = ListUiState(items = emptyList(), searchQuery = "missing@example.com"),
            ordersState = ListUiState(items = emptyList()),
            onClearSearch = { cleared = true },
        )
        composeTestRule.onNodeWithTag("customers_clear_search_button").performClick()
        assertTrue(cleared)
    }

    @Test
    fun customerDetailSheet_showsProvenanceAndInvokesContactManagementAndOrderCallbacks() {
        var called = false
        var texted = false
        var emailed = false
        var edited = false
        var deleted = false
        var openedOrder: Long? = null

        renderDirectory(
            settings = UserSettings(language = AppLanguage.EN, convertIrrToToman = false),
            selectedCustomerId = 10L,
            selectedStoreId = storeA.id,
            onCall = { called = true },
            onSms = { texted = true },
            onEmail = { emailed = true },
            onEditCustomer = { edited = true },
            onDeleteCustomer = { deleted = true },
            onOpenOrder = { openedOrder = it },
        )
        composeTestRule.onNodeWithTag("customer_detail_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customer_stats_source_caption").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customer_call_button").performClick()
        composeTestRule.onNodeWithTag("customer_sms_button").performClick()
        composeTestRule.onNodeWithTag("customer_email_button").performClick()
        composeTestRule.onNodeWithTag("customer_info_expand_toggle").performClick()
        composeTestRule.onNodeWithText("Shipping address").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customer_order_row_501").performClick()
        composeTestRule.onNodeWithTag("customer_edit_button").performClick()
        composeTestRule.onNodeWithTag("customer_delete_button").performClick()

        assertTrue(called)
        assertTrue(texted)
        assertTrue(emailed)
        assertTrue(edited)
        assertTrue(deleted)
        assertEquals(501L, openedOrder)
    }

    @Test
    fun guestBuyerClick_opensLatestOrder() {
        var openedOrder: Long? = null
        renderDirectory(
            settings = UserSettings(language = AppLanguage.EN),
            onOpenOrder = { openedOrder = it },
        )
        composeTestRule.onNodeWithTag("customers_list").performScrollToNode(hasTestTag("guest_buyer_card_phone:9151234567"))
        composeTestRule.onNodeWithTag("guest_buyer_card_phone:9151234567").performClick()
        assertEquals(701L, openedOrder)
    }

    @Test
    fun offlineOrReadOnly_hidesCreateFabAndEditDeleteButtons() {
        renderDirectory(
            settings = UserSettings(language = AppLanguage.EN),
            store = storeA.copy(permission = ApiPermission.READ_ONLY),
            selectedCustomerId = 10L,
            selectedStoreId = storeA.id,
            width = 840.dp,
            height = 1000.dp,
        )
        composeTestRule.onNodeWithTag("create_customer_fab").assertDoesNotExist()
        composeTestRule.onNodeWithTag("customer_edit_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("customer_delete_button").assertDoesNotExist()
        composeTestRule.onNodeWithText("This store's API key is read-only.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun partialErrorAndLoadMore_invokeCallbacks() {
        var retried = false
        var loadedMore = false
        renderDirectory(
            settings = UserSettings(language = AppLanguage.EN),
            state = ListUiState(
                items = listOf(sara, ali),
                totalItems = 40,
                page = 1,
                totalPages = 3,
                error = AppError.NoInternet(),
            ),
            onRefresh = { retried = true },
            onLoadMore = { loadedMore = true },
        )
        composeTestRule.onNodeWithTag("customers_partial_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customers_partial_retry_button").performClick()
        assertTrue(retried)

        composeTestRule.onNodeWithTag("customers_list").performScrollToNode(hasTestTag("customers_load_more_button"))
        composeTestRule.onNodeWithTag("customers_load_more_button").performClick()
        assertTrue(loadedMore)
    }

    @Test
    fun customerEditorDialog_validatesBlankEmailAndSavesValidPayload() {
        var saved: Map<String, Any?>? = null
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CustomerEditorDialog(
                    storeId = storeA.id,
                    initial = null,
                    isFa = false,
                    isSaving = false,
                    onDismiss = {},
                    onSave = { saved = it },
                )
            }
        }
        composeTestRule.onNodeWithTag("customer_editor_save_button").performClick()
        assertNull(saved)
        composeTestRule.onNodeWithText("Please enter a valid email address.").assertIsDisplayed()

        composeTestRule.onNodeWithTag("customer_editor_email_input").performTextInput("new@example.com")
        composeTestRule.onNodeWithTag("customer_editor_save_button").performClick()
        assertEquals("new@example.com", saved?.get("email"))
    }

    @Test
    fun compact320dpRtlDarkLargeFont_rendersCleanly() {
        renderDirectory(
            settings = UserSettings(language = AppLanguage.FA, convertIrrToToman = true),
            width = 320.dp,
            height = 720.dp,
            darkTheme = true,
            fontScale = 1.5f,
            reducedMotion = true,
        )
        composeTestRule.onNodeWithTag("customer_card_10").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customers_search_input").assertIsDisplayed()
    }

    @Test
    fun expanded840dpLtrLight_rendersTwoPaneWithSelectionState() {
        renderDirectory(
            settings = UserSettings(language = AppLanguage.EN, convertIrrToToman = false),
            selectedCustomerId = 20L,
            selectedStoreId = storeA.id,
            width = 840.dp,
            height = 960.dp,
            darkTheme = false,
            fontScale = 1f,
            reducedMotion = false,
        )
        composeTestRule.onNodeWithTag("customer_card_20").assertIsSelected()
        composeTestRule.onNodeWithTag("customer_detail_pane").assertIsDisplayed()
        composeTestRule.onNodeWithText("Source: WooCommerce customer statistics").assertIsDisplayed()
    }

    @Test
    fun medium640dp_rendersTwoColumnGridAndIgnoresStaleStoreSelection() {
        renderDirectory(
            settings = UserSettings(language = AppLanguage.EN),
            selectedCustomerId = 10L,
            selectedStoreId = "different-store",
            width = 640.dp,
            height = 900.dp,
        )
        composeTestRule.onNodeWithTag("customer_card_10").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customer_card_20").assertIsDisplayed()
        // Stale store selection must NOT open the bottom sheet
        composeTestRule.onNodeWithTag("customer_detail_sheet").assertDoesNotExist()
    }
}
