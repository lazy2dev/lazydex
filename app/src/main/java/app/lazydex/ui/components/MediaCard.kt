@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.lazydex.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.SentimentNeutral
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.data.local.ListVariant
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.UserStatus
import app.lazydex.util.formatRelativeTime
import app.lazydex.ui.theme.StatusCompleted
import app.lazydex.ui.theme.StatusDropped
import app.lazydex.ui.theme.StatusOnHold
import app.lazydex.ui.theme.getRatingColor

@Immutable
data class MediaCardUiState(
    val id: String,
    val title: String,
    val formatName: String,
    val coverPath: String,
    val coverUrl: String?,
    val progress: Double,
    val progressTotal: Double?,
    val secondaryProgress: Double,
    val secondaryProgressTotal: Double?,
    val hasSecondaryProgress: Boolean,
    val isDirtyLocal: Boolean = false,
    val scoreRaw: Int? = null,
    val userStatus: UserStatus = UserStatus.PLANNING,
    val averageScore: Int? = null,
    val lastUpdated: Long = 0L,
    val mediaType: MediaType = MediaType.NOVEL,
)

fun MediaItem.toMediaCardUiState(
    formatName: String? = null,
    hasSecondaryProgress: Boolean? = null,
    isDirtyLocal: Boolean = false,
): MediaCardUiState {
    val resolvedFormat = resolveFormatName(
        typeId = typeId,
        extraFormat = format,
        mediaType = mediaType,
        customFormat = formatName,
        countryOfOrigin = countryOfOrigin,
    )
    val resolvedSecondary = resolveHasSecondaryProgress(
        typeId = typeId,
        secondaryProgress = secondaryProgress,
        secondaryProgressTotal = secondaryProgressTotal,
        hasSecondaryOverride = hasSecondaryProgress,
    )
    val calcScoreRaw = rating?.let { (it * 20).toInt() }
    val displayProgress = if (progress > 0.0) progress else currentProgress.toDouble()
    val displayProgressTotal = progressTotal ?: totalItems?.toDouble()
    return MediaCardUiState(
        id = id,
        title = title,
        formatName = resolvedFormat,
        coverPath = coverImagePath,
        coverUrl = coverImageUrl,
        progress = displayProgress,
        progressTotal = displayProgressTotal,
        secondaryProgress = secondaryProgress,
        secondaryProgressTotal = secondaryProgressTotal,
        hasSecondaryProgress = resolvedSecondary,
        isDirtyLocal = isDirtyLocal,
        scoreRaw = calcScoreRaw,
        userStatus = userStatus,
        averageScore = averageScore,
        lastUpdated = lastUpdated,
        mediaType = mediaType,
    )
}

fun MediaCardUiState.toMediaItem(): MediaItem {
    val calcRating = scoreRaw?.let { it / 20.0 }
    val resolvedDomainFormat = when (formatName?.uppercase()) {
        "TV" -> "TV"
        "TV SHORT" -> "TV_SHORT"
        "MOVIE" -> "MOVIE"
        "SPECIAL" -> "SPECIAL"
        "OVA" -> "OVA"
        "ONA" -> "ONA"
        "LIGHT NOVEL" -> "LIGHT_NOVEL"
        "WEB NOVEL" -> "WEB_NOVEL"
        "ONE SHOT" -> "ONE_SHOT"
        "MANHWA" -> "MANHWA"
        "MANHUA" -> "MANHUA"
        "PC" -> "PC"
        "ANDROID" -> "ANDROID"
        "CONSOLE" -> "CONSOLE"
        "WEB" -> "WEB"
        "CROSS PLATFORM" -> "CROSS_PLATFORM"
        else -> when (mediaType) {
            MediaType.NOVEL -> "NOVEL"
            MediaType.MANGA -> "MANGA"
            MediaType.MOVIE -> "MOVIE"
            MediaType.TV, MediaType.ANIME -> "TV"
            MediaType.GAME -> "PC"
        }
    }
    return MediaItem(
        id = id,
        type = when (mediaType) {
            MediaType.NOVEL -> "NOVEL"
            MediaType.MANGA -> "MANGA"
            MediaType.ANIME, MediaType.MOVIE, MediaType.TV -> "ANIME"
            MediaType.GAME -> "GAME"
        },
        format = resolvedDomainFormat,
        countryOfOrigin = null,
        title = title,
        coverImagePath = coverPath,
        coverImageUrl = coverUrl,
        currentProgress = progress.toInt(),
        totalItems = progressTotal?.toInt(),
        progress = progress,
        progressTotal = progressTotal,
        secondaryProgress = secondaryProgress,
        secondaryProgressTotal = secondaryProgressTotal,
        userStatus = userStatus,
        rating = calcRating,
        averageScore = averageScore,
        lastUpdated = lastUpdated,
        dateAdded = lastUpdated
    )
}

