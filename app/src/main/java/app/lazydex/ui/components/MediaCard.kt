@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.lazydex.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.UserStatus
import java.util.Locale

private val ProgressButtonSizeSmall = 28.dp
private val ProgressButtonSizeLarge = 32.dp
private val ProgressButtonIconSizeSmall = 16.dp
private val ProgressButtonIconSizeLarge = 18.dp
private val ProgressButtonGridPadding = 6.dp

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
        return when (cleanExtra.uppercase()) {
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

fun formatProgress(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        value.toString().removeSuffix(".0")
    }
}

internal fun MediaItem.resolvedProgress(): Double =
    if (progress > 0.0) progress else currentProgress.toDouble()

internal fun MediaItem.resolvedProgressTotal(): Double? =
    progressTotal ?: totalItems?.toDouble()

internal fun formatCompactProgressBadge(
    progress: Double,
    total: Double?,
): String {
    val safeProgress = progress.coerceAtLeast(0.0)
    val formatCompact: (Double) -> String = { v ->
        if (v % 1.0 == 0.0) {
            v.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", v).removeSuffix(".0")
        }
    }
    val progressStr = formatCompact(safeProgress)
    val totalStr = total?.takeIf { it > 0.0 }?.let(formatCompact)
    return if (totalStr != null) "$progressStr/$totalStr" else progressStr
}

internal fun hasDisplayableScore(rating: Double?): Boolean = rating != null && rating > 0.0

internal fun MediaItem.hasRemainingProgress(): Boolean {
    val total = resolvedProgressTotal()
    return total == null || total.isNaN() || total <= 0.0 || resolvedProgress() < total
}

@Composable
private fun Modifier.selectedRowBackground(isSelected: Boolean): Modifier {
    if (!isSelected) return this
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val color = MaterialTheme.colorScheme.secondary.copy(alpha = if (isDark) 0.16f else 0.22f)
    return drawBehind { drawRect(color) }
}

