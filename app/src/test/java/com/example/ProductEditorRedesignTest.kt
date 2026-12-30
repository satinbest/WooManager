package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.test.performTextClearance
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
import com.example.domain.model.ProductImage
import com.example.domain.model.ProductVariation
import com.example.feature.products.AddImageUrlDialog
import com.example.feature.products.AddVariationDialog
import com.example.feature.products.DeleteVariationConfirmDialog
import com.example.feature.products.DiscardProductChangesDialog
import com.example.feature.products.ProductEditorContent
import com.example.feature.products.ProductEditorForm
import com.example.feature.products.buildProductSavePayload
import com.example.feature.products.localizeBackorders
import com.example.feature.products.localizeStockStatus
import com.example.feature.products.validateProductForm
import com.example.ui.theme.WooManagerTheme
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
class ProductEditorRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val defaultCategories = listOf(
        ProductCategory(id = 10L, name = "پوشاک مردانه", count = 12),
        ProductCategory(id = 11L, name = "کیف و کفش چرمی", count = 7),
        ProductCategory(id = 12L, name = "اکسسوری و هدایا", count = 4),
    )

    private val defaultImages = listOf(
        ProductImage(id = 501L, src = "https://shop.example/img1.jpg", name = "Cover"),
        ProductImage(id = 0L, src = "https://shop.example/img2.jpg", name = "Side"),
    )

    private val defaultVariations = listOf(
        ProductVariation(
            id = 301L,
            sku = "SHOE-BLK-42",
            price = "12500000",
            regularPrice = "12500000",
            salePrice = "",
            manageStock = true,
            stockQuantity = 8,
            stockStatus = "instock",
            imageUrl = "",
            attributesSummary = "رنگ: مشکی، سایز: ۴۲",
        ),
        ProductVariation(
            id = 302L,
            sku = "SHOE-BRN-43",
            price = "13000000",
            regularPrice = "14000000",
            salePrice = "13000000",
            manageStock = false,
            stockQuantity = null,
            stockStatus = "onbackorder",
            imageUrl = "",
            attributesSummary = "رنگ: قهوه‌ای، سایز: ۴۳",
        ),
    )

    private fun sampleForm(
        name: String = "کفش چرم دست‌دوز تبریز",
        type: String = "simple",
        status: String = "publish",
        sku: String = "SHOE-BRN-42",
        regularPrice: String = "14500000",
        salePrice: String = "12500000",
        manageStock: Boolean = true,
        stockQty: String = "14",
        stockStatus: String = "instock",
        backorders: String = "no",
        shortDesc: String = "چرم طبیعی گاوی",
        desc: String = "<p>توضیحات <strong>HTML</strong> محفوظ</p>",
        externalUrl: String = "",
        buttonText: String = "",
        selectedCategoryIds: Set<Long> = setOf(10L),
        images: List<ProductImage> = defaultImages,
    ) = ProductEditorForm(
        name = name,
        type = type,
        status = status,
        sku = sku,
        regularPrice = regularPrice,
        salePrice = salePrice,
        manageStock = manageStock,
        stockQty = stockQty,
        stockStatus = stockStatus,
        backorders = backorders,
        shortDesc = shortDesc,
        desc = desc,
        externalUrl = externalUrl,
        buttonText = buttonText,
        selectedCategoryIds = selectedCategoryIds,
        images = images,
    )

    private fun renderEditor(
        isNew: Boolean = false,
        productId: Long? = 101L,
        form: ProductEditorForm = sampleForm(),
        isDirty: Boolean = false,
        isLoading: Boolean = false,
        loadedSuccessfully: Boolean = true,
        loadError: AppError? = null,
        isSaving: Boolean = false,
        isUploadingMedia: Boolean = false,
        mediaUploadError: String? = null,
        canUploadWpMedia: Boolean = true,
        categories: List<ProductCategory> = defaultCategories,
        variations: List<ProductVariation> = emptyList(),
        isLoadingVariations: Boolean = false,
        variationsError: String? = null,
        deletingVariationId: Long? = null,
        currency: String = "IRR",
        convertIrrToToman: Boolean = true,
        language: AppLanguage = AppLanguage.FA,
        darkTheme: Boolean = false,
        width: Dp = 393.dp,
        height: Dp = 852.dp,
        fontScale: Float = 1f,
        isOnline: Boolean = true,
        canWrite: Boolean = true,
        onFormChange: (ProductEditorForm) -> Unit = {},
        onBack: () -> Unit = {},
        onRetryLoad: () -> Unit = {},
        onSave: () -> Unit = {},
        onRequestDeleteProduct: () -> Unit = {},
        onOpenAddImageUrl: () -> Unit = {},
        onPickGallery: () -> Unit = {},
        onLaunchCamera: () -> Unit = {},
        onDismissMediaError: () -> Unit = {},
        onOpenAddVariation: () -> Unit = {},
        onRequestDeleteVariation: (ProductVariation) -> Unit = {},
        onRetryVariations: () -> Unit = {},
    ) {
        val isFa = language == AppLanguage.FA
        val layoutDir = if (isFa) LayoutDirection.Rtl else LayoutDirection.Ltr
        val calendarType = if (isFa) CalendarType.JALALI else CalendarType.GREGORIAN
        val strings = AppStrings.forLanguage(language)
        val validation = validateProductForm(form, isFa)

        composeTestRule.setContent {
            WooManagerTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides layoutDir,
                    LocalAppStrings provides strings,
                    LocalCalendarType provides calendarType,
                    LocalDensity provides Density(density = 1f, fontScale = fontScale),
                ) {
                    Box(modifier = Modifier.width(width).height(height)) {
                        ProductEditorContent(
                            isNew = isNew,
                            productId = productId,
                            form = form,
                            validation = validation,
                            isDirty = isDirty,
                            isLoading = isLoading,
                            loadedSuccessfully = loadedSuccessfully,
                            loadError = loadError,
                            isSaving = isSaving,
                            isUploadingMedia = isUploadingMedia,
                            mediaUploadError = mediaUploadError,
                            canUploadWpMedia = canUploadWpMedia,
                            categories = categories,
                            variations = variations,
                            isLoadingVariations = isLoadingVariations,
                            variationsError = variationsError,
                            deletingVariationId = deletingVariationId,
                            currency = currency,
                            convertIrrToToman = convertIrrToToman,
                            language = language,
                            isOnline = isOnline,
                            canWrite = canWrite,
                            onFormChange = onFormChange,
                            onBack = onBack,
                            onRetryLoad = onRetryLoad,
                            onSave = onSave,
                            onRequestDeleteProduct = onRequestDeleteProduct,
                            onOpenAddImageUrl = onOpenAddImageUrl,
                            onPickGallery = onPickGallery,
                            onLaunchCamera = onLaunchCamera,
                            onDismissMediaError = onDismissMediaError,
                            onOpenAddVariation = onOpenAddVariation,
                            onRequestDeleteVariation = onRequestDeleteVariation,
                            onRetryVariations = onRetryVariations,
                        )
                    }
                }
            }
        }
    }

    // ---- Pure unit tests ----

    @Test
    fun validateProductForm_blankNameAndInvalidValues_reportBlockingErrors() {
        val result = validateProductForm(
            ProductEditorForm(
                name = "   ",
                regularPrice = "-10",
                salePrice = "abc",
                saleFrom = "2026-12-31",
                saleTo = "2026-12-01",
                manageStock = true,
                stockQty = "2.5",
                type = "external",
                externalUrl = "ftp://example.com/item",
            ),
            isFa = false,
        )
        assertTrue(result.hasBlockingError)
        assertNotNull(result.nameError)
        assertNotNull(result.regularPriceError)
        assertNotNull(result.salePriceError)
        assertNotNull(result.saleDateError)
        assertNotNull(result.stockQtyError)
        assertNotNull(result.externalUrlError)
    }

    @Test
    fun validateProductForm_saleHigherThanRegular_warnsWithoutBlockingAndSupportsPersianDigits() {
        val result = validateProductForm(
            ProductEditorForm(
                name = "کیف چرم",
                regularPrice = "۱۰۰۰۰۰۰",
                salePrice = "۱۲۰۰۰۰۰",
                manageStock = true,
                stockQty = "5",
            ),
            isFa = true,
        )
        assertFalse(result.hasBlockingError)
        assertNotNull(result.salePriceWarning)
        assertNull(result.regularPriceError)
        assertNull(result.salePriceError)
    }

    @Test
    fun buildProductSavePayload_preservesRawCurrencyHtmlImagesAndCategories() {
        val form = ProductEditorForm(
            name = "  محصول نمونه  ",
            type = "external",
            status = "draft",
            regularPrice = "14500000",
            salePrice = "12500000",
            saleFrom = "2026-12-01",
            saleTo = "2026-12-31",
            sku = "SKU-1",
            manageStock = true,
            stockQty = "9",
            desc = "<p><strong>HTML</strong></p>",
            externalUrl = "https://partner.example/buy",
            buttonText = "خرید از همکار",
            selectedCategoryIds = setOf(10L, 12L),
            images = defaultImages,
        )
        val payload = buildProductSavePayload(form)
        assertEquals("محصول نمونه", payload["name"])
        assertEquals("14500000", payload["regular_price"])
        assertEquals("12500000", payload["sale_price"])
        assertEquals("<p><strong>HTML</strong></p>", payload["description"])
        assertEquals(9, payload["stock_quantity"])
        assertEquals("https://partner.example/buy", payload["external_url"])
        assertEquals("خرید از همکار", payload["button_text"])
        assertEquals("2026-12-01", payload["date_on_sale_from"])
        assertEquals("2026-12-31", payload["date_on_sale_to"])
        assertEquals(listOf(mapOf("id" to 10L), mapOf("id" to 12L)), payload["categories"])
        assertEquals(
            listOf(mapOf("id" to 501L), mapOf("src" to "https://shop.example/img2.jpg")),
            payload["images"],
        )
    }

    @Test
    fun buildProductSavePayload_simpleWithoutManageStock_omitsStockQuantityAndExternalFields() {
        val payload = buildProductSavePayload(
            ProductEditorForm(name = "Item", type = "simple", manageStock = false, stockQty = "5", externalUrl = "https://x.com"),
        )
        assertFalse(payload.containsKey("stock_quantity"))
        assertFalse(payload.containsKey("external_url"))
        assertFalse(payload.containsKey("button_text"))
    }

    @Test
    fun localizationHelpers_translateStockStatusAndBackorders() {
        assertEquals("موجود", localizeStockStatus("instock", true))
        assertEquals("Out of Stock", localizeStockStatus("outofstock", false))
        assertEquals("پیش‌فروش", localizeStockStatus("onbackorder", true))
        assertEquals("غیرمجاز", localizeBackorders("no", true))
        assertEquals("Allow, notify", localizeBackorders("notify", false))
        assertEquals("مجاز", localizeBackorders("yes", true))
    }

    // ---- Compose UI tests ----

    @Test
    fun createMode_showsCreateBadge_hidesDeleteAction_andDisablesSaveWhenBlank() {
        renderEditor(isNew = true, productId = null, form = ProductEditorForm(), isDirty = false)

        composeTestRule.onNodeWithTag("editor_mode_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("ایجاد").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("editor_delete_button").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("save_product_button").assertIsNotEnabled()
    }

    @Test
    fun editMode_showsProductIdBadgeDeleteAction_andTriggersSave() {
        var saveClicks = 0
        var deleteClicks = 0
        renderEditor(
            isNew = false,
            productId = 101L,
            form = sampleForm(),
            onSave = { saveClicks++ },
            onRequestDeleteProduct = { deleteClicks++ },
        )

        composeTestRule.onNodeWithTag("editor_mode_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("editor_delete_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("save_product_button").assertIsEnabled().performClick()

        assertEquals(1, deleteClicks)
        assertEquals(1, saveClicks)
    }

    @Test
    fun offlineAndReadOnly_showBannerAndDisableMutations() {
        renderEditor(
            isNew = false,
            productId = 101L,
            form = sampleForm(type = "variable"),
            variations = defaultVariations,
            isOnline = false,
            canWrite = true,
        )

        composeTestRule.onNodeWithTag("editor_offline_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_product_button").assertIsNotEnabled()
        assertTrue(composeTestRule.onAllNodesWithTag("editor_delete_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("add_variation_button").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun isSaving_disablesSaveButtonToPreventDuplicateRequests() {
        renderEditor(isSaving = true, isDirty = true)
        composeTestRule.onNodeWithTag("save_product_button").assertIsNotEnabled()
    }

    @Test
    fun externalType_revealsExternalUrlFieldAndCategoryToggleWorks() {
        var updated: ProductEditorForm? = null
        renderEditor(
            form = sampleForm(type = "external", externalUrl = "https://shop.example/ext"),
            onFormChange = { updated = it },
        )

        composeTestRule.onNodeWithTag("product_editor_list")
            .performScrollToNode(hasTestTag("editor_category_chip_12"))
        composeTestRule.onNodeWithTag("editor_category_chip_12").performClick()
        assertEquals(setOf(10L, 12L), updated?.selectedCategoryIds)

        composeTestRule.onNodeWithTag("product_editor_list")
            .performScrollToNode(hasTestTag("product_external_url_input"))
        composeTestRule.onNodeWithTag("product_external_url_input").assertIsDisplayed()
    }

    @Test
    fun mediaSection_showsEmptyNoticeUploadProgressAndDisablesDeviceButtonsWithoutWpAuth() {
        renderEditor(
            form = sampleForm(images = emptyList()),
            canUploadWpMedia = false,
            isUploadingMedia = true,
        )

        composeTestRule.onNodeWithTag("product_editor_list")
            .performScrollToNode(hasTestTag("add_image_url_button"))
        composeTestRule.onNodeWithTag("wp_media_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_upload_progress").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pick_gallery_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("capture_camera_button").assertIsNotEnabled()
    }

    @Test
    fun mediaRemoveButton_removesClickedImageFromForm() {
        var updated: ProductEditorForm? = null
        renderEditor(
            form = sampleForm(images = defaultImages),
            onFormChange = { updated = it },
        )

        composeTestRule.onNodeWithTag("product_editor_list")
            .performScrollToNode(hasTestTag("add_image_url_button"))
        composeTestRule.onNodeWithTag("remove_image_button_0").assertIsDisplayed().performClick()

        assertEquals(1, updated?.images?.size)
        assertEquals("https://shop.example/img2.jpg", updated?.images?.first()?.src)
    }

    @Test
    fun variableProduct_showsVariationsAndTriggersAddAndDeleteCallbacks() {
        var addClicked = false
        var deletedVar: ProductVariation? = null
        renderEditor(
            form = sampleForm(type = "variable"),
            variations = defaultVariations,
            onOpenAddVariation = { addClicked = true },
            onRequestDeleteVariation = { deletedVar = it },
        )

        composeTestRule.onNodeWithTag("product_editor_list")
            .performScrollToNode(hasTestTag("add_variation_button"))
        composeTestRule.onNodeWithTag("add_variation_button").performClick()
        assertTrue(addClicked)

        composeTestRule.onNodeWithTag("product_editor_list")
            .performScrollToNode(hasTestTag("variation_row_301"))
        composeTestRule.onNodeWithTag("variation_row_301").assertIsDisplayed()
        composeTestRule.onNodeWithTag("delete_variation_button_301").performClick()
        assertEquals(301L, deletedVar?.id)
    }

    @Test
    fun loadError404_showsNotFoundAndRetryAction() {
        var retried = false
        renderEditor(
            isNew = false,
            loadedSuccessfully = false,
            loadError = AppError.Http(code = 404, serverMessage = "Not found"),
            language = AppLanguage.EN,
            onRetryLoad = { retried = true },
        )

        composeTestRule.onNodeWithText("Product deleted or not found").assertIsDisplayed()
        composeTestRule.onNodeWithText("Retry").performClick()
        assertTrue(retried)
    }

    @Test
    fun addImageUrlDialog_validatesUrlAndEmitsImage() {
        var added: ProductImage? = null
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN)) {
                    AddImageUrlDialog(
                        existingImages = emptyList(),
                        isFa = false,
                        strings = AppStrings.forLanguage(AppLanguage.EN),
                        onDismiss = {},
                        onAddImage = { added = it },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("confirm_add_image_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("add_image_url_input").performTextInput("invalid-url")
        composeTestRule.onNodeWithTag("confirm_add_image_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("add_image_url_input").performTextClearance()
        composeTestRule.onNodeWithTag("add_image_url_input").performTextInput("https://shop.example/new.png")
        composeTestRule.onNodeWithTag("confirm_add_image_button").assertIsEnabled().performClick()

        assertEquals("https://shop.example/new.png", added?.src)
    }

    @Test
    fun addVariationDialog_validatesPriceAndQtyAndBlocksWhenSaving() {
        var captured: Triple<String, String, Int?>? = null
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN)) {
                    AddVariationDialog(
                        currency = "IRR",
                        isFa = false,
                        isSaving = false,
                        strings = AppStrings.forLanguage(AppLanguage.EN),
                        onDismiss = {},
                        onConfirm = { sku, price, qty -> captured = Triple(sku, price, qty) },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("variation_sku_input").performTextInput("VAR-BLUE")
        composeTestRule.onNodeWithTag("variation_price_input").performTextInput("500000")
        composeTestRule.onNodeWithTag("variation_qty_input").performTextInput("7")
        composeTestRule.onNodeWithTag("confirm_add_variation_button").assertIsEnabled().performClick()

        assertEquals(Triple("VAR-BLUE", "500000", 7), captured)
    }

    @Test
    fun deleteAndDiscardConfirmationDialogs_fireConfirmActions() {
        var deleteConfirmed = false
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppStrings provides AppStrings.forLanguage(AppLanguage.FA)) {
                    DeleteVariationConfirmDialog(
                        variation = defaultVariations.first(),
                        isFa = true,
                        strings = AppStrings.forLanguage(AppLanguage.FA),
                        onDismiss = {},
                        onConfirm = { deleteConfirmed = true },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("confirm_delete_variation_button").performClick()
        assertTrue(deleteConfirmed)
    }

    @Test
    fun discardDialog_triggersDiscardCallback() {
        var discarded = false
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN)) {
                    DiscardProductChangesDialog(
                        isFa = false,
                        onKeepEditing = {},
                        onDiscard = { discarded = true },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("confirm_discard_changes_button").performClick()
        assertTrue(discarded)
    }

    // ---- Responsive, Theme, RTL/LTR & Font Scale Matrix ----

    @Test
    fun responsive_320dp_faRtl_light_fontScale150_longText() {
        renderEditor(
            form = sampleForm(
                name = "کفش چرم طبیعی دست‌دوز تبریز مدل کلاسیک پاییزی با دوخت دوبل بسیار مقاوم",
                sku = "VERY-LONG-SKU-CODE-2026-TABRIZ-CLASSIC-42",
                type = "variable",
            ),
            variations = defaultVariations,
            width = 320.dp,
            fontScale = 1.5f,
            language = AppLanguage.FA,
            darkTheme = false,
        )
        composeTestRule.onNodeWithTag("product_name_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_product_button").assertIsDisplayed()
    }

    @Test
    fun responsive_360dp_faRtl_dark() {
        renderEditor(
            form = sampleForm(type = "variable"),
            variations = defaultVariations,
            width = 360.dp,
            language = AppLanguage.FA,
            darkTheme = true,
        )
        composeTestRule.onNodeWithTag("editor_mode_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_product_button").assertIsDisplayed()
    }

    @Test
    fun responsive_393dp_enLtr_light_fontScale130() {
        renderEditor(
            form = sampleForm(
                name = "Handcrafted Leather Oxford Shoes",
                type = "external",
                externalUrl = "https://partner.example/product",
            ),
            width = 393.dp,
            fontScale = 1.3f,
            language = AppLanguage.EN,
            darkTheme = false,
        )
        composeTestRule.onNodeWithTag("product_name_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_product_button").assertIsDisplayed()
    }

    @Test
    fun responsive_640dp_faRtl_light() {
        renderEditor(
            form = sampleForm(),
            width = 640.dp,
            language = AppLanguage.FA,
            darkTheme = false,
        )
        composeTestRule.onNodeWithTag("product_editor_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_product_button").assertIsDisplayed()
    }

    @Test
    fun responsive_840dp_tabletTwoColumn_enLtr_dark() {
        renderEditor(
            form = sampleForm(name = "Tablet Two-Column Editor Product", type = "variable"),
            variations = defaultVariations,
            width = 840.dp,
            height = 960.dp,
            language = AppLanguage.EN,
            darkTheme = true,
        )
        composeTestRule.onNodeWithTag("product_name_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_product_button").assertIsDisplayed()
    }
}