fun resolveFormatName(
    typeId: String,
    extraFormat: String? = null,
    mediaType: MediaType? = null,
    customFormat: String? = null,
    countryOfOrigin: String? = null,
): String {
    if (!customFormat.isNullOrBlank()) return customFormat

    val isKorean = countryOfOrigin.equals("KR", ignoreCase = true)
    val isChinese = countryOfOrigin.equals("CN", ignoreCase = true) || countryOfOrigin.equals("TW", ignoreCase = true)

    val cleanExtra = extraFormat?.trim()?.takeIf { it.isNotEmpty() }

    if (cleanExtra != null) {
        return when (val upper = cleanExtra.uppercase()) {
            "TV" -> "TV"
            "TV_SHORT" -> "TV Short"
            "MOVIE" -> "Movie"
            "SPECIAL" -> "Special"
            "OVA" -> "OVA"
            "ONA" -> "ONA"
            "MUSIC" -> "Music"
            "MANGA" -> when {
                isKorean -> "Manhwa"
                isChinese -> "Manhua"
                else -> "Manga"
            }
            "MANHWA" -> "Manhwa"
            "MANHUA" -> "Manhua"
            "ONE_SHOT" -> "One Shot"
            "DOUJINSHI" -> "Doujinshi"
            "LIGHT_NOVEL", "LN" -> "Light Novel"
            "WEB_NOVEL", "WN" -> "Web Novel"
            "NOVEL" -> when {
                isKorean || isChinese -> "Web Novel"
                else -> "Light Novel"
            }
            "PC" -> "PC"
            "ANDROID" -> "Android"
            "CONSOLE" -> "Console"
            "CROSS_PLATFORM" -> "Cross Platform"
            "WEB" -> "Web"
            "ANIME" -> "TV"
            "GAME" -> "PC"
            else -> cleanExtra.replace('_', ' ').split(" ").joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
        }
    }

    return when (typeId.uppercase()) {
        "TYP_NOVEL_LN", "LIGHT_NOVEL" -> "Light Novel"
        "TYP_NOVEL_CN", "TYP_NOVEL_KR", "WEB_NOVEL" -> "Web Novel"
        "TYP_NOVEL", "NOVEL" -> when {
            isKorean || isChinese -> "Web Novel"
            else -> "Novel"
        }
        "TYP_MANHWA", "MANHWA" -> "Manhwa"
        "TYP_MANHUA", "MANHUA" -> "Manhua"
        "TYP_MANGA_JP", "TYP_MANGA", "MANGA" -> when {
            isKorean -> "Manhwa"
            isChinese -> "Manhua"
            else -> "Manga"
        }
        "TYP_ANIME_SERIES", "TV" -> "TV"
        "TYP_ANIME_MOVIE", "MOVIE" -> "Movie"
        "TYP_ANIME_OVA", "OVA" -> "OVA"
        "TYP_ANIME", "ANIME" -> "TV"
        "TYP_MOVIE" -> "Movie"
        "TYP_TV" -> "TV"
        "TYP_GAME", "GAME", "PC" -> "PC"
        else -> when (mediaType) {
            MediaType.ANIME -> "TV"
            MediaType.GAME -> "PC"
            MediaType.MANGA -> when {
                isKorean -> "Manhwa"
                isChinese -> "Manhua"
                else -> "Manga"
            }
            MediaType.NOVEL -> when {
                isKorean || isChinese -> "Web Novel"
                else -> "Novel"
            }
            MediaType.MOVIE -> "Movie"
            MediaType.TV -> "TV"
            null -> ""
        }
    }
}

fun resolveHasSecondaryProgress(
    typeId: String,
    secondaryProgress: Double = 0.0,
    secondaryProgressTotal: Double? = null,
    hasSecondaryOverride: Boolean? = null,
): Boolean {
    if (hasSecondaryOverride != null) return hasSecondaryOverride
    if (typeId.startsWith("typ_anime", ignoreCase = true) || typeId.equals("anime", ignoreCase = true)) {
        return false
    }
    if (secondaryProgress > 0.0 || (secondaryProgressTotal != null && secondaryProgressTotal > 0.0)) {
        return true
    }
    return when (typeId.lowercase()) {
        "typ_novel_ln", "typ_manga_jp", "typ_tv" -> true
        else -> false
    }
}

