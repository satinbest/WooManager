package com.example.core.designsystem

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberDarkTertiary
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CrimsonDarkError
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.LocalWooIsDarkTheme
import com.example.ui.theme.MintDarkSecondary
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.PlumDarkPrimary
import com.example.ui.theme.PlumPrimary
import com.example.ui.theme.PlumPrimaryLight
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Centralized spacing tokens aligned to the 8dp Material 3 grid.
 */
object WooSpacing {
    val xxs = 4.dp
    val xs = 6.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val sectionGap = 14.dp
    val cardPadding = 16.dp
    val heroPadding = 20.dp
    val screenHorizontal = 16.dp
}

/**
 * Centralized corner radius tokens for cohesive surface rhythm.
 */
object WooRadius {
    val chip = 12.dp
    val control = 14.dp
    val card = 18.dp
    val hero = 24.dp
    val pill = 999.dp
}

/**
 * Centralized motion language for calm, crisp commerce analytics.
 */
object WooMotion {
    val EmphasizedDecel = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val FAST_MS = 160
    const val STANDARD_MS = 260
    const val CHART_MS = 720
    const val STAGGER_STEP_MS = 32L
    const val MAX_STAGGER_MS = 140L

    fun <T> crispSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
}

/**
 * Detects Android system "Remove animations" / animator duration scale = 0f.
 * Falls back safely to false on JVM unit tests where ContentResolver may return default.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Theme-aware palette tokens for high-craft analytics surfaces (Light & Dark modes).
 */
data class WooAnalyticsPalette(
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val heroContent: Color,
    val heroMuted: Color,
    val heroDivider: Color,
    val heroOrbPrimary: Color,
    val heroOrbAccent: Color,
    val heroBorder: Color,
    val positive: Color,
    val negative: Color,
    val warning: Color,
    val chartPrimary: Color,
    val chartOrders: Color,
)

@Composable
fun rememberWooAnalyticsPalette(): WooAnalyticsPalette {
    val isDark = LocalWooIsDarkTheme.current
    val cs = MaterialTheme.colorScheme
    return remember(isDark, cs) {
        if (isDark) {
            WooAnalyticsPalette(
                heroStart = Color(0xFF1F1630),
                heroMid = Color(0xFF281B3F),
                heroEnd = Color(0xFF1B1926),
                heroContent = Color(0xFFF7F4FC),
                heroMuted = Color(0xFFC0B6D4),
                heroDivider = Color.White.copy(alpha = 0.11f),
                heroOrbPrimary = PlumDarkPrimary.copy(alpha = 0.10f),
                heroOrbAccent = MintDarkSecondary.copy(alpha = 0.08f),
                heroBorder = PlumDarkPrimary.copy(alpha = 0.20f),
                positive = MintDarkSecondary,
                negative = CrimsonDarkError,
                warning = AmberDarkTertiary,
                chartPrimary = cs.primary,
                chartOrders = MintDarkSecondary,
            )
        } else {
            WooAnalyticsPalette(
                heroStart = Color(0xFF2E1A4D),
                heroMid = Color(0xFF3E2465),
                heroEnd = Color(0xFF2B2046),
                heroContent = Color.White,
                heroMuted = Color.White.copy(alpha = 0.78f),
                heroDivider = Color.White.copy(alpha = 0.14f),
                heroOrbPrimary = PlumPrimaryLight.copy(alpha = 0.18f),
                heroOrbAccent = MintSecondary.copy(alpha = 0.12f),
                heroBorder = Color.White.copy(alpha = 0.12f),
                positive = MintSecondary,
                negative = CrimsonError,
                warning = AmberTertiary,
                chartPrimary = cs.primary,
                chartOrders = MintSecondary,
            )
        }
    }
}

/**
 * Splits a formatted currency string into (numericPart, unitPart) purely for typographic hierarchy.
 * Does not modify, parse, or recalculate currency values.
 */
data class SplitMoneyDisplay(val amount: String, val unit: String?)

