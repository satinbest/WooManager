package com.example.feature.customers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.AppResult
import com.example.core.common.CurrencyFormatter
import com.example.core.common.ExternalActions
import com.example.core.designsystem.*
import com.example.core.localization.AppLanguage
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Customer
import com.example.domain.model.Order
import com.example.domain.model.OrderStatusHelper
import com.example.domain.usecase.CustomerSpendEnricher
import com.example.ui.WooAppViewModel
import com.example.ui.theme.CrimsonError
import kotlinx.coroutines.launch
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    viewModel: WooAppViewModel,
    onOpenOrder: (Long) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.customersState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val orderStatuses by viewModel.orderStatuses.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val currency = store?.currencyCode ?: "IRR"
    val scope = rememberCoroutineScope()
    val zoneId = remember(store?.timezone) {
        runCatching { ZoneId.of(store?.timezone ?: "UTC") }.getOrDefault(ZoneId.systemDefault())
    }
    val statusLabels = remember(orderStatuses) {
        orderStatuses.associate { OrderStatusHelper.normalizeSlug(it.slug) to it.label }
    }

    // Lazy load customers only when this screen is actually opened (respects TTL cache)
    LaunchedEffect(store?.id) {
        viewModel.ensureCustomersLoaded()
    }

    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var customerToDelete by remember { mutableStateOf<Customer?>(null) }

    val enrichedCustomers = remember(state.items, ordersState.items) {
        CustomerSpendEnricher.enrichCustomers(state.items, ordersState.items)
    }
    val guestBuyers = remember(ordersState.items) {
        CustomerSpendEnricher.summarizeGuestBuyers(ordersState.items)
    }

    // Keep selectedCustomer synced with enriched list updates
    LaunchedEffect(enrichedCustomers) {
        val current = selectedCustomer ?: return@LaunchedEffect
        enrichedCustomers.firstOrNull { it.id == current.id }?.let { updated ->
            selectedCustomer = updated
        }
    }

    Scaffold(
        floatingActionButton = {
            if (isOnline && store?.canWrite != false) {
                ExtendedFloatingActionButton(
                    onClick = { editingCustomer = null; showEditor = true },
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

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.loadCustomers(page = 1, refresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header & Search
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = if (isExpanded) 1200.dp else 800.dp)
                            .align(Alignment.CenterHorizontally)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings.navCustomers,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            if (state.totalItems > 0) {
                                Text(
                                    text = PersianNumbers.formatDigits(state.totalItems.toString(), isFa),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = { viewModel.updateCustomerSearch(it) },
                            placeholder = { Text(if (isFa) "جستجو نام یا ایمیل مشتری..." else "Search customer name or email...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateCustomerSearch("") }) {
                                        Icon(Icons.Outlined.Close, contentDescription = null)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("customers_search_input"),
                        )
                        val lastCustLabel = remember(state.lastUpdatedAt, settings.calendarType, settings.language) {
                            if (state.lastUpdatedAt > 0L) {
                                JalaliCalendar.formatTimestamp(
                                    state.lastUpdatedAt,
                                    calendarType = settings.calendarType,
                                    language = settings.language,
                                )
                            } else null
                        }
                        if (!isOnline) {
                            OfflineBanner(lastSyncLabel = lastCustLabel)
                        } else if (!lastCustLabel.isNullOrBlank()) {
                            Text(
                                text = if (isFa) "آخرین بروزرسانی: $lastCustLabel" else "Updated: $lastCustLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    when {
                        state.isLoading -> {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 840.dp)
                                    .align(Alignment.CenterHorizontally)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                repeat(5) { SkeletonBox(heightDp = 82) }
                            }
                        }
                        state.error != null && enrichedCustomers.isEmpty() -> {
                            val err = state.error!!
                            ErrorStateView(
                                title = if (isFa) "خطا در دریافت مشتریان" else "Failed to load customers",
                                message = err.message(settings.language),
                                hint = err.hint(settings.language),
                                onRetry = { viewModel.loadCustomers(page = 1, refresh = true) },
                            )
                        }
                        enrichedCustomers.isEmpty() && guestBuyers.isEmpty() -> {
                            EmptyStateView(
                                title = if (isFa) "مشتری‌ای یافت نشد" else "No customers found",
                                subtitle = if (isFa) "مشتریان ثبت‌نام‌شده فروشگاه در اینجا نمایش داده می‌شوند." else "Registered customers will appear here.",
                            )
                        }
                        isExpanded -> {
                            // Canonical Tablet List-Detail Layout
                            val activeCustomer = selectedCustomer ?: enrichedCustomers.firstOrNull()
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                LazyColumn(
                                    modifier = Modifier.weight(0.48f).fillMaxHeight(),
                                    contentPadding = PaddingValues(bottom = 92.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(enrichedCustomers, key = { it.id }) { customer ->
                                        CustomerListCard(
                                            customer = customer,
                                            selected = activeCustomer?.id == customer.id,
                                            currency = currency,
                                            toToman = settings.convertIrrToToman,
                                            language = settings.language,
                                            onClick = { selectedCustomer = customer },
                                        )
                                    }
                                    if (guestBuyers.isNotEmpty()) {
                                        item {
                                            Spacer(Modifier.height(6.dp))
                                            SectionHeader(title = if (isFa) "خریداران مهمان (از سفارش‌ها)" else "Guest Buyers (from Orders)")
                                        }
                                        items(guestBuyers.take(10), key = { it.key }) { gb ->
                                            GuestBuyerCard(
                                                summary = gb,
                                                currency = currency,
                                                toToman = settings.convertIrrToToman,
                                                language = settings.language,
                                                onClick = { onOpenOrder(gb.latestOrder.id) },
                                            )
                                        }
                                    }
                                    if (state.page < state.totalPages) {
                                        item {
                                            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                                OutlinedButton(
                                                    onClick = { viewModel.loadCustomers(page = state.page + 1) },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                ) {
                                                    SingleLineLabel(if (isFa) "بارگذاری بیشتر" else "Load More")
                                                }
                                            }
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(0.52f)
                                        .fillMaxHeight()
                                        .padding(bottom = 92.dp),
                                ) {
                                    if (activeCustomer != null) {
                                        val customerOrders = remember(activeCustomer, ordersState.items) {
                                            CustomerSpendEnricher.ordersForCustomer(activeCustomer, ordersState.items)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            tonalElevation = 2.dp,
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .verticalScroll(rememberScrollState())
                                                    .padding(20.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                CustomerDetailContent(
                                                    customer = activeCustomer,
                                                    customerOrders = customerOrders,
                                                    currency = currency,
                                                    toToman = settings.convertIrrToToman,
                                                    language = settings.language,
                                                    calendarType = settings.calendarType,
                                                    zoneId = zoneId,
                                                    statusLabels = statusLabels,
                                                    canEdit = isOnline && store?.canWrite != false,
                                                    onCall = { ExternalActions.dialPhone(context, activeCustomer.billing.phone) },
                                                    onEmail = { ExternalActions.sendEmail(context, activeCustomer.email) },
                                                    onEdit = { editingCustomer = activeCustomer; showEditor = true },
                                                    onDelete = { customerToDelete = activeCustomer },
                                                    onOpenOrder = onOpenOrder,
                                                )
                                            }
                                        }
                                    } else {
                                        EmptyStateView(
                                            title = if (isFa) "مشتری‌ای انتخاب نشده" else "No customer selected",
                                            subtitle = if (isFa) "یک مشتری را از لیست انتخاب کنید." else "Select a customer from the list.",
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            // Phone (1-col) & Medium Tablet (2-col)
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 840.dp)
                                    .align(Alignment.CenterHorizontally),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (isMedium) {
                                    items(enrichedCustomers.chunked(2), key = { row -> row.joinToString("_") { it.id.toString() } }) { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            row.forEach { customer ->
                                                CustomerListCard(
                                                    customer = customer,
                                                    selected = false,
                                                    currency = currency,
                                                    toToman = settings.convertIrrToToman,
                                                    language = settings.language,
                                                    onClick = { selectedCustomer = customer },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            if (row.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                } else {
                                    items(enrichedCustomers, key = { it.id }) { customer ->
                                        CustomerListCard(
                                            customer = customer,
                                            selected = false,
                                            currency = currency,
                                            toToman = settings.convertIrrToToman,
                                            language = settings.language,
                                            onClick = { selectedCustomer = customer },
                                        )
                                    }
                                }

                                if (guestBuyers.isNotEmpty()) {
                                    item {
                                        Spacer(Modifier.height(6.dp))
                                        SectionHeader(title = if (isFa) "خریداران مهمان (از سفارش‌ها)" else "Guest Buyers (from Orders)")
                                    }
                                    items(guestBuyers.take(8), key = { it.key }) { gb ->
                                        GuestBuyerCard(
                                            summary = gb,
                                            currency = currency,
                                            toToman = settings.convertIrrToToman,
                                            language = settings.language,
                                            onClick = { onOpenOrder(gb.latestOrder.id) },
                                        )
                                    }
                                }
                                if (state.page < state.totalPages) {
                                    item {
                                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                            OutlinedButton(
                                                onClick = { viewModel.loadCustomers(page = state.page + 1) },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) {
                                                SingleLineLabel(if (isFa) "بارگذاری بیشتر" else "Load More")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Sheet for Phone & Medium Tablet (Expanded uses inline side pane!)
            if (!isExpanded && selectedCustomer != null) {
                val c = selectedCustomer!!
                val customerOrders = remember(c, ordersState.items) {
                    CustomerSpendEnricher.ordersForCustomer(c, ordersState.items)
                }
                ModalBottomSheet(onDismissRequest = { selectedCustomer = null }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CustomerDetailContent(
                            customer = c,
                            customerOrders = customerOrders,
                            currency = currency,
                            toToman = settings.convertIrrToToman,
                            language = settings.language,
                            calendarType = settings.calendarType,
                            zoneId = zoneId,
                            statusLabels = statusLabels,
                            canEdit = isOnline && store?.canWrite != false,
                            onCall = { ExternalActions.dialPhone(context, c.billing.phone) },
                            onEmail = { ExternalActions.sendEmail(context, c.email) },
                            onEdit = { editingCustomer = c; selectedCustomer = null; showEditor = true },
                            onDelete = { customerToDelete = c; selectedCustomer = null },
                            onOpenOrder = { id -> selectedCustomer = null; onOpenOrder(id) },
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    if (showEditor && store != null) {
        CustomerEditorDialog(
            initial = editingCustomer,
            isFa = isFa,
            onDismiss = { showEditor = false },
            onSave = { payload ->
                scope.launch {
                    when (val res = viewModel.container.repository.saveCustomer(store!!, editingCustomer?.id, payload)) {
                        is AppResult.Success -> {
                            showEditor = false
                            viewModel.emitMessage(if (isFa) "اطلاعات مشتری ذخیره شد." else "Customer saved.")
                            viewModel.loadCustomers(page = 1, refresh = true)
                        }
                        is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                    }
                }
            },
        )
    }

    customerToDelete?.let { c ->
        ConfirmActionDialog(
            title = if (isFa) "حذف مشتری" else "Delete Customer",
            message = if (isFa) "آیا از حذف ${c.fullName} مطمئن هستید؟" else "Delete ${c.fullName}?",
            confirmText = strings.delete,
            isDestructive = true,
            onConfirm = {
                customerToDelete = null
                scope.launch {
                    when (val res = viewModel.container.repository.deleteCustomer(store ?: return@launch, c.id)) {
                        is AppResult.Success -> {
                            if (selectedCustomer?.id == c.id) selectedCustomer = null
                            viewModel.emitMessage(if (isFa) "مشتری حذف شد." else "Customer deleted.")
                            viewModel.loadCustomers(page = 1, refresh = true)
                        }
                        is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                    }
                }
            },
            onDismiss = { customerToDelete = null },
        )
    }
}

@Composable
private fun CustomerListCard(
    customer: Customer,
    selected: Boolean,
    currency: String,
    toToman: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFa = language == AppLanguage.FA
    val fontScale = LocalDensity.current.fontScale
    val spentText = CurrencyFormatter.format(customer.totalSpent, currency, toToman, language)
    WooCard(
        onClick = onClick,
        modifier = modifier.then(
            if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium)
            else Modifier
        ),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            val stackPrice = shouldStackRow(maxWidth, fontScale, 320f)
            val avatarAndInfo: @Composable (Modifier) -> Unit = { m ->
                Row(
                    modifier = m,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = customer.fullName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(customer.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (customer.email.isNotBlank()) {
                            Text(customer.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            text = if (isFa) "${PersianNumbers.formatDigits(customer.ordersCount.toString(), true)} سفارش"
                            else "${customer.ordersCount} orders",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
            if (stackPrice) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    avatarAndInfo(Modifier.fillMaxWidth())
                    Text(
                        text = spentText,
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
                    avatarAndInfo(Modifier.weight(1f))
                    Text(
                        text = spentText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuestBuyerCard(
    summary: com.example.domain.usecase.GuestBuyerSummary,
    currency: String,
    toToman: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
) {
    val isFa = language == AppLanguage.FA
    val fontScale = LocalDensity.current.fontScale
    val spentText = CurrencyFormatter.format(summary.totalSpent, currency, toToman, language)
    val orderNumText = "#${PersianNumbers.formatDigits(summary.latestOrder.number, isFa)}"
    WooCard(onClick = onClick) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            val stackPrice = shouldStackRow(maxWidth, fontScale, 320f)
            val infoCol: @Composable (Modifier) -> Unit = { m ->
                Column(modifier = m) {
                    Text(summary.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = listOfNotNull(
                            summary.contact.takeIf { it.isNotBlank() },
                            if (isFa) "${PersianNumbers.formatDigits(summary.ordersCount.toString(), true)} سفارش" else "${summary.ordersCount} orders",
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (stackPrice) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    infoCol(Modifier.fillMaxWidth())
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = orderNumText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            softWrap = false,
                        )
                        Text(
                            text = spentText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    infoCol(Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = spentText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = orderNumText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerDetailContent(
    customer: Customer,
    customerOrders: List<Order>,
    currency: String,
    toToman: Boolean,
    language: AppLanguage,
    calendarType: com.example.core.localization.CalendarType,
    zoneId: ZoneId,
    statusLabels: Map<String, String>,
    canEdit: Boolean,
    onCall: () -> Unit,
    onEmail: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenOrder: (Long) -> Unit,
) {
    val isFa = language == AppLanguage.FA
    val strings = LocalAppStrings.current
    val fontScale = LocalDensity.current.fontScale

    Text(customer.fullName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stackStats = shouldStackPair(maxWidth, fontScale, 360f)
        val totalSpentCard: @Composable (Modifier) -> Unit = { m ->
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = m,
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(if (isFa) "مجموع خرید" else "Total Spent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = CurrencyFormatter.format(customer.totalSpent, currency, toToman, language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        val ordersCountCard: @Composable (Modifier) -> Unit = { m ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = m,
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(if (isFa) "تعداد سفارش" else "Orders", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = PersianNumbers.formatDigits(customer.ordersCount.toString(), isFa),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
        if (stackStats) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                totalSpentCard(Modifier.fillMaxWidth())
                ordersCountCard(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                totalSpentCard(Modifier.weight(1f))
                ordersCountCard(Modifier.weight(1f))
            }
        }
    }

    if (customer.email.isNotBlank()) Text(customer.email, style = MaterialTheme.typography.bodyMedium)
    if (customer.billing.phone.isNotBlank()) Text(customer.billing.phone, style = MaterialTheme.typography.bodyMedium)
    val localizedBilling = customer.billing.formatLocalized(isFa)
    if (localizedBilling.isNotBlank()) {
        Text(localizedBilling, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (customer.billing.phone.isNotBlank()) {
            FilledTonalButton(onClick = onCall, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                SingleLineLabel(if (isFa) "تماس" else "Call")
            }
        }
        if (customer.email.isNotBlank()) {
            FilledTonalButton(onClick = onEmail, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                SingleLineLabel(if (isFa) "ایمیل" else "Email")
            }
        }
    }

    if (canEdit) {
        AdaptiveTwoButtonRow(
            spacing = 10.dp,
            minEffectivePerButtonDp = 128f,
            primaryFirstWhenStacked = false,
            secondary = { m ->
                OutlinedButton(onClick = onEdit, modifier = m) {
                    SingleLineLabel(strings.edit)
                }
            },
            primary = { m ->
                Button(
                    onClick = onDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                    modifier = m,
                ) { SingleLineLabel(strings.delete) }
            },
        )
    }

    if (customerOrders.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SectionHeader(title = if (isFa) "سفارش‌های این مشتری" else "Customer Orders")
        customerOrders.take(8).forEach { ord ->
            val ordTotal = CurrencyFormatter.format(ord.total, ord.currency.ifBlank { currency }, toToman, language)
            Surface(
                onClick = { onOpenOrder(ord.id) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    val stackOrdPrice = shouldStackRow(maxWidth, fontScale, 320f)
                    val ordHeader: @Composable () -> Unit = {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("#${PersianNumbers.formatDigits(ord.number, isFa)}", fontWeight = FontWeight.Bold, softWrap = false)
                            OrderStatusBadge(
                                status = ord.status,
                                isFa = isFa,
                                customLabel = statusLabels[OrderStatusHelper.normalizeSlug(ord.status)],
                            )
                        }
                        Text(
                            JalaliCalendar.formatDateTime(ord.dateCreated, zoneId, calendarType, language),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (stackOrdPrice) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ordHeader()
                            Text(
                                ordTotal,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                ordHeader()
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                ordTotal,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerEditorDialog(
    initial: Customer?,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onSave: (Map<String, Any?>) -> Unit,
) {
    var firstName by remember { mutableStateOf(initial?.firstName.orEmpty()) }
    var lastName by remember { mutableStateOf(initial?.lastName.orEmpty()) }
    var email by remember { mutableStateOf(initial?.email.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.billing?.phone.orEmpty()) }
    var city by remember { mutableStateOf(initial?.billing?.city.orEmpty()) }
    var address by remember { mutableStateOf(initial?.billing?.address1.orEmpty()) }

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) (if (isFa) "افزودن مشتری جدید" else "New Customer") else (if (isFa) "ویرایش مشتری" else "Edit Customer"),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            OutlinedTextField(firstName, { firstName = it }, label = { Text(if (isFa) "نام" else "First name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(lastName, { lastName = it }, label = { Text(if (isFa) "نام خانوادگی" else "Last name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(email, { email = it }, label = { Text(if (isFa) "ایمیل *" else "Email *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(phone, { phone = it }, label = { Text(if (isFa) "تلفن" else "Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(city, { city = it }, label = { Text(if (isFa) "شهر" else "City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(address, { address = it }, label = { Text(if (isFa) "آدرس" else "Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = {
                    if (email.isBlank()) return@Button
                    val payload = mapOf<String, Any?>(
                        "first_name" to firstName.trim(),
                        "last_name" to lastName.trim(),
                        "email" to email.trim(),
                        "billing" to mapOf(
                            "first_name" to firstName.trim(),
                            "last_name" to lastName.trim(),
                            "phone" to phone.trim(),
                            "email" to email.trim(),
                            "city" to city.trim(),
                            "address_1" to address.trim(),
                        ),
                    )
                    onSave(payload)
                },
                modifier = btnModifier,
            ) { SingleLineLabel(if (isFa) "ذخیره" else "Save") }
        },
        dismissButton = { btnModifier ->
            TextButton(onClick = onDismiss, modifier = btnModifier) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}