fun formatProgress(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        value.toString().removeSuffix(".0")
    }
}

fun resolveUnitPrefix(mediaType: MediaType, isSecondary: Boolean = false): String {
    return if (isSecondary) {
        when (mediaType) {
            MediaType.TV, MediaType.ANIME -> "Season"
            MediaType.GAME -> "Part"
            else -> "Vol."
        }
    } else {
        when (mediaType) {
            MediaType.ANIME, MediaType.TV -> "Ep."
            MediaType.MOVIE -> "Min."
            MediaType.GAME -> "Hr."
            else -> "Ch."
        }
    }
}

internal fun MediaItem.resolvedProgress(): Double =
    if (progress > 0.0) progress else currentProgress.toDouble()

internal fun MediaItem.resolvedProgressTotal(): Double? =
    progressTotal ?: totalItems?.toDouble()

internal fun formatProgressFraction(
    progress: Double,
    total: Double?,
    isCompleted: Boolean = false,
): Float = when {
    isCompleted -> 1f
    total == null || total <= 0.0 -> 0f
    else -> (progress / total).toFloat().coerceIn(0f, 1f)
}

internal fun shouldShowProgressBar(
    total: Double?,
    isCompleted: Boolean = false,
): Boolean = (total != null && total > 0.0) || isCompleted

internal fun formatProgressText(
    progress: Double,
    total: Double?,
    prefix: String,
): String {
    val totalStr = total?.takeIf { it > 0.0 }?.let(::formatProgress) ?: "?"
    return "$prefix ${formatProgress(progress)} / $totalStr"
}

