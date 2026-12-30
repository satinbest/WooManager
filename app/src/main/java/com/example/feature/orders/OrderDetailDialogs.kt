package com.example.feature.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.OrderStatusBadge
import com.example.core.designsystem.ResponsiveFormDialog
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooRadius
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Order
import com.example.domain.usecase.OrderTrackingHelper
import com.example.ui.theme.CrimsonError

/**
 * Prevents accidental one-tap order status updates on production orders.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OrderStatusConfirmDialog(
    orderNumber: String,
    currentStatus: String,
    currentStatusLabel: String?,
    targetStatus: String,
    targetStatusLabel: String?,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.SwapHoriz,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
        },
        title = {
            Text(
                text = if (isFa) {
                    "تغییر وضعیت سفارش #${PersianNumbers.formatDigits(orderNumber, true)}"
                } else {
                    "Update Order #$orderNumber Status"
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = if (isFa) {
                    "آیا از تغییر وضعیت این سفارش مطمئن هستید؟ در صورت فعال بودن ایمیل‌های ووکامرس ممکن است برای مشتری اطلاع‌رسانی ارسال شود."
                } else {
                    "Are you sure you want to change this order's status? Customers may receive an email notification if WooCommerce emails are enabled."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(WooRadius.control),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    OrderStatusBadge(
                        status = currentStatus,
                        isFa = isFa,
                        customLabel = currentStatusLabel,
                    )
                    Text(
                        text = if (isFa) "←" else "→",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OrderStatusBadge(
                        status = targetStatus,
                        isFa = isFa,
                        customLabel = targetStatusLabel,
                    )
                }
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = onConfirm,
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_status_change_button"),
            ) {
                SingleLineLabel(if (isFa) "تأیید تغییر وضعیت" else "Confirm Change")
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}

@Composable
internal fun RefundConfirmDialog(
    order: Order,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Boolean) -> Unit,
) {
    var amount by remember { mutableStateOf(order.total.toPlainString()) }
    var reason by remember { mutableStateOf("") }
    var apiRefund by remember { mutableStateOf(false) }

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isFa) "تأیید نهایی بازپرداخت" else "Confirm Refund",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(WooRadius.chip),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isFa) {
                        "هشدار مالی: ثبت بازپرداخت در ووکامرس الزاماً به معنای واریز خودکار وجه از درگاه بانکی نیست. در صورت عدم پشتیبانی درگاه، مبلغ باید دستی بازگردانده شود."
                    } else {
                        "Financial notice: Recording a refund in WooCommerce does not automatically guarantee the payment gateway returns the funds unless supported by the gateway."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(10.dp),
                )
            }
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text(if (isFa) "مبلغ بازپرداخت (${order.currency})" else "Refund Amount (${order.currency})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text(if (isFa) "دلیل بازپرداخت" else "Reason") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = apiRefund, onCheckedChange = { apiRefund = it })
                Text(
                    if (isFa) "تلاش برای بازگشت خودکار وجه از طریق درگاه پرداخت"
                    else "Attempt automatic gateway refund (api_refund)",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = { if (amount.isNotBlank()) onConfirm(amount.trim(), reason.trim(), apiRefund) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_refund_button"),
            ) { SingleLineLabel(if (isFa) "ثبت بازپرداخت" else "Submit Refund") }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}

@Composable
internal fun ConfirmTrackingNoteDialog(
    notePreview: String,
    isFa: Boolean,
    hasPhone: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onSendSmsAfter: () -> Unit,
) {
    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.MarkEmailRead,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = if (isFa) "افزودن کد رهگیری به یادداشت مشتری" else "Add Tracking Customer Note",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = if (isFa) {
                    "آیا مایلید این پیام به عنوان یادداشت قابل مشاهده برای مشتری در سفارش ثبت شود؟"
                } else {
                    "Add this message as a customer-visible order note in WooCommerce?"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(WooRadius.chip),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = notePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Text(
                text = if (isFa) {
                    "در صورت فعال بودن ایمیل‌های ووکامرس، این یادداشت برای خریدار ایمیل نیز خواهد شد."
                } else {
                    "If WooCommerce emails are enabled, the customer will also receive an email notification."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = onConfirm,
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_tracking_note_button"),
            ) {
                SingleLineLabel(if (isFa) "تأیید و ثبت یادداشت" else "Confirm & Add")
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(if (isFa) "بعداً" else "Not Now")
            }
        },
        extraDismissButton = if (hasPhone) {
            { btnModifier ->
                OutlinedButton(
                    onClick = onSendSmsAfter,
                    modifier = btnModifier
                        .heightIn(min = 48.dp)
                        .testTag("tracking_note_open_sms_button"),
                ) {
                    SingleLineLabel(if (isFa) "ارسال پیامک" else "Send SMS")
                }
            }
        } else null,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrackingSmsDialog(
    order: Order,
    storeName: String,
    trackingCode: String,
    initialTemplate: String,
    isFa: Boolean,
    onDismiss: () -> Unit,
    onLaunchSms: (template: String, renderedBody: String, saveTemplate: Boolean) -> Unit,
) {
    var template by remember(initialTemplate) { mutableStateOf(initialTemplate) }
    var saveTemplate by remember { mutableStateOf(true) }
    val preview = remember(template, order, storeName, trackingCode) {
        OrderTrackingHelper.renderSmsTemplate(
            template = template,
            order = order,
            storeName = storeName,
            trackingCode = trackingCode,
        )
    }

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Sms,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = if (isFa) "ارسال پیامک کد رهگیری" else "Send Tracking SMS",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = "${if (isFa) "گیرنده:" else "Recipient:"} ${order.billing.phone}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            OutlinedTextField(
                value = template,
                onValueChange = { template = it },
                label = { Text(if (isFa) "قالب پیامک (فارسی)" else "SMS Template (Persian)") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tracking_sms_template_input"),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OrderTrackingHelper.PLACEHOLDERS.forEach { placeholder ->
                    SuggestionChip(
                        onClick = {
                            template = if (template.isBlank() || template.endsWith(" ") || template.endsWith("\n")) {
                                "$template$placeholder"
                            } else {
                                "$template $placeholder"
                            }
                        },
                        label = { SingleLineLabel(placeholder, style = MaterialTheme.typography.labelSmall) },
                    )
                }
                TextButton(
                    onClick = { template = OrderTrackingHelper.DEFAULT_SMS_TEMPLATE_FA },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    SingleLineLabel(
                        if (isFa) "پیش‌فرض" else "Reset",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Text(
                text = if (isFa) "پیش‌نمایش پیام" else "Message Preview",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(WooRadius.chip),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .padding(12.dp)
                        .testTag("tracking_sms_preview_text"),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = saveTemplate,
                    onCheckedChange = { saveTemplate = it },
                )
                Text(
                    text = if (isFa) "ذخیره این قالب برای سفارش‌های بعدی" else "Save this template for future orders",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = { onLaunchSms(template, preview, saveTemplate) },
                enabled = preview.isNotBlank() && order.billing.phone.isNotBlank(),
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("launch_tracking_sms_button"),
            ) {
                SingleLineLabel(if (isFa) "باز کردن پیامک" else "Open SMS App")
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}
