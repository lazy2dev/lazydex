@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package app.lazydex.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.data.local.LibraryGroupMode
import app.lazydex.data.local.StatusShortcutMode
import app.lazydex.data.local.ThemePreferences
import app.lazydex.domain.model.SortDirection
import app.lazydex.domain.model.SortField
import app.lazydex.domain.model.StatusFilter
import app.lazydex.domain.model.TypeConfig
import java.util.Calendar
import kotlinx.coroutines.launch

@Composable
fun DexSettingsSheet(
    onDismissRequest: () -> Unit,
    selectedFormatId: String?,
    availableFormats: List<TypeConfig>,
    onSelectFormatId: (String?) -> Unit,
    selectedGenres: Set<String>,
    availableGenres: List<String>,
    selectedTags: Set<String>,
    availableTags: List<String>,
    sortField: SortField,
    sortDirection: SortDirection,
    onSelectSortField: (SortField) -> Unit,
    onSelectSortDirection: (SortDirection) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
    excludedGenres: Set<String> = emptySet(),
    excludedTags: Set<String> = emptySet(),
    onSetGenreFilters: (Set<String>, Set<String>) -> Unit = { _, _ -> },
    onSetTagFilters: (Set<String>, Set<String>) -> Unit = { _, _ -> },
    displayMode: LibraryDisplayMode = LibraryDisplayMode.LIST,
    onSelectDisplayMode: (LibraryDisplayMode) -> Unit = {},
    gridColumns: Int = 0,
    onSelectGridColumns: (Int) -> Unit = {},
    showProgressBadge: Boolean = true,
    onToggleProgressBadge: (Boolean) -> Unit = {},
    showStatusBadge: Boolean = true,
    onToggleStatusBadge: (Boolean) -> Unit = {},
    showScoreBadge: Boolean = true,
    onToggleScoreBadge: (Boolean) -> Unit = {},
    showFormatBadge: Boolean = false,
    onToggleFormatBadge: (Boolean) -> Unit = {},
    showCountryBadge: Boolean = false,
    onToggleCountryBadge: (Boolean) -> Unit = {},
    showQuickIncrementButton: Boolean = true,
    onToggleQuickIncrementButton: (Boolean) -> Unit = {},
    showTypeTabs: Boolean = true,
    onToggleShowTypeTabs: (Boolean) -> Unit = {},
    showItemCount: Boolean = false,
    sheetState: SheetState? = null,
    onToggleShowItemCount: (Boolean) -> Unit = {},
    selectedStatus: StatusFilter = StatusFilter.ALL,
    perStatusCounts: Map<StatusFilter, Int> = emptyMap(),
    onSelectStatus: (StatusFilter) -> Unit = {},
    statusShortcutMode: StatusShortcutMode = StatusShortcutMode.SHEET_ONLY,
    onSelectStatusShortcutMode: (StatusShortcutMode) -> Unit = {},
    onNavigateToManageTypes: (() -> Unit)? = null,
    minRating: Double? = null,
    onSelectMinRating: (Double?) -> Unit = {},
    dateRangeStart: Long? = null,
    onSelectDateRangeStart: (Long?) -> Unit = {},
    groupMode: LibraryGroupMode = LibraryGroupMode.BY_DEFAULT,
    onSelectGroupMode: (LibraryGroupMode) -> Unit = {},
    availableTypes: List<TypeConfig> = emptyList(),
    selectedTypeId: String? = null,
    onSelectTypeId: (String) -> Unit = {},
    showTypeSwitcher: Boolean = false,
) {
    val tabs = remember { listOf("Filter", "Sort", "Display", "Group") }
    val pagerState = rememberPagerState { tabs.size }
    val coroutineScope = rememberCoroutineScope()

    AdaptiveSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                modifier = Modifier.animateContentSize(),
            ) { page ->
                when (page) {
                    0 -> FilterPage(
                        selectedStatus = selectedStatus,
                        perStatusCounts = perStatusCounts,
                        onSelectStatus = onSelectStatus,
                        showStatusFilter = groupMode != LibraryGroupMode.BY_STATUS,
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
                        minRating = minRating,
                        onSelectMinRating = onSelectMinRating,
                        dateRangeStart = dateRangeStart,
                        onSelectDateRangeStart = onSelectDateRangeStart,
                        availableTypes = availableTypes,
                        selectedTypeId = selectedTypeId,
                        onSelectTypeId = onSelectTypeId,
                        showTypeSwitcher = showTypeSwitcher && groupMode == LibraryGroupMode.BY_DEFAULT,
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
                        gridColumns = gridColumns,
                        onSelectGridColumns = onSelectGridColumns,
                        showProgressBadge = showProgressBadge,
                        onToggleProgressBadge = onToggleProgressBadge,
                        showStatusBadge = showStatusBadge,
                        onToggleStatusBadge = onToggleStatusBadge,
                        showScoreBadge = showScoreBadge,
                        onToggleScoreBadge = onToggleScoreBadge,
                        showFormatBadge = showFormatBadge,
                        onToggleFormatBadge = onToggleFormatBadge,
                        showCountryBadge = showCountryBadge,
                        onToggleCountryBadge = onToggleCountryBadge,
                        showQuickIncrementButton = showQuickIncrementButton,
                        onToggleQuickIncrementButton = onToggleQuickIncrementButton,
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
                    3 -> GroupPage(
                        groupMode = groupMode,
                        onSelectGroupMode = onSelectGroupMode,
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
    showStatusFilter: Boolean,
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
    minRating: Double?,
    onSelectMinRating: (Double?) -> Unit,
    dateRangeStart: Long?,
    onSelectDateRangeStart: (Long?) -> Unit,
    availableTypes: List<TypeConfig>,
    selectedTypeId: String?,
    onSelectTypeId: (String) -> Unit,
    showTypeSwitcher: Boolean,
    onClearAll: () -> Unit,
) {
    var activeTriStateDialog by rememberSaveable { mutableStateOf<String?>(null) }

    val ratingOptions = remember {
        listOf(
            null to "Any",
            2.0 to "2+★",
            3.0 to "3+★",
            4.0 to "4+★",
            4.5 to "4.5+★",
        )
    }

    val todayKey = Calendar.getInstance().let { it.get(Calendar.YEAR) to it.get(Calendar.DAY_OF_YEAR) }
    val dateOptions = remember(todayKey) {
        val now = Calendar.getInstance()
        val startOf7Days = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -7)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val startOf30Days = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -30)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val startOfYear = (now.clone() as Calendar).apply {
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        listOf(
            null to "Any",
            startOf7Days to "Last 7d",
            startOf30Days to "Last 30d",
            startOfYear to "This year",
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        if (showTypeSwitcher && availableTypes.size > 1) {
            SettingsChipRow(title = "Type") {
                availableTypes.forEach { type ->
                    val isSelected = type.id == selectedTypeId
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectTypeId(type.id) },
                        label = { Text(type.name) },
                    )
                }
            }
        }

        if (showStatusFilter) {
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

        SettingsChipRow(title = "Rating") {
            ratingOptions.forEach { (value, label) ->
                val isSelected = minRating == value
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        onSelectMinRating(if (isSelected && value != null) null else value)
                    },
                    label = { Text(label) },
                )
            }
        }

        SettingsChipRow(title = "Started") {
            dateOptions.forEach { (value, label) ->
                val isSelected = dateRangeStart == value
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        onSelectDateRangeStart(if (isSelected && value != null) null else value)
                    },
                    label = { Text(label) },
                )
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
        }?.takeIf { it.items.isNotEmpty() }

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
    gridColumns: Int,
    onSelectGridColumns: (Int) -> Unit,
    showProgressBadge: Boolean,
    onToggleProgressBadge: (Boolean) -> Unit,
    showStatusBadge: Boolean,
    onToggleStatusBadge: (Boolean) -> Unit,
    showScoreBadge: Boolean,
    onToggleScoreBadge: (Boolean) -> Unit,
    showFormatBadge: Boolean,
    onToggleFormatBadge: (Boolean) -> Unit,
    showCountryBadge: Boolean,
    onToggleCountryBadge: (Boolean) -> Unit,
    showQuickIncrementButton: Boolean,
    onToggleQuickIncrementButton: (Boolean) -> Unit,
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
            .animateContentSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        SettingsChipRow(title = "Display mode") {
            val displayModes = listOf(
                LibraryDisplayMode.COMPACT_GRID to "Compact grid",
                LibraryDisplayMode.COMFORTABLE_GRID to "Comfortable grid",
                LibraryDisplayMode.LIST to "List",
                LibraryDisplayMode.COVER_ONLY_GRID to "Cover-only grid",
                LibraryDisplayMode.PANORAMA_COMFORTABLE_GRID to "Panorama grid",
            )
            displayModes.forEach { (mode, label) ->
                FilterChip(
                    selected = displayMode == mode,
                    onClick = { onSelectDisplayMode(mode) },
                    label = { Text(label) },
                )
            }
        }

        if (displayMode != LibraryDisplayMode.LIST) {
            SliderItem(
                label = "Items per row",
                value = gridColumns,
                valueRange = 0..ThemePreferences.MAX_GRID_COLUMNS,
                valueString = { if (it == 0) "Auto" else it.toString() },
                onChange = onSelectGridColumns,
            )
        }

        HeadingItem(text = "Badges")
        CheckboxItem(
            label = "Progress badge",
            checked = showProgressBadge,
            onClick = { onToggleProgressBadge(!showProgressBadge) }
        )
        CheckboxItem(
            label = "Score badge",
            checked = showScoreBadge,
            onClick = { onToggleScoreBadge(!showScoreBadge) }
        )
        CheckboxItem(
            label = "Status badge",
            checked = showStatusBadge,
            onClick = { onToggleStatusBadge(!showStatusBadge) }
        )
        CheckboxItem(
            label = "Format badge",
            checked = showFormatBadge,
            onClick = { onToggleFormatBadge(!showFormatBadge) }
        )
        CheckboxItem(
            label = "Country badge",
            checked = showCountryBadge,
            onClick = { onToggleCountryBadge(!showCountryBadge) }
        )
        CheckboxItem(
            label = "Show quick increment button",
            checked = showQuickIncrementButton,
            onClick = { onToggleQuickIncrementButton(!showQuickIncrementButton) }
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
private fun GroupPage(
    groupMode: LibraryGroupMode,
    onSelectGroupMode: (LibraryGroupMode) -> Unit,
) {
    val options = remember {
        listOf(
            Triple(LibraryGroupMode.BY_DEFAULT, "By type", Icons.AutoMirrored.Outlined.Label),
            Triple(LibraryGroupMode.BY_STATUS, "By status", Icons.Outlined.Schedule),
            Triple(LibraryGroupMode.UNGROUPED, "Ungrouped", Icons.Outlined.Dashboard),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        options.forEach { (mode, label, icon) ->
            IconItem(
                label = label,
                icon = icon,
                selected = groupMode == mode,
                onClick = { onSelectGroupMode(mode) },
            )
        }
    }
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
