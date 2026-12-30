package com.example.feature.products

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.common.AppResult
import com.example.core.common.CurrencyFormatter
import com.example.core.common.ExternalActions
import com.example.core.designsystem.*
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Product
import com.example.domain.model.ProductImage
import com.example.domain.model.ProductVariation
import com.example.ui.WooAppViewModel
import com.example.ui.theme.CrimsonError
import kotlinx.coroutines.launch

@Composable
fun ProductsScreen(
    viewModel: WooAppViewModel,
    onOpenProduct: (Long) -> Unit,
    onCreateProduct: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.productsState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    LaunchedEffect(store?.id) {
        viewModel.ensureCategoriesLoaded()
    }

    ProductsListContent(
        state = state,
        categories = categories,
        currency = store?.currencyCode ?: "IRR",
        language = settings.language,
        calendarType = settings.calendarType,
        convertIrrToToman = settings.convertIrrToToman,
        isOnline = isOnline,
        canWrite = store?.canWrite != false,
        onRefresh = { viewModel.loadProducts(page = 1, refresh = true) },
        onLoadMore = { viewModel.loadProducts(page = state.page + 1) },
        onSearchChange = { viewModel.updateProductSearch(it) },
        onResetFilters = {
            viewModel.updateProductSearch("")
            viewModel.updateProductFilters(status = "any", stock = "", categoryId = null)
        },
        onToggleStockFilter = { target ->
            val next = if (state.stockFilter == target) "" else target
            viewModel.updateProductFilters(stock = next)
        },
        onToggleStatusFilter = { target ->
            val next = if (state.statusFilter == target) "any" else target
            viewModel.updateProductFilters(status = next)
        },
        onToggleCategoryFilter = { categoryId ->
            val next = if (state.categoryFilter == categoryId) null else categoryId
            viewModel.updateProductFilters(categoryId = next)
        },
        onToggleSort = {
            val nextDir = if (state.sortDir == "desc") "asc" else "desc"
            viewModel.updateProductFilters(sortDir = nextDir)
        },
        onOpenProduct = onOpenProduct,
        onCreateProduct = onCreateProduct,
    )
}


