package com.example.feature.orders

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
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
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.BatchOrderStatusResult
import com.example.domain.model.Order
import com.example.domain.model.OrderNote
import com.example.domain.model.OrderStatusHelper
import com.example.domain.model.OrderStatusOption
import com.example.domain.usecase.OrderTrackingHelper
import com.example.ui.ListUiState
import com.example.ui.WooAppViewModel
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.StatusCompleted
import kotlinx.coroutines.launch
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    viewModel: WooAppViewModel,
    onOpenOrder: (Long) -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.ordersState.collectAsStateWithLifecycle()
    val orderStatuses by viewModel.orderStatuses.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val statusLabels = remember(orderStatuses) {
        orderStatuses.associate { OrderStatusHelper.normalizeSlug(it.slug) to it.label }
    }
    val currency = store?.currencyCode ?: "IRR"
    val canWrite = store?.canWrite != false
    val scope = rememberCoroutineScope()
    var showCreateDialog by remember { mutableStateOf(false) }
    var invoiceTargetOrder by remember { mutableStateOf<Order?>(null) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedOrderIds by remember { mutableStateOf(setOf<Long>()) }
    var showBulkStatusDialog by remember { mutableStateOf(false) }
    var showBulkPdfDialog by remember { mutableStateOf(false) }
    var isApplyingBulkStatus by remember { mutableStateOf(false) }
    var lastBulkTargetStatus by remember { mutableStateOf("processing") }
    var bulkStatusFailureReport by remember { mutableStateOf<BatchOrderStatusResult?>(null) }

    LaunchedEffect(store?.id) {
        isSelectionMode = false
        selectedOrderIds = emptySet()
        showBulkStatusDialog = false
        showBulkPdfDialog = false
        bulkStatusFailureReport = null
    }

    val selectedOrders = remember(state.items, selectedOrderIds) {
        state.items.filter { it.id in selectedOrderIds }
    }

    val toggleOrderSelection: (Long) -> Unit = { id ->
        val next = if (id in selectedOrderIds) selectedOrderIds - id else selectedOrderIds + id
        selectedOrderIds = next
        isSelectionMode = next.isNotEmpty()
    }

    val exitSelectionMode: () -> Unit = {
        isSelectionMode = false
        selectedOrderIds = emptySet()
    }

    BackHandler(enabled = isSelectionMode) {
        exitSelectionMode()
    }

    val zoneId = remember(store?.timezone) {
        runCatching { ZoneId.of(store?.timezone ?: "UTC") }.getOrDefault(ZoneId.systemDefault())
    }

    OrdersListContent(
        state = state,
        orderStatuses = orderStatuses,
        statusLabels = statusLabels,
        currency = currency,
        language = settings.language,
        calendarType = settings.calendarType,
        convertIrrToToman = settings.convertIrrToToman,
        zoneId = zoneId,
        isOnline = isOnline,
        canWrite = canWrite,
        isSelectionMode = isSelectionMode,
        selectedOrderIds = selectedOrderIds,
        isApplyingBulkStatus = isApplyingBulkStatus,
        onRefresh = { viewModel.loadOrders(page = 1, refresh = true) },
        onLoadMore = { viewModel.loadOrders(page = state.page + 1) },
        onSearchChange = { viewModel.updateOrderSearch(it) },
        onStatusFilterChange = { viewModel.updateOrderFilter(status = it) },
        onResetFilters = {
            viewModel.updateOrderSearch("")
            viewModel.updateOrderFilter(status = "any")
        },
        onToggleSort = {
            val nextDir = if (state.sortDir == "desc") "asc" else "desc"
            viewModel.updateOrderFilter(sortDir = nextDir)
        },
        onEnterSelectionMode = { isSelectionMode = true },
        onExitSelectionMode = exitSelectionMode,
        onToggleSelectOrder = toggleOrderSelection,
        onToggleSelectAll = {
            val allLoadedSelected = state.items.isNotEmpty() && state.items.all { it.id in selectedOrderIds }
            selectedOrderIds = if (allLoadedSelected) {
                emptySet()
            } else {
                state.items.map { it.id }.toSet()
            }
            if (selectedOrderIds.isEmpty()) isSelectionMode = false
        },
        onCreateOrderClick = { showCreateDialog = true },
        onOpenOrder = onOpenOrder,
        onOpenInvoice = { invoiceTargetOrder = it },
        onBulkStatusClick = { showBulkStatusDialog = true },
        onBulkPdfClick = { showBulkPdfDialog = true },
    )

    if (showCreateDialog && store != null) {
        val activeStore = store ?: return
        CreateOrderDialog(
            isFa = isFa,
            products = productsState.items,
            onDismiss = { showCreateDialog = false },
            onSubmit = { firstName, lastName, email, phone, address, city, productId, qty, note ->
                scope.launch {
                    val res = viewModel.container.repository.createOrder(
                        store = activeStore,
                        firstName = firstName,
                        lastName = lastName,
                        email = email,
                        phone = phone,
                        address1 = address,
                        city = city,
                        productId = productId,
                        quantity = qty,
                        status = "pending",
                        customerNote = note,
                    )
                    when (res) {
                        is AppResult.Success -> {
                            showCreateDialog = false
                            viewModel.emitMessage(if (isFa) "سفارش جدید ثبت شد." else "Order created.")
                            viewModel.loadOrders(page = 1, refresh = true)
                        }
                        is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                    }
                }
            },
        )
    }

    invoiceTargetOrder?.let { target ->
        InvoicePreviewDialog(
            order = target,
            store = store,
            customStatusLabel = statusLabels[OrderStatusHelper.normalizeSlug(target.status)],
            viewModel = viewModel,
            onDismiss = { invoiceTargetOrder = null },
        )
    }

    if (showBulkStatusDialog && selectedOrders.isNotEmpty()) {
        BulkStatusConfirmDialog(
            selectedOrders = selectedOrders,
            orderStatuses = orderStatuses,
            isFa = isFa,
            isApplying = isApplyingBulkStatus,
            onDismiss = { showBulkStatusDialog = false },
            onConfirm = { newStatus ->
                lastBulkTargetStatus = newStatus
                isApplyingBulkStatus = true
                viewModel.bulkUpdateOrderStatus(selectedOrders, newStatus) { res ->
                    isApplyingBulkStatus = false
                    showBulkStatusDialog = false
                    when (res) {
                        is AppResult.Success -> {
                            val report = res.data
                            if (report.failures.isEmpty()) {
                                val ok = PersianNumbers.formatDigits(report.succeededCount.toString(), isFa)
                                viewModel.emitMessage(
                                    if (isFa) "وضعیت $ok سفارش با موفقیت تغییر کرد."
                                    else "Updated status for $ok order(s)."
                                )
                                exitSelectionMode()
                            } else {
                                selectedOrderIds = report.failures.map { it.orderId }.toSet()
                                isSelectionMode = selectedOrderIds.isNotEmpty()
                                bulkStatusFailureReport = report
                            }
                        }
                        is AppResult.Error -> Unit
                    }
                }
            },
        )
    }

    bulkStatusFailureReport?.let { report ->
        val targetLabel = orderStatusStyle(
            lastBulkTargetStatus,
            isFa,
            statusLabels[OrderStatusHelper.normalizeSlug(lastBulkTargetStatus)],
        ).first
        BatchOrderStatusFailureDialog(
            report = report,
            targetStatusLabel = targetLabel,
            isFa = isFa,
            isRetrying = isApplyingBulkStatus,
            onRetryFailed = {
                val failedIds = report.failures.map { it.orderId }.toSet()
                val retryOrders = state.items.filter { it.id in failedIds }
                if (retryOrders.isEmpty()) {
                    bulkStatusFailureReport = null
                    exitSelectionMode()
                } else {
                    isApplyingBulkStatus = true
                    viewModel.bulkUpdateOrderStatus(retryOrders, lastBulkTargetStatus) { res ->
                        isApplyingBulkStatus = false
                        when (res) {
                            is AppResult.Success -> {
                                val next = res.data
                                if (next.failures.isEmpty()) {
                                    bulkStatusFailureReport = null
                                    val ok = PersianNumbers.formatDigits(next.succeededCount.toString(), isFa)
                                    viewModel.emitMessage(
                                        if (isFa) "وضعیت $ok سفارش ناموفق نیز با موفقیت تغییر کرد."
                                        else "Retried $ok order(s) successfully."
                                    )
                                    exitSelectionMode()
                                } else {
                                    selectedOrderIds = next.failures.map { it.orderId }.toSet()
                                    bulkStatusFailureReport = next
                                }
                            }
                            is AppResult.Error -> Unit
                        }
                    }
                }
            },
            onDismiss = { bulkStatusFailureReport = null },
        )
    }

    if (showBulkPdfDialog && selectedOrders.isNotEmpty()) {
        BulkOrdersPdfDialog(
            orders = selectedOrders,
            store = store,
            statusLabels = statusLabels,
            viewModel = viewModel,
            onDismiss = { showBulkPdfDialog = false },
        )
    }
}

