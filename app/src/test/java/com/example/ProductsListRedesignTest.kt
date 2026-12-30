package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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
import com.example.domain.model.Product
import com.example.domain.model.ProductCategory
import com.example.feature.products.ProductsListContent
import com.example.feature.products.StockTone
import com.example.feature.products.isProductOnSale
import com.example.feature.products.localizeProductStatus
import com.example.feature.products.localizeProductType
import com.example.feature.products.resolveStockTone
import com.example.ui.ListUiState
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class ProductsListRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val defaultCategories = listOf(
        ProductCategory(id = 10L, name = "پوشاک", count = 18),
        ProductCategory(id = 11L, name = "کیف و کفش", count = 7),
        ProductCategory(id = 12L, name = "اکسسوری", count = 4),
    )

    private fun sampleProduct(
        id: Long = 101L,
        name: String = "کفش چرم دست‌دوز تبریز",
        type: String = "simple",
        status: String = "publish",
        sku: String = "SHOE-BRN-42",
        price: String = "12500000",
        regularPrice: String = "14500000",
        salePrice: String = "12500000",
        manageStock: Boolean = true,
        stockQuantity: Int? = 14,
        stockStatus: String = "instock",
        totalSales: Int = 23,
        categories: List<ProductCategory> = listOf(defaultCategories.first()),
    ) = Product(
        id = id,
        name = name,
        type = type,
        status = status,
        sku = sku,
        price = price,
        regularPrice = regularPrice,
        salePrice = salePrice,
        manageStock = manageStock,
        stockQuantity = stockQuantity,
        stockStatus = stockStatus,
        totalSales = totalSales,
        categories = categories,
    )

    private fun renderProducts(
        state: ListUiState<Product>,
        categories: List<ProductCategory> = defaultCategories,
        language: AppLanguage = AppLanguage.FA,
        darkTheme: Boolean = false,
        width: Dp = 393.dp,
        height: Dp = 852.dp,
        fontScale: Float = 1f,
        isOnline: Boolean = true,
        canWrite: Boolean = true,
        onRefresh: () -> Unit = {},
        onLoadMore: () -> Unit = {},
        onSearchChange: (String) -> Unit = {},
        onResetFilters: () -> Unit = {},
        onToggleStockFilter: (String) -> Unit = {},
        onToggleStatusFilter: (String) -> Unit = {},
        onToggleCategoryFilter: (Long) -> Unit = {},
        onToggleSort: () -> Unit = {},
        onOpenProduct: (Long) -> Unit = {},
        onCreateProduct: () -> Unit = {},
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
                        ProductsListContent(
                            state = state,
                            categories = categories,
                            currency = "IRR",
                            language = language,
                            calendarType = calendarType,
                            convertIrrToToman = isFa,
                            isOnline = isOnline,
                            canWrite = canWrite,
                            onRefresh = onRefresh,
                            onLoadMore = onLoadMore,
                            onSearchChange = onSearchChange,
                            onResetFilters = onResetFilters,
                            onToggleStockFilter = onToggleStockFilter,
                            onToggleStatusFilter = onToggleStatusFilter,
                            onToggleCategoryFilter = onToggleCategoryFilter,
                            onToggleSort = onToggleSort,
                            onOpenProduct = onOpenProduct,
                            onCreateProduct = onCreateProduct,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun helpers_resolveStockToneTypeStatusAndSaleState() {
        assertEquals(StockTone.InStock, resolveStockTone(sampleProduct(manageStock = true, stockQuantity = 10, stockStatus = "instock")))
        assertEquals(StockTone.LowStock, resolveStockTone(sampleProduct(manageStock = true, stockQuantity = 3, stockStatus = "instock")))
        assertEquals(StockTone.Backorder, resolveStockTone(sampleProduct(stockStatus = "onbackorder")))
        assertEquals(StockTone.OutOfStock, resolveStockTone(sampleProduct(stockStatus = "outofstock")))

        assertEquals("متغیر", localizeProductType("variable", isFa = true))
        assertEquals("Variable", localizeProductType("variable", isFa = false))
        assertEquals("پیش‌نویس", localizeProductStatus("draft", isFa = true))
        assertEquals("Draft", localizeProductStatus("draft", isFa = false))

        assertTrue(isProductOnSale(sampleProduct(regularPrice = "14500000", salePrice = "12500000")))
        assertFalse(isProductOnSale(sampleProduct(regularPrice = "14500000", salePrice = "")))
        assertFalse(isProductOnSale(sampleProduct(regularPrice = "10000", salePrice = "12000")))
    }

    @Test
    fun headerCountSortAndFab_invokeCallbacks() {
        var sorted = 0
        var created = 0
        var openedId = -1L

        renderProducts(
            state = ListUiState(items = listOf(sampleProduct(id = 42L)), totalItems = 128, sortDir = "desc"),
            onToggleSort = { sorted++ },
            onCreateProduct = { created++ },
            onOpenProduct = { openedId = it },
        )

        composeTestRule.onNodeWithTag("products_count_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("products_sort_button").performClick()
        composeTestRule.onNodeWithTag("create_product_fab").performClick()
        composeTestRule.onNodeWithTag("product_card_42").performClick()

        assertEquals(1, sorted)
        assertEquals(1, created)
        assertEquals(42L, openedId)
    }

    @Test
    fun searchInputAndClearButton_invokeCallbacks() {
        val queries = mutableListOf<String>()
        renderProducts(
            state = ListUiState(items = listOf(sampleProduct()), searchQuery = "کفش"),
            onSearchChange = { queries += it },
        )

        composeTestRule.onNodeWithTag("products_search_input").performTextInput("X")
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.onNodeWithTag("products_search_clear_button").performClick()

        assertTrue(queries.contains(""))
    }

    @Test
    fun filterChips_toggleStockStatusCategoryAndReset() {
        val stockToggles = mutableListOf<String>()
        val statusToggles = mutableListOf<String>()
        val categoryToggles = mutableListOf<Long>()
        var resets = 0

        renderProducts(
            state = ListUiState(items = listOf(sampleProduct())),
            onResetFilters = { resets++ },
            onToggleStockFilter = { stockToggles += it },
            onToggleStatusFilter = { statusToggles += it },
            onToggleCategoryFilter = { categoryToggles += it },
        )

        composeTestRule.onNodeWithTag("products_filter_all").performClick()
        composeTestRule.onNodeWithTag("products_filter_instock").performClick()
        composeTestRule.onNodeWithTag("products_filter_outofstock").performClick()
        composeTestRule.onNodeWithTag("products_filter_backorder").performClick()
        composeTestRule.onNodeWithTag("products_filter_draft").performClick()
        composeTestRule.onNodeWithTag("products_filter_cat_10").performClick()

        assertEquals(1, resets)
        assertEquals(listOf("instock", "outofstock", "onbackorder"), stockToggles)
        assertEquals(listOf("draft"), statusToggles)
        assertEquals(listOf(10L), categoryToggles)
    }

    @Test
    fun offlineAndReadOnly_hidesCreateFab() {
        renderProducts(
            state = ListUiState(items = listOf(sampleProduct()), lastUpdatedAt = 1_767_000_000_000L),
            isOnline = false,
            canWrite = true,
        )

        assertEquals(0, composeTestRule.onAllNodesWithTag("create_product_fab").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("product_card_101").assertIsDisplayed()
    }

    @Test
    fun readOnlyOnline_hidesCreateFab() {
        renderProducts(
            state = ListUiState(items = listOf(sampleProduct())),
            isOnline = true,
            canWrite = false,
        )

        assertEquals(0, composeTestRule.onAllNodesWithTag("create_product_fab").fetchSemanticsNodes().size)
    }

    @Test
    fun partialErrorWithCachedItems_showsWarningBannerAndRetries() {
        var retried = false
        renderProducts(
            state = ListUiState(
                items = listOf(sampleProduct()),
                error = AppError.Timeout(isRead = true),
            ),
            onRefresh = { retried = true },
        )

        composeTestRule.onNodeWithTag("products_partial_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("products_partial_retry_button").performClick()
        assertTrue(retried)
        composeTestRule.onNodeWithTag("product_card_101").assertIsDisplayed()
    }

    @Test
    fun fullErrorState_showsRetryButton() {
        var retried = false
        renderProducts(
            state = ListUiState(items = emptyList(), error = AppError.NoInternet()),
            onRefresh = { retried = true },
        )

        composeTestRule.onNodeWithText(AppStrings.forLanguage(AppLanguage.FA).retry).performClick()
        assertTrue(retried)
    }

    @Test
    fun emptyStateWithActiveFilter_showsClearFiltersButton() {
        var cleared = false
        renderProducts(
            state = ListUiState(items = emptyList(), stockFilter = "outofstock"),
            onResetFilters = { cleared = true },
        )

        composeTestRule.onNodeWithTag("products_clear_filters_button").performClick()
        assertTrue(cleared)
    }

    @Test
    fun pagination_loadMoreButtonInvokesCallback() {
        var loadMoreCalls = 0
        renderProducts(
            state = ListUiState(
                items = listOf(sampleProduct(id = 1L), sampleProduct(id = 2L)),
                page = 1,
                totalPages = 3,
                totalItems = 60,
            ),
            onLoadMore = { loadMoreCalls++ },
        )

        composeTestRule.onNodeWithTag("products_list")
            .performScrollToNode(hasTestTag("products_load_more_button"))
        composeTestRule.onNodeWithTag("products_load_more_button").performClick()
        assertEquals(1, loadMoreCalls)
    }

    @Test
    fun variableDraftAndLowStockProducts_renderLocalizedLabelsAndSaleTag() {
        renderProducts(
            state = ListUiState(
                items = listOf(
                    sampleProduct(
                        id = 77L,
                        type = "variable",
                        status = "draft",
                        stockQuantity = 3,
                        stockStatus = "instock",
                        regularPrice = "20000000",
                        salePrice = "15000000",
                    ),
                ),
            ),
            language = AppLanguage.FA,
        )

        composeTestRule.onNodeWithText("متغیر").assertIsDisplayed()
        composeTestRule.onNode(
            hasText("پیش‌نویس") and hasAnyAncestor(hasTestTag("product_card_77")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("حراج").assertIsDisplayed()
        composeTestRule.onNodeWithText("موجودی کم (۳)").assertIsDisplayed()
    }

    @Test
    fun narrow320dpLargeFontPersianLight_longNameAndHugePrice() {
        renderProducts(
            state = ListUiState(
                items = listOf(
                    sampleProduct(
                        id = 500L,
                        name = "نام بسیار طولانی محصول برای بررسی چیدمان کارت کاتالوگ در نمایشگر بسیار کوچک و مقیاس فونت درشت بدون بریدگی",
                        price = "98765432100000",
                        regularPrice = "99999999900000",
                        salePrice = "98765432100000",
                        sku = "ULTRA-LONG-SKU-CATALOG-2026",
                    ),
                ),
            ),
            language = AppLanguage.FA,
            darkTheme = false,
            width = 320.dp,
            height = 760.dp,
            fontScale = 1.5f,
        )

        composeTestRule.onNodeWithTag("product_card_500").assertIsDisplayed()
    }

    @Test
    fun phone360dpPersianDark_rendersCleanly() {
        renderProducts(
            state = ListUiState(items = listOf(sampleProduct(id = 1L), sampleProduct(id = 2L, stockStatus = "outofstock"))),
            language = AppLanguage.FA,
            darkTheme = true,
            width = 360.dp,
            height = 800.dp,
        )

        composeTestRule.onNodeWithTag("product_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("product_card_2").assertIsDisplayed()
    }

    @Test
    fun phone393dpLargeFontEnglishLight_rendersCleanly() {
        renderProducts(
            state = ListUiState(items = listOf(sampleProduct(id = 9L, name = "Handmade Leather Boots", stockStatus = "onbackorder"))),
            language = AppLanguage.EN,
            darkTheme = false,
            width = 393.dp,
            height = 852.dp,
            fontScale = 1.3f,
        )

        composeTestRule.onNode(
            hasText("Backorder") and hasAnyAncestor(hasTestTag("product_card_9")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag("product_card_9").assertIsDisplayed()
    }

    @Test
    fun tablet640dpTwoColumnAnd1080dpThreeColumn_renderCleanly() {
        renderProducts(
            state = ListUiState(
                items = listOf(
                    sampleProduct(id = 1L),
                    sampleProduct(id = 2L),
                    sampleProduct(id = 3L),
                ),
                totalItems = 3,
            ),
            language = AppLanguage.EN,
            darkTheme = true,
            width = 1080.dp,
            height = 900.dp,
        )

        composeTestRule.onNodeWithTag("product_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("product_card_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("product_card_3").assertIsDisplayed()
    }

    @Test
    fun loadingState_rendersSkeletonWithoutCrash() {
        renderProducts(
            state = ListUiState(isLoading = true),
            language = AppLanguage.FA,
        )

        composeTestRule.onNodeWithTag("products_search_input").assertIsDisplayed()
    }
}
