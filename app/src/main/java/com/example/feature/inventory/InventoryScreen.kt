package com.example.feature.inventory

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.AppResult
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalCalendarType
import com.example.core.localization.PersianNumbers
import com.example.domain.model.BatchStockUpdateResult
import com.example.domain.model.ProductVariation
import com.example.domain.model.StockUpdateItem
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.launch

@Composable
fun InventoryScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val calendarType = LocalCalendarType.current
    val isFa = settings.language == AppLanguage.FA
    val canWrite = store?.canWrite != false
    val scope = rememberCoroutineScope()

    var skuSearch by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(InventoryFilter.ALL) }
    var showScanner by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var isApplyingBatch by remember { mutableStateOf(false) }
    var batchFailureReport by remember { mutableStateOf<BatchStockUpdateResult?>(null) }
    var variationsGeneration by remember { mutableIntStateOf(0) }

    val batchGate = remember { InventorySubmissionGate() }
    val pendingBatchChanges = remember { mutableStateMapOf<String, StockUpdateItem>() }
    var expandedProductIds by remember { mutableStateOf(setOf<Long>()) }
    val variationsByProduct = remember { mutableStateMapOf<Long, List<ProductVariation>>() }
    var variationLoadingIds by remember { mutableStateOf(setOf<Long>()) }
    val variationErrors = remember { mutableStateMapOf<Long, String>() }

    LaunchedEffect(store?.id) {
        variationsGeneration++
        batchGate.reset()
        isApplyingBatch = false
        pendingBatchChanges.clear()
        expandedProductIds = emptySet()
        variationsByProduct.clear()
        variationLoadingIds = emptySet()
        variationErrors.clear()
        batchFailureReport = null
        showReviewDialog = false
        showDiscardDialog = false
    }

    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)

    fun handleBack() {
        if (pendingBatchChanges.isNotEmpty() && !isApplyingBatch) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = pendingBatchChanges.isNotEmpty() && !isApplyingBatch) {
        showDiscardDialog = true
    }

    fun loadVariationsFor(productId: Long) {
        val active = store ?: return
        val originStoreId = active.id
        val gen = variationsGeneration
        if (productId in variationLoadingIds) return
        variationLoadingIds = variationLoadingIds + productId
        variationErrors.remove(productId)
        scope.launch {
            try {
                val res = viewModel.container.repository.getVariations(active, productId)
                if (store?.id == originStoreId && variationsGeneration == gen) {
                    when (res) {
                        is AppResult.Success -> {
                            variationsByProduct[productId] = res.data
                            variationErrors.remove(productId)
                        }
                        is AppResult.Error -> {
                            variationErrors[productId] = res.error.message(settings.language)
                        }
                    }
                }
            } finally {
                if (store?.id == originStoreId && variationsGeneration == gen) {
                    variationLoadingIds = variationLoadingIds - productId
                }
            }
        }
    }

    val applyBatch: () -> Unit = applyBatchBlock@{
        val active = store
        val liveCanWrite = active?.canWrite != false
        val snapshotItems = pendingBatchChanges.values.toList()
        if (!canSubmitInventoryBatch(
                originStoreId = active?.id,
                currentStoreId = store?.id,
                isOnline = isOnline,
                canWrite = liveCanWrite,
                isBusy = batchGate.isBusy,
                pendingCount = snapshotItems.size,
            )
        ) {
            val msg = when {
                active == null -> if (isFa) "فروشگاه فعالی انتخاب نشده است." else "No active store selected."
                !isOnline -> if (isFa) "اتصال اینترنت قطع است؛ امکان ثبت گروهی وجود ندارد." else "Offline; batch update cannot be submitted."
                !liveCanWrite -> if (isFa) "دسترسی نوشتن برای این فروشگاه فعال نیست." else "Write permission is required for this store."
                else -> return@applyBatchBlock
            }
            if (!batchGate.isBusy && snapshotItems.isNotEmpty()) viewModel.emitMessage(msg)
            return@applyBatchBlock
        }
        val targetStore = active ?: return@applyBatchBlock
        if (!hasValidBatchItems(snapshotItems)) {
            viewModel.emitMessage(if (isFa) "مقدار موجودی نامعتبر است." else "Invalid stock quantity in batch.")
            return@applyBatchBlock
        }

        // Acquire synchronously before launching so rapid double-taps cannot dispatch duplicate writes.
        val token = batchGate.tryAcquire() ?: return@applyBatchBlock
        val originStoreId = targetStore.id
        isApplyingBatch = true
        scope.launch {
            try {
                val res = viewModel.container.repository.batchUpdateStock(
                    store = targetStore,
                    items = snapshotItems,
                    language = settings.language,
                )
                if (store?.id != originStoreId) return@launch
                when (res) {
                    is AppResult.Success -> {
                        val report = res.data
                        val confirmedKeys = computeConfirmedRemovals(
                            currentPending = pendingBatchChanges,
                            submittedSnapshot = snapshotItems,
                            succeededKeys = report.succeededKeys,
                        )
                        val succeededItems = snapshotItems.filter { it.key in confirmedKeys }
                        val anySimpleSucceeded = succeededItems.any { !it.isVariation }
                        val succeededVariationProductIds = succeededItems
                            .filter { it.isVariation }
                            .map { it.productId }
                            .toSet()

                        confirmedKeys.forEach { key -> pendingBatchChanges.remove(key) }

                        if (anySimpleSucceeded) {
                            viewModel.loadProducts(page = 1, refresh = true)
                        }
                        succeededVariationProductIds
                            .filter { it in expandedProductIds }
                            .forEach { pid -> loadVariationsFor(pid) }

                        if (report.failedCount > 0) {
                            batchFailureReport = report
                        } else if (report.isFullSuccess) {
                            val msg = if (isFa) {
                                if (report.chunksAttempted > 1) {
                                    "${num(report.succeededCount)} مورد در ${num(report.chunksAttempted)} بسته با موفقیت به‌روزرسانی شد."
                                } else {
                                    "${num(report.succeededCount)} مورد با موفقیت به‌روزرسانی شد."
                                }
                            } else {
                                if (report.chunksAttempted > 1) {
                                    "${report.succeededCount} items updated across ${report.chunksAttempted} batches."
                                } else {
                                    "${report.succeededCount} items updated."
                                }
                            }
                            viewModel.emitMessage(msg)
                        }
                    }
                    is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                }
            } finally {
                if (batchGate.release(token)) {
                    isApplyingBatch = false
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) showScanner = true
        else viewModel.emitMessage(
            if (isFa) "مجوز دوربین برای اسکن بارکد لازم است."
            else "Camera permission is required to scan barcodes.",
        )
    }

    val summary = remember(productsState.items, settings.lowStockThreshold) {
        computeInventorySummary(productsState.items, settings.lowStockThreshold)
    }

    val filteredProducts = remember(productsState.items, skuSearch, activeFilter, settings.lowStockThreshold) {
        filterInventoryProducts(
            products = productsState.items,
            skuSearch = skuSearch,
            filter = activeFilter,
            lowStockThreshold = settings.lowStockThreshold,
        )
    }

    val reviewRows = remember(pendingBatchChanges.toMap(), productsState.items, variationsByProduct.toMap()) {
        val productsById = productsState.items.associateBy { it.id }
        pendingBatchChanges.values.map { item ->
            val savedQty = if (item.isVariation) {
                variationsByProduct[item.productId]?.firstOrNull { it.id == item.variationId }
                    ?.takeIf { it.manageStock }?.stockQuantity
            } else {
                productsById[item.productId]?.takeIf { it.manageStock }?.stockQuantity
            }
            PendingReviewRow(
                key = item.key,
                label = item.label.ifBlank { "#${item.productId}" },
                isVariation = item.isVariation,
                savedQty = savedQty,
                pendingQty = item.stockQuantity,
            )
        }
    }

    InventoryContent(
        products = productsState.items,
        filteredProducts = filteredProducts,
        summary = summary,
        skuSearch = skuSearch,
        activeFilter = activeFilter,
        lowStockThreshold = settings.lowStockThreshold,
        pendingBatchChanges = pendingBatchChanges,
        expandedProductIds = expandedProductIds,
        variationsByProduct = variationsByProduct,
        variationLoadingIds = variationLoadingIds,
        variationErrors = variationErrors,
        isApplyingBatch = isApplyingBatch,
        isLoadingMore = productsState.isLoadingMore,
        hasMorePages = productsState.page < productsState.totalPages,
        lastUpdatedAt = productsState.lastUpdatedAt,
        isOnline = isOnline,
        canWrite = canWrite,
        language = settings.language,
        calendarType = calendarType,
        onBack = ::handleBack,
        onOpenScanner = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
        onSearchChange = { skuSearch = it },
        onFilterChange = { activeFilter = it },
        onResetFilters = {
            skuSearch = ""
            activeFilter = InventoryFilter.ALL
        },
        onAdjustProductStock = { product, newQty ->
            val key = "p:${product.id}"
            val update = buildPendingStockUpdateOrNull(
                productId = product.id,
                savedManageStock = product.manageStock,
                savedQty = product.stockQuantity,
                newQty = newQty,
                label = product.name,
            )
            if (update == null) pendingBatchChanges.remove(key) else pendingBatchChanges[key] = update
        },
        onToggleExpandProduct = { productId ->
            if (productId in expandedProductIds) {
                expandedProductIds = expandedProductIds - productId
            } else {
                expandedProductIds = expandedProductIds + productId
                if (productId !in variationsByProduct) {
                    loadVariationsFor(productId)
                }
            }
        },
        onRetryVariations = ::loadVariationsFor,
        onAdjustVariationStock = { product, variation, newQty ->
            val key = "v:${product.id}:${variation.id}"
            val attrLabel = variation.attributesSummary.ifBlank { "#${variation.id}" }
            val update = buildPendingStockUpdateOrNull(
                productId = product.id,
                variationId = variation.id,
                savedManageStock = variation.manageStock,
                savedQty = variation.stockQuantity,
                newQty = newQty,
                label = "${product.name} — $attrLabel",
            )
            if (update == null) pendingBatchChanges.remove(key) else pendingBatchChanges[key] = update
        },
        onOpenReview = { showReviewDialog = true },
        onRequestDiscard = { showDiscardDialog = true },
        onApplyBatch = applyBatch,
        onLoadMore = { viewModel.loadProducts(page = productsState.page + 1, refresh = false) },
    )

    if (showReviewDialog) {
        ReviewPendingChangesDialog(
            rows = reviewRows,
            isFa = isFa,
            canApply = isOnline && canWrite && store != null,
            isApplying = isApplyingBatch,
            onRemoveItem = { key -> pendingBatchChanges.remove(key) },
            onApply = {
                showReviewDialog = false
                applyBatch()
            },
            onDismiss = { showReviewDialog = false },
        )
    }

    if (showDiscardDialog) {
        DiscardPendingChangesDialog(
            pendingCount = pendingBatchChanges.size,
            isFa = isFa,
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                pendingBatchChanges.clear()
                batchFailureReport = null
            },
        )
    }

    batchFailureReport?.let { report ->
        BatchFailureReportDialog(
            report = report,
            isFa = isFa,
            canRetry = isOnline && canWrite && pendingBatchChanges.isNotEmpty() && !isApplyingBatch,
            onRetryFailed = {
                batchFailureReport = null
                applyBatch()
            },
            onDismiss = { batchFailureReport = null },
        )
    }

    if (showScanner) {
        BarcodeScannerDialog(
            isFa = isFa,
            onDismiss = { showScanner = false },
            onCodeDetected = { code ->
                showScanner = false
                skuSearch = code
                viewModel.emitMessage(if (isFa) "بارکد خوانده شد: $code" else "Scanned: $code")
            },
        )
    }
}
