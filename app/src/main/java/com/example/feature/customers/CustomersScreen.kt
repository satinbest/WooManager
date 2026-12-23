package com.example.feature.customers

import androidx.compose.foundation.background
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
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Customer
import com.example.ui.WooAppViewModel
import com.example.ui.theme.CrimsonError
import kotlinx.coroutines.launch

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
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val currency = store?.currencyCode ?: "IRR"
    val scope = rememberCoroutineScope()

    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var customerToDelete by remember { mutableStateOf<Customer?>(null) }

    Scaffold(
        floatingActionButton = {
            if (isOnline && store?.canWrite != false) {
                ExtendedFloatingActionButton(
                    onClick = { editingCustomer = null; showEditor = true },
                    icon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null) },
                    text = { Text(if (isFa) "مشتری جدید" else "New Customer") },
                    modifier = Modifier.testTag("create_customer_fab"),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.loadCustomers(page = 1, refresh = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = strings.navCustomers,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = { viewModel.updateCustomerSearch(it) },
                        placeholder = { Text(if (isFa) "جستجو نام یا ایمیل مشتری..." else "Search customer name or email...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("customers_search_input"),
                    )
                    if (!isOnline) OfflineBanner(lastSyncLabel = null)
                }

                when {
                    state.isLoading -> {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(5) { SkeletonBox(heightDp = 82) }
                        }
                    }
                    state.error != null && state.items.isEmpty() -> {
                        val err = state.error!!
                        ErrorStateView(
                            title = if (isFa) "خطا در دریافت مشتریان" else "Failed to load customers",
                            message = err.message(settings.language),
                            hint = err.hint(settings.language),
                            onRetry = { viewModel.loadCustomers(page = 1, refresh = true) },
                        )
                    }
                    state.items.isEmpty() -> {
                        EmptyStateView(
                            title = if (isFa) "مشتری‌ای یافت نشد" else "No customers found",
                            subtitle = if (isFa) "مشتریان ثبت‌نام‌شده فروشگاه در اینجا نمایش داده می‌شوند." else "Registered customers will appear here.",
                        )
                    }
                    else -> {
                        val guestOrders = remember(ordersState.items) {
                            ordersState.items.filter { it.isGuest }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.items, key = { it.id }) { customer ->
                                WooCard(onClick = { selectedCustomer = customer }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = customer.fullName.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(customer.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                        Text(
                                            text = CurrencyFormatter.format(customer.totalSpent, currency, settings.convertIrrToToman, settings.language),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                            if (guestOrders.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(6.dp))
                                    SectionHeader(title = if (isFa) "خریداران مهمان (از سفارش‌ها)" else "Guest Buyers (from Orders)")
                                }
                                items(guestOrders.take(5), key = { "guest_${it.id}" }) { go ->
                                    WooCard(onClick = { onOpenOrder(go.id) }) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column {
                                                Text(go.customerDisplayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                Text(go.billing.phone.ifBlank { go.billing.email }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text("#${PersianNumbers.formatDigits(go.number, isFa)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                            if (state.page < state.totalPages) {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        OutlinedButton(onClick = { viewModel.loadCustomers(page = state.page + 1) }) {
                                            Text(if (isFa) "بارگذاری بیشتر" else "Load More")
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

    // Profile Bottom Sheet
    selectedCustomer?.let { c ->
        ModalBottomSheet(onDismissRequest = { selectedCustomer = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(c.fullName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (c.email.isNotBlank()) Text(c.email, style = MaterialTheme.typography.bodyMedium)
                if (c.billing.phone.isNotBlank()) Text(c.billing.phone, style = MaterialTheme.typography.bodyMedium)
                val localizedBilling = c.billing.formatLocalized(isFa)
                if (localizedBilling.isNotBlank()) {
                    Text(localizedBilling, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (c.billing.phone.isNotBlank()) {
                        FilledTonalButton(onClick = { ExternalActions.dialPhone(context, c.billing.phone) }) {
                            Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isFa) "تماس" else "Call")
                        }
                    }
                    if (c.email.isNotBlank()) {
                        FilledTonalButton(onClick = { ExternalActions.sendEmail(context, c.email) }) {
                            Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isFa) "ایمیل" else "Email")
                        }
                    }
                }
                if (isOnline && store?.canWrite != false) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { editingCustomer = c; selectedCustomer = null; showEditor = true },
                            modifier = Modifier.weight(1f),
                        ) { Text(strings.edit) }
                        Button(
                            onClick = { customerToDelete = c; selectedCustomer = null },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                            modifier = Modifier.weight(1f),
                        ) { Text(strings.delete) }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showEditor && store != null) {
        CustomerEditorDialog(
            customer = editingCustomer,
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
                val active = store ?: return@ConfirmActionDialog
                customerToDelete = null
                scope.launch {
                    when (val res = viewModel.container.repository.deleteCustomer(active, c.id)) {
                        is AppResult.Success -> viewModel.loadCustomers(page = 1, refresh = true)
                        is AppResult.Error -> viewModel.emitMessage(res.error.message(settings.language))
                    }
                }
            },
            onDismiss = { customerToDelete = null },
        )
    }
}

@Composable
private fun CustomerEditorDialog(
    customer: Customer?,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onSave: (Map<String, Any?>) -> Unit,
) {
    var firstName by remember { mutableStateOf(customer?.firstName.orEmpty()) }
    var lastName by remember { mutableStateOf(customer?.lastName.orEmpty()) }
    var email by remember { mutableStateOf(customer?.email.orEmpty()) }
    var phone by remember { mutableStateOf(customer?.billing?.phone.orEmpty()) }
    var city by remember { mutableStateOf(customer?.billing?.city.orEmpty()) }
    var address by remember { mutableStateOf(customer?.billing?.address1.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (customer == null) (if (isFa) "افزودن مشتری" else "New Customer") else (if (isFa) "ویرایش مشتری" else "Edit Customer")) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(firstName, { firstName = it }, label = { Text(if (isFa) "نام" else "First name") }, singleLine = true)
                OutlinedTextField(lastName, { lastName = it }, label = { Text(if (isFa) "نام خانوادگی" else "Last name") }, singleLine = true)
                OutlinedTextField(email, { email = it }, label = { Text(if (isFa) "ایمیل" else "Email") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text(if (isFa) "تلفن" else "Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                OutlinedTextField(city, { city = it }, label = { Text(if (isFa) "شهر" else "City") }, singleLine = true)
                OutlinedTextField(address, { address = it }, label = { Text(if (isFa) "آدرس" else "Address") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (email.isBlank()) return@Button
                onSave(
                    mapOf(
                        "first_name" to firstName.trim(),
                        "last_name" to lastName.trim(),
                        "email" to email.trim(),
                        "billing" to mapOf(
                            "first_name" to firstName.trim(),
                            "last_name" to lastName.trim(),
                            "email" to email.trim(),
                            "phone" to phone.trim(),
                            "city" to city.trim(),
                            "address_1" to address.trim(),
                        ),
                    )
                )
            }) { Text(if (isFa) "ذخیره" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isFa) "انصراف" else "Cancel") }
        },
    )
}
