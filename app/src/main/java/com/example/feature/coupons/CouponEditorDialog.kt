package com.example.feature.coupons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AdaptiveChipFlowRow
import com.example.core.designsystem.ResponsiveFormDialog
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.shouldStackPair
import com.example.domain.model.Coupon

@Composable
internal fun CouponEditorDialog(
    storeId: String,
    coupon: Coupon?,
    currencyCode: String,
    isFa: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Map<String, Any?>) -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    var form by remember(storeId, coupon?.id) {
        mutableStateOf(CouponFormState.fromCoupon(coupon))
    }
    var errors by remember(storeId, coupon?.id) {
        mutableStateOf(CouponValidationErrors())
    }
    var hasSubmitted by remember(storeId, coupon?.id) {
        mutableStateOf(false)
    }

    fun updateForm(next: CouponFormState) {
        form = next
        if (hasSubmitted) {
            errors = CouponsStateMath.validateForm(next)
        }
    }

    val fontScale = LocalDensity.current.fontScale
    val currencyNote = if (isFa) "واحد خام فروشگاه: $currencyCode (بدون تبدیل)" else "Raw store unit: $currencyCode"

    ResponsiveFormDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = if (coupon == null) {
                    if (isFa) "کد تخفیف جدید" else "New Coupon"
                } else {
                    if (isFa) "ویرایش کد تخفیف" else "Edit Coupon"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            // Section 1: Discount basics
            SectionTitle(if (isFa) "اطلاعات تخفیف" else "Discount details")
            OutlinedTextField(
                value = form.code,
                onValueChange = { updateForm(form.copy(code = it)) },
                label = { Text(if (isFa) "کد تخفیف *" else "Coupon code *") },
                isError = errors.codeErrorEn != null,
                supportingText = fieldError(isFa, errors.codeErrorFa, errors.codeErrorEn),
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().testTag("coupon_editor_code_input"),
            )
            AdaptiveChipFlowRow(horizontalSpacing = 6.dp, verticalSpacing = 4.dp) {
                listOf(
                    "percent" to (if (isFa) "درصدی" else "Percent"),
                    "fixed_cart" to (if (isFa) "ثابت سبد" else "Fixed cart"),
                    "fixed_product" to (if (isFa) "ثابت محصول" else "Fixed product"),
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = form.discountType == key,
                        onClick = { if (!isSaving) updateForm(form.copy(discountType = key)) },
                        enabled = !isSaving,
                        label = { SingleLineLabel(label) },
                        modifier = Modifier.testTag("coupon_type_chip_$key"),
                    )
                }
            }
            OutlinedTextField(
                value = form.amount,
                onValueChange = { updateForm(form.copy(amount = it)) },
                label = {
                    Text(
                        if (form.discountType == "percent") {
                            if (isFa) "درصد تخفیف (۰ تا ۱۰۰) *" else "Percentage (0–100) *"
                        } else {
                            if (isFa) "مقدار تخفیف ($currencyCode) *" else "Discount amount ($currencyCode) *"
                        },
                    )
                },
                isError = errors.amountErrorEn != null,
                supportingText = fieldError(
                    isFa,
                    errors.amountErrorFa,
                    errors.amountErrorEn,
                    fallback = if (form.discountType != "percent") currencyNote else null,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().testTag("coupon_editor_amount_input"),
            )
            OutlinedTextField(
                value = form.description,
                onValueChange = { updateForm(form.copy(description = it)) },
                label = { Text(if (isFa) "توضیحات" else "Description") },
                enabled = !isSaving,
                minLines = 1,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("coupon_editor_desc_input"),
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                modifier = Modifier.padding(vertical = 2.dp),
            )

            // Section 2: Schedule & usage limits
            SectionTitle(if (isFa) "اعتبار و محدودیت استفاده" else "Schedule & usage limits")
            OutlinedTextField(
                value = form.dateExpires,
                onValueChange = { updateForm(form.copy(dateExpires = it)) },
                label = { Text(if (isFa) "تاریخ انقضا (YYYY-MM-DD)" else "Expiry date (YYYY-MM-DD)") },
                isError = errors.expiryErrorEn != null,
                supportingText = fieldError(
                    isFa,
                    errors.expiryErrorFa,
                    errors.expiryErrorEn,
                    fallback = if (isFa) "میلادی مطابق API ووکامرس؛ برای حذف، خالی بگذارید." else "ISO Gregorian date; leave blank to clear.",
                ),
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().testTag("coupon_editor_expiry_input"),
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val usageField: @Composable (Modifier) -> Unit = { m ->
                    OutlinedTextField(
                        value = form.usageLimit,
                        onValueChange = { updateForm(form.copy(usageLimit = it)) },
                        label = { Text(if (isFa) "محدودیت کل" else "Usage limit") },
                        isError = errors.usageLimitErrorEn != null,
                        supportingText = fieldError(isFa, errors.usageLimitErrorFa, errors.usageLimitErrorEn),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = m.testTag("coupon_editor_usage_limit_input"),
                    )
                }
                val perUserField: @Composable (Modifier) -> Unit = { m ->
                    OutlinedTextField(
                        value = form.usageLimitPerUser,
                        onValueChange = { updateForm(form.copy(usageLimitPerUser = it)) },
                        label = { Text(if (isFa) "هر مشتری" else "Per customer") },
                        isError = errors.perUserLimitErrorEn != null,
                        supportingText = fieldError(isFa, errors.perUserLimitErrorFa, errors.perUserLimitErrorEn),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = m.testTag("coupon_editor_per_user_input"),
                    )
                }
                if (shouldStackPair(maxWidth, fontScale, 320f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        usageField(Modifier.fillMaxWidth())
                        perUserField(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        usageField(Modifier.weight(1f))
                        perUserField(Modifier.weight(1f))
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                modifier = Modifier.padding(vertical = 2.dp),
            )

            // Section 3: Purchase rules
            SectionTitle(if (isFa) "شرایط مبلغ خرید" else "Purchase rules")
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val minField: @Composable (Modifier) -> Unit = { m ->
                    OutlinedTextField(
                        value = form.minimumAmount,
                        onValueChange = { updateForm(form.copy(minimumAmount = it)) },
                        label = { Text(if (isFa) "حداقل خرید" else "Min spend") },
                        isError = errors.minAmountErrorEn != null,
                        supportingText = fieldError(isFa, errors.minAmountErrorFa, errors.minAmountErrorEn),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = m.testTag("coupon_editor_min_input"),
                    )
                }
                val maxField: @Composable (Modifier) -> Unit = { m ->
                    OutlinedTextField(
                        value = form.maximumAmount,
                        onValueChange = { updateForm(form.copy(maximumAmount = it)) },
                        label = { Text(if (isFa) "حداکثر خرید" else "Max spend") },
                        isError = errors.maxAmountErrorEn != null,
                        supportingText = fieldError(isFa, errors.maxAmountErrorFa, errors.maxAmountErrorEn),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = m.testTag("coupon_editor_max_input"),
                    )
                }
                if (shouldStackPair(maxWidth, fontScale, 320f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        minField(Modifier.fillMaxWidth())
                        maxField(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        minField(Modifier.weight(1f))
                        maxField(Modifier.weight(1f))
                    }
                }
            }

            AnimatedVisibility(
                visible = hasSubmitted && errors.hasErrors,
                enter = fadeIn(tween(if (reducedMotion) 0 else WooMotion.FAST_MS)),
                exit = fadeOut(tween(if (reducedMotion) 0 else 110)),
            ) {
                Text(
                    text = if (isFa) "لطفاً خطاهای مشخص‌شده را اصلاح کنید." else "Please correct the highlighted fields.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("coupon_editor_error_summary"),
                )
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = {
                    hasSubmitted = true
                    val nextErrors = CouponsStateMath.validateForm(form)
                    errors = nextErrors
                    if (nextErrors.hasErrors) return@Button
                    val payload = CouponsStateMath.buildCouponPayload(form, coupon)
                    onSave(payload)
                },
                enabled = !isSaving,
                modifier = btnModifier.testTag("coupon_editor_save_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                SingleLineLabel(if (isFa) "ذخیره" else "Save")
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = btnModifier,
            ) {
                SingleLineLabel(if (isFa) "انصراف" else "Cancel")
            }
        },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
}

private fun fieldError(
    isFa: Boolean,
    errorFa: String?,
    errorEn: String?,
    fallback: String? = null,
): (@Composable () -> Unit)? {
    val msg = (if (isFa) errorFa else errorEn) ?: fallback ?: return null
    return { Text(msg) }
}
