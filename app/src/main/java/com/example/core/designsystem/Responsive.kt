package com.example.core.designsystem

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

enum class WindowWidthMode {
    COMPACT,   // Phones (< 600.dp)
    MEDIUM,    // Small tablets / foldables (600.dp .. 839.dp)
    EXPANDED,  // Tablets / desktops (>= 840.dp)
}

fun widthModeFor(maxWidth: Dp): WindowWidthMode = when {
    maxWidth >= 840.dp -> WindowWidthMode.EXPANDED
    maxWidth >= 600.dp -> WindowWidthMode.MEDIUM
    else -> WindowWidthMode.COMPACT
}

/**
 * Width adjusted for accessibility font scale so layout breakpoints trigger earlier
 * when text is enlarged (1.0x–1.5x+) on narrow phones (320dp–360dp).
 */
fun effectiveWidthDp(availableWidth: Dp, fontScale: Float): Float {
    val safeScale = fontScale.coerceAtLeast(1f)
    return availableWidth.value / safeScale
}

/**
 * True when two side-by-side cards (e.g. KPI money cards, form input pairs) would be
 * too cramped to display full prices or labels cleanly.
 */
fun shouldStackPair(
    availableWidth: Dp,
    fontScale: Float,
    minEffectiveWidthDp: Float = 360f,
): Boolean = effectiveWidthDp(availableWidth, fontScale) < minEffectiveWidthDp

/**
 * True when a row of [buttonCount] action buttons should stack vertically as full-width
 * buttons so their labels never wrap or truncate.
 */
fun shouldStackButtons(
    availableWidth: Dp,
    fontScale: Float,
    buttonCount: Int = 2,
    minEffectivePerButtonDp: Float = 148f,
    spacingDp: Float = 8f,
): Boolean {
    val count = buttonCount.coerceAtLeast(1)
    val required = count * minEffectivePerButtonDp + (count - 1) * spacingDp
    return effectiveWidthDp(availableWidth, fontScale) < required
}

/**
 * True when a label + value row (e.g. price row, status row, banner with action button)
 * should stack vertically to avoid squishing either side or truncating values.
 */
fun shouldStackRow(
    availableWidth: Dp,
    fontScale: Float,
    minEffectiveWidthDp: Float = 300f,
): Boolean = effectiveWidthDp(availableWidth, fontScale) < minEffectiveWidthDp

/**
 * True when all bottom NavigationBar tab labels fit on a single line without wrapping
 * or colliding. On very narrow widths or large font scales, only the selected tab
 * label is displayed while keeping all icons accessible.
 */
fun shouldShowAllBottomBarLabels(
    barWidth: Dp,
    tabCount: Int,
    fontScale: Float,
    minEffectiveTabDp: Float = 68f,
): Boolean {
    if (tabCount <= 0) return true
    val tabWidth = barWidth / tabCount
    return effectiveWidthDp(tabWidth, fontScale) >= minEffectiveTabDp
}

/**
 * Number of form columns for compact numeric inputs (e.g. Weight/Length/Width/Height).
 */
fun dimensionFieldColumns(availableWidth: Dp, fontScale: Float): Int {
    val eff = effectiveWidthDp(availableWidth, fontScale)
    return when {
        eff >= 480f -> 4
        eff >= 250f -> 2
        else -> 1
    }
}

@Composable
fun ResponsiveCenteredContainer(
    maxWidth: Dp = 760.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth),
        ) {
            content()
        }
    }
}

/**
 * Single-line non-wrapping text for buttons, chips, and tabs.
 */
@Composable
fun SingleLineLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = style,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Responsive row that switches to a vertical stack when space is tight or font scale is high.
 * The label gets [Modifier.weight] when horizontal so prices/order numbers are never truncated.
 */
