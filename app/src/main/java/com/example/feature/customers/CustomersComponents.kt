package com.example.feature.customers

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.ErrorStateView
import com.example.core.designsystem.OfflineBanner
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WindowWidthMode
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.widthModeFor
import com.example.core.localization.AppLanguage
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.security.UserSettings
import com.example.domain.model.Customer
import com.example.domain.model.Order
import com.example.domain.model.StoreConnection
import com.example.domain.usecase.GuestBuyerSummary
import com.example.ui.ListUiState
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CustomersDirectoryContent(
    settings: UserSettings,
    store: StoreConnection?,
    state: ListUiState<Customer>,
    ordersState: ListUiState<Order>,
    displayItems: List<CustomerDisplayItem>,
    guestBuyers: List<GuestBuyerSummary>,
    statusLabels: Map<String, String>,
    zoneId: ZoneId,
    isOnline: Boolean,
    isSubmitting: Boolean,
    selectedCustomerId: Long?,
    selectedStoreId: String?,
    onSearchChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSelectCustomer: (Customer) -> Unit,
    onDismissDetail: () -> Unit,
    onCreateCustomer: () -> Unit,
    onCall: (Customer) -> Unit,
    onSms: (Customer) -> Unit,
    onEmail: (Customer) -> Unit,
    onEditCustomer: (Customer) -> Unit,
    onDeleteCustomer: (Customer) -> Unit,
    onOpenOrder: (Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val isFa = settings.language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    val currency = store?.currencyCode ?: "IRR"
    val canWrite = isOnline && store?.canWrite != false

    val lastSyncLabel = remember(state.lastUpdatedAt, settings.calendarType, settings.language) {
        if (state.lastUpdatedAt > 0L) {
            JalaliCalendar.formatTimestamp(
                state.lastUpdatedAt,
                calendarType = settings.calendarType,
                language = settings.language,
            )
        } else null
    }
    val ordersScope = remember(ordersState.items.size, ordersState.totalItems) {
        CustomersStateMath.computeOrdersScope(ordersState.items.size, ordersState.totalItems)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (canWrite) {
                ExtendedFloatingActionButton(
                    onClick = onCreateCustomer,
                    icon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null) },
                    text = { SingleLineLabel(if (isFa) "مشتری جدید" else "New Customer") },
                    modifier = Modifier.testTag("create_customer_fab"),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val widthMode = widthModeFor(maxWidth)
            val isExpanded = widthMode == WindowWidthMode.EXPANDED
            val isMedium = widthMode == WindowWidthMode.MEDIUM
            val activeStoreId = store?.id
            val expandedSelected = CustomersStateMath.resolveSelectedItem(
                selectedCustomerId = selectedCustomerId,
                selectedStoreId = selectedStoreId,
                activeStoreId = activeStoreId,
                items = displayItems,
                fallbackToFirst = true,
            )
            val sheetSelected = CustomersStateMath.resolveSelectedItem(
                selectedCustomerId = selectedCustomerId,
                selectedStoreId = selectedStoreId,
                activeStoreId = activeStoreId,
                items = displayItems,
                fallbackToFirst = false,
            )

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header, Search, Offline & Partial Error Notice
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = if (isExpanded) 1240.dp else 840.dp)
                            .align(Alignment.CenterHorizontally)
                            .padding(horizontal = WooSpacing.screenHorizontal, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CustomersDirectoryHeader(
                            title = strings.navCustomers,
                            totalItems = state.totalItems,
                            loadedRegisteredCount = displayItems.size,
                            guestCount = guestBuyers.size,
                            lastSyncLabel = lastSyncLabel,
                            isOnline = isOnline,
                            isFa = isFa,
                        )
                        CustomersSearchBar(
                            query = state.searchQuery,
                            isFa = isFa,
                            onQueryChange = onSearchChange,
                            onClear = onClearSearch,
                        )
                        if (!isOnline) {
                            OfflineBanner(lastSyncLabel = lastSyncLabel, onRetry = onRefresh)
                        }
                        if (state.error != null && displayItems.isNotEmpty()) {
                            CustomersPartialErrorBanner(
                                message = state.error.message(settings.language),
                                retryLabel = strings.retry,
                                isFa = isFa,
                                onRetry = onRefresh,
                            )
                        }
                    }

                    when {
                        state.isLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 840.dp)
                                    .align(Alignment.CenterHorizontally),
                            ) {
                                CustomersLoadingSkeleton()
                            }
                        }
                        state.error != null && displayItems.isEmpty() -> {
                            val err = state.error
                            ErrorStateView(
                                title = if (isFa) "خطا در دریافت مشتریان" else "Failed to load customers",
                                message = err.message(settings.language),
                                hint = err.hint(settings.language),
                                onRetry = onRefresh,
                            )
                        }
                        displayItems.isEmpty() && guestBuyers.isEmpty() -> {
                            val hasSearch = state.searchQuery.isNotBlank()
                            EmptyStateView(
                                title = if (hasSearch) {
                                    if (isFa) "نتیجه‌ای برای جستجو یافت نشد" else "No matching customers"
                                } else {
                                    if (isFa) "مشتری‌ای یافت نشد" else "No customers found"
                                },
                                subtitle = if (hasSearch) {
                                    if (isFa) "عبارت جستجو را تغییر دهید یا آن را پاک کنید." else "Try another name/email or clear your search."
                                } else {
                                    if (isFa) "مشتریان ثبت‌نام‌شده فروشگاه در اینجا نمایش داده می‌شوند." else "Registered store customers will appear here."
                                },
                                actionLabel = if (hasSearch) {
                                    if (isFa) "پاک کردن جستجو" else "Clear search"
                                } else null,
                                onAction = if (hasSearch) onClearSearch else null,
                            )
                        }
                        isExpanded -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 1240.dp)
                                    .align(Alignment.CenterHorizontally)
                                    .padding(horizontal = WooSpacing.screenHorizontal),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(0.46f)
                                        .fillMaxHeight()
                                        .testTag("customers_list"),
                                    contentPadding = PaddingValues(top = 2.dp, bottom = 92.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(displayItems, key = { "c_${it.enriched.id}" }) { item ->
                                        RefinedCustomerCard(
                                            item = item,
                                            selected = expandedSelected?.enriched?.id == item.enriched.id,
                                            currency = currency,
                                            toToman = settings.convertIrrToToman,
                                            language = settings.language,
                                            onClick = { onSelectCustomer(item.enriched) },
                                        )
                                    }
                                    if (guestBuyers.isNotEmpty()) {
                                        item(key = "guest_header") {
                                            GuestBuyersSectionHeader(
                                                guestCount = guestBuyers.size,
                                                ordersScope = ordersScope,
                                                isFa = isFa,
                                            )
                                        }
                                        items(guestBuyers.take(10), key = { "g_${it.key}" }) { gb ->
                                            RefinedGuestBuyerCard(
                                                summary = gb,
                                                currency = currency,
                                                toToman = settings.convertIrrToToman,
                                                language = settings.language,
                                                onClick = { onOpenOrder(gb.latestOrder.id) },
                                            )
                                        }
                                    }
                                    if (state.page < state.totalPages) {
                                        item(key = "load_more") {
                                            CustomersPaginationFooter(
                                                isLoadingMore = state.isLoadingMore,
                                                isFa = isFa,
                                                onLoadMore = onLoadMore,
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(0.54f)
                                        .fillMaxHeight()
                                        .padding(top = 2.dp, bottom = 92.dp),
                                ) {
                                    AnimatedContent(
                                        targetState = expandedSelected,
                                        transitionSpec = {
                                            if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                            else fadeIn(tween(WooMotion.FAST_MS)) togetherWith fadeOut(tween(110))
                                        },
                                        label = "customer_tablet_detail",
                                    ) { active ->
                                        if (active != null) {
                                            Surface(
                                                shape = RoundedCornerShape(WooRadius.card),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                tonalElevation = 0.dp,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .verticalScroll(rememberScrollState())
                                                        .padding(20.dp),
                                                ) {
                                                    CustomerDetailPane(
                                                        item = active,
                                                        ordersScope = ordersScope,
                                                        currency = currency,
                                                        toToman = settings.convertIrrToToman,
                                                        language = settings.language,
                                                        calendarType = settings.calendarType,
                                                        zoneId = zoneId,
                                                        statusLabels = statusLabels,
                                                        canEdit = canWrite,
                                                        isOnline = isOnline,
                                                        isSubmitting = isSubmitting,
                                                        onCall = { onCall(active.enriched) },
                                                        onSms = { onSms(active.enriched) },
                                                        onEmail = { onEmail(active.enriched) },
                                                        onEdit = { onEditCustomer(active.enriched) },
                                                        onDelete = { onDeleteCustomer(active.enriched) },
                                                        onOpenOrder = onOpenOrder,
                                                    )
                                                }
                                            }
                                        } else {
                                            EmptyStateView(
                                                title = if (isFa) "مشتری‌ای انتخاب نشده" else "No customer selected",
                                                subtitle = if (isFa) "یک مشتری ثبت‌نام‌شده را از فهرست انتخاب کنید." else "Select a registered customer from the list.",
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 840.dp)
                                    .align(Alignment.CenterHorizontally)
                                    .testTag("customers_list"),
                                contentPadding = PaddingValues(
                                    start = WooSpacing.screenHorizontal,
                                    end = WooSpacing.screenHorizontal,
                                    top = 2.dp,
                                    bottom = 92.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (isMedium) {
                                    items(
                                        items = displayItems.chunked(2),
                                        key = { row -> "row_" + row.joinToString("_") { it.enriched.id.toString() } },
                                    ) { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            row.forEach { item ->
                                                RefinedCustomerCard(
                                                    item = item,
                                                    selected = sheetSelected?.enriched?.id == item.enriched.id,
                                                    currency = currency,
                                                    toToman = settings.convertIrrToToman,
                                                    language = settings.language,
                                                    onClick = { onSelectCustomer(item.enriched) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            if (row.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                } else {
                                    items(displayItems, key = { "c_${it.enriched.id}" }) { item ->
                                        RefinedCustomerCard(
                                            item = item,
                                            selected = sheetSelected?.enriched?.id == item.enriched.id,
                                            currency = currency,
                                            toToman = settings.convertIrrToToman,
                                            language = settings.language,
                                            onClick = { onSelectCustomer(item.enriched) },
                                        )
                                    }
                                }

                                if (guestBuyers.isNotEmpty()) {
                                    item(key = "guest_header") {
                                        GuestBuyersSectionHeader(
                                            guestCount = guestBuyers.size,
                                            ordersScope = ordersScope,
                                            isFa = isFa,
                                        )
                                    }
                                    items(guestBuyers.take(8), key = { "g_${it.key}" }) { gb ->
                                        RefinedGuestBuyerCard(
                                            summary = gb,
                                            currency = currency,
                                            toToman = settings.convertIrrToToman,
                                            language = settings.language,
                                            onClick = { onOpenOrder(gb.latestOrder.id) },
                                        )
                                    }
                                }
                                if (state.page < state.totalPages) {
                                    item(key = "load_more") {
                                        CustomersPaginationFooter(
                                            isLoadingMore = state.isLoadingMore,
                                            isFa = isFa,
                                            onLoadMore = onLoadMore,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isExpanded && sheetSelected != null) {
                ModalBottomSheet(
                    onDismissRequest = onDismissDetail,
                    modifier = Modifier.testTag("customer_detail_sheet"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    ) {
                        CustomerDetailPane(
                            item = sheetSelected,
                            ordersScope = ordersScope,
                            currency = currency,
                            toToman = settings.convertIrrToToman,
                            language = settings.language,
                            calendarType = settings.calendarType,
                            zoneId = zoneId,
                            statusLabels = statusLabels,
                            canEdit = canWrite,
                            isOnline = isOnline,
                            isSubmitting = isSubmitting,
                            onCall = { onCall(sheetSelected.enriched) },
                            onSms = { onSms(sheetSelected.enriched) },
                            onEmail = { onEmail(sheetSelected.enriched) },
                            onEdit = {
                                onDismissDetail()
                                onEditCustomer(sheetSelected.enriched)
                            },
                            onDelete = {
                                onDismissDetail()
                                onDeleteCustomer(sheetSelected.enriched)
                            },
                            onOpenOrder = { id ->
                                onDismissDetail()
                                onOpenOrder(id)
                            },
                        )
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomersPaginationFooter(
    isLoadingMore: Boolean,
    isFa: Boolean,
    onLoadMore: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        OutlinedButton(
            onClick = onLoadMore,
            enabled = !isLoadingMore,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("customers_load_more_button"),
        ) {
            if (isLoadingMore) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            SingleLineLabel(
                if (isLoadingMore) {
                    if (isFa) "در حال دریافت..." else "Loading..."
                } else {
                    if (isFa) "بارگذاری بیشتر" else "Load More"
                },
            )
        }
    }
}