private enum class OrdersViewState {
    Loading, Error, Empty, Populated
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrdersListContent(
    state: ListUiState<Order>,
    orderStatuses: List<OrderStatusOption>,
    statusLabels: Map<String, String>,
    currency: String,
    language: AppLanguage,
    calendarType: CalendarType,
    convertIrrToToman: Boolean,
    zoneId: ZoneId,
    isOnline: Boolean,
    canWrite: Boolean,
    isSelectionMode: Boolean,
    selectedOrderIds: Set<Long>,
    isApplyingBulkStatus: Boolean,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSearchChange: (String) -> Unit,
    onStatusFilterChange: (String) -> Unit,
    onResetFilters: () -> Unit,
    onToggleSort: () -> Unit,
    onEnterSelectionMode: () -> Unit,
    onExitSelectionMode: () -> Unit,
    onToggleSelectOrder: (Long) -> Unit,
    onToggleSelectAll: () -> Unit,
    onCreateOrderClick: () -> Unit,
    onOpenOrder: (Long) -> Unit,
    onOpenInvoice: (Order) -> Unit,
    onBulkStatusClick: () -> Unit,
    onBulkPdfClick: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isFa = language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    val transitionDuration = if (reducedMotion) 0 else WooMotion.STANDARD_MS
    val ordersListState = rememberLazyListState()
    val selectedCount = remember(state.items, selectedOrderIds) {
        state.items.count { it.id in selectedOrderIds }
    }
    val allLoadedSelected = state.items.isNotEmpty() && state.items.all { it.id in selectedOrderIds }
    val hasActiveFilter = state.searchQuery.isNotBlank() ||
        (state.statusFilter.isNotBlank() && state.statusFilter != "any")
    val lastOrdersLabel = remember(state.lastUpdatedAt, calendarType, language) {
        if (state.lastUpdatedAt > 0L) {
            JalaliCalendar.formatTimestamp(
                state.lastUpdatedAt,
                calendarType = calendarType,
                language = language,
            )
        } else null
    }
    val viewState = when {
        state.isLoading -> OrdersViewState.Loading
        state.error != null && state.items.isEmpty() -> OrdersViewState.Error
        state.items.isEmpty() -> OrdersViewState.Empty
        else -> OrdersViewState.Populated
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            AnimatedVisibility(
                visible = !isSelectionMode && isOnline && canWrite,
                enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)) + scaleIn(initialScale = 0.85f),
                exit = fadeOut(tween(if (reducedMotion) 0 else 120)) + scaleOut(targetScale = 0.85f),
            ) {
                ExtendedFloatingActionButton(
                    onClick = onCreateOrderClick,
                    shape = RoundedCornerShape(WooRadius.card),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { SingleLineLabel(if (isFa) "سفارش جدید" else "New Order") },
                    modifier = Modifier.testTag("create_order_fab"),
                )
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = isSelectionMode && selectedCount > 0,
                enter = if (reducedMotion) fadeIn(tween(0)) else slideInVertically(tween(WooMotion.STANDARD_MS, easing = WooMotion.EmphasizedDecel)) { it } + fadeIn(tween(WooMotion.FAST_MS)),
                exit = if (reducedMotion) fadeOut(tween(0)) else slideOutVertically(tween(180)) { it } + fadeOut(tween(140)),
            ) {
                OrdersBulkActionBar(
                    canBulkStatus = isOnline && canWrite && !isApplyingBulkStatus,
                    isFa = isFa,
                    onBulkStatus = onBulkStatusClick,
                    onBulkPdf = onBulkPdfClick,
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
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Header, Search, Filters & Sync Status
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 1200.dp)
                        .padding(horizontal = WooSpacing.screenHorizontal, vertical = WooSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnimatedContent(
                        targetState = isSelectionMode,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                (fadeIn(tween(WooMotion.FAST_MS, easing = WooMotion.EmphasizedDecel)) +
                                    slideInVertically(tween(WooMotion.FAST_MS, easing = WooMotion.EmphasizedDecel)) { -it / 4 }) togetherWith
                                    (fadeOut(tween(120)) + slideOutVertically(tween(120)) { it / 5 })
                            }
                        },
                        label = "orders_header_mode",
                    ) { selectionActive ->
                        if (selectionActive) {
                            OrdersSelectionTopBar(
                                selectedCount = selectedCount,
                                allLoadedSelected = allLoadedSelected,
                                isFa = isFa,
                                onExitSelection = onExitSelectionMode,
                                onToggleSelectAll = onToggleSelectAll,
                            )
                        } else {
                            OrdersListHeader(
                                title = strings.navOrders,
                                totalItems = state.totalItems,
                                sortDir = state.sortDir,
                                isFa = isFa,
                                onEnterSelectionMode = onEnterSelectionMode,
                                onToggleSort = onToggleSort,
                            )
                        }
                    }

