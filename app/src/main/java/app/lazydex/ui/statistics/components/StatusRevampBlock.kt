package app.lazydex.ui.statistics.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lazydex.domain.model.MediaType
import app.lazydex.ui.components.color
import app.lazydex.ui.components.icon
import app.lazydex.ui.statistics.StatusSegmentData
import app.lazydex.ui.statistics.TypeStatusStack

@Composable
fun StatusRevampBlock(
    segments: List<StatusSegmentData>,
    typeStacks: List<TypeStatusStack>,
    onSelectType: (MediaType) -> Unit,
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
    val hairlineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.15f)

    Column(modifier = modifier.fillMaxWidth()) {
        StatsChartBlock(
            slices = chartSlices,
            totalCount = totalCount,
            centerLabel = if (totalCount == 1) "entry" else "entries",
            style = chartStyle,
            emptyMessage = "No entries recorded",
            modifier = Modifier.padding(16.dp)
        )

        if (typeStacks.isNotEmpty()) {
            HorizontalDivider(color = hairlineColor)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 6.dp)
            ) {
                Text(
                    text = "By type",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                typeStacks.forEach { stack ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectType(stack.mediaType) }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = stack.mediaType.icon(),
                            contentDescription = null,
                            tint = stack.mediaType.color(),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stack.mediaType.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(64.dp)
                        )
                        val stackSegments = remember(stack.segments, stack.totalCount) {
                            val total = stack.totalCount.coerceAtLeast(1).toFloat()
                            stack.segments.filter { it.count > 0 }.map { (it.count / total) to it.color }
                        }
                        StatProgressBar(
                            segments = stackSegments,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${stack.totalCount}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(28.dp)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Filter by ${stack.mediaType.displayName}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
