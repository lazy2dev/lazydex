@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package app.lazydex.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.data.local.ListVariant
import app.lazydex.data.local.StatusShortcutMode
import app.lazydex.domain.model.SortDirection
import app.lazydex.domain.model.SortField
import app.lazydex.domain.model.StatusFilter
import app.lazydex.domain.model.TypeConfig
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private object SettingsItemsPaddings {
    val Horizontal = 24.dp
    val Vertical = 10.dp
}

@Composable
fun DexSettingsSheet(
    sheetState: SheetState,
    onDismissRequest: () -> Unit,
    selectedFormatId: String?,
    availableFormats: List<TypeConfig>,
    onSelectFormatId: (String?) -> Unit,
    selectedGenres: Set<String>,
    excludedGenres: Set<String> = emptySet(),
    availableGenres: List<String>,
    selectedTags: Set<String>,
    excludedTags: Set<String> = emptySet(),
    availableTags: List<String>,
    sortField: SortField,
    sortDirection: SortDirection,
    onSetGenreFilters: (Set<String>, Set<String>) -> Unit = { _, _ -> },
    onSetTagFilters: (Set<String>, Set<String>) -> Unit = { _, _ -> },
    onSelectSortField: (SortField) -> Unit,
    onSelectSortDirection: (SortDirection) -> Unit,
    displayMode: LibraryDisplayMode = LibraryDisplayMode.LIST,
    onSelectDisplayMode: (LibraryDisplayMode) -> Unit = {},
    listVariant: ListVariant = ListVariant.COMPACT,
    onSelectListVariant: (ListVariant) -> Unit = {},
    gridColumns: Int = 0,
    onSelectGridColumns: (Int) -> Unit = {},
    showProgressBadge: Boolean = true,
    onToggleProgressBadge: (Boolean) -> Unit = {},
    showStatusBadge: Boolean = true,
    onToggleStatusBadge: (Boolean) -> Unit = {},
    showScoreBadge: Boolean = true,
    onToggleScoreBadge: (Boolean) -> Unit = {},
    showTypeTabs: Boolean = true,
    onToggleShowTypeTabs: (Boolean) -> Unit = {},
    showItemCount: Boolean = false,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleShowItemCount: (Boolean) -> Unit = {},
    selectedStatus: StatusFilter = StatusFilter.ALL,
    perStatusCounts: Map<StatusFilter, Int> = emptyMap(),
    onSelectStatus: (StatusFilter) -> Unit = {},
    statusShortcutMode: StatusShortcutMode = StatusShortcutMode.SHEET_ONLY,
    onSelectStatusShortcutMode: (StatusShortcutMode) -> Unit = {},
    onNavigateToManageTypes: (() -> Unit)? = null,
) {
    val tabs = remember { listOf("Filter", "Sort", "Display") }
    val pagerState = rememberPagerState { tabs.size }
    val coroutineScope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            PrimaryTabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = MaterialTheme.colorScheme.surface,
                divider = {},
            ) {
                tabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(index)
                            }
                        },
                        text = {
                            Text(
                                text = tab,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (pagerState.currentPage == index) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider()

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = false,
                verticalAlignment = Alignment.Top,
            ) { page ->
                when (page) {
                    0 -> FilterPage(
                        selectedStatus = selectedStatus,
                        perStatusCounts = perStatusCounts,
                        onSelectStatus = onSelectStatus,
                        selectedFormatId = selectedFormatId,
                        availableFormats = availableFormats,
                        onSelectFormatId = onSelectFormatId,
                        selectedGenres = selectedGenres,
                        excludedGenres = excludedGenres,
                        availableGenres = availableGenres,
                        selectedTags = selectedTags,
                        excludedTags = excludedTags,
                        availableTags = availableTags,
                        onSetGenreFilters = onSetGenreFilters,
                        onSetTagFilters = onSetTagFilters,
                        onClearAll = onClearAll,
                    )
                    1 -> SortPage(
                        sortField = sortField,
                        sortDirection = sortDirection,
                        onSelectSortField = onSelectSortField,
                        onSelectSortDirection = onSelectSortDirection,
                    )
                    2 -> DisplayPage(
                        displayMode = displayMode,
                        onSelectDisplayMode = onSelectDisplayMode,
                        listVariant = listVariant,
                        onSelectListVariant = onSelectListVariant,
                        gridColumns = gridColumns,
                        onSelectGridColumns = onSelectGridColumns,
                        showProgressBadge = showProgressBadge,
                        onToggleProgressBadge = onToggleProgressBadge,
                        showStatusBadge = showStatusBadge,
                        onToggleStatusBadge = onToggleStatusBadge,
                        showScoreBadge = showScoreBadge,
                        onToggleScoreBadge = onToggleScoreBadge,
                        showTypeTabs = showTypeTabs,
                        onToggleShowTypeTabs = onToggleShowTypeTabs,
                        showItemCount = showItemCount,
                        onToggleShowItemCount = onToggleShowItemCount,
                        statusShortcutMode = statusShortcutMode,
                        onSelectStatusShortcutMode = onSelectStatusShortcutMode,
                        onNavigateToManageTypes = onNavigateToManageTypes?.let { navigate ->
                            {
                                onDismissRequest()
                                navigate()
                            }
                        },
                    )
                }
            }
        }
    }
}