                    OrdersSearchBar(
                        query = state.searchQuery,
                        isFa = isFa,
                        onQueryChange = onSearchChange,
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "filter_any") {
                            OrdersStatusFilterChip(
                                label = strings.all,
                                count = null,
                                dotColor = null,
                                selected = state.statusFilter == "any" || state.statusFilter.isBlank(),
                                isFa = isFa,
                                onClick = { onStatusFilterChange("any") },
                                modifier = Modifier.testTag("orders_filter_any"),
                            )
                        }
                        itemsIndexed(
                            items = orderStatuses,
                            key = { index, opt -> "${opt.slug}_$index" },
                        ) { _, opt ->
                            val (label, dotColor) = orderStatusStyle(opt.slug, isFa, opt.label)
                            OrdersStatusFilterChip(
                                label = label,
                                count = opt.count.takeIf { it > 0 },
                                dotColor = dotColor,
                                selected = OrderStatusHelper.normalizeSlug(state.statusFilter) == opt.slug,
                                isFa = isFa,
                                onClick = { onStatusFilterChange(opt.slug) },
                                modifier = Modifier.testTag("orders_filter_${opt.slug}"),
                            )
                        }
                    }

                    OrdersSyncStatusBar(
                        isOnline = isOnline,
                        lastSyncLabel = lastOrdersLabel,
                        isFa = isFa,
                    )
                }

                AnimatedContent(
                    targetState = viewState,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            fadeIn(tween(transitionDuration, easing = WooMotion.EmphasizedDecel)) togetherWith
                                fadeOut(tween(140))
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    label = "orders_view_state",
                ) { currentView ->
                    when (currentView) {
                        OrdersViewState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                OrdersListLoadingSkeleton()
                            }
                        }
                        OrdersViewState.Error -> {
                            val err = state.error
                            if (err != null) {
                                ErrorStateView(
                                    title = if (isFa) "خطا در بارگذاری سفارش‌ها" else "Failed to load orders",
                                    message = err.message(language),
                                    hint = err.hint(language),
                                    onRetry = onRefresh,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        OrdersViewState.Empty -> {
                            EmptyStateView(
                                title = if (isFa) "سفارشی یافت نشد" else "No orders found",
                                subtitle = if (hasActiveFilter) {
                                    if (isFa) "فیلتر یا عبارت جستجو را تغییر دهید." else "Try adjusting filters or search terms."
                                } else {
                                    if (isFa) "هنوز سفارشی در این فروشگاه ثبت نشده است." else "No orders have been placed in this store yet."
                                },
                                actionLabel = if (hasActiveFilter) {
                                    if (isFa) "پاک کردن فیلترها" else "Clear filters"
                                } else null,
                                onAction = if (hasActiveFilter) onResetFilters else null,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        OrdersViewState.Populated -> {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val columns = if (maxWidth >= 660.dp) 2 else 1
                                val orderRows = remember(state.items, columns) {
                                    state.items.chunked(columns)
                                }
                                LazyColumn(
                                    state = ordersListState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 1200.dp)
                                        .align(Alignment.TopCenter)
                                        .testTag("orders_list"),
                                    contentPadding = PaddingValues(
                                        start = WooSpacing.screenHorizontal,
                                        end = WooSpacing.screenHorizontal,
                                        bottom = 96.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    itemsIndexed(
                                        items = orderRows,
                                        key = { rowIndex, rowItems ->
                                            if (columns == 1) {
                                                "order_${rowItems.first().id}_$rowIndex"
                                            } else {
                                                "row_${rowIndex}_${rowItems.joinToString("_") { it.id.toString() }}"
                                            }
                                        },
                                    ) { _, rowItems ->
                                        if (columns == 1) {
                                            val order = rowItems.first()
                                            RefinedOrderListCard(
                                                order = order,
                                                currency = currency,
                                                isFa = isFa,
                                                convertIrrToToman = convertIrrToToman,
                                                language = language,
                                                calendarType = calendarType,
                                                zoneId = zoneId,
                                                customStatusLabel = statusLabels[OrderStatusHelper.normalizeSlug(order.status)],
                                                isSelectionMode = isSelectionMode,
                                                isSelected = order.id in selectedOrderIds,
                                                onToggleSelect = { onToggleSelectOrder(order.id) },
                                                onOpenOrder = { onOpenOrder(order.id) },
                                                onOpenInvoice = { onOpenInvoice(order) },
                                                modifier = if (reducedMotion) Modifier else Modifier.animateItem(),
                                            )
                                        } else {
                                            Row(
                                                modifier = (if (reducedMotion) Modifier else Modifier.animateItem())
                                                    .fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                rowItems.forEach { order ->
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        RefinedOrderListCard(
                                                            order = order,
                                                            currency = currency,
                                                            isFa = isFa,
                                                            convertIrrToToman = convertIrrToToman,
                                                            language = language,
                                                            calendarType = calendarType,
                                                            zoneId = zoneId,
                                                            customStatusLabel = statusLabels[OrderStatusHelper.normalizeSlug(order.status)],
                                                            isSelectionMode = isSelectionMode,
                                                            isSelected = order.id in selectedOrderIds,
                                                            onToggleSelect = { onToggleSelectOrder(order.id) },
                                                            onOpenOrder = { onOpenOrder(order.id) },
                                                            onOpenInvoice = { onOpenInvoice(order) },
                                                        )
                                                    }
                                                }
                                                if (rowItems.size < columns) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                    if (state.page < state.totalPages) {
                                        item(key = "orders_load_more") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (state.isLoadingMore) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(28.dp),
                                                        strokeWidth = 2.5.dp,
                                                    )
                                                } else {
                                                    OutlinedButton(
                                                        onClick = onLoadMore,
                                                        shape = RoundedCornerShape(WooRadius.pill),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("orders_load_more_button"),
                                                    ) {
                                                        SingleLineLabel(if (isFa) "سفارش‌های بیشتر" else "Load More")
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
private fun CreateOrderDialog(
    isFa: Boolean,
    products: List<com.example.domain.model.Product>,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, String, Long, Int, String) -> Unit,
) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var productIdText by remember { mutableStateOf(products.firstOrNull()?.id?.toString().orEmpty()) }
    var qtyText by remember { mutableStateOf("1") }
    var note by remember { mutableStateOf("") }

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isFa) "ثبت سفارش جدید" else "Create Order",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            OutlinedTextField(firstName, { firstName = it }, label = { Text(if (isFa) "نام" else "First name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(lastName, { lastName = it }, label = { Text(if (isFa) "نام خانوادگی" else "Last name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(phone, { phone = it }, label = { Text(if (isFa) "تلفن" else "Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(email, { email = it }, label = { Text(if (isFa) "ایمیل" else "Email") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(city, { city = it }, label = { Text(if (isFa) "شهر" else "City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(address, { address = it }, label = { Text(if (isFa) "آدرس" else "Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(productIdText, { productIdText = it }, label = { Text(if (isFa) "شناسه محصول (Product ID)" else "Product ID") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(qtyText, { qtyText = it }, label = { Text(if (isFa) "تعداد" else "Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(note, { note = it }, label = { Text(if (isFa) "یادداشت سفارش" else "Order note") }, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = {
                    val pid = productIdText.toLongOrNull() ?: return@Button
                    val qty = (qtyText.toIntOrNull() ?: 1).coerceAtLeast(1)
                    onSubmit(firstName, lastName, email, phone, address, city, pid, qty, note)
                },
                modifier = btnModifier,
            ) { SingleLineLabel(if (isFa) "ثبت سفارش" else "Create") }
        },
        dismissButton = { btnModifier ->
            TextButton(onClick = onDismiss, modifier = btnModifier) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}

@Composable
fun OrderDetailScreen(
    orderId: Long,
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val orderStatuses by viewModel.orderStatuses.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val canWrite = store?.canWrite != false
    val statusLabels = remember(orderStatuses) {
        orderStatuses.associate { OrderStatusHelper.normalizeSlug(it.slug) to it.label }
    }
    val scope = rememberCoroutineScope()

    var order by remember { mutableStateOf<Order?>(null) }
    var notes by remember { mutableStateOf<List<OrderNote>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isFromCache by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<com.example.core.common.AppError?>(null) }
    var retryToken by remember { mutableIntStateOf(0) }
    var noteText by remember { mutableStateOf("") }
    var isCustomerNote by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRefundDialog by remember { mutableStateOf(false) }
    var showInvoiceDialog by remember { mutableStateOf(false) }
    var trackingInput by remember { mutableStateOf("") }
    var isSavingTracking by remember { mutableStateOf(false) }
    var showTrackingNoteConfirm by remember { mutableStateOf(false) }
    var pendingNoteTrackingCode by remember { mutableStateOf("") }
    var showTrackingSmsDialog by remember { mutableStateOf(false) }

    val zoneId = remember(store?.timezone) {
        runCatching { ZoneId.of(store?.timezone ?: "UTC") }.getOrDefault(ZoneId.systemDefault())
    }

    LaunchedEffect(order?.id, order?.trackingCode) {
        val loaded = order
        if (loaded != null) {
            trackingInput = loaded.trackingCode
        }
    }

    LaunchedEffect(orderId, store?.id, retryToken) {
        val active = store ?: return@LaunchedEffect
        loadError = null
        // Reset displayed order when switching store or orderId so stale data never leaks.
        order = null
        trackingInput = ""
        isSavingTracking = false
        showTrackingNoteConfirm = false
        pendingNoteTrackingCode = ""
        showTrackingSmsDialog = false
        isFromCache = false
        notes = emptyList()
        isLoading = true

        // Show cached order immediately if available (crucial for fast notification deep-linking & offline use).
        val cached = viewModel.container.repository.getCachedOrder(active.id, orderId)
        if (cached != null) {
            order = cached
            trackingInput = cached.trackingCode
            isFromCache = true
            isLoading = false
        }

        when (val res = viewModel.container.repository.getOrder(active, orderId)) {
            is AppResult.Success -> {
                order = res.data
                isFromCache = !isOnline
                loadError = null
            }
            is AppResult.Error -> {
                loadError = res.error
                if (order == null) {
                    viewModel.emitMessage(res.error.message(settings.language))
                }
            }
        }
        if (isOnline && order != null) {
            when (val notesRes = viewModel.container.repository.getOrderNotes(active, orderId)) {
                is AppResult.Success -> notes = notesRes.data
                is AppResult.Error -> Unit
            }
        }
        isLoading = false
    }

    OrderDetailContent(
        order = order,
        notes = notes,
        isLoading = isLoading,
        isFromCache = isFromCache,
        loadError = loadError,
        isOnline = isOnline,
        canWrite = canWrite,
        orderStatuses = orderStatuses,
        statusLabels = statusLabels,
        currencyFallback = store?.currencyCode ?: "IRR",
        convertIrrToToman = settings.convertIrrToToman,
        language = settings.language,
        calendarType = settings.calendarType,
        zoneId = zoneId,
        trackingInput = trackingInput,
        isSavingTracking = isSavingTracking,
        noteText = noteText,
        isCustomerNote = isCustomerNote,
        onBack = onBack,
        onRetry = { retryToken++ },
        onShare = { o ->
            val summary = "${store?.name ?: "WooManager"} - #${o.number}\n" +
                "${o.customerDisplayName} | ${o.billing.phone}\n" +
                CurrencyFormatter.format(o.total, o.currency, settings.convertIrrToToman, settings.language)
            ExternalActions.shareText(context, summary, if (isFa) "اشتراک‌گذاری سفارش" else "Share Order")
        },
        onOpenInvoice = { showInvoiceDialog = true },
        onOpenRefund = { showRefundDialog = true },
        onRequestDelete = { showDeleteConfirm = true },
        onChangeStatus = { slug ->
            val current = order ?: return@OrderDetailContent
            viewModel.updateOrderStatus(current.id, slug) { updated ->
                if (updated != null) order = updated
            }
        },
        onDialPhone = { phone -> ExternalActions.dialPhone(context, phone) },
        onQuickSmsCustomer = { o ->
            ExternalActions.sendSms(context, o.billing.phone, "${if (isFa) "سفارش" else "Order"} #${o.number}")
        },
        onEmailCustomer = { o ->
            ExternalActions.sendEmail(context, o.billing.email, "Order #${o.number}")
        },
        onTrackingInputChange = { trackingInput = it },
        onSaveTracking = {
            val current = order ?: return@OrderDetailContent
            val normalized = OrderTrackingHelper.normalizeCode(trackingInput)
            if (normalized.isBlank()) {
                viewModel.emitMessage(
                    if (isFa) "کد رهگیری پستی را وارد کنید."
                    else "Enter a postal tracking code.",
                )
                return@OrderDetailContent
            }
            isSavingTracking = true
            viewModel.updateOrderTrackingCode(
                orderId = current.id,
                trackingCode = normalized,
                existingMetaId = current.trackingMetaId,
            ) { updated ->
                isSavingTracking = false
                if (updated != null) {
                    order = updated
                    val savedCode = updated.trackingCode.ifBlank { normalized }
                    trackingInput = savedCode
                    pendingNoteTrackingCode = savedCode
                    showTrackingNoteConfirm = true
                }
            }
        },
        onAddTrackingAsCustomerNote = {
            val current = order ?: return@OrderDetailContent
            val code = current.trackingCode.ifBlank { OrderTrackingHelper.normalizeCode(trackingInput) }
            if (code.isNotBlank()) {
                pendingNoteTrackingCode = code
                showTrackingNoteConfirm = true
            }
        },
        onOpenTrackingSmsDialog = {
            val current = order ?: return@OrderDetailContent
            if (current.billing.phone.isBlank()) {
                viewModel.emitMessage(
                    if (isFa) "شماره تماس مشتری ثبت نشده است."
                    else "No customer phone number on file.",
                )
            } else {
                showTrackingSmsDialog = true
            }
        },
        onCopyTracking = { code ->
            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("tracking_code", code))
            viewModel.emitMessage(if (isFa) "کد رهگیری کپی شد." else "Tracking code copied.")
        },
        onNoteTextChange = { noteText = it },
        onCustomerNoteChange = { isCustomerNote = it },
        onSendNote = {
            val active = store ?: return@OrderDetailContent
            val current = order ?: return@OrderDetailContent
            val trimmed = noteText.trim()
            if (trimmed.isEmpty()) return@OrderDetailContent
            scope.launch {
                when (val res = viewModel.container.repository.addOrderNote(active, current.id, trimmed, isCustomerNote)) {
                    is AppResult.Success -> {
                        notes = listOf(res.data) + notes
                        noteText = ""
                        viewModel.emitMessage(if (isFa) "یادداشت ثبت شد." else "Note added.")
                    }
                    is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                }
            }
        },
    )

    val currentOrder = order
    if (showDeleteConfirm && currentOrder != null) {
        ConfirmActionDialog(
            title = if (isFa) "حذف سفارش" else "Delete Order",
            message = if (isFa) "آیا از انتقال این سفارش به زباله‌دان مطمئن هستید؟" else "Move this order to trash?",
            confirmText = strings.delete,
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteOrder(currentOrder.id, onBack)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    val activeStore = store
    if (showRefundDialog && currentOrder != null && activeStore != null) {
        RefundConfirmDialog(
            order = currentOrder,
            isFa = isFa,
            onDismiss = { showRefundDialog = false },
            onConfirm = { amount, reason, apiRefund ->
                scope.launch {
                    when (val res = viewModel.container.repository.createOrderRefund(activeStore, currentOrder.id, amount, reason, apiRefund)) {
                        is AppResult.Success -> {
                            showRefundDialog = false
                            viewModel.emitMessage(if (isFa) "بازپرداخت در ووکامرس ثبت شد." else "Refund registered in WooCommerce.")
                            when (val refreshed = viewModel.container.repository.getOrder(activeStore, currentOrder.id)) {
                                is AppResult.Success -> order = refreshed.data
                                is AppResult.Error -> Unit
                            }
                        }
                        is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                    }
                }
            },
        )
    }

    if (showInvoiceDialog && currentOrder != null) {
        InvoicePreviewDialog(
            order = currentOrder,
            store = store,
            customStatusLabel = statusLabels[OrderStatusHelper.normalizeSlug(currentOrder.status)],
            viewModel = viewModel,
            onDismiss = { showInvoiceDialog = false },
        )
    }

    if (showTrackingNoteConfirm && currentOrder != null && activeStore != null && pendingNoteTrackingCode.isNotBlank()) {
        val notePreview = OrderTrackingHelper.formatCustomerNote(pendingNoteTrackingCode, isFa)
        ConfirmTrackingNoteDialog(
            notePreview = notePreview,
            isFa = isFa,
            hasPhone = currentOrder.billing.phone.isNotBlank(),
            onDismiss = { showTrackingNoteConfirm = false },
            onConfirm = {
                showTrackingNoteConfirm = false
                scope.launch {
                    when (
                        val res = viewModel.container.repository.addOrderNote(
                            store = activeStore,
                            orderId = currentOrder.id,
                            note = notePreview,
                            customerNote = true,
                        )
                    ) {
                        is AppResult.Success -> {
                            notes = listOf(res.data) + notes
                            viewModel.emitMessage(
                                if (isFa) "کد رهگیری به عنوان یادداشت مشتری ثبت شد."
                                else "Tracking code added as a customer note.",
                            )
                        }
                        is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                    }
                }
            },
            onSendSmsAfter = {
                showTrackingNoteConfirm = false
                showTrackingSmsDialog = true
            },
        )
    }

    if (showTrackingSmsDialog && currentOrder != null) {
        val activeCode = currentOrder.trackingCode.ifBlank { OrderTrackingHelper.normalizeCode(trackingInput) }
        TrackingSmsDialog(
            order = currentOrder,
            storeName = store?.name.orEmpty(),
            trackingCode = activeCode,
            initialTemplate = settings.trackingSmsTemplate,
            isFa = isFa,
            onDismiss = { showTrackingSmsDialog = false },
            onLaunchSms = { template, renderedBody, saveTemplate ->
                if (saveTemplate) {
                    viewModel.updateTrackingSmsTemplate(template)
                }
                showTrackingSmsDialog = false
                val launched = ExternalActions.sendSms(context, currentOrder.billing.phone, renderedBody)
                if (!launched) {
                    viewModel.emitMessage(
                        if (isFa) "برنامه پیامک روی دستگاه یافت نشد."
                        else "No SMS app available on this device.",
                    )
                }
            },
        )
    }
}

