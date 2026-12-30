package com.example.feature.products

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ResponsiveFormDialog
import com.example.core.designsystem.SingleLineLabel
import com.example.core.localization.AppStrings
import com.example.domain.model.ProductImage
import com.example.domain.model.ProductVariation

@Composable
internal fun AddImageUrlDialog(
    existingImages: List<ProductImage>,
    isFa: Boolean,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onAddImage: (ProductImage) -> Unit,
) {
    var inputUrl by remember { mutableStateOf("") }
    var inputId by remember { mutableStateOf("") }

    val parsedId = inputId.trim().toLongOrNull() ?: 0L
    val trimmedUrl = inputUrl.trim()
    val urlInvalid = trimmedUrl.isNotEmpty() &&
        !trimmedUrl.lowercase().startsWith("https://") &&
        !trimmedUrl.lowercase().startsWith("http://")
    val idInvalid = inputId.isNotBlank() && parsedId <= 0L
    val isDuplicate = existingImages.any { img ->
        (parsedId > 0L && img.id == parsedId) ||
            (trimmedUrl.isNotEmpty() && img.src.equals(trimmedUrl, ignoreCase = true))
    }
    val canAdd = (parsedId > 0L || trimmedUrl.isNotEmpty()) && !urlInvalid && !idInvalid

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.AddPhotoAlternate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
        },
        title = {
            Text(
                text = if (isFa) "افزودن تصویر" else "Add Image",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            OutlinedTextField(
                value = inputUrl,
                onValueChange = { inputUrl = it },
                label = { Text("Image URL (https://...)") },
                isError = urlInvalid,
                supportingText = if (urlInvalid) {
                    { Text(if (isFa) "لینک باید با http:// یا https:// شروع شود." else "URL must start with http:// or https://.") }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_image_url_input"),
            )
            OutlinedTextField(
                value = inputId,
                onValueChange = { inputId = it },
                label = { Text(if (isFa) "یا شناسه رسانه وردپرس (Media ID)" else "Or WP Media ID") },
                isError = idInvalid,
                supportingText = if (idInvalid) {
                    { Text(if (isFa) "شناسه رسانه باید عدد مثبت باشد." else "Media ID must be a positive number.") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_image_id_input"),
            )
            if (isDuplicate) {
                Text(
                    text = if (isFa) "این تصویر قبلاً به گالری اضافه شده است." else "This image is already in the gallery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = {
                    if (canAdd) {
                        onAddImage(ProductImage(id = parsedId, src = trimmedUrl))
                    }
                },
                enabled = canAdd,
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_add_image_button"),
            ) { SingleLineLabel(strings.save) }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(strings.cancel)
            }
        },
    )
}

@Composable
internal fun AddVariationDialog(
    currency: String,
    isFa: Boolean,
    isSaving: Boolean,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirm: (sku: String, regularPrice: String, stockQty: Int?) -> Unit,
    confirmEnabled: Boolean = true,
) {
    var varSku by remember { mutableStateOf("") }
    var varPrice by remember { mutableStateOf("") }
    var varQty by remember { mutableStateOf("") }

    val parsedPrice = if (varPrice.isNotBlank()) parseRawDecimalOrNull(varPrice) else null
    val priceInvalid = varPrice.isNotBlank() && (parsedPrice == null || parsedPrice < java.math.BigDecimal.ZERO)
    val parsedQty = if (varQty.isNotBlank()) varQty.trim().toIntOrNull() else null
    val qtyInvalid = varQty.isNotBlank() && (parsedQty == null || parsedQty < 0)
    val canSave = confirmEnabled && !isSaving && !priceInvalid && !qtyInvalid

    ResponsiveFormDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
        },
        title = {
            Text(
                text = if (isFa) "افزودن متغیر جدید" else "New Variation",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            OutlinedTextField(
                value = varSku,
                onValueChange = { varSku = it },
                enabled = !isSaving,
                label = { Text("SKU") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("variation_sku_input"),
            )
            OutlinedTextField(
                value = varPrice,
                onValueChange = { varPrice = it },
                enabled = !isSaving,
                isError = priceInvalid,
                label = {
                    Text(if (isFa) "قیمت عادی ($currency)" else "Regular Price ($currency)")
                },
                supportingText = if (priceInvalid) {
                    { Text(if (isFa) "قیمت نامعتبر است." else "Invalid price.") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("variation_price_input"),
            )
            OutlinedTextField(
                value = varQty,
                onValueChange = { varQty = it },
                enabled = !isSaving,
                isError = qtyInvalid,
                label = { Text(if (isFa) "موجودی (اختیاری)" else "Stock Qty (optional)") },
                supportingText = if (qtyInvalid) {
                    { Text(if (isFa) "عدد صحیح غیرمنفی وارد کنید." else "Enter a non-negative whole number.") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("variation_qty_input"),
            )
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = {
                    if (canSave) {
                        onConfirm(varSku.trim(), varPrice.trim(), parsedQty)
                    }
                },
                enabled = canSave,
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_add_variation_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    SingleLineLabel(strings.save)
                }
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(strings.cancel)
            }
        },
    )
}

@Composable
internal fun DeleteVariationConfirmDialog(
    variation: ProductVariation,
    isFa: Boolean,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
) {
    val label = variation.attributesSummary.ifBlank { "#${variation.id}" }
    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(26.dp),
            )
        },
        title = {
            Text(
                text = if (isFa) "حذف متغیر محصول" else "Delete Variation",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = if (isFa) {
                    "آیا از حذف متغیر «$label»${if (variation.sku.isNotBlank()) " (SKU: ${variation.sku})" else ""} مطمئن هستید؟ این عملیات قابل بازگشت نیست."
                } else {
                    "Delete variation \"$label\"${if (variation.sku.isNotBlank()) " (SKU: ${variation.sku})" else ""}? This action cannot be undone."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = { if (confirmEnabled) onConfirm() },
                enabled = confirmEnabled,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_delete_variation_button"),
            ) { SingleLineLabel(strings.delete) }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) { SingleLineLabel(strings.cancel) }
        },
    )
}

@Composable
internal fun DiscardProductChangesDialog(
    isFa: Boolean,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit,
) {
    ResponsiveFormDialog(
        onDismissRequest = onKeepEditing,
        icon = {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(26.dp),
            )
        },
        title = {
            Text(
                text = if (isFa) "تغییرات ذخیره نشده است" else "Unsaved changes",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = if (isFa) {
                    "تغییرات اعمال‌شده روی این محصول هنوز ذخیره نشده‌اند. آیا مطمئنید که می‌خواهید خارج شوید؟"
                } else {
                    "You have unsaved edits on this product. Discard them and leave?"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = onDiscard,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_discard_changes_button"),
            ) { SingleLineLabel(if (isFa) "خروج بدون ذخیره" else "Discard") }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onKeepEditing,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) { SingleLineLabel(if (isFa) "ادامه ویرایش" else "Keep editing") }
        },
    )
}
