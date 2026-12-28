package app.lazydex.ui.dex.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.data.local.LibraryGroupMode
import app.lazydex.data.local.ListVariant
import app.lazydex.data.local.ThemePreferences

private const val SKELETON_PULSE_DURATION_MS = 800
private const val LIST_PLACEHOLDER_COUNT = 12
private const val GRID_PLACEHOLDER_COUNT = 30

/**
 * Dynamic pulsing skeleton matching [MediaCard] geometry across all 5 [LibraryDisplayMode]
 * values, both [ListVariant] values (`COMPACT`, `DETAILED`), `gridColumns`, `showTypeTabs`,
 * `groupMode`, and active [MaterialTheme.colorScheme] (light, dark, AMOLED, and 18 presets).
 *
 * Uses a single hoisted [rememberInfiniteTransition] applied through [graphicsLayer] so even
 * 10-column grids animate with zero per-frame recomposition.
 */
@Composable
fun DexSkeleton(
    displayMode: LibraryDisplayMode,
    listVariant: ListVariant,
    gridColumns: Int,
    showTypeTabs: Boolean,
    groupMode: LibraryGroupMode,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "DexSkeletonPulse")
    val alphaState = transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SKELETON_PULSE_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "DexSkeletonAlpha",
    )

    val layoutDirection = LocalLayoutDirection.current
    val bottomPadding = contentPadding.calculateBottomPadding()
    val blockColor = MaterialTheme.colorScheme.surfaceVariant
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHighest

    val pulseModifier = Modifier.graphicsLayer { alpha = alphaState.value }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(layoutDirection),
                end = contentPadding.calculateEndPadding(layoutDirection),
            )
            .semantics { contentDescription = "Loading library" },
    ) {
        if (showTypeTabs && groupMode != LibraryGroupMode.UNGROUPED) {
            SkeletonTabStrip(
                blockColor = blockColor,
                pulseModifier = pulseModifier,
            )
        }

        if (displayMode == LibraryDisplayMode.LIST) {
            LazyColumn(
                userScrollEnabled = false,
                contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp + bottomPadding),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(pulseModifier),
            ) {
                items(count = LIST_PLACEHOLDER_COUNT) {
                    if (listVariant == ListVariant.DETAILED) {
                        DetailedListSkeletonRow(
                            blockColor = blockColor,
                            cardColor = cardColor,
                        )
                    } else {
                        CompactListSkeletonRow(blockColor = blockColor)
                    }
                }
            }
        } else {
            val gridCells = when {
                gridColumns > 0 -> GridCells.Fixed(
                    gridColumns.coerceIn(1, ThemePreferences.MAX_GRID_COLUMNS),
                )
                displayMode == LibraryDisplayMode.PANORAMA_COMFORTABLE_GRID -> GridCells.Adaptive(minSize = 160.dp)
                else -> GridCells.Adaptive(minSize = 128.dp)
            }
            val aspectRatio = if (displayMode == LibraryDisplayMode.PANORAMA_COMFORTABLE_GRID) {
                3f / 2f
            } else {
                2f / 3f
            }
            val titleLines = when (displayMode) {
                LibraryDisplayMode.COMFORTABLE_GRID -> 2
                LibraryDisplayMode.PANORAMA_COMFORTABLE_GRID -> 1
                else -> 0
            }

            LazyVerticalGrid(
                columns = gridCells,
                userScrollEnabled = false,
                contentPadding = PaddingValues(
                    start = 8.dp,
                    top = 8.dp,
                    end = 8.dp,
                    bottom = 8.dp + bottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(pulseModifier),
            ) {
                items(count = GRID_PLACEHOLDER_COUNT) {
                    GridSkeletonCell(
                        aspectRatio = aspectRatio,
                        titleLines = titleLines,
                        blockColor = blockColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun SkeletonTabStrip(
    blockColor: Color,
    pulseModifier: Modifier,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 16.dp)
            .then(pulseModifier),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(52.dp, 64.dp, 48.dp, 58.dp).forEach { tabWidth ->
            Box(
                modifier = Modifier
                    .width(tabWidth)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(blockColor),
            )
        }
    }
    HorizontalDivider()
}

@Composable
private fun CompactListSkeletonRow(
    blockColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 54.dp, height = 78.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(blockColor),
        )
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(blockColor),
            )
        }
    }
}

@Composable
private fun DetailedListSkeletonRow(
    blockColor: Color,
    cardColor: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 72.dp)
                .clip(RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 14.dp, bottomEnd = 14.dp))
                .background(cardColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, top = 8.dp, end = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 88.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(blockColor),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .width(60.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(blockColor),
                        )
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(blockColor),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(blockColor),
                    )
                }
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(blockColor),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(72.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 0.dp, bottomEnd = 0.dp))
                .background(blockColor),
        )
    }
}

@Composable
private fun GridSkeletonCell(
    aspectRatio: Float,
    titleLines: Int,
    blockColor: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .clip(RoundedCornerShape(4.dp))
                .background(blockColor),
        )
        if (titleLines > 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
                if (titleLines >= 2) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(blockColor),
                    )
                }
            }
        }
    }
}
