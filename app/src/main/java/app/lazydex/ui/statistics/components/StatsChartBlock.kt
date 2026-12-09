package app.lazydex.ui.statistics.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AlignHorizontalLeft
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class ChartSlice(
    val label: String,
    val value: Int,
    val percentage: Float,
    val color: Color,
)

enum class StatsChartStyle {
    DONUT,
    HORIZONTAL_BAR,
    VERTICAL_BAR,
    LINE,
}

/**
 * Harmonious, dark-and-light friendly muted palette inspired by Notion's chart colors.
 */
object NotionChartPalette {
    val colors: List<Color> = listOf(
        Color(0xFFE8C56B), // Warm amber
        Color(0xFFD98A4E), // Terracotta
        Color(0xFF66B587), // Sage green
        Color(0xFF5A9CE6), // Sky blue
        Color(0xFFB68CE2), // Soft lavender
        Color(0xFF4BB3C2), // Teal
        Color(0xFFDF6B63), // Coral red
    )

    fun colorAt(index: Int): Color = colors[index % colors.size]
}

@Composable
fun StatsChartBlock(
    slices: List<ChartSlice>,
    totalCount: Int,
    centerLabel: String,
    defaultStyle: StatsChartStyle,
    emptyMessage: String,
    modifier: Modifier = Modifier,
    allowStyleSwitch: Boolean = true,
) {
    if (slices.isEmpty() || totalCount <= 0) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        )
        return
    }

    var activeStyle by remember(defaultStyle) { mutableStateOf(defaultStyle) }
    var selectedIndex by remember(slices, activeStyle) { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (allowStyleSwitch || selectedIndex != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val selectedSlice = selectedIndex?.let { slices.getOrNull(it) }
                if (selectedSlice != null) {
                    SelectedSliceCallout(slice = selectedSlice)
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (allowStyleSwitch) {
                    ChartStyleSwitcher(
                        activeStyle = activeStyle,
                        onSelectStyle = { activeStyle = it }
                    )
                }
            }
        }

        when (activeStyle) {
            StatsChartStyle.DONUT -> DonutChartView(
                slices = slices,
                totalCount = totalCount,
                centerLabel = centerLabel,
                selectedIndex = selectedIndex,
                onSelectIndex = { idx ->
                    selectedIndex = if (selectedIndex == idx) null else idx
                }
            )
            StatsChartStyle.HORIZONTAL_BAR -> HorizontalBarChartView(
                slices = slices,
                selectedIndex = selectedIndex,
                onSelectIndex = { idx ->
                    selectedIndex = if (selectedIndex == idx) null else idx
                }
            )
            StatsChartStyle.VERTICAL_BAR -> VerticalBarChartView(
                slices = slices,
                selectedIndex = selectedIndex,
                onSelectIndex = { idx ->
                    selectedIndex = if (selectedIndex == idx) null else idx
                }
            )
            StatsChartStyle.LINE -> LineAreaChartView(
                slices = slices,
                selectedIndex = selectedIndex,
                onSelectIndex = { idx ->
                    selectedIndex = if (selectedIndex == idx) null else idx
                }
            )
        }
    }
}

