package com.example.feature.inventory

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.AppResult
import com.example.core.designsystem.*
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.BatchStockUpdateResult
import com.example.domain.model.ProductVariation
import com.example.domain.model.StockUpdateItem
import com.example.ui.WooAppViewModel
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.StatusCompleted
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val scope = rememberCoroutineScope()

    var skuSearch by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("all") } // all, instock, low, out
    var showScanner by remember { mutableStateOf(false) }
    var isApplyingBatch by remember { mutableStateOf(false) }
    var batchFailureReport by remember { mutableStateOf<BatchStockUpdateResult?>(null) }

    val pendingBatchChanges = remember { mutableStateMapOf<String, StockUpdateItem>() }
    var expandedProductIds by remember { mutableStateOf(setOf<Long>()) }
    val variationsByProduct = remember { mutableStateMapOf<Long, List<ProductVariation>>() }
    var variationLoadingIds by remember { mutableStateOf(setOf<Long>()) }
    val variationErrors = remember { mutableStateMapOf<Long, String>() }

    LaunchedEffect(store?.id) {
        pendingBatchChanges.clear()
        expandedProductIds = emptySet()
        variationsByProduct.clear()
        variationLoadingIds = emptySet()
        variationErrors.clear()
        batchFailureReport = null
        isApplyingBatch = false
    }

    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)

    fun loadVariationsFor(productId: Long) {
        val active = store ?: return
        if (productId in variationLoadingIds) return
        variationLoadingIds = variationLoadingIds + productId
        variationErrors.remove(productId)
        scope.launch {
            val res = viewModel.container.repository.getVariations(active, productId)
            if (store?.id == active.id) {
                when (res) {
                    is AppResult.Success -> {
                        variationsByProduct[productId] = res.data
                        variationErrors.remove(productId)
                    }
                    is AppResult.Error -> {
                        variationErrors[productId] = res.error.message(settings.language)
                    }
                }
                variationLoadingIds = variationLoadingIds - productId
            }
        }
    }

    val applyBatch: () -> Unit = {
        val active = store
        if (active != null && !isApplyingBatch && pendingBatchChanges.isNotEmpty()) {
            val snapshotItems = pendingBatchChanges.values.toList()
            isApplyingBatch = true
            scope.launch {
                val res = viewModel.container.repository.batchUpdateStock(
                    store = active,
                    items = snapshotItems,
                    language = settings.language,
                )
                isApplyingBatch = false
                if (store?.id != active.id) return@launch
                when (res) {
                    is AppResult.Success -> {
                        val report = res.data
                        val succeededItems = snapshotItems.filter { it.key in report.succeededKeys }
                        val anySimpleSucceeded = succeededItems.any { !it.isVariation }
                        val succeededVariationProductIds = succeededItems
                            .filter { it.isVariation }
                            .map { it.productId }
                            .toSet()

                        report.succeededKeys.forEach { key -> pendingBatchChanges.remove(key) }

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
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) showScanner = true
        else viewModel.emitMessage(if (isFa) "مجوز دوربین برای اسکن بارکد لازم است." else "Camera permission is required to scan barcodes.")
    }

    val filteredProducts = remember(productsState.items, skuSearch, filterMode, settings.lowStockThreshold) {
        productsState.items.filter { p ->
            val matchSearch = skuSearch.isBlank() ||
                p.sku.contains(skuSearch, ignoreCase = true) ||
                p.name.contains(skuSearch, ignoreCase = true)
            val qty = p.stockQuantity
            val matchFilter = when (filterMode) {
                "instock" -> p.stockStatus == "instock"
                "low" -> p.manageStock && qty != null && qty in 1..settings.lowStockThreshold
                "out" -> p.stockStatus == "outofstock" || (p.manageStock && qty == 0)
                else -> true
            }
            matchSearch && matchFilter
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.moreInventory) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.testTag("scan_barcode_button"),
                    ) {
                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = if (isFa) "اسکن بارکد" else "Scan barcode")
                    }
                },
            )
        },
        bottomBar = {
            if (pendingBatchChanges.isNotEmpty() && isOnline) {
                val barFontScale = LocalDensity.current.fontScale
                val batchLabel = if (isFa) {
                    "${num(pendingBatchChanges.size)} تغییر گروهی آماده ارسال"
                } else {
                    "${pendingBatchChanges.size} batch changes ready"
                }
                Surface(tonalElevation = 3.dp, shadowElevation = 4.dp) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        val buttonContent: @Composable () -> Unit = {
                            if (isApplyingBatch) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            SingleLineLabel(
                                if (isApplyingBatch) {
                                    if (isFa) "در حال ثبت..." else "Applying..."
                                } else {
                                    if (isFa) "ثبت گروهی" else "Apply Batch"
                                }
                            )
                        }
                        if (shouldStackRow(maxWidth, barFontScale, 320f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(text = batchLabel, style = MaterialTheme.typography.titleSmall)
                                Button(
                                    onClick = applyBatch,
                                    enabled = !isApplyingBatch,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("inventory_apply_batch_button"),
                                ) {
                                    buttonContent()
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = batchLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(10.dp))
                                Button(
                                    onClick = applyBatch,
                                    enabled = !isApplyingBatch,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("inventory_apply_batch_button"),
                                ) {
                                    buttonContent()
                                }
                            }
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 960.dp)
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = skuSearch,
                    onValueChange = { skuSearch = it },
                    placeholder = { Text(if (isFa) "جستجو یا اسکن SKU..." else "Search or scan SKU...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (skuSearch.isNotEmpty()) {
                            IconButton(onClick = { skuSearch = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("inventory_sku_search"),
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = filterMode == "all", onClick = { filterMode = "all" }, label = { SingleLineLabel(strings.all) }) }
                    item { FilterChip(selected = filterMode == "instock", onClick = { filterMode = "instock" }, label = { SingleLineLabel(if (isFa) "موجود" else "In Stock") }) }
                    item { FilterChip(selected = filterMode == "low", onClick = { filterMode = "low" }, label = { SingleLineLabel(strings.lowStock) }) }
                    item { FilterChip(selected = filterMode == "out", onClick = { filterMode = "out" }, label = { SingleLineLabel(strings.outOfStock) }) }
                }
                Spacer(Modifier.height(10.dp))

                if (filteredProducts.isEmpty()) {
                    EmptyStateView(
                        title = if (isFa) "محصولی در این فیلتر نیست" else "No matching inventory items",
                        subtitle = if (isFa) "فیلتر انبار یا SKU جستجو را بررسی کنید." else "Adjust the inventory filter or SKU search.",
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(filteredProducts, key = { it.id }) { p ->
                            val isVariable = p.type == "variable" || p.variations.isNotEmpty()
                            val productKey = "p:${p.id}"
                            val pendingProduct = pendingBatchChanges[productKey]
                            val displayedQty = pendingProduct?.stockQuantity ?: (p.stockQuantity ?: 0)
                            val displayedStatus = if (pendingProduct != null) {
                                if (displayedQty > 0) "instock" else "outofstock"
                            } else p.stockStatus
                            val itemFontScale = LocalDensity.current.fontScale
                            val isExpanded = p.id in expandedProductIds
                            val isVarLoading = p.id in variationLoadingIds
                            val varError = variationErrors[p.id]
                            val rawVariations = variationsByProduct[p.id].orEmpty()
                            val filteredVariations = remember(rawVariations, skuSearch, filterMode, settings.lowStockThreshold) {
                                rawVariations.filter { v ->
                                    val matchSearch = skuSearch.isBlank() ||
                                        v.sku.contains(skuSearch, ignoreCase = true) ||
                                        v.attributesSummary.contains(skuSearch, ignoreCase = true) ||
                                        p.name.contains(skuSearch, ignoreCase = true)
                                    val vQty = v.stockQuantity
                                    val matchFilter = when (filterMode) {
                                        "instock" -> v.stockStatus == "instock"
                                        "low" -> v.manageStock && vQty != null && vQty in 1..settings.lowStockThreshold
                                        "out" -> v.stockStatus == "outofstock" || (v.manageStock && vQty == 0)
                                        else -> true
                                    }
                                    matchSearch && matchFilter
                                }
                            }

                            WooCard {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                        val stackStepper = shouldStackRow(maxWidth, itemFontScale, 320f)
                                        val infoCol: @Composable (Modifier) -> Unit = { m ->
                                            Column(modifier = m, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2)
                                                Text("SKU: ${p.sku.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                StockStatusBadge(displayedStatus, isFa, displayedQty)
                                            }
                                        }
                                        val stepperRow: @Composable () -> Unit = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        val newQty = (displayedQty - 1).coerceAtLeast(0)
                                                        pendingBatchChanges[productKey] = StockUpdateItem(
                                                            productId = p.id,
                                                            manageStock = true,
                                                            stockQuantity = newQty,
                                                            label = p.name,
                                                        )
                                                    },
                                                    enabled = isOnline && store?.canWrite != false && !isApplyingBatch,
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.RemoveCircleOutline,
                                                        contentDescription = if (isFa) "کاهش موجودی" else "Decrease stock",
                                                    )
                                                }
                                                Text(
                                                    text = num(displayedQty),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val newQty = displayedQty + 1
                                                        pendingBatchChanges[productKey] = StockUpdateItem(
                                                            productId = p.id,
                                                            manageStock = true,
                                                            stockQuantity = newQty,
                                                            label = p.name,
                                                        )
                                                    },
                                                    enabled = isOnline && store?.canWrite != false && !isApplyingBatch,
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.AddCircleOutline,
                                                        contentDescription = if (isFa) "افزایش موجودی" else "Increase stock",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            }
                                        }
                                        if (stackStepper) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                infoCol(Modifier.fillMaxWidth())
                                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                                    stepperRow()
                                                }
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                infoCol(Modifier.weight(1f))
                                                stepperRow()
                                            }
                                        }
                                    }

                                    if (isVariable) {
                                        Spacer(Modifier.height(6.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                        val varCount = rawVariations.size.takeIf { it > 0 } ?: p.variations.size
                                        TextButton(
                                            onClick = {
                                                if (isExpanded) {
                                                    expandedProductIds = expandedProductIds - p.id
                                                } else {
                                                    expandedProductIds = expandedProductIds + p.id
                                                    if (p.id !in variationsByProduct) {
                                                        loadVariationsFor(p.id)
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("inventory_expand_variations_${p.id}"),
                                        ) {
                                            Icon(
                                                imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            SingleLineLabel(
                                                text = if (isFa) {
                                                    if (varCount > 0) "تنوع‌ها (${num(varCount)})" else "تنوع‌ها"
                                                } else {
                                                    if (varCount > 0) "Variations ($varCount)" else "Variations"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }

                                        if (isExpanded) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                when {
                                                    isVarLoading -> {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(vertical = 8.dp),
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                            Text(
                                                                text = if (isFa) "در حال دریافت تنوع‌ها..." else "Loading variations...",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                    }
                                                    varError != null -> {
                                                        Surface(
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = CrimsonError.copy(alpha = 0.08f),
                                                            modifier = Modifier.fillMaxWidth(),
                                                        ) {
                                                            Column(
                                                                modifier = Modifier.padding(10.dp),
                                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                            ) {
                                                                Text(
                                                                    text = varError,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = CrimsonError,
                                                                )
                                                                OutlinedButton(
                                                                    onClick = { loadVariationsFor(p.id) },
                                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                                ) {
                                                                    SingleLineLabel(strings.retry)
                                                                }
                                                            }
                                                        }
                                                    }
                                                    filteredVariations.isEmpty() -> {
                                                        Text(
                                                            text = if (isFa) "تنوع مطابقی یافت نشد." else "No matching variations found.",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(vertical = 4.dp),
                                                        )
                                                    }
                                                    else -> {
                                                        filteredVariations.forEach { v ->
                                                            val varKey = "v:${p.id}:${v.id}"
                                                            val pendingVar = pendingBatchChanges[varKey]
                                                            val vQty = pendingVar?.stockQuantity ?: (v.stockQuantity ?: 0)
                                                            val vStatus = if (pendingVar != null) {
                                                                if (vQty > 0) "instock" else "outofstock"
                                                            } else v.stockStatus
                                                            val attrLabel = v.attributesSummary.ifBlank { "#${v.id}" }

                                                            Surface(
                                                                shape = RoundedCornerShape(10.dp),
                                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                                                modifier = Modifier.fillMaxWidth(),
                                                            ) {
                                                                BoxWithConstraints(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                                ) {
                                                                    val stackVar = shouldStackRow(maxWidth, itemFontScale, 300f)
                                                                    val vInfo: @Composable (Modifier) -> Unit = { m ->
                                                                        Column(modifier = m, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                                            Text(
                                                                                text = attrLabel,
                                                                                style = MaterialTheme.typography.bodyMedium,
                                                                                fontWeight = FontWeight.SemiBold,
                                                                                maxLines = 2,
                                                                                overflow = TextOverflow.Ellipsis,
                                                                            )
                                                                            Text(
                                                                                text = "SKU: ${v.sku.ifBlank { "-" }}",
                                                                                style = MaterialTheme.typography.labelSmall,
                                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                            )
                                                                            StockStatusBadge(vStatus, isFa, vQty)
                                                                        }
                                                                    }
                                                                    val vStepper: @Composable () -> Unit = {
                                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                                            IconButton(
                                                                                onClick = {
                                                                                    val newQty = (vQty - 1).coerceAtLeast(0)
                                                                                    pendingBatchChanges[varKey] = StockUpdateItem(
                                                                                        productId = p.id,
                                                                                        variationId = v.id,
                                                                                        manageStock = true,
                                                                                        stockQuantity = newQty,
                                                                                        label = "${p.name} — $attrLabel",
                                                                                    )
                                                                                },
                                                                                enabled = isOnline && store?.canWrite != false && !isApplyingBatch,
                                                                            ) {
                                                                                Icon(
                                                                                    Icons.Outlined.RemoveCircleOutline,
                                                                                    contentDescription = if (isFa) "کاهش موجودی تنوع" else "Decrease variation stock",
                                                                                )
                                                                            }
                                                                            Text(
                                                                                text = num(vQty),
                                                                                style = MaterialTheme.typography.titleSmall,
                                                                                fontWeight = FontWeight.Bold,
                                                                            )
                                                                            IconButton(
                                                                                onClick = {
                                                                                    val newQty = vQty + 1
                                                                                    pendingBatchChanges[varKey] = StockUpdateItem(
                                                                                        productId = p.id,
                                                                                        variationId = v.id,
                                                                                        manageStock = true,
                                                                                        stockQuantity = newQty,
                                                                                        label = "${p.name} — $attrLabel",
                                                                                    )
                                                                                },
                                                                                enabled = isOnline && store?.canWrite != false && !isApplyingBatch,
                                                                            ) {
                                                                                Icon(
                                                                                    Icons.Outlined.AddCircleOutline,
                                                                                    contentDescription = if (isFa) "افزایش موجودی تنوع" else "Increase variation stock",
                                                                                    tint = MaterialTheme.colorScheme.primary,
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                    if (stackVar) {
                                                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                            vInfo(Modifier.fillMaxWidth())
                                                                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                                                                vStepper()
                                                                            }
                                                                        }
                                                                    } else {
                                                                        Row(
                                                                            modifier = Modifier.fillMaxWidth(),
                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                                        ) {
                                                                            vInfo(Modifier.weight(1f))
                                                                            vStepper()
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (productsState.page < productsState.totalPages) {
                            item {
                                OutlinedButton(
                                    onClick = { viewModel.loadProducts(page = productsState.page + 1, refresh = false) },
                                    enabled = !productsState.isLoadingMore && isOnline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("inventory_load_more_button"),
                                ) {
                                    if (productsState.isLoadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    SingleLineLabel(if (isFa) "بارگذاری بیشتر" else "Load More")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    batchFailureReport?.let { report ->
        ResponsiveFormDialog(
            onDismissRequest = { batchFailureReport = null },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = AmberTertiary,
                    modifier = Modifier.size(28.dp),
                )
            },
            title = {
                Text(
                    text = if (isFa) "گزارش خطای ثبت گروهی" else "Batch Update Report",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (isFa) "موفق: ${num(report.succeededCount)}" else "Succeeded: ${report.succeededCount}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusCompleted,
                        )
                        Text(
                            text = if (isFa) "ناموفق: ${num(report.failedCount)}" else "Failed: ${report.failedCount}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = CrimsonError,
                        )
                    }
                    if (report.chunksAttempted > 1) {
                        Text(
                            text = if (isFa) {
                                "تعداد بسته‌های ارسالی: ${num(report.chunksAttempted)} (ناموفق: ${num(report.chunksFailed)})"
                            } else {
                                "Batches attempted: ${report.chunksAttempted} (failed: ${report.chunksFailed})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    report.failures.forEach { failure ->
                        val idLabel = if (failure.variationId != null) {
                            "#${failure.productId} / #${failure.variationId}"
                        } else {
                            "#${failure.productId}"
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CrimsonError.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = failure.label.ifBlank { idLabel },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (failure.label.isNotBlank()) "$idLabel • ${failure.reason}" else failure.reason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonError,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { btnModifier ->
                Button(
                    onClick = {
                        batchFailureReport = null
                        applyBatch()
                    },
                    enabled = isOnline && pendingBatchChanges.isNotEmpty() && !isApplyingBatch,
                    modifier = btnModifier
                        .heightIn(min = 48.dp)
                        .testTag("inventory_retry_failed_button"),
                ) {
                    SingleLineLabel(if (isFa) "تلاش مجدد ناموفق‌ها" else "Retry Failed")
                }
            },
            dismissButton = { btnModifier ->
                TextButton(
                    onClick = { batchFailureReport = null },
                    modifier = btnModifier.heightIn(min = 48.dp),
                ) {
                    SingleLineLabel(if (isFa) "بستن" else "Close")
                }
            },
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

@Composable
private fun BarcodeScannerDialog(
    isFa: Boolean,
    onDismiss: () -> Unit,
    onCodeDetected: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    var alreadyDetected by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isFa) "اسکن بارکد محصول (SKU)" else "Scan Product Barcode",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)),
            ) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val providerFuture = ProcessCameraProvider.getInstance(ctx)
                        providerFuture.addListener({
                            val provider = providerFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val reader = MultiFormatReader()
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { imgAnalysis ->
                                    imgAnalysis.setAnalyzer(executor) { imageProxy: ImageProxy ->
                                        if (!alreadyDetected) {
                                            val result = decodeBarcode(reader, imageProxy)
                                            if (result != null) {
                                                alreadyDetected = true
                                                ContextCompat.getMainExecutor(context).execute {
                                                    onCodeDetected(result)
                                                }
                                            }
                                        }
                                        imageProxy.close()
                                    }
                                }
                            runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis,
                                )
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        confirmButton = { btnModifier ->
            TextButton(onClick = onDismiss, modifier = btnModifier) {
                SingleLineLabel(if (isFa) "بستن" else "Close")
            }
        },
    )
}

private fun decodeBarcode(reader: MultiFormatReader, imageProxy: ImageProxy): String? {
    val buffer = imageProxy.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val source = PlanarYUVLuminanceSource(
        bytes,
        imageProxy.width,
        imageProxy.height,
        0,
        0,
        imageProxy.width,
        imageProxy.height,
        false,
    )
    return runCatching {
        reader.decode(BinaryBitmap(HybridBinarizer(source))).text
    }.getOrNull().also { reader.reset() }
}
