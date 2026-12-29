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
import com.example.ui.WooAppViewModel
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
    val pendingBatchChanges = remember { mutableStateMapOf<Long, Int>() }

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
                    "${PersianNumbers.formatDigits(pendingBatchChanges.size.toString(), true)} تغییر گروهی آماده ارسال"
                } else {
                    "${pendingBatchChanges.size} batch changes ready"
                }
                val applyBatch: () -> Unit = {
                    val active = store
                    if (active != null) {
                        scope.launch {
                            val updates = pendingBatchChanges.map { (id, qty) ->
                                mapOf(
                                    "id" to id,
                                    "manage_stock" to true,
                                    "stock_quantity" to qty,
                                    "stock_status" to if (qty > 0) "instock" else "outofstock",
                                )
                            }
                            when (val res = viewModel.container.repository.batchUpdateStock(active, updates)) {
                                is AppResult.Success -> {
                                    viewModel.emitMessage(
                                        if (isFa) "${res.data} محصول با موفقیت به‌روزرسانی شد." else "${res.data} products updated."
                                    )
                                    pendingBatchChanges.clear()
                                    viewModel.loadProducts(page = 1, refresh = true)
                                }
                                is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                            }
                        }
                    }
                }
                Surface(tonalElevation = 3.dp, shadowElevation = 4.dp) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (shouldStackRow(maxWidth, barFontScale, 320f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(text = batchLabel, style = MaterialTheme.typography.titleSmall)
                                Button(
                                    onClick = applyBatch,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    SingleLineLabel(if (isFa) "ثبت گروهی" else "Apply Batch")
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
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    SingleLineLabel(if (isFa) "ثبت گروهی" else "Apply Batch")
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
                        val displayedQty = pendingBatchChanges[p.id] ?: (p.stockQuantity ?: 0)
                        val itemFontScale = LocalDensity.current.fontScale
                        WooCard {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                val stackStepper = shouldStackRow(maxWidth, itemFontScale, 320f)
                                val infoCol: @Composable (Modifier) -> Unit = { m ->
                                    Column(modifier = m, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2)
                                        Text("SKU: ${p.sku.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        StockStatusBadge(p.stockStatus, isFa, displayedQty)
                                    }
                                }
                                val stepperRow: @Composable () -> Unit = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { pendingBatchChanges[p.id] = (displayedQty - 1).coerceAtLeast(0) },
                                            enabled = isOnline && store?.canWrite != false,
                                        ) {
                                            Icon(Icons.Outlined.RemoveCircleOutline, contentDescription = null)
                                        }
                                        Text(
                                            text = PersianNumbers.formatDigits(displayedQty.toString(), isFa),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        IconButton(
                                            onClick = { pendingBatchChanges[p.id] = displayedQty + 1 },
                                            enabled = isOnline && store?.canWrite != false,
                                        ) {
                                            Icon(Icons.Outlined.AddCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
                        }
                    }
                }
            }
        }
        }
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
