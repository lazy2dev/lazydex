package app.lazydex.ui.dex

import java.io.File
import java.util.UUID
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lazydex.data.cache.CoverCache
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.data.local.LibraryGroupMode
import app.lazydex.data.local.StatusShortcutMode
import app.lazydex.data.local.ThemePreferences
import app.lazydex.data.tracker.sync.TrackerSyncEngine
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.SortDirection
import app.lazydex.domain.model.SortField
import app.lazydex.domain.model.StatusFilter
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.UserStatus
import app.lazydex.domain.model.isBuiltInTypeId
import app.lazydex.domain.model.resolveMediaType
import app.lazydex.domain.model.toTopLevelId
import app.lazydex.domain.repository.MediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DexUiState(
    val items: List<MediaItem> = emptyList(),
    val totalCount: Int = 0,
    val selectedType: MediaType? = null,
    val selectedStatus: StatusFilter = StatusFilter.ALL,
    val topLevelTypes: List<TypeConfig> = emptyList(),
    val allVisibleTypes: List<TypeConfig> = emptyList(),
    val selectedTypeId: String? = null,
    val formatsForSelectedType: List<TypeConfig> = emptyList(),
    val selectedFormatId: String? = null,
    val sortField: SortField = SortField.DATE_ADDED,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val selectedGenres: Set<String> = emptySet(),
    val excludedGenres: Set<String> = emptySet(),
    val availableGenres: List<String> = emptyList(),
    val selectedTags: Set<String> = emptySet(),
    val excludedTags: Set<String> = emptySet(),
    val availableTags: List<String> = emptyList(),
    val minRating: Double? = null,
    val maxRating: Double? = null,
    val dateRangeStart: Long? = null,
    val dateRangeEnd: Long? = null,
    val perStatusCounts: Map<StatusFilter, Int> = emptyMap(),
    val displayMode: LibraryDisplayMode = LibraryDisplayMode.LIST,
    val gridColumns: Int = 0,
    val showTypeTabs: Boolean = true,
    val showProgressBadge: Boolean = true,
    val showStatusBadge: Boolean = true,
    val showScoreBadge: Boolean = true,
    val showFormatBadge: Boolean = false,
    val showCountryBadge: Boolean = false,
    val showQuickIncrementButton: Boolean = true,
    val showItemCount: Boolean = false,
    val blurAdultCovers: Boolean = false,
    val groupMode: LibraryGroupMode = LibraryGroupMode.BY_DEFAULT,
    val statusShortcutMode: StatusShortcutMode = StatusShortcutMode.SHEET_ONLY,
    val selectedIds: Set<String> = emptySet(),
    val isSelectionMode: Boolean = selectedIds.isNotEmpty(),
    val initialBatchStatus: UserStatus? = null,
    val isMixedBatchSelection: Boolean = false,
    val appliedSearchQuery: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isLoading: Boolean = true
)

private data class DexRawData(
    val allItems: List<MediaItem> = emptyList(),
    val topLevelConfigs: List<TypeConfig> = emptyList(),
    val sortField: SortField = SortField.DATE_ADDED,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val errorMessage: String? = null,
    val isLoading: Boolean = true,
)

private data class GenreTagFilters(
    val includedGenres: Set<String>,
    val excludedGenres: Set<String>,
    val includedTags: Set<String>,
    val excludedTags: Set<String>,
)

private data class DexSortInputs(
    val tabStatusFilters: Map<String, StatusFilter>,
    val tabFormatFilters: Map<String, String?>,
    val genreTagFilters: GenreTagFilters,
    val advancedFilters: AdvancedFilterBundle,
    val searchQuery: String?,
    val randomSeed: Long,
    val groupMode: LibraryGroupMode,
)

private data class DexSortedData(
    val raw: DexRawData,
    val sorted: List<MediaItem>,
    val inputs: DexSortInputs,
)

private data class DexComputedSnapshot(
    val sortedData: DexSortedData,
    val selectedTypeId: String?,
    val rawTypeCounts: Map<String, Int>,
    val allVisibleTypes: List<TypeConfig>,
    val topLevelTypes: List<TypeConfig>,
    val perStatusCounts: Map<StatusFilter, Int>,
    val availableGenres: List<String>,
    val availableTags: List<String>,
)