fun splitMoneyDisplay(formatted: String): SplitMoneyDisplay {
    val trimmed = formatted.trim()
    if (trimmed.isEmpty()) return SplitMoneyDisplay("", null)
    val lastSpace = trimmed.lastIndexOf(' ')
    if (lastSpace <= 0 || lastSpace >= trimmed.lastIndex) {
        return SplitMoneyDisplay(trimmed, null)
    }
    val head = trimmed.substring(0, lastSpace).trim()
    val tail = trimmed.substring(lastSpace + 1).trim()
    val tailHasDigit = tail.any { it.isDigit() }
    val headHasDigit = head.any { it.isDigit() }
    return if (headHasDigit && !tailHasDigit && tail.length <= 12) {
        SplitMoneyDisplay(head, tail)
    } else {
        SplitMoneyDisplay(trimmed, null)
    }
}

/**
 * Renders a formatted currency value with tabular numerals and a calmer, slightly smaller trailing unit.
 * Never truncates monetary figures.
 */
@Composable
fun FormattedMoneyText(
    formatted: String,
    amountStyle: TextStyle,
    amountColor: Color,
    unitColor: Color = amountColor.copy(alpha = 0.74f),
    unitStyle: TextStyle? = null,
    amountFontWeight: FontWeight = FontWeight.Bold,
    animated: Boolean = false,
    reducedMotion: Boolean = rememberReducedMotion(),
    modifier: Modifier = Modifier,
) {
    val parts = remember(formatted) { splitMoneyDisplay(formatted) }
    val resolvedAmountStyle = remember(amountStyle) { amountStyle.copy(fontFeatureSettings = "tnum") }
    val resolvedUnitStyle = remember(unitStyle, amountStyle) {
        unitStyle ?: amountStyle.copy(
            fontSize = amountStyle.fontSize * 0.58f,
            lineHeight = amountStyle.lineHeight * 0.70f,
            fontWeight = FontWeight.Medium,
        )
    }
    val drawText: @Composable (SplitMoneyDisplay) -> Unit = { display ->
        val annotated = remember(display, amountColor, amountFontWeight, unitColor, resolvedUnitStyle) {
            androidx.compose.ui.text.buildAnnotatedString {
                pushStyle(
                    androidx.compose.ui.text.SpanStyle(
                        color = amountColor,
                        fontWeight = amountFontWeight,
                    ),
                )
                append(display.amount)
                pop()
                if (!display.unit.isNullOrBlank()) {
                    append(" ")
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = unitColor,
                            fontSize = resolvedUnitStyle.fontSize,
                            fontWeight = resolvedUnitStyle.fontWeight,
                        ),
                    )
                    append(display.unit)
                    pop()
                }
            }
        }
        Text(
            text = annotated,
            style = resolvedAmountStyle,
            modifier = modifier,
        )
    }
    if (!animated || reducedMotion) {
        drawText(parts)
    } else {
        AnimatedContent(
            targetState = parts,
            transitionSpec = {
                (fadeIn(tween(WooMotion.STANDARD_MS - 40, easing = WooMotion.EmphasizedDecel)) +
                    slideInVertically(tween(WooMotion.STANDARD_MS - 20, easing = WooMotion.EmphasizedDecel)) { it / 4 }) togetherWith
                    (fadeOut(tween(130, easing = FastOutSlowInEasing)) +
                        slideOutVertically(tween(150)) { -it / 5 })
            },
            label = "formatted_money_value",
        ) { target ->
            drawText(target)
        }
    }
}

/**
 * Pure math helpers for dashboard visualizations so ratios & shares can be unit-tested cleanly.
 */
object DashboardVisualMath {
    data class FinancialBarShares(
        val netShare: Float,
        val deductionsShare: Float,
        val taxShare: Float,
        val shippingShare: Float,
        val discountShare: Float,
        val refundsShare: Float,
    )

