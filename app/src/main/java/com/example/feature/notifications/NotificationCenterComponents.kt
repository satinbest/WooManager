package com.example.feature.notifications

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Deselect
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.OfflineBanner
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.SkeletonBox
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.PersianNumbers
import com.example.domain.model.StoreConnection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotificationCenterContent(
    language: AppLanguage,
    calendarType: CalendarType,
    stores: List<StoreConnection>,
    allRecords: List<NotificationRecord>,
    filteredRecords: List<NotificationRecord>,
    groupedSections: List<NotificationDateSection>,
    filter: NotificationFilterState,
    selectedIds: Set<Long>,
    isOnline: Boolean,
    isLoading: Boolean = false,
    nowMillis: Long = System.currentTimeMillis(),
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onFilterChange: (NotificationFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onMarkAllRead: () -> Unit,
    onRequestClearStore: () -> Unit,
    onRequestClearAll: () -> Unit,
    onExitSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onBulkMarkRead: () -> Unit,
    onBulkMarkUnread: () -> Unit,
    onRequestBulkDelete: () -> Unit,
    onOpenRecord: (NotificationRecord) -> Unit,
    onToggleSelectRecord: (Long) -> Unit,
    onToggleReadRecord: (NotificationRecord) -> Unit,
    onDeleteRecord: (NotificationRecord) -> Unit,
) {
    val isFa = language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    val visibleIds = remember(filteredRecords) { filteredRecords.map { it.id }.toSet() }
    val effectiveSelectedIds = remember(selectedIds, visibleIds) {
        NotificationCenterMath.reconcileSelection(selectedIds, visibleIds)
    }
    val inSelectionMode = effectiveSelectedIds.isNotEmpty()
    val allVisibleSelected = remember(effectiveSelectedIds, visibleIds) {
        NotificationCenterMath.areAllVisibleSelected(effectiveSelectedIds, visibleIds)
    }
    val knownStoreIds = remember(stores) { stores.map { it.id }.toSet() }
    val storeOptions = remember(stores, allRecords) {
        NotificationCenterMath.buildStoreOptions(stores, allRecords)
    }
    val activeFilterStoreName = remember(filter.storeId, stores, allRecords) {
        NotificationCenterMath.activeFilterStoreName(filter.storeId, stores, allRecords)
    }
    val unreadTotal = remember(allRecords) { allRecords.count { !it.isRead } }
    val unreadInStore = remember(allRecords, filter.storeId) {
        NotificationCenterMath.unreadCountForStore(allRecords, filter.storeId)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactTopBar = maxWidth < 460.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                AnimatedContent(
                    targetState = inSelectionMode,
                    transitionSpec = {
                        fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)) togetherWith
                            fadeOut(tween(if (reducedMotion) 0 else 110))
                    },
                    label = "notif_topbar_mode",
                ) { selecting ->
                    if (selecting) {
                        NotificationSelectionTopBar(
                            selectedCount = effectiveSelectedIds.size,
                            allVisibleSelected = allVisibleSelected,
                            isCompact = isCompactTopBar,
                            isFa = isFa,
                            onExitSelection = onExitSelection,
                            onToggleSelectAll = onToggleSelectAll,
                            onBulkMarkRead = onBulkMarkRead,
                            onBulkMarkUnread = onBulkMarkUnread,
                            onRequestBulkDelete = onRequestBulkDelete,
                        )
                    } else {
                        NotificationDefaultTopBar(
                            unreadTotal = unreadTotal,
                            hasAnyRecords = allRecords.isNotEmpty(),
                            activeFilterStoreId = filter.storeId,
                            activeFilterStoreName = activeFilterStoreName,
                            isFa = isFa,
                            onBack = onBack,
                            onMarkAllRead = onMarkAllRead,
                            onRequestClearStore = onRequestClearStore,
                            onRequestClearAll = onRequestClearAll,
                        )
                    }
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
                        .widthIn(max = 820.dp),
                ) {
                    if (!isOnline) {
                        Box(
                            modifier = Modifier.padding(
                                horizontal = WooSpacing.screenHorizontal,
                                vertical = WooSpacing.xs,
                            ),
                        ) {
                            OfflineBanner(lastSyncLabel = null, onRetry = null)
                        }
                    }

                    NotificationFilterBar(
                        language = language,
                        filter = filter,
                        unreadInStore = unreadInStore,
                        storeOptions = storeOptions,
                        activeFilterStoreName = activeFilterStoreName,
                        onFilterChange = onFilterChange,
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                    when {
                        isLoading -> {
                            NotificationLoadingSkeleton()
                        }
                        filteredRecords.isEmpty() -> {
                            NotificationEmptyView(
                                hasActiveFilter = NotificationCenterMath.hasActiveFilter(filter),
                                isFa = isFa,
                                onResetFilters = onResetFilters,
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("notif_list"),
                                contentPadding = PaddingValues(
                                    start = WooSpacing.screenHorizontal,
                                    end = WooSpacing.screenHorizontal,
                                    top = 8.dp,
                                    bottom = 32.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                groupedSections.forEach { section ->
                                    item(key = "section_${section.dateKey}") {
                                        NotificationDateHeader(
                                            dateKey = section.dateKey,
                                            label = section.label,
                                            count = section.items.size,
                                            isFa = isFa,
                                        )
                                    }
                                    items(
                                        items = section.items,
                                        key = { it.id },
                                    ) { record ->
                                        val isSelected = record.id in effectiveSelectedIds
                                        val isStoreRemoved = record.storeId != NotificationRouter.APP_SCOPE_STORE_ID &&
                                            record.storeId !in knownStoreIds
                                        SwipeableNotificationRow(
                                            record = record,
                                            language = language,
                                            calendarType = calendarType,
                                            nowMillis = nowMillis,
                                            isSelected = isSelected,
                                            isStoreRemoved = isStoreRemoved,
                                            inSelectionMode = inSelectionMode,
                                            onClick = {
                                                if (inSelectionMode) {
                                                    onToggleSelectRecord(record.id)
                                                } else {
                                                    onOpenRecord(record)
                                                }
                                            },
                                            onLongClick = { onToggleSelectRecord(record.id) },
                                            onToggleRead = { onToggleReadRecord(record) },
                                            onDelete = { onDeleteRecord(record) },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationDefaultTopBar(
    unreadTotal: Int,
    hasAnyRecords: Boolean,
    activeFilterStoreId: String?,
    activeFilterStoreName: String?,
    isFa: Boolean,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onRequestClearStore: () -> Unit,
    onRequestClearAll: () -> Unit,
) {
    var showOverflowMenu by remember { mutableStateOf(false) }

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surface,
        ),
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("notif_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = if (isFa) "بازگشت" else "Back",
                )
            }
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isFa) "مرکز اعلان‌ها" else "Notifications",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NotificationFormatter.badgeText(unreadTotal, if (isFa) AppLanguage.FA else AppLanguage.EN)?.let { badge ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(WooRadius.pill),
                        modifier = Modifier.testTag("notif_unread_badge"),
                    ) {
                        SingleLineLabel(
                            text = badge,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        },
        actions = {
            if (unreadTotal > 0) {
                IconButton(
                    onClick = onMarkAllRead,
                    modifier = Modifier.testTag("notif_mark_all_read_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DoneAll,
                        contentDescription = if (isFa) "علامت‌گذاری همه به‌عنوان خوانده‌شده" else "Mark all as read",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { showOverflowMenu = true },
                    modifier = Modifier.testTag("notif_overflow_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = if (isFa) "گزینه‌های بیشتر" else "More options",
                    )
                }
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false },
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (isFa) "علامت‌گذاری همه به‌عنوان خوانده‌شده" else "Mark all as read",
                            )
                        },
                        leadingIcon = { Icon(Icons.Outlined.DoneAll, contentDescription = null) },
                        enabled = unreadTotal > 0,
                        onClick = {
                            showOverflowMenu = false
                            onMarkAllRead()
                        },
                    )
                    if (!activeFilterStoreId.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isFa) {
                                        "پاک‌سازی اعلان‌های «${activeFilterStoreName.orEmpty()}»"
                                    } else {
                                        "Clear notifications for ${activeFilterStoreName.orEmpty()}"
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onRequestClearStore()
                            },
                            modifier = Modifier.testTag("notif_clear_store_menu_item"),
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isFa) "حذف تمام اعلان‌ها (همه فروشگاه‌ها)" else "Clear all notifications (all stores)",
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        enabled = hasAnyRecords,
                        onClick = {
                            showOverflowMenu = false
                            onRequestClearAll()
                        },
                        modifier = Modifier.testTag("notif_clear_all_menu_item"),
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationSelectionTopBar(
    selectedCount: Int,
    allVisibleSelected: Boolean,
    isCompact: Boolean,
    isFa: Boolean,
    onExitSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onBulkMarkRead: () -> Unit,
    onBulkMarkUnread: () -> Unit,
    onRequestBulkDelete: () -> Unit,
) {
    var showSelectionOverflow by remember { mutableStateOf(false) }

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        navigationIcon = {
            IconButton(
                onClick = onExitSelection,
                modifier = Modifier.testTag("notif_exit_selection_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = if (isFa) "خروج از حالت انتخاب" else "Exit selection",
                )
            }
        },
        title = {
            val countStr = PersianNumbers.formatDigits(selectedCount.toString(), isFa)
            Text(
                text = if (isFa) "$countStr مورد" else "$countStr selected",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("notif_selection_count"),
            )
        },
        actions = {
            IconButton(
                onClick = onToggleSelectAll,
                modifier = Modifier.testTag("notif_select_all_button"),
            ) {
                Icon(
                    imageVector = if (allVisibleSelected) Icons.Outlined.Deselect else Icons.Outlined.SelectAll,
                    contentDescription = if (allVisibleSelected) {
                        if (isFa) "لغو انتخاب همه موارد نمایش‌داده‌شده" else "Deselect all visible"
                    } else {
                        if (isFa) "انتخاب همه موارد نمایش‌داده‌شده" else "Select all visible"
                    },
                )
            }
            if (!isCompact) {
                IconButton(
                    onClick = onBulkMarkRead,
                    modifier = Modifier.testTag("notif_bulk_mark_read_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MarkEmailRead,
                        contentDescription = if (isFa) "علامت به‌عنوان خوانده‌شده" else "Mark as read",
                    )
                }
                IconButton(
                    onClick = onBulkMarkUnread,
                    modifier = Modifier.testTag("notif_bulk_mark_unread_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MarkEmailUnread,
                        contentDescription = if (isFa) "علامت به‌عنوان خوانده‌نشده" else "Mark as unread",
                    )
                }
            }
            IconButton(
                onClick = onRequestBulkDelete,
                modifier = Modifier.testTag("notif_bulk_delete_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = if (isFa) "حذف موارد انتخاب‌شده" else "Delete selected",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            if (isCompact) {
                Box {
                    IconButton(onClick = { showSelectionOverflow = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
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
                                onBulkMarkRead()
                            },
                            modifier = Modifier.testTag("notif_bulk_mark_read_button"),
                        )
                        DropdownMenuItem(
                            text = { Text(if (isFa) "علامت به‌عنوان خوانده‌نشده" else "Mark as unread") },
                            leadingIcon = { Icon(Icons.Outlined.MarkEmailUnread, contentDescription = null) },
                            onClick = {
                                showSelectionOverflow = false
                                onBulkMarkUnread()
                            },
                            modifier = Modifier.testTag("notif_bulk_mark_unread_button"),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun NotificationFilterBar(
    language: AppLanguage,
    filter: NotificationFilterState,
    unreadInStore: Int,
    storeOptions: List<Pair<String, String>>,
    activeFilterStoreName: String?,
    onFilterChange: (NotificationFilterState) -> Unit,
) {
    val isFa = language == AppLanguage.FA
    var showStoreDropdown by remember { mutableStateOf(false) }

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = WooSpacing.screenHorizontal, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "filter_all") {
            FilterChip(
                selected = filter.readFilter == NotificationReadFilter.ALL,
                onClick = { onFilterChange(filter.copy(readFilter = NotificationReadFilter.ALL)) },
                label = { SingleLineLabel(if (isFa) "همه" else "All") },
                modifier = Modifier.testTag("notif_filter_all"),
            )
        }
        item(key = "filter_unread") {
            val unreadLabel = if (unreadInStore > 0) {
                val n = PersianNumbers.formatDigits(unreadInStore.toString(), isFa)
                if (isFa) "خوانده‌نشده ($n)" else "Unread ($n)"
            } else {
                if (isFa) "خوانده‌نشده" else "Unread"
            }
            FilterChip(
                selected = filter.readFilter == NotificationReadFilter.UNREAD,
                onClick = { onFilterChange(filter.copy(readFilter = NotificationReadFilter.UNREAD)) },
                label = { SingleLineLabel(unreadLabel) },
                modifier = Modifier.testTag("notif_filter_unread"),
            )
        }
        item(key = "filter_read") {
            FilterChip(
                selected = filter.readFilter == NotificationReadFilter.READ,
                onClick = { onFilterChange(filter.copy(readFilter = NotificationReadFilter.READ)) },
                label = { SingleLineLabel(if (isFa) "خوانده‌شده" else "Read") },
                modifier = Modifier.testTag("notif_filter_read"),
            )
        }

        if (storeOptions.size > 1 || !filter.storeId.isNullOrBlank()) {
            item(key = "divider_store") {
                VerticalDivider(
                    modifier = Modifier.height(22.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
            item(key = "filter_store") {
                Box {
                    FilterChip(
                        selected = !filter.storeId.isNullOrBlank(),
                        onClick = { showStoreDropdown = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Storefront,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = {
                            Text(
                                text = activeFilterStoreName ?: (if (isFa) "همه فروشگاه‌ها" else "All stores"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp),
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
                                onFilterChange(filter.copy(storeId = null))
                            },
                            modifier = Modifier.testTag("notif_store_option_all"),
                        )
                        storeOptions.forEach { (sid, sname) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = sname,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                onClick = {
                                    showStoreDropdown = false
                                    onFilterChange(filter.copy(storeId = sid))
                                },
                                modifier = Modifier.testTag("notif_store_option_$sid"),
                            )
                        }
                    }
                }
            }
        }

        item(key = "divider_cat") {
            VerticalDivider(
                modifier = Modifier.height(22.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }

        items(
            items = NotificationCenterMath.supportedCategories,
            key = { "cat_${it.wireValue}" },
        ) { cat ->
            val selected = filter.category == cat
            FilterChip(
                selected = selected,
                onClick = {
                    onFilterChange(filter.copy(category = if (selected) null else cat))
                },
                leadingIcon = {
                    Icon(
                        imageVector = categoryIcon(cat),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = { SingleLineLabel(cat.label(language)) },
                modifier = Modifier.testTag("notif_filter_cat_${cat.wireValue}"),
            )
        }
    }
}

@Composable
private fun NotificationDateHeader(
    dateKey: String,
    label: String,
    count: Int,
    isFa: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp, start = 4.dp, end = 4.dp)
            .testTag("notif_date_header_$dateKey"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
            shape = RoundedCornerShape(WooRadius.pill),
        ) {
            SingleLineLabel(
                text = PersianNumbers.formatDigits(count.toString(), isFa),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        )
    }
}

@Composable
private fun NotificationEmptyView(
    hasActiveFilter: Boolean,
    isFa: Boolean,
    onResetFilters: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag(if (hasActiveFilter) "notif_filtered_empty_state" else "notif_empty_state"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (hasActiveFilter) Icons.Outlined.FilterAltOff else Icons.Outlined.NotificationsNone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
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
                    if (isFa) {
                        "سفارش‌های جدید، تغییرات وضعیت، هشدار موجودی و خطاهای اتصال اینجا ذخیره می‌شوند."
                    } else {
                        "New orders, status updates, stock alerts, and connection issues will be saved here."
                    }
                },
            )
            if (hasActiveFilter) {
                OutlinedButton(
                    onClick = onResetFilters,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("notif_reset_filters_button"),
                ) {
                    SingleLineLabel(if (isFa) "پاک کردن فیلترها" else "Reset filters")
                }
            }
        }
    }
}

@Composable
private fun NotificationLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = WooSpacing.screenHorizontal, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SkeletonBox(heightDp = 18, modifier = Modifier.width(96.dp))
        repeat(5) {
            SkeletonBox(heightDp = 88)
        }
    }
}
