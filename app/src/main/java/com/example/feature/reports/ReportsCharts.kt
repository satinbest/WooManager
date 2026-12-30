package com.example.feature.reports

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.PieChartOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.DashboardVisualMath
import com.example.core.designsystem.DonutSegment
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SingleLineLabel
import com.example.core.designsystem.WooCard
import com.example.core.designsystem.WooDonutChart
import com.example.core.designsystem.WooMotion
import com.example.core.designsystem.WooRadius
import com.example.core.designsystem.WooSpacing
import com.example.core.designsystem.effectiveWidthDp
import com.example.core.designsystem.rememberReducedMotion
import com.example.core.designsystem.rememberWooAnalyticsPalette
import java.math.BigDecimal

@Composable
internal fun ReportsGrossSalesBarChartCard(
    points: List<ReportSeriesPoint>,
    isFa: Boolean,
    rangeLabel: String,
    money: (BigDecimal) -> String,
    num: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val palette = rememberWooAnalyticsPalette()
    val hasPositive = remember(points) { ReportsStateMath.hasPositiveSeriesData(points) }

    WooCard(modifier = modifier.fillMaxWidth().testTag("reports_bar_chart_card")) {
        Column(
            modifier = Modifier.padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader(title = if (isFa) "فروش ناخالص دوره" else "Gross Sales by Day")
            ReportsChartLegendChip(
                label = if (isFa) "فروش ناخالص · $rangeLabel" else "Gross sales · $rangeLabel",
                color = palette.chartOrders,
            )
            if (!hasPositive) {
                ReportsInlineEmptyChart(
                    text = if (isFa) "فروش ناخالصی برای نمایش در این بازه ثبت نشده است." else "No gross sales recorded in this period.",
                )
            } else {
                ReportsInteractiveBarChart(
                    points = points,
                    barColor = palette.chartOrders,
                    isFa = isFa,
                    money = money,
                    num = num,
                )
            }
        }
    }
}

@Composable
internal fun ReportsNetSalesTrendCard(
    points: List<ReportSeriesPoint>,
    isFa: Boolean,
    rangeLabel: String,
    money: (BigDecimal) -> String,
    num: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val palette = rememberWooAnalyticsPalette()
    val hasPositive = remember(points) { ReportsStateMath.hasPositiveSeriesData(points) }

    WooCard(modifier = modifier.fillMaxWidth().testTag("reports_trend_chart_card")) {
        Column(
            modifier = Modifier.padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader(title = if (isFa) "روند فروش خالص" else "Net Sales Trend")
            ReportsChartLegendChip(
                label = if (isFa) "فروش خالص · $rangeLabel" else "Net sales · $rangeLabel",
                color = palette.chartPrimary,
            )
            if (!hasPositive) {
                ReportsInlineEmptyChart(
                    text = if (isFa) "روند فروش خالص در این بازه صفر است." else "Net sales remained zero across this period.",
                )
            } else {
                ReportsInteractiveAreaChart(
                    points = points,
                    lineColor = palette.chartPrimary,
                    isFa = isFa,
                    money = money,
                    num = num,
                )
            }
        }
    }
}

