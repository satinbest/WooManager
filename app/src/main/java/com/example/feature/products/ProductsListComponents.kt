package com.example.feature.products

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.common.CurrencyFormatter
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.ErrorStateView
import com.example.core.designsystem.FormattedMoneyText
import com.example.core.designsystem.OfflineBanner
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.SkeletonBox
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.pressScale
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Product
import com.example.domain.model.ProductCategory
import com.example.ui.ListUiState
import com.example.ui.theme.StatusCompleted
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRefunded
import java.math.BigDecimal

private enum class ProductsViewState {
    Loading, Error, Empty, Populated
}

internal enum class StockTone {
    InStock, LowStock, Backorder, OutOfStock
}

internal fun resolveStockTone(product: Product): StockTone {
    val qty = product.stockQuantity
    return when (product.stockStatus.lowercase()) {
        "onbackorder" -> StockTone.Backorder
        "instock" -> if (product.manageStock && qty != null && qty in 1..5) {
            StockTone.LowStock
        } else {
            StockTone.InStock
        }
        else -> StockTone.OutOfStock
    }
}

internal fun localizeProductType(type: String, isFa: Boolean): String = when (type.lowercase()) {
    "variable" -> if (isFa) "متغیر" else "Variable"
    "grouped" -> if (isFa) "گروهی" else "Grouped"
    "external" -> if (isFa) "خارجی" else "External"
    else -> if (isFa) "ساده" else "Simple"
}

internal fun localizeProductStatus(status: String, isFa: Boolean): String = when (status.lowercase()) {
    "publish" -> if (isFa) "منتشرشده" else "Published"
    "draft" -> if (isFa) "پیش‌نویس" else "Draft"
    "pending" -> if (isFa) "در انتظار بررسی" else "Pending"
    "private" -> if (isFa) "خصوصی" else "Private"
    else -> status
}

internal fun isProductOnSale(product: Product): Boolean {
    val sale = CurrencyFormatter.parseAmount(product.salePrice)
    val regular = CurrencyFormatter.parseAmount(product.regularPrice)
    return product.salePrice.isNotBlank() && sale > BigDecimal.ZERO && regular > sale
}

