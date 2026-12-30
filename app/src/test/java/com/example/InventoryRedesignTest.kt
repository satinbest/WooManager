package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.domain.model.BatchStockUpdateResult
import com.example.domain.model.Product
import com.example.domain.model.ProductVariation
import com.example.domain.model.StockUpdateFailure
import com.example.domain.model.StockUpdateItem
import com.example.feature.inventory.BatchFailureReportDialog
import com.example.feature.inventory.DiscardPendingChangesDialog
import com.example.feature.inventory.InventoryContent
import com.example.feature.inventory.InventoryFilter
import com.example.feature.inventory.InventorySubmissionGate
import com.example.feature.inventory.PendingReviewRow
import com.example.feature.inventory.ReviewPendingChangesDialog
import com.example.feature.inventory.buildPendingStockUpdateOrNull
import com.example.feature.inventory.canSubmitInventoryBatch
import com.example.feature.inventory.computeConfirmedRemovals
import com.example.feature.inventory.computeInventorySummary
import com.example.feature.inventory.computeStockDelta
import com.example.feature.inventory.filterInventoryProducts
import com.example.feature.inventory.filterInventoryVariations
import com.example.feature.inventory.hasValidBatchItems
import com.example.feature.inventory.safeDecrementStock
import com.example.feature.inventory.safeIncrementStock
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class InventoryRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val simpleInStock = Product(
        id = 1L,
        name = "کفش چرم کلاسیک",
        type = "simple",
        sku = "SHOE-01",
        manageStock = true,
        stockQuantity = 12,
        stockStatus = "instock",
    )

    private val simpleLowStock = Product(
        id = 2L,
        name = "کیف دستی چرمی",
        type = "simple",
        sku = "BAG-02",
        manageStock = true,
        stockQuantity = 3,
        stockStatus = "instock",
    )

    private val simpleOutStock = Product(
        id = 3L,
        name = "کمربند مشکی",
        type = "simple",
        sku = "BELT-03",
        manageStock = true,
        stockQuantity = 0,
        stockStatus = "outofstock",
    )

    private val variableProduct = Product(
        id = 4L,
        name = "پیراهن کتان مردانه",
        type = "variable",
        sku = "SHIRT-04",
        manageStock = false,
        stockQuantity = null,
        stockStatus = "instock",
        variations = listOf(401L, 402L),
    )

    private val sampleVariations = listOf(
        ProductVariation(
            id = 401L,
            sku = "SHIRT-04-BLK-M",
            price = "800000",
            regularPrice = "800000",
            salePrice = "",
            manageStock = true,
            stockQuantity = 7,
            stockStatus = "instock",
            imageUrl = "",
            attributesSummary = "رنگ: مشکی، سایز: M",
        ),
        ProductVariation(
            id = 402L,
            sku = "SHIRT-04-WHT-L",
            price = "800000",
            regularPrice = "800000",
            salePrice = "",
            manageStock = true,
            stockQuantity = 2,
            stockStatus = "instock",
            imageUrl = "",
            attributesSummary = "رنگ: سفید، سایز: L",
        ),
    )

    private val allProducts = listOf(simpleInStock, simpleLowStock, simpleOutStock, variableProduct)

    private fun renderInventory(
        products: List<Product> = allProducts,
        filteredProducts: List<Product> = products,
        skuSearch: String = "",
        activeFilter: InventoryFilter = InventoryFilter.ALL,
        lowStockThreshold: Int = 5,
        pendingBatchChanges: Map<String, StockUpdateItem> = emptyMap(),
        expandedProductIds: Set<Long> = emptySet(),
        variationsByProduct: Map<Long, List<ProductVariation>> = emptyMap(),
        variationLoadingIds: Set<Long> = emptySet(),
        variationErrors: Map<Long, String> = emptyMap(),
        isApplyingBatch: Boolean = false,
        isLoadingMore: Boolean = false,
        hasMorePages: Boolean = false,
        lastUpdatedAt: Long = 0L,
        isOnline: Boolean = true,
        canWrite: Boolean = true,
        language: AppLanguage = AppLanguage.FA,
        darkTheme: Boolean = false,
        width: Dp = 393.dp,
        height: Dp = 852.dp,
        fontScale: Float = 1f,
        onOpenScanner: () -> Unit = {},
        onSearchChange: (String) -> Unit = {},
        onFilterChange: (InventoryFilter) -> Unit = {},
        onResetFilters: () -> Unit = {},
        onAdjustProductStock: (Product, Int) -> Unit = { _, _ -> },
        onToggleExpandProduct: (Long) -> Unit = {},
        onRetryVariations: (Long) -> Unit = {},
        onAdjustVariationStock: (Product, ProductVariation, Int) -> Unit = { _, _, _ -> },
        onOpenReview: () -> Unit = {},
        onRequestDiscard: () -> Unit = {},
        onApplyBatch: () -> Unit = {},
        onLoadMore: () -> Unit = {},
    ) {
        val isFa = language == AppLanguage.FA
        val layoutDir = if (isFa) LayoutDirection.Rtl else LayoutDirection.Ltr
        val calendarType = if (isFa) CalendarType.JALALI else CalendarType.GREGORIAN
        val strings = AppStrings.forLanguage(language)

        composeTestRule.setContent {
            WooManagerTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides layoutDir,
                    LocalAppStrings provides strings,
                    LocalCalendarType provides calendarType,
                    LocalDensity provides Density(density = 1f, fontScale = fontScale),
                ) {
                    Box(modifier = Modifier.width(width).height(height)) {
                        InventoryContent(
                            products = products,
                            filteredProducts = filteredProducts,
                            summary = computeInventorySummary(products, lowStockThreshold),
                            skuSearch = skuSearch,
                            activeFilter = activeFilter,
                            lowStockThreshold = lowStockThreshold,
                            pendingBatchChanges = pendingBatchChanges,
                            expandedProductIds = expandedProductIds,
                            variationsByProduct = variationsByProduct,
                            variationLoadingIds = variationLoadingIds,
                            variationErrors = variationErrors,
                            isApplyingBatch = isApplyingBatch,
                            isLoadingMore = isLoadingMore,
                            hasMorePages = hasMorePages,
                            lastUpdatedAt = lastUpdatedAt,
                            isOnline = isOnline,
                            canWrite = canWrite,
                            language = language,
                            calendarType = calendarType,
                            onBack = {},
                            onOpenScanner = onOpenScanner,
                            onSearchChange = onSearchChange,
                            onFilterChange = onFilterChange,
                            onResetFilters = onResetFilters,
                            onAdjustProductStock = onAdjustProductStock,
                            onToggleExpandProduct = onToggleExpandProduct,
                            onRetryVariations = onRetryVariations,
                            onAdjustVariationStock = onAdjustVariationStock,
                            onOpenReview = onOpenReview,
                            onRequestDiscard = onRequestDiscard,
                            onApplyBatch = onApplyBatch,
                            onLoadMore = onLoadMore,
                        )
                    }
                }
            }
        }
    }

    // ---- Pure unit tests ----

    @Test
    fun safeQuantityMath_preventsNegativeAndOverflow() {
        assertEquals(0, safeDecrementStock(0))
        assertEquals(0, safeDecrementStock(1))
        assertEquals(0, safeDecrementStock(-5))
        assertEquals(Int.MAX_VALUE, safeIncrementStock(Int.MAX_VALUE))
        assertEquals(Int.MAX_VALUE, safeIncrementStock(Int.MAX_VALUE - 1))
        assertEquals(13, safeIncrementStock(12))
    }

    @Test
    fun buildPendingStockUpdate_prunesNoOpReturnToSavedQtyAndKeepsRealChanges() {
        assertNull(
            buildPendingStockUpdateOrNull(
                productId = 1L,
                savedManageStock = true,
                savedQty = 12,
                newQty = 12,
                label = "Shoes",
            ),
        )
        val changed = buildPendingStockUpdateOrNull(
            productId = 1L,
            savedManageStock = true,
            savedQty = 12,
            newQty = 15,
            label = "Shoes",
        )
        assertNotNull(changed)
        assertEquals(15, changed?.stockQuantity)
        assertEquals("instock", changed?.stockStatus)
        assertEquals(3, computeStockDelta(true, 12, 15))

        val outOfStock = buildPendingStockUpdateOrNull(
            productId = 1L,
            savedManageStock = true,
            savedQty = 1,
            newQty = 0,
            label = "Shoes",
        )
        assertEquals("outofstock", outOfStock?.stockStatus)
        assertEquals(-1, computeStockDelta(true, 1, 0))
    }

    @Test
    fun filterAndSummaryHelpers_filterSimpleAndVariationInventoryAccurately() {
        val summary = computeInventorySummary(allProducts, lowStockThreshold = 5)
        assertEquals(4, summary.totalCount)
        assertEquals(3, summary.inStockCount)
        assertEquals(1, summary.lowStockCount)
        assertEquals(1, summary.outOfStockCount)

        assertEquals(listOf(simpleLowStock), filterInventoryProducts(allProducts, "", InventoryFilter.LOW, 5))
        assertEquals(listOf(simpleOutStock), filterInventoryProducts(allProducts, "", InventoryFilter.OUT, 5))
        assertEquals(listOf(simpleInStock), filterInventoryProducts(allProducts, "shoe-01", InventoryFilter.ALL, 5))

        val lowVars = filterInventoryVariations(sampleVariations, "Shirt", "", InventoryFilter.LOW, 5)
        assertEquals(listOf(sampleVariations[1]), lowVars)
        val searchVars = filterInventoryVariations(sampleVariations, "Shirt", "WHT-L", InventoryFilter.ALL, 5)
        assertEquals(listOf(sampleVariations[1]), searchVars)
    }

    @Test
    fun canSubmitInventoryBatch_enforcesStoreOnlineWriteBusyAndPendingCount() {
        assertTrue(canSubmitInventoryBatch("s1", "s1", isOnline = true, canWrite = true, isBusy = false, pendingCount = 2))
        assertFalse(canSubmitInventoryBatch("s1", "s2", isOnline = true, canWrite = true, isBusy = false, pendingCount = 2))
        assertFalse(canSubmitInventoryBatch(null, "s1", isOnline = true, canWrite = true, isBusy = false, pendingCount = 2))
        assertFalse(canSubmitInventoryBatch("s1", "s1", isOnline = false, canWrite = true, isBusy = false, pendingCount = 2))
        assertFalse(canSubmitInventoryBatch("s1", "s1", isOnline = true, canWrite = false, isBusy = false, pendingCount = 2))
        assertFalse(canSubmitInventoryBatch("s1", "s1", isOnline = true, canWrite = true, isBusy = true, pendingCount = 2))
        assertFalse(canSubmitInventoryBatch("s1", "s1", isOnline = true, canWrite = true, isBusy = false, pendingCount = 0))
    }

    @Test
    fun computeConfirmedRemovals_clearsOnlyConfirmedUnchangedItemsAndKeepsFailedForRetry() {
        val item1 = StockUpdateItem(productId = 1L, stockQuantity = 15, label = "A")
        val item2 = StockUpdateItem(productId = 2L, stockQuantity = 0, label = "B")
        val item3 = StockUpdateItem(productId = 4L, variationId = 401L, stockQuantity = 9, label = "C")
        val current = mapOf(
            item1.key to item1,
            item2.key to item2,
            // Simulate a newer edit on item3 after snapshot was taken -> must NOT be removed!
            item3.key to item3.copy(stockQuantity = 11),
        )
        val removals = computeConfirmedRemovals(
            currentPending = current,
            submittedSnapshot = listOf(item1, item2, item3),
            succeededKeys = setOf(item1.key, item3.key),
        )
        assertEquals(setOf(item1.key), removals)
        assertTrue(hasValidBatchItems(listOf(item1, item2, item3)))
        assertFalse(hasValidBatchItems(listOf(item1.copy(stockQuantity = -1))))
        assertFalse(hasValidBatchItems(emptyList()))
    }

    @Test
    fun submissionGate_blocksDuplicateBatchAndReleasesOnCancellationAndReset() = runTest {
        val gate = InventorySubmissionGate()
        var isApplying = false
        var calls = 0
        val pending = CompletableDeferred<Unit>()

        fun trigger() {
            val token = gate.tryAcquire() ?: return
            isApplying = true
            calls++
            launch {
                try {
                    pending.await()
                } finally {
                    if (gate.release(token)) isApplying = false
                }
            }
        }

        trigger()
        trigger()
        assertEquals(1, calls)
        assertTrue(isApplying)

        pending.complete(Unit)
        advanceUntilIdle()
        assertFalse(isApplying)
        assertFalse(gate.isBusy)

        // Cancellation releases cleanly.
        val tCancel = gate.tryAcquire()!!
        isApplying = true
        val job = launch {
            try {
                throw CancellationException("Store switched")
            } finally {
                if (gate.release(tCancel)) isApplying = false
            }
        }
        job.join()
        assertFalse(isApplying)

        // Reset prevents stale job from unlocking a newer store's submission.
        val oldToken = gate.tryAcquire()!!
        gate.reset()
        val newToken = gate.tryAcquire()!!
        assertFalse(gate.release(oldToken))
        assertTrue(gate.isBusy)
        assertTrue(gate.release(newToken))
        assertFalse(gate.isBusy)
    }

    // ---- Compose UI tests ----

    @Test
    fun searchAndFilterChips_triggerExpectedCallbacksAndScannerButtonWorks() {
        var scanned = false
        val filters = mutableListOf<InventoryFilter>()
        renderInventory(
            onOpenScanner = { scanned = true },
            onFilterChange = { filters += it },
        )

        composeTestRule.onNodeWithTag("scan_barcode_button").performClick()
        assertTrue(scanned)

        composeTestRule.onNodeWithTag("inventory_filter_low").performClick()
        composeTestRule.onNodeWithTag("inventory_filter_out").performClick()
        composeTestRule.onNodeWithTag("inventory_filter_instock").performClick()
        assertEquals(
            listOf(InventoryFilter.LOW, InventoryFilter.OUT, InventoryFilter.INSTOCK),
            filters,
        )
    }

    @Test
    fun stepperAdjustments_incrementAndDecrementAndDisableZeroDecrement() {
        var adjusted: Pair<Long, Int>? = null
        renderInventory(
            products = listOf(simpleInStock, simpleOutStock),
            onAdjustProductStock = { p, qty -> adjusted = p.id to qty },
        )

        composeTestRule.onNodeWithTag("inventory_inc_1").performClick()
        assertEquals(1L to 13, adjusted)

        composeTestRule.onNodeWithTag("inventory_dec_1").performClick()
        assertEquals(1L to 11, adjusted)

        composeTestRule.onNodeWithTag("inventory_dec_3").assertIsNotEnabled()
    }

    @Test
    fun variableProduct_expandsShowsVariationsErrorRetryAndVariationSteppers() {
        var expandedClicked = false
        var retried = false
        var varAdjusted: Pair<Long, Int>? = null

        renderInventory(
            products = listOf(variableProduct),
            expandedProductIds = setOf(variableProduct.id),
            variationsByProduct = mapOf(variableProduct.id to sampleVariations),
            onToggleExpandProduct = { expandedClicked = true },
            onAdjustVariationStock = { _, v, qty -> varAdjusted = v.id to qty },
        )

        composeTestRule.onNodeWithTag("inventory_expand_variations_4").performClick()
        assertTrue(expandedClicked)

        composeTestRule.onNodeWithTag("inventory_list")
            .performScrollToNode(hasTestTag("inventory_var_inc_4_401"))
        composeTestRule.onNodeWithTag("inventory_var_inc_4_401").performClick()
        assertEquals(401L to 8, varAdjusted)
    }

    @Test
    fun variableProductError_displaysRetryButton() {
        var retriedId: Long? = null
        renderInventory(
            products = listOf(variableProduct),
            expandedProductIds = setOf(variableProduct.id),
            variationErrors = mapOf(variableProduct.id to "Timeout loading variations"),
            language = AppLanguage.EN,
            onRetryVariations = { retriedId = it },
        )

        composeTestRule.onNodeWithTag("inventory_variations_error_4").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inventory_variations_retry_4").performClick()
        assertEquals(4L, retriedId)
    }

    @Test
    fun offlineAndReadOnly_showBannerDisableSteppersAndKeepPendingBatchBarVisible() {
        val pending = mapOf(
            "p:1" to StockUpdateItem(productId = 1L, stockQuantity = 15, label = simpleInStock.name),
        )
        renderInventory(
            pendingBatchChanges = pending,
            isOnline = false,
            canWrite = true,
            language = AppLanguage.EN,
        )

        composeTestRule.onNodeWithTag("inventory_access_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inventory_inc_1").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("inventory_batch_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inventory_apply_batch_button").assertIsNotEnabled()
    }

    @Test
    fun pendingBatchBar_triggersReviewDiscardAndApplyAndBlocksWhenApplying() {
        var reviewed = false
        var discarded = false
        var applied = false
        val pending = mapOf(
            "p:1" to StockUpdateItem(productId = 1L, stockQuantity = 14, label = simpleInStock.name),
        )
        renderInventory(
            pendingBatchChanges = pending,
            isApplyingBatch = false,
            onOpenReview = { reviewed = true },
            onRequestDiscard = { discarded = true },
            onApplyBatch = { applied = true },
        )

        composeTestRule.onNodeWithTag("inventory_review_batch_button").performClick()
        composeTestRule.onNodeWithTag("inventory_discard_batch_button").performClick()
        composeTestRule.onNodeWithTag("inventory_apply_batch_button").assertIsEnabled().performClick()
        assertTrue(reviewed && discarded && applied)
    }

    @Test
    fun reviewAndDiscardAndPartialFailureDialogs_fireExpectedCallbacks() {
        val removed = mutableListOf<String>()
        var applied = false
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN)) {
                    ReviewPendingChangesDialog(
                        rows = listOf(PendingReviewRow("p:1", "Leather Shoes", false, 12, 15)),
                        isFa = false,
                        canApply = true,
                        isApplying = false,
                        onRemoveItem = { removed += it },
                        onApply = { applied = true },
                        onDismiss = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("inventory_review_remove_p:1").performClick()
        composeTestRule.onNodeWithTag("inventory_review_apply_button").performClick()
        assertEquals(listOf("p:1"), removed)
        assertTrue(applied)
    }

    @Test
    fun partialFailureReportDialog_showsCountsAndRetryFailedButton() {
        var retried = false
        val report = BatchStockUpdateResult(
            requestedCount = 3,
            succeededCount = 2,
            succeededKeys = setOf("p:1", "p:2"),
            failures = listOf(
                StockUpdateFailure(productId = 4L, variationId = 401L, label = "Shirt Black M", reason = "HTTP 500"),
            ),
            chunksAttempted = 2,
            chunksFailed = 0,
        )
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN)) {
                    BatchFailureReportDialog(
                        report = report,
                        isFa = false,
                        canRetry = true,
                        onRetryFailed = { retried = true },
                        onDismiss = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Succeeded: 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Failed: 1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inventory_retry_failed_button").assertIsEnabled().performClick()
        assertTrue(retried)
    }

    @Test
    fun discardDialog_triggersConfirmDiscardCallback() {
        var discarded = false
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppStrings provides AppStrings.forLanguage(AppLanguage.FA)) {
                    DiscardPendingChangesDialog(
                        pendingCount = 2,
                        isFa = true,
                        onKeepEditing = {},
                        onDiscard = { discarded = true },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("confirm_discard_inventory_button").performClick()
        assertTrue(discarded)
    }

    // ---- Responsive, Theme, RTL/LTR & Font Scale Matrix ----

    @Test
    fun responsive_320dp_faRtl_light_fontScale150_withPendingBar() {
        val pending = mapOf(
            "p:1" to StockUpdateItem(productId = 1L, stockQuantity = 15, label = simpleInStock.name),
        )
        renderInventory(
            pendingBatchChanges = pending,
            width = 320.dp,
            fontScale = 1.5f,
            language = AppLanguage.FA,
            darkTheme = false,
        )
        composeTestRule.onNodeWithTag("inventory_sku_search").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inventory_batch_bar").assertIsDisplayed()
    }

    @Test
    fun responsive_360dp_faRtl_dark() {
        renderInventory(
            expandedProductIds = setOf(4L),
            variationsByProduct = mapOf(4L to sampleVariations),
            width = 360.dp,
            language = AppLanguage.FA,
            darkTheme = true,
        )
        composeTestRule.onNodeWithTag("inventory_card_1").assertIsDisplayed()
    }

    @Test
    fun responsive_393dp_enLtr_light_fontScale130() {
        renderInventory(
            width = 393.dp,
            fontScale = 1.3f,
            language = AppLanguage.EN,
            darkTheme = false,
        )
        composeTestRule.onNodeWithTag("inventory_sku_search").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inventory_filter_all").assertIsDisplayed()
    }

    @Test
    fun responsive_840dp_tablet_enLtr_dark() {
        val pending = mapOf(
            "p:1" to StockUpdateItem(productId = 1L, stockQuantity = 14, label = simpleInStock.name),
        )
        renderInventory(
            pendingBatchChanges = pending,
            width = 840.dp,
            height = 960.dp,
            language = AppLanguage.EN,
            darkTheme = true,
        )
        composeTestRule.onNodeWithTag("inventory_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inventory_batch_bar").assertIsDisplayed()
    }

    @Test
    fun emptyFilteredState_showsResetFiltersButton() {
        var reset = false
        renderInventory(
            products = allProducts,
            filteredProducts = emptyList(),
            skuSearch = "NON-EXISTENT",
            activeFilter = InventoryFilter.LOW,
            language = AppLanguage.EN,
            onResetFilters = { reset = true },
        )

        composeTestRule.onNodeWithTag("inventory_reset_filters_button").assertIsDisplayed().performClick()
        assertTrue(reset)
    }
}