@Composable
internal fun ReportsChartsEmptyStateCard(
    rangeLabel: String,
    isYearlyOrExtended: Boolean,
    isFa: Boolean,
    modifier: Modifier = Modifier,
) {
    WooCard(modifier = modifier.fillMaxWidth().testTag("reports_charts_empty")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WooSpacing.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(WooRadius.control))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.BarChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = if (isFa) "نمودار روزانه برای «$rangeLabel» موجود نیست" else "Daily charts unavailable for $rangeLabel",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isYearlyOrExtended) {
                        if (isFa) {
                            "برای بازه «$rangeLabel» روز دارای فروش ثبت‌شده‌ای وجود ندارد؛ در صورت ثبت سفارش، نقاط فروش به‌صورت پراکنده نمایش داده می‌شوند."
                        } else {
                            "No days with valid sales were recorded for $rangeLabel. Daily points appear automatically when sales exist."
                        }
                    } else {
                        if (isFa) {
                            "داده‌ای برای رسم نمودار در این بازه زمانی یافت نشد."
                        } else {
                            "No sales buckets are available for the selected range."
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun ReportsOrderStatusCard(
    segments: List<ReportsStatusSegment>,
    isFa: Boolean,
    num: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val totalCount = remember(segments) {
        segments.sumOf { it.count.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
    val donutSegments = remember(segments) {
        segments.map { DonutSegment(it.label, it.count.toFloat(), it.color) }
    }

    WooCard(modifier = modifier.fillMaxWidth().testTag("reports_status_card")) {
        Column(
            modifier = Modifier.padding(WooSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader(
                    title = if (isFa) "توزیع وضعیت سفارش‌ها" else "Orders by Status",
                    modifier = Modifier.weight(1f),
                )
                if (totalCount > 0) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(WooRadius.pill),
                    ) {
                        SingleLineLabel(
                            text = if (isFa) "${num(totalCount)} سفارش" else "$totalCount total",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            if (donutSegments.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("reports_status_empty"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PieChartOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = if (isFa) "در این بازه زمانی سفارشی ثبت نشده است." else "No orders recorded in this date range.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                WooDonutChart(
                    segments = donutSegments,
                    centerSubtitle = if (isFa) "سفارش" else "Orders",
                    numberFormatter = num,
                )
            }
        }
    }
}

@Composable
private fun ReportsChartLegendChip(
    label: String,
    color: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReportsInlineEmptyChart(
    text: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(WooRadius.control))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ReportsChartSelectionPill(
    point: ReportSeriesPoint?,
    isPeakFallback: Boolean,
    accentColor: Color,
    isFa: Boolean,
    money: (BigDecimal) -> String,
    num: (Int) -> String,
    testTag: String,
) {
    val reducedMotion = rememberReducedMotion()
    AnimatedContent(
        targetState = point,
        transitionSpec = {
            if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else fadeIn(tween(WooMotion.FAST_MS)) togetherWith fadeOut(tween(110))
        },
        label = "reports_chart_tooltip",
    ) { target ->
        if (target != null) {
            Surface(
                color = accentColor.copy(alpha = if (isPeakFallback) 0.08f else 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag(testTag),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                    Text(
                        text = target.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = money(target.exactValue),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (target.ordersCount > 0) {
                        Text(
                            text = if (isFa) "· ${num(target.ordersCount)}" else "· ${target.ordersCount}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportsInteractiveBarChart(
    points: List<ReportSeriesPoint>,
    barColor: Color,
    isFa: Boolean,
    money: (BigDecimal) -> String,
    num: (Int) -> String,
) {
    if (points.isEmpty()) return
    val reducedMotion = rememberReducedMotion()
    val peakIndex = remember(points) { ReportsStateMath.findPeakIndex(points) }
    val progress = remember(points) { Animatable(if (reducedMotion) 1f else 0f) }
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }

    LaunchedEffect(points, reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 720, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
            )
        }
    }

    val anim = progress.value
    val activeIdx = selectedIndex?.coerceIn(0, points.lastIndex)
    val displayIdx = activeIdx ?: peakIndex
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }
    val chartDesc = if (isFa) "نمودار ستونی فروش ناخالص روزانه" else "Daily gross sales bar chart"

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReportsChartSelectionPill(
            point = displayIdx?.let { points.getOrNull(it) },
            isPeakFallback = activeIdx == null,
            accentColor = barColor,
            isFa = isFa,
            money = money,
            num = num,
            testTag = "reports_bar_chart_tooltip",
        )

        val gestureModifier = if (points.size > 1) {
            Modifier.pointerInput(points) {
                detectTapGestures { offset ->
                    val slotW = size.width.toFloat() / points.size
                    val next = if (slotW > 0f) (offset.x / slotW).toInt().coerceIn(0, points.lastIndex) else 0
                    selectedIndex = if (selectedIndex == next) null else next
                }
            }
        } else {
            Modifier
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .padding(vertical = 6.dp)
                .then(gestureModifier)
                .semantics { contentDescription = chartDesc }
                .testTag("reports_bar_chart_canvas"),
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val gridColor = barColor.copy(alpha = 0.09f)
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
            val count = points.size
            val slotW = w / count
            val barW = (slotW * 0.58f).coerceAtLeast(6.dp.toPx()).coerceAtMost(30.dp.toPx())
            val minBarH = 3.dp.toPx()
            points.forEachIndexed { index, pt ->
                val ratio = ReportsStateMath.sanitizeChartFloat(pt.normalizedRatio).coerceIn(0f, 1f)
                val targetH = if (ratio > 0f) (ratio * h * 0.90f).coerceAtLeast(minBarH) else minBarH * 0.6f
                val barH = (targetH * anim).coerceAtLeast(0f)
                val left = index * slotW + (slotW - barW) / 2f
                val top = (h - barH).coerceAtLeast(0f)
                val isSelected = activeIdx != null && index == activeIdx
                val isPeak = activeIdx == null && index == peakIndex
                val alpha = when {
                    isSelected -> 1f
                    activeIdx != null -> 0.34f
                    isPeak -> 1f
                    ratio <= 0f -> 0.16f
                    else -> 0.68f
                }
                drawRoundRect(
                    color = barColor.copy(alpha = alpha),
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
            }
        }

        ReportsXAxisLabels(
            points = points,
            activeIdx = activeIdx,
            accentColor = barColor,
        )
    }
}

@Composable
private fun ReportsInteractiveAreaChart(
    points: List<ReportSeriesPoint>,
    lineColor: Color,
    isFa: Boolean,
    money: (BigDecimal) -> String,
    num: (Int) -> String,
) {
    if (points.isEmpty()) return
    val reducedMotion = rememberReducedMotion()
    val peakIndex = remember(points) { ReportsStateMath.findPeakIndex(points) }
    val progress = remember(points) { Animatable(if (reducedMotion) 1f else 0f) }
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }

    LaunchedEffect(points, reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 780, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
            )
        }
    }

    val anim = progress.value
    val activeIdx = selectedIndex?.coerceIn(0, points.lastIndex)
    val displayIdx = activeIdx ?: peakIndex
    val surfaceBg = MaterialTheme.colorScheme.surface
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }
    val chartDesc = if (isFa) "نمودار روند فروش خالص روزانه" else "Daily net sales trend chart"

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReportsChartSelectionPill(
            point = displayIdx?.let { points.getOrNull(it) },
            isPeakFallback = activeIdx == null,
            accentColor = lineColor,
            isFa = isFa,
            money = money,
            num = num,
            testTag = "reports_trend_chart_tooltip",
        )

        val gestureModifier = if (points.size > 1) {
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
                .height(156.dp)
                .padding(horizontal = 4.dp, vertical = 6.dp)
                .then(gestureModifier)
                .semantics { contentDescription = chartDesc }
                .testTag("reports_trend_chart_canvas"),
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val gridColor = lineColor.copy(alpha = 0.09f)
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
                val ratio = ReportsStateMath.sanitizeChartFloat(pt.normalizedRatio).coerceIn(0f, 1f)
                val targetY = h - (ratio * h * 0.84f) - h * 0.06f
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
                    drawCircle(color = lineColor, radius = 3.dp.toPx() * anim, center = offset)
                    drawCircle(color = surfaceBg, radius = 1.4.dp.toPx() * anim, center = offset)
                }
            }
        }

        ReportsXAxisLabels(
            points = points,
            activeIdx = activeIdx,
            accentColor = lineColor,
        )
    }
}

@Composable
private fun ReportsXAxisLabels(
    points: List<ReportSeriesPoint>,
    activeIdx: Int?,
    accentColor: Color,
) {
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
                        color = if (idx == activeIdx) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