/**
 * Pure UI shell for the Products List, decoupled from ViewModel/repository for clean Robolectric testing.
 * Matches the WooManager — Refined Commerce design system established by Dashboard and Orders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProductsListContent(
    state: ListUiState<Product>,
    categories: List<ProductCategory>,
    currency: String,
    language: AppLanguage,
    calendarType: CalendarType,
    convertIrrToToman: Boolean,
    isOnline: Boolean,
    canWrite: Boolean,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSearchChange: (String) -> Unit,
    onResetFilters: () -> Unit,
    onToggleStockFilter: (String) -> Unit,
    onToggleStatusFilter: (String) -> Unit,
    onToggleCategoryFilter: (Long) -> Unit,
    onToggleSort: () -> Unit,
    onOpenProduct: (Long) -> Unit,
    onCreateProduct: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isFa = language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    val listState = rememberLazyListState()

    val hasActiveFilter = state.searchQuery.isNotBlank() ||
        state.stockFilter.isNotEmpty() ||
        state.statusFilter != "any" ||
        state.categoryFilter != null

    val lastProductsLabel = remember(state.lastUpdatedAt, calendarType, language) {
        if (state.lastUpdatedAt > 0L) {
            JalaliCalendar.formatTimestamp(
                state.lastUpdatedAt,
                calendarType = calendarType,
                language = language,
            )
        } else null
    }

    val viewState = when {
        state.isLoading -> ProductsViewState.Loading
        state.error != null && state.items.isEmpty() -> ProductsViewState.Error
        state.items.isEmpty() -> ProductsViewState.Empty
        else -> ProductsViewState.Populated
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (isOnline && canWrite) {
                ExtendedFloatingActionButton(
                    onClick = onCreateProduct,
                    shape = RoundedCornerShape(WooRadius.control),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    text = {
                        SingleLineLabel(
                            text = if (isFa) "محصول جدید" else "New Product",
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    modifier = Modifier.testTag("create_product_fab"),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 1280.dp)
                        .align(Alignment.CenterHorizontally)
                        .padding(
                            horizontal = WooSpacing.screenHorizontal,
                            vertical = 10.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProductsListHeader(
                        title = strings.navProducts,
                        totalItems = state.totalItems.takeIf { it > 0 } ?: state.items.size,
                        sortDir = state.sortDir,
                        isFa = isFa,
                        onToggleSort = onToggleSort,
                    )

                    ProductsSearchBar(
                        query = state.searchQuery,
                        isFa = isFa,
                        onQueryChange = onSearchChange,
                    )

                    ProductsFilterRow(
                        state = state,
                        categories = categories,
                        allLabel = strings.all,
                        outOfStockLabel = strings.outOfStock,
                        isFa = isFa,
                        onResetFilters = onResetFilters,
                        onToggleStockFilter = onToggleStockFilter,
                        onToggleStatusFilter = onToggleStatusFilter,
                        onToggleCategoryFilter = onToggleCategoryFilter,
                    )

                    ProductsSyncAndPartialBar(
                        isOnline = isOnline,
                        hasPartialError = state.error != null && state.items.isNotEmpty(),
                        lastSyncLabel = lastProductsLabel,
                        isFa = isFa,
                        retryLabel = strings.retry,
                        onRetry = onRefresh,
                    )
                }

                AnimatedContent(
                    targetState = viewState,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            fadeIn(tween(WooMotion.STANDARD_MS, easing = WooMotion.EmphasizedDecel)) togetherWith
                                fadeOut(tween(140))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    label = "products_view_state",
                ) { current ->
                    when (current) {
                        ProductsViewState.Loading -> ProductsLoadingSkeleton()
                        ProductsViewState.Error -> {
                            val err = state.error
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(WooSpacing.screenHorizontal),
                                contentAlignment = Alignment.Center,
                            ) {
                                ErrorStateView(
                                    title = if (isFa) "خطا در دریافت محصولات" else "Failed to load products",
                                    message = err?.message(language)
                                        ?: if (isFa) "امکان دریافت لیست محصولات وجود ندارد." else "Unable to load products.",
                                    hint = err?.hint(language).orEmpty(),
                                    onRetry = onRefresh,
                                )
                            }
                        }
                        ProductsViewState.Empty -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(WooSpacing.screenHorizontal),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    EmptyStateView(
                                        title = if (hasActiveFilter) {
                                            if (isFa) "محصولی با این فیلتر یافت نشد" else "No matching products"
                                        } else {
                                            if (isFa) "محصولی ثبت نشده است" else "No products yet"
                                        },
                                        subtitle = if (hasActiveFilter) {
                                            if (isFa) "فیلترها یا عبارت جستجو را تغییر دهید." else "Try adjusting your search or filters."
                                        } else {
                                            if (isFa) "اولین محصول فروشگاه را ایجاد کنید." else "Create your first store product to get started."
                                        },
                                    )
                                    if (hasActiveFilter) {
                                        OutlinedButton(
                                            onClick = onResetFilters,
                                            shape = RoundedCornerShape(WooRadius.pill),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("products_clear_filters_button"),
                                        ) {
                                            SingleLineLabel(
                                                text = if (isFa) "پاک کردن فیلترها" else "Clear Filters",
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        ProductsViewState.Populated -> {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val columns = when {
                                    maxWidth >= 1040.dp -> 3
                                    maxWidth >= 620.dp -> 2
                                    else -> 1
                                }
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 1280.dp)
                                        .align(Alignment.TopCenter)
                                        .testTag("products_list"),
                                    contentPadding = PaddingValues(
                                        start = WooSpacing.screenHorizontal,
                                        end = WooSpacing.screenHorizontal,
                                        top = WooSpacing.xxs,
                                        bottom = 96.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (columns > 1) {
                                        val chunked = state.items.chunked(columns)
                                        itemsIndexed(
                                            items = chunked,
                                            key = { idx, row -> "row_${idx}_${row.joinToString("_") { it.id.toString() }}" },
                                        ) { _, row ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                row.forEach { product ->
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        RefinedProductCard(
                                                            product = product,
                                                            currency = currency,
                                                            toToman = convertIrrToToman,
                                                            language = language,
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
                                        itemsIndexed(
                                            items = state.items,
                                            key = { idx, product -> "${product.id}_$idx" },
                                        ) { _, product ->
                                            RefinedProductCard(
                                                product = product,
                                                currency = currency,
                                                toToman = convertIrrToToman,
                                                language = language,
                                                onClick = { onOpenProduct(product.id) },
                                                modifier = Modifier.animateItem(),
                                            )
                                        }
                                    }

                                    if (state.page < state.totalPages) {
                                        item(key = "load_more_footer") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (state.isLoadingMore) {
                                                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                                } else {
                                                    OutlinedButton(
                                                        onClick = onLoadMore,
                                                        shape = RoundedCornerShape(WooRadius.pill),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("products_load_more_button"),
                                                    ) {
                                                        SingleLineLabel(
                                                            if (isFa) "محصولات بیشتر" else "Load More",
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
                }
            }
        }
    }
}

@Composable
private fun ProductsListHeader(
    title: String,
    totalItems: Int,
    sortDir: String,
    isFa: Boolean,
    onToggleSort: () -> Unit,
) {
    val isDescending = sortDir != "asc"
    val sortLabel = if (isFa) {
        if (isDescending) "مرتب‌سازی: جدیدترین" else "مرتب‌سازی: قدیمی‌ترین"
    } else {
        if (isDescending) "Sort: Newest first" else "Sort: Oldest first"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (totalItems > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(WooRadius.pill),
                    modifier = Modifier.testTag("products_count_pill"),
                ) {
                    SingleLineLabel(
                        text = PersianNumbers.formatDigits(totalItems.toString(), isFa),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }

        Surface(
            onClick = onToggleSort,
            shape = RoundedCornerShape(WooRadius.pill),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .semantics { contentDescription = sortLabel }
                .testTag("products_sort_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (isDescending) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                SingleLineLabel(
                    text = if (isFa) {
                        if (isDescending) "جدیدترین" else "قدیمی‌ترین"
                    } else {
                        if (isDescending) "Newest" else "Oldest"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ProductsSearchBar(
    query: String,
    isFa: Boolean,
    onQueryChange: (String) -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = if (isFa) "جستجو نام محصول یا SKU..." else "Search product name or SKU...",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = if (query.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = {
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)) + scaleIn(initialScale = 0.85f),
                exit = fadeOut(tween(if (reducedMotion) 0 else 120)) + scaleOut(targetScale = 0.85f),
            ) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("products_search_clear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = if (isFa) "پاک کردن جستجو" else "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(WooRadius.control),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("products_search_input"),
    )
}

@Composable
private fun ProductsFilterRow(
    state: ListUiState<Product>,
    categories: List<ProductCategory>,
    allLabel: String,
    outOfStockLabel: String,
    isFa: Boolean,
    onResetFilters: () -> Unit,
    onToggleStockFilter: (String) -> Unit,
    onToggleStatusFilter: (String) -> Unit,
    onToggleCategoryFilter: (Long) -> Unit,
) {
    val allSelected = state.stockFilter.isEmpty() &&
        state.statusFilter == "any" &&
        state.categoryFilter == null

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "filter_all") {
            CatalogFilterChip(
                label = allLabel,
                count = null,
                dotColor = null,
                selected = allSelected,
                isFa = isFa,
                onClick = onResetFilters,
                modifier = Modifier.testTag("products_filter_all"),
            )
        }
        item(key = "filter_instock") {
            CatalogFilterChip(
                label = if (isFa) "موجود" else "In Stock",
                count = null,
                dotColor = StatusCompleted,
                selected = state.stockFilter == "instock",
                isFa = isFa,
                onClick = { onToggleStockFilter("instock") },
                modifier = Modifier.testTag("products_filter_instock"),
            )
        }
        item(key = "filter_outofstock") {
            CatalogFilterChip(
                label = outOfStockLabel,
                count = null,
                dotColor = StatusRefunded,
                selected = state.stockFilter == "outofstock",
                isFa = isFa,
                onClick = { onToggleStockFilter("outofstock") },
                modifier = Modifier.testTag("products_filter_outofstock"),
            )
        }
        item(key = "filter_backorder") {
            CatalogFilterChip(
                label = if (isFa) "پیش‌فروش" else "Backorder",
                count = null,
                dotColor = StatusPending,
                selected = state.stockFilter == "onbackorder",
                isFa = isFa,
                onClick = { onToggleStockFilter("onbackorder") },
                modifier = Modifier.testTag("products_filter_backorder"),
            )
        }
        item(key = "filter_draft") {
            CatalogFilterChip(
                label = if (isFa) "پیش‌نویس" else "Draft",
                count = null,
                dotColor = MaterialTheme.colorScheme.outline,
                selected = state.statusFilter == "draft",
                isFa = isFa,
                onClick = { onToggleStatusFilter("draft") },
                modifier = Modifier.testTag("products_filter_draft"),
            )
        }
        items(items = categories.take(12), key = { cat -> "cat_${cat.id}" }) { cat ->
            CatalogFilterChip(
                label = cat.name,
                count = cat.count.takeIf { it > 0 },
                dotColor = null,
                selected = state.categoryFilter == cat.id,
                isFa = isFa,
                onClick = { onToggleCategoryFilter(cat.id) },
                modifier = Modifier.testTag("products_filter_cat_${cat.id}"),
            )
        }
    }
}

@Composable
private fun CatalogFilterChip(
    label: String,
    count: Int?,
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
        animationSpec = tween(duration, easing = WooMotion.EmphasizedDecel),
        label = "product_filter_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(duration, easing = WooMotion.EmphasizedDecel),
        label = "product_filter_fg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(duration),
        label = "product_filter_border",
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
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f) else dotColor),
                )
            }
            SingleLineLabel(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
            )
            if (count != null && count > 0) {
                Surface(
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.20f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(WooRadius.pill),
                ) {
                    SingleLineLabel(
                        text = PersianNumbers.formatDigits(count.toString(), isFa),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductsSyncAndPartialBar(
    isOnline: Boolean,
    hasPartialError: Boolean,
    lastSyncLabel: String?,
    isFa: Boolean,
    retryLabel: String,
    onRetry: () -> Unit,
) {
    if (!isOnline) {
        OfflineBanner(lastSyncLabel = lastSyncLabel)
    } else if (hasPartialError) {
        val palette = rememberWooAnalyticsPalette()
        val fontScale = LocalDensity.current.fontScale
        Surface(
            color = palette.warning.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.28f)),
            shape = RoundedCornerShape(WooRadius.control),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("products_partial_error_banner"),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WooSpacing.md, vertical = 8.dp),
            ) {
                val stackAction = shouldStackRow(maxWidth, fontScale, 320f)
                val infoRow: @Composable (Modifier) -> Unit = { m ->
                    Row(
                        modifier = m,
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = palette.warning,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isFa) {
                                "بروزرسانی کامل نشد • نمایش لیست کش‌شده"
                            } else {
                                "Refresh incomplete • Showing cached list"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (stackAction) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        infoRow(Modifier.fillMaxWidth())
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("products_partial_retry_button"),
                        ) {
                            SingleLineLabel(retryLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        infoRow(Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("products_partial_retry_button"),
                        ) {
                            SingleLineLabel(retryLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    } else if (!lastSyncLabel.isNullOrBlank()) {
        Text(
            text = if (isFa) "آخرین بروزرسانی: $lastSyncLabel" else "Updated: $lastSyncLabel",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        )
    }
}

/**
 * Calm, Refined Commerce product card with crisp thumbnail, localized metadata pills,
 * restrained stock dot indicator, sale price cue, and non-truncated FormattedMoneyText.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RefinedProductCard(
    product: Product,
    currency: String,
    toToman: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFa = language == AppLanguage.FA
    val fontScale = LocalDensity.current.fontScale
    val interaction = remember { MutableInteractionSource() }
    val onSale = remember(product.salePrice, product.regularPrice) { isProductOnSale(product) }
    val activePriceRaw = if (onSale) product.salePrice else product.price.ifBlank { product.regularPrice }
    val priceText = remember(activePriceRaw, currency, toToman, language) {
        CurrencyFormatter.formatRaw(activePriceRaw, currency, toToman, language)
    }
    val regularStrikeText = remember(onSale, product.regularPrice, currency, toToman, language) {
        if (onSale) CurrencyFormatter.formatRaw(product.regularPrice, currency, toToman, language) else null
    }
    val primaryCategory = remember(product.categories) { product.categories.firstOrNull()?.name.orEmpty() }
    val soldText = if (product.totalSales > 0) {
        if (isFa) "${PersianNumbers.formatDigits(product.totalSales.toString(), true)} فروش"
        else "${product.totalSales} sold"
    } else null

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(WooRadius.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .testTag("product_card_${product.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            ) {
                val stackPrice = shouldStackRow(maxWidth, fontScale, 330f)
                val thumbnail: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(WooRadius.control))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f),
                            modifier = Modifier.size(24.dp),
                        )
                        if (product.primaryImageUrl.isNotBlank()) {
                            AsyncImage(
                                model = product.primaryImageUrl,
                                contentDescription = product.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    }
                }

                val infoColumn: @Composable (Modifier) -> Unit = { m ->
                    Column(
                        modifier = m,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            RefinedStockPill(
                                product = product,
                                isFa = isFa,
                            )
                            if (product.type != "simple") {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    SingleLineLabel(
                                        text = localizeProductType(product.type, isFa),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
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
                                        text = localizeProductStatus(product.status, isFa),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                val priceBlock: @Composable (Alignment.Horizontal) -> Unit = { align ->
                    Column(
                        horizontalAlignment = align,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        FormattedMoneyText(
                            formatted = priceText,
                            amountStyle = MaterialTheme.typography.titleSmall,
                            amountColor = MaterialTheme.colorScheme.onSurface,
                            unitColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (regularStrikeText != null) {
                            Text(
                                text = regularStrikeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    textDecoration = TextDecoration.LineThrough,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (stackPrice) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            thumbnail()
                            infoColumn(Modifier.weight(1f))
                        }
                        Box(modifier = Modifier.padding(start = 84.dp)) {
                            priceBlock(Alignment.Start)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        thumbnail()
                        infoColumn(Modifier.weight(1f))
                        priceBlock(Alignment.End)
                    }
                }
            }

            if (primaryCategory.isNotBlank() || soldText != null || onSale) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (primaryCategory.isNotBlank()) {
                            Text(
                                text = primaryCategory,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (onSale) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(WooRadius.pill),
                            ) {
                                SingleLineLabel(
                                    text = if (isFa) "حراج" else "Sale",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    if (soldText != null) {
                        Text(
                            text = soldText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RefinedStockPill(
    product: Product,
    isFa: Boolean,
) {
    val palette = rememberWooAnalyticsPalette()
    val tone = remember(product.stockStatus, product.manageStock, product.stockQuantity) {
        resolveStockTone(product)
    }
    val color = when (tone) {
        StockTone.InStock -> palette.positive
        StockTone.LowStock, StockTone.Backorder -> palette.warning
        StockTone.OutOfStock -> palette.negative
    }
    val qty = if (product.manageStock) product.stockQuantity else null
    val label = when (tone) {
        StockTone.InStock -> {
            val base = if (isFa) "موجود" else "In Stock"
            if (qty != null) "$base (${PersianNumbers.formatDigits(qty.toString(), isFa)})" else base
        }
        StockTone.LowStock -> {
            val qtyStr = PersianNumbers.formatDigits((qty ?: 0).toString(), isFa)
            if (isFa) "موجودی کم ($qtyStr)" else "Low ($qtyStr)"
        }
        StockTone.Backorder -> if (isFa) "پیش‌فروش" else "Backorder"
        StockTone.OutOfStock -> if (isFa) "ناموجود" else "Out of Stock"
    }

    Surface(
        color = color.copy(alpha = 0.11f),
        shape = RoundedCornerShape(WooRadius.pill),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            SingleLineLabel(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = color,
            )
        }
    }
}

@Composable
internal fun ProductsLoadingSkeleton() {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = WooSpacing.screenHorizontal),
    ) {
        val columns = when {
            maxWidth >= 1040.dp -> 3
            maxWidth >= 620.dp -> 2
            else -> 1
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1280.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            repeat(if (columns > 1) 4 else 6) {
                if (columns > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        repeat(columns) {
                            Box(modifier = Modifier.weight(1f)) {
                                SkeletonBox(heightDp = 112)
                            }
                        }
                    }
                } else {
                    SkeletonBox(heightDp = 112)
                }
            }
        }
    }
}
