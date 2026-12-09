package app.lazydex.ui.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.UserStatus
import app.lazydex.ui.components.Badge
import app.lazydex.ui.components.BadgeGroup
import app.lazydex.ui.components.CoverImage
import app.lazydex.ui.settings.components.TextPreferenceWidget

private val HorizontalPadding = 24.dp
private val VerticalPadding = 16.dp
private val MediaCardWidth = 152.dp
private val MediaDetailsIconWidth = 16.dp
private const val COVER_ASPECT_RATIO = 3f / 4f
private const val SECONDARY_ALPHA = 0.78f

/**
 * 1:1 port of Komikku's `DuplicateMangaDialog` for LazyDex.
 * Shown when saving a new media item that matches an existing item in the dex.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateMediaDialog(
    targetTitle: String,
    duplicates: List<MediaItem>,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
    onOpenMedia: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    blurAdultCovers: Boolean = false,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val horizontalPadding = PaddingValues(horizontal = HorizontalPadding)
    val horizontalPaddingModifier = Modifier.padding(horizontalPadding)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(vertical = VerticalPadding)
                .verticalScroll(rememberScrollState())
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Possible duplicates",
                style = MaterialTheme.typography.headlineMedium,
                modifier = horizontalPaddingModifier.padding(top = 8.dp),
            )

            Text(
                text = targetTitle,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = horizontalPaddingModifier,
            )

            Text(
                text = "You already have similar titles in your dex.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = horizontalPaddingModifier,
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                modifier = Modifier
                    .height(getMaximumMediaCardHeight(duplicates))
                    .fillMaxWidth(),
                contentPadding = horizontalPadding,
            ) {
                items(
                    items = duplicates,
                    key = { it.id },
                ) { item ->
                    DuplicateMediaListItem(
                        item = item,
                        isObscured = item.isAdult && blurAdultCovers,
                        onOpenMedia = { onOpenMedia(item) },
                    )
                }
            }

            Column(modifier = horizontalPaddingModifier) {
                HorizontalDivider()

                TextPreferenceWidget(
                    title = "Add anyway",
                    icon = Icons.Outlined.Add,
                    onClick = {
                        onDismissRequest()
                        onConfirm()
                    },
                    modifier = Modifier.clip(CircleShape),
                )
            }

            OutlinedButton(
                onClick = onDismissRequest,
                modifier = horizontalPaddingModifier
                    .padding(bottom = 8.dp)
                    .heightIn(min = 48.dp)
                    .fillMaxWidth(),
            ) {
                Text(
                    modifier = Modifier.padding(vertical = 4.dp),
                    text = "Cancel",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun DuplicateMediaListItem(
    item: MediaItem,
    isObscured: Boolean,
    onOpenMedia: () -> Unit,
) {
    val progressBadgeText = remember(item.currentProgress, item.totalItems) {
        if (item.totalItems != null) {
            "${item.currentProgress} / ${item.totalItems}"
        } else {
            "${item.currentProgress}"
        }
    }
    val typeLabel = remember(item.mediaType, item.format) {
        item.format.ifBlank { item.mediaType.displayName }.uppercase()
    }

    Column(
        modifier = Modifier
            .width(MediaCardWidth)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onOpenMedia)
            .padding(8.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            CoverImage(
                coverImagePath = item.coverImagePath,
                coverImageUrl = item.coverImageUrl,
                title = item.title,
                isObscured = isObscured,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(COVER_ASPECT_RATIO),
            )
            BadgeGroup(
                modifier = Modifier
                    .padding(4.dp)
                    .align(Alignment.TopStart),
            ) {
                Badge(
                    color = MaterialTheme.colorScheme.secondary,
                    textColor = MaterialTheme.colorScheme.onSecondary,
                    text = progressBadgeText,
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            overflow = TextOverflow.Ellipsis,
            maxLines = 2,
        )

        if (item.author.isNotBlank()) {
            MediaDetailRow(
                text = item.author,
                iconImageVector = Icons.Filled.PersonOutline,
                maxLines = 2,
            )
        }

        MediaDetailRow(
            text = item.userStatus.displayName,
            iconImageVector = when (item.userStatus) {
                UserStatus.CURRENT -> Icons.Outlined.PlayArrow
                UserStatus.PLANNING -> Icons.Outlined.Schedule
                UserStatus.COMPLETED -> Icons.Outlined.DoneAll
                UserStatus.PAUSED -> Icons.Outlined.Pause
                UserStatus.DROPPED -> Icons.Outlined.Close
                UserStatus.REPEATING -> Icons.Outlined.Replay
            },
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MediaDetailRow(
    text: String,
    iconImageVector: ImageVector,
    maxLines: Int = 1,
) {
    Row(
        modifier = Modifier
            .alpha(SECONDARY_ALPHA)
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = iconImageVector,
            contentDescription = null,
            modifier = Modifier.size(MediaDetailsIconWidth),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            overflow = TextOverflow.Ellipsis,
            maxLines = maxLines,
        )
    }
}

@Composable
private fun getMaximumMediaCardHeight(duplicates: List<MediaItem>): Dp {
    val density = LocalDensity.current
    val typography = MaterialTheme.typography
    val textMeasurer = rememberTextMeasurer()

    val smallPadding = with(density) { 8.dp.roundToPx() }
    val extraSmallPadding = with(density) { 4.dp.roundToPx() }
    val width = with(density) { MediaCardWidth.roundToPx() - (2 * smallPadding) }
    val iconWidth = with(density) { MediaDetailsIconWidth.roundToPx() }

    val coverHeight = width / COVER_ASPECT_RATIO
    val constraints = Constraints(maxWidth = width)
    val detailsConstraints = Constraints(maxWidth = width - iconWidth - extraSmallPadding)

    return remember(
        duplicates,
        density,
        typography,
        textMeasurer,
        smallPadding,
        extraSmallPadding,
        coverHeight,
        constraints,
        detailsConstraints,
    ) {
        duplicates.maxOfOrNull { item ->
            calculateMediaCardHeight(
                item = item,
                density = density,
                typography = typography,
                textMeasurer = textMeasurer,
                smallPadding = smallPadding,
                extraSmallPadding = extraSmallPadding,
                coverHeight = coverHeight,
                constraints = constraints,
                detailsConstraints = detailsConstraints,
            )
        } ?: 0.dp
    }
}

private fun calculateMediaCardHeight(
    item: MediaItem,
    density: Density,
    typography: Typography,
    textMeasurer: TextMeasurer,
    smallPadding: Int,
    extraSmallPadding: Int,
    coverHeight: Float,
    constraints: Constraints,
    detailsConstraints: Constraints,
): Dp {
    val titleHeight = textMeasurer.measureHeight(item.title, typography.titleSmall, 2, constraints)
    val authorHeight = if (item.author.isNotBlank()) {
        textMeasurer.measureHeight(item.author, typography.bodySmall, 2, detailsConstraints)
    } else {
        0
    }
    val statusHeight = textMeasurer.measureHeight(item.userStatus.displayName, typography.bodySmall, 1, detailsConstraints)
    val typeHeight = textMeasurer.measureHeight("MANGA", typography.labelSmall, 1, constraints)

    val totalHeight = coverHeight + titleHeight + authorHeight + statusHeight + typeHeight
    return with(density) { ((2 * smallPadding) + totalHeight + (5 * extraSmallPadding)).toDp() }
}

private fun TextMeasurer.measureHeight(
    text: String,
    style: TextStyle,
    maxLines: Int,
    constraints: Constraints,
): Int = measure(
    text = text,
    style = style,
    overflow = TextOverflow.Ellipsis,
    maxLines = maxLines,
    constraints = constraints,
).size.height
