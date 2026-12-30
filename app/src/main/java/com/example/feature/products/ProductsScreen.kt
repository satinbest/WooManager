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
    val isNew = productId == null || productId == 0L

    var isLoading by remember { mutableStateOf(!isNew) }
    var loadError by remember { mutableStateOf<com.example.core.common.AppError?>(null) }
    var loadedSuccessfully by remember { mutableStateOf(isNew) }
    var retryToken by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var mediaUploadError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddImageUrlDialog by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var form by remember { mutableStateOf(ProductEditorForm()) }
    var baselineForm by remember { mutableStateOf(ProductEditorForm()) }
    var variations by remember { mutableStateOf<List<ProductVariation>>(emptyList()) }
    var isLoadingVariations by remember { mutableStateOf(false) }
    var variationsError by remember { mutableStateOf<String?>(null) }
    var showAddVariationDialog by remember { mutableStateOf(false) }
    var isSavingVariation by remember { mutableStateOf(false) }
    var pendingDeleteVariation by remember { mutableStateOf<ProductVariation?>(null) }
    var deletingVariationId by remember { mutableStateOf<Long?>(null) }

    val isDirty = form != baselineForm
    val validation = remember(form, isFa) { validateProductForm(form, isFa) }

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
        scope.launch {
            isLoadingVariations = true
            variationsError = null
            when (val varRes = viewModel.container.repository.getVariations(activeStore, targetProductId)) {
                is AppResult.Success -> {
                    if (store?.id == activeStore.id) variations = varRes.data
                }
                is AppResult.Error -> {
                    if (store?.id == activeStore.id) variationsError = varRes.error.message(settings.language)
                }
            }
            isLoadingVariations = false
        }
    }

    fun handleLocalImageUpload(uri: Uri) {
        val active = store ?: return
        if (!active.canUploadWpMedia) {
            viewModel.emitMessage(
                if (isFa) "برای آپلود مستقیم تصویر، WordPress Application Password را در تنظیمات فروشگاه ثبت کنید."
                else "Configure WordPress Application Password in store settings for direct media upload.",
            )
            return
        }
        scope.launch {
            isUploadingMedia = true
            mediaUploadError = null
            val compressed = ExternalActions.compressImageToJpeg(context, uri)
            if (compressed == null) {
                val msg = if (isFa) "خطا در فشرده‌سازی تصویر." else "Failed to compress image."
                mediaUploadError = msg
                viewModel.emitMessage(msg)
                isUploadingMedia = false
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
                    form = form.copy(images = form.images + res.data)
                    viewModel.emitMessage(if (isFa) "تصویر با موفقیت آپلود شد." else "Image uploaded.")
                }
                is AppResult.Error -> {
                    val msg = res.error.message(settings.language)
                    mediaUploadError = msg
                    viewModel.emitMessage(msg)
                }
            }
            isUploadingMedia = false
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
        // Reset state on store or product switch so stale data never leaks.
        variations = emptyList()
        variationsError = null
        mediaUploadError = null
        showAddVariationDialog = false
        pendingDeleteVariation = null
        deletingVariationId = null
        showDiscardConfirm = false

        if (isNew) {
            val blank = ProductEditorForm()
            form = blank
            baselineForm = blank
            loadedSuccessfully = true
            isLoading = false
            return@LaunchedEffect
        }

        val targetId = productId ?: return@LaunchedEffect
        loadError = null
        isLoading = true
        loadedSuccessfully = false

        viewModel.container.repository.getCachedProduct(active.id, targetId)?.let { cached ->
            val snapshot = ProductEditorForm.fromProduct(cached)
            form = snapshot
            baselineForm = snapshot
            loadedSuccessfully = true
            isLoading = false
        }
        when (val res = viewModel.container.repository.getProduct(active, targetId)) {
            is AppResult.Success -> {
                if (store?.id != active.id) return@LaunchedEffect
                val snapshot = ProductEditorForm.fromProduct(res.data)
                form = snapshot
                baselineForm = snapshot
                loadError = null
                loadedSuccessfully = true
                if (res.data.type == "variable") {
                    loadProductVariations(active, res.data.id)
                }
            }
            is AppResult.Error -> {
                if (store?.id != active.id) return@LaunchedEffect
                loadError = res.error
                if (!loadedSuccessfully) {
                    viewModel.emitMessage(res.error.message(settings.language))
                }
            }
        }
        isLoading = false
    }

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
        onFormChange = { form = it },
        onBack = ::handleNavigateBack,
        onRetryLoad = { retryToken++ },
        onSave = {
            val active = store ?: return@ProductEditorContent
            if (isSaving || validation.hasBlockingError || !isOnline || !canWrite) return@ProductEditorContent
            scope.launch {
                isSaving = true
                val payload = buildProductSavePayload(form)
                when (val res = viewModel.container.repository.saveProduct(active, productId, payload)) {
                    is AppResult.Success -> {
                        baselineForm = form
                        viewModel.emitMessage(if (isFa) "محصول با موفقیت ذخیره شد." else "Product saved.")
                        viewModel.loadProducts(page = 1, refresh = true)
                        onBack()
                    }
                    is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                }
                isSaving = false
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
            val targetId = productId ?: return@ProductEditorContent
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

    if (showDeleteConfirm && !isNew && productId != null) {
        ConfirmActionDialog(
            title = if (isFa) "حذف محصول" else "Delete Product",
            message = if (isFa) "آیا از حذف این محصول اطمینان دارید؟" else "Are you sure you want to delete this product?",
            confirmText = strings.delete,
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteProduct(productId, onBack)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (showAddImageUrlDialog) {
        AddImageUrlDialog(
            existingImages = form.images,
            isFa = isFa,
            strings = strings,
            onDismiss = { showAddImageUrlDialog = false },
            onAddImage = { newImage ->
                form = form.copy(images = form.images + newImage)
                showAddImageUrlDialog = false
            },
        )
    }

    val activeStore = store
    if (showAddVariationDialog && !isNew && productId != null && activeStore != null) {
        AddVariationDialog(
            currency = activeStore.currencyCode,
            isFa = isFa,
            isSaving = isSavingVariation,
            strings = strings,
            onDismiss = { showAddVariationDialog = false },
            onConfirm = { varSku, varPrice, varQty ->
                if (isSavingVariation) return@AddVariationDialog
                scope.launch {
                    isSavingVariation = true
                    val payload = mutableMapOf<String, Any?>(
                        "sku" to varSku,
                        "regular_price" to varPrice,
                    )
                    if (varQty != null) {
                        payload["manage_stock"] = true
                        payload["stock_quantity"] = varQty
                    }
                    when (val res = viewModel.container.repository.saveVariation(activeStore, productId, null, payload)) {
                        is AppResult.Success -> {
                            variations = variations + res.data
                            showAddVariationDialog = false
                        }
                        is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                    }
                    isSavingVariation = false
                }
            },
        )
    }

    val deleteTarget = pendingDeleteVariation
    if (deleteTarget != null && !isNew && productId != null && activeStore != null) {
        DeleteVariationConfirmDialog(
            variation = deleteTarget,
            isFa = isFa,
            strings = strings,
            onDismiss = { pendingDeleteVariation = null },
            onConfirm = {
                pendingDeleteVariation = null
                if (deletingVariationId != null) return@DeleteVariationConfirmDialog
                scope.launch {
                    deletingVariationId = deleteTarget.id
                    when (val res = viewModel.container.repository.deleteVariation(activeStore, productId, deleteTarget.id)) {
                        is AppResult.Success -> {
                            variations = variations.filterNot { it.id == deleteTarget.id }
                            viewModel.emitMessage(if (isFa) "متغیر حذف شد." else "Variation deleted.")
                        }
                        is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                    }
                    deletingVariationId = null
                }
            },
        )
    }
}

