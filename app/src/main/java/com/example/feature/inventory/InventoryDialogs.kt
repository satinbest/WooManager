package com.example.feature.inventory

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlaylistAddCheck
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.designsystem.ResponsiveFormDialog
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.rememberWooAnalyticsPalette
import com.example.core.localization.PersianNumbers
import com.example.domain.model.BatchStockUpdateResult
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun ReviewPendingChangesDialog(
    rows: List<PendingReviewRow>,
    isFa: Boolean,
    canApply: Boolean,
    isApplying: Boolean,
    onRemoveItem: (String) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.PlaylistAddCheck,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
        },
        title = {
            Text(
                text = if (isFa) "بررسی تغییرات موجودی (${num(rows.size)})" else "Review Stock Changes (${rows.size})",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            if (rows.isEmpty()) {
                Text(
                    text = if (isFa) "تغییری برای بررسی وجود ندارد." else "No pending changes to review.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        val delta = row.savedQty?.let { row.pendingQty.toLong() - it.toLong() }
                        Surface(
                            shape = RoundedCornerShape(WooRadius.chip),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = row.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val qtyLine = if (row.savedQty != null) {
                                        val deltaText = when {
                                            delta != null && delta > 0L -> " (+${num(delta.toInt())})"
                                            delta != null && delta < 0L -> " (${num(delta.toInt())})"
                                            else -> ""
                                        }
                                        "${num(row.savedQty)} → ${num(row.pendingQty)}$deltaText"
                                    } else {
                                        if (isFa) "موجودی جدید: ${num(row.pendingQty)}" else "New qty: ${row.pendingQty}"
                                    }
                                    Text(
                                        text = qtyLine,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = when {
                                            delta != null && delta > 0L -> palette.positive
                                            delta != null && delta < 0L -> palette.negative
                                            else -> MaterialTheme.colorScheme.primary
                                        },
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveItem(row.key) },
                                    enabled = !isApplying,
                                    modifier = Modifier.testTag("inventory_review_remove_${row.key}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = if (isFa) "حذف از صف" else "Remove from batch",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = onApply,
                enabled = canApply && rows.isNotEmpty() && !isApplying,
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("inventory_review_apply_button"),
            ) {
                SingleLineLabel(if (isFa) "تأیید و ثبت گروهی" else "Confirm & Apply")
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(if (isFa) "بستن" else "Close")
            }
        },
    )
}

@Composable
internal fun DiscardPendingChangesDialog(
    pendingCount: Int,
    isFa: Boolean,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit,
) {
    val countText = PersianNumbers.formatDigits(pendingCount.toString(), isFa)
    ResponsiveFormDialog(
        onDismissRequest = onKeepEditing,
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
                text = if (isFa) "لغو تغییرات ثبت‌نشده" else "Discard Pending Changes",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = if (isFa) {
                    "$countText تغییر موجودی هنوز در سرور ثبت نشده‌اند. آیا می‌خواهید همه آن‌ها را کنار بگذارید؟"
                } else {
                    "$pendingCount stock edits have not been submitted yet. Discard all pending changes?"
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
                    .testTag("confirm_discard_inventory_button"),
            ) {
                SingleLineLabel(if (isFa) "کنار گذاشتن" else "Discard")
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onKeepEditing,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(if (isFa) "ادامه ویرایش" else "Keep editing")
            }
        },
    )
}

@Composable
internal fun BatchFailureReportDialog(
    report: BatchStockUpdateResult,
    isFa: Boolean,
    canRetry: Boolean,
    onRetryFailed: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = rememberWooAnalyticsPalette()
    fun num(n: Int) = PersianNumbers.formatDigits(n.toString(), isFa)

    val titleText = when {
        report.isPartialSuccess -> if (isFa) "ثبت ناقص تغییرات انبار" else "Partial Batch Update"
        report.isTotalFailure -> if (isFa) "خطا در ثبت گروهی موجودی" else "Batch Update Failed"
        else -> if (isFa) "گزارش خطای ثبت گروهی" else "Batch Update Report"
    }

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = if (report.isTotalFailure) palette.negative else palette.warning,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = titleText,
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = palette.positive.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(WooRadius.pill),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = palette.positive, modifier = Modifier.size(14.dp))
                            SingleLineLabel(
                                text = if (isFa) "موفق: ${num(report.succeededCount)}" else "Succeeded: ${report.succeededCount}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = palette.positive,
                            )
                        }
                    }
                    Surface(
                        color = palette.negative.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(WooRadius.pill),
                    ) {
                        SingleLineLabel(
                            text = if (isFa) "ناموفق: ${num(report.failedCount)}" else "Failed: ${report.failedCount}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = palette.negative,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                if (report.isPartialSuccess) {
                    Text(
                        text = if (isFa) {
                            "تغییرات موفق پاک‌سازی شدند؛ فقط موارد ناموفق برای تلاش مجدد در صف باقی مانده‌اند."
                        } else {
                            "Confirmed updates were cleared. Only failed items remain queued for retry."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (report.chunksAttempted > 1) {
                    Text(
                        text = if (isFa) {
                            "تعداد بسته‌های ارسالی: ${num(report.chunksAttempted)} (ناموفق: ${num(report.chunksFailed)})"
                        } else {
                            "Batches attempted: ${report.chunksAttempted} (failed: ${report.chunksFailed})"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                report.failures.forEach { failure ->
                    val idLabel = if (failure.variationId != null) {
                        "#${failure.productId} / #${failure.variationId}"
                    } else {
                        "#${failure.productId}"
                    }
                    Surface(
                        shape = RoundedCornerShape(WooRadius.chip),
                        color = palette.negative.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, palette.negative.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = failure.label.ifBlank { idLabel },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (failure.label.isNotBlank()) "$idLabel • ${failure.reason}" else failure.reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.negative,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { btnModifier ->
            Button(
                onClick = onRetryFailed,
                enabled = canRetry,
                modifier = btnModifier
                    .heightIn(min = 48.dp)
                    .testTag("inventory_retry_failed_button"),
            ) {
                SingleLineLabel(if (isFa) "تلاش مجدد ناموفق‌ها" else "Retry Failed")
            }
        },
        dismissButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(if (isFa) "بستن" else "Close")
            }
        },
    )
}

/**
 * Refined CameraX + ZXing barcode scanner dialog with thread-safe single-detection guard,
 * safe imageProxy closing, lifecycle unbinding on dispose, and clear camera error fallback.
 */
@Composable
internal fun BarcodeScannerDialog(
    isFa: Boolean,
    onDismiss: () -> Unit,
    onCodeDetected: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val detected = remember { AtomicBoolean(false) }
    val disposed = remember { AtomicBoolean(false) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            disposed.set(true)
            runCatching { cameraProviderRef?.unbindAll() }
            cameraProviderRef = null
            executor.shutdownNow()
        }
    }

    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.QrCodeScanner,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
        },
        title = {
            Text(
                if (isFa) "اسکن بارکد محصول (SKU)" else "Scan Product Barcode",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(WooRadius.card))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .testTag("barcode_scanner_preview"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (cameraError != null) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(30.dp),
                            )
                            Text(
                                text = cameraError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = {
                                    detected.set(false)
                                    cameraError = null
                                    retryKey++
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                SingleLineLabel(if (isFa) "تلاش مجدد" else "Retry")
                            }
                        }
                    } else {
                        androidx.compose.runtime.key(retryKey) {
                            AndroidView(
                                factory = { ctx ->
                                    val previewView = PreviewView(ctx)
                                    val providerFuture = runCatching { ProcessCameraProvider.getInstance(ctx) }
                                        .getOrElse { err ->
                                            cameraError = err.localizedMessage
                                                ?: if (isFa) "دوربین در دسترس نیست." else "Camera unavailable."
                                            return@AndroidView previewView
                                        }
                                    providerFuture.addListener({
                                        if (disposed.get()) return@addListener
                                        runCatching {
                                            val provider = providerFuture.get()
                                            cameraProviderRef = provider
                                            val preview = Preview.Builder().build().also {
                                                it.setSurfaceProvider(previewView.surfaceProvider)
                                            }
                                            val reader = MultiFormatReader()
                                            val analysis = ImageAnalysis.Builder()
                                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                .build()
                                                .also { imgAnalysis ->
                                                    imgAnalysis.setAnalyzer(executor) { imageProxy: ImageProxy ->
                                                        try {
                                                            if (!disposed.get() && !detected.get()) {
                                                                val result = decodeBarcode(reader, imageProxy)
                                                                if (!result.isNullOrBlank() && detected.compareAndSet(false, true)) {
                                                                    ContextCompat.getMainExecutor(context).execute {
                                                                        if (!disposed.get()) onCodeDetected(result)
                                                                    }
                                                                }
                                                            }
                                                        } finally {
                                                            imageProxy.close()
                                                        }
                                                    }
                                                }
                                            provider.unbindAll()
                                            provider.bindToLifecycle(
                                                lifecycleOwner,
                                                CameraSelector.DEFAULT_BACK_CAMERA,
                                                preview,
                                                analysis,
                                            )
                                        }.onFailure { err ->
                                            cameraError = err.localizedMessage
                                                ?: if (isFa) "خطا در راه‌اندازی دوربین." else "Failed to start camera."
                                        }
                                    }, ContextCompat.getMainExecutor(ctx))
                                    previewView
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        // Crisp static reticle frame (no distracting continuous motion).
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .height(110.dp)
                                .border(
                                    width = 2.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(WooRadius.control),
                                ),
                        )
                    }
                }
                Text(
                    text = if (isFa) {
                        "بارکد محصول را درون کادر قرار دهید تا به‌صورت خودکار در جستجوی SKU وارد شود."
                    } else {
                        "Align the product barcode inside the frame to search by SKU automatically."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { btnModifier ->
            TextButton(
                onClick = onDismiss,
                modifier = btnModifier.heightIn(min = 48.dp),
            ) {
                SingleLineLabel(if (isFa) "بستن" else "Close")
            }
        },
    )
}

private fun decodeBarcode(reader: MultiFormatReader, imageProxy: ImageProxy): String? {
    val buffer = imageProxy.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val source = PlanarYUVLuminanceSource(
        bytes,
        imageProxy.width,
        imageProxy.height,
        0,
        0,
        imageProxy.width,
        imageProxy.height,
        false,
    )
    return runCatching {
        reader.decode(BinaryBitmap(HybridBinarizer(source))).text
    }.getOrNull().also { reader.reset() }
}