@Composable
private fun DexProgressButton(
    buttonSize: Dp,
    iconSize: Dp,
    onIncrement: () -> Unit,
    onOpenDialog: (() -> Unit)?,
    modifier: Modifier = Modifier,
    touchTargetSize: Dp = 48.dp,
) {
    Box(
        modifier = modifier
            .size(touchTargetSize)
            .clip(CircleShape)
            .combinedClickable(
                onClickLabel = "Increment progress",
                onLongClickLabel = if (onOpenDialog != null) "Edit progress" else null,
                onClick = onIncrement,
                onLongClick = onOpenDialog,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(buttonSize)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Increment progress",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(iconSize),
            )
        }
    }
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
fun MediaCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onIncrementProgress: ((String) -> Unit)? = null,
    onOpenProgressDialog: ((MediaItem) -> Unit)? = null,
    isSelected: Boolean = false,
    displayMode: LibraryDisplayMode? = null,
    showProgressBadge: Boolean = true,
    showStatusBadge: Boolean = true,
    showScoreBadge: Boolean = true,
    showFormatBadge: Boolean = false,
    showCountryBadge: Boolean = false,
    showQuickIncrementButton: Boolean = true,
    blurAdultCovers: Boolean = false,
) {
    val effectiveMode = displayMode ?: LibraryDisplayMode.LIST
    val isAdultObscured = item.isAdult && blurAdultCovers
    val resolvedFormat = remember(showFormatBadge, item.typeId, item.format, item.mediaType, item.countryOfOrigin) {
        if (showFormatBadge) {
            resolveFormatName(
                typeId = item.typeId,
                extraFormat = item.format,
                mediaType = item.mediaType,
                countryOfOrigin = item.countryOfOrigin,
            )
        } else {
            ""
        }
    }
    val resolvedCountryCode = remember(showCountryBadge, item.countryOfOrigin) {
        if (showCountryBadge) normalizeCountryBadge(item.countryOfOrigin) else null
    }
    val canIncrement = showQuickIncrementButton && item.hasRemainingProgress() && onIncrementProgress != null

    when (effectiveMode) {
        LibraryDisplayMode.LIST -> MediaListItem(
            item = item,
            onClick = onClick,
            modifier = modifier,
            onLongClick = onLongClick,
            onIncrementProgress = if (canIncrement) onIncrementProgress else null,
            onOpenProgressDialog = onOpenProgressDialog,
            isSelected = isSelected,
            isAdultObscured = isAdultObscured,
            showProgressBadge = showProgressBadge,
            showStatusBadge = showStatusBadge,
            showScoreBadge = showScoreBadge,
            formatLabel = resolvedFormat,
            countryCode = resolvedCountryCode,
        )

        LibraryDisplayMode.COMPACT_GRID, LibraryDisplayMode.COVER_ONLY_GRID -> {
            MediaCompactGridItem(
                item = item,
                title = item.title.takeIf { effectiveMode == LibraryDisplayMode.COMPACT_GRID },
                isSelected = isSelected,
                isAdultObscured = isAdultObscured,
                showProgressBadge = showProgressBadge,
                showStatusBadge = showStatusBadge,
                showScoreBadge = showScoreBadge,
                formatLabel = resolvedFormat,
                countryCode = resolvedCountryCode,
                onClick = onClick,
                onLongClick = onLongClick,
                onIncrementProgress = if (canIncrement) onIncrementProgress else null,
                onOpenProgressDialog = onOpenProgressDialog,
                modifier = modifier,
            )
        }

        LibraryDisplayMode.COMFORTABLE_GRID, LibraryDisplayMode.PANORAMA_COMFORTABLE_GRID -> {
            MediaComfortableGridItem(
                item = item,
                isPanorama = effectiveMode == LibraryDisplayMode.PANORAMA_COMFORTABLE_GRID,
                isSelected = isSelected,
                isAdultObscured = isAdultObscured,
                showProgressBadge = showProgressBadge,
                showStatusBadge = showStatusBadge,
                showScoreBadge = showScoreBadge,
                formatLabel = resolvedFormat,
                countryCode = resolvedCountryCode,
                onClick = onClick,
                onLongClick = onLongClick,
                onIncrementProgress = if (canIncrement) onIncrementProgress else null,
                onOpenProgressDialog = onOpenProgressDialog,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun MediaListItem(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onIncrementProgress: ((String) -> Unit)? = null,
    onOpenProgressDialog: ((MediaItem) -> Unit)? = null,
    isSelected: Boolean = false,
    isAdultObscured: Boolean = false,
    showProgressBadge: Boolean = true,
    showStatusBadge: Boolean = true,
    showScoreBadge: Boolean = true,
    formatLabel: String = "",
    countryCode: String? = null,
) {
    val displayProgress = item.resolvedProgress()
    val displayProgressTotal = item.resolvedProgressTotal()
    val rating = item.rating
    val hasProgress = showProgressBadge && displayProgress > 0.0
    val hasScore = showScoreBadge && hasDisplayableScore(rating)
    val hasFormat = formatLabel.isNotBlank()
    val hasCountry = countryCode != null
    val hasAnyBadge = hasProgress || hasScore || showStatusBadge || hasFormat || hasCountry
    val showIncrementButton = onIncrementProgress != null
    val coverRequestSizePx = with(LocalDensity.current) { 40.dp.roundToPx() }

    // Row end padding adjusts by 10.dp when the 48.dp touch box wraps the 28.dp visual button
    // so visual right margin aligns at 16.dp and row height stays locked at 56.dp.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectedRowBackground(isSelected)
            .heightIn(min = 56.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(
                start = 16.dp,
                end = if (showIncrementButton) 6.dp else 16.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.TopEnd,
        ) {
            CoverImage(
                coverImagePath = item.coverImagePath,
                title = item.title,
                coverImageUrl = item.coverImageUrl,
                shape = RoundedCornerShape(4.dp),
                isObscured = isAdultObscured,
                requestSizePx = coverRequestSizePx,
                modifier = Modifier
                    .size(40.dp)
                    .graphicsLayer { if (isSelected) alpha = 0.76f },
            )
            if (isSelected) {
                SelectionCheckmarkBadge(
                    size = 16.dp,
                    iconSize = 11.dp,
                    modifier = Modifier.padding(2.dp),
                )
            }
        }

        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = if (hasAnyBadge || showIncrementButton) 8.dp else 0.dp, top = 8.dp, bottom = 8.dp),
        )

        if (hasAnyBadge) {
            BadgeGroup(
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                if (hasProgress) {
                    ProgressBadge(text = formatCompactProgressBadge(displayProgress, displayProgressTotal))
                }
                if (hasScore && rating != null) {
                    ScoreBadge(rating = rating)
                }
                if (showStatusBadge) {
                    StatusBadge(status = item.userStatus)
                }
                if (hasFormat) {
                    FormatBadge(label = formatLabel)
                }
                if (hasFormat && hasCountry) {
                    BadgeDivider()
                }
                if (hasCountry && countryCode != null) {
                    CountryBadge(countryCode = countryCode)
                }
            }
        }

        if (showIncrementButton) {
            DexProgressButton(
                buttonSize = ProgressButtonSizeSmall,
                iconSize = ProgressButtonIconSizeSmall,
                onIncrement = { onIncrementProgress?.invoke(item.id) },
                onOpenDialog = onOpenProgressDialog?.let { callback -> { callback(item) } },
                modifier = Modifier.padding(vertical = 4.dp),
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
    showProgressBadge: Boolean,
    showStatusBadge: Boolean,
    showScoreBadge: Boolean,
    formatLabel: String,
    countryCode: String?,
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
            showProgressBadge = showProgressBadge,
            showStatusBadge = showStatusBadge,
            showScoreBadge = showScoreBadge,
            formatLabel = formatLabel,
            countryCode = countryCode,
        )
    }
}

@Composable
private fun MediaCompactGridItem(
    item: MediaItem,
    title: String?,
    isSelected: Boolean,
    isAdultObscured: Boolean,
    showProgressBadge: Boolean,
    showStatusBadge: Boolean,
    showScoreBadge: Boolean,
    formatLabel: String,
    countryCode: String?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onIncrementProgress: ((String) -> Unit)?,
    onOpenProgressDialog: ((MediaItem) -> Unit)?,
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
            showProgressBadge = showProgressBadge,
            showStatusBadge = showStatusBadge,
            showScoreBadge = showScoreBadge,
            formatLabel = formatLabel,
            countryCode = countryCode,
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
                Row(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = title,
                        modifier = Modifier
                            .weight(1f)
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
                    if (onIncrementProgress != null) {
                        DexProgressButton(
                            buttonSize = ProgressButtonSizeSmall,
                            iconSize = ProgressButtonIconSizeSmall,
                            touchTargetSize = ProgressButtonSizeSmall,
                            onIncrement = { onIncrementProgress(item.id) },
                            onOpenDialog = onOpenProgressDialog?.let { callback -> { callback(item) } },
                            modifier = Modifier.padding(
                                end = ProgressButtonGridPadding,
                                bottom = ProgressButtonGridPadding,
                            ),
                        )
                    }
                }
            } else if (onIncrementProgress != null) {
                DexProgressButton(
                    buttonSize = ProgressButtonSizeLarge,
                    iconSize = ProgressButtonIconSizeLarge,
                    touchTargetSize = ProgressButtonSizeLarge,
                    onIncrement = { onIncrementProgress(item.id) },
                    onOpenDialog = onOpenProgressDialog?.let { callback -> { callback(item) } },
                    modifier = Modifier
                        .padding(ProgressButtonGridPadding)
                        .align(Alignment.BottomEnd),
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
    showProgressBadge: Boolean,
    showStatusBadge: Boolean,
    showScoreBadge: Boolean,
    formatLabel: String,
    countryCode: String?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onIncrementProgress: ((String) -> Unit)?,
    onOpenProgressDialog: ((MediaItem) -> Unit)?,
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
                showProgressBadge = showProgressBadge,
                showStatusBadge = showStatusBadge,
                showScoreBadge = showScoreBadge,
                formatLabel = formatLabel,
                countryCode = countryCode,
            ) {
                if (onIncrementProgress != null) {
                    DexProgressButton(
                        buttonSize = ProgressButtonSizeLarge,
                        iconSize = ProgressButtonIconSizeLarge,
                        touchTargetSize = ProgressButtonSizeLarge,
                        onIncrement = { onIncrementProgress(item.id) },
                        onOpenDialog = onOpenProgressDialog?.let { callback -> { callback(item) } },
                        modifier = Modifier
                            .padding(ProgressButtonGridPadding)
                            .align(Alignment.BottomEnd),
                    )
                }
            }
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
    showProgressBadge: Boolean,
    showStatusBadge: Boolean,
    showScoreBadge: Boolean,
    formatLabel: String,
    countryCode: String?,
) {
    val displayProgress = item.resolvedProgress()
    val hasProgress = showProgressBadge && displayProgress > 0.0
    val rating = item.rating
    val hasScore = showScoreBadge && hasDisplayableScore(rating)
    val hasStartBadges = hasProgress || hasScore
    val hasFormat = formatLabel.isNotBlank()
    val hasCountry = countryCode != null
    val hasEndBadges = showStatusBadge || hasFormat || hasCountry

    if (!hasStartBadges && !isSelected && !hasEndBadges) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp)
            .align(Alignment.TopCenter),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (hasStartBadges) {
            BadgeGroup {
                if (hasProgress) {
                    ProgressBadge(text = formatProgress(displayProgress))
                }
                if (hasScore && rating != null) {
                    ScoreBadge(rating = rating)
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        if (isSelected) {
            SelectionCheckmarkBadge(
                size = 20.dp,
                iconSize = 14.dp,
                modifier = Modifier.padding(2.dp),
            )
        } else if (hasEndBadges) {
            BadgeGroup(
                modifier = Modifier.weight(1f, fill = false),
            ) {
                if (showStatusBadge) {
                    StatusBadge(status = item.userStatus)
                }
                if (hasFormat) {
                    FormatBadge(
                        label = formatLabel,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (hasFormat && hasCountry) {
                    BadgeDivider()
                }
                if (hasCountry && countryCode != null) {
                    CountryBadge(countryCode = countryCode)
                }
            }
        }
    }
}
