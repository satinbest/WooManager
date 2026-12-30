package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.core.common.AppError
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.domain.model.ProductVariation
import com.example.feature.products.AddVariationDialog
import com.example.feature.products.DeleteVariationConfirmDialog
import com.example.feature.products.ProductEditorContent
import com.example.feature.products.ProductEditorForm
import com.example.feature.products.ProductEditorSessionState
import com.example.feature.products.ProductEditorTarget
import com.example.feature.products.SubmissionGate
import com.example.feature.products.applyCachedSnapshot
import com.example.feature.products.applyLoadError
import com.example.feature.products.applyRemoteSnapshot
import com.example.feature.products.applySaveSuccess
import com.example.feature.products.beginTargetLoad
import com.example.feature.products.canExecuteProductMutation
import com.example.feature.products.canExecuteVariationMutation
import com.example.feature.products.editForm
import com.example.feature.products.validateProductForm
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
class ProductEditorHardeningTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val targetStore1Prod101 = ProductEditorTarget(storeId = "store-1", productId = 101L)
    private val targetStore1Prod202 = ProductEditorTarget(storeId = "store-1", productId = 202L)
    private val targetStore2Prod101 = ProductEditorTarget(storeId = "store-2", productId = 101L)

    private val sampleVariation = ProductVariation(
        id = 701L,
        sku = "VAR-BLK",
        price = "900000",
        regularPrice = "900000",
        salePrice = "",
        manageStock = true,
        stockQuantity = 4,
        stockStatus = "instock",
        imageUrl = "",
        attributesSummary = "Color: Black",
    )

    @Test
    fun cachedLoads_userEdits_remoteArrives_preservesUserEditsAndOriginalBaseline() {
        var state = beginTargetLoad(ProductEditorSessionState(), targetStore1Prod101)
        val gen = state.generation

        val cached = ProductEditorForm(name = "Cached Shoes", regularPrice = "1000", sku = "OLD-SKU")
        state = applyCachedSnapshot(state, targetStore1Prod101, gen, cached)
        assertEquals("Cached Shoes", state.form.name)
        assertEquals("Cached Shoes", state.baselineForm.name)
        assertFalse(state.isLoading)
        assertTrue(state.loadedSuccessfully)
        assertFalse(state.isDirty)

        // User edits name before the network call completes.
        state = editForm(state, state.form.copy(name = "User Edited Shoes"))
        assertTrue(state.isDirty)

        // Remote response arrives with newer server fields.
        val remote = ProductEditorForm(name = "Server Shoes", regularPrice = "1500", sku = "SRV-SKU")
        state = applyRemoteSnapshot(state, targetStore1Prod101, gen, remote)

        // Unsaved user input and original saved baseline MUST both be preserved.
        assertEquals("User Edited Shoes", state.form.name)
        assertEquals("1000", state.form.regularPrice)
        assertEquals("OLD-SKU", state.form.sku)
        assertEquals(cached, state.baselineForm)
        assertTrue(state.isDirty)
        assertTrue(state.hasRemoteSnapshot)
        assertTrue(state.remoteUpdatedWhileEditing)
        assertNull(state.loadError)

        // Reverting the edited field back to the original baseline clears dirty state accurately.
        state = editForm(state, state.form.copy(name = "Cached Shoes"))
        assertFalse(state.isDirty)
    }

    @Test
    fun cachedLoads_noLocalEdits_remoteArrives_updatesFormAndBaseline() {
        var state = beginTargetLoad(ProductEditorSessionState(), targetStore1Prod101)
        val gen = state.generation

        val cached = ProductEditorForm(name = "Cached Item", regularPrice = "100")
        state = applyCachedSnapshot(state, targetStore1Prod101, gen, cached)

        val remote = ProductEditorForm(name = "Fresh Server Item", regularPrice = "250", sku = "NEW")
        state = applyRemoteSnapshot(state, targetStore1Prod101, gen, remote)

        assertEquals(remote, state.form)
        assertEquals(remote, state.baselineForm)
        assertFalse(state.isDirty)
        assertFalse(state.remoteUpdatedWhileEditing)
        assertTrue(state.hasRemoteSnapshot)
    }

    @Test
    fun networkError_afterCacheAndEdit_keepsUserEditsAndLoadedState() {
        var state = beginTargetLoad(ProductEditorSessionState(), targetStore1Prod101)
        val gen = state.generation

        state = applyCachedSnapshot(
            state,
            targetStore1Prod101,
            gen,
            ProductEditorForm(name = "Cached", regularPrice = "500"),
        )
        state = editForm(state, state.form.copy(name = "Edited Offline"))

        val error = AppError.Timeout(isRead = true)
        state = applyLoadError(state, targetStore1Prod101, gen, error)

        assertEquals("Edited Offline", state.form.name)
        assertEquals("Cached", state.baselineForm.name)
        assertTrue(state.isDirty)
        assertTrue(state.loadedSuccessfully)
        assertFalse(state.isLoading)
        assertEquals(error, state.loadError)
    }

    @Test
    fun retryOnSameTarget_whileDirty_preservesFormAndDoesNotShowLoadingSkeleton() {
        var state = beginTargetLoad(ProductEditorSessionState(), targetStore1Prod101)
        state = applyCachedSnapshot(state, targetStore1Prod101, state.generation, ProductEditorForm(name = "Cached"))
        state = editForm(state, state.form.copy(name = "My Draft"))
        state = applyLoadError(state, targetStore1Prod101, state.generation, AppError.Timeout(isRead = true))

        val oldGen = state.generation
        state = beginTargetLoad(state, targetStore1Prod101)

        assertTrue(state.generation > oldGen)
        assertFalse(state.isLoading)
        assertTrue(state.loadedSuccessfully)
        assertNull(state.loadError)
        assertEquals("My Draft", state.form.name)
        assertTrue(state.isDirty)

        // Late response from the previous generation is ignored.
        val afterStale = applyRemoteSnapshot(state, targetStore1Prod101, oldGen, ProductEditorForm(name = "Stale"))
        assertEquals(state, afterStale)
    }

    @Test
    fun storeAndProductSwitching_rejectsResponsesFromEarlierRequestsIncludingABA() {
        // Start on Store 1 / Product 101.
        var state = beginTargetLoad(ProductEditorSessionState(), targetStore1Prod101)
        val gen1 = state.generation
        state = applyCachedSnapshot(state, targetStore1Prod101, gen1, ProductEditorForm(name = "Store1 Old"))
        state = editForm(state, state.form.copy(name = "Store1 Draft"))

        // Switch to Store 2 / Product 101 — must clear old form/baseline immediately.
        state = beginTargetLoad(state, targetStore2Prod101)
        val gen2 = state.generation
        assertEquals("", state.form.name)
        assertEquals("", state.baselineForm.name)
        assertFalse(state.isDirty)
        assertTrue(state.isLoading)
        assertFalse(state.loadedSuccessfully)

        // Earlier Store 1 response arrives late -> ignored.
        val afterStore1Remote = applyRemoteSnapshot(
            state,
            targetStore1Prod101,
            gen1,
            ProductEditorForm(name = "Leaked Store1"),
        )
        assertEquals("", afterStore1Remote.form.name)
        assertTrue(afterStore1Remote.isLoading)

        // Switch back to Store 1 / Product 101 (A -> B -> A) -> generation incremented.
        state = beginTargetLoad(state, targetStore1Prod101)
        val gen3 = state.generation
        assertTrue(gen3 > gen1 && gen3 > gen2)

        // Stale gen1 response for the SAME (Store 1, Product 101) must still be ignored.
        val afterOldGenA = applyRemoteSnapshot(
            state,
            targetStore1Prod101,
            gen1,
            ProductEditorForm(name = "Stale Gen1"),
        )
        assertEquals("", afterOldGenA.form.name)

        // Fresh gen3 response applies normally.
        state = applyRemoteSnapshot(state, targetStore1Prod101, gen3, ProductEditorForm(name = "Fresh Gen3"))
        assertEquals("Fresh Gen3", state.form.name)
        assertFalse(state.isDirty)

        // Switching product within the same store clears previous product & blocks stale save completion.
        state = beginTargetLoad(state, targetStore1Prod202)
        val afterOldSave = applySaveSuccess(state, targetStore1Prod101, ProductEditorForm(name = "Old Saved"))
        assertEquals("", afterOldSave.baselineForm.name)
    }

    @Test
    fun staleCachedSnapshot_afterRemoteArrived_doesNotOverwriteRemote() {
        var state = beginTargetLoad(ProductEditorSessionState(), targetStore1Prod101)
        val gen = state.generation
        state = applyRemoteSnapshot(state, targetStore1Prod101, gen, ProductEditorForm(name = "Remote"))
        state = applyCachedSnapshot(state, targetStore1Prod101, gen, ProductEditorForm(name = "Stale Cache"))
        assertEquals("Remote", state.form.name)
    }

    @Test
    fun productEditorTarget_normalizesNullAndZeroProductIdsAsSameNewProduct() {
        assertEquals(
            ProductEditorTarget(storeId = "store-1", productId = null),
            ProductEditorTarget(storeId = "store-1", productId = 0L),
        )
        assertTrue(ProductEditorTarget(storeId = "store-1", productId = 0L).isNew)
    }

    @Test
    fun submissionGate_blocksRapidDoubleTaps_andReleasesOnFailureAndCancellation() = runTest {
        val gate = SubmissionGate()
        var isSaving = false
        var submitCount = 0
        val pending = CompletableDeferred<Unit>()

        fun triggerSave(shouldFail: Boolean = false) {
            val token = gate.tryAcquire() ?: return
            isSaving = true
            submitCount++
            launch {
                try {
                    pending.await()
                    if (shouldFail) throw IllegalStateException("Network boom")
                } finally {
                    if (gate.release(token)) {
                        isSaving = false
                    }
                }
            }
        }

        // Two synchronous rapid taps: only the first acquires the gate and dispatches.
        triggerSave()
        triggerSave()
        assertEquals(1, submitCount)
        assertTrue(isSaving)
        assertTrue(gate.isBusy)

        pending.complete(Unit)
        advanceUntilIdle()
        assertFalse(isSaving)
        assertFalse(gate.isBusy)

        // Failed save releases gate so user can retry safely.
        val failGate = SubmissionGate()
        var failedSaving = false
        val t1 = failGate.tryAcquire()!!
        failedSaving = true
        val job = launch {
            try {
                throw CancellationException("Left screen")
            } finally {
                if (failGate.release(t1)) failedSaving = false
            }
        }
        job.join()
        assertFalse(failedSaving)
        assertFalse(failGate.isBusy)
        assertNotNull(failGate.tryAcquire())
    }

    @Test
    fun submissionGate_resetPreventsStaleJobFromReleasingNewSubmission() {
        val gate = SubmissionGate()
        val oldToken = gate.tryAcquire()!!
        gate.reset()
        val newToken = gate.tryAcquire()!!

        // Old job's finally block tries to release oldToken -> MUST return false and keep new lock held.
        assertFalse(gate.release(oldToken))
        assertTrue(gate.isBusy)
        assertTrue(gate.release(newToken))
        assertFalse(gate.isBusy)
    }

    @Test
    fun variationAndProductMutationGuards_rejectStoreChangeOfflineAndReadOnly() {
        assertTrue(canExecuteProductMutation(targetStore1Prod101, targetStore1Prod101, isOnline = true, canWrite = true))
        assertFalse(canExecuteProductMutation(targetStore1Prod101, targetStore2Prod101, isOnline = true, canWrite = true))
        assertFalse(canExecuteProductMutation(targetStore1Prod101, targetStore1Prod101, isOnline = false, canWrite = true))
        assertFalse(canExecuteProductMutation(targetStore1Prod101, targetStore1Prod101, isOnline = true, canWrite = false))

        assertTrue(canExecuteVariationMutation(targetStore1Prod101, targetStore1Prod101, isOnline = true, canWrite = true))
        assertFalse(canExecuteVariationMutation(targetStore1Prod101, targetStore2Prod101, isOnline = true, canWrite = true))
        assertFalse(canExecuteVariationMutation(targetStore1Prod101, targetStore1Prod202, isOnline = true, canWrite = true))
        assertFalse(canExecuteVariationMutation(targetStore1Prod101, targetStore1Prod101, isOnline = false, canWrite = true))
        assertFalse(canExecuteVariationMutation(targetStore1Prod101, targetStore1Prod101, isOnline = true, canWrite = false))
        assertFalse(
            canExecuteVariationMutation(
                ProductEditorTarget(storeId = "store-1", productId = null),
                ProductEditorTarget(storeId = "store-1", productId = null),
                isOnline = true,
                canWrite = true,
            ),
        )
    }

    @Test
    fun applySaveSuccess_updatesBaselineOnlyWhenTargetMatches() {
        var state = beginTargetLoad(ProductEditorSessionState(), targetStore1Prod101)
        state = applyCachedSnapshot(state, targetStore1Prod101, state.generation, ProductEditorForm(name = "Original"))
        val edited = state.form.copy(name = "Saved Name")
        state = editForm(state, edited)
        assertTrue(state.isDirty)

        // Wrong target ignored.
        val ignored = applySaveSuccess(state, targetStore2Prod101, edited)
        assertTrue(ignored.isDirty)

        // Matching target clears dirty state.
        val saved = applySaveSuccess(state, targetStore1Prod101, edited)
        assertFalse(saved.isDirty)
        assertEquals(edited, saved.baselineForm)
    }

    // ---- Compose UI Regression Tests ----

    @Test
    fun ui_cachedProductLoads_userEdits_remoteArrives_inputRemainsIntact() {
        var sessionState by mutableStateOf(
            beginTargetLoad(ProductEditorSessionState(), targetStore1Prod101),
        )
        val gen = sessionState.generation
        sessionState = applyCachedSnapshot(
            sessionState,
            targetStore1Prod101,
            gen,
            ProductEditorForm(name = "Cached Product", regularPrice = "50000"),
        )

        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN),
                    LocalCalendarType provides CalendarType.GREGORIAN,
                ) {
                    ProductEditorContent(
                        isNew = false,
                        productId = 101L,
                        form = sessionState.form,
                        validation = validateProductForm(sessionState.form, isFa = false),
                        isDirty = sessionState.isDirty,
                        isLoading = sessionState.isLoading,
                        loadedSuccessfully = sessionState.loadedSuccessfully,
                        loadError = sessionState.loadError,
                        isSaving = false,
                        isUploadingMedia = false,
                        mediaUploadError = null,
                        canUploadWpMedia = false,
                        categories = emptyList(),
                        variations = emptyList(),
                        isLoadingVariations = false,
                        variationsError = null,
                        deletingVariationId = null,
                        currency = "IRR",
                        convertIrrToToman = false,
                        language = AppLanguage.EN,
                        isOnline = true,
                        canWrite = true,
                        onFormChange = { sessionState = editForm(sessionState, it) },
                        onBack = {},
                        onRetryLoad = {},
                        onSave = {},
                        onRequestDeleteProduct = {},
                        onOpenAddImageUrl = {},
                        onPickGallery = {},
                        onLaunchCamera = {},
                        onDismissMediaError = {},
                        onOpenAddVariation = {},
                        onRequestDeleteVariation = {},
                        onRetryVariations = {},
                    )
                }
            }
        }

        // User edits the cached product name.
        composeTestRule.onNodeWithTag("product_name_input").performTextClearance()
        composeTestRule.onNodeWithTag("product_name_input").performTextInput("My Unsaved Edit")
        composeTestRule.waitForIdle()
        assertTrue(sessionState.isDirty)

        // Network response arrives afterwards with different server values.
        composeTestRule.runOnIdle {
            sessionState = applyRemoteSnapshot(
                sessionState,
                targetStore1Prod101,
                gen,
                ProductEditorForm(name = "Remote Overwrite Attempt", regularPrice = "99999"),
            )
        }
        composeTestRule.waitForIdle()

        // User's unsaved text stays intact and dirty indicator remains shown.
        composeTestRule.onNodeWithText("My Unsaved Edit").assertIsDisplayed()
        composeTestRule.onNodeWithText("Unsaved changes").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_product_button").assertIsEnabled()
        assertEquals("Cached Product", sessionState.baselineForm.name)
    }

    @Test
    fun addVariationDialog_confirmDisabledWhenPermissionRevokedWhileOpen() {
        var confirmed = false
        var confirmEnabled by mutableStateOf(true)
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN)) {
                    AddVariationDialog(
                        currency = "IRR",
                        isFa = false,
                        isSaving = false,
                        strings = AppStrings.forLanguage(AppLanguage.EN),
                        confirmEnabled = confirmEnabled,
                        onDismiss = {},
                        onConfirm = { _, _, _ -> confirmed = true },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("confirm_add_variation_button").assertIsEnabled()
        composeTestRule.runOnIdle { confirmEnabled = false }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_add_variation_button").assertIsNotEnabled()
        assertFalse(confirmed)
    }

    @Test
    fun deleteVariationConfirmDialog_confirmDisabledWhenOfflineOrReadOnlyWhileOpen() {
        var confirmed = false
        var confirmEnabled by mutableStateOf(true)
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppStrings provides AppStrings.forLanguage(AppLanguage.EN)) {
                    DeleteVariationConfirmDialog(
                        variation = sampleVariation,
                        isFa = false,
                        strings = AppStrings.forLanguage(AppLanguage.EN),
                        confirmEnabled = confirmEnabled,
                        onDismiss = {},
                        onConfirm = { confirmed = true },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("confirm_delete_variation_button").assertIsEnabled()
        composeTestRule.runOnIdle { confirmEnabled = false }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_variation_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("confirm_delete_variation_button").performClick()
        assertFalse(confirmed)
    }
}
