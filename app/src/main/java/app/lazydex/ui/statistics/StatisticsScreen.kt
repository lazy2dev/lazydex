package app.lazydex.ui.statistics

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import app.lazydex.ui.components.AdaptiveSheet
import app.lazydex.ui.components.DexTabs
import app.lazydex.ui.components.EmptyScreen
import app.lazydex.ui.components.EmptyScreenAction
import app.lazydex.ui.components.KomikkuBadgeTitle
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.LoadingScreen
import app.lazydex.ui.components.Pill
import app.lazydex.ui.components.SectionCard
import app.lazydex.ui.components.color
import app.lazydex.ui.components.icon
import app.lazydex.ui.components.komikkuTopAppBarColors
import app.lazydex.ui.statistics.components.ChartStyleSwitcher
import app.lazydex.ui.statistics.components.ConsumptionBlock
import app.lazydex.ui.statistics.components.StatsChartBlock
import app.lazydex.ui.statistics.components.StatsChartStyle
import app.lazydex.ui.statistics.components.StatusRevampBlock
import app.lazydex.ui.statistics.components.TopRatedGallery
import app.lazydex.ui.statistics.components.TypeStackedRatings
import app.lazydex.ui.statistics.components.formatInt
import app.lazydex.ui.statistics.components.toChartSlices
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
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

    val tabs = remember(uiState.topLevelTypes, uiState.libraryTypeCounts) {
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
            val mediaType = MediaType.fromString(tab.id)
            !tab.isHidden && mediaType != null && (uiState.libraryTypeCounts[mediaType] ?: 0) > 0
        }
    }
    val showTabsStrip = !uiState.isLoading && uiState.errorMessage == null && uiState.showTypeTabs && tabs.size > 1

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
                    KomikkuBadgeTitle(
                        title = "Statistics",
                        badge = if (!showTabsStrip && tabs.size > 1) activeTab?.name else null,
                    ) {
                        if (uiState.showItemCount && tabs.isNotEmpty() && !showTabsStrip) {
                            val activeMediaType = activeTab?.let { MediaType.fromString(it.id) }
                            val activeCount = activeMediaType?.let { uiState.typeCounts[it] } ?: 0
                            Pill(
                                text = "$activeCount",
                                fontSize = 14.sp,
                            )
                        }
                    }
                },
                actions = {
                    val isDateFiltered = uiState.dateRange.preset != StatsDateRangePreset.ALL_TIME
                    IconButton(onClick = { showDateSheet = true }) {
                        BadgedBox(
                            badge = {
                                if (isDateFiltered) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(7.dp)
                                    )
                                }
                            }
                        ) {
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
                    }
                    IconButton(onClick = { showChartSettingsSheet = true }) {
                        BadgedBox(
                            badge = {
                                if (!chartPrefs.isDefault) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(7.dp)
                                    )
                                }
                            }
                        ) {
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
                    }
                },
                colors = komikkuTopAppBarColors(),
                scrollBehavior = scrollBehavior
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showTabsStrip) {
                DexTabs(
                    tabs = tabs,
                    pagerState = pagerState,
                    getItemCountForTab = { tab ->
                        if (uiState.showItemCount) {
                            val mediaType = MediaType.fromString(tab.id)
                            mediaType?.let { uiState.typeCounts[it] } ?: 0
                        } else {
                            null
                        }
                    },
                    onTabItemClick = { index ->
                        coroutineScope.launch { pagerState.animateScrollToPage(index) }
                    },
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val overview = uiState.overview
                val hasBoundedFilter = uiState.dateRange.preset != StatsDateRangePreset.ALL_TIME
                val errorMessage = uiState.errorMessage

                when {
                    uiState.isLoading -> {
                        LoadingScreen(accessibilityLabel = "Loading statistics")
                    }
                    errorMessage != null -> {
                        EmptyScreen(
                            message = errorMessage,
                            actions = listOf(
                                EmptyScreenAction(
                                    label = "Retry",
                                    icon = Icons.Outlined.Refresh,
                                    onClick = { viewModel.retry() },
                                ),
                            ),
                        )
                    }
                    tabs.isEmpty() || overview.totalCount == 0 -> {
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
                    }
                    else -> {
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

                    // 3. Status Breakdown & Type Stacks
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
                    listOf(
                        Triple("genre_cloud", "Top genres", Triple(uiState.genreBars, genresChartStyle, "No top genres recorded")),
                        Triple("tag_cloud", "Top tags", Triple(uiState.tagBars, tagsChartStyle, "No top tags recorded")),
                    ).forEach { (itemKey, sectionTitle, payload) ->
                        val (bars, chartStyle, emptyMsg) = payload
                        item(key = itemKey) {
                            val slices = remember(bars) { bars.toChartSlices() }
                            SectionCard(
                                title = sectionTitle,
                                trailing = if (bars.isNotEmpty()) formatInt(bars.size) else null
                            ) {
                                StatsChartBlock(
                                    slices = slices,
                                    totalCount = overview.totalCount,
                                    centerLabel = if (overview.totalCount == 1) "entry" else "entries",
                                    style = chartStyle,
                                    emptyMessage = emptyMsg
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
    }
    }

    if (showDateSheet) {
        AdaptiveSheet(
            onDismissRequest = { showDateSheet = false },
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
        AdaptiveSheet(
            onDismissRequest = { showChartSettingsSheet = false },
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Date range",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Library totals match entries with start or end dates overlapping the range.",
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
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
                val formattedUnits = formatInt(overview.totalProgressUnits)
                val unitWord = overview.progressUnitLabel.substringBefore(" ").lowercase()
                "$formattedUnits $unitWord"
            } else {
                null
            },
            icon = selectedType?.icon() ?: Icons.Outlined.CollectionsBookmark,
            iconTint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        KomikkuStatColumn(
            value = "${overview.completedCount}",
            label = "Completed",
            sublabel = if (overview.totalCount > 0) "$completedPct% finished" else null,
            icon = Icons.Outlined.CheckCircle,
            iconTint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        KomikkuStatColumn(
            value = meanRatingText,
            label = "Mean rating",
            sublabel = "${overview.ratedCount} rated",
            icon = Icons.Outlined.StarOutline,
            iconTint = MaterialTheme.colorScheme.primary,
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
