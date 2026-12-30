package com.example.feature.inventory

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PlaylistAddCheck
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.StockStatusBadge
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Product
import com.example.domain.model.ProductVariation
import com.example.domain.model.StockUpdateItem

/**
 * Pure UI shell for Inventory Management aligned with the WooManager — Refined Commerce system.
 * Decoupled from ViewModel/repository for deterministic Robolectric testing.
 * Uses zero IntrinsicSize calls to prevent SubcomposeLayout measurement crashes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InventoryContent(
    products: List<Product>,
    filteredProducts: List<Product>,
    summary: InventorySummary,
    skuSearch: String,
    activeFilter: InventoryFilter,
    lowStockThreshold: Int,
    pendingBatchChanges: Map<String, StockUpdateItem>,
    expandedProductIds: Set<Long>,
    variationsByProduct: Map<Long, List<ProductVariation>>,
    variationLoadingIds: Set<Long>,
    variationErrors: Map<Long, String>,
    isApplyingBatch: Boolean,
    isLoadingMore: Boolean,
    hasMorePages: Boolean,
    lastUpdatedAt: Long,
    isOnline: Boolean,
    canWrite: Boolean,
    language: AppLanguage,
    calendarType: CalendarType,
    onBack: () -> Unit,
    onOpenScanner: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (InventoryFilter) -> Unit,
    onResetFilters: () -> Unit,
    onAdjustProductStock: (Product, Int) -> Unit,
    onToggleExpandProduct: (Long) -> Unit,
    onRetryVariations: (Long) -> Unit,
    onAdjustVariationStock: (Product, ProductVariation, Int) -> Unit,
    onOpenReview: () -> Unit,
    onRequestDiscard: () -> Unit,
    onApplyBatch: () -> Unit,
    onLoadMore: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isFa = language == AppLanguage.FA
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val focusManager = LocalFocusManager.current
    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)

    val syncLabel = remember(lastUpdatedAt, calendarType, language) {
        if (lastUpdatedAt > 0L) {
            JalaliCalendar.formatTimestamp(lastUpdatedAt, calendarType = calendarType, language = language)
        } else null
    }
    val hasActiveFilter = skuSearch.isNotBlank() || activeFilter != InventoryFilter.ALL
    val editable = isOnline && canWrite && !isApplyingBatch

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = strings.moreInventory,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Surface(
                                color = if (isOnline) {
                                    palette.positive.copy(alpha = 0.12f)
                                } else {
                                    palette.warning.copy(alpha = 0.14f)
                                },
                                shape = RoundedCornerShape(WooRadius.pill),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                        contentDescription = null,
                                        tint = if (isOnline) palette.positive else palette.warning,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    SingleLineLabel(
                                        text = if (isOnline) {
                                            if (isFa) "آنلاین" else "Live"
                                        } else {
                                            if (isFa) "آفلاین" else "Offline"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isOnline) palette.positive else palette.warning,
                                    )
                                }
                            }
                        }
                        if (syncLabel != null) {
                            Text(
                                text = if (isFa) "بروزرسانی: $syncLabel" else "Synced: $syncLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("inventory_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (isFa) "بازگشت" else "Back",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenScanner,
                        modifier = Modifier.testTag("scan_barcode_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCodeScanner,
                            contentDescription = if (isFa) "اسکن بارکد" else "Scan barcode",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            AnimatedVisibility(
                visible = pendingBatchChanges.isNotEmpty(),
                enter = if (reducedMotion) fadeIn(tween(0)) else slideInVertically { it / 2 } + fadeIn(tween(WooMotion.FAST_MS)),
                exit = if (reducedMotion) fadeOut(tween(0)) else slideOutVertically { it / 2 } + fadeOut(tween(120)),
            ) {
                InventoryBatchActionBar(
                    pendingCount = pendingBatchChanges.size,
                    isOnline = isOnline,
                    canWrite = canWrite,
                    isApplyingBatch = isApplyingBatch,
                    isFa = isFa,
                    onReview = onOpenReview,
                    onDiscard = onRequestDiscard,
                    onApply = onApplyBatch,
                )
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
                    .widthIn(max = 1040.dp)
                    .padding(horizontal = WooSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isOnline || !canWrite) {
                    InventoryAccessBanner(isOnline = isOnline, isFa = isFa)
                }

                InventorySummaryStrip(
                    summary = summary,
                    activeFilter = activeFilter,
                    isFa = isFa,
                    onSelectFilter = onFilterChange,
                )

                OutlinedTextField(
                    value = skuSearch,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            text = if (isFa) "جستجو نام محصول، تنوع یا SKU..." else "Search product, variation or SKU...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        AnimatedVisibility(
                            visible = skuSearch.isNotEmpty(),
                            enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)),
                            exit = fadeOut(tween(if (reducedMotion) 0 else 100)),
                        ) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.testTag("inventory_clear_search_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = if (isFa) "پاک کردن جستجو" else "Clear search",
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    singleLine = true,
                    shape = RoundedCornerShape(WooRadius.control),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inventory_sku_search"),
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    item(key = "filter_all") {
                        InventoryFilterChip(
                            label = strings.all,
                            count = summary.totalCount,
                            dotColor = null,
                            selected = activeFilter == InventoryFilter.ALL,
                            isFa = isFa,
                            onClick = { onFilterChange(InventoryFilter.ALL) },
                            modifier = Modifier.testTag("inventory_filter_all"),
                        )
                    }
                    item(key = "filter_instock") {
                        InventoryFilterChip(
                            label = if (isFa) "موجود" else "In Stock",
                            count = summary.inStockCount,
                            dotColor = palette.positive,
                            selected = activeFilter == InventoryFilter.INSTOCK,
                            isFa = isFa,
                            onClick = {
                                onFilterChange(if (activeFilter == InventoryFilter.INSTOCK) InventoryFilter.ALL else InventoryFilter.INSTOCK)
                            },
                            modifier = Modifier.testTag("inventory_filter_instock"),
                        )
                    }
                    item(key = "filter_low") {
                        InventoryFilterChip(
                            label = strings.lowStock,
                            count = summary.lowStockCount,
                            dotColor = palette.warning,
                            selected = activeFilter == InventoryFilter.LOW,
                            isFa = isFa,
                            onClick = {
                                onFilterChange(if (activeFilter == InventoryFilter.LOW) InventoryFilter.ALL else InventoryFilter.LOW)
                            },
                            modifier = Modifier.testTag("inventory_filter_low"),
                        )
                    }
                    item(key = "filter_out") {
                        InventoryFilterChip(
                            label = strings.outOfStock,
                            count = summary.outOfStockCount,
                            dotColor = palette.negative,
                            selected = activeFilter == InventoryFilter.OUT,
                            isFa = isFa,
                            onClick = {
                                onFilterChange(if (activeFilter == InventoryFilter.OUT) InventoryFilter.ALL else InventoryFilter.OUT)
                            },
                            modifier = Modifier.testTag("inventory_filter_out"),
                        )
                    }
                }

                if (filteredProducts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            EmptyStateView(
                                title = if (products.isEmpty()) {
                                    if (isFa) "هنوز محصولی بارگذاری نشده" else "No products loaded yet"
                                } else {
                                    if (isFa) "محصولی در این فیلتر نیست" else "No matching inventory items"
                                },
                                subtitle = if (isFa) {
                                    "فیلتر انبار یا عبارت جستجوی SKU را بررسی کنید."
                                } else {
                                    "Adjust the inventory filter or SKU search."
                                },
                            )
                            if (hasActiveFilter) {
                                OutlinedButton(
                                    onClick = onResetFilters,
                                    shape = RoundedCornerShape(WooRadius.control),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("inventory_reset_filters_button"),
                                ) {
                                    SingleLineLabel(if (isFa) "پاک کردن فیلترها" else "Clear Filters")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("inventory_list"),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = WooSpacing.xxl),
                    ) {
                        items(filteredProducts, key = { it.id }) { product ->
                            val isVariable = product.type == "variable" || product.variations.isNotEmpty()
                            val productKey = "p:${product.id}"
                            val pendingProduct = pendingBatchChanges[productKey]
                            val rawVariations = variationsByProduct[product.id].orEmpty()
                            val filteredVariations = remember(rawVariations, product.name, skuSearch, activeFilter, lowStockThreshold) {
                                filterInventoryVariations(
                                    variations = rawVariations,
                                    parentName = product.name,
                                    skuSearch = skuSearch,
                                    filter = activeFilter,
                                    lowStockThreshold = lowStockThreshold,
                                )
                            }
                            RefinedInventoryCard(
                                product = product,
                                isVariable = isVariable,
                                pendingProduct = pendingProduct,
                                isExpanded = product.id in expandedProductIds,
                                isVarLoading = product.id in variationLoadingIds,
                                varError = variationErrors[product.id],
                                rawVariationCount = rawVariations.size,
                                filteredVariations = filteredVariations,
                                pendingBatchChanges = pendingBatchChanges,
                                editable = editable,
                                isFa = isFa,
                                retryLabel = strings.retry,
                                onAdjustProductStock = { newQty -> onAdjustProductStock(product, newQty) },
                                onToggleExpand = { onToggleExpandProduct(product.id) },
                                onRetryVariations = { onRetryVariations(product.id) },
                                onAdjustVariationStock = { v, newQty -> onAdjustVariationStock(product, v, newQty) },
                            )
                        }

                        if (hasMorePages) {
                            item(key = "load_more") {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    enabled = !isLoadingMore && isOnline,
                                    shape = RoundedCornerShape(WooRadius.control),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("inventory_load_more_button"),
                                ) {
                                    if (isLoadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    SingleLineLabel(
                                        if (isFa) "بارگذاری محصولات بیشتر" else "Load More Products",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryAccessBanner(isOnline: Boolean, isFa: Boolean) {
    val palette = rememberWooAnalyticsPalette()
    Surface(
        color = palette.warning.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(WooRadius.control),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inventory_access_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = WooSpacing.md, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (!isOnline) Icons.Outlined.CloudOff else Icons.Outlined.Info,
                contentDescription = null,
                tint = palette.warning,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (!isOnline) {
                    if (isFa) "حالت آفلاین • ویرایش و ارسال گروهی موجودی تا اتصال مجدد متوقف است."
                    else "Offline • Stock edits and batch submission are paused until reconnected."
                } else {
                    if (isFa) "کلید API فقط‌خواندنی است • امکان تغییر موجودی وجود ندارد."
                    else "Read-only API key • Inventory updates are disabled."
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun InventorySummaryStrip(
    summary: InventorySummary,
    activeFilter: InventoryFilter,
    isFa: Boolean,
    onSelectFilter: (InventoryFilter) -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)

    Surface(
        shape = RoundedCornerShape(WooRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SummaryMetricCell(
                label = if (isFa) "کل" else "Loaded",
                value = num(summary.totalCount),
                color = MaterialTheme.colorScheme.onSurface,
                selected = activeFilter == InventoryFilter.ALL,
                onClick = { onSelectFilter(InventoryFilter.ALL) },
                modifier = Modifier.weight(1f),
            )
            SummaryMetricCell(
                label = if (isFa) "موجود" else "In stock",
                value = num(summary.inStockCount),
                color = palette.positive,
                selected = activeFilter == InventoryFilter.INSTOCK,
                onClick = { onSelectFilter(InventoryFilter.INSTOCK) },
                modifier = Modifier.weight(1f),
            )
            SummaryMetricCell(
                label = if (isFa) "رو به اتمام" else "Low",
                value = num(summary.lowStockCount),
                color = palette.warning,
                selected = activeFilter == InventoryFilter.LOW,
                onClick = { onSelectFilter(InventoryFilter.LOW) },
                modifier = Modifier.weight(1f),
            )
            SummaryMetricCell(
                label = if (isFa) "ناموجود" else "Out",
                value = num(summary.outOfStockCount),
                color = palette.negative,
                selected = activeFilter == InventoryFilter.OUT,
                onClick = { onSelectFilter(InventoryFilter.OUT) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryMetricCell(
    label: String,
    value: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f) else Color.Transparent,
        shape = RoundedCornerShape(WooRadius.chip),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
            )
            SingleLineLabel(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InventoryFilterChip(
    label: String,
    count: Int,
    dotColor: Color?,
    selected: Boolean,
    isFa: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val duration = if (reducedMotion) 0 else WooMotion.FAST_MS
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        animationSpec = tween(duration),
        label = "inv_chip_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(duration),
        label = "inv_chip_fg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(duration),
        label = "inv_chip_border",
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(WooRadius.pill),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { this.selected = selected },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.onPrimary else dotColor),
                )
            }
            SingleLineLabel(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
            )
            Text(
                text = PersianNumbers.formatDigits(count.toString(), isFa),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = fg.copy(alpha = 0.8f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RefinedInventoryCard(
    product: Product,
    isVariable: Boolean,
    pendingProduct: StockUpdateItem?,
    isExpanded: Boolean,
    isVarLoading: Boolean,
    varError: String?,
    rawVariationCount: Int,
    filteredVariations: List<ProductVariation>,
    pendingBatchChanges: Map<String, StockUpdateItem>,
    editable: Boolean,
    isFa: Boolean,
    retryLabel: String,
    onAdjustProductStock: (Int) -> Unit,
    onToggleExpand: () -> Unit,
    onRetryVariations: () -> Unit,
    onAdjustVariationStock: (ProductVariation, Int) -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val fontScale = LocalDensity.current.fontScale
    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)

    val savedQty = normalizeStockQty(product.stockQuantity)
    val displayedQty = pendingProduct?.stockQuantity ?: savedQty
    val isPending = pendingProduct != null
    val delta = if (isPending) computeStockDelta(product.manageStock, product.stockQuantity, displayedQty) else null
    val displayedStatus = if (isPending) {
        if (displayedQty > 0) "instock" else "outofstock"
    } else product.stockStatus

    val cardBorderColor by animateColorAsState(
        targetValue = if (isPending) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
        label = "inv_card_border",
    )

    Surface(
        shape = RoundedCornerShape(WooRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isPending) 1.5.dp else 1.dp, cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring())
            .testTag("inventory_card_${product.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackStepper = shouldStackRow(maxWidth, fontScale, 330f)
                val infoRow: @Composable (Modifier) -> Unit = { m ->
                    Row(
                        modifier = m,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        InventoryThumb(imageUrl = product.images.firstOrNull()?.src.orEmpty(), contentDesc = product.name)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "SKU: ${product.sku.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (isVariable) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(WooRadius.pill),
                                    ) {
                                        SingleLineLabel(
                                            text = if (isFa) "متغیر" else "Variable",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StockStatusBadge(displayedStatus, isFa, displayedQty)
                                if (isPending) {
                                    PendingDeltaBadge(
                                        savedQty = if (product.manageStock && product.stockQuantity != null) savedQty else null,
                                        pendingQty = displayedQty,
                                        delta = delta,
                                        isFa = isFa,
                                    )
                                }
                            }
                            if (isVariable) {
                                Text(
                                    text = if (isFa) "موجودی سطح محصول (والد)" else "Product-level stock",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                val stepper: @Composable () -> Unit = {
                    QuantityStepper(
                        quantity = displayedQty,
                        isPending = isPending,
                        enabled = editable,
                        isFa = isFa,
                        decreaseTag = "inventory_dec_${product.id}",
                        increaseTag = "inventory_inc_${product.id}",
                        quantityTag = "inventory_qty_${product.id}",
                        onDecrease = { onAdjustProductStock(safeDecrementStock(displayedQty)) },
                        onIncrease = { onAdjustProductStock(safeIncrementStock(displayedQty)) },
                    )
                }
                if (stackStepper) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        infoRow(Modifier.fillMaxWidth())
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            stepper()
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        infoRow(Modifier.weight(1f))
                        stepper()
                    }
                }
            }

            if (isVariable) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                val varCount = rawVariationCount.takeIf { it > 0 } ?: product.variations.size
                TextButton(
                    onClick = onToggleExpand,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("inventory_expand_variations_${product.id}"),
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

                AnimatedVisibility(
                    visible = isExpanded,
                    enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(WooMotion.FAST_MS)) + expandVertically(),
                    exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(120)) + shrinkVertically(),
                ) {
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
                                        .padding(vertical = 8.dp)
                                        .testTag("inventory_variations_loading_${product.id}"),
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
                                    shape = RoundedCornerShape(WooRadius.chip),
                                    color = palette.negative.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, palette.negative.copy(alpha = 0.22f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("inventory_variations_error_${product.id}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = varError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.negative,
                                        )
                                        OutlinedButton(
                                            onClick = onRetryVariations,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("inventory_variations_retry_${product.id}"),
                                        ) {
                                            SingleLineLabel(retryLabel)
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
                                    val varKey = "v:${product.id}:${v.id}"
                                    val pendingVar = pendingBatchChanges[varKey]
                                    val vSaved = normalizeStockQty(v.stockQuantity)
                                    val vQty = pendingVar?.stockQuantity ?: vSaved
                                    val vPending = pendingVar != null
                                    val vDelta = if (vPending) computeStockDelta(v.manageStock, v.stockQuantity, vQty) else null
                                    val vStatus = if (vPending) {
                                        if (vQty > 0) "instock" else "outofstock"
                                    } else v.stockStatus
                                    val attrLabel = v.attributesSummary.ifBlank { "#${v.id}" }

                                    Surface(
                                        shape = RoundedCornerShape(WooRadius.control),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                                        border = BorderStroke(
                                            width = if (vPending) 1.dp else 0.dp,
                                            color = if (vPending) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else Color.Transparent,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        BoxWithConstraints(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                        ) {
                                            val stackVar = shouldStackRow(maxWidth, fontScale, 300f)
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
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        StockStatusBadge(vStatus, isFa, vQty)
                                                        if (vPending) {
                                                            PendingDeltaBadge(
                                                                savedQty = if (v.manageStock && v.stockQuantity != null) vSaved else null,
                                                                pendingQty = vQty,
                                                                delta = vDelta,
                                                                isFa = isFa,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            val vStepper: @Composable () -> Unit = {
                                                QuantityStepper(
                                                    quantity = vQty,
                                                    isPending = vPending,
                                                    enabled = editable,
                                                    isFa = isFa,
                                                    decreaseTag = "inventory_var_dec_${product.id}_${v.id}",
                                                    increaseTag = "inventory_var_inc_${product.id}_${v.id}",
                                                    quantityTag = "inventory_var_qty_${product.id}_${v.id}",
                                                    onDecrease = { onAdjustVariationStock(v, safeDecrementStock(vQty)) },
                                                    onIncrease = { onAdjustVariationStock(v, safeIncrementStock(vQty)) },
                                                )
                                            }
                                            if (stackVar) {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    vInfo(Modifier.fillMaxWidth())
                                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                                        vStepper()
                                                    }
                                                }
                                            } else {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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

@Composable
private fun InventoryThumb(imageUrl: String, contentDesc: String) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(WooRadius.chip))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Inventory2,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(22.dp),
        )
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDesc,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun PendingDeltaBadge(
    savedQty: Int?,
    pendingQty: Int,
    delta: Int?,
    isFa: Boolean,
) {
    val palette = rememberWooAnalyticsPalette()
    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)
    val badgeColor = when {
        delta != null && delta > 0 -> palette.positive
        delta != null && delta < 0 -> palette.negative
        else -> MaterialTheme.colorScheme.primary
    }
    val text = if (savedQty != null) {
        "${num(savedQty)}→${num(pendingQty)}"
    } else {
        if (isFa) "جدید: ${num(pendingQty)}" else "New: $pendingQty"
    }
    Surface(
        color = badgeColor.copy(alpha = 0.12f),
        shape = RoundedCornerShape(WooRadius.pill),
    ) {
        SingleLineLabel(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = badgeColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun QuantityStepper(
    quantity: Int,
    isPending: Boolean,
    enabled: Boolean,
    isFa: Boolean,
    decreaseTag: String,
    increaseTag: String,
    quantityTag: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    Surface(
        shape = RoundedCornerShape(WooRadius.control),
        color = if (isPending) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isPending) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onDecrease,
                enabled = enabled && quantity > 0,
                modifier = Modifier.testTag(decreaseTag),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Remove,
                    contentDescription = if (isFa) "کاهش موجودی" else "Decrease stock",
                    modifier = Modifier.size(18.dp),
                )
            }
            Box(
                modifier = Modifier
                    .widthIn(min = 30.dp)
                    .padding(horizontal = 2.dp)
                    .testTag(quantityTag),
                contentAlignment = Alignment.Center,
            ) {
                if (reducedMotion) {
                    Text(
                        text = PersianNumbers.formatDigits(quantity.toString(), isFa),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = if (isPending) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                } else {
                    AnimatedContent(
                        targetState = quantity,
                        transitionSpec = {
                            fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                        },
                        label = "inventory_qty_change",
                    ) { q ->
                        Text(
                            text = PersianNumbers.formatDigits(q.toString(), isFa),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = if (isPending) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
            IconButton(
                onClick = onIncrease,
                enabled = enabled && quantity < Int.MAX_VALUE,
                modifier = Modifier.testTag(increaseTag),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = if (isFa) "افزایش موجودی" else "Increase stock",
                    tint = if (enabled && quantity < Int.MAX_VALUE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun InventoryBatchActionBar(
    pendingCount: Int,
    isOnline: Boolean,
    canWrite: Boolean,
    isApplyingBatch: Boolean,
    isFa: Boolean,
    onReview: () -> Unit,
    onDiscard: () -> Unit,
    onApply: () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val numText = PersianNumbers.formatDigits(pendingCount.toString(), isFa)
    val canApply = isOnline && canWrite && !isApplyingBatch

    val statusHint = when {
        !isOnline -> if (isFa) "آفلاین • منتظر اتصال اینترنت" else "Offline • Waiting for connection"
        !canWrite -> if (isFa) "دسترسی فقط‌خواندنی • ارسال غیرفعال" else "Read-only key • Submission disabled"
        else -> if (isFa) "آماده ارسال گروهی به ووکامرس" else "Ready to sync with WooCommerce"
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inventory_batch_bar"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1040.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = WooSpacing.screenHorizontal, vertical = 10.dp),
            ) {
                val stack = shouldStackRow(maxWidth, fontScale, 360f)
                val infoCol: @Composable (Modifier) -> Unit = { m ->
                    Column(modifier = m, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isFa) "$numText تغییر ثبت‌نشده" else "$pendingCount pending changes",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = statusHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!isOnline || !canWrite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val actionsRow: @Composable (Modifier) -> Unit = { m ->
                    Row(
                        modifier = m,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onReview,
                            enabled = !isApplyingBatch,
                            modifier = Modifier.testTag("inventory_review_batch_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlaylistAddCheck,
                                contentDescription = if (isFa) "بررسی تغییرات" else "Review changes",
                            )
                        }
                        IconButton(
                            onClick = onDiscard,
                            enabled = !isApplyingBatch,
                            modifier = Modifier.testTag("inventory_discard_batch_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = if (isFa) "لغو تغییرات" else "Discard changes",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                        Button(
                            onClick = onApply,
                            enabled = canApply,
                            shape = RoundedCornerShape(WooRadius.control),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("inventory_apply_batch_button"),
                        ) {
                            if (isApplyingBatch) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            SingleLineLabel(
                                if (isApplyingBatch) {
                                    if (isFa) "در حال ثبت..." else "Applying..."
                                } else {
                                    if (isFa) "ثبت گروهی" else "Apply Batch"
                                },
                            )
                        }
                    }
                }
                if (stack) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        infoCol(Modifier.fillMaxWidth())
                        actionsRow(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        infoCol(Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        actionsRow(Modifier)
                    }
                }
            }
        }
    }
}
