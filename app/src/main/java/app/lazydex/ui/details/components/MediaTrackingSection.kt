package app.lazydex.ui.details.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.UserStatus
import app.lazydex.util.formatDate
import java.util.Locale

@Composable
fun MediaTrackingSection(
    mediaType: MediaType,
    userStatus: UserStatus,
    currentProgress: Int,
    totalItems: Int?,
    rating: Double?,
    startDate: Long?,
    endDate: Long?,
    hasSecondaryProgress: Boolean,
    secondaryProgress: String,
    secondaryProgressTotal: String,
    notes: String,
    onStatusClick: () -> Unit,
    onProgressClick: () -> Unit,
    onScoreClick: () -> Unit,
    onStartDateClick: () -> Unit,
    onEndDateClick: () -> Unit,
    onNotesClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryUnitName: String? = null,
    repeatCount: Int = 0,
    isEditing: Boolean = false,
) {
    val unitLabel = when (mediaType) {
        MediaType.MANGA, MediaType.NOVEL -> "Ch."
        MediaType.ANIME, MediaType.TV -> "Ep."
        MediaType.GAME -> "Hrs"
        MediaType.MOVIE -> "Part"
    }

    val progressDisplay = if (totalItems != null && totalItems > 0) {
        "$unitLabel $currentProgress / $totalItems"
    } else {
        "$unitLabel $currentProgress"
    }

    val volumeSubtext = if (hasSecondaryProgress && (secondaryProgress.isNotEmpty() && secondaryProgress != "0" || secondaryProgressTotal.isNotEmpty())) {
        val unit = secondaryUnitName ?: "Vol."
        if (secondaryProgressTotal.isNotEmpty()) {
            "$unit ${secondaryProgress.ifEmpty { "0" }} / $secondaryProgressTotal"
        } else {
            "$unit ${secondaryProgress.ifEmpty { "0" }}"
        }
    } else null

    val scoreDisplay = rating?.let {
        String.format(Locale.US, "%.1f ★", it)
    }

    Column(modifier = modifier.fillMaxWidth().alpha(if (isEditing) 0.65f else 1f)) {
        // Section Header (Komikku ChapterHeader style)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Tracking & Progress",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        // 3:2 Matrix Card (Komikku TrackInfoDialogHome style)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Column {
                // Row 1: Status | Progress | Score
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    TrackMatrixCell(
                        label = "STATUS",
                        value = userStatus.displayName,
                        onClick = onStatusClick,
                        enabled = !isEditing,
                        modifier = Modifier.weight(1f),
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    TrackMatrixCell(
                        label = "PROGRESS",
                        value = progressDisplay,
                        subValue = volumeSubtext,
                        onClick = onProgressClick,
                        enabled = !isEditing,
                        modifier = Modifier.weight(1f),
                        badge = if (repeatCount > 0) {
                            {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(end = 4.dp, top = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Repeat,
                                        contentDescription = "Repeated $repeatCount times",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    if (repeatCount > 1) {
                                        Text(
                                            text = "${repeatCount}x",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        } else null,
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    TrackMatrixCell(
                        label = "SCORE",
                        value = scoreDisplay,
                        placeholder = "—",
                        onClick = onScoreClick,
                        enabled = !isEditing,
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // Row 2: Started date | Finished date (50% / 50% restored)
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    TrackMatrixCell(
                        label = "STARTED",
                        value = startDate?.let { formatTrackDate(it) },
                        placeholder = "—",
                        onClick = onStartDateClick,
                        enabled = !isEditing,
                        modifier = Modifier.weight(1f),
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    TrackMatrixCell(
                        label = "FINISHED",
                        value = endDate?.let { formatTrackDate(it) },
                        placeholder = "—",
                        onClick = onEndDateClick,
                        enabled = !isEditing,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Personal Notes Section (Matching Matrix Card 1:1 + Komikku MangaNotesSection pattern)
        if (notes.isBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isEditing, onClick = onNotesClick),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "NOTES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Tap to write personal notes...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                    )
                }
            }
        } else {
            val parsedNotes = remember(notes) { parseNotesAnnotatedString(notes) }
            val notesAlpha = remember { Animatable(1f) }
            var contentUpdatedOnce by remember { mutableStateOf(false) }

            LaunchedEffect(notes) {
                if (!contentUpdatedOnce) {
                    contentUpdatedOnce = true
                    return@LaunchedEffect
                }
                notesAlpha.snapTo(0f)
                notesAlpha.animateTo(1f, animationSpec = tween(durationMillis = 500))
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "NOTES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )

                    SelectionContainer {
                        Text(
                            text = parsedNotes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (contentUpdatedOnce) Modifier.animateContentSize() else Modifier)
                                .alpha(notesAlpha.value)
                                .padding(vertical = 2.dp),
                        )
                    }

                    TextButton(
                        onClick = onNotesClick,
                        enabled = !isEditing,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Edit notes")
                    }
                }
            }
        }
    }
}

@Composable
fun TrackMatrixCell(
    label: String,
    value: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String = "—",
    subValue: String? = null,
    badge: (@Composable BoxScope.() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 12.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (!value.isNullOrBlank()) value else placeholder,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (!value.isNullOrBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (!subValue.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subValue,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (badge != null) {
            badge()
        }
    }
}

internal fun formatTrackDate(epochMillis: Long): String = formatDate(epochMillis)
