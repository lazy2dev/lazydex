package app.lazydex.ui.statistics.components

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lazydex.ui.statistics.StatusSegmentData

@Composable
fun StatusRevampBlock(
    segments: List<StatusSegmentData>,
    modifier: Modifier = Modifier,
    chartStyle: StatsChartStyle = StatsChartStyle.DONUT,
) {
    val activeSegments = remember(segments) { segments.filter { it.count > 0 } }
    if (activeSegments.isEmpty()) return

    val totalCount = remember(activeSegments) { activeSegments.sumOf { it.count } }
    val chartSlices = remember(activeSegments) {
        activeSegments.map {
            ChartSlice(
                label = it.label,
                value = it.count,
                percentage = it.percentage,
                color = it.color
            )
        }
    }

    StatsChartBlock(
        slices = chartSlices,
        totalCount = totalCount,
        centerLabel = if (totalCount == 1) "entry" else "entries",
        style = chartStyle,
        emptyMessage = "No entries recorded",
        modifier = modifier.padding(16.dp)
    )
}
