package com.example.feature.orders

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.*
import com.example.core.localization.PersianNumbers
import com.example.domain.model.BatchOrderStatusResult
import com.example.domain.model.Order
import com.example.domain.model.OrderStatusHelper
import com.example.domain.model.OrderStatusOption

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkStatusConfirmDialog(
    selectedOrders: List<Order>,
    orderStatuses: List<OrderStatusOption>,
    isFa: Boolean,
    isApplying: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val selectableStatuses = remember(orderStatuses) {
        if (orderStatuses.isNotEmpty()) {
            orderStatuses.filterNot { it.slug == "any" || it.slug == "trash" }
        } else {
            listOf(
                OrderStatusOption("pending", "در انتظار پرداخت"),
                OrderStatusOption("processing", "در حال انجام"),
                OrderStatusOption("on-hold", "در انتظار بررسی"),
                OrderStatusOption("completed", "تکمیل شده"),
                OrderStatusOption("cancelled", "لغو شده"),
                OrderStatusOption("refunded", "مسترد شده"),
                OrderStatusOption("failed", "ناموفق"),
            )
        }
    }

    var targetStatus by remember(selectableStatuses) {
        mutableStateOf(
            selectableStatuses.firstOrNull { it.slug == "completed" }?.slug
                ?: selectableStatuses.firstOrNull()?.slug
                ?: "processing"
        )
    }

    val previewNumbers = remember(selectedOrders, isFa) {
        val shown = selectedOrders.take(6).joinToString("، ") {
            "#${PersianNumbers.formatDigits(it.number.ifBlank { it.id.toString() }, isFa)}"
        }
        if (selectedOrders.size > 6) {
            val rest = PersianNumbers.formatDigits((selectedOrders.size - 6).toString(), isFa)
            if (isFa) "$shown و $rest سفارش دیگر" else "$shown +$rest more"
        } else {
            shown
        }
    }

    val countText = PersianNumbers.formatDigits(selectedOrders.size.toString(), isFa)
    val selectedStatusLabel = remember(targetStatus, selectableStatuses, isFa) {
        val opt = selectableStatuses.firstOrNull { it.slug == targetStatus }
        orderStatusStyle(targetStatus, isFa, opt?.label).first
    }

    ResponsiveFormDialog(
        onDismissRequest = { if (!isApplying) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Outlined.EditNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (isFa) "تغییر وضعیت گروهی" else "Bulk Status Change",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            Text(
                text = if (isFa) {
                    "وضعیت $countText سفارش انتخاب‌شده تغییر خواهد کرد:"
                } else {
                    "Change status for $countText selected order(s):"
                },
                style = MaterialTheme.typography.bodyMedium,
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = previewNumbers,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }

            Text(
                text = if (isFa) "وضعیت جدید را انتخاب کنید:" else "Select new status:",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                selectableStatuses.forEach { opt ->
                    val normalized = OrderStatusHelper.normalizeSlug(opt.slug)
                    val label = orderStatusStyle(normalized, isFa, opt.label).first
                    FilterChip(
                        selected = targetStatus == normalized,
                        enabled = !isApplying,
                        onClick = { targetStatus = normalized },
                        label = { SingleLineLabel(label, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("bulk_status_chip_$normalized"),
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (isFa) {
                            "تغییر وضعیت به «$selectedStatusLabel» ممکن است بر اساس تنظیمات ووکامرس، ایمیل یا پیامک اطلاع‌رسانی برای مشتریان ارسال کند."
                        } else {
                            "Changing status to \"$selectedStatusLabel\" may trigger WooCommerce customer emails depending on store settings."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = { onConfirm(targetStatus) },
                enabled = !isApplying && selectedOrders.isNotEmpty(),
                modifier = btnModifier.testTag("bulk_status_confirm_button"),
            ) {
                if (isApplying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                SingleLineLabel(
                    if (isApplying) {
                        if (isFa) "در حال اعمال..." else "Applying..."
                    } else {
                        if (isFa) "تأیید و اعمال" else "Confirm & Apply"
                    }
                )
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                enabled = !isApplying,
                modifier = btnModifier.testTag("bulk_status_cancel_button"),
            ) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}

@Composable
fun BatchOrderStatusFailureDialog(
    report: BatchOrderStatusResult,
    targetStatusLabel: String,
    isFa: Boolean,
    isRetrying: Boolean,
    onRetryFailed: () -> Unit,
    onDismiss: () -> Unit,
) {
    val okText = PersianNumbers.formatDigits(report.succeededCount.toString(), isFa)
    val failText = PersianNumbers.formatDigits(report.failedCount.toString(), isFa)

    ResponsiveFormDialog(
        onDismissRequest = { if (!isRetrying) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = if (isFa) "گزارش خطای تغییر وضعیت" else "Bulk Status Report",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            Text(
                text = if (isFa) {
                    "وضعیت جدید: «$targetStatusLabel»\nموفق: $okText سفارش  •  ناموفق: $failText سفارش"
                } else {
                    "Target status: \"$targetStatusLabel\"\nSucceeded: $okText  •  Failed: $failText"
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )

            report.failures.forEach { failure ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val orderLabel = "#${PersianNumbers.formatDigits(failure.orderNumber.ifBlank { failure.orderId.toString() }, isFa)}"
                        Text(
                            text = if (isFa) "سفارش $orderLabel" else "Order $orderLabel",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = failure.reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = onRetryFailed,
                enabled = !isRetrying && report.failures.isNotEmpty(),
                modifier = btnModifier.testTag("bulk_status_retry_failed_button"),
            ) {
                SingleLineLabel(
                    if (isRetrying) {
                        if (isFa) "در حال تلاش..." else "Retrying..."
                    } else {
                        if (isFa) "تلاش مجدد ناموفق‌ها" else "Retry Failed"
                    }
                )
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                enabled = !isRetrying,
                modifier = btnModifier.testTag("bulk_status_report_close_button"),
            ) {
                SingleLineLabel(if (isFa) "بستن" else "Close")
            }
        },
    )
}
