package com.example.feature.orders

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.designsystem.shouldStackRow
import com.example.core.localization.AppLanguage
import com.example.core.localization.CalendarType
import com.example.core.localization.JalaliCalendar
import com.example.core.localization.PersianNumbers
import com.example.domain.model.Order
import com.example.domain.model.OrderNote
import com.example.domain.usecase.OrderTrackingHelper
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OrderDetailTrackingCard(
    order: Order,
    isFa: Boolean,
    isOnline: Boolean,
    canWrite: Boolean,
    trackingInput: String,
    onTrackingInputChange: (String) -> Unit,
    isSaving: Boolean,
    onSaveTracking: () -> Unit,
    onAddAsCustomerNote: () -> Unit,
    onOpenSmsDialog: () -> Unit,
    onCopyTracking: (String) -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    val reducedMotion = rememberReducedMotion()
    val savedCode = order.trackingCode
    val normalizedInput = OrderTrackingHelper.normalizeCode(trackingInput)
    val fontScale = LocalDensity.current.fontScale

    OrderDetailCardSurface(
        modifier = Modifier
            .animateContentSize(
                animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring(),
            )
            .testTag("order_tracking_card"),
    ) {
        Column(
            modifier = Modifier.padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Text(
                        text = if (isFa) "کد رهگیری پستی" else "Postal Tracking Code",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                AnimatedVisibility(
                    visible = savedCode.isNotBlank(),
                    enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)),
                    exit = fadeOut(tween(if (reducedMotion) 0 else 120)),
                ) {
                    Surface(
                        color = palette.positive.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(WooRadius.pill),
                        modifier = Modifier.testTag("tracking_saved_badge"),
                    ) {
                        SingleLineLabel(
                            text = if (isFa) "ذخیره‌شده" else "Saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.positive,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Text(
                text = if (isFa) {
                    "ذخیره در متادیتای سفارش (${OrderTrackingHelper.META_KEY}) بدون نیاز به افزونه"
                } else {
                    "Saved in order meta_data (${OrderTrackingHelper.META_KEY}) without a plugin"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = trackingInput,
                onValueChange = onTrackingInputChange,
                enabled = isOnline && canWrite && !isSaving,
                label = { Text(if (isFa) "کد مرسوله پستی" else "Tracking number") },
                placeholder = { Text(if (isFa) "مثلاً: 123456789012345678901234" else "e.g. 123456789012345678901234") },
                singleLine = true,
                shape = RoundedCornerShape(WooRadius.control),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                trailingIcon = {
                    val copyTarget = normalizedInput.ifBlank { savedCode }
                    if (copyTarget.isNotBlank()) {
                        IconButton(
                            onClick = { onCopyTracking(copyTarget) },
                            modifier = Modifier.testTag("copy_tracking_code_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = if (isFa) "کپی کد رهگیری" else "Copy tracking code",
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_tracking_code_input"),
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackActions = shouldStackRow(maxWidth, fontScale, 320f)
                val saveButton: @Composable (Modifier) -> Unit = { m ->
                    Button(
                        onClick = onSaveTracking,
                        enabled = isOnline && canWrite && !isSaving && normalizedInput.isNotBlank(),
                        shape = RoundedCornerShape(WooRadius.control),
                        modifier = m
                            .heightIn(min = 48.dp)
                            .testTag("save_tracking_code_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        SingleLineLabel(
                            if (savedCode.isNotBlank()) {
                                if (isFa) "به‌روزرسانی" else "Update"
                            } else {
                                if (isFa) "ذخیره کد رهگیری" else "Save Tracking"
                            },
                        )
                    }
                }
                val smsButton: @Composable (Modifier) -> Unit = { m ->
                    FilledTonalButton(
                        onClick = onOpenSmsDialog,
                        enabled = savedCode.isNotBlank() || normalizedInput.isNotBlank(),
                        shape = RoundedCornerShape(WooRadius.control),
                        modifier = m
                            .heightIn(min = 48.dp)
                            .testTag("open_tracking_sms_button"),
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        SingleLineLabel(if (isFa) "ارسال پیامک" else "Send SMS")
                    }
                }

                if (stackActions) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        saveButton(Modifier.fillMaxWidth())
                        smsButton(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        saveButton(Modifier.weight(1f))
                        smsButton(Modifier.weight(1f))
                    }
                }
            }

            if (savedCode.isNotBlank() && isOnline && canWrite) {
                OutlinedButton(
                    onClick = onAddAsCustomerNote,
                    shape = RoundedCornerShape(WooRadius.control),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("add_tracking_customer_note_button"),
                ) {
                    Icon(Icons.Outlined.MarkEmailRead, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    SingleLineLabel(if (isFa) "ثبت در یادداشت مشتری" else "Add as Customer Note")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OrderDetailNotesCard(
    order: Order,
    notes: List<OrderNote>,
    isFa: Boolean,
    isOnline: Boolean,
    canWrite: Boolean,
    zoneId: ZoneId,
    calendarType: CalendarType,
    language: AppLanguage,
    noteText: String,
    onNoteTextChange: (String) -> Unit,
    isCustomerNote: Boolean,
    onCustomerNoteChange: (Boolean) -> Unit,
    onSendNote: () -> Unit,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reducedMotion = rememberReducedMotion()
    val hasAnyNotes = order.customerNote.isNotBlank() || notes.isNotEmpty()

    OrderDetailCardSurface(
        modifier = Modifier.animateContentSize(
            animationSpec = if (reducedMotion) tween(0) else WooMotion.crispSpring(),
        ),
    ) {
        Column(
            modifier = Modifier.padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitleRow(
                title = if (isFa) "یادداشت‌های سفارش" else "Order Notes",
                icon = Icons.Outlined.MarkEmailRead,
                trailing = if (notes.isNotEmpty()) {
                    {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(WooRadius.pill),
                        ) {
                            SingleLineLabel(
                                text = PersianNumbers.formatDigits(notes.size.toString(), isFa),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                } else null,
            )

            // Buyer checkout note
            if (order.customerNote.isNotBlank()) {
                val accent = MaterialTheme.colorScheme.secondary
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(WooRadius.control),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_buyer_note"),
                ) {
                    Column(
                        modifier = Modifier
                            .drawBehind {
                                val stripeW = 3.dp.toPx()
                                val left = if (isRtl) size.width - stripeW else 0f
                                drawRect(
                                    color = accent,
                                    topLeft = Offset(left, 0f),
                                    size = Size(stripeW, size.height),
                                )
                            }
                            .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (isFa) "یادداشت خریدار هنگام ثبت سفارش" else "Customer checkout note",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Text(
                            text = order.customerNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            if (!hasAnyNotes) {
                Text(
                    text = if (isFa) "هنوز یادداشتی برای این سفارش ثبت نشده است." else "No notes have been added to this order yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("order_notes_empty"),
                )
            } else {
                notes.forEach { n ->
                    val isPublic = n.customerNote
                    val accent = if (isPublic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    Surface(
                        color = if (isPublic) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                        shape = RoundedCornerShape(WooRadius.control),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(if (isPublic) "order_note_public_${n.id}" else "order_note_private_${n.id}"),
                    ) {
                        Column(
                            modifier = Modifier
                                .drawBehind {
                                    val stripeW = 3.dp.toPx()
                                    val left = if (isRtl) size.width - stripeW else 0f
                                    drawRect(
                                        color = accent.copy(alpha = 0.85f),
                                        topLeft = Offset(left, 0f),
                                        size = Size(stripeW, size.height),
                                    )
                                }
                                .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    color = if (isPublic) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)
                                    },
                                    shape = RoundedCornerShape(WooRadius.pill),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isPublic) Icons.Outlined.Public else Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = if (isPublic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        SingleLineLabel(
                                            text = if (isPublic) {
                                                if (isFa) "مشتری" else "Customer"
                                            } else {
                                                if (isFa) "داخلی" else "Internal"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isPublic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    text = JalaliCalendar.formatDateTime(n.dateCreated, zoneId, calendarType, language),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = n.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (isOnline && canWrite) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f))

                // Audience selector chips (Internal vs Customer-visible)
                val duration = if (reducedMotion) 0 else WooMotion.FAST_MS
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(false, true).forEach { publicOption ->
                        val isSelected = isCustomerNote == publicOption
                        val chipBg by animateColorAsState(
                            targetValue = if (isSelected) {
                                if (publicOption) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            } else Color.Transparent,
                            animationSpec = tween(duration),
                            label = "note_audience_bg",
                        )
                        val chipBorder by animateColorAsState(
                            targetValue = if (isSelected) {
                                if (publicOption) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            } else MaterialTheme.colorScheme.outlineVariant,
                            animationSpec = tween(duration),
                            label = "note_audience_border",
                        )
                        Surface(
                            onClick = { onCustomerNoteChange(publicOption) },
                            shape = RoundedCornerShape(WooRadius.pill),
                            color = chipBg,
                            border = BorderStroke(1.dp, chipBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { selected = isSelected }
                                .testTag(if (publicOption) "note_audience_customer" else "note_audience_private"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = if (publicOption) Icons.Outlined.Public else Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (publicOption && isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                                SingleLineLabel(
                                    text = if (publicOption) {
                                        if (isFa) "ارسال برای مشتری" else "Customer note"
                                    } else {
                                        if (isFa) "یادداشت داخلی" else "Internal note"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (publicOption && isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = onNoteTextChange,
                        placeholder = {
                            Text(
                                text = if (isCustomerNote) {
                                    if (isFa) "پیام قابل مشاهده برای مشتری..." else "Message visible to customer..."
                                } else {
                                    if (isFa) "یادداشت داخلی برای تیم..." else "Private internal note..."
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        shape = RoundedCornerShape(WooRadius.control),
                        minLines = 2,
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("order_note_input"),
                    )
                    IconButton(
                        onClick = onSendNote,
                        enabled = noteText.trim().isNotEmpty(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(WooRadius.control))
                            .background(
                                if (noteText.trim().isNotEmpty()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            )
                            .testTag("send_order_note_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = if (isFa) "ارسال یادداشت" else "Send note",
                            tint = if (noteText.trim().isNotEmpty()) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