    fun computeFinancialShares(
        gross: BigDecimal,
        net: BigDecimal,
        tax: BigDecimal,
        shipping: BigDecimal,
        discount: BigDecimal,
        refunds: BigDecimal,
    ): FinancialBarShares {
        val safeNet = net.max(BigDecimal.ZERO)
        val safeTax = tax.max(BigDecimal.ZERO)
        val safeShip = shipping.max(BigDecimal.ZERO)
        val safeDiscount = discount.max(BigDecimal.ZERO)
        val safeRefunds = refunds.max(BigDecimal.ZERO)
        val total = gross.max(safeNet + safeDiscount + safeRefunds).coerceAtLeast(BigDecimal.ZERO)
        if (total <= BigDecimal.ZERO) {
            return FinancialBarShares(0f, 0f, 0f, 0f, 0f, 0f)
        }
        fun ratio(v: BigDecimal): Float =
            v.divide(total, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)

        val netR = ratio(safeNet)
        val discR = ratio(safeDiscount)
        val refR = ratio(safeRefunds)
        val dedR = (discR + refR).coerceIn(0f, 1f)
        return FinancialBarShares(
            netShare = netR,
            deductionsShare = dedR,
            taxShare = ratio(safeTax),
            shippingShare = ratio(safeShip),
            discountShare = discR,
            refundsShare = refR,
        )
    }

    fun computeShare(value: BigDecimal, maxValue: BigDecimal): Float {
        if (value <= BigDecimal.ZERO || maxValue <= BigDecimal.ZERO) return 0f
        return value.divide(maxValue, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
    }

    fun computePeakIndex(values: List<Float>): Int? {
        if (values.isEmpty()) return null
        var bestIdx = 0
        var bestVal = values[0]
        for (i in 1 until values.size) {
            if (values[i] > bestVal) {
                bestVal = values[i]
                bestIdx = i
            }
        }
        return if (bestVal > 0f) bestIdx else null
    }

    fun formatPercent(part: Float, total: Float): Int {
        if (part <= 0f || total <= 0f) return 0
        return ((part / total) * 100f).toInt().coerceIn(0, 100)
    }

    fun computeNearestChartIndex(touchX: Float, width: Float, pointCount: Int): Int {
        if (pointCount <= 1 || width <= 0f) return 0
        val clamped = touchX.coerceIn(0f, width)
        val step = width / (pointCount - 1)
        return kotlin.math.round(clamped / step).toInt().coerceIn(0, pointCount - 1)
    }
}

/**
 * Staggered reveal animation for Dashboard sections. Automatically snaps when reduced motion is on.
 */
@Composable
fun Modifier.dashboardEnter(
    index: Int,
    reducedMotion: Boolean = rememberReducedMotion(),
): Modifier {
    if (reducedMotion) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val delayMs = (index * WooMotion.STAGGER_STEP_MS).coerceAtMost(WooMotion.MAX_STAGGER_MS)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = WooMotion.STANDARD_MS, easing = WooMotion.EmphasizedDecel),
        )
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 10.dp.toPx()
    }
}

/**
 * Subtle tactile press-scale feedback for interactive dashboard cards.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    reducedMotion: Boolean = rememberReducedMotion(),
    pressedScale: Float = 0.985f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) pressedScale else 1f,
        animationSpec = WooMotion.crispSpring(),
        label = "press_scale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Smooth vertical cross-fade/slide animation for KPI numbers when range or currency changes.
 */
@Composable
fun AnimatedKpiText(
    text: String,
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight = FontWeight.Bold,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = rememberReducedMotion(),
) {
    val tabularStyle = remember(style) {
        style.copy(fontFeatureSettings = "tnum")
    }
    if (reducedMotion) {
        Text(
            text = text,
            style = tabularStyle,
            color = color,
            fontWeight = fontWeight,
            modifier = modifier,
        )
        return
    }
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (fadeIn(tween(220, easing = WooMotion.EmphasizedDecel)) +
                slideInVertically(tween(240, easing = WooMotion.EmphasizedDecel)) { it / 3 }) togetherWith
                (fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                    slideOutVertically(tween(180)) { -it / 4 })
        },
        modifier = modifier,
        label = "animated_kpi_value",
    ) { value ->
        Text(
            text = value,
            style = tabularStyle,
            color = color,
            fontWeight = fontWeight,
        )
    }
}