private data class TriStateFilterDialogConfig(
    val title: String,
    val items: List<String>,
    val includedLower: Set<String>,
    val excludedLower: Set<String>,
    val onApply: (Set<String>, Set<String>) -> Unit,
)

@Composable
private fun FilterPage(
    selectedStatus: StatusFilter,
    perStatusCounts: Map<StatusFilter, Int>,
    onSelectStatus: (StatusFilter) -> Unit,
    selectedFormatId: String?,
    availableFormats: List<TypeConfig>,
    onSelectFormatId: (String?) -> Unit,
    selectedGenres: Set<String>,
    excludedGenres: Set<String>,
    availableGenres: List<String>,
    selectedTags: Set<String>,
    excludedTags: Set<String>,
    availableTags: List<String>,
    onSetGenreFilters: (Set<String>, Set<String>) -> Unit,
    onSetTagFilters: (Set<String>, Set<String>) -> Unit,
    onClearAll: () -> Unit,
) {
    var activeTriStateDialog by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        SettingsChipRow(title = "Status") {
            StatusFilter.entries.forEach { status ->
                val count = perStatusCounts[status] ?: 0
                val isSelected = selectedStatus == status
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectStatus(status) },
                    label = {
                        Text(
                            if (count > 0 || status == StatusFilter.ALL) {
                                "${status.displayName} ($count)"
                            } else {
                                status.displayName
                            }
                        )
                    }
                )
            }
        }

        // Formats if present for active type
        if (availableFormats.isNotEmpty()) {
            SettingsChipRow(title = "Format") {
                FilterChip(
                    selected = selectedFormatId == null,
                    onClick = { onSelectFormatId(null) },
                    label = { Text("All") }
                )
                availableFormats.forEach { format ->
                    val isSelected = selectedFormatId == format.id
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onSelectFormatId(if (isSelected) null else format.id)
                        },
                        label = { Text(format.name) }
                    )
                }
            }
        }

        // Genres summary row -> TriStateListDialog
        if (availableGenres.isNotEmpty()) {
            TriStateFilterRow(
                title = "Genres",
                includedCount = selectedGenres.size,
                excludedCount = excludedGenres.size,
                onClick = { activeTriStateDialog = "genres" },
            )
        }

        // Tags summary row -> TriStateListDialog
        if (availableTags.isNotEmpty()) {
            TriStateFilterRow(
                title = "Tags",
                includedCount = selectedTags.size,
                excludedCount = excludedTags.size,
                onClick = { activeTriStateDialog = "tags" },
            )
        }

        val dialogConfig = when (activeTriStateDialog) {
            "genres" -> TriStateFilterDialogConfig(
                title = "Genres",
                items = availableGenres,
                includedLower = selectedGenres,
                excludedLower = excludedGenres,
                onApply = onSetGenreFilters,
            )
            "tags" -> TriStateFilterDialogConfig(
                title = "Tags",
                items = availableTags,
                includedLower = selectedTags,
                excludedLower = excludedTags,
                onApply = onSetTagFilters,
            )
            else -> null
        }

        if (dialogConfig != null) {
            val initialChecked = remember(dialogConfig.items, dialogConfig.includedLower) {
                dialogConfig.items.filter { it.lowercase() in dialogConfig.includedLower }
            }
            val initialInversed = remember(dialogConfig.items, dialogConfig.excludedLower) {
                dialogConfig.items.filter { it.lowercase() in dialogConfig.excludedLower }
            }
            TriStateListDialog(
                title = dialogConfig.title,
                message = "Tap to cycle: Include / Exclude",
                items = dialogConfig.items,
                initialChecked = initialChecked,
                initialInversed = initialInversed,
                itemLabel = { it },
                onDismissRequest = { activeTriStateDialog = null },
                onValueChanged = { included, excluded ->
                    dialogConfig.onApply(
                        included.map { it.lowercase() }.toSet(),
                        excluded.map { it.lowercase() }.toSet(),
                    )
                    activeTriStateDialog = null
                },
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        TextButton(
            onClick = onClearAll,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SettingsItemsPaddings.Horizontal)
        ) {
            Text("Reset Filters")
        }
    }
}

