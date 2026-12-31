package com.example.feature.categories

import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.localization.AppLanguage
import com.example.domain.model.ProductCategory
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.activeStore.collectAsStateWithLifecycle()
    val state by viewModel.categoriesState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val scope = rememberCoroutineScope()
    val activeStoreId = store?.id

    // Scope all dialog, error, and mutation guards strictly to activeStoreId
    var showAdd by remember(activeStoreId) { mutableStateOf(false) }
    var dialogStoreId by remember(activeStoreId) { mutableStateOf<String?>(null) }
    var dialogError by remember(activeStoreId) { mutableStateOf<String?>(null) }
    var pendingDelete by remember(activeStoreId) { mutableStateOf<ProductCategory?>(null) }
    var deleteStoreId by remember(activeStoreId) { mutableStateOf<String?>(null) }
    var isMutating by remember(activeStoreId) { mutableStateOf(false) }
    val submissionGate = remember(activeStoreId) { CategorySubmissionGate() }

    LaunchedEffect(activeStoreId) {
        viewModel.loadCategories()
    }

    // Reconcile pending delete against live categories so stale dialogs never survive refreshes
    val livePendingDelete = remember(pendingDelete, state.items) {
        CategoriesStateMath.reconcilePendingDelete(pendingDelete, state.items)
    }
    LaunchedEffect(livePendingDelete, pendingDelete) {
        if (pendingDelete != null && livePendingDelete == null && !isMutating) {
            pendingDelete = null
            deleteStoreId = null
        }
    }

    CategoriesContent(
        store = store,
        state = state,
        language = settings.language,
        calendarType = settings.calendarType,
        isOnline = isOnline,
        isMutating = isMutating,
        onBack = onBack,
        onRefresh = { viewModel.loadCategories(force = true) },
        onCreateClick = {
            if (CategoriesStateMath.isMutationAllowed(activeStoreId, activeStoreId, isOnline, store?.canWrite != false)) {
                dialogStoreId = activeStoreId
                dialogError = null
                showAdd = true
            }
        },
        onDeleteClick = { category ->
            if (CategoriesStateMath.isMutationAllowed(activeStoreId, activeStoreId, isOnline, store?.canWrite != false)) {
                pendingDelete = category
                deleteStoreId = activeStoreId
            }
        },
    )

    val currentStore = store
    if (showAdd && currentStore != null && dialogStoreId == currentStore.id) {
        val targetStore = currentStore
        CategoryEditorDialog(
            storeId = targetStore.id,
            isFa = isFa,
            isSaving = isMutating,
            errorText = dialogError,
            onDismiss = {
                if (!isMutating) {
                    showAdd = false
                    dialogStoreId = null
                    dialogError = null
                }
            },
            onSave = { name, description ->
                dialogError = null
                scope.launch {
                    runGuardedCategoryMutation(
                        gate = submissionGate,
                        targetStoreId = targetStore.id,
                        activeStoreIdProvider = { viewModel.activeStore.value?.id },
                        isOnlineProvider = { viewModel.isOnline.value },
                        canWrite = targetStore.canWrite,
                        action = {
                            viewModel.container.repository.createCategory(targetStore, name, description)
                        },
                        onBusyChange = { busy -> isMutating = busy },
                        onBlocked = {
                            val msg = if (isFa) {
                                "امکان ایجاد دسته‌بندی در وضعیت فعلی وجود ندارد."
                            } else {
                                "Cannot create category in the current store state."
                            }
                            dialogError = msg
                            viewModel.emitMessage(msg)
                        },
                        onSuccess = {
                            showAdd = false
                            dialogStoreId = null
                            dialogError = null
                            viewModel.emitMessage(
                                if (isFa) "دسته‌بندی ایجاد شد." else "Category created."
                            )
                            viewModel.loadCategories(force = true)
                        },
                        onError = { err ->
                            val msg = err.error.message(settings.language)
                            dialogError = msg
                            viewModel.emitMessage(msg)
                        },
                    )
                }
            },
        )
    }

    val targetDeleteCategory = livePendingDelete
    if (targetDeleteCategory != null && currentStore != null && deleteStoreId == currentStore.id) {
        val targetStore = currentStore
        CategoryDeleteDialog(
            category = targetDeleteCategory,
            isFa = isFa,
            isDeleting = isMutating,
            onDismiss = {
                if (!isMutating) {
                    pendingDelete = null
                    deleteStoreId = null
                }
            },
            onConfirm = {
                scope.launch {
                    runGuardedCategoryMutation(
                        gate = submissionGate,
                        targetStoreId = targetStore.id,
                        activeStoreIdProvider = { viewModel.activeStore.value?.id },
                        isOnlineProvider = { viewModel.isOnline.value },
                        canWrite = targetStore.canWrite,
                        action = {
                            viewModel.container.repository.deleteCategory(targetStore, targetDeleteCategory.id)
                        },
                        onBusyChange = { busy -> isMutating = busy },
                        onBlocked = {
                            pendingDelete = null
                            deleteStoreId = null
                            viewModel.emitMessage(
                                if (isFa) {
                                    "امکان حذف دسته‌بندی در وضعیت فعلی وجود ندارد."
                                } else {
                                    "Cannot delete category in the current store state."
                                }
                            )
                        },
                        onSuccess = {
                            pendingDelete = null
                            deleteStoreId = null
                            viewModel.emitMessage(
                                if (isFa) "دسته‌بندی حذف شد." else "Category deleted."
                            )
                            viewModel.loadCategories(force = true)
                        },
                        onError = { err ->
                            pendingDelete = null
                            deleteStoreId = null
                            viewModel.emitMessage(err.error.message(settings.language))
                        },
                    )
                }
            },
        )
    }
}