@Composable
private fun SelectedSliceCallout(slice: ChartSlice) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(slice.color)
            )
            Text(
                text = "${slice.label} · ${formatInt(slice.value)} (${formatPct(slice.percentage)})",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChartStyleSwitcher(
    activeStyle: StatsChartStyle,
    onSelectStyle: (StatsChartStyle) -> Unit,
) {
    val options = remember {
        listOf(
            StatsChartStyle.DONUT to Icons.Outlined.DonutLarge,
            StatsChartStyle.HORIZONTAL_BAR to Icons.AutoMirrored.Outlined.AlignHorizontalLeft,
            StatsChartStyle.VERTICAL_BAR to Icons.Outlined.BarChart,
            StatsChartStyle.LINE to Icons.AutoMirrored.Rounded.ShowChart,
        )
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { (style, icon) ->
                val isSelected = activeStyle == style
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        )
                        .clickable { onSelectStyle(style) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = style.name,
                        tint = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        },
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DonutChartView(
    slices: List<ChartSlice>,
    totalCount: Int,
    centerLabel: String,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
) {
    // Cap visible ring slices at 7 (tail grouped into "Other") so radial % labels stay legible
    val displaySlices = remember(slices) {
        if (slices.size <= 7) {
            slices
        } else {
            val head = slices.take(6)
            val tail = slices.drop(6)
            val otherVal = tail.sumOf { it.value }
            val otherPct = tail.sumOf { it.percentage.toDouble() }.toFloat()
            head + ChartSlice(
                label = "Other",
                value = otherVal,
                percentage = otherPct,
                color = Color(0xFF7D8590)
            )
        }
    }

    val sliceSum = remember(displaySlices) { displaySlices.sumOf { it.value }.coerceAtLeast(1) }
    val gapAngle = if (displaySlices.size > 1) 2.2f else 0f
    val sweeps = remember(displaySlices, sliceSum, gapAngle) {
        val usableSweep = 360f - (gapAngle * displaySlices.size)
        val minSweep = 5f.coerceAtMost(usableSweep / displaySlices.size)
        val adjusted = displaySlices.map {
            ((it.value.toFloat() / sliceSum) * usableSweep).coerceAtLeast(minSweep)
        }
        val scale = usableSweep / adjusted.sum()
        adjusted.map { it * scale }
    }

    val textMeasurer = rememberTextMeasurer()
    val labelTextStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        fontFeatureSettings = "tnum",
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
    )
    val leaderLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(sweeps) {
                        detectTapGestures { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val dist = hypot(dx, dy)
                            val ringRadius = 56.dp.toPx()
                            val hitHalfWidth = 22.dp.toPx()
                            if (dist in (ringRadius - hitHalfWidth)..(ringRadius + hitHalfWidth)) {
                                var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                angle = (angle + 90f + 360f) % 360f
                                var acc = 0f
                                for (i in sweeps.indices) {
                                    val s = sweeps[i]
                                    if (angle in acc..(acc + s + gapAngle)) {
                                        onSelectIndex(i)
                                        break
                                    }
                                    acc += s + gapAngle
                                }
                            }
                        }
                    }
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val ringDiameter = 112.dp.toPx()
                val ringRadius = ringDiameter / 2f
                val strokePx = 15.dp.toPx()
                val topLeft = Offset(cx - ringRadius, cy - ringRadius)
                val arcSize = Size(ringDiameter, ringDiameter)

                var startAngle = -90f
                val labelAnchors = mutableListOf<Triple<Int, Float, Float>>() // index, midAngleDeg, pct

                displaySlices.forEachIndexed { index, slice ->
                    val sweep = sweeps.getOrElse(index) { 0f }
                    if (sweep > 0f) {
                        val isDimmed = selectedIndex != null && selectedIndex != index
                        drawArc(
                            color = if (isDimmed) slice.color.copy(alpha = 0.35f) else slice.color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(
                                width = if (selectedIndex == index) strokePx + 3.dp.toPx() else strokePx,
                                cap = StrokeCap.Butt
                            )
                        )
                        val midAngle = startAngle + sweep / 2f
                        labelAnchors.add(Triple(index, midAngle, slice.percentage))
                        startAngle += sweep + gapAngle
                    }
                }

                // Draw Notion-style radial leader lines + "count (pct%)" labels outside the ring
                val outerR = ringRadius + strokePx / 2f + 2.dp.toPx()
                val radialStep = 14.dp.toPx()
                val elbowLen = 10.dp.toPx()
                val minVerticalGap = 15.dp.toPx()
                val minY = 10.dp.toPx()
                val maxY = (size.height - 10.dp.toPx()).coerceAtLeast(minY)

                val anchorsWithTrig = labelAnchors.map { (index, midAngleDeg, pct) ->
                    val rad = Math.toRadians(midAngleDeg.toDouble())
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()
                    listOf(index.toFloat(), cosA, sinA, pct)
                }

                val rightSide = anchorsWithTrig.filter { it[1] >= 0f }.sortedBy { it[2] }
                val leftSide = anchorsWithTrig.filter { it[1] < 0f }.sortedBy { it[2] }

                fun drawSideLabels(side: List<List<Float>>, isRight: Boolean) {
                    var lastY = Float.NEGATIVE_INFINITY
                    side.forEach { entry ->
                        val index = entry[0].toInt()
                        val cosA = entry[1]
                        val sinA = entry[2]
                        val pct = entry[3]
                        val slice = displaySlices[index]

                        val p1 = Offset(cx + cosA * outerR, cy + sinA * outerR)
                        var elbowY = (cy + sinA * (outerR + radialStep)).coerceIn(minY, maxY)
                        if (elbowY - lastY < minVerticalGap) {
                            elbowY = (lastY + minVerticalGap).coerceAtMost(maxY)
                        }
                        lastY = elbowY

                        val p2 = Offset(cx + cosA * (outerR + radialStep), elbowY)
                        val p3 = Offset(p2.x + if (isRight) elbowLen else -elbowLen, elbowY)

                        drawLine(leaderLineColor, p1, p2, strokeWidth = 1.dp.toPx())
                        drawLine(leaderLineColor, p2, p3, strokeWidth = 1.dp.toPx())

                        val labelStr = "${formatInt(slice.value)} (${formatPct(pct)})"
                        val measured = textMeasurer.measure(
                            text = labelStr,
                            style = labelTextStyle
                        )
                        val textX = if (isRight) {
                            (p3.x + 4.dp.toPx()).coerceAtMost(size.width - measured.size.width)
                        } else {
                            (p3.x - 4.dp.toPx() - measured.size.width).coerceAtLeast(0f)
                        }
                        val textY = (elbowY - measured.size.height / 2f)
                            .coerceIn(0f, size.height - measured.size.height)

                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(textX, textY)
                        )
                    }
                }

                drawSideLabels(rightSide, isRight = true)
                drawSideLabels(leftSide, isRight = false)
            }

            // Center metric inside the ring
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatInt(totalCount),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                    maxLines = 1
                )
            }
        }

        // Notion-style horizontal/wrapped legend below the ring
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            displaySlices.forEachIndexed { index, slice ->
                val isSelected = selectedIndex == index
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSelectIndex(index) }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(slice.color)
                    )
                    Text(
                        text = slice.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalBarChartView(
    slices: List<ChartSlice>,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
) {
    var isExpanded by remember(slices) { mutableStateOf(false) }
    val maxPreview = 6
    val maxExpanded = 30
    val expandedSlices = remember(slices) { slices.take(maxExpanded) }
    val visibleSlices = if (isExpanded) expandedSlices else slices.take(maxPreview)
    val maxVal = remember(slices) { (slices.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        visibleSlices.forEachIndexed { index, slice ->
            val fraction = (slice.value.toFloat() / maxVal).coerceIn(0.03f, 1f)
            val isDimmed = selectedIndex != null && selectedIndex != index

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSelectIndex(index) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = slice.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selectedIndex == index) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(104.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (isDimmed) slice.color.copy(alpha = 0.35f) else slice.color)
                    )
                }

                Text(
                    text = formatInt(slice.value),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(44.dp)
                )
            }
        }

        if (slices.size > maxPreview) {
            TextButton(
                onClick = { isExpanded = !isExpanded },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                val expandLabel = if (slices.size > maxExpanded) {
                    "Show top $maxExpanded of ${formatInt(slices.size)}"
                } else {
                    "Show all (${formatInt(slices.size)})"
                }
                Text(
                    text = if (isExpanded) "Show less" else expandLabel,
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun VerticalBarChartView(
    slices: List<ChartSlice>,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
) {
    val visibleSlices = remember(slices) { slices.take(7) }
    val maxVal = remember(visibleSlices) { (visibleSlices.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            visibleSlices.forEachIndexed { index, slice ->
                val fraction = (slice.value.toFloat() / maxVal).coerceIn(0.05f, 1f)
                val isDimmed = selectedIndex != null && selectedIndex != index

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSelectIndex(index) }
                        .padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = formatInt(slice.value),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .weight(1f, fill = false)
                            .fillMaxHeight(fraction)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (isDimmed) slice.color.copy(alpha = 0.35f) else slice.color)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = slice.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun LineAreaChartView(
    slices: List<ChartSlice>,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
) {
    val visibleSlices = remember(slices) { slices.take(8) }
    val maxVal = remember(visibleSlices) { (visibleSlices.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1) }
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
    val textMeasurer = rememberTextMeasurer()
    val valueStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        fontFeatureSettings = "tnum",
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .pointerInput(visibleSlices) {
                    detectTapGestures { offset ->
                        if (visibleSlices.isNotEmpty()) {
                            val step = size.width.toFloat() / visibleSlices.size.coerceAtLeast(1)
                            val idx = (offset.x / step).toInt().coerceIn(0, visibleSlices.lastIndex)
                            onSelectIndex(idx)
                        }
                    }
                }
        ) {
            val topPad = 20.dp.toPx()
            val bottomPad = 8.dp.toPx()
            val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val baselineY = size.height - bottomPad

            // Subtle baseline
            drawLine(
                color = gridColor,
                start = Offset(0f, baselineY),
                end = Offset(size.width, baselineY),
                strokeWidth = 1.dp.toPx()
            )

            val stepX = if (visibleSlices.size > 1) {
                (size.width - 28.dp.toPx()) / (visibleSlices.size - 1)
            } else {
                0f
            }
            val startX = if (visibleSlices.size > 1) 14.dp.toPx() else size.width / 2f

            val points = visibleSlices.mapIndexed { i, slice ->
                val x = startX + i * stepX
                val y = baselineY - (slice.value.toFloat() / maxVal) * usableH
                Offset(x, y)
            }

            if (points.size > 1) {
                val areaPath = Path().apply {
                    moveTo(points.first().x, baselineY)
                    points.forEach { lineTo(it.x, it.y) }
                    lineTo(points.last().x, baselineY)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                    )
                )

                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            points.forEachIndexed { i, pt ->
                val slice = visibleSlices[i]
                val isSelected = selectedIndex == i
                drawCircle(
                    color = if (isSelected) slice.color else lineColor,
                    radius = if (isSelected) 5.dp.toPx() else 3.dp.toPx(),
                    center = pt
                )
                val measured = textMeasurer.measure(formatInt(slice.value), style = valueStyle)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        (pt.x - measured.size.width / 2f).coerceIn(0f, size.width - measured.size.width),
                        (pt.y - measured.size.height - 4.dp.toPx()).coerceAtLeast(0f)
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            visibleSlices.forEachIndexed { index, slice ->
                Text(
                    text = slice.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = if (selectedIndex == index) FontWeight.Bold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun formatInt(value: Int): String =
    NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)

private fun formatPct(pct: Float): String {
    return if (pct < 10f && pct > 0f && (pct * 10f).roundToInt() % 10 != 0) {
        String.format(Locale.US, "%.1f%%", pct)
    } else {
        "${pct.roundToInt()}%"
    }
}