@Composable
private fun SortPage(
    sortField: SortField,
    sortDirection: SortDirection,
    onSelectSortField: (SortField) -> Unit,
    onSelectSortDirection: (SortDirection) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        SortField.entries.forEach { field ->
            val isSelected = sortField == field
            if (field == SortField.RANDOM) {
                BaseSortItem(
                    label = field.displayName,
                    icon = Icons.Default.Refresh.takeIf { isSelected },
                    onClick = {
                        onSelectSortField(SortField.RANDOM)
                    }
                )
            } else {
                val sortDescending = if (isSelected) (sortDirection == SortDirection.DESCENDING) else null
                SortItem(
                    label = field.displayName,
                    sortDescending = sortDescending,
                    onClick = {
                        if (isSelected) {
                            val newDir = if (sortDirection == SortDirection.DESCENDING) {
                                SortDirection.ASCENDING
                            } else {
                                SortDirection.DESCENDING
                            }
                            onSelectSortDirection(newDir)
                        } else {
                            onSelectSortField(field)
                            val defaultDir = if (field == SortField.ALPHABETICAL) {
                                SortDirection.ASCENDING
                            } else {
                                SortDirection.DESCENDING
                            }
                            onSelectSortDirection(defaultDir)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DisplayPage(
    displayMode: LibraryDisplayMode,
    onSelectDisplayMode: (LibraryDisplayMode) -> Unit,
    listVariant: ListVariant = ListVariant.COMPACT,
    onSelectListVariant: (ListVariant) -> Unit = {},
    gridColumns: Int,
    onSelectGridColumns: (Int) -> Unit,
    showProgressBadge: Boolean,
    onToggleProgressBadge: (Boolean) -> Unit,
    showStatusBadge: Boolean,
    onToggleStatusBadge: (Boolean) -> Unit,
    showScoreBadge: Boolean,
    onToggleScoreBadge: (Boolean) -> Unit,
    showTypeTabs: Boolean,
    onToggleShowTypeTabs: (Boolean) -> Unit,
    showItemCount: Boolean,
    onToggleShowItemCount: (Boolean) -> Unit,
    statusShortcutMode: StatusShortcutMode,
    onSelectStatusShortcutMode: (StatusShortcutMode) -> Unit,
    onNavigateToManageTypes: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        SettingsChipRow(title = "List style") {
            FilterChip(
                selected = listVariant == ListVariant.COMPACT,
                onClick = { onSelectListVariant(ListVariant.COMPACT) },
                label = { Text("Compact") }
            )
            FilterChip(
                selected = listVariant == ListVariant.DETAILED,
                onClick = { onSelectListVariant(ListVariant.DETAILED) },
                label = { Text("Detailed") }
            )
        }

        HeadingItem(text = "Badges")
        CheckboxItem(
            label = "Progress badge",
            checked = showProgressBadge,
            onClick = { onToggleProgressBadge(!showProgressBadge) }
        )
        CheckboxItem(
            label = "Status badge",
            checked = showStatusBadge,
            onClick = { onToggleStatusBadge(!showStatusBadge) }
        )
        CheckboxItem(
            label = "Score badge",
            checked = showScoreBadge,
            onClick = { onToggleScoreBadge(!showScoreBadge) }
        )

        HeadingItem(text = "Tabs")
        CheckboxItem(
            label = "Show type tabs",
            checked = showTypeTabs,
            onClick = { onToggleShowTypeTabs(!showTypeTabs) }
        )
        CheckboxItem(
            label = "Show number of items",
            checked = showItemCount,
            onClick = { onToggleShowItemCount(!showItemCount) }
        )

        SettingsChipRow(title = "Status filter shortcut") {
            FilterChip(
                selected = statusShortcutMode == StatusShortcutMode.SHEET_ONLY,
                onClick = { onSelectStatusShortcutMode(StatusShortcutMode.SHEET_ONLY) },
                label = { Text("In Sheet") }
            )
            FilterChip(
                selected = statusShortcutMode == StatusShortcutMode.TOP_CHIP,
                onClick = { onSelectStatusShortcutMode(StatusShortcutMode.TOP_CHIP) },
                label = { Text("Top Chip") }
            )
            FilterChip(
                selected = statusShortcutMode == StatusShortcutMode.FLOATING_PILL,
                onClick = { onSelectStatusShortcutMode(StatusShortcutMode.FLOATING_PILL) },
                label = { Text("Floating") }
            )
        }

        if (onNavigateToManageTypes != null) {
            BaseSettingsItem(
                label = "Manage types",
                widget = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Label,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = onNavigateToManageTypes,
            )
        }
    }
}

@Composable
private fun SettingsChipRow(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable FlowRowScope.() -> Unit
) {
    Column(modifier = modifier) {
        HeadingItem(text = title)
        FlowRow(
            modifier = Modifier.padding(
                start = SettingsItemsPaddings.Horizontal,
                top = 0.dp,
                end = SettingsItemsPaddings.Horizontal,
                bottom = SettingsItemsPaddings.Vertical,
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun SliderItem(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = SettingsItemsPaddings.Horizontal,
                vertical = SettingsItemsPaddings.Vertical
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Pill(
                text = if (value == 0) "Auto" else value.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { newValue ->
                val rounded = newValue.roundToInt()
                if (rounded != value) {
                    onChange(rounded)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
            valueRange = 0f..10f,
            steps = 9,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun HeadingItem(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = SettingsItemsPaddings.Horizontal,
                vertical = SettingsItemsPaddings.Vertical
            ),
    )
}

@Composable
private fun BaseSettingsItem(
    label: String,
    widget: @Composable RowScope.() -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clickable(onClick = onClick)
            .fillMaxWidth()
            .padding(
                horizontal = SettingsItemsPaddings.Horizontal,
                vertical = SettingsItemsPaddings.Vertical
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        widget()
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CheckboxItem(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BaseSettingsItem(
        label = label,
        widget = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
            )
        },
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun BaseSortItem(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit
) {
    BaseSettingsItem(
        label = label,
        widget = {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Spacer(modifier = Modifier.size(24.dp))
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun SortItem(
    label: String,
    sortDescending: Boolean?,
    onClick: () -> Unit
) {
    val arrowIcon = when (sortDescending) {
        true -> Icons.Default.ArrowDownward
        false -> Icons.Default.ArrowUpward
        null -> null
    }
    BaseSortItem(
        label = label,
        icon = arrowIcon,
        onClick = onClick
    )
}

@Composable
private fun TriStateFilterRow(
    title: String,
    includedCount: Int,
    excludedCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = remember(includedCount, excludedCount) {
        buildList {
            if (includedCount > 0) add("+$includedCount included")
            if (excludedCount > 0) add("-$excludedCount excluded")
        }.joinToString(", ").ifEmpty { "Any" }
    }
    val hasActive = includedCount > 0 || excludedCount > 0

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                horizontal = SettingsItemsPaddings.Horizontal,
                vertical = 12.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall,
            color = if (hasActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