/**
 * Directional trend comparison pill with accessible icon + tabular digits.
 */
@Composable
fun TrendPill(
    label: String,
    trendValue: Double?,
    onDarkSurface: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = rememberWooAnalyticsPalette()
    val isPositive = trendValue != null && trendValue > 0.0
    val isNegative = trendValue != null && trendValue < 0.0
    val targetBg = when {
        onDarkSurface && isPositive -> palette.positive.copy(alpha = 0.28f)
        onDarkSurface && isNegative -> palette.negative.copy(alpha = 0.28f)
        onDarkSurface -> Color.White.copy(alpha = 0.16f)
        isPositive -> palette.positive.copy(alpha = 0.14f)
        isNegative -> palette.negative.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val bgColor by animateColorAsState(targetBg, tween(WooMotion.FAST_MS), label = "trend_bg")
    val fgColor = when {
        onDarkSurface -> Color.White
        isPositive -> palette.positive
        isNegative -> palette.negative
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val icon = when {
        isPositive -> Icons.AutoMirrored.Outlined.TrendingUp
        isNegative -> Icons.AutoMirrored.Outlined.TrendingDown
        else -> Icons.AutoMirrored.Outlined.TrendingFlat
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(WooRadius.pill),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(13.dp),
            )
            SingleLineLabel(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
            )
        }
    }
}

/**
 * Compact sparkline derived strictly from real sales buckets.
 */
@Composable
fun MiniSparkline(
    values: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp,
    reducedMotion: Boolean = rememberReducedMotion(),
) {
    if (values.size < 2) return
    val safeValues = remember(values) {
        values.map { if (it.isFinite()) it.coerceAtLeast(0f) else 0f }
    }
    val maxVal = (safeValues.maxOrNull() ?: 1f).coerceAtLeast(1f)
    val minVal = (safeValues.minOrNull() ?: 0f).coerceAtLeast(0f)
    val span = (maxVal - minVal).coerceAtLeast(1f)
    val progress = remember(safeValues) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(safeValues, reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(WooMotion.CHART_MS, easing = WooMotion.EmphasizedDecel),
            )
        }
    }
    val anim = progress.value
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val w = size.width
        val h = size.height
        val padY = 3.dp.toPx()
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val stepX = w / (safeValues.size - 1)
        val coords = safeValues.mapIndexed { idx, v ->
            val norm = ((v - minVal) / span).coerceIn(0f, 1f)
            val targetY = padY + usableH * (1f - norm)
            val y = h - padY - (h - padY - targetY) * anim
            Offset(idx * stepX, y)
        }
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
                colors = listOf(lineColor.copy(alpha = 0.28f * anim), Color.Transparent),
                startY = 0f,
                endY = h,
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
        val last = coords.last()
        drawCircle(color = lineColor.copy(alpha = 0.35f * anim), radius = 5.dp.toPx(), center = last)
        drawCircle(color = lineColor, radius = 2.5.dp.toPx(), center = last)
    }
}

/**
 * Animated horizontal progress track used in Top Products and Financial Breakdown.
 */
@Composable
fun AnimatedProportionBar(
    fraction: Float,
    color: Color,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    height: Dp = 6.dp,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = rememberReducedMotion(),
) {
    val target = fraction.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = if (reducedMotion) tween(0) else tween(WooMotion.CHART_MS - 120, easing = WooMotion.EmphasizedDecel),
        label = "proportion_bar",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(WooRadius.pill))
            .background(trackColor),
    ) {
        if (animated > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated.coerceAtLeast(0.03f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(WooRadius.pill))
                    .background(color),
            )
        }
    }
}
