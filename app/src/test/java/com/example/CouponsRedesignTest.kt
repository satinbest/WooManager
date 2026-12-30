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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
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
import com.example.domain.model.ApiPermission
import com.example.domain.model.Coupon
import com.example.domain.model.StoreConnection
import com.example.feature.coupons.CouponEditorDialog
import com.example.feature.coupons.CouponExpiryState
import com.example.feature.coupons.CouponFormState
import com.example.feature.coupons.CouponSubmissionGate
import com.example.feature.coupons.CouponsDirectoryContent
import com.example.feature.coupons.CouponsStateMath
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
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class CouponsRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val fixedToday = LocalDate.of(2026, 12, 30)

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

    private val readOnlyStore = storeA.copy(
        id = "store-ro",
        permission = ApiPermission.READ_ONLY,
    )

    private val percentCoupon = Coupon(
        id = 1L,
        code = "SUMMER20",
        amount = "20",
        discountType = "percent",
        description = "تخفیف تابستانی ویژه مشتریان وفادار",
        dateExpires = "2027-01-03T23:59:59",
        usageCount = 4,
        usageLimit = 10,
        usageLimitPerUser = 1,
        minimumAmount = "500000",
        maximumAmount = "2000000",
        productIds = emptyList(),
        categoryIds = emptyList(),
        freeShipping = false,
        individualUse = false,
    )

    private val fixedCartCoupon = Coupon(
        id = 2L,
        code = "CART100K",
        amount = "100000",
        discountType = "fixed_cart",
        description = "کسر مستقیم از سبد خرید",
        dateExpires = "2026-12-01T00:00:00",
        usageCount = 10,
        usageLimit = 10,
        usageLimitPerUser = null,
        minimumAmount = "",
        maximumAmount = "",
        productIds = emptyList(),
        categoryIds = emptyList(),
        freeShipping = false,
        individualUse = false,
    )

    private val fixedProductCoupon = Coupon(
        id = 3L,
        code = "PROD50K",
        amount = "50000",
        discountType = "fixed_product",
        description = "تخفیف روی هر محصول واجد شرایط",
        dateExpires = null,
        usageCount = 2,
        usageLimit = null,
        usageLimitPerUser = 3,
        minimumAmount = "250000",
        maximumAmount = "",
        productIds = emptyList(),
        categoryIds = emptyList(),
        freeShipping = false,
        individualUse = false,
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

    // ---- Pure unit tests ----

    @Test
    fun validateForm_rejectsMissingCodeAndInvalidNumericAndDateFields() {
        val blankErrors = CouponsStateMath.validateForm(CouponFormState())
        assertTrue(blankErrors.hasErrors)
        assertNotNull(blankErrors.codeErrorEn)
        assertNotNull(blankErrors.amountErrorEn)

        val badDetails = CouponsStateMath.validateForm(
            CouponFormState(
                code = "BAD",
                discountType = "percent",
                amount = "150",
                dateExpires = "2026-99-99",
                usageLimit = "-1",
                usageLimitPerUser = "abc",
                minimumAmount = "-10",
                maximumAmount = "xyz",
            ),
        )
        assertNotNull(badDetails.amountErrorEn)
        assertNotNull(badDetails.expiryErrorEn)
        assertNotNull(badDetails.usageLimitErrorEn)
        assertNotNull(badDetails.perUserLimitErrorEn)
        assertNotNull(badDetails.minAmountErrorEn)
        assertNotNull(badDetails.maxAmountErrorEn)

        val badSlashDate = CouponsStateMath.validateForm(
            CouponFormState(
                code = "SLASH",
                discountType = "fixed_cart",
                amount = "10000",
                dateExpires = "2026/01/01",
            ),
        )
        assertNotNull(badSlashDate.expiryErrorEn)

        val negativeAmount = CouponsStateMath.validateForm(
            CouponFormState(code = "NEG", discountType = "fixed_cart", amount = "-5"),
        )
        assertNotNull(negativeAmount.amountErrorEn)

        val malformedAmount = CouponsStateMath.validateForm(
            CouponFormState(code = "NAN", discountType = "fixed_cart", amount = "12.3.4"),
        )
        assertNotNull(malformedAmount.amountErrorEn)

        val minGtMax = CouponsStateMath.validateForm(
            CouponFormState(
                code = "RANGE",
                discountType = "fixed_cart",
                amount = "1000",
                minimumAmount = "5000",
                maximumAmount = "3000",
            ),
        )
        assertNotNull(minGtMax.maxAmountErrorEn)
    }

    @Test
    fun validateForm_acceptsValidPersianDigitsAndBoundaryPercent() {
        val validPercent = CouponsStateMath.validateForm(
            CouponFormState(
                code = "NOWRUZ",
                discountType = "percent",
                amount = "۱۰۰",
                dateExpires = "۲۰۲۷-۰۳-۲۱",
                usageLimit = "۵۰",
                usageLimitPerUser = "۲",
                minimumAmount = "۱۰۰۰۰۰",
                maximumAmount = "۵۰۰۰۰۰",
            ),
        )
        assertFalse(validPercent.hasErrors)

        val validMaxZero = CouponsStateMath.validateForm(
            CouponFormState(
                code = "NOMAX",
                discountType = "fixed_cart",
                amount = "25000",
                minimumAmount = "100000",
                maximumAmount = "0",
            ),
        )
        assertFalse(validMaxZero.hasErrors)
    }

    @Test
    fun buildCouponPayload_preservesRawCurrencyAndHandlesOptionalClearingCorrectly() {
        val createPayload = CouponsStateMath.buildCouponPayload(
            form = CouponFormState(
                code = "  WELCOME  ",
                discountType = "fixed_cart",
                amount = "۱۰۰۰۰۰",
                description = "  توضیح  ",
            ),
            initial = null,
        )
        assertEquals("WELCOME", createPayload["code"])
        assertEquals("fixed_cart", createPayload["discount_type"])
        // Raw store currency string preserved — NO IRR↔Toman conversion
        assertEquals("100000", createPayload["amount"])
        assertEquals("توضیح", createPayload["description"])
        assertFalse(createPayload.containsKey("date_expires"))
        assertFalse(createPayload.containsKey("usage_limit"))
        assertFalse(createPayload.containsKey("usage_limit_per_user"))
        assertFalse(createPayload.containsKey("minimum_amount"))
        assertFalse(createPayload.containsKey("maximum_amount"))

        val clearPayload = CouponsStateMath.buildCouponPayload(
            form = CouponFormState(
                code = percentCoupon.code,
                discountType = percentCoupon.discountType,
                amount = percentCoupon.amount,
                description = "",
                dateExpires = "",
                usageLimit = "",
                usageLimitPerUser = "",
                minimumAmount = "",
                maximumAmount = "",
            ),
            initial = percentCoupon,
        )
        assertEquals("", clearPayload["date_expires"])
        assertEquals(0, clearPayload["usage_limit"])
        assertEquals(0, clearPayload["usage_limit_per_user"])
        assertEquals("", clearPayload["minimum_amount"])
        assertEquals("", clearPayload["maximum_amount"])
    }

    @Test
    fun classifyExpiry_andUsageProgress_andMutationAllowed() {
        assertEquals(CouponExpiryState.NONE to null, CouponsStateMath.classifyExpiry(null, fixedToday))
        assertEquals(CouponExpiryState.NONE to null, CouponsStateMath.classifyExpiry("  ", fixedToday))
        assertEquals(
            CouponExpiryState.EXPIRED to "2026-12-29",
            CouponsStateMath.classifyExpiry("2026-12-29T23:59:59", fixedToday),
        )
        assertEquals(
            CouponExpiryState.EXPIRING_SOON to "2027-01-03",
            CouponsStateMath.classifyExpiry("2027-01-03T10:00:00", fixedToday),
        )
        assertEquals(
            CouponExpiryState.ACTIVE to "2027-02-01",
            CouponsStateMath.classifyExpiry("2027-02-01", fixedToday),
        )
        assertEquals(
            CouponExpiryState.UNKNOWN to "bad-date",
            CouponsStateMath.classifyExpiry("bad-date", fixedToday),
        )

        assertNull(CouponsStateMath.usageProgress(5, null))
        assertNull(CouponsStateMath.usageProgress(5, 0))
        assertEquals(0.4f, CouponsStateMath.usageProgress(4, 10)!!, 0.001f)
        assertEquals(1f, CouponsStateMath.usageProgress(20, 10)!!, 0.001f)

        assertTrue(CouponsStateMath.isMutationAllowed("store-a", "store-a", isOnline = true, canWrite = true))
        assertFalse(CouponsStateMath.isMutationAllowed("store-a", "store-a", isOnline = false, canWrite = true))
        assertFalse(CouponsStateMath.isMutationAllowed("store-a", "store-a", isOnline = true, canWrite = false))
        assertFalse(CouponsStateMath.isMutationAllowed("store-a", "store-b", isOnline = true, canWrite = true))
        assertFalse(CouponsStateMath.isMutationAllowed(null, "store-a", isOnline = true, canWrite = true))
    }

    @Test
    fun submissionGate_blocksConcurrentDoubleTapAndReleasesOnCancellation() = runTest {
        val gate = CouponSubmissionGate()
        val deferred = CompletableDeferred<String>()
        var executions = 0
        val first = launch {
            val result = gate.runExclusive {
                executions++
                deferred.await()
            }
            assertEquals("ok", result)
        }
        advanceUntilIdle()
        assertTrue(gate.isBusy)

        val secondResult = gate.runExclusive {
            executions++
            "duplicate"
        }
        assertNull(secondResult)
        assertEquals(1, executions)

        deferred.complete("ok")
        advanceUntilIdle()
        first.join()
        assertFalse(gate.isBusy)

        var cancelledCaught = false
        try {
            gate.runExclusive<Unit> { throw CancellationException("cancelled") }
        } catch (_: CancellationException) {
            cancelledCaught = true
        }
        assertTrue(cancelledCaught)
        assertFalse(gate.isBusy)
        assertTrue(gate.tryAcquire())
        gate.release()
    }

    // ---- Robolectric Compose tests ----

    @Test
    fun directory_rendersAllThreeDiscountTypesRawCurrencyAndScopeNotice() {
        var edited: Coupon? = null
        var deleted: Coupon? = null
        renderThemed(language = AppLanguage.EN, widthDp = 412.dp, heightDp = 1200.dp) {
            CouponsDirectoryContent(
                settings = UserSettings(language = AppLanguage.EN),
                store = storeA,
                state = ListUiState(
                    items = listOf(percentCoupon, fixedCartCoupon, fixedProductCoupon),
                    totalItems = 12,
                ),
                isOnline = true,
                isMutating = false,
                today = fixedToday,
                onBack = {},
                onRefresh = {},
                onCreateCoupon = {},
                onEditCoupon = { edited = it },
                onDeleteCoupon = { deleted = it },
            )
        }

        composeTestRule.onNodeWithTag("coupons_total_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("coupons_scope_notice").assertIsDisplayed()
        composeTestRule.onNodeWithText("20% off").assertIsDisplayed()
        composeTestRule.onNodeWithText("100000 IRR · cart").assertIsDisplayed()
        composeTestRule.onNodeWithText("50000 IRR · product").assertIsDisplayed()
        composeTestRule.onNodeWithText("Expiring (2027-01-03)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Expired (2026-12-01)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("coupon_edit_button_1").performClick()
        assertEquals(percentCoupon.id, edited?.id)
        composeTestRule.onNodeWithTag("coupon_delete_button_2").performClick()
        assertEquals(fixedCartCoupon.id, deleted?.id)
    }

    @Test
    fun directory_loadingErrorAndEmptyStatesWork() {
        var retryCount = 0
        var createCount = 0
        var mode by mutableStateOf("loading")

        renderThemed(language = AppLanguage.EN) {
            val state: ListUiState<Coupon> = when (mode) {
                "loading" -> ListUiState(isLoading = true)
                "error" -> ListUiState(error = AppError.Timeout(isRead = true))
                else -> ListUiState(items = emptyList())
            }
            CouponsDirectoryContent(
                settings = UserSettings(language = AppLanguage.EN),
                store = storeA,
                state = state,
                isOnline = true,
                isMutating = false,
                today = fixedToday,
                onBack = {},
                onRefresh = { retryCount++ },
                onCreateCoupon = { createCount++ },
                onEditCoupon = {},
                onDeleteCoupon = {},
            )
        }

        composeTestRule.onNodeWithTag("coupons_list").assertDoesNotExist()
        mode = "error"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Retry").performClick()
        assertEquals(1, retryCount)

        mode = "empty"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Create Coupon").performClick()
        assertEquals(1, createCount)
    }

    @Test
    fun directory_readOnlyHidesMutations() {
        renderThemed(language = AppLanguage.EN) {
            CouponsDirectoryContent(
                settings = UserSettings(language = AppLanguage.EN),
                store = readOnlyStore,
                state = ListUiState(items = listOf(percentCoupon), totalItems = 1),
                isOnline = true,
                isMutating = false,
                today = fixedToday,
                onBack = {},
                onRefresh = {},
                onCreateCoupon = {},
                onEditCoupon = {},
                onDeleteCoupon = {},
            )
        }

        composeTestRule.onNodeWithTag("coupons_readonly_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_coupon_fab").assertDoesNotExist()
        composeTestRule.onNodeWithTag("coupon_edit_button_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("coupon_delete_button_1").assertDoesNotExist()
    }

    @Test
    fun directory_offlineHidesMutations() {
        renderThemed(language = AppLanguage.EN) {
            CouponsDirectoryContent(
                settings = UserSettings(language = AppLanguage.EN),
                store = storeA,
                state = ListUiState(items = listOf(percentCoupon), totalItems = 1),
                isOnline = false,
                isMutating = false,
                today = fixedToday,
                onBack = {},
                onRefresh = {},
                onCreateCoupon = {},
                onEditCoupon = {},
                onDeleteCoupon = {},
            )
        }

        composeTestRule.onNodeWithTag("create_coupon_fab").assertDoesNotExist()
        composeTestRule.onNodeWithTag("coupon_edit_button_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("coupon_delete_button_1").assertDoesNotExist()
    }

    @Test
    fun editorDialog_validatesInlineBlocksBadPercentAndClearsOptionalFieldsOnEdit() {
        var savedPayload: Map<String, Any?>? = null
        var editTarget by mutableStateOf<Coupon?>(null)

        renderThemed(language = AppLanguage.EN, widthDp = 480.dp, heightDp = 1200.dp) {
            CouponEditorDialog(
                storeId = "store-a",
                coupon = editTarget,
                currencyCode = "IRR",
                isFa = false,
                isSaving = false,
                onDismiss = {},
                onSave = { savedPayload = it },
            )
        }

        // Blank submit blocked with summary
        composeTestRule.onNodeWithTag("coupon_editor_save_button").performClick()
        assertNull(savedPayload)
        composeTestRule.onNodeWithTag("coupon_editor_error_summary").performScrollTo().assertIsDisplayed()

        // Percent > 100 blocked
        composeTestRule.onNodeWithTag("coupon_editor_code_input").performScrollTo().performTextInput("PCT150")
        composeTestRule.onNodeWithTag("coupon_editor_amount_input").performScrollTo().performTextInput("150")
        composeTestRule.onNodeWithTag("coupon_editor_save_button").performClick()
        assertNull(savedPayload)

        // Valid fixed_cart save preserves raw IRR string
        composeTestRule.onNodeWithTag("coupon_type_chip_fixed_cart").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("coupon_editor_amount_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("coupon_editor_amount_input").performTextInput("100000")
        composeTestRule.onNodeWithTag("coupon_editor_save_button").performClick()
        assertEquals("PCT150", savedPayload?.get("code"))
        assertEquals("fixed_cart", savedPayload?.get("discount_type"))
        assertEquals("100000", savedPayload?.get("amount"))

        // Switch to editing existing coupon & clear optional fields -> explicit "" and 0
        savedPayload = null
        editTarget = percentCoupon
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("coupon_editor_expiry_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("coupon_editor_usage_limit_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("coupon_editor_per_user_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("coupon_editor_min_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("coupon_editor_max_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("coupon_editor_save_button").performClick()

        assertEquals("", savedPayload?.get("date_expires"))
        assertEquals(0, savedPayload?.get("usage_limit"))
        assertEquals(0, savedPayload?.get("usage_limit_per_user"))
        assertEquals("", savedPayload?.get("minimum_amount"))
        assertEquals("", savedPayload?.get("maximum_amount"))
    }

    @Test
    fun editorDialog_savingDisablesInputsAndResetsOnStoreSwitch() {
        var storeId by mutableStateOf("store-a")
        var isSaving by mutableStateOf(true)
        var savedPayload: Map<String, Any?>? = null

        renderThemed(language = AppLanguage.EN, widthDp = 480.dp, heightDp = 1200.dp) {
            CouponEditorDialog(
                storeId = storeId,
                coupon = if (storeId == "store-a") percentCoupon else null,
                currencyCode = "IRR",
                isFa = false,
                isSaving = isSaving,
                onDismiss = {},
                onSave = { savedPayload = it },
            )
        }

        composeTestRule.onNodeWithTag("coupon_editor_save_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("coupon_editor_code_input").assertIsNotEnabled()

        // Switch active store and stop saving -> form resets cleanly to blank
        storeId = "store-b"
        isSaving = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("coupon_editor_save_button").performClick()
        assertNull(savedPayload)
        composeTestRule.onNodeWithTag("coupon_editor_error_summary").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun directory_responsiveMatrix_320FaRtlDarkLargeFontReducedMotion() {
        renderThemed(
            language = AppLanguage.FA,
            darkTheme = true,
            fontScale = 1.5f,
            widthDp = 320.dp,
            heightDp = 960.dp,
            reducedMotion = true,
        ) {
            CouponsDirectoryContent(
                settings = UserSettings(language = AppLanguage.FA),
                store = storeA,
                state = ListUiState(items = listOf(percentCoupon), totalItems = 1),
                isOnline = true,
                isMutating = false,
                today = fixedToday,
                onBack = {},
                onRefresh = {},
                onCreateCoupon = {},
                onEditCoupon = {},
                onDeleteCoupon = {},
            )
        }

        composeTestRule.onNodeWithTag("coupon_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_coupon_fab").assertIsDisplayed()
    }

    @Test
    fun directory_responsiveMatrix_640TwoColumnAnd840EnLtrLongText() {
        val longCoupon = percentCoupon.copy(
            id = 99L,
            code = "VERY_LONG_CAMPAIGN_COUPON_CODE_2026_FINAL",
            description = "Long promotional description explaining cart eligibility rules, stacking restrictions, and expiration guidelines.",
        )
        var width by mutableStateOf(640.dp)
        renderThemed(
            language = AppLanguage.EN,
            darkTheme = false,
            fontScale = 1f,
            widthDp = 840.dp,
            heightDp = 1000.dp,
        ) {
            Box(modifier = Modifier.width(width).height(1000.dp)) {
                CouponsDirectoryContent(
                    settings = UserSettings(language = AppLanguage.EN),
                    store = storeA,
                    state = ListUiState(items = listOf(longCoupon, fixedCartCoupon), totalItems = 2),
                    isOnline = true,
                    isMutating = false,
                    today = fixedToday,
                    onBack = {},
                    onRefresh = {},
                    onCreateCoupon = {},
                    onEditCoupon = {},
                    onDeleteCoupon = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("coupon_card_99").assertIsDisplayed()
        composeTestRule.onNodeWithTag("coupon_card_2").assertIsDisplayed()

        width = 840.dp
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("coupon_card_99").assertIsDisplayed()
        composeTestRule.onNodeWithTag("coupon_card_2").assertIsDisplayed()
    }
}