@Composable
fun AdaptiveKeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    valueStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    labelFontWeight: FontWeight? = null,
    valueFontWeight: FontWeight = FontWeight.SemiBold,
    minEffectiveWidthDp: Float = 280f,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (shouldStackRow(maxWidth, fontScale, minEffectiveWidthDp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label,
                    style = labelStyle,
                    fontWeight = labelFontWeight,
                    color = labelColor,
                )
                Text(
                    text = value,
                    style = valueStyle,
                    fontWeight = valueFontWeight,
                    color = valueColor,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = labelStyle,
                    fontWeight = labelFontWeight,
                    color = labelColor,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.widthIn(min = 10.dp))
                Text(
                    text = value,
                    style = valueStyle,
                    fontWeight = valueFontWeight,
                    color = valueColor,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

/**
 * Wraps chips/tags cleanly across multiple rows with consistent spacing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdaptiveChipFlowRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 8.dp,
    verticalSpacing: Dp = 6.dp,
    content: @Composable () -> Unit,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
    ) {
        content()
    }
}

/**
 * Places two primary actions side-by-side when space allows, or stacks them full-width
 * vertically on narrow phones (320dp/360dp) or enlarged font scales so labels never wrap.
 */
@Composable
fun AdaptiveTwoButtonRow(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    minEffectivePerButtonDp: Float = 148f,
    primaryFirstWhenStacked: Boolean = true,
    primary: @Composable (Modifier) -> Unit,
    secondary: @Composable (Modifier) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val stack = shouldStackButtons(
            availableWidth = maxWidth,
            fontScale = fontScale,
            buttonCount = 2,
            minEffectivePerButtonDp = minEffectivePerButtonDp,
            spacingDp = spacing.value,
        )
        if (stack) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                if (primaryFirstWhenStacked) {
                    primary(Modifier.fillMaxWidth().heightIn(min = 48.dp))
                    secondary(Modifier.fillMaxWidth().heightIn(min = 48.dp))
                } else {
                    secondary(Modifier.fillMaxWidth().heightIn(min = 48.dp))
                    primary(Modifier.fillMaxWidth().heightIn(min = 48.dp))
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                secondary(Modifier.weight(1f).heightIn(min = 48.dp))
                primary(Modifier.weight(1f).heightIn(min = 48.dp))
            }
        }
    }
}

/**
 * Material 3 dialog with responsive width, scrollable body, and full-width stacked
 * action buttons whenever horizontal space or font scale makes side-by-side cramped.
 */
@Composable
fun ResponsiveFormDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable (Modifier) -> Unit,
    dismissButton: (@Composable (Modifier) -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    extraDismissButton: (@Composable (Modifier) -> Unit)? = null,
) {
    val fontScale = LocalDensity.current.fontScale
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val innerWidth = (maxWidth - 40.dp).coerceAtLeast(180.dp)
                val buttonCount = 1 + (if (dismissButton != null) 1 else 0) + (if (extraDismissButton != null) 1 else 0)
                val stackButtons = buttonCount > 1 && shouldStackButtons(
                    availableWidth = innerWidth,
                    fontScale = fontScale,
                    buttonCount = buttonCount,
                    minEffectivePerButtonDp = 128f,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            icon()
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        title()
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        text()
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    if (stackButtons) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            confirmButton(Modifier.fillMaxWidth().heightIn(min = 48.dp))
                            if (extraDismissButton != null) {
                                extraDismissButton(Modifier.fillMaxWidth().heightIn(min = 48.dp))
                            }
                            if (dismissButton != null) {
                                dismissButton(Modifier.fillMaxWidth().heightIn(min = 48.dp))
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (extraDismissButton != null) {
                                extraDismissButton(Modifier.heightIn(min = 48.dp))
                            }
                            if (dismissButton != null) {
                                dismissButton(Modifier.heightIn(min = 48.dp))
                            }
                            confirmButton(Modifier.heightIn(min = 48.dp))
                        }
                    }
                }
            }
        }
    }
}
