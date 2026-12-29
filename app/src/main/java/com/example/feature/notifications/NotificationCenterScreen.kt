package com.example.feature.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.AdaptiveChipFlowRow
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.SingleLineLabel
import com.example.core.localization.AppLanguage
import com.example.core.localization.PersianNumbers
import com.example.ui.WooAppViewModel
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.StatusCompleted
import com.example.ui.theme.StatusPending
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    val inSelectionMode = selectedIds.isNotEmpty()
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showStoreDropdown by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var showClearStoreConfirm by remember { mutableStateOf(false) }
    var showDeleteSelectedConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = inSelectionMode) {
        selectedIds = emptySet()
    }

    val knownStoreIds = remember(stores) { stores.map { it.id }.toSet() }
    val activeFilterStoreName = remember(filter.storeId, stores, allRecords) {
        val sid = filter.storeId ?: return@remember null
        stores.firstOrNull { it.id == sid }?.name
            ?: allRecords.firstOrNull { it.storeId == sid }?.storeName
            ?: sid
    }

    val filteredRecords = remember(allRecords, filter) {
        allRecords.filter { rec ->
            val matchesRead = when (filter.readFilter) {
                NotificationReadFilter.ALL -> true
                NotificationReadFilter.UNREAD -> !rec.isRead
                NotificationReadFilter.READ -> rec.isRead
            }
            val matchesStore = filter.storeId.isNullOrBlank() || rec.storeId == filter.storeId
            val matchesCategory = filter.category == null || rec.category == filter.category
            matchesRead && matchesStore && matchesCategory
        }
    }

    val unreadTotal = remember(allRecords) { allRecords.count { !it.isRead } }

    // Group chronologically by calendar date while preserving newest-first order.
    val groupedSections = remember(filteredRecords, settings.calendarType, settings.language) {
        val now = System.currentTimeMillis()
        filteredRecords
            .groupBy { NotificationFormatter.dateGroupKey(it.createdAt) }
            .entries
            .sortedByDescending { it.key }
            .map { (date, items) ->
                val headerLabel = NotificationFormatter.formatDateSection(
                    epochMillis = items.first().createdAt,
                    calendarType = settings.calendarType,
                    language = settings.language,
                    nowMillis = now,
                )
                Triple(date.toString(), headerLabel, items)
            }
    }

    fun showUndoSnackbar(message: String, deleted: List<NotificationRecord>) {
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

    val storeOptions = remember(stores, allRecords) {
        val map = linkedMapOf<String, String>()
        stores.forEach { map[it.id] = it.name }
        allRecords.forEach { if (it.storeId !in map) map[it.storeId] = it.storeName }
        map.entries.map { it.key to it.value }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (inSelectionMode) {
                var showSelectionOverflow by remember { mutableStateOf(false) }
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = { selectedIds = emptySet() },
                            modifier = Modifier.testTag("notif_exit_selection_button"),
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = if (isFa) "خروج از انتخاب" else "Exit selection",
                            )
                        }
                    },
                    title = {
                        val countStr = PersianNumbers.formatDigits(selectedIds.size.toString(), isFa)
                        Text(
                            text = if (isFa) "$countStr مورد" else "$countStr selected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val allVisibleIds = filteredRecords.map { it.id }.toSet()
                                selectedIds = if (selectedIds.size == allVisibleIds.size) emptySet() else allVisibleIds
                            },
                            modifier = Modifier.testTag("notif_select_all_button"),
                        ) {
                            Icon(
                                Icons.Outlined.SelectAll,
                                contentDescription = if (isFa) "انتخاب همه" else "Select all",
                            )
                        }
                        IconButton(
                            onClick = { showDeleteSelectedConfirm = true },
                            modifier = Modifier.testTag("notif_bulk_delete_button"),
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = if (isFa) "حذف موارد انتخاب‌شده" else "Delete selected",
                                tint = CrimsonError,
                            )
                        }
                        Box {
                            IconButton(onClick = { showSelectionOverflow = true }) {
                                Icon(
                                    Icons.Outlined.MoreVert,
                                    contentDescription = if (isFa) "گزینه‌های بیشتر" else "More options",
                                )
                            }
                            DropdownMenu(
                                expanded = showSelectionOverflow,
                                onDismissRequest = { showSelectionOverflow = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (isFa) "علامت به‌عنوان خوانده‌شده" else "Mark as read") },
                                    leadingIcon = { Icon(Icons.Outlined.MarkEmailRead, contentDescription = null) },
                                    onClick = {
                                        showSelectionOverflow = false
                                        viewModel.markNotificationsReadByIds(selectedIds.toList())
                                        selectedIds = emptySet()
                                    },
                                    modifier = Modifier.testTag("notif_bulk_mark_read_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isFa) "علامت به‌عنوان خوانده‌نشده" else "Mark as unread") },
                                    leadingIcon = { Icon(Icons.Outlined.MarkEmailUnread, contentDescription = null) },
                                    onClick = {
                                        showSelectionOverflow = false
                                        viewModel.markNotificationsUnreadByIds(selectedIds.toList())
                                        selectedIds = emptySet()
                                    },
                                    modifier = Modifier.testTag("notif_bulk_mark_unread_button"),
                                )
                            }
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (isFa) "مرکز اعلان‌ها" else "Notifications",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (unreadTotal > 0) {
                                val unreadStr = PersianNumbers.formatDigits(unreadTotal.toString(), isFa)
                                Text(
                                    text = if (isFa) "$unreadStr اعلان خوانده‌نشده" else "$unreadStr unread",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("notif_back_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = if (isFa) "بازگشت" else "Back",
                            )
                        }
                    },
                    actions = {
                        if (unreadTotal > 0) {
                            IconButton(
                                onClick = {
                                    viewModel.markAllNotificationsRead(storeId = null)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (isFa) "همه اعلان‌ها خوانده‌شد." else "All notifications marked as read."
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("notif_mark_all_read_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.DoneAll,
                                    contentDescription = if (isFa) "خواندن همه" else "Mark all as read",
                                )
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("notif_overflow_menu_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.MoreVert,
                                    contentDescription = if (isFa) "گزینه‌های بیشتر" else "More options",
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (isFa) "علامت‌گذاری همه به‌عنوان خوانده‌شده" else "Mark all as read") },
                                    leadingIcon = { Icon(Icons.Outlined.DoneAll, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.markAllNotificationsRead(storeId = null)
                                    },
                                )
                                if (!filter.storeId.isNullOrBlank()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isFa) "پاک‌سازی اعلان‌های «${activeFilterStoreName.orEmpty()}»"
                                                else "Clear notifications for ${activeFilterStoreName.orEmpty()}"
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showClearStoreConfirm = true
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isFa) "حذف تمام اعلان‌ها" else "Clear all notifications",
                                            color = CrimsonError,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = CrimsonError)
                                    },
                                    enabled = allRecords.isNotEmpty(),
                                    onClick = {
                                        showOverflowMenu = false
                                        showClearAllConfirm = true
                                    },
                                    modifier = Modifier.testTag("notif_clear_all_menu_item"),
                                )
                            }
                        }
                    },
                )
            }
        },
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
                    .widthIn(max = 780.dp),
            ) {
                if (!isOnline) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.CloudOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = if (isFa) "آفلاین — تاریخچه اعلان‌های ذخیره‌شده در دسترس است."
                                else "Offline — saved notification history remains available.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Filter bar: Read status, Store selector, Categories
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = filter.readFilter == NotificationReadFilter.ALL,
                            onClick = { viewModel.setNotificationFilter(filter.copy(readFilter = NotificationReadFilter.ALL)) },
                            label = { SingleLineLabel(if (isFa) "همه" else "All") },
                            modifier = Modifier.testTag("notif_filter_all"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = filter.readFilter == NotificationReadFilter.UNREAD,
                            onClick = { viewModel.setNotificationFilter(filter.copy(readFilter = NotificationReadFilter.UNREAD)) },
                            label = { SingleLineLabel(if (isFa) "خوانده‌نشده" else "Unread") },
                            modifier = Modifier.testTag("notif_filter_unread"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = filter.readFilter == NotificationReadFilter.READ,
                            onClick = { viewModel.setNotificationFilter(filter.copy(readFilter = NotificationReadFilter.READ)) },
                            label = { SingleLineLabel(if (isFa) "خوانده‌شده" else "Read") },
                            modifier = Modifier.testTag("notif_filter_read"),
                        )
                    }
                    if (storeOptions.size > 1 || filter.storeId != null) {
                        item {
                            Box {
                                FilterChip(
                                    selected = filter.storeId != null,
                                    onClick = { showStoreDropdown = true },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = {
                                        SingleLineLabel(
                                            text = activeFilterStoreName ?: (if (isFa) "همه فروشگاه‌ها" else "All stores"),
                                        )
                                    },
                                    modifier = Modifier.testTag("notif_filter_store_chip"),
                                )
                                DropdownMenu(
                                    expanded = showStoreDropdown,
                                    onDismissRequest = { showStoreDropdown = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (isFa) "همه فروشگاه‌ها" else "All stores") },
                                        onClick = {
                                            showStoreDropdown = false
                                            viewModel.setNotificationFilter(filter.copy(storeId = null))
                                        },
                                    )
                                    storeOptions.forEach { (sid, sname) ->
                                        DropdownMenuItem(
                                            text = { Text(sname) },
                                            onClick = {
                                                showStoreDropdown = false
                                                viewModel.setNotificationFilter(filter.copy(storeId = sid))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    items(
                        listOf(
                            NotificationCategory.ORDERS,
                            NotificationCategory.INVENTORY,
                            NotificationCategory.REVIEWS,
                            NotificationCategory.CONNECTION,
                        ),
                    ) { cat ->
                        val selected = filter.category == cat
                        FilterChip(
                            selected = selected,
                            onClick = {
                                viewModel.setNotificationFilter(filter.copy(category = if (selected) null else cat))
                            },
                            label = { SingleLineLabel(cat.label(settings.language)) },
                            modifier = Modifier.testTag("notif_filter_cat_${cat.wireValue}"),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                if (filteredRecords.isEmpty()) {
                    val hasActiveFilter = filter.readFilter != NotificationReadFilter.ALL ||
                        filter.storeId != null ||
                        filter.category != null
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsNone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                            EmptyStateView(
                                title = if (hasActiveFilter) {
                                    if (isFa) "اعلانی با این فیلتر یافت نشد" else "No matching notifications"
                                } else {
                                    if (isFa) "اعلانی وجود ندارد" else "No notifications yet"
                                },
                                subtitle = if (hasActiveFilter) {
                                    if (isFa) "فیلترهای فعلی را تغییر دهید یا پاک کنید." else "Try adjusting or clearing the active filters."
                                } else {
                                    if (isFa) "سفارش‌های جدید، تغییرات وضعیت، هشدار موجودی و خطاهای اتصال اینجا ذخیره می‌شوند."
                                    else "New orders, status updates, stock alerts, and connection issues will be saved here."
                                },
                            )
                            if (hasActiveFilter) {
                                OutlinedButton(
                                    onClick = { viewModel.setNotificationFilter(NotificationFilterState()) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("notif_reset_filters_button"),
                                ) {
                                    SingleLineLabel(if (isFa) "پاک کردن فیلترها" else "Reset filters")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        groupedSections.forEach { (dateKey, label, sectionItems) ->
                            item(key = "section_$dateKey") {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                                )
                            }
                            items(
                                items = sectionItems,
                                key = { it.id },
                            ) { record ->
                                val isSelected = record.id in selectedIds
                                val isStoreRemoved = record.storeId !in knownStoreIds

                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        if (!inSelectionMode &&
                                            (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd)
                                        ) {
                                            viewModel.deleteNotification(record.id) { removed ->
                                                showUndoSnackbar(
                                                    message = if (isFa) "اعلان حذف شد." else "Notification deleted.",
                                                    deleted = listOf(removed),
                                                )
                                            }
                                            true
                                        } else {
                                            false
                                        }
                                    },
                                )

                                SwipeToDismissBox(
                                    state = dismissState,
                                    enableDismissFromStartToEnd = !inSelectionMode,
                                    enableDismissFromEndToStart = !inSelectionMode,
                                    backgroundContent = {
                                        val bgColor by animateColorAsState(
                                            targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.Settled) {
                                                Color.Transparent
                                            } else {
                                                CrimsonError.copy(alpha = 0.16f)
                                            },
                                            label = "swipe_delete_bg",
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(bgColor)
                                                .padding(horizontal = 20.dp),
                                            contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                                                Alignment.CenterStart
                                            } else {
                                                Alignment.CenterEnd
                                            },
                                        ) {
                                            if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = if (isFa) "حذف" else "Delete",
                                                    tint = CrimsonError,
                                                )
                                            }
                                        }
                                    },
                                ) {
                                    NotificationHistoryCard(
                                        record = record,
                                        language = settings.language,
                                        calendarType = settings.calendarType,
                                        isSelected = isSelected,
                                        isStoreRemoved = isStoreRemoved,
                                        onClick = {
                                            if (inSelectionMode) {
                                                selectedIds = if (isSelected) selectedIds - record.id else selectedIds + record.id
                                            } else {
                                                viewModel.openNotificationFromCenter(record)
                                            }
                                        },
                                        onLongClick = {
                                            selectedIds = if (isSelected) selectedIds - record.id else selectedIds + record.id
                                        },
                                        onToggleRead = {
                                            if (record.isRead) viewModel.markNotificationUnread(record.id)
                                            else viewModel.markNotificationRead(record.id)
                                        },
                                        onDelete = {
                                            viewModel.deleteNotification(record.id) { removed ->
                                                showUndoSnackbar(
                                                    message = if (isFa) "اعلان حذف شد." else "Notification deleted.",
                                                    deleted = listOf(removed),
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearAllConfirm) {
        ConfirmActionDialog(
            title = if (isFa) "حذف تمام اعلان‌ها" else "Clear All Notifications",
            message = if (isFa) {
                "آیا از حذف تمام اعلان‌ها مطمئن هستید؟ این عملیات قابل بازگشت نیست."
            } else {
                "Are you sure you want to delete all notifications? This action cannot be undone."
            },
            confirmText = if (isFa) "حذف همه" else "Delete All",
            isDestructive = true,
            onConfirm = {
                showClearAllConfirm = false
                viewModel.clearNotifications(storeId = null)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (isFa) "تمام اعلان‌ها حذف شدند." else "All notifications deleted."
                    )
                }
            },
            onDismiss = { showClearAllConfirm = false },
        )
    }

    if (showClearStoreConfirm && !filter.storeId.isNullOrBlank()) {
        val targetStoreId = filter.storeId!!
        val targetStoreLabel = activeFilterStoreName ?: targetStoreId
        ConfirmActionDialog(
            title = if (isFa) "حذف اعلان‌های فروشگاه" else "Clear Store Notifications",
            message = if (isFa) {
                "آیا مطمئن هستید که تمام اعلان‌های مربوط به «$targetStoreLabel» حذف شوند؟ اعلان‌های سایر فروشگاه‌ها حفظ می‌شوند."
            } else {
                "Delete all notifications for \"$targetStoreLabel\"? Notifications from other stores will not be affected."
            },
            confirmText = if (isFa) "حذف" else "Delete",
            isDestructive = true,
            onConfirm = {
                showClearStoreConfirm = false
                viewModel.clearNotifications(storeId = targetStoreId)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (isFa) "اعلان‌های «$targetStoreLabel» حذف شدند." else "Notifications for $targetStoreLabel cleared."
                    )
                }
            },
            onDismiss = { showClearStoreConfirm = false },
        )
    }

    if (showDeleteSelectedConfirm && selectedIds.isNotEmpty()) {
        val idsToDelete = selectedIds.toList()
        val countStr = PersianNumbers.formatDigits(idsToDelete.size.toString(), isFa)
        ConfirmActionDialog(
            title = if (isFa) "حذف اعلان‌های انتخاب‌شده" else "Delete Selected Notifications",
            message = if (isFa) {
                "آیا از حذف $countStr اعلان انتخاب‌شده مطمئن هستید؟"
            } else {
                "Delete $countStr selected notifications?"
            },
            confirmText = if (isFa) "حذف" else "Delete",
            isDestructive = true,
            onConfirm = {
                showDeleteSelectedConfirm = false
                selectedIds = emptySet()
                viewModel.deleteNotifications(idsToDelete) { removed ->
                    showUndoSnackbar(
                        message = if (isFa) "$countStr اعلان حذف شد." else "$countStr notifications deleted.",
                        deleted = removed,
                    )
                }
            },
            onDismiss = { showDeleteSelectedConfirm = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotificationHistoryCard(
    record: NotificationRecord,
    language: AppLanguage,
    calendarType: com.example.core.localization.CalendarType,
    isSelected: Boolean,
    isStoreRemoved: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit,
) {
    val isFa = language == AppLanguage.FA
    var showMenu by remember { mutableStateOf(false) }

    val (icon, tint) = iconAndColorFor(record.type)
    val title = remember(record, language) { NotificationFormatter.title(record, language) }
    val body = remember(record, language) { NotificationFormatter.body(record, language) }
    val relTime = remember(record.createdAt, calendarType, language) {
        NotificationFormatter.formatRelativeTime(record.createdAt, calendarType, language)
    }

    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.secondaryContainer
        !record.isRead -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surface
    }
    val readStateDesc = if (record.isRead) {
        if (isFa) "خوانده‌شده" else "Read"
    } else {
        if (isFa) "خوانده‌نشده" else "Unread"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        tonalElevation = if (record.isRead) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics {
                contentDescription = "$readStateDesc, $title, ${record.storeName}, $body, $relTime"
            }
            .testTag("notif_item_${record.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Outlined.Check else icon,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else tint,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!record.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (record.isRead) FontWeight.Medium else FontWeight.Bold,
                        color = if (record.isRead) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (body.isNotBlank()) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AdaptiveChipFlowRow(horizontalSpacing = 8.dp, verticalSpacing = 4.dp) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        SingleLineLabel(
                            text = if (isStoreRemoved) {
                                "${record.storeName} (${if (isFa) "حذف‌شده" else "Removed"})"
                            } else {
                                record.storeName
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = relTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        softWrap = false,
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.testTag("notif_item_menu_${record.id}"),
                ) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = if (isFa) "گزینه‌های اعلان" else "Notification options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (record.isRead) {
                                    if (isFa) "علامت به‌عنوان خوانده‌نشده" else "Mark as unread"
                                } else {
                                    if (isFa) "علامت به‌عنوان خوانده‌شده" else "Mark as read"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (record.isRead) Icons.Outlined.MarkEmailUnread else Icons.Outlined.MarkEmailRead,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            showMenu = false
                            onToggleRead()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isFa) "حذف" else "Delete", color = CrimsonError) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = CrimsonError) },
                        onClick = {
                            showMenu = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun iconAndColorFor(type: NotificationType): Pair<ImageVector, Color> = when (type) {
    NotificationType.NEW_ORDER -> Icons.Outlined.ShoppingBag to StatusCompleted
    NotificationType.ORDER_STATUS_CHANGE -> Icons.Outlined.Sync to MaterialTheme.colorScheme.primary
    NotificationType.LOW_STOCK -> Icons.Outlined.WarningAmber to StatusPending
    NotificationType.OUT_OF_STOCK -> Icons.Outlined.ProductionQuantityLimits to CrimsonError
    NotificationType.PRODUCT_REVIEW -> Icons.Outlined.RateReview to MaterialTheme.colorScheme.tertiary
    NotificationType.STORE_CONNECTION_ERROR -> Icons.Outlined.WifiOff to CrimsonError
}
