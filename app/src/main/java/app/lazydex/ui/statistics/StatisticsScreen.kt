package app.lazydex.ui.statistics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.data.local.StatsChartPreferences
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.resolveMediaType
import app.lazydex.ui.components.EmptyScreen
import app.lazydex.ui.components.EmptyScreenAction
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.SectionCard
import app.lazydex.ui.components.color
import app.lazydex.ui.components.icon
import app.lazydex.ui.components.komikkuTopAppBarColors
import kotlinx.coroutines.launch
import app.lazydex.ui.statistics.components.ActivityHeatmapBlock
import app.lazydex.ui.statistics.components.ChartSlice
import app.lazydex.ui.statistics.components.ChartStyleSwitcher
import app.lazydex.ui.statistics.components.ConsumptionBlock
import app.lazydex.ui.statistics.components.NotionChartPalette
import app.lazydex.ui.statistics.components.StatsChartBlock
import app.lazydex.ui.statistics.components.StatsChartStyle
import app.lazydex.ui.statistics.components.StatusRevampBlock
import app.lazydex.ui.statistics.components.TopRatedGallery
import app.lazydex.ui.statistics.components.TypeStackedRatings
import app.lazydex.ui.theme.getRatingColor
import org.koin.androidx.compose.koinViewModel
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    modifier: Modifier = Modifier,
    onNavigateToItem: (String) -> Unit = {},
    viewModel: StatisticsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val chartPrefs by viewModel.chartPreferences.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var showDateSheet by remember { mutableStateOf(false) }
    var showChartSettingsSheet by remember { mutableStateOf(false) }
    var showCustomDateDialog by remember { mutableStateOf(false) }

    val statusChartStyle = remember(chartPrefs.statusStyle) {
        StatsChartStyle.fromNameOrDefault(chartPrefs.statusStyle, StatsChartStyle.DONUT)
    }
    val genresChartStyle = remember(chartPrefs.genresStyle) {
        StatsChartStyle.fromNameOrDefault(chartPrefs.genresStyle, StatsChartStyle.HORIZONTAL_BAR)
    }
    val tagsChartStyle = remember(chartPrefs.tagsStyle) {
        StatsChartStyle.fromNameOrDefault(chartPrefs.tagsStyle, StatsChartStyle.HORIZONTAL_BAR)
    }
    var selectedHeatmapDay by remember(
        uiState.activityHeatmap,
        uiState.selectedType,
        uiState.dateRange
    ) {
        mutableStateOf<ActivityHeatmapDay?>(null)
    }

    val tabs = remember(uiState.topLevelTypes, uiState.typeCounts) {
        val baseTypes = if (uiState.topLevelTypes.isNotEmpty()) {
            uiState.topLevelTypes
        } else {
            listOf(
                TypeConfig(id = "NOVEL", name = "Novel", unitName = "Chapter"),
                TypeConfig(id = "MANGA", name = "Manga", unitName = "Chapter"),
                TypeConfig(id = "ANIME", name = "Anime", unitName = "Episode"),
                TypeConfig(id = "GAME", name = "Game", unitName = "Hour"),
                TypeConfig(id = "MOVIE", name = "Movie", unitName = "Movie"),
                TypeConfig(id = "TV", name = "TV", unitName = "Episode")
            )
        }
        baseTypes.filter { tab ->
            val mediaType = resolveMediaType(tab.id)
            val count = uiState.typeCounts[mediaType] ?: 0
            count > 0
        }
    }

    val initialTabIndex = remember(tabs, uiState.selectedType) {
        if (uiState.selectedType != null) {
            tabs.indexOfFirst { resolveMediaType(it.id) == uiState.selectedType }.takeIf { it != -1 } ?: 0
        } else {
            0
        }
    }
    val pagerState = rememberPagerState(
        initialPage = initialTabIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    ) { tabs.size }

    LaunchedEffect(tabs) {
        if (tabs.isNotEmpty()) {
            val targetIndex = if (uiState.selectedType != null) {
                tabs.indexOfFirst { resolveMediaType(it.id) == uiState.selectedType }.takeIf { it != -1 } ?: 0
            } else {
                0
            }
            if (targetIndex != pagerState.currentPage) {
                pagerState.scrollToPage(targetIndex)
            }
            val activeTab = tabs.getOrNull(targetIndex)
            val targetType = activeTab?.let { resolveMediaType(it.id) }
            if (targetType != null && targetType != uiState.selectedType) {
                viewModel.selectType(targetType)
            }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        viewModel.setActivePageIndex(pagerState.currentPage)
    }

    LaunchedEffect(pagerState, tabs) {
        snapshotFlow { pagerState.settledPage }
            .collect { settledPage ->
                if (tabs.isNotEmpty()) {
                    val activeTab = tabs.getOrNull(settledPage)
                    val activeType = activeTab?.let { resolveMediaType(it.id) }
                    if (activeType != null && activeType != uiState.selectedType) {
                        viewModel.selectType(activeType)
                    }
                }
            }
    }

    val accentColor = uiState.selectedType?.color() ?: MaterialTheme.colorScheme.primary

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            TopAppBar(
                title = {
                    val activeIndex = pagerState.currentPage.coerceIn(0, tabs.lastIndex.coerceAtLeast(0))
                    val activeTab = tabs.getOrNull(activeIndex)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Statistics",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (activeTab != null && tabs.size > 1) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ) {
                                Text(
                                    text = activeTab.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                actions = {
                    val isDateFiltered = uiState.dateRange.preset != StatsDateRangePreset.ALL_TIME
                    IconButton(onClick = { showDateSheet = true }) {
                        Icon(
                            imageVector = Icons.Outlined.DateRange,
                            contentDescription = "Date range: ${uiState.dateRange.displayLabel}",
                            tint = if (isDateFiltered) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                    IconButton(onClick = { showChartSettingsSheet = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Chart settings",
                            tint = if (!chartPrefs.isDefault) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                },
                colors = komikkuTopAppBarColors(),
                scrollBehavior = scrollBehavior
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val overview = uiState.overview
            val hasBoundedFilter = uiState.dateRange.preset != StatsDateRangePreset.ALL_TIME

            if (tabs.isEmpty() || (overview.totalCount == 0 && !uiState.isLoading)) {
                EmptyScreen(
                    message = when {
                        hasBoundedFilter && uiState.selectedType != null ->
                            "No ${uiState.selectedType?.displayName?.lowercase()} matched ${uiState.dateRange.displayLabel}"
                        hasBoundedFilter ->
                            "No dated entries matched ${uiState.dateRange.displayLabel}"
                        uiState.selectedType != null ->
                            "No ${uiState.selectedType?.displayName?.lowercase()} in library yet"
                        else ->
                            "No media in library yet"
                    },
                    actions = if (hasBoundedFilter) {
                        listOf(
                            EmptyScreenAction(
                                label = "Show all time",
                                icon = Icons.Outlined.Refresh,
                                onClick = { viewModel.selectDateRangePreset(StatsDateRangePreset.ALL_TIME) }
                            )
                        )
                    } else {
                        emptyList()
                    }
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top
                ) { page ->
                    if (page !in ((pagerState.currentPage - 1)..(pagerState.currentPage + 1))) {
                        return@HorizontalPager
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                    // 1. Komikku Overview Tonal Block
                    item(key = "overview") {
                        SectionCard(
                            title = "Overview",
                            trailing = if (overview.durationText != "—") {
                                "${overview.durationText} logged"
                            } else null
                        ) {
                            KomikkuOverviewBlock(
                                overview = overview,
                                selectedType = uiState.selectedType
                            )
                        }
                    }

                    // 2. Per-type Consumption (if present)
                    if (uiState.selectedType == null && uiState.consumptionStats.isNotEmpty()) {
                        item(key = "consumption") {
                            SectionCard(
                                title = "Consumption",
                                trailing = "By unit",
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                ConsumptionBlock(items = uiState.consumptionStats)
                            }
                        }
                    }

                    // 3. Activity Heatmap & Streaks
                    item(key = "activity_heatmap") {
                        val activityTrailing = selectedHeatmapDay?.let { day ->
                            "${day.dateLabel} (${day.count})"
                        }
                        SectionCard(
                            title = "Activity",
                            trailing = activityTrailing,
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            ActivityHeatmapBlock(
                                heatmap = uiState.activityHeatmap,
                                accentColor = accentColor,
                                selectedDay = selectedHeatmapDay,
                                onSelectDay = { selectedHeatmapDay = it }
                            )
                        }
                    }

                    // 4. Status Breakdown & Type Stacks
                    item(key = "status_breakdown") {
                        SectionCard(
                            title = "Status",
                            trailing = "${overview.totalCount} ${if (overview.totalCount == 1) "entry" else "entries"}",
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            StatusRevampBlock(
                                segments = uiState.statusBreakdown,
                                typeStacks = uiState.typeStatusStacks,
                                chartStyle = statusChartStyle,
                                onSelectType = { targetType ->
                                    val targetIndex = tabs.indexOfFirst { resolveMediaType(it.id) == targetType }
                                    if (targetIndex != -1) {
                                        coroutineScope.launch { pagerState.animateScrollToPage(targetIndex) }
                                    } else {
                                        viewModel.selectType(targetType)
                                    }
                                }
                            )
                        }
                    }

                    // 5. Stacked Rating Distribution
                    item(key = "ratings") {
                        SectionCard(
                            title = "Ratings",
                            trailing = "${overview.ratedCount} / ${overview.totalCount} rated",
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            TypeStackedRatings(
                                overview = overview,
                                buckets = uiState.stackedRatingBuckets,
                                selectedType = uiState.selectedType,
                                accentColor = accentColor
                            )
                        }
                    }

                    // 6. Top Rated Gallery
                    if (uiState.topRatedItems.isNotEmpty()) {
                        item(key = "top_rated") {
                            SectionCard(
                                title = "Top rated",
                                trailing = "Top ${uiState.topRatedItems.size}",
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                TopRatedGallery(
                                    items = uiState.topRatedItems,
                                    onItemClick = onNavigateToItem
                                )
                            }
                        }
                    }

                    // 7. Genres & Tags Unified Notion-Style Charts
                    item(key = "genre_cloud") {
                        val genreSlices = remember(uiState.genreBars) {
                            val sum = uiState.genreBars.sumOf { it.count }.coerceAtLeast(1)
                            uiState.genreBars.mapIndexed { idx, item ->
                                ChartSlice(
                                    label = item.name,
                                    value = item.count,
                                    percentage = (item.count.toFloat() / sum) * 100f,
                                    color = NotionChartPalette.colorAt(idx)
                                )
                            }
                        }
                        SectionCard(
                            title = "Top genres",
                            trailing = if (uiState.genreBars.isNotEmpty()) "${uiState.genreBars.size}" else null
                        ) {
                            StatsChartBlock(
                                slices = genreSlices,
                                totalCount = overview.totalCount,
                                centerLabel = if (overview.totalCount == 1) "entry" else "entries",
                                style = genresChartStyle,
                                emptyMessage = "No top genres recorded"
                            )
                        }
                    }

                    item(key = "tag_cloud") {
                        val tagSlices = remember(uiState.tagBars) {
                            val sum = uiState.tagBars.sumOf { it.count }.coerceAtLeast(1)
                            uiState.tagBars.mapIndexed { idx, item ->
                                ChartSlice(
                                    label = item.name,
                                    value = item.count,
                                    percentage = (item.count.toFloat() / sum) * 100f,
                                    color = NotionChartPalette.colorAt(idx)
                                )
                            }
                        }
                        SectionCard(
                            title = "Top tags",
                            trailing = if (uiState.tagBars.isNotEmpty()) "${uiState.tagBars.size}" else null
                        ) {
                            StatsChartBlock(
                                slices = tagSlices,
                                totalCount = overview.totalCount,
                                centerLabel = if (overview.totalCount == 1) "entry" else "entries",
                                style = tagsChartStyle,
                                emptyMessage = "No top tags recorded"
                            )
                        }
                    }
                }
            }
        }
    }
}

    if (showDateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDateSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            DateRangePresetSheetContent(
                selectedPreset = uiState.dateRange.preset,
                onSelectPreset = { preset ->
                    viewModel.selectDateRangePreset(preset)
                    showDateSheet = false
                },
                onOpenCustom = {
                    showDateSheet = false
                    showCustomDateDialog = true
                }
            )
        }
    }

    if (showChartSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showChartSettingsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            ChartStylesSheetContent(
                chartPrefs = chartPrefs,
                statusStyle = statusChartStyle,
                genresStyle = genresChartStyle,
                tagsStyle = tagsChartStyle,
                onSelectStyle = { sectionKey, style ->
                    viewModel.setChartStyle(sectionKey, style.name)
                },
                onResetDefaults = { viewModel.resetChartStyles() }
            )
        }
    }

    if (showCustomDateDialog) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = uiState.dateRange.startMs,
            initialSelectedEndDateMillis = uiState.dateRange.endMs
        )
        DatePickerDialog(
            onDismissRequest = { showCustomDateDialog = false },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedStartDateMillis != null || pickerState.selectedEndDateMillis != null,
                    onClick = {
                        viewModel.setCustomDateRange(
                            startUtcMillis = pickerState.selectedStartDateMillis,
                            endUtcMillis = pickerState.selectedEndDateMillis
                        )
                        showCustomDateDialog = false
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDateDialog = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                title = {
                    Text(
                        text = "Select date range",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                },
                showModeToggle = false,
                modifier = Modifier.height(460.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateRangePresetSheetContent(
    selectedPreset: StatsDateRangePreset,
    onSelectPreset: (StatsDateRangePreset) -> Unit,
    onOpenCustom: () -> Unit
) {
    val presets = remember {
        listOf(
            StatsDateRangePreset.ALL_TIME,
            StatsDateRangePreset.LAST_7_DAYS,
            StatsDateRangePreset.LAST_30_DAYS,
            StatsDateRangePreset.LAST_1_YEAR
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Date range",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Activity heatmap uses event timestamps; library totals match entries with start or end dates overlapping the range.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            presets.forEach { preset ->
                FilterChip(
                    selected = selectedPreset == preset,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.shortLabel) }
                )
            }
            FilterChip(
                selected = selectedPreset == StatsDateRangePreset.CUSTOM,
                onClick = onOpenCustom,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.DateRange,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Custom range") }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ChartStylesSheetContent(
    chartPrefs: StatsChartPreferences,
    statusStyle: StatsChartStyle,
    genresStyle: StatsChartStyle,
    tagsStyle: StatsChartStyle,
    onSelectStyle: (sectionKey: String, style: StatsChartStyle) -> Unit,
    onResetDefaults: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Chart styles",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!chartPrefs.isDefault) {
                TextButton(onClick = onResetDefaults) {
                    Text("Reset")
                }
            }
        }

        ChartStyleSectionRow(
            label = "Status",
            activeStyle = statusStyle,
            onSelectStyle = { onSelectStyle("status", it) }
        )
        ChartStyleSectionRow(
            label = "Top genres",
            activeStyle = genresStyle,
            onSelectStyle = { onSelectStyle("genres", it) }
        )
        ChartStyleSectionRow(
            label = "Top tags",
            activeStyle = tagsStyle,
            onSelectStyle = { onSelectStyle("tags", it) }
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ChartStyleSectionRow(
    label: String,
    activeStyle: StatsChartStyle,
    onSelectStyle: (StatsChartStyle) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        ChartStyleSwitcher(
            activeStyle = activeStyle,
            onSelectStyle = onSelectStyle
        )
    }
}

@Composable
private fun KomikkuOverviewBlock(
    overview: StatsOverviewData,
    selectedType: MediaType?,
    modifier: Modifier = Modifier
) {
    val completedPct = if (overview.totalCount > 0) {
        (overview.completedCount.toFloat() / overview.totalCount * 100f).roundToInt()
    } else 0
    val meanRatingText = overview.meanRating?.let { String.format(Locale.US, "%.2f", it) } ?: "—"
    val ratingTint = overview.meanRating?.let { getRatingColor(it) } ?: MaterialTheme.colorScheme.primary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        KomikkuStatColumn(
            value = "${overview.totalCount}",
            label = "In library",
            sublabel = if (selectedType != null && overview.totalProgressUnits > 0) {
                val formattedUnits = NumberFormat.getIntegerInstance(Locale.getDefault())
                    .format(overview.totalProgressUnits)
                val unitWord = overview.progressUnitLabel.substringBefore(" ").lowercase()
                "$formattedUnits $unitWord"
            } else {
                null
            },
            icon = selectedType?.icon() ?: Icons.AutoMirrored.Rounded.LibraryBooks,
            iconTint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        KomikkuStatColumn(
            value = "${overview.completedCount}",
            label = "Completed",
            sublabel = if (overview.totalCount > 0) "$completedPct% finished" else null,
            icon = Icons.Rounded.CheckCircle,
            iconTint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        KomikkuStatColumn(
            value = meanRatingText,
            label = "Mean rating",
            sublabel = "${overview.ratedCount} rated",
            icon = Icons.Rounded.Star,
            iconTint = ratingTint,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun KomikkuStatColumn(
    value: String,
    label: String,
    sublabel: String?,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (sublabel != null) {
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
    }
}