@Composable
private fun SelectionCheckmarkBadge(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    iconSize: Dp = 14.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "Selected",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun MediaTitleWithSync(
    title: String,
    isDirtyLocal: Boolean,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (isDirtyLocal) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.Sync,
                contentDescription = "Pending sync",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun CardStartBadges(
    item: MediaItem,
    showProgressBadge: Boolean,
    modifier: Modifier = Modifier,
    showScoreBadge: Boolean = false,
) {
    val displayProgress = item.resolvedProgress()
    val hasProgress = showProgressBadge && displayProgress > 0.0
    val rating = item.rating
    val hasScore = showScoreBadge && rating != null

    if (!hasProgress && !hasScore) return

    BadgeGroup(modifier = modifier) {
        if (hasProgress) {
            Badge(
                text = formatProgress(displayProgress),
                color = MaterialTheme.colorScheme.tertiary,
                textColor = MaterialTheme.colorScheme.onTertiary,
            )
        }
        if (hasScore) {
            Badge(
                text = "★ %.1f".format(rating),
                color = getRatingColor(rating),
                textColor = Color.White,
            )
        }
    }
}

@Composable
private fun CardEndBadges(
    statusColor: Color,
    showStatusBadge: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!showStatusBadge) return

    Box(
        modifier = modifier
            .padding(6.dp)
            .size(8.dp)
            .background(color = statusColor, shape = CircleShape)
    )
}

@Composable
fun MediaCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onIncrementProgress: ((String) -> Unit)? = null,
    onOpenProgressDialog: ((MediaItem) -> Unit)? = null,
    isSelected: Boolean = false,
    displayMode: LibraryDisplayMode? = null,
    listVariant: ListVariant = ListVariant.COMPACT,
    showProgressBadge: Boolean = true,
    showStatusBadge: Boolean = true,
    showScoreBadge: Boolean = true,
    formatName: String? = null,
    hasSecondaryProgress: Boolean? = null,
    isDirtyLocal: Boolean = false,
    blurAdultCovers: Boolean = false,
) {
    val effectiveMode = displayMode ?: LibraryDisplayMode.LIST
    val isAdultObscured = item.isAdult && blurAdultCovers
    val statusColor = item.userStatus.color()

    when (effectiveMode) {
        LibraryDisplayMode.LIST -> when (listVariant) {
            ListVariant.COMPACT -> CompactListMediaItem(
                item = item,
                onClick = onClick,
                modifier = modifier,
                onLongClick = onLongClick,
                isSelected = isSelected,
                showStatusBadge = showStatusBadge,
                showScoreBadge = showScoreBadge,
                formatName = formatName,
                hasSecondaryProgress = hasSecondaryProgress,
                isDirtyLocal = isDirtyLocal,
                blurAdultCovers = blurAdultCovers,
            )
            ListVariant.DETAILED -> DetailedListMediaItem(
                item = item,
                onClick = onClick,
                modifier = modifier,
                onLongClick = onLongClick,
                onIncrementProgress = onIncrementProgress,
                onOpenProgressDialog = onOpenProgressDialog,
                isSelected = isSelected,
                showStatusBadge = showStatusBadge,
                showScoreBadge = showScoreBadge,
                formatName = formatName,
                isDirtyLocal = isDirtyLocal,
                blurAdultCovers = blurAdultCovers,
            )
        }

        LibraryDisplayMode.COMPACT_GRID, LibraryDisplayMode.COVER_ONLY_GRID -> {
            MediaCompactGridItem(
                item = item,
                title = item.title.takeIf { effectiveMode == LibraryDisplayMode.COMPACT_GRID },
                isSelected = isSelected,
                isAdultObscured = isAdultObscured,
                statusColor = statusColor,
                showProgressBadge = showProgressBadge,
                showStatusBadge = showStatusBadge,
                showScoreBadge = showScoreBadge,
                onClick = onClick,
                onLongClick = onLongClick,
                modifier = modifier,
            )
        }

        LibraryDisplayMode.COMFORTABLE_GRID, LibraryDisplayMode.PANORAMA_COMFORTABLE_GRID -> {
            MediaComfortableGridItem(
                item = item,
                isPanorama = effectiveMode == LibraryDisplayMode.PANORAMA_COMFORTABLE_GRID,
                isSelected = isSelected,
                isAdultObscured = isAdultObscured,
                statusColor = statusColor,
                showProgressBadge = showProgressBadge,
                showStatusBadge = showStatusBadge,
                showScoreBadge = showScoreBadge,
                onClick = onClick,
                onLongClick = onLongClick,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun MediaGridCover(
    item: MediaItem,
    aspectRatio: Float,
    isSelected: Boolean,
    isAdultObscured: Boolean,
    statusColor: Color,
    showProgressBadge: Boolean,
    showStatusBadge: Boolean,
    showScoreBadge: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio),
    ) {
        CoverImage(
            coverImagePath = item.coverImagePath,
            title = item.title,
            coverImageUrl = item.coverImageUrl,
            shape = RoundedCornerShape(4.dp),
            isObscured = isAdultObscured,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { if (isSelected) alpha = 0.76f },
        )
        content()
        GridCoverOverlays(
            item = item,
            isSelected = isSelected,
            statusColor = statusColor,
            showProgressBadge = showProgressBadge,
            showStatusBadge = showStatusBadge,
            showScoreBadge = showScoreBadge,
        )
    }
}

@Composable
private fun MediaCompactGridItem(
    item: MediaItem,
    title: String?,
    isSelected: Boolean,
    isAdultObscured: Boolean,
    statusColor: Color,
    showProgressBadge: Boolean,
    showStatusBadge: Boolean,
    showScoreBadge: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    GridItemSelectable(
        isSelected = isSelected,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
    ) {
        MediaGridCover(
            item = item,
            aspectRatio = 2f / 3f,
            isSelected = isSelected,
            isAdultObscured = isAdultObscured,
            statusColor = statusColor,
            showProgressBadge = showProgressBadge,
            showStatusBadge = showStatusBadge,
            showScoreBadge = showScoreBadge,
        ) {
            if (title != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.scrim.copy(alpha = 0.75f),
                                )
                            )
                        )
                        .fillMaxHeight(0.33f)
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                )
                Text(
                    text = title,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = Color.White,
                        shadow = Shadow(
                            color = Color.Black,
                            blurRadius = 4f,
                        ),
                    ),
                )
            }
        }
    }
}