@Composable
fun ProductEditorScreen(
    productId: Long?,
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val canWrite = store?.canWrite != false
    val scope = rememberCoroutineScope()
    val currentTarget = ProductEditorTarget(store?.id, productId)
    val isNew = currentTarget.isNew

    var session by remember {
        mutableStateOf(
            ProductEditorSessionState(
                target = ProductEditorTarget(storeId = null, productId = productId),
                isLoading = !isNew,
                loadedSuccessfully = isNew,
            ),
        )
    }
    var retryToken by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var mediaUploadError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddImageUrlDialog by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var variations by remember { mutableStateOf<List<ProductVariation>>(emptyList()) }
    var isLoadingVariations by remember { mutableStateOf(false) }
    var variationsError by remember { mutableStateOf<String?>(null) }
    var variationsRequestToken by remember { mutableIntStateOf(0) }
    var showAddVariationDialog by remember { mutableStateOf(false) }
    var isSavingVariation by remember { mutableStateOf(false) }
    var pendingDeleteVariation by remember { mutableStateOf<ProductVariation?>(null) }
    var deletingVariationId by remember { mutableStateOf<Long?>(null) }

    val saveGate = remember { SubmissionGate() }
    val saveVariationGate = remember { SubmissionGate() }
    val deleteVariationGate = remember { SubmissionGate() }
    val mediaUploadGate = remember { SubmissionGate() }

    val form = session.form
    val isDirty = session.isDirty
    val validation = remember(form, isFa) { validateProductForm(form, isFa) }

    fun liveEditorTarget(): ProductEditorTarget =
        if (store?.id == session.target.storeId) session.target else ProductEditorTarget(store?.id, null)

    fun emitMutationBlockedMessage(sameTarget: Boolean) {
        val msg = when {
            !sameTarget -> if (isFa) "فروشگاه یا محصول فعال تغییر کرده است؛ عملیات لغو شد."
            else "Active store or product changed; action cancelled."
            !isOnline -> if (isFa) "اتصال اینترنت قطع است؛ امکان ذخیره یا تغییر وجود ندارد."
            else "You are offline; changes cannot be saved right now."
            else -> if (isFa) "دسترسی نوشتن برای این فروشگاه فعال نیست."
            else "Write permission is required for this store."
        }
        viewModel.emitMessage(msg)
    }

    fun handleNavigateBack() {
        if (isDirty && !isSaving) {
            showDiscardConfirm = true
        } else {
            onBack()
        }
    }

    androidx.activity.compose.BackHandler(enabled = isDirty && !isSaving) {
        showDiscardConfirm = true
    }

    fun loadProductVariations(activeStore: com.example.domain.model.StoreConnection, targetProductId: Long) {
        val reqTarget = ProductEditorTarget(activeStore.id, targetProductId)
        val reqToken = ++variationsRequestToken
        isLoadingVariations = true
        variationsError = null
        scope.launch {
            try {
                when (val varRes = viewModel.container.repository.getVariations(activeStore, targetProductId)) {
                    is AppResult.Success -> {
                        if (variationsRequestToken == reqToken && liveEditorTarget() == reqTarget) {
                            variations = varRes.data
                        }
                    }
                    is AppResult.Error -> {
                        if (variationsRequestToken == reqToken && liveEditorTarget() == reqTarget) {
                            variationsError = varRes.error.message(settings.language)
                        }
                    }
                }
            } finally {
                if (variationsRequestToken == reqToken && liveEditorTarget() == reqTarget) {
                    isLoadingVariations = false
                }
            }
        }
    }

    fun handleLocalImageUpload(uri: Uri) {
        val active = store ?: return
        val originTarget = ProductEditorTarget(active.id, productId)
        if (!canExecuteProductMutation(originTarget, liveEditorTarget(), isOnline, active.canWrite)) {
            emitMutationBlockedMessage(sameTarget = originTarget == liveEditorTarget())
            return
        }
        if (!active.canUploadWpMedia) {
            viewModel.emitMessage(
                if (isFa) "برای آپلود مستقیم تصویر، WordPress Application Password را در تنظیمات فروشگاه ثبت کنید."
                else "Configure WordPress Application Password in store settings for direct media upload.",
            )
            return
        }
        val uploadToken = mediaUploadGate.tryAcquire() ?: return
        isUploadingMedia = true
        mediaUploadError = null
        scope.launch {
            try {
                val compressed = ExternalActions.compressImageToJpeg(context, uri)
                if (liveEditorTarget() != originTarget) return@launch
                if (compressed == null) {
                    val msg = if (isFa) "خطا در فشرده‌سازی تصویر." else "Failed to compress image."
                    mediaUploadError = msg
                    viewModel.emitMessage(msg)
                    return@launch
                }
                when (
                    val res = viewModel.container.repository.uploadImageToWordPress(
                        active,
                        compressed,
                        "product_${System.currentTimeMillis()}.jpg",
                    )
                ) {
                    is AppResult.Success -> {
                        if (liveEditorTarget() == originTarget) {
                            session = editForm(session, session.form.copy(images = session.form.images + res.data))
                            viewModel.emitMessage(if (isFa) "تصویر با موفقیت آپلود شد." else "Image uploaded.")
                        }
                    }
                    is AppResult.Error -> {
                        if (liveEditorTarget() == originTarget) {
                            val msg = res.error.message(settings.language)
                            mediaUploadError = msg
                            viewModel.emitMessage(msg)
                        }
                    }
                }
            } finally {
                if (mediaUploadGate.release(uploadToken)) {
                    isUploadingMedia = false
                }
            }
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) handleLocalImageUpload(uri) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success -> if (success) pendingCameraUri?.let { handleLocalImageUpload(it) } }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val uri = ExternalActions.createCameraOutputUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            viewModel.emitMessage(if (isFa) "مجوز دوربین داده نشد." else "Camera permission denied.")
        }
    }

    LaunchedEffect(productId, store?.id, retryToken) {
        val active = store ?: return@LaunchedEffect
        val expectedTarget = ProductEditorTarget(active.id, productId)
        val isTargetSwitch = session.target != expectedTarget
        session = beginTargetLoad(session, expectedTarget)
        val expectedGeneration = session.generation

        if (isTargetSwitch) {
            // Reset transient UI state and in-flight gates on store/product switch so stale responses never leak.
            variationsRequestToken++
            variations = emptyList()
            isLoadingVariations = false
            variationsError = null
            mediaUploadError = null
            showDeleteConfirm = false
            showAddImageUrlDialog = false
            showAddVariationDialog = false
            pendingDeleteVariation = null
            deletingVariationId = null
            showDiscardConfirm = false
            saveGate.reset()
            saveVariationGate.reset()
            deleteVariationGate.reset()
            mediaUploadGate.reset()
            isSaving = false
            isSavingVariation = false
            isUploadingMedia = false
        }

        val targetId = expectedTarget.normalizedProductId ?: return@LaunchedEffect

        if (!session.hasRemoteSnapshot && !session.isDirty) {
            viewModel.container.repository.getCachedProduct(active.id, targetId)?.let { cached ->
                val snapshot = ProductEditorForm.fromProduct(cached)
                session = applyCachedSnapshot(session, expectedTarget, expectedGeneration, snapshot)
            }
        }

        when (val res = viewModel.container.repository.getProduct(active, targetId)) {
            is AppResult.Success -> {
                if (liveEditorTarget() != expectedTarget ||
                    session.generation != expectedGeneration
                ) return@LaunchedEffect
                val wasDirty = session.isDirty
                val snapshot = ProductEditorForm.fromProduct(res.data)
                session = applyRemoteSnapshot(session, expectedTarget, expectedGeneration, snapshot)
                if (wasDirty) {
                    viewModel.emitMessage(
                        if (isFa) "نسخه جدیدتری از سرور دریافت شد؛ تغییرات ذخیره‌نشده شما حفظ شد."
                        else "Newer server data arrived; your unsaved edits were preserved.",
                    )
                }
                if (res.data.type == "variable") {
                    loadProductVariations(active, res.data.id)
                }
            }
            is AppResult.Error -> {
                if (liveEditorTarget() != expectedTarget ||
                    session.generation != expectedGeneration
                ) return@LaunchedEffect
                val hadData = session.loadedSuccessfully
                session = applyLoadError(session, expectedTarget, expectedGeneration, res.error)
                if (!hadData) {
                    viewModel.emitMessage(res.error.message(settings.language))
                }
            }
        }
    }

    ProductEditorContent(
        isNew = isNew,
        productId = productId,
        form = form,
        validation = validation,
        isDirty = isDirty,
        isLoading = session.isLoading,
        loadedSuccessfully = session.loadedSuccessfully,
        loadError = session.loadError,
        isSaving = isSaving,
        isUploadingMedia = isUploadingMedia,
        mediaUploadError = mediaUploadError,
        canUploadWpMedia = store?.canUploadWpMedia == true,
        categories = categories,
        variations = variations,
        isLoadingVariations = isLoadingVariations,
        variationsError = variationsError,
        deletingVariationId = deletingVariationId,
        currency = store?.currencyCode ?: "IRR",
        convertIrrToToman = settings.convertIrrToToman,
        language = settings.language,
        isOnline = isOnline,
        canWrite = canWrite,
        onFormChange = { session = editForm(session, it) },
        onBack = ::handleNavigateBack,
        onRetryLoad = { retryToken++ },
        onSave = {
            val active = store ?: return@ProductEditorContent
            val originTarget = ProductEditorTarget(active.id, productId)
            if (validation.hasBlockingError) return@ProductEditorContent
            if (!canExecuteProductMutation(originTarget, liveEditorTarget(), isOnline, active.canWrite)) {
                emitMutationBlockedMessage(sameTarget = originTarget == liveEditorTarget())
                return@ProductEditorContent
            }
            // Acquire synchronously before launching so rapid double-taps cannot dispatch duplicate writes.
            val saveToken = saveGate.tryAcquire() ?: return@ProductEditorContent
            isSaving = true
            val submittedForm = session.form
            val submittedPayload = buildProductSavePayload(submittedForm)
            scope.launch {
                try {
                    when (val res = viewModel.container.repository.saveProduct(active, productId, submittedPayload)) {
                        is AppResult.Success -> {
                            if (liveEditorTarget() == originTarget) {
                                session = applySaveSuccess(session, originTarget, submittedForm)
                                viewModel.emitMessage(if (isFa) "محصول با موفقیت ذخیره شد." else "Product saved.")
                                viewModel.loadProducts(page = 1, refresh = true)
                                onBack()
                            }
                        }
                        is AppResult.Error -> {
                            if (liveEditorTarget() == originTarget) {
                                viewModel.emitMessage(res.error.message(settings.language))
                            }
                        }
                    }
                } finally {
                    if (saveGate.release(saveToken)) {
                        isSaving = false
                    }
                }
            }
        },
        onRequestDeleteProduct = { showDeleteConfirm = true },
        onOpenAddImageUrl = { showAddImageUrlDialog = true },
        onPickGallery = {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onLaunchCamera = {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        },
        onDismissMediaError = { mediaUploadError = null },
        onOpenAddVariation = { showAddVariationDialog = true },
        onRequestDeleteVariation = { pendingDeleteVariation = it },
        onRetryVariations = {
            val active = store ?: return@ProductEditorContent
            val targetId = currentTarget.normalizedProductId ?: return@ProductEditorContent
            loadProductVariations(active, targetId)
        },
    )

    if (showDiscardConfirm) {
        DiscardProductChangesDialog(
            isFa = isFa,
            onKeepEditing = { showDiscardConfirm = false },
            onDiscard = {
                showDiscardConfirm = false
                onBack()
            },
        )
    }

    val deleteDialogTarget = remember(showDeleteConfirm) { currentTarget }
    if (showDeleteConfirm && !isNew && productId != null) {
        ConfirmActionDialog(
            title = if (isFa) "حذف محصول" else "Delete Product",
            message = if (isFa) "آیا از حذف این محصول اطمینان دارید؟" else "Are you sure you want to delete this product?",
            confirmText = strings.delete,
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                val liveTarget = liveEditorTarget()
                val liveCanWrite = store?.canWrite != false
                if (!canExecuteVariationMutation(deleteDialogTarget, liveTarget, isOnline, liveCanWrite)) {
                    emitMutationBlockedMessage(sameTarget = deleteDialogTarget == liveTarget)
                    return@ConfirmActionDialog
                }
                viewModel.deleteProduct(productId, onBack)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    val imageDialogTarget = remember(showAddImageUrlDialog) { currentTarget }
    if (showAddImageUrlDialog) {
        AddImageUrlDialog(
            existingImages = form.images,
            isFa = isFa,
            strings = strings,
            onDismiss = { showAddImageUrlDialog = false },
            onAddImage = { newImage ->
                if (liveEditorTarget() == imageDialogTarget) {
                    session = editForm(session, session.form.copy(images = session.form.images + newImage))
                }
                showAddImageUrlDialog = false
            },
        )
    }

    val activeStore = store
    val addVarOrigin = remember(showAddVariationDialog) {
        Pair(activeStore, ProductEditorTarget(activeStore?.id, productId))
    }
    if (showAddVariationDialog && !isNew && productId != null && activeStore != null) {
        val (dialogStore, dialogTarget) = addVarOrigin
        val liveCanSaveVar = dialogStore != null &&
            canExecuteVariationMutation(dialogTarget, currentTarget, isOnline, canWrite)
        AddVariationDialog(
            currency = activeStore.currencyCode,
            isFa = isFa,
            isSaving = isSavingVariation,
            strings = strings,
            confirmEnabled = liveCanSaveVar,
            onDismiss = { showAddVariationDialog = false },
            onConfirm = { varSku, varPrice, varQty ->
                val liveTarget = liveEditorTarget()
                val liveCanWrite = store?.canWrite != false
                val targetStore = dialogStore
                if (targetStore == null || !canExecuteVariationMutation(dialogTarget, liveTarget, isOnline, liveCanWrite)) {
                    emitMutationBlockedMessage(sameTarget = dialogTarget == liveTarget)
                    if (dialogTarget != liveTarget) showAddVariationDialog = false
                    return@AddVariationDialog
                }
                val token = saveVariationGate.tryAcquire() ?: return@AddVariationDialog
                isSavingVariation = true
                scope.launch {
                    try {
                        val payload = mutableMapOf<String, Any?>(
                            "sku" to varSku,
                            "regular_price" to varPrice,
                        )
                        if (varQty != null) {
                            payload["manage_stock"] = true
                            payload["stock_quantity"] = varQty
                        }
                        when (val res = viewModel.container.repository.saveVariation(targetStore, productId, null, payload)) {
                            is AppResult.Success -> {
                                if (liveEditorTarget() == dialogTarget) {
                                    variations = variations + res.data
                                    showAddVariationDialog = false
                                }
                            }
                            is AppResult.Error -> {
                                if (liveEditorTarget() == dialogTarget) {
                                    viewModel.emitMessage(res.error.message(settings.language))
                                }
                            }
                        }
                    } finally {
                        if (saveVariationGate.release(token)) {
                            isSavingVariation = false
                        }
                    }
                }
            },
        )
    }

    val deleteTarget = pendingDeleteVariation
    val deleteVarOrigin = remember(deleteTarget?.id) {
        Pair(activeStore, ProductEditorTarget(activeStore?.id, productId))
    }
    if (deleteTarget != null && !isNew && productId != null && activeStore != null) {
        val (dialogStore, dialogTarget) = deleteVarOrigin
        val liveCanDeleteVar = dialogStore != null &&
            canExecuteVariationMutation(dialogTarget, currentTarget, isOnline, canWrite) &&
            deletingVariationId == null
        DeleteVariationConfirmDialog(
            variation = deleteTarget,
            isFa = isFa,
            strings = strings,
            confirmEnabled = liveCanDeleteVar,
            onDismiss = { pendingDeleteVariation = null },
            onConfirm = {
                pendingDeleteVariation = null
                val liveTarget = liveEditorTarget()
                val liveCanWrite = store?.canWrite != false
                val targetStore = dialogStore
                if (targetStore == null || !canExecuteVariationMutation(dialogTarget, liveTarget, isOnline, liveCanWrite)) {
                    emitMutationBlockedMessage(sameTarget = dialogTarget == liveTarget)
                    return@DeleteVariationConfirmDialog
                }
                val token = deleteVariationGate.tryAcquire() ?: return@DeleteVariationConfirmDialog
                deletingVariationId = deleteTarget.id
                scope.launch {
                    try {
                        when (val res = viewModel.container.repository.deleteVariation(targetStore, productId, deleteTarget.id)) {
                            is AppResult.Success -> {
                                if (liveEditorTarget() == dialogTarget) {
                                    variations = variations.filterNot { it.id == deleteTarget.id }
                                    viewModel.emitMessage(if (isFa) "متغیر حذف شد." else "Variation deleted.")
                                }
                            }
                            is AppResult.Error -> {
                                if (liveEditorTarget() == dialogTarget) {
                                    viewModel.emitMessage(res.error.message(settings.language))
                                }
                            }
                        }
                    } finally {
                        if (deleteVariationGate.release(token)) {
                            deletingVariationId = null
                        }
                    }
                }
            },
        )
    }
}


