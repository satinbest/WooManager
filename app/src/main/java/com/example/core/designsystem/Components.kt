package com.example.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.core.localization.LocalAppStrings
import com.example.ui.theme.StatusCancelled
import com.example.ui.theme.StatusCompleted
import com.example.ui.theme.StatusFailed
import com.example.ui.theme.StatusOnHold
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusProcessing
import com.example.ui.theme.StatusRefunded

@Composable
fun StoreFaviconAvatar(
    faviconUrl: String,
    contentDescription: String,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (faviconUrl.isNotBlank()) {
            SubcomposeAsyncImage(
                model = faviconUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(7.dp)),
                loading = {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(size * 0.55f),
                        )
                    }
                },
                error = {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(size * 0.55f),
                        )
                    }
                },
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Storefront,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(size * 0.55f),
                )
            }
        }
    }
}

@Composable
fun WooCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            colors = colors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) { content() }
    } else {
        Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            colors = colors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) { content() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    deltaLabel: String? = null,
    deltaPositive: Boolean? = null,
) {
    WooCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank() || !deltaLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!deltaLabel.isNullOrBlank()) {
                        val badgeColor = when (deltaPositive) {
                            true -> StatusCompleted
                            false -> StatusRefunded
                            null -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            color = badgeColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            SingleLineLabel(
                                text = deltaLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (actionText != null && onActionClick != null) {
            Spacer(modifier = Modifier.width(6.dp))
            TextButton(onClick = onActionClick) {
                SingleLineLabel(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
fun OrderStatusBadge(
    status: String,
    isFa: Boolean,
    modifier: Modifier = Modifier,
    customLabel: String? = null,
) {
    val (label, color) = orderStatusStyle(status, isFa, customLabel)
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            SingleLineLabel(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private val customStatusPalette = listOf(
    Color(0xFF7C3AED), // Violet
    Color(0xFF0D9488), // Teal
    Color(0xFF2563EB), // Royal Blue
    Color(0xFFDB2777), // Magenta
    Color(0xFFEA580C), // Deep Orange
    Color(0xFF0891B2), // Cyan
    Color(0xFF4F46E5), // Indigo
    Color(0xFF65A30D), // Lime Green
)

fun orderStatusStyle(
    status: String,
    isFa: Boolean,
    customLabel: String? = null,
): Pair<String, Color> {
    val normalized = status.trim().lowercase().removePrefix("wc-")
    return when (normalized) {
        "pending" -> (if (isFa) "در انتظار پرداخت" else "Pending") to StatusPending
        "processing" -> (if (isFa) "در حال انجام" else "Processing") to StatusProcessing
        "on-hold" -> (if (isFa) "در انتظار بررسی" else "On Hold") to StatusOnHold
        "completed" -> (if (isFa) "تکمیل‌شده" else "Completed") to StatusCompleted
        "cancelled" -> (if (isFa) "لغوشده" else "Cancelled") to StatusCancelled
        "refunded" -> (if (isFa) "مستردشده" else "Refunded") to StatusRefunded
        "failed" -> (if (isFa) "ناموفق" else "Failed") to StatusFailed
        "trash" -> (if (isFa) "زباله‌دان" else "Trash") to StatusCancelled
        else -> {
            val label = customLabel?.takeIf { it.isNotBlank() }
                ?: com.example.domain.model.OrderStatusHelper.humanizeSlug(normalized)
            val colorIndex = (normalized.hashCode() and 0x7FFFFFFF) % customStatusPalette.size
            label to customStatusPalette[colorIndex]
        }
    }
}

@Composable
fun StockStatusBadge(
    stockStatus: String,
    isFa: Boolean,
    quantity: Int? = null,
) {
    val (label, color) = when (stockStatus.lowercase()) {
        "instock" -> {
            val base = if (isFa) "موجود" else "In Stock"
            (if (quantity != null) "$base ($quantity)" else base) to StatusCompleted
        }
        "onbackorder" -> (if (isFa) "پیش‌فروش" else "Backorder") to StatusPending
        else -> (if (isFa) "ناموجود" else "Out of Stock") to StatusRefunded
    }
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
    ) {
        SingleLineLabel(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun OfflineBanner(
    lastSyncLabel: String?,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val fontScale = LocalDensity.current.fontScale
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(12.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackAction = onRetry != null && shouldStackRow(maxWidth, fontScale, 320f)
            if (stackAction) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.offlineBanner,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            if (!lastSyncLabel.isNullOrBlank()) {
                                Text(
                                    text = "${strings.lastSyncPrefix} $lastSyncLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onRetry!!,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        SingleLineLabel(strings.retry, style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.offlineBanner,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        if (!lastSyncLabel.isNullOrBlank()) {
                            Text(
                                text = "${strings.lastSyncPrefix} $lastSyncLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                    if (onRetry != null) {
                        TextButton(onClick = onRetry) {
                            Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            SingleLineLabel(strings.retry, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    heightDp: Int = 84,
) {
    val reducedMotion = rememberReducedMotion()
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    if (reducedMotion) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .clip(RoundedCornerShape(WooRadius.card))
                .background(baseColor.copy(alpha = 0.65f)),
        )
        return
    }
    val transition = rememberInfiniteTransition(label = "skeleton_shimmer")
    val shift by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeleton_shift",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(WooRadius.card))
            .background(
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        (shift - 0.35f).coerceIn(0f, 1f) to baseColor.copy(alpha = 0.42f),
                        shift.coerceIn(0f, 1f) to baseColor.copy(alpha = 0.90f),
                        (shift + 0.35f).coerceIn(0f, 1f) to baseColor.copy(alpha = 0.42f),
                    ),
                ),
            ),
    )
}

@Composable
fun EmptyStateView(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    showIllustration: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (showIllustration) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_orders_1797671752460),
                contentDescription = title,
                modifier = Modifier
                    .height(150.dp)
                    .fillMaxWidth(0.75f)
                    .clip(MaterialTheme.shapes.large),
                contentScale = ContentScale.Fit,
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.testTag("empty_state_action_button"),
            ) {
                SingleLineLabel(actionLabel)
            }
        }
    }
}

@Composable
fun ErrorStateView(
    title: String,
    message: String,
    hint: String? = null,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!hint.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (onRetry != null) {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.testTag("error_retry_button"),
            ) {
                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                SingleLineLabel(strings.retry)
            }
        }
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    ResponsiveFormDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { mod ->
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = mod.testTag("confirm_dialog_button"),
            ) { SingleLineLabel(confirmText) }
        },
        dismissButton = { mod ->
            TextButton(onClick = onDismiss, modifier = mod) { SingleLineLabel(strings.cancel) }
        },
    )
}

data class ChartPoint(val label: String, val value: Float)

@Composable
fun WooAreaLineChart(
    points: List<ChartPoint>,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    valueFormatter: ((Float) -> String)? = null,
    interactive: Boolean = true,
) {
    if (points.isEmpty()) return
    val reducedMotion = rememberReducedMotion()
    val maxValue = (points.mapNotNull { it.value.takeIf(Float::isFinite) }.maxOrNull() ?: 1f).coerceAtLeast(1f)
    val peakIndex = remember(points) { DashboardVisualMath.computePeakIndex(points.map { if (it.value.isFinite()) it.value else 0f }) }
    val progress = remember(points) { Animatable(if (reducedMotion) 1f else 0f) }
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    LaunchedEffect(points, reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 900, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
            )
        }
    }
    val anim = progress.value
    val activeIdx = selectedIndex?.coerceIn(0, points.lastIndex)
    val surfaceBg = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth()) {
        if (interactive && valueFormatter != null) {
            AnimatedContent(
                targetState = activeIdx,
                transitionSpec = {
                    if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    else fadeIn(tween(WooMotion.FAST_MS)) togetherWith fadeOut(tween(110))
                },
                label = "chart_tooltip",
            ) { idx ->
                val displayIdx = idx ?: peakIndex
                val point = displayIdx?.let { points.getOrNull(it) }
                if (point != null) {
                    Surface(
                        color = lineColor.copy(alpha = if (idx != null) 0.14f else 0.08f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .padding(bottom = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(lineColor),
                            )
                            Text(
                                text = point.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = valueFormatter(point.value),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
        val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }
        val gestureModifier = if (interactive && points.size > 1) {
            Modifier
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val next = DashboardVisualMath.computeNearestChartIndex(
                            offset.x, size.width.toFloat(), points.size,
                        )
                        selectedIndex = if (selectedIndex == next) null else next
                    }
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            selectedIndex = DashboardVisualMath.computeNearestChartIndex(
                                offset.x, size.width.toFloat(), points.size,
                            )
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            selectedIndex = DashboardVisualMath.computeNearestChartIndex(
                                change.position.x, size.width.toFloat(), points.size,
                            )
                        },
                    )
                }
        } else {
            Modifier
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
                .padding(horizontal = 4.dp, vertical = 8.dp)
                .then(gestureModifier),
        ) {
            val w = size.width
            val h = size.height
            val gridColor = lineColor.copy(alpha = 0.085f)
            for (i in 0..3) {
                val y = h * i / 3f
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (i == 3) null else dashEffect,
                )
            }
            val stepX = if (points.size > 1) w / (points.size - 1) else w / 2f
            val coords = points.mapIndexed { index, pt ->
                val x = if (points.size > 1) index * stepX else w / 2f
                val safeVal = if (pt.value.isFinite()) pt.value.coerceAtLeast(0f) else 0f
                val norm = (safeVal / maxValue).coerceIn(0f, 1f)
                val targetY = h - (norm * h * 0.86f) - h * 0.06f
                val y = h - (h - targetY) * anim
                Offset(x, y)
            }
            if (coords.size >= 2) {
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val cx = (prev.x + curr.x) / 2f
                        cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, h)
                    lineTo(coords.first().x, h)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.18f * anim), Color.Transparent),
                        startY = 0f,
                        endY = h,
                    ),
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            // Active vertical guide line when scrubbed
            if (activeIdx != null && activeIdx in coords.indices) {
                val activeCoord = coords[activeIdx]
                drawLine(
                    color = lineColor.copy(alpha = 0.55f),
                    start = Offset(activeCoord.x, 0f),
                    end = Offset(activeCoord.x, h),
                    strokeWidth = 1.4.dp.toPx(),
                    pathEffect = dashEffect,
                )
            }
            coords.forEachIndexed { idx, offset ->
                val isHighlighted = idx == activeIdx || (activeIdx == null && idx == peakIndex)
                if (isHighlighted) {
                    drawCircle(color = lineColor.copy(alpha = 0.24f * anim), radius = 10.dp.toPx() * anim, center = offset)
                    drawCircle(color = lineColor, radius = 5.dp.toPx() * anim, center = offset)
                    drawCircle(color = surfaceBg, radius = 2.3.dp.toPx() * anim, center = offset)
                } else {
                    drawCircle(color = lineColor, radius = 3.2.dp.toPx() * anim, center = offset)
                    drawCircle(color = surfaceBg, radius = 1.5.dp.toPx() * anim, center = offset)
                }
            }
        }
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val maxLabels = when {
                effectiveWidthDp(maxWidth, fontScale) < 230f -> 3
                effectiveWidthDp(maxWidth, fontScale) < 300f -> 4
                else -> 5
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val stride = (points.size / maxLabels).coerceAtLeast(1)
                points.forEachIndexed { idx, pt ->
                    if (idx % stride == 0 || idx == points.lastIndex) {
                        SingleLineLabel(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (idx == activeIdx) FontWeight.Bold else FontWeight.Medium,
                            color = if (idx == activeIdx) lineColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WooBarChart(
    points: List<ChartPoint>,
    barColor: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val maxValue = (points.maxOfOrNull { it.value } ?: 1f).coerceAtLeast(1f)
    val progress = remember(points) { Animatable(0f) }
    LaunchedEffect(points) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 860, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
        )
    }
    val anim = progress.value

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(vertical = 8.dp),
        ) {
            val count = points.size
            val slotW = size.width / count
            val barW = (slotW * 0.56f).coerceAtLeast(8.dp.toPx()).coerceAtMost(32.dp.toPx())
            points.forEachIndexed { index, pt ->
                val targetH = ((pt.value / maxValue) * size.height * 0.92f).coerceAtLeast(4.dp.toPx())
                val barH = targetH * anim
                val left = index * slotW + (slotW - barW) / 2f
                val top = size.height - barH
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
            }
        }
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val maxLabels = when {
                effectiveWidthDp(maxWidth, fontScale) < 230f -> 3
                effectiveWidthDp(maxWidth, fontScale) < 300f -> 4
                else -> 6
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                val stride = (points.size / maxLabels).coerceAtLeast(1)
                points.forEachIndexed { i, pt ->
                    if (i % stride == 0 || i == points.lastIndex) {
                        SingleLineLabel(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

data class DonutSegment(val label: String, val value: Float, val color: Color)

@Composable
fun WooDonutChart(
    segments: List<DonutSegment>,
    modifier: Modifier = Modifier,
    centerSubtitle: String? = null,
    numberFormatter: (Int) -> String = { it.toString() },
    interactive: Boolean = true,
) {
    val activeSegments = remember(segments) { segments.filter { it.value.isFinite() && it.value > 0f } }
    val total = remember(activeSegments) {
        activeSegments.sumOf { it.value.toDouble() }.toFloat().takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
    }
    val reducedMotion = rememberReducedMotion()
    val progress = remember(activeSegments) { Animatable(if (reducedMotion) 1f else 0f) }
    var selectedIdx by remember(activeSegments) { mutableStateOf<Int?>(null) }

    LaunchedEffect(activeSegments, reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 880, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
            )
        }
    }
    val anim = progress.value
    val selectedSeg = selectedIdx?.let { activeSegments.getOrNull(it) }

    val fontScale = LocalDensity.current.fontScale
    val legend: @Composable (Modifier) -> Unit = { legendMod ->
        Column(
            modifier = legendMod,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            activeSegments.forEachIndexed { idx, seg ->
                val pct = DashboardVisualMath.formatPercent(seg.value, total)
                val isSelected = selectedIdx == idx
                val rowBg = if (isSelected) seg.color.copy(alpha = 0.14f) else Color.Transparent
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (interactive) 48.dp else 0.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBg)
                        .then(
                            if (interactive) {
                                Modifier.clickable {
                                    selectedIdx = if (selectedIdx == idx) null else idx
                                }
                            } else Modifier
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 11.dp else 9.dp)
                                .clip(CircleShape)
                                .background(seg.color),
                        )
                        Text(
                            text = seg.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${numberFormatter(seg.value.toInt())} (${numberFormatter(pct)}%)",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) seg.color else MaterialTheme.colorScheme.onSurfaceVariant,
                        softWrap = false,
                    )
                }
            }
        }
    }
    val chart: @Composable () -> Unit = {
        Box(
            modifier = Modifier.size(134.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .size(134.dp)
                    .then(
                        if (interactive && activeSegments.isNotEmpty()) {
                            Modifier.pointerInput(activeSegments) {
                                detectTapGestures { offset ->
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val dx = offset.x - cx
                                    val dy = offset.y - cy
                                    val angleDeg = (Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat() + 450f) % 360f
                                    var cursor = 0f
                                    var hit: Int? = null
                                    activeSegments.forEachIndexed { idx, seg ->
                                        val sweep = (seg.value / total) * 360f
                                        if (angleDeg in cursor..(cursor + sweep)) {
                                            hit = idx
                                        }
                                        cursor += sweep
                                    }
                                    selectedIdx = if (selectedIdx == hit) null else hit
                                }
                            }
                        } else Modifier
                    ),
            ) {
                val baseStroke = 15.dp.toPx()
                var startAngle = -90f
                activeSegments.forEachIndexed { idx, seg ->
                    val isSelected = selectedIdx == idx
                    val dimmed = selectedIdx != null && !isSelected
                    val stroke = if (isSelected) baseStroke + 4.dp.toPx() else baseStroke
                    val inset = (baseStroke + 4.dp.toPx()) / 2f
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val fullSweep = (seg.value / total) * 360f
                    val animatedSweep = (fullSweep - 2.6f).coerceAtLeast(1f) * anim
                    drawArc(
                        color = if (dimmed) seg.color.copy(alpha = 0.24f) else seg.color,
                        startAngle = startAngle,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Butt),
                    )
                    startAngle += fullSweep
                }
            }
            AnimatedContent(
                targetState = selectedSeg,
                transitionSpec = {
                    if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    else fadeIn(tween(WooMotion.FAST_MS)) togetherWith fadeOut(tween(110))
                },
                label = "donut_center",
            ) { active ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp),
                ) {
                    val displayCount = active?.value?.toInt() ?: activeSegments.sumOf { it.value.toInt() }
                    Text(
                        text = numberFormatter(displayCount),
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = active?.color ?: MaterialTheme.colorScheme.onSurface,
                    )
                    val sub = active?.label ?: centerSubtitle
                    if (!sub.isNullOrBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth().animateContentSize()) {
        if (shouldStackRow(maxWidth, fontScale, 320f)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                chart()
                legend(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                chart()
                legend(Modifier.weight(1f))
            }
        }
    }
}
