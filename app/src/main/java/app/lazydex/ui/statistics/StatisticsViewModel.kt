package app.lazydex.ui.statistics

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lazydex.data.local.StatsChartPreferences
import app.lazydex.data.local.ThemePreferences
import kotlinx.coroutines.launch
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.UserStatus
import app.lazydex.domain.repository.MediaRepository
import app.lazydex.ui.components.color
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

internal fun resolveVisibleStatsTabs(
    topLevelTypes: List<TypeConfig>,
    libraryTypeCounts: Map<MediaType, Int>,
): List<TypeConfig> = topLevelTypes.filter { tab ->
    val mediaType = MediaType.fromString(tab.id)
    !tab.isHidden && mediaType != null && (libraryTypeCounts[mediaType] ?: 0) > 0
}

class StatisticsViewModel(
    private val repository: MediaRepository,
    private val themePreferences: ThemePreferences? = null,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : ViewModel() {

    private data class DateRangeSelection(
        val preset: StatsDateRangePreset = StatsDateRangePreset.ALL_TIME,
        val customStartDate: LocalDate? = null,
        val customEndDate: LocalDate? = null
    )

    private val _selectedType = MutableStateFlow<MediaType?>(null)
    private val _dateRangeSelection = MutableStateFlow(DateRangeSelection())
    private val retryTrigger = MutableStateFlow(0)

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    private val blurAdultCoversFlow: Flow<Boolean> =
        themePreferences?.displayPreferences?.map { it.blurAdultCovers }?.distinctUntilChanged()
            ?: flowOf(false)

    private val headerAndChartPrefsFlow: Flow<Triple<Boolean, Boolean, StatsChartPreferences>> =
        combine(
            themePreferences?.displayPreferences
                ?.map { it.showTypeTabs to it.showItemCount }
                ?.distinctUntilChanged()
                ?: flowOf(true to false),
            themePreferences?.statsChartPreferences?.distinctUntilChanged()
                ?: flowOf(StatsChartPreferences())
        ) { (showTypeTabs, showItemCount), chartPrefs ->
            Triple(showTypeTabs, showItemCount, chartPrefs)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<StatisticsUiState> = combine(
        retryTrigger,
        _dateRangeSelection,
    ) { _, selection -> selection }
        .flatMapLatest { selection ->
            val resolvedRange = StatisticsCalculator.resolveDateRange(
                preset = selection.preset,
                customStartDate = selection.customStartDate,
                customEndDate = selection.customEndDate,
                today = todayProvider(),
                zoneId = zoneId
            )

            combine(
                repository.observeAll(),
                repository.observeTypeCounts(),
                _selectedType,
                blurAdultCoversFlow,
                repository.observeTopLevelTypes()
            ) { allItems, typeCountsMap, selectedType, blurAdultCovers, topLevelTypes ->
                computeUiState(
                    allItems = allItems,
                    typeCountsMap = typeCountsMap,
                    selectedType = selectedType,
                    resolvedRange = resolvedRange,
                    blurAdultCovers = blurAdultCovers,
                    topLevelTypes = topLevelTypes
                )
            }
                .onStart { emit(StatisticsUiState(isLoading = true)) }
                .catch { e ->
                    emit(
                        StatisticsUiState(
                            isLoading = false,
                            errorMessage = e.message ?: "Failed to load statistics.",
                        ),
                    )
                }
                .flowOn(computeDispatcher)
        }.combine(headerAndChartPrefsFlow) { state, (showTypeTabs, showItemCount, chartPrefs) ->
            state.copy(
                showTypeTabs = showTypeTabs,
                showItemCount = showItemCount,
                chartPreferences = chartPrefs,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = StatisticsUiState(isLoading = true)
        )

    fun selectType(mediaType: MediaType?) {
        _selectedType.value = mediaType
    }

    fun setChartStyle(sectionKey: String, styleName: String) {
        viewModelScope.launch {
            themePreferences?.setStatsChartStyle(sectionKey, styleName)
        }
    }

    fun resetChartStyles() {
        viewModelScope.launch {
            themePreferences?.resetStatsChartStyles()
        }
    }

    fun selectDateRangePreset(preset: StatsDateRangePreset) {
        if (preset == StatsDateRangePreset.CUSTOM) return
        _dateRangeSelection.value = DateRangeSelection(preset = preset)
    }

    fun setCustomDateRange(startUtcMillis: Long?, endUtcMillis: Long?) {
        if (startUtcMillis == null && endUtcMillis == null) return
        val startDate = startUtcMillis?.let { StatisticsCalculator.pickerUtcMillisToLocalDate(it) }
        val endDate = endUtcMillis?.let { StatisticsCalculator.pickerUtcMillisToLocalDate(it) }
        _dateRangeSelection.value = DateRangeSelection(
            preset = StatsDateRangePreset.CUSTOM,
            customStartDate = startDate ?: endDate,
            customEndDate = endDate ?: startDate
        )
    }

    private fun computeUiState(
        allItems: List<MediaItem>,
        typeCountsMap: Map<MediaType, Int>,
        selectedType: MediaType?,
        resolvedRange: ResolvedDateRange,
        blurAdultCovers: Boolean,
        topLevelTypes: List<TypeConfig> = emptyList()
    ): StatisticsUiState {
        val isAllTime = resolvedRange.preset == StatsDateRangePreset.ALL_TIME
        val rangeItems = StatisticsCalculator.filterItemsByRange(
            items = allItems,
            startMs = resolvedRange.startMs,
            endMs = resolvedRange.endMs
        )

        val tabCounts = buildMap<MediaType?, Int> {
            put(null, rangeItems.size)
            MediaType.entries.forEach { type ->
                val count = if (isAllTime) {
                    typeCountsMap[type] ?: rangeItems.count { it.mediaType == type }
                } else {
                    rangeItems.count { it.mediaType == type }
                }
                put(type, count)
            }
        }

        val visibleTabs = resolveVisibleStatsTabs(topLevelTypes, typeCountsMap)
        val visibleMediaTypes = visibleTabs.mapNotNull { MediaType.fromString(it.id) }
        val effectiveType = when {
            selectedType != null && selectedType in visibleMediaTypes -> selectedType
            else -> visibleMediaTypes.firstOrNull()
        }

        val activeItems = if (effectiveType == null) {
            emptyList()
        } else {
            rangeItems.filter { it.mediaType == effectiveType }
        }
        val activeTotal = activeItems.size

        val completedCount = activeItems.count { it.userStatus == UserStatus.COMPLETED }
        val inProgressCount = activeItems.count { it.userStatus == UserStatus.CURRENT }
        val rereadingCount = activeItems.count { it.userStatus == UserStatus.REPEATING }
        val planToCount = activeItems.count { it.userStatus == UserStatus.PLANNING }
        val onHoldCount = activeItems.count { it.userStatus == UserStatus.PAUSED }
        val droppedCount = activeItems.count { it.userStatus == UserStatus.DROPPED }
        val totalProgressUnits = activeItems.sumOf {
            maxOf(it.progress, it.currentProgress.toDouble()).roundToInt()
        }

        val ratedItems = activeItems.mapNotNull { it.rating }
        val ratedCount = ratedItems.size
        val unratedCount = activeTotal - ratedCount
        val meanRating = if (ratedItems.isNotEmpty()) ratedItems.average() else null

        val overview = buildOverview(
            activeItems = activeItems,
            selectedType = effectiveType,
            activeTotal = activeTotal,
            totalProgressUnits = totalProgressUnits,
            inProgressCount = inProgressCount,
            planToCount = planToCount,
            completedCount = completedCount,
            onHoldCount = onHoldCount,
            droppedCount = droppedCount,
            rereadingCount = rereadingCount,
            meanRating = meanRating,
            ratedCount = ratedCount,
            unratedCount = unratedCount
        )

        val statusSegments = StatisticsCalculator.computeStatusBreakdown(activeItems, effectiveType)
        val stackedRatingBuckets = StatisticsCalculator.computeStackedRatings(activeItems, effectiveType)
        val topRatedItems = StatisticsCalculator.computeTopRated(activeItems, blurAdultCovers, limit = 12)

        val barColor = effectiveType?.color()
        val genreBars = computeBarItems(
            items = activeItems.flatMap { it.genres },
            totalScopeCount = activeTotal,
            barColor = barColor
        )
        val tagBars = computeBarItems(
            items = activeItems.flatMap { it.tags },
            totalScopeCount = activeTotal,
            barColor = barColor
        )

        return StatisticsUiState(
            isLoading = false,
            topLevelTypes = topLevelTypes,
            selectedType = effectiveType,
            typeCounts = tabCounts,
            libraryTypeCounts = typeCountsMap,
            dateRange = resolvedRange.toUiState(),
            overview = overview,
            statusBreakdown = statusSegments,
            stackedRatingBuckets = stackedRatingBuckets,
            topRatedItems = topRatedItems,
            genreBars = genreBars,
            tagBars = tagBars
        )
    }

    private fun buildOverview(
        activeItems: List<MediaItem>,
        selectedType: MediaType?,
        activeTotal: Int,
        totalProgressUnits: Int,
        inProgressCount: Int,
        planToCount: Int,
        completedCount: Int,
        onHoldCount: Int,
        droppedCount: Int,
        rereadingCount: Int,
        meanRating: Double?,
        ratedCount: Int,
        unratedCount: Int
    ): StatsOverviewData {
        val loggedMinutes = StatisticsCalculator.computeLoggedMinutes(activeItems)
        val durationText = StatisticsCalculator.formatLoggedMinutes(loggedMinutes)
        val durationLabel = when (selectedType) {
            MediaType.NOVEL, MediaType.MANGA -> "Read duration"
            MediaType.ANIME, MediaType.MOVIE, MediaType.TV -> "Watch duration"
            MediaType.GAME -> "Play duration"
            null -> "Duration"
        }
        val progressUnitLabel = when (selectedType) {
            MediaType.NOVEL, MediaType.MANGA -> "Chapters read"
            MediaType.ANIME, MediaType.TV -> "Episodes watched"
            MediaType.GAME -> "Hours played"
            MediaType.MOVIE -> "Movies watched"
            null -> "Progress units"
        }
        val inProgressLabel = when (selectedType) {
            MediaType.NOVEL, MediaType.MANGA -> "Reading"
            MediaType.ANIME, MediaType.MOVIE, MediaType.TV -> "Watching"
            MediaType.GAME -> "Playing"
            null -> "In progress"
        }
        val planToLabel = when (selectedType) {
            MediaType.NOVEL, MediaType.MANGA -> "Plan to Read"
            MediaType.ANIME, MediaType.MOVIE, MediaType.TV -> "Plan to Watch"
            MediaType.GAME -> "Plan to Play"
            null -> "Plan to"
        }
        val rereadingLabel = when (selectedType) {
            MediaType.NOVEL, MediaType.MANGA -> "Rereading"
            MediaType.ANIME, MediaType.MOVIE, MediaType.TV -> "Rewatching"
            MediaType.GAME -> "Replaying"
            null -> "Rereading"
        }

        return StatsOverviewData(
            totalCount = activeTotal,
            totalProgressUnits = totalProgressUnits,
            progressUnitLabel = progressUnitLabel,
            durationText = durationText,
            durationLabel = durationLabel,
            inProgressCount = inProgressCount,
            inProgressLabel = inProgressLabel,
            planToCount = planToCount,
            planToLabel = planToLabel,
            completedCount = completedCount,
            onHoldCount = onHoldCount,
            droppedCount = droppedCount,
            rereadingCount = rereadingCount,
            rereadingLabel = rereadingLabel,
            meanRating = meanRating,
            ratedCount = ratedCount,
            unratedCount = unratedCount
        )
    }

    private fun computeBarItems(
        items: List<String>,
        totalScopeCount: Int,
        barColor: Color?
    ): List<StatBarItem> {
        val freqMap = items
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()

        if (freqMap.isEmpty()) return emptyList()

        val sortedEntries = freqMap.entries.sortedWith(
            compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase() }
        )

        val maxCount = freqMap.values.maxOrNull() ?: 1

        return sortedEntries.map { entry ->
            val count = entry.value
            val fraction = if (maxCount > 0) (count.toFloat() / maxCount).coerceIn(0f, 1f) else 0f
            val percentage = if (totalScopeCount > 0) (count.toFloat() / totalScopeCount) * 100f else 0f

            StatBarItem(
                name = entry.key,
                count = count,
                percentage = percentage,
                barFraction = fraction,
                color = barColor
            )
        }
    }
}
