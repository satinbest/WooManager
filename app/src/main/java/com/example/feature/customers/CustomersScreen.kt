package com.example.feature.customers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.AppResult
import com.example.core.common.ExternalActions
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.domain.model.Customer
import com.example.domain.model.OrderStatusHelper
import com.example.domain.usecase.CustomerSpendEnricher
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.launch
import java.time.ZoneId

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
    val scope = rememberCoroutineScope()
    val activeStoreId = store?.id
    val zoneId = remember(store?.timezone) {
        runCatching { ZoneId.of(store?.timezone ?: "UTC") }.getOrDefault(ZoneId.systemDefault())
    }
    val statusLabels = remember(orderStatuses) {
        orderStatuses.associate { OrderStatusHelper.normalizeSlug(it.slug) to it.label }
    }

    var selectedCustomerId by remember(activeStoreId) { mutableStateOf<Long?>(null) }
    var selectedStoreId by remember(activeStoreId) { mutableStateOf<String?>(activeStoreId) }
    var editingCustomer by remember(activeStoreId) { mutableStateOf<Customer?>(null) }
    var editorStoreId by remember(activeStoreId) { mutableStateOf<String?>(null) }
    var showEditor by remember(activeStoreId) { mutableStateOf(false) }
    var customerToDelete by remember(activeStoreId) { mutableStateOf<Customer?>(null) }
    var deleteStoreId by remember(activeStoreId) { mutableStateOf<String?>(null) }
    var isSubmitting by remember(activeStoreId) { mutableStateOf(false) }
    val submissionGate = remember(activeStoreId) { CustomerSubmissionGate() }

    // Lazy load customers only when this screen is opened (respects TTL cache)
    LaunchedEffect(activeStoreId) {
        viewModel.ensureCustomersLoaded()
    }

    val displayItems = remember(state.items, ordersState.items, isFa) {
        CustomersStateMath.buildDisplayItems(
            customers = state.items,
            orders = ordersState.items,
            fallbackInitial = if (isFa) "؟" else "?",
        )
    }
    val guestBuyers = remember(ordersState.items) {
        CustomerSpendEnricher.summarizeGuestBuyers(ordersState.items)
    }

    CustomersDirectoryContent(
        settings = settings,
        store = store,
        state = state,
        ordersState = ordersState,
        displayItems = displayItems,
        guestBuyers = guestBuyers,
        statusLabels = statusLabels,
        zoneId = zoneId,
        isOnline = isOnline,
        isSubmitting = isSubmitting,
        selectedCustomerId = selectedCustomerId,
        selectedStoreId = selectedStoreId,
        onSearchChange = { viewModel.updateCustomerSearch(it) },
        onClearSearch = { viewModel.updateCustomerSearch("") },
        onRefresh = { viewModel.loadCustomers(page = 1, refresh = true) },
        onLoadMore = { viewModel.loadCustomers(page = state.page + 1) },
        onSelectCustomer = { customer ->
            selectedCustomerId = customer.id
            selectedStoreId = activeStoreId
        },
        onDismissDetail = { selectedCustomerId = null },
        onCreateCustomer = {
            if (isOnline && store?.canWrite != false) {
                editingCustomer = null
                editorStoreId = activeStoreId
                showEditor = true
            }
        },
        onCall = { ExternalActions.dialPhone(context, it.billing.phone) },
        onSms = { ExternalActions.sendSms(context, it.billing.phone) },
        onEmail = { ExternalActions.sendEmail(context, it.email) },
        onEditCustomer = { customer ->
            if (isOnline && store?.canWrite != false) {
                editingCustomer = customer
                editorStoreId = activeStoreId
                showEditor = true
            }
        },
        onDeleteCustomer = { customer ->
            if (isOnline && store?.canWrite != false) {
                customerToDelete = customer
                deleteStoreId = activeStoreId
            }
        },
        onOpenOrder = onOpenOrder,
    )

    val currentStore = store
    if (showEditor && currentStore != null && editorStoreId == currentStore.id) {
        val targetStore = currentStore
        val targetCustomerId = editingCustomer?.id
        CustomerEditorDialog(
            storeId = targetStore.id,
            initial = editingCustomer,
            isFa = isFa,
            isSaving = isSubmitting,
            onDismiss = {
                if (!isSubmitting) {
                    showEditor = false
                    editingCustomer = null
                    editorStoreId = null
                }
            },
            onSave = { payload ->
                if (!isOnline || !targetStore.canWrite || viewModel.activeStore.value?.id != targetStore.id) {
                    viewModel.emitMessage(
                        if (isFa) "امکان ذخیره مشتری در وضعیت فعلی وجود ندارد." else "Cannot save customer in current state.",
                    )
                    return@CustomerEditorDialog
                }
                if (!submissionGate.tryAcquire()) return@CustomerEditorDialog
                isSubmitting = true
                scope.launch {
                    try {
                        when (val res = viewModel.container.repository.saveCustomer(targetStore, targetCustomerId, payload)) {
                            is AppResult.Success -> {
                                if (viewModel.activeStore.value?.id == targetStore.id) {
                                    showEditor = false
                                    editingCustomer = null
                                    editorStoreId = null
                                    viewModel.emitMessage(if (isFa) "اطلاعات مشتری ذخیره شد." else "Customer saved.")
                                    viewModel.loadCustomers(page = 1, refresh = true)
                                }
                            }
                            is AppResult.Error -> {
                                if (viewModel.activeStore.value?.id == targetStore.id) {
                                    viewModel.emitMessage(res.error.message(settings.language))
                                }
                            }
                        }
                    } finally {
                        submissionGate.release()
                        isSubmitting = false
                    }
                }
            },
        )
    }

    val pendingDelete = customerToDelete
    if (pendingDelete != null && currentStore != null && deleteStoreId == currentStore.id) {
        val targetStore = currentStore
        ConfirmActionDialog(
            title = if (isFa) "حذف مشتری" else "Delete Customer",
            message = if (isFa) "آیا از حذف ${pendingDelete.fullName} مطمئن هستید؟" else "Delete ${pendingDelete.fullName}?",
            confirmText = strings.delete,
            isDestructive = true,
            onConfirm = {
                if (!isOnline || !targetStore.canWrite || viewModel.activeStore.value?.id != targetStore.id) {
                    customerToDelete = null
                    deleteStoreId = null
                    return@ConfirmActionDialog
                }
                if (!submissionGate.tryAcquire()) return@ConfirmActionDialog
                customerToDelete = null
                deleteStoreId = null
                isSubmitting = true
                scope.launch {
                    try {
                        when (val res = viewModel.container.repository.deleteCustomer(targetStore, pendingDelete.id)) {
                            is AppResult.Success -> {
                                if (viewModel.activeStore.value?.id == targetStore.id) {
                                    if (selectedCustomerId == pendingDelete.id) selectedCustomerId = null
                                    viewModel.emitMessage(if (isFa) "مشتری حذف شد." else "Customer deleted.")
                                    viewModel.loadCustomers(page = 1, refresh = true)
                                }
                            }
                            is AppResult.Error -> {
                                if (viewModel.activeStore.value?.id == targetStore.id) {
                                    viewModel.emitMessage(res.error.message(settings.language))
                                }
                            }
                        }
                    } finally {
                        submissionGate.release()
                        isSubmitting = false
                    }
                }
            },
            onDismiss = {
                customerToDelete = null
                deleteStoreId = null
            },
        )
    }
}
