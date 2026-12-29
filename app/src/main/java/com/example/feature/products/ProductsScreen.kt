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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    viewModel: WooAppViewModel,
    onOpenProduct: (Long) -> Unit,
    onCreateProduct: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.productsState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val currency = store?.currencyCode ?: "IRR"
    val productsListState = rememberLazyListState()

    LaunchedEffect(store?.id) {
        viewModel.ensureCategoriesLoaded()
    }

    Scaffold(
        floatingActionButton = {
            if (isOnline && store?.canWrite != false) {
                ExtendedFloatingActionButton(
                    onClick = onCreateProduct,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { SingleLineLabel(if (isFa) "محصول جدید" else "New Product") },
                    modifier = Modifier.testTag("create_product_fab"),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.loadProducts(page = 1, refresh = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.navProducts,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            val nextDir = if (state.sortDir == "desc") "asc" else "desc"
                            viewModel.updateProductFilters(sortDir = nextDir)
                        }) {
                            Icon(Icons.Outlined.SwapVert, contentDescription = null)
                        }
                    }

                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = { viewModel.updateProductSearch(it) },
                        placeholder = { Text(if (isFa) "جستجو نام محصول یا SKU..." else "Search product name or SKU...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateProductSearch("") }) {
                                    Icon(Icons.Outlined.Close, contentDescription = null)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("products_search_input"),
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = state.stockFilter.isEmpty() && state.statusFilter == "any",
                                onClick = { viewModel.updateProductFilters(status = "any", stock = "", categoryId = null) },
                                label = { SingleLineLabel(strings.all) },
                            )
                        }
                        item {
                            FilterChip(
                                selected = state.stockFilter == "instock",
                                onClick = { viewModel.updateProductFilters(stock = "instock") },
                                label = { SingleLineLabel(if (isFa) "موجود" else "In Stock") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = state.stockFilter == "outofstock",
                                onClick = { viewModel.updateProductFilters(stock = "outofstock") },
                                label = { SingleLineLabel(strings.outOfStock) },
                            )
                        }
                        item {
                            FilterChip(
                                selected = state.statusFilter == "draft",
                                onClick = { viewModel.updateProductFilters(status = "draft") },
                                label = { SingleLineLabel(if (isFa) "پیش‌نویس" else "Draft") },
                            )
                        }
                        items(categories.take(10)) { cat ->
                            FilterChip(
                                selected = state.categoryFilter == cat.id,
                                onClick = {
                                    viewModel.updateProductFilters(
                                        categoryId = if (state.categoryFilter == cat.id) null else cat.id
                                    )
                                },
                                label = { SingleLineLabel(cat.name) },
                            )
                        }
                    }

                    val lastProductsLabel = remember(state.lastUpdatedAt, settings.calendarType, settings.language) {
                        if (state.lastUpdatedAt > 0L) {
                            com.example.core.localization.JalaliCalendar.formatTimestamp(
                                state.lastUpdatedAt,
                                calendarType = settings.calendarType,
                                language = settings.language,
                            )
                        } else null
                    }
                    if (!isOnline) {
                        OfflineBanner(lastSyncLabel = lastProductsLabel)
                    } else if (!lastProductsLabel.isNullOrBlank()) {
                        Text(
                            text = if (isFa) "آخرین بروزرسانی: $lastProductsLabel" else "Updated: $lastProductsLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                when {
                    state.isLoading -> {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            repeat(5) { SkeletonBox(heightDp = 96) }
                        }
                    }
                    state.error != null && state.items.isEmpty() -> {
                        val err = state.error!!
                        ErrorStateView(
                            title = if (isFa) "خطا در دریافت محصولات" else "Failed to load products",
                            message = err.message(settings.language),
                            hint = err.hint(settings.language),
                            onRetry = { viewModel.loadProducts(page = 1, refresh = true) },
                        )
                    }
                    state.items.isEmpty() -> {
                        EmptyStateView(
                            title = if (isFa) "محصولی یافت نشد" else "No products found",
                            subtitle = if (isFa) "اولین محصول را ایجاد کنید یا فیلترها را تغییر دهید." else "Create a product or adjust filters.",
                        )
                    }
                    else -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val columns = when {
                                maxWidth >= 1040.dp -> 3
                                maxWidth >= 620.dp -> 2
                                else -> 1
                            }
                            LazyColumn(
                                state = productsListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 1280.dp)
                                    .align(Alignment.Center),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (columns > 1) {
                                    items(state.items.chunked(columns), key = { row -> row.joinToString("_") { it.id.toString() } }) { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            row.forEach { product ->
                                                Box(modifier = Modifier.weight(1f)) {
                                                    ProductRowCard(
                                                        product = product,
                                                        currency = currency,
                                                        toToman = settings.convertIrrToToman,
                                                        language = settings.language,
                                                        onClick = { onOpenProduct(product.id) },
                                                    )
                                                }
                                            }
                                            repeat(columns - row.size) {
                                                Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }
                                } else {
                                    items(state.items, key = { it.id }) { product ->
                                        ProductRowCard(
                                            product = product,
                                            currency = currency,
                                            toToman = settings.convertIrrToToman,
                                            language = settings.language,
                                            onClick = { onOpenProduct(product.id) },
                                        )
                                    }
                                }
                                if (state.page < state.totalPages) {
                                    item {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (state.isLoadingMore) {
                                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                            } else {
                                                OutlinedButton(
                                                    onClick = { viewModel.loadProducts(page = state.page + 1) },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                ) {
                                                    SingleLineLabel(if (isFa) "محصولات بیشتر" else "Load More")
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductRowCard(
    product: Product,
    currency: String,
    toToman: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
) {
    val isFa = language == AppLanguage.FA
    val fontScale = LocalDensity.current.fontScale
    val priceText = CurrencyFormatter.formatRaw(
        product.price.ifBlank { product.regularPrice },
        currency,
        toToman,
        language,
    )
    val soldText = if (product.totalSales > 0) {
        if (isFa) "${PersianNumbers.formatDigits(product.totalSales.toString(), true)} فروش"
        else "${product.totalSales} sold"
    } else null
    WooCard(
        onClick = onClick,
        modifier = Modifier.testTag("product_card_${product.id}"),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            val stackPrice = shouldStackRow(maxWidth, fontScale, 330f)
            val mainRow: @Composable (Modifier) -> Unit = { m ->
                Row(
                    modifier = m,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (product.primaryImageUrl.isNotBlank()) {
                            AsyncImage(
                                model = product.primaryImageUrl,
                                contentDescription = product.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Icon(
                                Icons.Outlined.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            StockStatusBadge(
                                stockStatus = product.stockStatus,
                                isFa = isFa,
                                quantity = if (product.manageStock) product.stockQuantity else null,
                            )
                            if (product.type != "simple") {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    SingleLineLabel(
                                        text = product.type,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            if (product.status != "publish") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    SingleLineLabel(
                                        text = product.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        if (product.sku.isNotBlank()) {
                            Text(
                                text = "SKU: ${product.sku}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (stackPrice) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    mainRow(Modifier.fillMaxWidth())
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 76.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = priceText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (soldText != null) {
                            Text(
                                text = soldText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    mainRow(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = priceText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (soldText != null) {
                            Text(
                                text = soldText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val scope = rememberCoroutineScope()
    val isNew = productId == null || productId == 0L

    var isLoading by remember { mutableStateOf(!isNew) }
    var loadError by remember { mutableStateOf<com.example.core.common.AppError?>(null) }
    var loadedSuccessfully by remember { mutableStateOf(isNew) }
    var retryToken by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddImageUrlDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Editable fields
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("simple") }
    var status by remember { mutableStateOf("publish") }
    var regularPrice by remember { mutableStateOf("") }
    var salePrice by remember { mutableStateOf("") }
    var saleFrom by remember { mutableStateOf("") }
    var saleTo by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var manageStock by remember { mutableStateOf(false) }
    var stockQty by remember { mutableStateOf("") }
    var stockStatus by remember { mutableStateOf("instock") }
    var backorders by remember { mutableStateOf("no") }
    var shortDesc by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var length by remember { mutableStateOf("") }
    var width by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var virtual by remember { mutableStateOf(false) }
    var downloadable by remember { mutableStateOf(false) }
    var externalUrl by remember { mutableStateOf("") }
    var buttonText by remember { mutableStateOf("") }
    var selectedCategoryIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var images by remember { mutableStateOf<List<ProductImage>>(emptyList()) }
    var variations by remember { mutableStateOf<List<ProductVariation>>(emptyList()) }
    var showAddVariationDialog by remember { mutableStateOf(false) }

    fun handleLocalImageUpload(uri: Uri) {
        val active = store ?: return
        if (!active.canUploadWpMedia) {
            viewModel.emitMessage(
                if (isFa) "برای آپلود مستقیم تصویر، WordPress Application Password را در تنظیمات فروشگاه ثبت کنید."
                else "Configure WordPress Application Password in store settings for direct media upload."
            )
            return
        }
        scope.launch {
            isUploadingMedia = true
            val compressed = ExternalActions.compressImageToJpeg(context, uri)
            if (compressed == null) {
                viewModel.emitMessage(if (isFa) "خطا در فشرده‌سازی تصویر." else "Failed to compress image.")
                isUploadingMedia = false
                return@launch
            }
            when (val res = viewModel.container.repository.uploadImageToWordPress(active, compressed, "product_${System.currentTimeMillis()}.jpg")) {
                is AppResult.Success -> {
                    images = images + res.data
                    viewModel.emitMessage(if (isFa) "تصویر با موفقیت آپلود شد." else "Image uploaded.")
                }
                is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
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
        if (!isNew && productId != null) {
            loadError = null
            isLoading = true
            fun applyProduct(p: Product) {
                name = p.name
                type = p.type
                status = p.status
                regularPrice = p.regularPrice
                salePrice = p.salePrice
                saleFrom = p.dateOnSaleFrom.orEmpty()
                saleTo = p.dateOnSaleTo.orEmpty()
                sku = p.sku
                manageStock = p.manageStock
                stockQty = p.stockQuantity?.toString().orEmpty()
                stockStatus = p.stockStatus
                backorders = p.backorders
                shortDesc = p.shortDescription
                desc = p.description
                weight = p.weight
                length = p.length
                width = p.width
                height = p.height
                virtual = p.virtual
                downloadable = p.downloadable
                externalUrl = p.externalUrl
                buttonText = p.buttonText
                selectedCategoryIds = p.categories.map { it.id }.toSet()
                images = p.images
                loadedSuccessfully = true
            }
            // Show cached product immediately when arriving from a notification deep link or offline.
            viewModel.container.repository.getCachedProduct(active.id, productId)?.let { cached ->
                applyProduct(cached)
                isLoading = false
            }
            when (val res = viewModel.container.repository.getProduct(active, productId)) {
                is AppResult.Success -> {
                    val p = res.data
                    applyProduct(p)
                    loadError = null
                    if (p.type == "variable") {
                        when (val varRes = viewModel.container.repository.getVariations(active, p.id)) {
                            is AppResult.Success -> variations = varRes.data
                            is AppResult.Error -> Unit
                        }
                    }
                }
                is AppResult.Error -> {
                    loadError = res.error
                    if (!loadedSuccessfully) {
                        viewModel.emitMessage(res.error.message(settings.language))
                    }
                }
            }
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isNew) (if (isFa) "ایجاد محصول جدید" else "New Product")
                        else (if (isFa) "ویرایش محصول" else "Edit Product")
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (!isNew && isOnline && store?.canWrite != false) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = CrimsonError)
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (isLoading) {
            Column(modifier = Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(4) { SkeletonBox(heightDp = 90) }
            }
            return@Scaffold
        }
        if (!isNew && !loadedSuccessfully && loadError != null) {
            val err = loadError!!
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                ErrorStateView(
                    title = if (err.httpCode == 404) {
                        if (isFa) "محصول حذف شده یا یافت نشد" else "Product deleted or not found"
                    } else {
                        if (isFa) "خطا در بارگذاری محصول" else "Failed to load product"
                    },
                    message = err.message(settings.language),
                    hint = err.hint(settings.language),
                    onRetry = { retryToken++ },
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Basic Info
            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = if (isFa) "اطلاعات پایه" else "Basic Info")
                        OutlinedTextField(name, { name = it }, label = { Text(if (isFa) "نام محصول" else "Product name") }, modifier = Modifier.fillMaxWidth().testTag("product_name_input"))
                        Text(if (isFa) "نوع محصول" else "Product Type", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("simple", "variable", "grouped", "external")) { t ->
                                FilterChip(selected = type == t, onClick = { type = t }, label = { SingleLineLabel(t) })
                            }
                        }
                        Text(if (isFa) "وضعیت انتشار" else "Publish Status", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("publish", "draft", "pending", "private")) { st ->
                                FilterChip(selected = status == st, onClick = { status = st }, label = { SingleLineLabel(st) })
                            }
                        }
                        OutlinedTextField(sku, { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Pricing
            item {
                val fontScale = LocalDensity.current.fontScale
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = if (isFa) "قیمت‌گذاری و فروش ویژه" else "Pricing & Sale")
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            if (shouldStackPair(maxWidth, fontScale, 340f)) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        regularPrice, { regularPrice = it },
                                        label = { Text(if (isFa) "قیمت اصلی" else "Regular Price") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        salePrice, { salePrice = it },
                                        label = { Text(if (isFa) "قیمت ویژه" else "Sale Price") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        regularPrice, { regularPrice = it },
                                        label = { Text(if (isFa) "قیمت اصلی" else "Regular Price") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        salePrice, { salePrice = it },
                                        label = { Text(if (isFa) "قیمت ویژه" else "Sale Price") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            if (shouldStackPair(maxWidth, fontScale, 340f)) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        saleFrom, { saleFrom = it },
                                        label = { Text(if (isFa) "شروع (YYYY-MM-DD)" else "Sale From") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        saleTo, { saleTo = it },
                                        label = { Text(if (isFa) "پایان (YYYY-MM-DD)" else "Sale To") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        saleFrom, { saleFrom = it },
                                        label = { Text(if (isFa) "شروع (YYYY-MM-DD)" else "Sale From") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        saleTo, { saleTo = it },
                                        label = { Text(if (isFa) "پایان (YYYY-MM-DD)" else "Sale To") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Inventory
            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = if (isFa) "مدیریت موجودی" else "Inventory")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (isFa) "مدیریت دقیق تعداد موجودی" else "Manage Stock Quantity",
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Switch(checked = manageStock, onCheckedChange = { manageStock = it })
                        }
                        if (manageStock) {
                            OutlinedTextField(
                                stockQty, { stockQty = it },
                                label = { Text(if (isFa) "تعداد موجودی" else "Stock Quantity") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text(if (isFa) "وضعیت موجودی" else "Stock Status", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("instock", "outofstock", "onbackorder")) { s ->
                                FilterChip(selected = stockStatus == s, onClick = { stockStatus = s }, label = { SingleLineLabel(s) })
                            }
                        }
                        Text(if (isFa) "پیش‌فروش (Backorders)" else "Backorders", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("no", "notify", "yes")) { b ->
                                FilterChip(selected = backorders == b, onClick = { backorders = b }, label = { SingleLineLabel(b) })
                            }
                        }
                    }
                }
            }

            // Media gallery
            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = if (isFa) "تصاویر و گالری محصول" else "Media Gallery")
                        if (store?.canUploadWpMedia != true) {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    text = if (isFa) {
                                        "آپلود مستقیم فایل از گالری/دوربین نیازمند WordPress Application Password است. همچنان می‌توانید تصویر را با URL یا شناسه رسانه اضافه کنید."
                                    } else {
                                        "Direct device upload requires a WordPress Application Password. You can still attach images by URL or Media ID."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        if (images.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(images.indices.toList()) { idx ->
                                    val img = images[idx]
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        AsyncImage(
                                            model = img.src,
                                            contentDescription = img.name,
                                            modifier = Modifier
                                                .size(84.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentScale = ContentScale.Crop,
                                        )
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    if (idx > 0) {
                                                        val list = images.toMutableList()
                                                        val tmp = list[idx - 1]
                                                        list[idx - 1] = list[idx]
                                                        list[idx] = tmp
                                                        images = list
                                                    }
                                                },
                                            ) {
                                                Icon(Icons.Outlined.ChevronLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    images = images.filterIndexed { i, _ -> i != idx }
                                                },
                                            ) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = CrimsonError, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (isUploadingMedia) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        val mediaFontScale = LocalDensity.current.fontScale
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val stackMediaButtons = shouldStackButtons(maxWidth, mediaFontScale, buttonCount = 3, minEffectivePerButtonDp = 112f)
                            val urlBtn: @Composable (Modifier) -> Unit = { m ->
                                OutlinedButton(
                                    onClick = { showAddImageUrlDialog = true },
                                    modifier = m.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    SingleLineLabel(if (isFa) "URL/شناسه" else "URL/ID")
                                }
                            }
                            val galleryBtn: @Composable (Modifier) -> Unit = { m ->
                                OutlinedButton(
                                    enabled = store?.canUploadWpMedia == true && isOnline,
                                    onClick = {
                                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = m.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    SingleLineLabel(if (isFa) "گالری" else "Gallery")
                                }
                            }
                            val cameraBtn: @Composable (Modifier) -> Unit = { m ->
                                OutlinedButton(
                                    enabled = store?.canUploadWpMedia == true && isOnline,
                                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = m.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    SingleLineLabel(if (isFa) "دوربین" else "Camera")
                                }
                            }
                            if (stackMediaButtons) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    urlBtn(Modifier.fillMaxWidth())
                                    galleryBtn(Modifier.fillMaxWidth())
                                    cameraBtn(Modifier.fillMaxWidth())
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    urlBtn(Modifier.weight(1f))
                                    galleryBtn(Modifier.weight(1f))
                                    cameraBtn(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Categories
            if (categories.isNotEmpty()) {
                item {
                    WooCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(title = strings.moreCategories)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(categories) { cat ->
                                    val selected = cat.id in selectedCategoryIds
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedCategoryIds = if (selected) selectedCategoryIds - cat.id else selectedCategoryIds + cat.id
                                        },
                                        label = { SingleLineLabel(cat.name) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Variations (for variable products)
            if (type == "variable" && !isNew && productId != null) {
                item {
                    WooCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = if (isFa) "متغیرها (Variations)" else "Variations",
                                actionText = if (isFa) "+ افزودن" else "+ Add",
                                onActionClick = { showAddVariationDialog = true },
                            )
                            if (variations.isEmpty()) {
                                Text(
                                    if (isFa) "هنوز متغیری ثبت نشده است." else "No variations yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                variations.forEach { v ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(v.attributesSummary.ifBlank { "#${v.id}" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Text(
                                                "SKU: ${v.sku.ifBlank { "-" }} • ${v.stockStatus} (${v.stockQuantity ?: "-"})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = {
                                            val active = store ?: return@IconButton
                                            scope.launch {
                                                when (val res = viewModel.container.repository.deleteVariation(active, productId, v.id)) {
                                                    is AppResult.Success -> variations = variations.filterNot { it.id == v.id }
                                                    is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                                                }
                                            }
                                        }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = CrimsonError)
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Descriptions, Dimensions, Flags
            item {
                WooCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = if (isFa) "توضیحات و مشخصات فنی" else "Descriptions & Shipping")
                        OutlinedTextField(shortDesc, { shortDesc = it }, label = { Text(if (isFa) "توضیح کوتاه" else "Short Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(desc, { desc = it }, label = { Text(if (isFa) "توضیح کامل" else "Full Description") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                        val dimFontScale = LocalDensity.current.fontScale
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val cols = dimensionFieldColumns(maxWidth, dimFontScale)
                            when (cols) {
                                4 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(weight, { weight = it }, label = { Text(if (isFa) "وزن" else "Weight") }, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedTextField(length, { length = it }, label = { Text(if (isFa) "طول" else "Length") }, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedTextField(width, { width = it }, label = { Text(if (isFa) "عرض" else "Width") }, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedTextField(height, { height = it }, label = { Text(if (isFa) "ارتفاع" else "Height") }, singleLine = true, modifier = Modifier.weight(1f))
                                }
                                2 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(weight, { weight = it }, label = { Text(if (isFa) "وزن" else "Weight") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(length, { length = it }, label = { Text(if (isFa) "طول" else "Length") }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(width, { width = it }, label = { Text(if (isFa) "عرض" else "Width") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(height, { height = it }, label = { Text(if (isFa) "ارتفاع" else "Height") }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                }
                                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(weight, { weight = it }, label = { Text(if (isFa) "وزن" else "Weight") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(length, { length = it }, label = { Text(if (isFa) "طول" else "Length") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(width, { width = it }, label = { Text(if (isFa) "عرض" else "Width") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(height, { height = it }, label = { Text(if (isFa) "ارتفاع" else "Height") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        if (type == "external") {
                            OutlinedTextField(externalUrl, { externalUrl = it }, label = { Text(if (isFa) "لینک خارجی" else "External URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(buttonText, { buttonText = it }, label = { Text(if (isFa) "متن دکمه" else "Button Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        AdaptiveChipFlowRow(horizontalSpacing = 12.dp, verticalSpacing = 4.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = virtual, onCheckedChange = { virtual = it })
                                Text(if (isFa) "مجازی" else "Virtual", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = downloadable, onCheckedChange = { downloadable = it })
                                Text(if (isFa) "دانلودی" else "Downloadable", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // Save button
            item {
                Button(
                    enabled = isOnline && !isSaving && store?.canWrite != false && name.isNotBlank(),
                    onClick = {
                        val active = store ?: return@Button
                        scope.launch {
                            isSaving = true
                            val payload = mutableMapOf<String, Any?>(
                                "name" to name.trim(),
                                "type" to type,
                                "status" to status,
                                "regular_price" to regularPrice.trim(),
                                "sale_price" to salePrice.trim(),
                                "sku" to sku.trim(),
                                "manage_stock" to manageStock,
                                "stock_status" to stockStatus,
                                "backorders" to backorders,
                                "short_description" to shortDesc,
                                "description" to desc,
                                "weight" to weight.trim(),
                                "dimensions" to mapOf("length" to length.trim(), "width" to width.trim(), "height" to height.trim()),
                                "virtual" to virtual,
                                "downloadable" to downloadable,
                                "categories" to selectedCategoryIds.map { mapOf("id" to it) },
                                "images" to images.map { img ->
                                    if (img.id > 0) mapOf("id" to img.id) else mapOf("src" to img.src)
                                },
                            )
                            if (saleFrom.isNotBlank()) payload["date_on_sale_from"] = saleFrom.trim()
                            if (saleTo.isNotBlank()) payload["date_on_sale_to"] = saleTo.trim()
                            if (manageStock && stockQty.isNotBlank()) payload["stock_quantity"] = stockQty.toIntOrNull()
                            if (type == "external") {
                                payload["external_url"] = externalUrl.trim()
                                payload["button_text"] = buttonText.trim()
                            }
                            when (val res = viewModel.container.repository.saveProduct(active, productId, payload)) {
                                is AppResult.Success -> {
                                    viewModel.emitMessage(if (isFa) "محصول با موفقیت ذخیره شد." else "Product saved.")
                                    viewModel.loadProducts(page = 1, refresh = true)
                                    onBack()
                                }
                                is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                            }
                            isSaving = false
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("save_product_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        SingleLineLabel(strings.save)
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && productId != null) {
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
        var inputUrl by remember { mutableStateOf("") }
        var inputId by remember { mutableStateOf("") }
        ResponsiveFormDialog(
            onDismissRequest = { showAddImageUrlDialog = false },
            title = { Text(if (isFa) "افزودن تصویر" else "Add Image", style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(inputUrl, { inputUrl = it }, label = { Text("Image URL (https://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(inputId, { inputId = it }, label = { Text(if (isFa) "یا شناسه رسانه وردپرس (Media ID)" else "Or WP Media ID") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = { btnModifier ->
                Button(
                    onClick = {
                        val mid = inputId.toLongOrNull() ?: 0L
                        if (mid > 0L || inputUrl.isNotBlank()) {
                            images = images + ProductImage(id = mid, src = inputUrl.trim())
                        }
                        showAddImageUrlDialog = false
                    },
                    modifier = btnModifier,
                ) { SingleLineLabel(strings.save) }
            },
            dismissButton = { btnModifier ->
                TextButton(onClick = { showAddImageUrlDialog = false }, modifier = btnModifier) {
                    SingleLineLabel(strings.cancel)
                }
            },
        )
    }

    if (showAddVariationDialog && productId != null && store != null) {
        var varSku by remember { mutableStateOf("") }
        var varPrice by remember { mutableStateOf("") }
        var varQty by remember { mutableStateOf("") }
        ResponsiveFormDialog(
            onDismissRequest = { showAddVariationDialog = false },
            title = { Text(if (isFa) "افزودن متغیر جدید" else "New Variation", style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(varSku, { varSku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(varPrice, { varPrice = it }, label = { Text(if (isFa) "قیمت عادی" else "Regular Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(varQty, { varQty = it }, label = { Text(if (isFa) "موجودی" else "Stock Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = { btnModifier ->
                Button(
                    onClick = {
                        scope.launch {
                            val payload = mutableMapOf<String, Any?>(
                                "sku" to varSku.trim(),
                                "regular_price" to varPrice.trim(),
                            )
                            varQty.toIntOrNull()?.let {
                                payload["manage_stock"] = true
                                payload["stock_quantity"] = it
                            }
                            when (val res = viewModel.container.repository.saveVariation(store!!, productId, null, payload)) {
                                is AppResult.Success -> variations = variations + res.data
                                is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                            }
                            showAddVariationDialog = false
                        }
                    },
                    modifier = btnModifier,
                ) { SingleLineLabel(strings.save) }
            },
            dismissButton = { btnModifier ->
                TextButton(onClick = { showAddVariationDialog = false }, modifier = btnModifier) {
                    SingleLineLabel(strings.cancel)
                }
            },
        )
    }
}
