package com.example.feature.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.localization.AppLanguage
import com.example.core.localization.PersianNumbers
import com.example.ui.WooAppViewModel
import kotlinx.coroutines.launch

@Composable
fun NotificationCenterScreen(
    viewModel: WooAppViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val allRecords by viewModel.notificationRecords.collectAsStateWithLifecycle()
    val filter by viewModel.notificationFilter.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isFa = settings.language == AppLanguage.FA
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Apply retention policy silently when opening Notification Center (never marks items read).
    LaunchedEffect(Unit) {
        viewModel.applyNotificationRetentionNow()
    }

    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var showClearStoreConfirm by remember { mutableStateOf(false) }
    var showDeleteSelectedConfirm by remember { mutableStateOf(false) }

    val filteredRecords = remember(allRecords, filter) {
        NotificationCenterMath.filterRecords(allRecords, filter)
    }
    val visibleIds = remember(filteredRecords) {
        filteredRecords.map { it.id }.toSet()
    }

    // Reconcile selection whenever active records or filters change so hidden/deleted IDs never linger.
    LaunchedEffect(visibleIds) {
        val reconciled = NotificationCenterMath.reconcileSelection(selectedIds, visibleIds)
        if (reconciled != selectedIds) {
            selectedIds = reconciled
        }
        if (reconciled.isEmpty() && showDeleteSelectedConfirm) {
            showDeleteSelectedConfirm = false
        }
    }

    LaunchedEffect(filter.storeId) {
        if (filter.storeId.isNullOrBlank() && showClearStoreConfirm) {
            showClearStoreConfirm = false
        }
    }

    val effectiveSelectedIds = remember(selectedIds, visibleIds) {
        NotificationCenterMath.reconcileSelection(selectedIds, visibleIds)
    }
    val inSelectionMode = effectiveSelectedIds.isNotEmpty()

    BackHandler(enabled = inSelectionMode) {
        selectedIds = emptySet()
    }

    val groupedSections = remember(filteredRecords, settings.calendarType, settings.language) {
        NotificationCenterMath.groupByDate(
            records = filteredRecords,
            calendarType = settings.calendarType,
            language = settings.language,
        )
    }

    val activeFilterStoreName = remember(filter.storeId, stores, allRecords) {
        NotificationCenterMath.activeFilterStoreName(filter.storeId, stores, allRecords)
    }

    fun showUndoSnackbar(message: String, deleted: List<NotificationRecord>) {
        if (deleted.isEmpty()) return
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (isFa) "بازگردانی" else "Undo",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreNotifications(deleted)
            }
        }
    }

    fun applyFilter(nextFilter: NotificationFilterState) {
        val nextVisibleIds = NotificationCenterMath.filterRecords(allRecords, nextFilter)
            .map { it.id }
            .toSet()
        selectedIds = NotificationCenterMath.reconcileSelection(selectedIds, nextVisibleIds)
        if (selectedIds.isEmpty()) {
            showDeleteSelectedConfirm = false
        }
        viewModel.setNotificationFilter(nextFilter)
    }

    NotificationCenterContent(
        language = settings.language,
        calendarType = settings.calendarType,
        stores = stores,
        allRecords = allRecords,
        filteredRecords = filteredRecords,
        groupedSections = groupedSections,
        filter = filter,
        selectedIds = effectiveSelectedIds,
        isOnline = isOnline,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onFilterChange = ::applyFilter,
        onResetFilters = { applyFilter(NotificationFilterState()) },
        onMarkAllRead = {
            viewModel.markAllNotificationsRead(storeId = null)
            scope.launch {
                snackbarHostState.showSnackbar(
                    if (isFa) "همه اعلان‌ها خوانده شدند." else "All notifications marked as read.",
                )
            }
        },
        onRequestClearStore = {
            if (!filter.storeId.isNullOrBlank()) {
                showClearStoreConfirm = true
            }
        },
        onRequestClearAll = { showClearAllConfirm = true },
        onExitSelection = { selectedIds = emptySet() },
        onToggleSelectAll = {
            selectedIds = NotificationCenterMath.toggleSelectAll(selectedIds, visibleIds)
        },
        onBulkMarkRead = {
            val ids = NotificationCenterMath.reconcileSelection(selectedIds, visibleIds).toList()
            selectedIds = emptySet()
            if (ids.isNotEmpty()) {
                viewModel.markNotificationsReadByIds(ids)
            }
        },
        onBulkMarkUnread = {
            val ids = NotificationCenterMath.reconcileSelection(selectedIds, visibleIds).toList()
            selectedIds = emptySet()
            if (ids.isNotEmpty()) {
                viewModel.markNotificationsUnreadByIds(ids)
            }
        },
        onRequestBulkDelete = {
            if (NotificationCenterMath.reconcileSelection(selectedIds, visibleIds).isNotEmpty()) {
                showDeleteSelectedConfirm = true
            }
        },
        onOpenRecord = { record -> viewModel.openNotificationFromCenter(record) },
        onToggleSelectRecord = { id ->
            selectedIds = NotificationCenterMath.toggleItemSelection(selectedIds, id, visibleIds)
        },
        onToggleReadRecord = { record ->
            if (record.isRead) viewModel.markNotificationUnread(record.id)
            else viewModel.markNotificationRead(record.id)
        },
        onDeleteRecord = { record ->
            selectedIds = selectedIds - record.id
            viewModel.deleteNotification(record.id) { removed ->
                showUndoSnackbar(
                    message = if (isFa) "اعلان حذف شد." else "Notification deleted.",
                    deleted = listOf(removed),
                )
            }
        },
    )

    if (showClearAllConfirm) {
        val totalStr = PersianNumbers.formatDigits(allRecords.size.toString(), isFa)
        ConfirmActionDialog(
            title = if (isFa) "حذف تمام اعلان‌ها" else "Clear All Notifications",
            message = if (isFa) {
                "آیا از حذف تمام $totalStr اعلان در همه فروشگاه‌ها مطمئن هستید؟ این عملیات قابل بازگشت نیست."
            } else {
                "Are you sure you want to delete all $totalStr notifications across all stores? This action cannot be undone."
            },
            confirmText = if (isFa) "حذف همه" else "Delete All",
            isDestructive = true,
            onConfirm = {
                showClearAllConfirm = false
                selectedIds = emptySet()
                viewModel.clearNotifications(storeId = null)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (isFa) "تمام اعلان‌ها حذف شدند." else "All notifications deleted.",
                    )
                }
            },
            onDismiss = { showClearAllConfirm = false },
        )
    }

    val targetStoreId = filter.storeId?.takeIf { it.isNotBlank() }
    if (showClearStoreConfirm && targetStoreId != null) {
        val targetStoreLabel = activeFilterStoreName ?: targetStoreId
        val storeCount = allRecords.count { it.storeId == targetStoreId }
        val countStr = PersianNumbers.formatDigits(storeCount.toString(), isFa)
        ConfirmActionDialog(
            title = if (isFa) "حذف اعلان‌های فروشگاه" else "Clear Store Notifications",
            message = if (isFa) {
                "آیا مطمئن هستید که $countStr اعلان مربوط به «$targetStoreLabel» حذف شوند؟ اعلان‌های سایر فروشگاه‌ها حفظ می‌شوند."
            } else {
                "Delete $countStr notifications for \"$targetStoreLabel\"? Notifications from other stores will not be affected."
            },
            confirmText = if (isFa) "حذف" else "Delete",
            isDestructive = true,
            onConfirm = {
                showClearStoreConfirm = false
                selectedIds = emptySet()
                viewModel.clearNotifications(storeId = targetStoreId)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (isFa) "اعلان‌های «$targetStoreLabel» حذف شدند." else "Notifications for $targetStoreLabel cleared.",
                    )
                }
            },
            onDismiss = { showClearStoreConfirm = false },
        )
    }

    val affectedRecords = remember(effectiveSelectedIds, filteredRecords) {
        NotificationCenterMath.affectedRecordsForSelection(effectiveSelectedIds, filteredRecords)
    }
    if (showDeleteSelectedConfirm && affectedRecords.isNotEmpty()) {
        val idsToDelete = affectedRecords.map { it.id }
        val countStr = PersianNumbers.formatDigits(idsToDelete.size.toString(), isFa)
        val scopeSummary = NotificationCenterMath.formatBulkDeleteScopeSummary(affectedRecords, isFa)
        ConfirmActionDialog(
            title = if (isFa) "حذف اعلان‌های انتخاب‌شده" else "Delete Selected Notifications",
            message = if (scopeSummary.isNotBlank()) {
                if (isFa) "آیا از حذف $countStr اعلان انتخاب‌شده مطمئن هستید؟ ($scopeSummary)"
                else "Delete $countStr selected notifications? ($scopeSummary)"
            } else {
                if (isFa) "آیا از حذف $countStr اعلان انتخاب‌شده مطمئن هستید؟"
                else "Delete $countStr selected notifications?"
            },
            confirmText = if (isFa) "حذف" else "Delete",
            isDestructive = true,
            onConfirm = {
                showDeleteSelectedConfirm = false
                selectedIds = emptySet()
                viewModel.deleteNotifications(idsToDelete) { removed ->
                    val removedStr = PersianNumbers.formatDigits(removed.size.toString(), isFa)
                    showUndoSnackbar(
                        message = if (isFa) "$removedStr اعلان حذف شد." else "$removedStr notifications deleted.",
                        deleted = removed,
                    )
                }
            },
            onDismiss = { showDeleteSelectedConfirm = false },
        )
    }
}
