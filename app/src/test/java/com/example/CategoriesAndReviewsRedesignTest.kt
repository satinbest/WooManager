package com.example

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppError
import com.example.core.common.AppResult
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.domain.model.ApiPermission
import com.example.domain.model.ProductCategory
import com.example.domain.model.ProductReview
import com.example.domain.model.StoreConnection
import com.example.feature.categories.CategoriesContent
import com.example.feature.categories.CategoriesStateMath
import com.example.feature.categories.CategoryDeleteDialog
import com.example.feature.categories.CategoryEditorDialog
import com.example.feature.categories.CategorySubmissionGate
import com.example.feature.categories.runGuardedCategoryMutation
import com.example.feature.reviews.ReviewDeleteDialog
import com.example.feature.reviews.ReviewStatusTone
import com.example.feature.reviews.ReviewSubmissionGate
import com.example.feature.reviews.ReviewsContent
import com.example.feature.reviews.ReviewsStateMath
import com.example.feature.reviews.runGuardedReviewMutation
import com.example.ui.ListUiState
import com.example.ui.theme.WooManagerTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class CategoriesAndReviewsRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val rwStore = StoreConnection(
        id = "store-a",
        name = "Alpha Shop",
        baseUrl = "https://alpha.example.com",
        consumerKey = "ck_test_1",
        consumerSecret = "cs_test_1",
        permission = ApiPermission.READ_WRITE,
        timezone = "Asia/Tehran",
    )

    private val readOnlyStore = rwStore.copy(
        id = "store-ro",
        permission = ApiPermission.READ_ONLY,
    )

    private val sampleCategories = listOf(
        ProductCategory(id = 1L, name = "Electronics", count = 12, description = "Phones, laptops and accessories"),
        ProductCategory(id = 2L, name = "لوازم جانبی بسیار طولانی برای تست چیدمان", parent = 1L, count = 5, description = "توضیحات فارسی دسته"),
    )

    private val sampleReviews = listOf(
        ProductReview(
            id = 101L,
            productId = 55L,
            productName = "Wireless Headphones",
            reviewer = "Sara",
            reviewerEmail = "sara@example.com",
            review = "Clear sound and great battery life.",
            rating = 5,
            status = "approved",
            dateCreated = "2026-12-20T10:15:00Z",
        ),
        ProductReview(
            id = 102L,
            productId = 56L,
            productName = "گوشی هوشمند پرچمدار",
            reviewer = "رضا محمدی",
            reviewerEmail = "reza@example.com",
            review = "کیفیت ساخت بسیار عالی است اما ارسال کمی دیرتر از انتظار انجام شد و بسته‌بندی می‌توانست محکم‌تر باشد.",
            rating = 3,
            status = "hold",
            dateCreated = "2026-12-25T14:30:00Z",
        ),
    )

    private fun renderHarness(
        language: AppLanguage = AppLanguage.EN,
        darkTheme: Boolean = false,
        widthDp: Dp = 412.dp,
        fontScale: Float = 1f,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
        val layoutDirection = if (language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr
        val strings = AppStrings.forLanguage(language)
        val calendarType = if (language == AppLanguage.FA) CalendarType.JALALI else CalendarType.GREGORIAN
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDirection,
                LocalAppStrings provides strings,
                LocalCalendarType provides calendarType,
                LocalDensity provides Density(density = 1f, fontScale = fontScale),
            ) {
                WooManagerTheme(darkTheme = darkTheme) {
                    Box(modifier = Modifier.width(widthDp).height(900.dp)) {
                        content()
                    }
                }
            }
        }
    }

    // ---------------- Pure Unit & Coroutine Tests ----------------

    @Test
    fun categoriesStateMath_validationParentLookupAndReconcile() {
        assertFalse(CategoriesStateMath.validateName("   ").isValid)
        assertNotNull(CategoriesStateMath.validateName("").error(isFa = true))
        assertTrue(CategoriesStateMath.validateName("Shoes").isValid)

        val lookup = CategoriesStateMath.buildParentNameLookup(sampleCategories)
        assertEquals("Electronics", lookup[1L])

        assertNotNull(CategoriesStateMath.reconcilePendingDelete(sampleCategories[0], sampleCategories))
        assertNull(CategoriesStateMath.reconcilePendingDelete(ProductCategory(999L, "Gone"), sampleCategories))
    }

    @Test
    fun categoryMutation_guardsOfflineReadOnlySingleFlightAndLateStoreSwitch() = runBlocking {
        val gate = CategorySubmissionGate()
        var blockedCount = 0
        var successCount = 0
        var errorCount = 0

        // Offline blocked
        val offlineOk = runGuardedCategoryMutation(
            gate = gate,
            targetStoreId = "store-a",
            activeStoreIdProvider = { "store-a" },
            isOnlineProvider = { false },
            canWrite = true,
            action = { AppResult.Success(Unit) },
            onBusyChange = {},
            onBlocked = { blockedCount++ },
            onSuccess = { successCount++ },
            onError = { errorCount++ },
        )
        assertFalse(offlineOk)
        assertEquals(1, blockedCount)

        // Read-only blocked
        val roOk = runGuardedCategoryMutation(
            gate = gate,
            targetStoreId = "store-a",
            activeStoreIdProvider = { "store-a" },
            isOnlineProvider = { true },
            canWrite = false,
            action = { AppResult.Success(Unit) },
            onBusyChange = {},
            onBlocked = { blockedCount++ },
            onSuccess = { successCount++ },
            onError = { errorCount++ },
        )
        assertFalse(roOk)
        assertEquals(2, blockedCount)

        // Single-flight + late response after store switch ignored + gate released in finally
        var activeStoreId = "store-a"
        val deferred = CompletableDeferred<AppResult<Unit>>()
        var actionCalls = 0
        val busyEvents = mutableListOf<Boolean>()

        val first = async {
            runGuardedCategoryMutation(
                gate = gate,
                targetStoreId = "store-a",
                activeStoreIdProvider = { activeStoreId },
                isOnlineProvider = { true },
                canWrite = true,
                action = {
                    actionCalls++
                    deferred.await()
                },
                onBusyChange = { busyEvents += it },
                onBlocked = { blockedCount++ },
                onSuccess = { successCount++ },
                onError = { errorCount++ },
            )
        }
        // Let first acquire
        while (!gate.isBusy) {
            kotlinx.coroutines.yield()
        }
        val second = runGuardedCategoryMutation(
            gate = gate,
            targetStoreId = "store-a",
            activeStoreIdProvider = { activeStoreId },
            isOnlineProvider = { true },
            canWrite = true,
            action = {
                actionCalls++
                AppResult.Success(Unit)
            },
            onBusyChange = {},
            onBlocked = {},
            onSuccess = { successCount++ },
            onError = {},
        )
        assertFalse(second)
        assertEquals(1, actionCalls)

        // Switch store BEFORE server responds -> late success must NOT invoke onSuccess
        activeStoreId = "store-b"
        deferred.complete(AppResult.Success(Unit))
        first.await()
        assertEquals(0, successCount)
        assertFalse(gate.isBusy)
        assertEquals(listOf(true, false), busyEvents)

        // Error never triggers onSuccess
        runGuardedCategoryMutation(
            gate = gate,
            targetStoreId = "store-b",
            activeStoreIdProvider = { activeStoreId },
            isOnlineProvider = { true },
            canWrite = true,
            action = { AppResult.Error(AppError.NoInternet()) },
            onBusyChange = {},
            onBlocked = {},
            onSuccess = { successCount++ },
            onError = { errorCount++ },
        )
        assertEquals(0, successCount)
        assertEquals(1, errorCount)
    }

    @Test
    fun reviewsStateMath_andGuardedReviewMutation() = runBlocking {
        assertEquals("any", ReviewsStateMath.normalizeFilter("spam"))
        assertEquals("approved", ReviewsStateMath.normalizeFilter("approved"))
        assertEquals("hold", ReviewsStateMath.nextModerationStatus("approved"))
        assertEquals("approved", ReviewsStateMath.nextModerationStatus("hold"))
        assertEquals(ReviewStatusTone.APPROVED, ReviewsStateMath.statusTone("approved"))
        assertEquals(ReviewStatusTone.HOLD, ReviewsStateMath.statusTone("hold"))
        assertEquals(ReviewStatusTone.UNKNOWN, ReviewsStateMath.statusTone("custom"))
        assertEquals(5, ReviewsStateMath.clampRating(9))
        assertEquals(0, ReviewsStateMath.clampRating(-2))
        assertEquals("Rated 4 out of 5 stars", ReviewsStateMath.ratingContentDescription(4, isFa = false))

        val gate = ReviewSubmissionGate()
        var successCalled = 0
        var activeStore = "store-a"
        val pending = CompletableDeferred<AppResult<Unit>>()
        val job = async {
            runGuardedReviewMutation(
                gate = gate,
                targetStoreId = "store-a",
                activeStoreIdProvider = { activeStore },
                isOnlineProvider = { true },
                canWrite = true,
                action = { pending.await() },
                onBusyChange = {},
                onBlocked = {},
                onSuccess = { successCalled++ },
                onError = {},
            )
        }
        while (!gate.isBusy) {
            kotlinx.coroutines.yield()
        }
        // Duplicate call ignored while busy
        assertFalse(
            runGuardedReviewMutation(
                gate = gate,
                targetStoreId = "store-a",
                activeStoreIdProvider = { activeStore },
                isOnlineProvider = { true },
                canWrite = true,
                action = { AppResult.Success(Unit) },
                onBusyChange = {},
                onBlocked = {},
                onSuccess = { successCalled++ },
                onError = {},
            )
        )
        // Store switched -> late response dropped
        activeStore = "store-b"
        pending.complete(AppResult.Success(Unit))
        job.await()
        assertEquals(0, successCalled)
        assertFalse(gate.isBusy)
    }

    // ---------------- Categories Compose Tests ----------------

    @Test
    fun categories_rendersListDeleteDialogAndNeverDeletesOnCardTap() {
        var deleteClicks = 0
        var selectedForDelete by mutableStateOf<ProductCategory?>(null)
        var confirmedDelete = false

        renderHarness(language = AppLanguage.EN, widthDp = 640.dp) {
            CategoriesContent(
                store = rwStore,
                state = ListUiState(items = sampleCategories, totalItems = 2, lastUpdatedAt = 1_700_000_000_000L),
                language = AppLanguage.EN,
                calendarType = CalendarType.GREGORIAN,
                isOnline = true,
                isMutating = false,
                onBack = {},
                onRefresh = {},
                onCreateClick = {},
                onDeleteClick = {
                    deleteClicks++
                    selectedForDelete = it
                },
            )
            selectedForDelete?.let { cat ->
                CategoryDeleteDialog(
                    category = cat,
                    isFa = false,
                    isDeleting = false,
                    onDismiss = { selectedForDelete = null },
                    onConfirm = { confirmedDelete = true },
                )
            }
        }

        // Tapping card never triggers delete
        composeTestRule.onNodeWithTag("category_card_1").performClick()
        assertEquals(0, deleteClicks)

        // Delete button opens confirmation dialog with exact category name & product count
        composeTestRule.onNodeWithTag("category_delete_button_1").performClick()
        assertEquals(1, deleteClicks)
        composeTestRule.onNodeWithTag("category_confirm_delete_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Products currently assigned: 12").assertIsDisplayed()
        composeTestRule.onNodeWithTag("category_confirm_delete_button").performClick()
        assertTrue(confirmedDelete)
    }

    @Test
    fun categories_editorValidatesEmptyNameAndDisablesWhileSaving() {
        var savedName: String? = null
        var isSaving by mutableStateOf(false)

        renderHarness(language = AppLanguage.EN, widthDp = 393.dp) {
            CategoryEditorDialog(
                storeId = rwStore.id,
                isFa = false,
                isSaving = isSaving,
                errorText = null,
                onDismiss = {},
                onSave = { name, _ -> savedName = name },
            )
        }

        composeTestRule.onNodeWithTag("category_save_button").performClick()
        composeTestRule.onNodeWithText("Category name is required.").assertIsDisplayed()
        assertNull(savedName)

        composeTestRule.onNodeWithTag("category_name_input").performTextInput("Winter Coats")
        composeTestRule.onNodeWithTag("category_save_button").performClick()
        assertEquals("Winter Coats", savedName)

        composeTestRule.runOnIdle { isSaving = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("category_save_button").assertIsNotEnabled()
    }

    @Test
    fun categories_readOnlyHidesFabAndDelete_and320dpFaRtlDark() {
        renderHarness(
            language = AppLanguage.FA,
            darkTheme = true,
            widthDp = 320.dp,
            fontScale = 1.5f,
        ) {
            CategoriesContent(
                store = readOnlyStore,
                state = ListUiState(items = sampleCategories, totalItems = 2, lastUpdatedAt = 1_700_000_000_000L),
                language = AppLanguage.FA,
                calendarType = CalendarType.JALALI,
                isOnline = true,
                isMutating = false,
                onBack = {},
                onRefresh = {},
                onCreateClick = {},
                onDeleteClick = {},
            )
        }

        composeTestRule.onNodeWithTag("categories_readonly_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("categories_add_fab").assertDoesNotExist()
        composeTestRule.onNodeWithTag("category_delete_button_1").assertDoesNotExist()
    }

    // ---------------- Reviews Compose Tests ----------------

    @Test
    fun reviews_filtersModerateAndDeleteConfirmationDialog() {
        var selectedFilter = ""
        var moderatedPair: Pair<Long, String>? = null
        var pendingDelete by mutableStateOf<ProductReview?>(null)
        var confirmedDelete = false

        renderHarness(language = AppLanguage.EN, widthDp = 840.dp) {
            ReviewsContent(
                store = rwStore,
                state = ListUiState(
                    items = sampleReviews,
                    totalItems = 2,
                    statusFilter = "any",
                    lastUpdatedAt = 1_700_000_000_000L,
                ),
                language = AppLanguage.EN,
                calendarType = CalendarType.GREGORIAN,
                isOnline = true,
                isMutating = false,
                mutatingReviewId = null,
                onBack = {},
                onSelectFilter = { selectedFilter = it },
                onRefresh = {},
                onModerateClick = { rev, status -> moderatedPair = rev.id to status },
                onDeleteClick = { pendingDelete = it },
            )
            pendingDelete?.let { rev ->
                ReviewDeleteDialog(
                    review = rev,
                    isFa = false,
                    isDeleting = false,
                    onDismiss = { pendingDelete = null },
                    onConfirm = { confirmedDelete = true },
                )
            }
        }

        composeTestRule.onNode(hasContentDescription("Rated 5 out of 5 stars")).assertExists()
        composeTestRule.onNodeWithTag("reviews_filter_hold").performClick()
        assertEquals("hold", selectedFilter)

        // Hold approved review 101
        composeTestRule.onNodeWithTag("review_hold_button_101").performClick()
        assertEquals(101L to "hold", moderatedPair)

        // Approve held review 102
        composeTestRule.onNodeWithTag("review_approve_button_102").performClick()
        assertEquals(102L to "approved", moderatedPair)

        // Delete opens confirmation dialog identifying affected product
        composeTestRule.onNodeWithTag("review_delete_button_101").performClick()
        composeTestRule.onNodeWithText("Product: Wireless Headphones").assertIsDisplayed()
        composeTestRule.onNodeWithTag("review_confirm_delete_button").performClick()
        assertTrue(confirmedDelete)
    }

    @Test
    fun reviews_offlineFilteredEmptyAnd320dpFaRtlDarkLargeFont() {
        var resetFilter = ""

        renderHarness(
            language = AppLanguage.FA,
            darkTheme = true,
            widthDp = 320.dp,
            fontScale = 1.5f,
        ) {
            ReviewsContent(
                store = rwStore,
                state = ListUiState(items = emptyList(), statusFilter = "hold"),
                language = AppLanguage.FA,
                calendarType = CalendarType.JALALI,
                isOnline = false,
                isMutating = false,
                mutatingReviewId = null,
                onBack = {},
                onSelectFilter = { resetFilter = it },
                onRefresh = {},
                onModerateClick = { _, _ -> },
                onDeleteClick = {},
            )
        }

        composeTestRule.onNodeWithTag("reviews_list").performScrollToNode(hasTestTag("reviews_empty_state"))
        composeTestRule.onNodeWithText("نمایش همه").performClick()
        assertEquals("any", resetFilter)
    }
}