@Composable
private fun MediaComfortableGridItem(
    item: MediaItem,
    isPanorama: Boolean,
    isSelected: Boolean,
    isAdultObscured: Boolean,
    statusColor: Color,
    showProgressBadge: Boolean,
    showStatusBadge: Boolean,
    showScoreBadge: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    GridItemSelectable(
        isSelected = isSelected,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
    ) {
        Column {
            MediaGridCover(
                item = item,
                aspectRatio = if (isPanorama) (3f / 2f) else (2f / 3f),
                isSelected = isSelected,
                isAdultObscured = isAdultObscured,
                statusColor = statusColor,
                showProgressBadge = showProgressBadge,
                showStatusBadge = showStatusBadge,
                showScoreBadge = showScoreBadge,
            )
            Text(
                text = item.title,
                modifier = Modifier.padding(4.dp),
                minLines = if (isPanorama) 1 else 2,
                maxLines = if (isPanorama) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

@Composable
private fun GridItemSelectable(
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val selectionColor = MaterialTheme.colorScheme.secondary
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .drawBehind { if (isSelected) drawRect(color = selectionColor) }
            .padding(4.dp),
    ) {
        val contentColor = if (isSelected) {
            MaterialTheme.colorScheme.onSecondary
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

@Composable
private fun BoxScope.GridCoverOverlays(
    item: MediaItem,
    isSelected: Boolean,
    statusColor: Color,
    showProgressBadge: Boolean,
    showStatusBadge: Boolean,
    showScoreBadge: Boolean,
) {
    CardStartBadges(
        item = item,
        showProgressBadge = showProgressBadge,
        showScoreBadge = showScoreBadge,
        modifier = Modifier
            .padding(4.dp)
            .align(Alignment.TopStart),
    )

    if (isSelected) {
        SelectionCheckmarkBadge(
            size = 20.dp,
            iconSize = 14.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
        )
    } else {
        CardEndBadges(
            statusColor = statusColor,
            showStatusBadge = showStatusBadge,
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}

@Composable
private fun CompactListMediaItem(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean = false,
    showStatusBadge: Boolean = true,
    showScoreBadge: Boolean = true,
    formatName: String? = null,
    hasSecondaryProgress: Boolean? = null,
    isDirtyLocal: Boolean = false,
    blurAdultCovers: Boolean = false,
) {
    val isAdultObscured = item.isAdult && blurAdultCovers
    val statusColor = item.userStatus.color()
    val relativeTime = remember(item.lastUpdated) { formatRelativeTime(item.lastUpdated) }
    val resolvedFormat = remember(item.typeId, item.format, item.mediaType, item.countryOfOrigin, formatName) {
        resolveFormatName(
            typeId = item.typeId,
            extraFormat = item.format,
            mediaType = item.mediaType,
            customFormat = formatName,
            countryOfOrigin = item.countryOfOrigin,
        )
    }
    val resolvedHasSecondary = remember(item.typeId, item.secondaryProgress, item.secondaryProgressTotal, hasSecondaryProgress) {
        resolveHasSecondaryProgress(
            typeId = item.typeId,
            secondaryProgress = item.secondaryProgress,
            secondaryProgressTotal = item.secondaryProgressTotal,
            hasSecondaryOverride = hasSecondaryProgress,
        )
    }
    val displayProgress = item.resolvedProgress()
    val displayProgressTotal = item.resolvedProgressTotal()
    val primaryUnitPrefix = remember(item.mediaType) { resolveUnitPrefix(item.mediaType, isSecondary = false) }
    val secondaryUnitPrefix = remember(item.mediaType) { resolveUnitPrefix(item.mediaType, isSecondary = true) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            CoverImage(
                coverImagePath = item.coverImagePath,
                title = item.title,
                coverImageUrl = item.coverImageUrl,
                shape = RoundedCornerShape(4.dp),
                isObscured = isAdultObscured,
                modifier = Modifier
                    .size(width = 54.dp, height = 78.dp)
                    .graphicsLayer { if (isSelected) alpha = 0.76f },
            )
            if (isSelected) {
                SelectionCheckmarkBadge(
                    size = 18.dp,
                    iconSize = 12.dp,
                    modifier = Modifier.padding(2.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 78.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MediaTitleWithSync(
                    title = item.title,
                    isDirtyLocal = isDirtyLocal,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (relativeTime != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = relativeTime,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (resolvedFormat.isNotBlank()) {
                    Badge(
                        text = resolvedFormat,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = RoundedCornerShape(4.dp),
                    )
                }
                if (showStatusBadge) {
                    Badge(
                        text = item.userStatus.displayName,
                        color = statusColor.copy(alpha = 0.15f),
                        textColor = statusColor,
                        shape = RoundedCornerShape(4.dp),
                    )
                }
                val rating = item.rating
                if (showScoreBadge && rating != null) {
                    Badge(
                        text = "%.1f".format(rating),
                        color = getRatingColor(rating).copy(alpha = 0.15f),
                        textColor = getRatingColor(rating),
                        shape = RoundedCornerShape(4.dp),
                    )
                }
            }

            Text(
                text = formatProgressText(displayProgress, displayProgressTotal, primaryUnitPrefix),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(vertical = 2.dp),
            )

            if (resolvedHasSecondary) {
                Text(
                    text = formatProgressText(item.secondaryProgress, item.secondaryProgressTotal, secondaryUnitPrefix),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun DetailedListMediaItem(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onIncrementProgress: ((String) -> Unit)? = null,
    onOpenProgressDialog: ((MediaItem) -> Unit)? = null,
    isSelected: Boolean = false,
    showStatusBadge: Boolean = true,
    showScoreBadge: Boolean = true,
    formatName: String? = null,
    isDirtyLocal: Boolean = false,
    blurAdultCovers: Boolean = false,
) {
    val resolvedFormat = remember(item.typeId, item.format, item.mediaType, item.countryOfOrigin, formatName) {
        resolveFormatName(
            typeId = item.typeId,
            extraFormat = item.format,
            mediaType = item.mediaType,
            customFormat = formatName,
            countryOfOrigin = item.countryOfOrigin,
        )
    }
    val isAdultObscured = item.isAdult && blurAdultCovers
    val displayProgress = item.resolvedProgress()
    val displayProgressTotal = item.resolvedProgressTotal()
    val isCompleted = (item.userStatus == UserStatus.COMPLETED) ||
        (displayProgressTotal != null && displayProgressTotal > 0.0 && displayProgress >= displayProgressTotal)
    val primaryUnitPrefix = remember(item.mediaType) { resolveUnitPrefix(item.mediaType, isSecondary = false) }
    val statusColor = item.userStatus.color()

    val rating = item.rating
    val avgScore = item.averageScore

    val cardShape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 14.dp, bottomEnd = 14.dp)
    val coverShape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 0.dp, bottomEnd = 0.dp)

    // 1-pass flush layout (replaces IntrinsicSize.Min double measure): Surface drives height,
    // cover Box uses matchParentSize() so it always stays flush even at large font scales.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(cardShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 14.dp, bottomEnd = 14.dp),
            color = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.15f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 104.dp)
                .padding(start = 72.dp)
                .zIndex(0f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 8.dp, end = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 88.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    MediaTitleWithSync(
                        title = item.title,
                        isDirtyLocal = isDirtyLocal,
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (resolvedFormat.isNotBlank()) {
                            Text(
                                text = resolvedFormat,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (showScoreBadge && avgScore != null) {
                            val (smileyIcon, smileyColor) = when {
                                avgScore >= 75 -> Icons.Outlined.SentimentSatisfied to StatusCompleted
                                avgScore >= 60 -> Icons.Outlined.SentimentNeutral to StatusOnHold
                                else -> Icons.Outlined.SentimentDissatisfied to StatusDropped
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = smileyIcon,
                                    contentDescription = null,
                                    tint = smileyColor,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "$avgScore%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (showScoreBadge) {
                                    val scoreText = if (rating != null) {
                                        "Score: ${"%.1f".format(rating)}"
                                    } else {
                                        "Score: ?"
                                    }
                                    Text(
                                        text = scoreText,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                if (showStatusBadge) {
                                    Text(
                                        text = item.userStatus.displayName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = statusColor,
                                    )
                                }
                            }

                            Text(
                                text = formatProgressText(displayProgress, displayProgressTotal, primaryUnitPrefix),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (shouldShowProgressBar(displayProgressTotal, isCompleted)) {
                            val progressFraction = formatProgressFraction(displayProgress, displayProgressTotal, isCompleted)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            ) {
                                if (progressFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(progressFraction)
                                            .fillMaxHeight()
                                            .background(if (isCompleted) StatusCompleted else MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isCompleted && onIncrementProgress != null) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = { onIncrementProgress(item.id) },
                                onLongClick = { onOpenProgressDialog?.invoke(item) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increment progress",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .zIndex(1f),
        ) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .fillMaxHeight()
                    .align(Alignment.CenterStart)
                    .shadow(3.dp, coverShape),
            ) {
                CoverImage(
                    coverImagePath = item.coverImagePath,
                    title = item.title,
                    coverImageUrl = item.coverImageUrl,
                    shape = coverShape,
                    isObscured = isAdultObscured,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { if (isSelected) alpha = 0.76f },
                )
                if (isSelected) {
                    SelectionCheckmarkBadge(
                        size = 20.dp,
                        iconSize = 13.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp),
                    )
                }
            }
        }
    }
}
