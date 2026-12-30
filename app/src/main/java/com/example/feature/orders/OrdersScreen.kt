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

@OptIn(ExperimentalMaterial3Api::class)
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (order != null) "${if (isFa) "سفارش" else "Order"} #${PersianNumbers.formatDigits(order!!.number, isFa)}"
                        else if (isFa) "جزئیات سفارش" else "Order Detail",
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    val o = order
                    if (o != null) {
                        IconButton(
                            onClick = { showInvoiceDialog = true },
                            modifier = Modifier.testTag("order_detail_invoice_icon"),
                        ) {
                            Icon(
                                Icons.Outlined.ReceiptLong,
                                contentDescription = if (isFa) "صدور فاکتور PDF" else "Invoice PDF",
                            )
                        }
                        IconButton(onClick = {
                            val summary = "${store?.name ?: "WooManager"} - #${o.number}\n" +
                                "${o.customerDisplayName} | ${o.billing.phone}\n" +
                                "${CurrencyFormatter.format(o.total, o.currency, settings.convertIrrToToman, settings.language)}"
                            ExternalActions.shareText(context, summary, if (isFa) "اشتراک‌گذاری سفارش" else "Share Order")
                        }) {
                            Icon(Icons.Outlined.Share, contentDescription = if (isFa) "اشتراک‌گذاری" else "Share")
                        }
                        if (isOnline && store?.canWrite != false) {
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = CrimsonError)
                            }
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (isLoading || order == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isLoading) {
                    repeat(4) { SkeletonBox(heightDp = 110) }
                } else {
                    val err = loadError
                    val isNotFound = err?.httpCode == 404
                    ErrorStateView(
                        title = when {
                            isNotFound -> if (isFa) "این سفارش حذف شده یا یافت نشد" else "Order deleted or not found"
                            !isOnline -> if (isFa) "این سفارش در حافظه محلی موجود نیست" else "Order not available offline"
                            else -> if (isFa) "خطا در دریافت سفارش" else "Failed to load order"
                        },
                        message = err?.message(settings.language)
                            ?: if (isFa) "امکان دریافت اطلاعات این سفارش وجود ندارد." else "Unable to retrieve this order.",
                        hint = err?.hint(settings.language).orEmpty(),
                        onRetry = { retryToken++ },
                    )
                }
            }
            return@Scaffold
        }

        val o = order!!
        val currency = o.currency.ifBlank { store?.currencyCode ?: "IRR" }
        fun money(v: java.math.BigDecimal) =
            CurrencyFormatter.format(v, currency, settings.convertIrrToToman, settings.language)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val isWide = maxWidth >= 820.dp
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1140.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isFromCache || !isOnline || loadError != null) {
                    item {
                        val bannerFontScale = LocalDensity.current.fontScale
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                val stackAction = loadError != null && isOnline && shouldStackRow(maxWidth, bannerFontScale, 320f)
                                val bannerText: @Composable (Modifier) -> Unit = { m ->
                                    Row(
                                        modifier = m,
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (!isOnline) Icons.Outlined.CloudOff else Icons.Outlined.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = when {
                                                !isOnline -> if (isFa) "حالت آفلاین • نمایش نسخه ذخیره‌شده سفارش" else "Offline • Showing cached order"
                                                loadError != null -> if (isFa) "نمایش نسخه کش‌شده • خطا در بروزرسانی" else "Showing cached copy • Refresh failed"
                                                else -> if (isFa) "در حال بروزرسانی از سرور..." else "Refreshing from store..."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                                if (stackAction) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        bannerText(Modifier.fillMaxWidth())
                                        TextButton(
                                            onClick = { retryToken++ },
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        ) {
                                            SingleLineLabel(strings.retry, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        bannerText(Modifier.weight(1f))
                                        if (loadError != null && isOnline) {
                                            TextButton(
                                                onClick = { retryToken++ },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) {
                                                SingleLineLabel(strings.retry, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (isWide) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OrderDetailStatusCard(
                                    o = o,
                                    isFa = isFa,
                                    isOnline = isOnline,
                                    canWrite = store?.canWrite != false,
                                    orderStatuses = orderStatuses,
                                    statusLabels = statusLabels,
                                    zoneId = zoneId,
                                    calendarType = settings.calendarType,
                                    language = settings.language,
                                    onChangeStatus = { slug ->
                                        viewModel.updateOrderStatus(o.id, slug) { updated ->
                                            if (updated != null) order = updated
                                        }
                                    },
                                    onOpenInvoice = { showInvoiceDialog = true },
                                    onOpenRefund = { showRefundDialog = true },
                                )
                                OrderDetailCustomerCard(o = o, isFa = isFa)
                                OrderDetailTrackingCard(
                                    o = o,
                                    isFa = isFa,
                                    isOnline = isOnline,
                                    canWrite = store?.canWrite != false,
                                    trackingInput = trackingInput,
                                    onTrackingInputChange = { trackingInput = it },
                                    isSaving = isSavingTracking,
                                    onSaveTracking = {
                                        val normalized = OrderTrackingHelper.normalizeCode(trackingInput)
                                        if (normalized.isBlank()) {
                                            viewModel.emitMessage(
                                                if (isFa) "کد رهگیری پستی را وارد کنید."
                                                else "Enter a postal tracking code."
                                            )
                                            return@OrderDetailTrackingCard
                                        }
                                        isSavingTracking = true
                                        viewModel.updateOrderTrackingCode(
                                            orderId = o.id,
                                            trackingCode = normalized,
                                            existingMetaId = o.trackingMetaId,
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
                                    onAddAsCustomerNote = {
                                        val code = o.trackingCode.ifBlank { OrderTrackingHelper.normalizeCode(trackingInput) }
                                        if (code.isNotBlank()) {
                                            pendingNoteTrackingCode = code
                                            showTrackingNoteConfirm = true
                                        }
                                    },
                                    onOpenSmsDialog = {
                                        if (o.billing.phone.isBlank()) {
                                            viewModel.emitMessage(
                                                if (isFa) "شماره تماس مشتری ثبت نشده است."
                                                else "No customer phone number on file."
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
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OrderDetailLineItemsCard(o = o, isFa = isFa, money = ::money)
                                OrderDetailTotalsCard(o = o, isFa = isFa, strings = strings, money = ::money)
                                OrderDetailNotesCard(
                                    o = o,
                                    notes = notes,
                                    isFa = isFa,
                                    isOnline = isOnline,
                                    canWrite = store?.canWrite != false,
                                    zoneId = zoneId,
                                    calendarType = settings.calendarType,
                                    language = settings.language,
                                    noteText = noteText,
                                    onNoteTextChange = { noteText = it },
                                    isCustomerNote = isCustomerNote,
                                    onCustomerNoteChange = { isCustomerNote = it },
                                    onSendNote = {
                                        val active = store ?: return@OrderDetailNotesCard
                                        val trimmed = noteText.trim()
                                        if (trimmed.isEmpty()) return@OrderDetailNotesCard
                                        scope.launch {
                                            when (val res = viewModel.container.repository.addOrderNote(active, o.id, trimmed, isCustomerNote)) {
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
                            }
                        }
                    }
                } else {
                    item {
                        OrderDetailStatusCard(
                            o = o,
                            isFa = isFa,
                            isOnline = isOnline,
                            canWrite = store?.canWrite != false,
                            orderStatuses = orderStatuses,
                            statusLabels = statusLabels,
                            zoneId = zoneId,
                            calendarType = settings.calendarType,
                            language = settings.language,
                            onChangeStatus = { slug ->
                                viewModel.updateOrderStatus(o.id, slug) { updated ->
                                    if (updated != null) order = updated
                                }
                            },
                            onOpenInvoice = { showInvoiceDialog = true },
                            onOpenRefund = { showRefundDialog = true },
                        )
                    }
                    item { OrderDetailCustomerCard(o = o, isFa = isFa) }
                    item {
                        OrderDetailTrackingCard(
                            o = o,
                            isFa = isFa,
                            isOnline = isOnline,
                            canWrite = store?.canWrite != false,
                            trackingInput = trackingInput,
                            onTrackingInputChange = { trackingInput = it },
                            isSaving = isSavingTracking,
                            onSaveTracking = {
                                val normalized = OrderTrackingHelper.normalizeCode(trackingInput)
                                if (normalized.isBlank()) {
                                    viewModel.emitMessage(
                                        if (isFa) "کد رهگیری پستی را وارد کنید."
                                        else "Enter a postal tracking code."
                                    )
                                    return@OrderDetailTrackingCard
                                }
                                isSavingTracking = true
                                viewModel.updateOrderTrackingCode(
                                    orderId = o.id,
                                    trackingCode = normalized,
                                    existingMetaId = o.trackingMetaId,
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
                            onAddAsCustomerNote = {
                                val code = o.trackingCode.ifBlank { OrderTrackingHelper.normalizeCode(trackingInput) }
                                if (code.isNotBlank()) {
                                    pendingNoteTrackingCode = code
                                    showTrackingNoteConfirm = true
                                }
                            },
                            onOpenSmsDialog = {
                                if (o.billing.phone.isBlank()) {
                                    viewModel.emitMessage(
                                        if (isFa) "شماره تماس مشتری ثبت نشده است."
                                        else "No customer phone number on file."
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
                        )
                    }
                    item { OrderDetailLineItemsCard(o = o, isFa = isFa, money = ::money) }
                    item { OrderDetailTotalsCard(o = o, isFa = isFa, strings = strings, money = ::money) }
                    item {
                        OrderDetailNotesCard(
                            o = o,
                            notes = notes,
                            isFa = isFa,
                            isOnline = isOnline,
                            canWrite = store?.canWrite != false,
                            zoneId = zoneId,
                            calendarType = settings.calendarType,
                            language = settings.language,
                            noteText = noteText,
                            onNoteTextChange = { noteText = it },
                            isCustomerNote = isCustomerNote,
                            onCustomerNoteChange = { isCustomerNote = it },
                            onSendNote = {
                                val active = store ?: return@OrderDetailNotesCard
                                val trimmed = noteText.trim()
                                if (trimmed.isEmpty()) return@OrderDetailNotesCard
                                scope.launch {
                                    when (val res = viewModel.container.repository.addOrderNote(active, o.id, trimmed, isCustomerNote)) {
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
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && order != null) {
        ConfirmActionDialog(
            title = if (isFa) "حذف سفارش" else "Delete Order",
            message = if (isFa) "آیا از انتقال این سفارش به زباله‌دان مطمئن هستید؟" else "Move this order to trash?",
            confirmText = strings.delete,
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteOrder(order!!.id, onBack)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (showRefundDialog && order != null && store != null) {
        RefundConfirmDialog(
            order = order!!,
            isFa = isFa,
            onDismiss = { showRefundDialog = false },
            onConfirm = { amount, reason, apiRefund ->
                scope.launch {
                    when (val res = viewModel.container.repository.createOrderRefund(store!!, order!!.id, amount, reason, apiRefund)) {
                        is AppResult.Success -> {
                            showRefundDialog = false
                            viewModel.emitMessage(if (isFa) "بازپرداخت در ووکامرس ثبت شد." else "Refund registered in WooCommerce.")
                            when (val refreshed = viewModel.container.repository.getOrder(store!!, order!!.id)) {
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

    if (showInvoiceDialog && order != null) {
        InvoicePreviewDialog(
            order = order!!,
            store = store,
            customStatusLabel = statusLabels[OrderStatusHelper.normalizeSlug(order!!.status)],
            viewModel = viewModel,
            onDismiss = { showInvoiceDialog = false },
        )
    }

    if (showTrackingNoteConfirm && order != null && store != null && pendingNoteTrackingCode.isNotBlank()) {
        val currentOrder = order!!
        val notePreview = OrderTrackingHelper.formatCustomerNote(pendingNoteTrackingCode, isFa)
        ConfirmTrackingNoteDialog(
            notePreview = notePreview,
            isFa = isFa,
            hasPhone = currentOrder.billing.phone.isNotBlank(),
            onDismiss = {
                showTrackingNoteConfirm = false
            },
            onConfirm = {
                val active = store ?: return@ConfirmTrackingNoteDialog
                showTrackingNoteConfirm = false
                scope.launch {
                    when (
                        val res = viewModel.container.repository.addOrderNote(
                            store = active,
                            orderId = currentOrder.id,
                            note = notePreview,
                            customerNote = true,
                        )
                    ) {
                        is AppResult.Success -> {
                            notes = listOf(res.data) + notes
                            viewModel.emitMessage(
                                if (isFa) "کد رهگیری به عنوان یادداشت مشتری ثبت شد."
                                else "Tracking code added as a customer note."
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

    if (showTrackingSmsDialog && order != null) {
        val currentOrder = order!!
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
                        else "No SMS app available on this device."
                    )
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderDetailStatusCard(
    o: Order,
    isFa: Boolean,
    isOnline: Boolean,
    canWrite: Boolean,
    orderStatuses: List<com.example.domain.model.OrderStatusOption>,
    statusLabels: Map<String, String>,
    zoneId: ZoneId,
    calendarType: com.example.core.localization.CalendarType,
    language: AppLanguage,
    onChangeStatus: (String) -> Unit,
    onOpenInvoice: () -> Unit,
    onOpenRefund: () -> Unit,
) {
    WooCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                OrderStatusBadge(
                    status = o.status,
                    isFa = isFa,
                    customLabel = statusLabels[OrderStatusHelper.normalizeSlug(o.status)],
                )
                Text(
                    text = JalaliCalendar.formatDateTime(o.dateCreated, zoneId, calendarType, language),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = if (isFa) "تغییر وضعیت سفارش" else "Change Status",
                style = MaterialTheme.typography.labelLarge,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(orderStatuses, key = { it.slug }) { opt ->
                    val label = orderStatusStyle(opt.slug, isFa, opt.label).first
                    val isSelected = OrderStatusHelper.normalizeSlug(o.status) == opt.slug
                    FilterChip(
                        selected = isSelected,
                        enabled = isOnline && canWrite,
                        onClick = { if (!isSelected) onChangeStatus(opt.slug) },
                        label = { SingleLineLabel(label, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
            Button(
                onClick = onOpenInvoice,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_invoice_dialog_button"),
            ) {
                Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                SingleLineLabel(if (isFa) "صدور فاکتور PDF" else "PDF Invoice")
            }
            if (isOnline && canWrite) {
                OutlinedButton(
                    onClick = onOpenRefund,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_refund_dialog_button"),
                ) {
                    Icon(Icons.Outlined.CurrencyExchange, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    SingleLineLabel(if (isFa) "ثبت بازپرداخت" else "Register Refund")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderDetailCustomerCard(o: Order, isFa: Boolean) {
    val context = LocalContext.current
    WooCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(title = if (isFa) "اطلاعات مشتری" else "Customer Information")
            Text(o.customerDisplayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (o.billing.phone.isNotBlank()) Text(o.billing.phone, style = MaterialTheme.typography.bodyMedium)
            if (o.billing.email.isNotBlank()) Text(o.billing.email, style = MaterialTheme.typography.bodyMedium)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (o.billing.phone.isNotBlank()) {
                    FilledTonalButton(
                        onClick = { ExternalActions.dialPhone(context, o.billing.phone) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "تماس" else "Call")
                    }
                    FilledTonalButton(
                        onClick = {
                            ExternalActions.sendSms(context, o.billing.phone, "${if (isFa) "سفارش" else "Order"} #${o.number}")
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "پیامک" else "SMS")
                    }
                }
                if (o.billing.email.isNotBlank()) {
                    FilledTonalButton(
                        onClick = {
                            ExternalActions.sendEmail(context, o.billing.email, "Order #${o.number}")
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "ایمیل" else "Email")
                    }
                }
            }
            val billingLocalized = o.billing.formatLocalized(isFa)
            if (billingLocalized.isNotBlank()) {
                HorizontalDivider()
                Text(if (isFa) "آدرس صورتحساب" else "Billing Address", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(billingLocalized, style = MaterialTheme.typography.bodySmall)
            }
            val shippingLocalized = o.shipping.formatLocalized(isFa)
            if (shippingLocalized.isNotBlank()) {
                Text(if (isFa) "آدرس ارسال" else "Shipping Address", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(shippingLocalized, style = MaterialTheme.typography.bodySmall)
            }
            if (o.paymentMethodTitle.isNotBlank()) {
                Text("${if (isFa) "روش پرداخت:" else "Payment:"} ${o.paymentMethodTitle}", style = MaterialTheme.typography.bodySmall)
            }
            if (o.shippingMethodTitle.isNotBlank()) {
                Text("${if (isFa) "روش ارسال:" else "Shipping:"} ${o.shippingMethodTitle}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun OrderDetailLineItemsCard(
    o: Order,
    isFa: Boolean,
    money: (java.math.BigDecimal) -> String,
) {
    val fontScale = LocalDensity.current.fontScale
    WooCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(title = if (isFa) "اقلام سفارش" else "Line Items")
            o.lineItems.forEachIndexed { idx, line ->
                val priceText = money(line.total)
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackPrice = shouldStackRow(maxWidth, fontScale, 320f)
                    if (stackPrice) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AsyncImage(
                                    model = line.imageUrl,
                                    contentDescription = line.name,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentScale = ContentScale.Crop,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(line.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = "${if (isFa) "تعداد" else "Qty"}: ${PersianNumbers.formatDigits(line.quantity.toString(), isFa)}" +
                                            if (line.sku.isNotBlank()) " • SKU: ${line.sku}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = priceText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 58.dp),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AsyncImage(
                                model = line.imageUrl,
                                contentDescription = line.name,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentScale = ContentScale.Crop,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(line.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "${if (isFa) "تعداد" else "Qty"}: ${PersianNumbers.formatDigits(line.quantity.toString(), isFa)}" +
                                        if (line.sku.isNotBlank()) " • SKU: ${line.sku}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(priceText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (idx < o.lineItems.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun OrderDetailTotalsCard(
    o: Order,
    isFa: Boolean,
    strings: com.example.core.localization.AppStrings,
    money: (java.math.BigDecimal) -> String,
) {
    WooCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = if (isFa) "خلاصه مالی" else "Order Totals")
            OrderMoneyRow(strings.tax, money(o.totalTax))
            OrderMoneyRow(strings.shipping, money(o.shippingTotal))
            OrderMoneyRow(strings.discount, money(o.discountTotal))
            if (o.totalRefunded > java.math.BigDecimal.ZERO) {
                OrderMoneyRow(strings.refunds, "-${money(o.totalRefunded)}", CrimsonError)
            }
            HorizontalDivider()
            OrderMoneyRow(
                label = if (isFa) "مبلغ نهایی" else "Grand Total",
                value = money(o.total),
                valueColor = MaterialTheme.colorScheme.primary,
                bold = true,
            )
        }
    }
}

@Composable
private fun OrderDetailNotesCard(
    o: Order,
    notes: List<OrderNote>,
    isFa: Boolean,
    isOnline: Boolean,
    canWrite: Boolean,
    zoneId: ZoneId,
    calendarType: com.example.core.localization.CalendarType,
    language: AppLanguage,
    noteText: String,
    onNoteTextChange: (String) -> Unit,
    isCustomerNote: Boolean,
    onCustomerNoteChange: (Boolean) -> Unit,
    onSendNote: () -> Unit,
) {
    WooCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(title = if (isFa) "یادداشت‌های سفارش" else "Order Notes")
            if (o.customerNote.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = "${if (isFa) "یادداشت خریدار:" else "Customer note:"} ${o.customerNote}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            notes.forEach { n ->
                Surface(
                    color = if (n.customerNote) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(n.note, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${if (n.customerNote) (if (isFa) "قابل مشاهده برای مشتری" else "Customer note") else (if (isFa) "یادداشت خصوصی" else "Private note")} • ${JalaliCalendar.formatDateTime(n.dateCreated, zoneId, calendarType, language)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (isOnline && canWrite) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isCustomerNote, onCheckedChange = onCustomerNoteChange)
                    Text(
                        if (isFa) "ارسال برای مشتری (نمایش عمومی)" else "Visible to customer",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = onNoteTextChange,
                        placeholder = { Text(if (isFa) "متن یادداشت..." else "Write a note...") },
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onSendNote,
                        modifier = Modifier.testTag("send_order_note_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun RefundConfirmDialog(
    order: Order,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Boolean) -> Unit,
) {
    var amount by remember { mutableStateOf(order.total.toPlainString()) }
    var reason by remember { mutableStateOf("") }
    var apiRefund by remember { mutableStateOf(false) }

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isFa) "تأیید نهایی بازپرداخت" else "Confirm Refund",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isFa) {
                        "هشدار مالی: ثبت بازپرداخت در ووکامرس الزاماً به معنای واریز خودکار وجه از درگاه بانکی نیست. در صورت عدم پشتیبانی درگاه، مبلغ باید دستی بازگردانده شود."
                    } else {
                        "Financial notice: Recording a refund in WooCommerce does not automatically guarantee the payment gateway returns the funds unless supported by the gateway."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(10.dp),
                )
            }
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text(if (isFa) "مبلغ بازپرداخت (${order.currency})" else "Refund Amount (${order.currency})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text(if (isFa) "دلیل بازپرداخت" else "Reason") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = apiRefund, onCheckedChange = { apiRefund = it })
                Text(
                    if (isFa) "تلاش برای بازگشت خودکار وجه از طریق درگاه پرداخت"
                    else "Attempt automatic gateway refund (api_refund)",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = { if (amount.isNotBlank()) onConfirm(amount.trim(), reason.trim(), apiRefund) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                modifier = btnModifier.testTag("confirm_refund_button"),
            ) { SingleLineLabel(if (isFa) "ثبت بازپرداخت" else "Submit Refund") }
        },
        dismissButton = { btnModifier ->
            TextButton(onClick = onDismiss, modifier = btnModifier) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}

@Composable
private fun OrderMoneyRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false,
) {
    AdaptiveKeyValueRow(
        label = label,
        value = value,
        labelStyle = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
        valueStyle = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
        labelColor = MaterialTheme.colorScheme.onSurface,
        valueColor = valueColor,
        labelFontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        valueFontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
        minEffectiveWidthDp = 280f,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderDetailTrackingCard(
    o: Order,
    isFa: Boolean,
    isOnline: Boolean,
    canWrite: Boolean,
    trackingInput: String,
    onTrackingInputChange: (String) -> Unit,
    isSaving: Boolean,
    onSaveTracking: () -> Unit,
    onAddAsCustomerNote: () -> Unit,
    onOpenSmsDialog: () -> Unit,
    onCopyTracking: (String) -> Unit,
) {
    val savedCode = o.trackingCode
    val normalizedInput = OrderTrackingHelper.normalizeCode(trackingInput)
    val fontScale = LocalDensity.current.fontScale

    WooCard(modifier = Modifier.testTag("order_tracking_card")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocalShipping,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (isFa) "کد رهگیری پستی" else "Postal Tracking Code",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (savedCode.isNotBlank()) {
                    Surface(
                        color = StatusCompleted.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("tracking_saved_badge"),
                    ) {
                        SingleLineLabel(
                            text = if (isFa) "ذخیره‌شده" else "Saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusCompleted,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Text(
                text = if (isFa) {
                    "ذخیره در متادیتای سفارش (${OrderTrackingHelper.META_KEY}) بدون نیاز به افزونه"
                } else {
                    "Saved in order meta_data (${OrderTrackingHelper.META_KEY}) without a plugin"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = trackingInput,
                onValueChange = onTrackingInputChange,
                enabled = isOnline && canWrite && !isSaving,
                label = { Text(if (isFa) "کد مرسوله پستی" else "Tracking number") },
                placeholder = { Text(if (isFa) "مثلاً: 123456789012345678901234" else "e.g. 123456789012345678901234") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                trailingIcon = {
                    val copyTarget = normalizedInput.ifBlank { savedCode }
                    if (copyTarget.isNotBlank()) {
                        IconButton(
                            onClick = { onCopyTracking(copyTarget) },
                            modifier = Modifier.testTag("copy_tracking_code_button"),
                        ) {
                            Icon(
                                Icons.Outlined.ContentCopy,
                                contentDescription = if (isFa) "کپی کد رهگیری" else "Copy tracking code",
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_tracking_code_input"),
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackActions = shouldStackRow(maxWidth, fontScale, 320f)
                val saveButton: @Composable (Modifier) -> Unit = { m ->
                    Button(
                        onClick = onSaveTracking,
                        enabled = isOnline && canWrite && !isSaving && normalizedInput.isNotBlank(),
                        modifier = m
                            .heightIn(min = 48.dp)
                            .testTag("save_tracking_code_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        SingleLineLabel(
                            if (savedCode.isNotBlank()) {
                                if (isFa) "به‌روزرسانی" else "Update"
                            } else {
                                if (isFa) "ذخیره کد رهگیری" else "Save Tracking"
                            }
                        )
                    }
                }
                val smsButton: @Composable (Modifier) -> Unit = { m ->
                    FilledTonalButton(
                        onClick = onOpenSmsDialog,
                        enabled = savedCode.isNotBlank() || normalizedInput.isNotBlank(),
                        modifier = m
                            .heightIn(min = 48.dp)
                            .testTag("open_tracking_sms_button"),
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "ارسال پیامک" else "Send SMS")
                    }
                }

                if (stackActions) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        saveButton(Modifier.fillMaxWidth())
                        smsButton(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        saveButton(Modifier.weight(1f))
                        smsButton(Modifier.weight(1f))
                    }
                }
            }

            if (savedCode.isNotBlank() && isOnline && canWrite) {
                OutlinedButton(
                    onClick = onAddAsCustomerNote,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("add_tracking_customer_note_button"),
                ) {
                    Icon(Icons.Outlined.MarkEmailRead, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    SingleLineLabel(if (isFa) "ثبت در یادداشت مشتری" else "Add as Customer Note")
                }
            }
        }
    }
}

@Composable
private fun ConfirmTrackingNoteDialog(
    notePreview: String,
    isFa: Boolean,
    hasPhone: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onSendSmsAfter: () -> Unit,
) {
    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.MarkEmailRead,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = if (isFa) "افزودن کد رهگیری به یادداشت مشتری" else "Add Tracking Customer Note",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = if (isFa) {
                    "آیا مایلید این پیام به عنوان یادداشت قابل مشاهده برای مشتری در سفارش ثبت شود؟"
                } else {
                    "Add this message as a customer-visible order note in WooCommerce?"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = notePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Text(
                text = if (isFa) {
                    "در صورت فعال بودن ایمیل‌های ووکامرس، این یادداشت برای خریدار ایمیل نیز خواهد شد."
                } else {
                    "If WooCommerce emails are enabled, the customer will also receive an email notification."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = onConfirm,
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_tracking_note_button"),
            ) {
                SingleLineLabel(if (isFa) "تأیید و ثبت یادداشت" else "Confirm & Add")
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(if (isFa) "بعداً" else "Not Now")
            }
        },
        extraDismissButton = if (hasPhone) {
            { btnModifier ->
                OutlinedButton(
                    onClick = onSendSmsAfter,
                    modifier = btnModifier
                        .heightIn(min = 48.dp)
                        .testTag("tracking_note_open_sms_button"),
                ) {
                    SingleLineLabel(if (isFa) "ارسال پیامک" else "Send SMS")
                }
            }
        } else null,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackingSmsDialog(
    order: Order,
    storeName: String,
    trackingCode: String,
    initialTemplate: String,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onLaunchSms: (template: String, renderedBody: String, saveTemplate: Boolean) -> Unit,
) {
    var template by remember(initialTemplate) { mutableStateOf(initialTemplate) }
    var saveTemplate by remember { mutableStateOf(true) }
    val preview = remember(template, order, storeName, trackingCode) {
        OrderTrackingHelper.renderSmsTemplate(
            template = template,
            order = order,
            storeName = storeName,
            trackingCode = trackingCode,
        )
    }

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Sms,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = if (isFa) "ارسال پیامک کد رهگیری" else "Send Tracking SMS",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = "${if (isFa) "گیرنده:" else "Recipient:"} ${order.billing.phone}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            OutlinedTextField(
                value = template,
                onValueChange = { template = it },
                label = { Text(if (isFa) "قالب پیامک (فارسی)" else "SMS Template (Persian)") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tracking_sms_template_input"),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OrderTrackingHelper.PLACEHOLDERS.forEach { placeholder ->
                    SuggestionChip(
                        onClick = {
                            template = if (template.isBlank() || template.endsWith(" ") || template.endsWith("\n")) {
                                "$template$placeholder"
                            } else {
                                "$template $placeholder"
                            }
                        },
                        label = { SingleLineLabel(placeholder, style = MaterialTheme.typography.labelSmall) },
                    )
                }
                TextButton(
                    onClick = { template = OrderTrackingHelper.DEFAULT_SMS_TEMPLATE_FA },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    SingleLineLabel(
                        if (isFa) "پیش‌فرض" else "Reset",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Text(
                text = if (isFa) "پیش‌نمایش پیام" else "Message Preview",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .padding(12.dp)
                        .testTag("tracking_sms_preview_text"),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = saveTemplate,
                    onCheckedChange = { saveTemplate = it },
                )
                Text(
                    text = if (isFa) "ذخیره این قالب برای سفارش‌های بعدی" else "Save this template for future orders",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = { onLaunchSms(template, preview, saveTemplate) },
                enabled = preview.isNotBlank() && order.billing.phone.isNotBlank(),
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("launch_tracking_sms_button"),
            ) {
                SingleLineLabel(if (isFa) "باز کردن پیامک" else "Open SMS App")
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}
