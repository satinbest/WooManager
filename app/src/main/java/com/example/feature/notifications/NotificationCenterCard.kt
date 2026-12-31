package com.example.feature.notifications

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.ProductionQuantityLimits
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeableNotificationRow(
    record: NotificationRecord,
    language: AppLanguage,
    calendarType: CalendarType,
    nowMillis: Long,
    isSelected: Boolean,
    isStoreRemoved: Boolean,
    inSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit,
) {
    val isFa = language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (!inSelectionMode &&
                (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd)
            ) {
                onDelete()
                true
            } else {
                false
            }
        },
    )

    // Ensure restored items after Undo never remain visually dismissed.
    LaunchedEffect(record.id) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }

    val errorColor = MaterialTheme.colorScheme.error
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = !inSelectionMode,
        enableDismissFromEndToStart = !inSelectionMode,
        backgroundContent = {
            val isActive = dismissState.targetValue != SwipeToDismissBoxValue.Settled
            val bgColor by animateColorAsState(
                targetValue = if (isActive) errorColor.copy(alpha = 0.14f) else Color.Transparent,
                animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
                label = "notif_swipe_bg",
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(WooRadius.card))
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                },
            ) {
                if (isActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = if (isFa) "حذف" else "Delete",
                            tint = errorColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (isFa) "حذف" else "Delete",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = errorColor,
                        )
                    }
                }
            }
        },
    ) {
        NotificationHistoryCard(
            record = record,
            language = language,
            calendarType = calendarType,
            nowMillis = nowMillis,
            isSelected = isSelected,
            isStoreRemoved = isStoreRemoved,
            onClick = onClick,
            onLongClick = onLongClick,
            onToggleRead = onToggleRead,
            onDelete = onDelete,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun NotificationHistoryCard(
    record: NotificationRecord,
    language: AppLanguage,
    calendarType: CalendarType,
    nowMillis: Long,
    isSelected: Boolean,
    isStoreRemoved: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit,
) {
    val isFa = language == AppLanguage.FA
    val reducedMotion = rememberReducedMotion()
    val layoutDirection = LocalLayoutDirection.current
    var showMenu by remember(record.id) { mutableStateOf(false) }

    val (icon, tint) = iconAndColorFor(record.type)
    val title = remember(record, language) { NotificationFormatter.title(record, language) }
    val body = remember(record, language) { NotificationFormatter.body(record, language) }
    val relTime = remember(record.createdAt, calendarType, language, nowMillis) {
        NotificationFormatter.formatRelativeTime(record.createdAt, calendarType, language, nowMillis)
    }

    val targetContainer = when {
        isSelected -> MaterialTheme.colorScheme.secondaryContainer
        !record.isRead -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.surface
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
        label = "notif_card_container",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            !record.isRead -> MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        },
        animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
        label = "notif_card_border",
    )
    val accentRailColor = MaterialTheme.colorScheme.primary
    val showUnreadRail = !record.isRead && !isSelected

    val readStateDesc = if (record.isRead) {
        if (isFa) "خوانده‌شده" else "Read"
    } else {
        if (isFa) "خوانده‌نشده" else "Unread"
    }
    val selectionDesc = if (isSelected) {
        if (isFa) "انتخاب‌شده، " else "Selected, "
    } else {
        ""
    }
    val isAppLevel = record.storeId == NotificationRouter.APP_SCOPE_STORE_ID
    val storeLabel = when {
        isAppLevel -> "WooManager"
        isStoreRemoved -> "${record.storeName} (${if (isFa) "حذف‌شده" else "Removed"})"
        else -> record.storeName
    }

    Surface(
        shape = RoundedCornerShape(WooRadius.card),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = if (record.isRead && !isSelected) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WooRadius.card))
            .animateContentSize(animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring())
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics {
                contentDescription = "$selectionDesc$readStateDesc, $title, $storeLabel, $body, $relTime"
            }
            .testTag("notif_item_${record.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    if (showUnreadRail) {
                        val railWidth = 3.5.dp.toPx()
                        val x = if (layoutDirection == LayoutDirection.Rtl) size.width - railWidth else 0f
                        drawRect(
                            color = accentRailColor,
                            topLeft = Offset(x, 0f),
                            size = Size(railWidth, size.height),
                        )
                    }
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val avatarBg by animateColorAsState(
                    targetValue = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        record.isRead -> tint.copy(alpha = 0.10f)
                        else -> tint.copy(alpha = 0.15f)
                    },
                    animationSpec = tween(if (reducedMotion) 0 else WooMotion.FAST_MS),
                    label = "notif_avatar_bg",
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(avatarBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Outlined.Check else icon,
                        contentDescription = null,
                        tint = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            record.isRead -> tint.copy(alpha = 0.78f)
                            else -> tint
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!record.isRead) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (record.isRead) FontWeight.Medium else FontWeight.Bold,
                            color = if (record.isRead) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (body.isNotBlank()) {
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (record.isRead) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
                            },
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = when {
                                isAppLevel -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                isStoreRemoved -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                            },
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("notif_store_badge_${record.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = if (isAppLevel) Icons.Outlined.SystemUpdate else Icons.Outlined.Storefront,
                                    contentDescription = null,
                                    tint = when {
                                        isAppLevel -> MaterialTheme.colorScheme.onPrimaryContainer
                                        isStoreRemoved -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = storeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        isAppLevel -> MaterialTheme.colorScheme.onPrimaryContainer
                                        isStoreRemoved -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = relTime,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.testTag("notif_item_menu_${record.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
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
                                    },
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
                            text = {
                                Text(
                                    text = if (isFa) "حذف" else "Delete",
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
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
}

@Composable
internal fun categoryIcon(category: NotificationCategory): ImageVector = when (category) {
    NotificationCategory.ORDERS -> Icons.Outlined.ShoppingBag
    NotificationCategory.INVENTORY -> Icons.Outlined.Inventory2
    NotificationCategory.REVIEWS -> Icons.Outlined.RateReview
    NotificationCategory.CONNECTION -> Icons.Outlined.WifiOff
    NotificationCategory.SYSTEM -> Icons.Outlined.SystemUpdate
}

@Composable
internal fun iconAndColorFor(type: NotificationType): Pair<ImageVector, Color> {
    val palette = rememberWooAnalyticsPalette()
    val cs = MaterialTheme.colorScheme
    return when (type) {
        NotificationType.NEW_ORDER -> Icons.Outlined.ShoppingBag to palette.positive
        NotificationType.ORDER_STATUS_CHANGE -> Icons.Outlined.Sync to cs.primary
        NotificationType.LOW_STOCK -> Icons.Outlined.WarningAmber to palette.warning
        NotificationType.OUT_OF_STOCK -> Icons.Outlined.ProductionQuantityLimits to cs.error
        NotificationType.PRODUCT_REVIEW -> Icons.Outlined.RateReview to cs.tertiary
        NotificationType.STORE_CONNECTION_ERROR -> Icons.Outlined.WifiOff to cs.error
        NotificationType.APP_UPDATE_AVAILABLE -> Icons.Outlined.SystemUpdate to cs.primary
    }
}