private data class BatchSelectionSummary(
    val selectedIds: Set<String> = emptySet(),
    val initialStatus: UserStatus? = null,
    val isMixed: Boolean = false,
)

private data class MutableFilterState(
    val mediaType: MediaType? = null,
    val status: StatusFilter = StatusFilter.ALL,
    val genres: Set<String> = emptySet(),
    val excludedGenres: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val excludedTags: Set<String> = emptySet(),
)

private data class AdvancedFilterBundle(
    val minRating: Double?,
    val maxRating: Double?,
    val dateRangeStart: Long?,
    val dateRangeEnd: Long?
)

@OptIn(ExperimentalCoroutinesApi::class)
class DexViewModel(
    private val repository: MediaRepository,
    private val themePreferences: ThemePreferences,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val syncEngine: TrackerSyncEngine? = null,
    private val coverCache: CoverCache? = null,
) : ViewModel() {

    @OptIn(FlowPreview::class)
    private fun <T> Flow<T>.throttleDuringSync(): Flow<T> {
        val engine = syncEngine ?: return this
        return combine(engine.syncProgress.map { it.isSyncing }.distinctUntilChanged()) { data, isSyncing ->
            data to isSyncing
        }.debounce { (_, isSyncing) ->
            if (isSyncing) 300L else 0L
        }.map { (data, _) -> data }
    }

    private val mutableFilterState = MutableStateFlow(MutableFilterState())
    val searchQuery = MutableStateFlow<String?>(null)
    val selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val retryTrigger = MutableStateFlow(0)
    private var lastSelectedId: String? = null

    fun setSearchQuery(query: String?) {
        searchQuery.value = query
    }

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    @OptIn(FlowPreview::class)
    private val debouncedSearchQuery: Flow<String?> = searchQuery
        .debounce { if (it == null) 0L else 250L }
        .distinctUntilChanged()
        .flowOn(defaultDispatcher)

    private fun tabKey(typeId: String?): String {
        if (typeId == null) return "ALL"
        return if (isBuiltInTypeId(typeId)) resolveMediaType(typeId).name else typeId.uppercase()
    }

    private val selectedTypeId = MutableStateFlow<String?>(null)
    private val tabFormatFilters = MutableStateFlow<Map<String, String?>>(emptyMap())

    private val _activePageIndex = MutableStateFlow(0)
    val activePageIndex: StateFlow<Int> = _activePageIndex.asStateFlow()

    fun setActivePageIndex(index: Int) {
        _activePageIndex.value = index
    }

    private val randomSeed = MutableStateFlow(System.currentTimeMillis())

    private val minRating = MutableStateFlow<Double?>(null)
    private val maxRating = MutableStateFlow<Double?>(null)
    private val dateRangeStart = MutableStateFlow<Long?>(null)
    private val dateRangeEnd = MutableStateFlow<Long?>(null)

    private val tabStatusFilters = MutableStateFlow<Map<String, StatusFilter>>(emptyMap())

    /**
     * Single-source raw pipeline mirroring ManageTypesViewModel + Komikku's LibraryScreenModel:
     * never emits `isLoading = false` before Room + preference flows deliver real values,
     * and catches DB errors so DexScreen can render a retryable error state instead of flashing empty.
     */
    private val dexRawData: Flow<DexRawData> = retryTrigger
        .flatMapLatest {
            combine(
                repository.observeFilteredByTypeId(null, StatusFilter.ALL).throttleDuringSync(),
                repository.observeTopLevelTypes(),
                themePreferences.sortField,
                themePreferences.sortDirection,
            ) { items, types, field, direction ->
                DexRawData(
                    allItems = items,
                    topLevelConfigs = types,
                    sortField = field,
                    sortDirection = direction,
                    errorMessage = null,
                    isLoading = false,
                )
            }
                .onStart { emit(DexRawData(isLoading = true)) }
                .catch { e ->
                    emit(
                        DexRawData(
                            errorMessage = e.message ?: "Failed to load library.",
                            isLoading = false,
                        ),
                    )
                }
        }
        .flowOn(defaultDispatcher)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5000), replay = 1)
    private val formatsForSelectedType: Flow<List<TypeConfig>> = combine(
        dexRawData,
        selectedTypeId,
    ) { raw, selId ->
        if (raw.isLoading || raw.errorMessage != null) {
            null
        } else {
            val counts = raw.allItems.groupingBy { it.type.uppercase() }.eachCount()
            val visibleTypes = raw.topLevelConfigs.filter { !it.isHidden }
            val topTypes = visibleTypes.filter { (counts[it.id.uppercase()] ?: 0) > 0 || !it.isBuiltIn }
            selId ?: topTypes.firstOrNull()?.id
        }
    }
        .distinctUntilChanged()
        .flatMapLatest { typeId ->
            if (typeId != null) {
                repository.observeFormats(typeId)
                    .catch { emit(emptyList()) }
            } else {
                flowOf(emptyList())
            }
        }

    private val advancedFilterState = combine(
        minRating,
        maxRating,
        dateRangeStart,
        dateRangeEnd
    ) { min, max, ds, de -> AdvancedFilterBundle(min, max, ds, de) }

    private val genreTagFiltersFlow: Flow<GenreTagFilters> = mutableFilterState
        .map {
            GenreTagFilters(
                includedGenres = it.genres,
                excludedGenres = it.excludedGenres,
                includedTags = it.tags,
                excludedTags = it.excludedTags,
            )
        }
        .distinctUntilChanged()

    private val currentGroupMode: Flow<LibraryGroupMode> = themePreferences.displayPreferences
        .map { it.groupMode }
        .distinctUntilChanged()

    private val sortInputs: Flow<DexSortInputs> = combine(
        combine(
            tabStatusFilters,
            tabFormatFilters,
            genreTagFiltersFlow,
            advancedFilterState,
        ) { statusFilters, formatFilters, gtFilters, afs ->
            DexSortInputs(
                tabStatusFilters = statusFilters,
                tabFormatFilters = formatFilters,
                genreTagFilters = gtFilters,
                advancedFilters = afs,
                searchQuery = null,
                randomSeed = 0L,
                groupMode = LibraryGroupMode.BY_DEFAULT,
            )
        },
        debouncedSearchQuery,
        randomSeed,
        currentGroupMode,
    ) { base, search, seed, groupMode ->
        base.copy(
            searchQuery = search,
            randomSeed = seed,
            groupMode = groupMode,
        )
    }

    /**
     * Carries [DexRawData] and [DexSortInputs] alongside [sorted] so [uiState] never pairs
     * a loaded snapshot or cleared filter/search state with a stale `emptyList()`, while
     * tab switches (`selectTypeId`) preserve the exact [List] instance.
     */
    private val sortedItemsFlow: Flow<DexSortedData> = combine(
        dexRawData,
        sortInputs,
    ) { raw, inputs ->
        if (raw.isLoading || raw.errorMessage != null) {
            return@combine DexSortedData(raw = raw, sorted = emptyList(), inputs = inputs)
        }

        val selectedGenres = inputs.genreTagFilters.includedGenres
        val excludedGenres = inputs.genreTagFilters.excludedGenres
        val selectedTags = inputs.genreTagFilters.includedTags
        val excludedTags = inputs.genreTagFilters.excludedTags
        val needsGenreCheck = selectedGenres.isNotEmpty() || excludedGenres.isNotEmpty()
        val needsTagCheck = selectedTags.isNotEmpty() || excludedTags.isNotEmpty()
        val afs = inputs.advancedFilters
        val q = inputs.searchQuery?.trim()

        val filtered = raw.allItems.filter { item ->
            val itemTabId = if (isBuiltInTypeId(item.type)) {
                item.mediaType.name.uppercase()
            } else {
                item.type.uppercase()
            }
            if (inputs.groupMode != LibraryGroupMode.BY_STATUS) {
                val targetStatus = inputs.tabStatusFilters[itemTabId] ?: inputs.tabStatusFilters["ALL"] ?: StatusFilter.ALL
                val expectedUserStatus = targetStatus.toUserStatus()
                if (expectedUserStatus != null && item.userStatus != expectedUserStatus) return@filter false
            }

            val targetFormat = inputs.tabFormatFilters[itemTabId] ?: inputs.tabFormatFilters["ALL"]
            if (targetFormat != null && !item.matchesFormat(targetFormat)) return@filter false

            if (needsGenreCheck) {
                val itemGenresLower = item.genres.map { it.lowercase() }
                if (selectedGenres.isNotEmpty() && itemGenresLower.none { it in selectedGenres }) return@filter false
                if (excludedGenres.isNotEmpty() && itemGenresLower.any { it in excludedGenres }) return@filter false
            }
            if (needsTagCheck) {
                val itemTagsLower = item.tags.map { it.lowercase() }
                if (selectedTags.isNotEmpty() && itemTagsLower.none { it in selectedTags }) return@filter false
                if (excludedTags.isNotEmpty() && itemTagsLower.any { it in excludedTags }) return@filter false
            }

            (afs.minRating == null || (item.rating ?: 0.0) >= afs.minRating) &&
                (afs.maxRating == null || (item.rating ?: 0.0) <= afs.maxRating) &&
                (afs.dateRangeStart == null || (item.startDate?.let { it >= afs.dateRangeStart } == true)) &&
                (afs.dateRangeEnd == null || (item.startDate?.let { it <= afs.dateRangeEnd } == true)) &&
                (q.isNullOrEmpty() || (
                    item.title.contains(q, ignoreCase = true) ||
                        item.author.contains(q, ignoreCase = true) ||
                        item.alternativeTitles.any { it.contains(q, ignoreCase = true) }
                    ))
        }

        DexSortedData(
            raw = raw,
            sorted = sortItems(filtered, raw.sortField, raw.sortDirection, inputs.randomSeed),
            inputs = inputs,
        )
    }.flowOn(defaultDispatcher)

    /**
     * Caches expensive per-tab counts and metadata outside the `selectedIds` / `statusMessage`
     * combine path so toggling selection or snackbars never re-scans a 3,000-item library.
     */
    private val computedSnapshotFlow: Flow<DexComputedSnapshot> = combine(
        sortedItemsFlow,
        selectedTypeId,
    ) { sortedData, selTypeId ->
        val raw = sortedData.raw
        if (raw.isLoading || raw.errorMessage != null) {
            return@combine DexComputedSnapshot(
                sortedData = sortedData,
                selectedTypeId = selTypeId,
                rawTypeCounts = emptyMap(),
                allVisibleTypes = emptyList(),
                topLevelTypes = emptyList(),
                perStatusCounts = emptyMap(),
                availableGenres = emptyList(),
                availableTags = emptyList(),
            )
        }

        val allItems = raw.allItems
        val rawTypeCounts = allItems.groupingBy { it.type.uppercase() }.eachCount()
        val allVisibleTypes = raw.topLevelConfigs.filter { !it.isHidden }
        val topLevelTypes = allVisibleTypes.filter { (rawTypeCounts[it.id.uppercase()] ?: 0) > 0 || !it.isBuiltIn }

        val scopeTypeId = if (sortedData.inputs.groupMode == LibraryGroupMode.BY_DEFAULT) {
            selTypeId ?: topLevelTypes.firstOrNull()?.id
        } else {
            null
        }
        val scopedItems = getItemsForType(allItems, scopeTypeId)

        val perStatusCounts = buildMap {
            put(StatusFilter.ALL, scopedItems.size)
            StatusFilter.entries.forEach { sf ->
                if (sf != StatusFilter.ALL) {
                    val expected = sf.toUserStatus()
                    put(sf, if (expected != null) scopedItems.count { it.userStatus == expected } else 0)
                }
            }
        }

        val availableGenres = scopedItems
            .flatMap { it.genres }
            .distinctBy { it.lowercase() }
            .sorted()
        val availableTags = scopedItems
            .flatMap { it.tags }
            .distinctBy { it.lowercase() }
            .sorted()

        DexComputedSnapshot(
            sortedData = sortedData,
            selectedTypeId = selTypeId,
            rawTypeCounts = rawTypeCounts,
            allVisibleTypes = allVisibleTypes,
            topLevelTypes = topLevelTypes,
            perStatusCounts = perStatusCounts,
            availableGenres = availableGenres,
            availableTags = availableTags,
        )
    }.flowOn(defaultDispatcher)

    val uiState: StateFlow<DexUiState> = combine(
        computedSnapshotFlow,
        themePreferences.displayPreferences,
        formatsForSelectedType,
        combine(selectedIds, _statusMessage) { ids, message -> ids to message },
    ) { snapshot, dp, formatConfigs, (ids, message) ->
        val sortedData = snapshot.sortedData
        val raw = sortedData.raw
        val inputs = sortedData.inputs
        val activeGroupMode = inputs.groupMode
        if (raw.isLoading || raw.errorMessage != null) {
            return@combine DexUiState(
                displayMode = dp.displayMode,
                gridColumns = dp.gridColumns,
                showTypeTabs = dp.showTypeTabs,
                showProgressBadge = dp.showProgressBadge,
                showStatusBadge = dp.showStatusBadge,
                showScoreBadge = dp.showScoreBadge,
                showFormatBadge = dp.showFormatBadge,
                showCountryBadge = dp.showCountryBadge,
                showQuickIncrementButton = dp.showQuickIncrementButton,
                showItemCount = dp.showItemCount,
                blurAdultCovers = dp.blurAdultCovers,
                groupMode = activeGroupMode,
                statusShortcutMode = dp.statusShortcutMode,
                statusMessage = message,
                errorMessage = raw.errorMessage,
                isLoading = raw.isLoading,
            )
        }

        val allItems = raw.allItems
        val selTypeId = snapshot.selectedTypeId
        val activeTabKey = tabKey(selTypeId)
        val selStatus = inputs.tabStatusFilters[activeTabKey] ?: StatusFilter.ALL
        val selFormatId = inputs.tabFormatFilters[activeTabKey]
        val resolvedType = selTypeId?.let { resolveMediaType(it) }

        val selectionSummary = if (ids.isEmpty()) {
            BatchSelectionSummary()
        } else {
            val seen = mutableSetOf<UserStatus>()
            for (item in allItems) {
                if (item.id in ids) {
                    seen.add(item.userStatus)
                    if (seen.size > 1) break
                }
            }
            BatchSelectionSummary(
                selectedIds = ids,
                initialStatus = seen.singleOrNull(),
                isMixed = seen.size > 1,
            )
        }

        DexUiState(
            items = sortedData.sorted,
            totalCount = allItems.size,
            selectedType = resolvedType,
            selectedStatus = selStatus,
            topLevelTypes = snapshot.topLevelTypes,
            allVisibleTypes = snapshot.allVisibleTypes,
            selectedTypeId = selTypeId,
            formatsForSelectedType = formatConfigs,
            selectedFormatId = selFormatId,
            sortField = raw.sortField,
            sortDirection = raw.sortDirection,
            selectedGenres = inputs.genreTagFilters.includedGenres,
            excludedGenres = inputs.genreTagFilters.excludedGenres,
            availableGenres = snapshot.availableGenres,
            selectedTags = inputs.genreTagFilters.includedTags,
            excludedTags = inputs.genreTagFilters.excludedTags,
            availableTags = snapshot.availableTags,
            minRating = inputs.advancedFilters.minRating,
            maxRating = inputs.advancedFilters.maxRating,
            dateRangeStart = inputs.advancedFilters.dateRangeStart,
            dateRangeEnd = inputs.advancedFilters.dateRangeEnd,
            perStatusCounts = snapshot.perStatusCounts,
            displayMode = dp.displayMode,
            gridColumns = dp.gridColumns,
            showTypeTabs = dp.showTypeTabs,
            showProgressBadge = dp.showProgressBadge,
            showStatusBadge = dp.showStatusBadge,
            showScoreBadge = dp.showScoreBadge,
            showFormatBadge = dp.showFormatBadge,
            showCountryBadge = dp.showCountryBadge,
            showQuickIncrementButton = dp.showQuickIncrementButton,
            showItemCount = dp.showItemCount,
            blurAdultCovers = dp.blurAdultCovers,
            groupMode = activeGroupMode,
            statusShortcutMode = dp.statusShortcutMode,
            selectedIds = selectionSummary.selectedIds,
            isSelectionMode = selectionSummary.selectedIds.isNotEmpty(),
            initialBatchStatus = selectionSummary.initialStatus,
            isMixedBatchSelection = selectionSummary.isMixed,
            appliedSearchQuery = inputs.searchQuery,
            statusMessage = message,
            errorMessage = null,
            isLoading = false,
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DexUiState())

    fun selectTypeId(typeId: String?) {
        selectedTypeId.value = typeId
        val resolvedType = typeId?.let { resolveMediaType(it) }
        mutableFilterState.update {
            it.copy(
                mediaType = resolvedType,
                genres = emptySet(),
                excludedGenres = emptySet(),
                tags = emptySet(),
                excludedTags = emptySet(),
            )
        }
        if (typeId != null) {
            if ("ALL" in tabStatusFilters.value) {
                tabStatusFilters.update { it - "ALL" }
            }
            if ("ALL" in tabFormatFilters.value) {
                tabFormatFilters.update { it - "ALL" }
            }
        }
    }

    fun selectFormatId(formatId: String?) {
        val currentTab = tabKey(selectedTypeId.value)
        tabFormatFilters.update { current ->
            current + (currentTab to formatId)
        }
    }

    fun incrementProgress(id: String, delta: Double = 1.0, mode: String? = null, speed: Double = 1.0) {
        viewModelScope.launch {
            repository.incrementProgress(id, delta, mode, speed)
        }
    }

    fun setProgress(id: String, progress: Double) {
        viewModelScope.launch {
            val item = repository.getById(id) ?: return@launch
            if (kotlin.math.abs(item.progress - progress) > 1e-6) {
                val delta = progress - item.progress
                repository.incrementProgress(id, delta)
            }
        }
    }

    fun updateProgressDetailed(
        id: String,
        newProgress: Int,
        newTotal: Int?,
        newVolume: Double,
        newTotalVolumes: Double?,
        newRepeat: Int
    ) {
        viewModelScope.launch {
            val item = repository.getById(id) ?: return@launch
            val updated = item.copy(
                currentProgress = newProgress,
                progress = newProgress.toDouble(),
                totalItems = newTotal,
                progressTotal = newTotal?.toDouble(),
                secondaryProgress = newVolume,
                secondaryProgressTotal = newTotalVolumes,
                repeat = newRepeat
            )
            repository.update(updated)
        }
    }

    fun setSecondaryProgress(id: String, secondaryProgress: Double) {
        viewModelScope.launch {
            val item = repository.getById(id) ?: return@launch
            if (kotlin.math.abs(item.secondaryProgress - secondaryProgress) > 1e-6) {
                repository.update(item.copy(secondaryProgress = secondaryProgress))
            }
        }
    }

    fun setShowItemCount(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setShowItemCount(enabled)
        }
    }

    fun setDisplayMode(mode: LibraryDisplayMode) {
        viewModelScope.launch {
            themePreferences.setDisplayMode(mode)
        }
    }

    fun setGridColumns(columns: Int) {
        viewModelScope.launch {
            themePreferences.setGridColumns(columns)
        }
    }

    fun quickAdd(
        title: String,
        typeId: String,
        format: String = "",
        status: UserStatus = UserStatus.CURRENT,
        currentProgress: Int = 0,
        totalItems: Int? = null,
        coverImagePath: String = "",
        coverImageUrl: String? = null,
        onCreated: (MediaItem) -> Unit = {}
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val id = UUID.randomUUID().toString()
            var finalImagePath = coverImagePath.trim()

            if (finalImagePath.isNotBlank()) {
                val srcFile = File(finalImagePath)
                coverCache?.let { cache ->
                    val copiedPath = withContext(Dispatchers.IO) {
                        if (!srcFile.exists()) return@withContext null
                        val destFile = cache.getCustomCoverFile(id)
                        runCatching {
                            srcFile.copyTo(destFile, overwrite = true)
                            if (srcFile.name.startsWith("quick_add_")) {
                                srcFile.delete()
                            }
                            destFile.absolutePath
                        }.getOrNull()
                    }
                    if (copiedPath != null) {
                        finalImagePath = copiedPath
                    }
                }
            }

            val newItem = MediaItem(
                id = id,
                title = title.trim(),
                type = typeId,
                format = format.trim(),
                userStatus = status,
                currentProgress = currentProgress,
                progress = currentProgress.toDouble(),
                totalItems = totalItems,
                progressTotal = totalItems?.toDouble(),
                coverImagePath = finalImagePath,
                coverImageUrl = coverImageUrl?.trim()?.ifBlank { null },
                lastUpdated = now,
                dateAdded = now
            )
            val added = repository.add(newItem)
            onCreated(added)
        }
    }

    fun setShowTypeTabs(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setShowTypeTabs(enabled)
        }
    }

    fun setStatusShortcutMode(mode: StatusShortcutMode) {
        viewModelScope.launch {
            themePreferences.setStatusShortcutMode(mode)
        }
    }

    fun setShowProgressBadge(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setShowProgressBadge(enabled)
        }
    }

    fun setShowStatusBadge(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setShowStatusBadge(enabled)
        }
    }

    fun setShowScoreBadge(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setShowScoreBadge(enabled)
        }
    }

    fun setShowFormatBadge(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setShowFormatBadge(enabled)
        }
    }

    fun setShowCountryBadge(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setShowCountryBadge(enabled)
        }
    }

    fun setShowQuickIncrementButton(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setShowQuickIncrementButton(enabled)
        }
    }

    fun selectType(mediaType: MediaType?) {
        selectTypeId(mediaType?.toTopLevelId())
    }

    fun selectStatus(status: StatusFilter) {
        val currentTab = tabKey(selectedTypeId.value)
        tabStatusFilters.update { current ->
            val existing = current[currentTab] ?: StatusFilter.ALL
            val newStatus = if (existing == status) StatusFilter.ALL else status
            current + (currentTab to newStatus)
        }
    }

    fun toggleSelection(id: String) {
        selectedIds.update { current ->
            if (id in current) current - id else current + id
        }
        lastSelectedId = id
    }

    fun toggleRangeSelection(id: String) {
        val currentItems = getItemsForType(uiState.value.items, selectedTypeId.value)
        val lastId = lastSelectedId
        if (lastId == null || currentItems.none { it.id == lastId }) {
            toggleSelection(id)
            return
        }

        val lastIndex = currentItems.indexOfFirst { it.id == lastId }
        val currentIndex = currentItems.indexOfFirst { it.id == id }

        if (lastIndex == -1 || currentIndex == -1) {
            toggleSelection(id)
            return
        }

        val range = if (lastIndex <= currentIndex) lastIndex..currentIndex else currentIndex..lastIndex
        val rangeIds = range.map { currentItems[it].id }.toSet()

        selectedIds.update { it + rangeIds }
        lastSelectedId = id
    }

    fun selectAll() {
        val currentTabItems = getItemsForType(uiState.value.items, selectedTypeId.value)
        val allIds = currentTabItems.map { it.id }.toSet()
        selectedIds.value = allIds
    }

    fun invertSelection() {
        val currentTabItems = getItemsForType(uiState.value.items, selectedTypeId.value)
        val tabIds = currentTabItems.map { it.id }.toSet()
        selectedIds.update { current ->
            tabIds - current
        }
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
        lastSelectedId = null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun updateStatusForSelected(status: UserStatus) {
        val idsToUpdate = selectedIds.value
        if (idsToUpdate.isEmpty()) return
        viewModelScope.launch {
            try {
                repository.updateStatus(idsToUpdate, status)
                selectedIds.update { it - idsToUpdate }
                lastSelectedId = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = "Couldn't update status. Please try again."
            }
        }
    }

    fun deleteSelected() {
        val idsToDelete = selectedIds.value
        if (idsToDelete.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            repository.deleteItems(idsToDelete)
        }
    }

    fun setGroupMode(mode: LibraryGroupMode) {
        viewModelScope.launch {
            themePreferences.setGroupMode(mode)
        }
    }

    fun setGenreFilters(included: Set<String>, excluded: Set<String>) {
        mutableFilterState.update {
            it.copy(
                genres = included.map { g -> g.lowercase() }.toSet(),
                excludedGenres = excluded.map { g -> g.lowercase() }.toSet(),
            )
        }
    }

    fun setTagFilters(included: Set<String>, excluded: Set<String>) {
        mutableFilterState.update {
            it.copy(
                tags = included.map { t -> t.lowercase() }.toSet(),
                excludedTags = excluded.map { t -> t.lowercase() }.toSet(),
            )
        }
    }

    fun setRatingRange(min: Double?, max: Double?) {
        minRating.value = min
        maxRating.value = max
    }

    fun setDateRange(start: Long?, end: Long?) {
        dateRangeStart.value = start
        dateRangeEnd.value = end
    }

    fun selectSortField(field: SortField) {
        if (field == SortField.RANDOM) {
            randomSeed.value = System.currentTimeMillis()
        }
        viewModelScope.launch {
            themePreferences.setSortField(field)
        }
    }

    fun selectSortDirection(direction: SortDirection) {
        viewModelScope.launch {
            themePreferences.setSortDirection(direction)
        }
    }

    fun clearFilters() {
        val currentType = selectedTypeId.value?.let { resolveMediaType(it) }
        mutableFilterState.update {
            it.copy(
                mediaType = currentType,
                genres = emptySet(),
                excludedGenres = emptySet(),
                tags = emptySet(),
                excludedTags = emptySet(),
            )
        }
        tabStatusFilters.value = emptyMap()
        tabFormatFilters.value = emptyMap()
        minRating.value = null
        maxRating.value = null
        dateRangeStart.value = null
        dateRangeEnd.value = null
        clearSelection()
    }

    private fun sortItems(
        items: List<MediaItem>,
        field: SortField,
        direction: SortDirection,
        randomSeed: Long
    ): List<MediaItem> {
        if (field == SortField.RANDOM) {
            return items.shuffled(kotlin.random.Random(randomSeed))
        }

        val comparator: Comparator<MediaItem> = when (field) {
            SortField.ALPHABETICAL -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.TOTAL_COUNT -> compareBy { it.totalItems ?: 0 }
            SortField.LAST_READ -> compareBy<MediaItem> { it.progress > 0 }
                .thenBy { it.lastUpdated }
            SortField.UNREAD_COUNT -> {
                val unread: (MediaItem) -> Int? = { item ->
                    item.totalItems?.let { total -> (total - item.currentProgress).coerceAtLeast(0) }
                }
                return if (direction == SortDirection.DESCENDING) {
                    items.sortedWith(compareBy<MediaItem, Int?>(nullsLast(reverseOrder()), unread))
                } else {
                    items.sortedWith(compareBy<MediaItem, Int?>(nullsLast(), unread))
                }
            }
            SortField.CURRENT_PROGRESS -> compareBy { it.currentProgress }
            SortField.DATE_ADDED -> compareBy { it.dateAdded }
            SortField.RATING -> {
                return if (direction == SortDirection.DESCENDING) {
                    items.sortedWith(compareBy<MediaItem, Double?>(nullsLast(reverseOrder())) { it.rating })
                } else {
                    items.sortedWith(compareBy<MediaItem, Double?>(nullsLast()) { it.rating })
                }
            }
            SortField.RANDOM -> return items
        }

        return if (direction == SortDirection.DESCENDING) {
            items.sortedWith(comparator.reversed())
        } else {
            items.sortedWith(comparator)
        }
    }

    companion object {
        fun getItemsForType(items: List<MediaItem>, typeId: String?): List<MediaItem> {
            if (typeId == null) return items
            val isBuiltIn = isBuiltInTypeId(typeId)
            val targetType = if (isBuiltIn) resolveMediaType(typeId) else null
            return items.filter { item ->
                item.type.equals(typeId, ignoreCase = true) ||
                    (isBuiltIn && isBuiltInTypeId(item.type) && (
                        item.typeId.equals(typeId, ignoreCase = true) ||
                            (targetType != null && item.mediaType == targetType)
                    ))
            }
        }
    }
}
