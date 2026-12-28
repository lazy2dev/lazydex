package app.lazydex.ui.details

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lazydex.data.cache.CoverCache
import app.lazydex.data.local.ThemePreferences
import app.lazydex.data.local.dao.MediaLinkDao
import app.lazydex.data.local.entity.MediaLinkEntity
import app.lazydex.data.tracker.anilist.AnilistApi
import app.lazydex.data.tracker.anilist.AnilistTokenStore
import app.lazydex.data.tracker.anilist.dto.AniListMedia
import app.lazydex.data.tracker.sync.AnilistSyncEngine
import app.lazydex.data.tracker.sync.SyncSnapshot
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.isBuiltInTypeId
import app.lazydex.ui.components.normalizeCountryBadge
import app.lazydex.ui.details.components.normalizeInitialFormatId
import app.lazydex.ui.details.components.toAniListType
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.ResolvedTypeConfig
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.UserStatus
import app.lazydex.domain.model.toTopLevelId
import app.lazydex.domain.repository.MediaRepository
import app.lazydex.scraper.MetadataScraper
import app.lazydex.ui.components.formatProgress
import app.lazydex.util.UrlNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

data class SuggestedTracker(
    val linkId: String,
    val remoteId: Long,
    val title: String,
    val progress: Double = 0.0,
    val userStatus: String = "PLANNING"
)

data class MediaDetailsUiState(
    val id: String = "",
    val mediaType: MediaType = MediaType.NOVEL,
    val typeId: String = "NOVEL",
    val formatId: String? = null,
    val countryOfOrigin: String? = null,
    val availableTypes: List<TypeConfig> = emptyList(),
    val availableFormats: List<TypeConfig> = emptyList(),
    val title: String = "",
    val titleRomaji: String = "",
    val titleNative: String = "",
    val alternativeTitles: List<String> = emptyList(),
    val sourceUrl: String = "",
    val coverImagePath: String = "",
    val coverImageUrl: String = "",
    val bannerImage: String? = null,
    val currentProgress: String = "0",
    val totalItems: String = "",
    val secondaryProgress: String = "0",
    val secondaryProgressTotal: String = "",
    val volumesEnabled: Boolean = false,
    val actionOverride: String? = null,
    val playbackSpeed: Double = 1.0,
    val avgChapterLength: String = "",
    val resolvedConfig: ResolvedTypeConfig? = null,
    val timeStats: Pair<Double, Double> = Pair(0.0, 0.0),
    val userStatus: UserStatus = UserStatus.PLANNING,
    val rating: Double? = null,
    val repeat: Int = 0,
    val notes: String = "",
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val author: String = "",
    val description: String = "",
    val startDate: Long? = null,
    val endDate: Long? = null,
    val isScraping: Boolean = false,
    val isSaving: Boolean = false,
    val errorMsg: String? = null,
    val scrapeError: String? = null,
    val scrapeVersion: Int = 0,
    val isMetadataSheetOpen: Boolean = false,
    val isDone: Boolean = false,
    val showDeleteConfirm: Boolean = false,
    val showDiscardConfirm: Boolean = false,
    val isNew: Boolean = true,
    val isLoading: Boolean = false,
    val isNotFound: Boolean = false,
    val isSyncing: Boolean = false,
    val isUpdatingArtwork: Boolean = false,
    val anilistMediaId: Long? = null,
    val anilistSyncStatus: String? = null,
    val anilistLastSynced: Long? = null,
    val isAnilistLoggedIn: Boolean = false,
    val suggestedTracker: SuggestedTracker? = null,
    val trackerSearchResults: List<AniListMedia> = emptyList(),
    val isSearchingTracker: Boolean = false,
    val trackerSearchError: String? = null,
    val lastUpdated: Long = System.currentTimeMillis(),
    val isAdult: Boolean = false,
    val averageScore: Int? = null,
    val blurAdultCovers: Boolean = false,
    val seedColor: Color? = null,
    val coverTheming: Boolean = true,
    val duplicateCandidates: List<MediaItem> = emptyList(),
) {
    val isObscured: Boolean get() = isAdult && blurAdultCovers
    val parsedSecondaryProgress: Double? get() = secondaryProgress.trim().toDoubleOrNull()
    val parsedSecondaryTotal: Double? get() = secondaryProgressTotal.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()

    val hasSecondaryProgress: Boolean get() {
        if (!isBuiltInTypeId(typeId)) return false
        if (mediaType == MediaType.ANIME || mediaType == MediaType.MOVIE || mediaType == MediaType.GAME || mediaType == MediaType.TV) {
            return false
        }
        return volumesEnabled ||
            ((parsedSecondaryProgress ?: 0.0) > 0.0) ||
            (parsedSecondaryTotal != null)
    }

    val isTitleBlank: Boolean get() = title.trim().isBlank()
    val parsedProgress: Int? get() = currentProgress.trim().toIntOrNull()
    val parsedTotal: Int? get() = totalItems.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()

    val isProgressInvalid: Boolean get() {
        val p = parsedProgress ?: return true
        if (p < 0) return true
        val t = parsedTotal
        if (t != null && p > t) return true
        return false
    }

    val isTotalInvalid: Boolean get() {
        val t = totalItems.trim()
        if (t.isEmpty()) return false
        val parsed = t.toIntOrNull() ?: return true
        return parsed < 0
    }

    val isUrlInvalid: Boolean get() {
        val url = sourceUrl.trim()
        if (url.isEmpty()) return false
        return !url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)
    }

    val isAverageScoreInvalid: Boolean get() {
        val s = averageScore ?: return false
        return s < 0 || s > 100
    }

    val canSave: Boolean get() = !isTitleBlank && !isProgressInvalid && !isTotalInvalid && !isUrlInvalid && !isAverageScoreInvalid && !isScraping && !isSaving
}

class MediaDetailsViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: MediaRepository,
    private val scraper: MetadataScraper,
    private val okHttpClient: OkHttpClient,
    private val cacheDir: File,
    private val mediaLinkDao: MediaLinkDao? = null,
    private val syncEngine: AnilistSyncEngine? = null,
    private val tokenStore: AnilistTokenStore? = null,
    private val client: AnilistApi? = null,
    private val themePreferences: ThemePreferences? = null,
    private val coverCache: CoverCache? = null,
    private val ioDispatcher: CoroutineDispatcher = kotlinx.coroutines.Dispatchers.IO,
) : ViewModel() {

    private val itemId: String? = savedStateHandle["itemId"]
    private val initialUrl: String? = savedStateHandle["initialUrl"]
    private val initialTitle: String? = savedStateHandle["initialTitle"]

    private val _uiState = MutableStateFlow(MediaDetailsUiState())
    val uiState: StateFlow<MediaDetailsUiState> = _uiState.asStateFlow()

    private var originalItem: MediaItem? = null
    private val notesFlow = MutableStateFlow<String?>(null)
    private var pendingAutoSave = false
    private var itemObservationJob: Job? = null
    private var linkObservationJob: Job? = null
    private var formatObservationJob: Job? = null
    private var typesObservationJob: Job? = null
    private var metadataFetchJob: Job? = null
    private var scrapeJob: Job? = null
    private var initializedKey: Triple<String?, String?, String?>? = null

    init {
        initialize(itemId, initialUrl, initialTitle)
        observeTypes()
        if (themePreferences != null) {
            viewModelScope.launch {
                themePreferences.blurAdultCovers.collect { blur ->
                    _uiState.update { it.copy(blurAdultCovers = blur) }
                }
            }
            viewModelScope.launch {
                themePreferences.coverTheming.collect { enabled ->
                    _uiState.update { it.copy(coverTheming = enabled) }
                    if (enabled) {
                        lastExtractedSource = null
                        extractSeedColor(_uiState.value.coverImagePath, _uiState.value.coverImageUrl)
                    }
                }
            }
        }
        viewModelScope.launch {
            @OptIn(FlowPreview::class)
            notesFlow
                .debounce(500L)
                .distinctUntilChanged()
                .collect { pendingNotes ->
                    if (pendingNotes != null) {
                        autoSave()
                    }
                }
        }
    }

    private fun observeTypes() {
        typesObservationJob?.cancel()
        typesObservationJob = viewModelScope.launch {
            repository.observeTopLevelTypes().collect { types ->
                _uiState.update { it.copy(availableTypes = types) }
            }
        }
    }

    fun initialize(id: String?, initialUrl: String?, initialTitle: String? = null) {
        val effectiveTitle = initialTitle ?: this.initialTitle
        val effectiveUrl = initialUrl?.takeIf { it.isNotBlank() }
        val effectiveId = id?.takeIf { it.isNotBlank() }
        val key = Triple(effectiveId, effectiveUrl, effectiveTitle?.takeIf { it.isNotBlank() })
        if (initializedKey == key) return
        initializedKey = key

        if (!effectiveTitle.isNullOrBlank() && _uiState.value.title.isBlank()) {
            _uiState.update { it.copy(title = effectiveTitle) }
        }

        lastExtractedSource = null
        _uiState.value = _uiState.value.copy(
            isNew = effectiveId == null,
            isLoading = effectiveId != null,
            isNotFound = false,
            isAnilistLoggedIn = tokenStore?.isLoggedIn == true,
            seedColor = null,
        )

        effectiveUrl?.let { url ->
            updateSourceUrl(url)
            scrapeUrl(url)
        }

        observeTypeFormats(_uiState.value.typeId, _uiState.value.formatId)

        effectiveId?.let { targetId ->
            observeItem(targetId)
        }
    }

    fun observeFormatsForType(typeId: String): Flow<List<TypeConfig>> = repository.observeFormats(typeId)

    fun setMetadataSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isMetadataSheetOpen = open) }
    }

    fun clearScrapeError() {
        _uiState.update { it.copy(scrapeError = null) }
    }

    private fun observeTypeFormats(typeId: String, formatId: String? = null) {
        formatObservationJob?.cancel()
        formatObservationJob = viewModelScope.launch {
            val config = repository.getResolvedConfig(formatId ?: typeId)
            _uiState.value = _uiState.value.copy(resolvedConfig = config)
            repository.observeFormats(typeId).collect { formats ->
                _uiState.value = _uiState.value.copy(availableFormats = formats)
            }
        }
    }

    private fun resolveFormatId(item: MediaItem): String? {
        val rawFormat = item.format.trim().uppercase()
        if (rawFormat.isNotEmpty() && rawFormat != "MANGA") {
            return rawFormat
        }
        return when {
            item.type.equals("MANGA", ignoreCase = true) && item.countryOfOrigin.equals("KR", ignoreCase = true) -> "MANHWA"
            item.type.equals("MANGA", ignoreCase = true) && (item.countryOfOrigin.equals("CN", ignoreCase = true) || item.countryOfOrigin.equals("TW", ignoreCase = true)) -> "MANHUA"
            rawFormat.isNotEmpty() -> rawFormat
            else -> null
        }
    }

    private fun observeItem(targetId: String) {
        mediaLinkDao?.let { linkDao ->
            linkObservationJob?.cancel()
            linkObservationJob = viewModelScope.launch {
                linkDao.observeByMediaId(targetId).collect { links ->
                    val link = links.firstOrNull { it.providerId == "anilist" && it.state == "LINKED" }
                    val suggested = links.firstOrNull { it.providerId == "anilist" && it.state == "SUGGESTED" }
                    val suggestedTracker = suggested?.let { s ->
                        val snap = SyncSnapshot.fromJson(s.syncedSnapshot)
                        SuggestedTracker(
                            linkId = s.id,
                            remoteId = s.remoteId?.toLongOrNull() ?: 0L,
                            title = _uiState.value.title.ifBlank { "AniList Entry #${s.remoteId}" },
                            progress = snap?.progress ?: 0.0,
                            userStatus = snap?.status ?: "PLANNING"
                        )
                    }
                    _uiState.value = _uiState.value.copy(
                        anilistMediaId = link?.remoteId?.toLongOrNull(),
                        anilistSyncStatus = link?.syncStatus,
                        anilistLastSynced = link?.lastSyncedAt,
                        suggestedTracker = suggestedTracker
                    )

                    if (link != null && link.metadataFetchedAt == null && link.remoteId != null) {
                        fetchMetadataOnDemand(targetId, link.remoteId, _uiState.value.mediaType.name)
                    }
                }
            }
        }

        itemObservationJob?.cancel()
        itemObservationJob = viewModelScope.launch {
            repository.observeById(targetId).collect { item ->
                if (item != null && !_uiState.value.isSaving && !_uiState.value.isScraping && !_uiState.value.isMetadataSheetOpen) {
                    originalItem = item
                    val resolvedFormatId = resolveFormatId(item)
                    val effectiveTypeId = item.type.ifBlank { item.mediaType.name }
                    val config = repository.getResolvedConfig(resolvedFormatId ?: effectiveTypeId)
                    val timeSpent = repository.getTimeSpentMinutes(item.id)
                    val typeChanged = effectiveTypeId != _uiState.value.typeId || resolvedFormatId != _uiState.value.formatId
                    val romaji = item.alternativeTitles.getOrNull(0) ?: ""
                    val native = item.alternativeTitles.getOrNull(2) ?: ""
                    val banner = item.getExtra("banner_image")
                    _uiState.value = _uiState.value.copy(
                        id = item.id,
                        mediaType = item.mediaType,
                        typeId = effectiveTypeId,
                        formatId = resolvedFormatId,
                        countryOfOrigin = normalizeCountryBadge(item.countryOfOrigin),
                        title = item.title,
                        titleRomaji = romaji,
                        titleNative = native,
                        bannerImage = banner,
                        alternativeTitles = item.alternativeTitles,
                        sourceUrl = item.sourceUrl ?: "",
                        coverImagePath = item.coverImagePath,
                        coverImageUrl = item.coverImageUrl ?: "",
                        currentProgress = item.currentProgress.toString(),
                        totalItems = item.totalItems?.toString() ?: "",
                        secondaryProgress = formatProgress(item.secondaryProgress),
                        secondaryProgressTotal = item.secondaryProgressTotal?.let { formatProgress(it) } ?: "",
                        volumesEnabled = item.isVolumesEnabled,
                        actionOverride = item.actionOverride,
                        playbackSpeed = item.playbackSpeed,
                        avgChapterLength = item.avgChapterLength?.toString() ?: "",
                        resolvedConfig = config,
                        timeStats = timeSpent,
                        userStatus = item.userStatus,
                        rating = item.rating,
                        repeat = item.repeat,
                        notes = item.notes,
                        genres = item.genres,
                        tags = item.tags,
                        author = item.author,
                        description = item.description,
                        startDate = item.startDate,
                        endDate = item.endDate,
                        lastUpdated = item.lastUpdated,
                        isAdult = item.isAdult,
                        averageScore = item.averageScore,
                        isNew = false,
                        isLoading = false,
                        isNotFound = false,
                    )
                    if (typeChanged) {
                        observeTypeFormats(effectiveTypeId, resolvedFormatId)
                    }
                    extractSeedColor(item.coverImagePath, item.coverImageUrl ?: "")
                } else if (item == null) {
                    _uiState.value = _uiState.value.copy(
                        isNew = false,
                        isLoading = false,
                        isNotFound = true,
                    )
                }
            }
        }
    }

    private fun fetchMetadataOnDemand(itemId: String, remoteId: String?, type: String) {
        if (metadataFetchJob?.isActive == true) return
        val client = client ?: return
        val linkDao = mediaLinkDao ?: return
        val rId = remoteId?.toIntOrNull() ?: return
        metadataFetchJob = viewModelScope.launch(ioDispatcher) {
            try {
                val aniMedia = client.getMediaDetails(
                    id = rId,
                    type = (MediaType.fromString(type) ?: MediaType.NOVEL).toAniListType(uppercase = true),
                    priority = app.lazydex.data.tracker.anilist.TokenBucketLimiter.Priority.INTERACTIVE
                )
                if (aniMedia != null) {
                    val cleanDesc = app.lazydex.util.TextSanitizer.sanitizeHtml(aniMedia.description)
                    val tags = aniMedia.tags.map { it.name }
                    repository.updateMetadata(itemId, cleanDesc.ifBlank { null }, tags, aniMedia.genres)
                }
                linkDao.markMetadataFetched("anilist", listOf(remoteId), System.currentTimeMillis())
            } catch (_: Exception) {
                // Non-blocking: background worker will retry or UI stays with existing data
            }
        }
    }

    fun updateTitle(title: String) {
        _uiState.value = _uiState.value.copy(title = title, errorMsg = null)
    }

    fun updateMediaType(mediaType: MediaType) {
        _uiState.value = _uiState.value.copy(mediaType = mediaType, typeId = mediaType.name, formatId = null)
        observeTypeFormats(mediaType.name)
    }

    fun updateFormatId(formatId: String?) {
        viewModelScope.launch {
            val typeId = formatId ?: _uiState.value.typeId
            val config = repository.getResolvedConfig(typeId)
            _uiState.value = _uiState.value.copy(formatId = formatId, resolvedConfig = config)
        }
    }

    /** Atomically updates media type, format, country of origin, and adult flag, then refreshes format options. */
    fun updateClassification(
        mediaType: MediaType,
        formatId: String?,
        isAdult: Boolean,
        typeId: String = mediaType.name,
        countryOfOrigin: String? = _uiState.value.countryOfOrigin,
    ) {
        _uiState.value = _uiState.value.copy(
            mediaType = mediaType,
            typeId = typeId,
            formatId = formatId,
            countryOfOrigin = normalizeCountryBadge(countryOfOrigin),
            isAdult = isAdult,
        )
        observeTypeFormats(typeId, formatId)
    }

    fun updateBannerImage(url: String?) {
        _uiState.value = _uiState.value.copy(bannerImage = url)
    }

    fun updateSourceUrl(url: String) {
        _uiState.value = _uiState.value.copy(sourceUrl = url, errorMsg = null, scrapeError = null)
    }

    private var lastExtractedSource: String? = null

    fun updateCoverImagePath(path: String) {
        _uiState.value = _uiState.value.copy(coverImagePath = path)
        lastExtractedSource = null
        extractSeedColor(path, _uiState.value.coverImageUrl)
    }

    fun setSeedColor(color: Color) {
        _uiState.update { it.copy(seedColor = color) }
    }

    fun extractSeedColorFromPath(path: String) {
        extractSeedColor(path, "")
    }

    fun extractSeedColor(path: String, url: String = "") {
        if (!_uiState.value.coverTheming) return
        val trimmedPath = path.trim()
        val trimmedUrl = url.trim()
        val sourceKey = trimmedPath.ifBlank { trimmedUrl }
        if (sourceKey.isBlank() || sourceKey == lastExtractedSource) return
        lastExtractedSource = sourceKey

        viewModelScope.launch(ioDispatcher) {
            val color = if (trimmedPath.isNotBlank()) {
                val localColor = app.lazydex.ui.theme.CoverColorExtractor.extractSeedColor(trimmedPath)
                if (localColor != null) {
                    localColor
                } else if (trimmedUrl.isNotBlank()) {
                    extractFromUrlOrCache(trimmedUrl)
                } else {
                    null
                }
            } else {
                extractFromUrlOrCache(trimmedUrl)
            }
            if (color != null && _uiState.value.seedColor != color) {
                _uiState.update { it.copy(seedColor = color) }
            }
        }
    }

    private suspend fun extractFromUrlOrCache(url: String): androidx.compose.ui.graphics.Color? {
        val cachedFile = coverCache?.getCoverFile(url)
        if (cachedFile != null && cachedFile.exists()) {
            val localColor = app.lazydex.ui.theme.CoverColorExtractor.extractSeedColor(cachedFile.absolutePath)
            if (localColor != null) return localColor
        }
        return app.lazydex.ui.theme.CoverColorExtractor.extractSeedColorFromUrl(url, okHttpClient)
    }

    fun updateCoverImageUrl(url: String) {
        _uiState.value = _uiState.value.copy(coverImageUrl = url)
        lastExtractedSource = null
        extractSeedColor(_uiState.value.coverImagePath, url)
    }

    fun updateArtwork(coverUrl: String, bannerUrl: String?) {
        val trimmedCover = coverUrl.trim()
        val trimmedBanner = bannerUrl?.trim()?.ifEmpty { null }
        val current = _uiState.value
        if (trimmedCover == current.coverImageUrl.trim() && trimmedBanner == current.bannerImage?.trim()?.ifEmpty { null }) {
            return
        }
        _uiState.value = _uiState.value.copy(
            isUpdatingArtwork = true,
            bannerImage = trimmedBanner,
            coverImageUrl = trimmedCover,
        )
        viewModelScope.launch {
            try {
                val newLocalPath = if (trimmedCover.isNotBlank()) {
                    val downloaded = downloadImageToTemp(trimmedCover)
                    downloaded?.absolutePath ?: ""
                } else {
                    ""
                }
                _uiState.value = _uiState.value.copy(
                    coverImagePath = newLocalPath,
                    isUpdatingArtwork = false,
                )
                lastExtractedSource = null
                extractSeedColor(newLocalPath, trimmedCover)
                autoSave()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isUpdatingArtwork = false,
                    errorMsg = e.message ?: "Failed to update artwork",
                )
            }
        }
    }

    fun updateCurrentProgress(progress: String) {
        _uiState.value = _uiState.value.copy(currentProgress = progress, errorMsg = null)
    }

    fun updateTotalItems(total: String) {
        _uiState.value = _uiState.value.copy(totalItems = total, errorMsg = null)
    }

    fun updateSecondaryProgress(progress: String) {
        _uiState.value = _uiState.value.copy(secondaryProgress = progress)
    }

    fun updateSecondaryProgressTotal(total: String) {
        _uiState.value = _uiState.value.copy(secondaryProgressTotal = total, errorMsg = null)
    }

    fun setVolumesEnabled(enabled: Boolean, resetIfDisabled: Boolean = false) {
        _uiState.update { current ->
            if (!enabled && resetIfDisabled) {
                current.copy(
                    volumesEnabled = false,
                    secondaryProgress = "0",
                    secondaryProgressTotal = ""
                )
            } else {
                current.copy(volumesEnabled = enabled)
            }
        }
        autoSave()
    }

    fun updateUserStatus(status: UserStatus) {
        _uiState.value = _uiState.value.copy(userStatus = status)
    }

    fun updateRating(rating: Double?) {
        _uiState.value = _uiState.value.copy(rating = rating)
    }

    fun updateAverageScore(score: Int?) {
        _uiState.value = _uiState.value.copy(averageScore = score)
    }

    fun updateRepeat(repeat: Int) {
        _uiState.value = _uiState.value.copy(repeat = repeat.coerceAtLeast(0))
    }

    fun updateNotes(notes: String) {
        _uiState.value = _uiState.value.copy(notes = notes)
        notesFlow.value = notes
    }

    fun flushNotes() {
        if (notesFlow.value == null) return
        val state = _uiState.value
        if (state.isNew || state.isTitleBlank || state.id.isBlank()) {
            notesFlow.value = null
            return
        }
        autoSave()
    }

    fun updateAuthor(author: String) {
        _uiState.value = _uiState.value.copy(author = author)
    }

    fun updateIsAdult(isAdult: Boolean) {
        _uiState.value = _uiState.value.copy(isAdult = isAdult)
    }

    fun updateDescription(description: String) {
        _uiState.value = _uiState.value.copy(description = description)
    }

    fun updateStartDate(date: Long?) {
        _uiState.value = _uiState.value.copy(startDate = date)
    }

    fun updateEndDate(date: Long?) {
        _uiState.value = _uiState.value.copy(endDate = date)
    }

    fun setError(message: String?) {
        _uiState.value = _uiState.value.copy(errorMsg = message)
    }

    fun scrapeUrl(urlOverride: String? = null) {
        val rawUrl = urlOverride ?: _uiState.value.sourceUrl
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return

        _uiState.value = _uiState.value.copy(isScraping = true, scrapeError = null)

        scrapeJob?.cancel()
        scrapeJob = viewModelScope.launch {
            try {
                val result = scraper.scrape(trimmed)
                result.onSuccess { metadata ->
                    val downloadedCover = metadata.imageUrl?.let { coverUrl ->
                        downloadImageToTemp(coverUrl)
                    }

                    val targetType = metadata.type ?: guessTypeFromUrl(trimmed) ?: _uiState.value.mediaType
                    val typeChanged = targetType != _uiState.value.mediaType
                    _uiState.update { current ->
                        current.copy(
                            mediaType = targetType,
                            typeId = targetType.name,
                            formatId = if (typeChanged) null else current.formatId,
                            title = metadata.title.takeIf { it.isNotBlank() } ?: current.title,
                            alternativeTitles = if (metadata.alternativeTitles.isNotEmpty()) metadata.alternativeTitles else current.alternativeTitles,
                            description = metadata.description.takeIf { it.isNotBlank() } ?: current.description,
                            author = metadata.author.takeIf { it.isNotBlank() } ?: current.author,
                            coverImageUrl = metadata.imageUrl.takeIf { it.isNotBlank() } ?: current.coverImageUrl,
                            coverImagePath = downloadedCover?.absolutePath ?: current.coverImagePath,
                            genres = if (metadata.genres.isNotEmpty()) metadata.genres else current.genres,
                            tags = if (metadata.tags.isNotEmpty()) metadata.tags else current.tags,
                            totalItems = metadata.totalItems?.toString() ?: current.totalItems,
                            averageScore = metadata.averageScore?.toInt()?.coerceIn(0, 100) ?: current.averageScore,
                            startDate = metadata.startDate ?: current.startDate,
                            isScraping = false,
                            scrapeError = null,
                            errorMsg = null,
                            scrapeVersion = current.scrapeVersion + 1,
                        )
                    }
                    if (typeChanged) {
                        observeTypeFormats(targetType.name)
                    }
                }.onFailure { exception ->
                    setScrapeError(exception.message ?: "Failed to scrape metadata")
                }
            } catch (e: Exception) {
                setScrapeError(e.message ?: "Failed to scrape metadata")
            }
        }
    }

    private fun setScrapeError(message: String) {
        _uiState.value = _uiState.value.copy(
            isScraping = false,
            scrapeError = message,
        )
    }

    private fun validateMetadata(state: MediaDetailsUiState): String? = when {
        state.isTitleBlank -> "Title is required"
        state.isProgressInvalid -> "Progress cannot exceed total items"
        state.isTotalInvalid -> "Total items cannot be negative"
        state.isUrlInvalid -> "Source URL must start with http:// or https://"
        state.isAverageScoreInvalid -> "Average score must be between 0 and 100"
        else -> null
    }

    fun commitMetadataEdits(
        sourceUrl: String,
        mediaType: MediaType,
        formatId: String?,
        title: String,
        author: String,
        totalItems: String,
        description: String,
        isAdult: Boolean = _uiState.value.isAdult,
        secondaryProgressTotal: String = _uiState.value.secondaryProgressTotal,
        averageScore: String = _uiState.value.averageScore?.toString() ?: "",
        genres: List<String> = _uiState.value.genres,
        tags: List<String> = _uiState.value.tags,
        typeId: String = mediaType.name,
        repeat: Int = _uiState.value.repeat,
        volumesEnabled: Boolean = _uiState.value.volumesEnabled,
        countryOfOrigin: String? = _uiState.value.countryOfOrigin,
    ): Boolean {
        val current = _uiState.value
        if (current.isScraping || current.isSaving) return false

        val parsedAvgScore = averageScore.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        val avgScoreInvalid = averageScore.trim().isNotEmpty() && (parsedAvgScore == null || parsedAvgScore !in 0..100)
        val cleanGenres = genres.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val coercedRepeat = repeat.coerceAtLeast(0)
        val cleanCountry = normalizeCountryBadge(countryOfOrigin)

        val unchanged = current.sourceUrl.trim() == sourceUrl.trim() &&
            current.mediaType == mediaType &&
            current.typeId == typeId &&
            current.formatId == formatId &&
            current.countryOfOrigin == cleanCountry &&
            current.title.trim() == title.trim() &&
            current.author.trim() == author.trim() &&
            current.totalItems.trim() == totalItems.trim() &&
            current.secondaryProgressTotal.trim() == secondaryProgressTotal.trim() &&
            current.description.trim() == description.trim() &&
            current.isAdult == isAdult &&
            current.averageScore == parsedAvgScore &&
            current.genres == cleanGenres &&
            current.tags == cleanTags &&
            current.repeat == coercedRepeat &&
            current.volumesEnabled == volumesEnabled
        if (unchanged) return true

        val candidate = current.copy(
            sourceUrl = sourceUrl,
            mediaType = mediaType,
            typeId = typeId,
            formatId = formatId,
            countryOfOrigin = cleanCountry,
            title = title,
            author = author,
            totalItems = totalItems,
            secondaryProgressTotal = secondaryProgressTotal,
            description = description,
            isAdult = isAdult,
            averageScore = parsedAvgScore,
            genres = cleanGenres,
            tags = cleanTags,
            repeat = coercedRepeat,
            volumesEnabled = volumesEnabled,
            errorMsg = null,
        )
        if (avgScoreInvalid) {
            _uiState.value = candidate.copy(errorMsg = "Average score must be between 0 and 100")
            return false
        }
        val validationError = validateMetadata(candidate)
        if (validationError != null) {
            _uiState.value = candidate.copy(errorMsg = validationError)
            return false
        }

        _uiState.value = candidate
        if (typeId != current.typeId || formatId != current.formatId) {
            observeTypeFormats(typeId, formatId)
        }
        if (!candidate.isNew) {
            save(exitOnSuccess = false)
        }
        return true
    }

    private fun formatIdToDomainFormat(formatId: String?): String = when (formatId?.lowercase()) {
        null, "" -> ""
        "typ_novel_ln" -> "LIGHT_NOVEL"
        "typ_novel_kr", "typ_novel_cn" -> "WEB_NOVEL"
        "typ_manga", "typ_manga_jp" -> "MANGA"
        "typ_manhwa" -> "MANHWA"
        "typ_manhua" -> "MANHUA"
        "typ_tv", "typ_anime_series" -> "TV"
        "typ_anime_movie" -> "MOVIE"
        "typ_anime_ova" -> "OVA"
        else -> if (formatId.startsWith("typ_", ignoreCase = true)) "" else formatId.uppercase()
    }

    fun save(exitOnSuccess: Boolean = true, allowDuplicate: Boolean = false) {
        val state = _uiState.value
        val validationError = validateMetadata(state)
        if (validationError != null) {
            _uiState.value = _uiState.value.copy(errorMsg = validationError)
            return
        }
        if (state.isSaving) {
            if (!exitOnSuccess) {
                notesFlow.value = null
                pendingAutoSave = true
            }
            return
        }
        if (state.isScraping) return
        notesFlow.value = null

        _uiState.value = _uiState.value.copy(isSaving = true, errorMsg = null)

        viewModelScope.launch {
            if (state.isNew && !allowDuplicate) {
                val duplicates = findDuplicateCandidates(
                    title = state.title,
                    alternativeTitles = state.alternativeTitles + listOfNotNull(
                        state.titleRomaji.trim().takeIf { it.isNotEmpty() },
                        state.titleNative.trim().takeIf { it.isNotEmpty() },
                    ),
                    sourceUrl = state.sourceUrl,
                    existingItems = repository.getAll(),
                )
                if (duplicates.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        duplicateCandidates = duplicates,
                        isSaving = false,
                    )
                    return@launch
                }
            }
            val totalVal = state.parsedTotal
            val progressVal = state.parsedProgress ?: 0

            val existing = originalItem
            val selectedCountry = normalizeCountryBadge(state.countryOfOrigin)
            val isBuiltInManga = isBuiltInTypeId(state.typeId) && state.mediaType == MediaType.MANGA
            val resolvedFormat: String
            val resolvedCountry: String?
            if (isBuiltInManga) {
                if (state.formatId == null) {
                    when (selectedCountry) {
                        "KR" -> {
                            resolvedFormat = "MANHWA"
                            resolvedCountry = "KR"
                        }
                        "CN", "TW" -> {
                            resolvedFormat = "MANHUA"
                            resolvedCountry = selectedCountry
                        }
                        else -> {
                            resolvedFormat = "MANGA"
                            resolvedCountry = selectedCountry
                        }
                    }
                } else {
                    resolvedFormat = formatIdToDomainFormat(state.formatId)
                    resolvedCountry = when (resolvedFormat) {
                        "MANHWA" -> "KR"
                        "MANHUA" -> selectedCountry?.takeIf { it == "CN" || it == "TW" } ?: "CN"
                        "MANGA" -> selectedCountry?.takeIf { it !in setOf("KR", "CN", "TW") }
                        else -> selectedCountry
                    }
                }
            } else {
                resolvedFormat = if (state.formatId == null) "" else formatIdToDomainFormat(state.formatId)
                resolvedCountry = selectedCountry
            }

            val romaji = state.titleRomaji.trim().ifEmpty { state.alternativeTitles.getOrNull(0) ?: "" }
            val english = state.alternativeTitles.getOrNull(1) ?: ""
            val native = state.titleNative.trim().ifEmpty { state.alternativeTitles.getOrNull(2) ?: "" }
            val rest = if (state.alternativeTitles.size > 3) state.alternativeTitles.subList(3, state.alternativeTitles.size) else emptyList()

            val altTitles = if (romaji.isNotBlank() || english.isNotBlank() || native.isNotBlank() || rest.isNotEmpty()) {
                listOf(romaji, english, native) + rest
            } else {
                emptyList()
            }

            val targetId = existing?.id ?: state.id.ifBlank { UUID.randomUUID().toString() }
            val persistedCoverPath = promoteTempCoverIfNeeded(targetId, state.coverImagePath)
            if (persistedCoverPath != state.coverImagePath) {
                _uiState.update { it.copy(coverImagePath = persistedCoverPath) }
            }

            val now = System.currentTimeMillis()
            var item = if (existing != null) {
                val candidate = existing.copy(
                    type = state.typeId,
                    format = resolvedFormat,
                    countryOfOrigin = resolvedCountry,
                    title = state.title.trim(),
                    alternativeTitles = altTitles,
                    sourceUrl = state.sourceUrl.trim().ifEmpty { null },
                    coverImagePath = persistedCoverPath,
                    coverImageUrl = state.coverImageUrl.ifEmpty { null },
                    currentProgress = progressVal,
                    totalItems = totalVal,
                    progress = progressVal.toDouble(),
                    progressTotal = totalVal?.toDouble(),
                    secondaryProgress = state.parsedSecondaryProgress ?: 0.0,
                    secondaryProgressTotal = state.parsedSecondaryTotal,
                    lengthUnitOverride = existing.lengthUnitOverride,
                    actionOverride = state.actionOverride,
                    playbackSpeed = state.playbackSpeed,
                    avgChapterLength = state.avgChapterLength.toIntOrNull(),
                    userStatus = state.userStatus,
                    rating = state.rating,
                    repeat = state.repeat,
                    notes = state.notes,
                    genres = state.genres,
                    tags = state.tags,
                    author = state.author.trim(),
                    description = state.description.trim(),
                    startDate = state.startDate,
                    endDate = state.endDate,
                    isAdult = state.isAdult,
                    averageScore = state.averageScore,
                )
                val candidateWithVolume = if (state.volumesEnabled) {
                    candidate.withExtra("volumes_enabled", "true")
                } else {
                    candidate.withoutExtra("volumes_enabled")
                }
                val bannerChanged = (state.bannerImage?.trim()?.ifEmpty { null }) != existing.getExtra("banner_image")
                val volumeChanged = candidateWithVolume.getExtra("volumes_enabled") != existing.getExtra("volumes_enabled")
                val candidateWithBanner = if (!state.bannerImage.isNullOrBlank()) {
                    candidateWithVolume.withExtra("banner_image", state.bannerImage!!)
                } else {
                    candidateWithVolume
                }

                val userdataChanged = candidateWithBanner.hasUserdataChangedFrom(existing)
                val itemDataChanged = candidateWithBanner.hasItemDataChangedFrom(existing) || bannerChanged || volumeChanged

                if (!userdataChanged && !itemDataChanged) {
                    if (exitOnSuccess) {
                        _uiState.value = _uiState.value.copy(id = existing.id, isDone = true, isSaving = false)
                    } else {
                        _uiState.value = _uiState.value.copy(id = existing.id, isNew = false, isSaving = false)
                    }
                    drainPendingAutoSave(exitOnSuccess)
                    return@launch
                }

                val newLastUpdated = if (userdataChanged) now else existing.lastUpdated

                candidateWithBanner.copy(
                    lastUpdated = newLastUpdated
                )
            } else {
                val newItem = MediaItem(
                    id = targetId,
                    type = state.typeId,
                    format = resolvedFormat,
                    countryOfOrigin = resolvedCountry,
                    title = state.title.trim(),
                    alternativeTitles = altTitles,
                    sourceUrl = state.sourceUrl.trim().ifEmpty { null },
                    coverImagePath = persistedCoverPath,
                    coverImageUrl = state.coverImageUrl.ifEmpty { null },
                    currentProgress = progressVal,
                    totalItems = totalVal,
                    progress = progressVal.toDouble(),
                    progressTotal = totalVal?.toDouble(),
                    secondaryProgress = state.parsedSecondaryProgress ?: 0.0,
                    secondaryProgressTotal = state.parsedSecondaryTotal,
                    lengthUnitOverride = if (state.volumesEnabled) "track_volumes" else null,
                    actionOverride = state.actionOverride,
                    playbackSpeed = state.playbackSpeed,
                    avgChapterLength = state.avgChapterLength.toIntOrNull(),
                    userStatus = state.userStatus,
                    rating = state.rating,
                    repeat = state.repeat,
                    notes = state.notes,
                    genres = state.genres,
                    tags = state.tags,
                    author = state.author.trim(),
                    description = state.description.trim(),
                    startDate = state.startDate,
                    endDate = state.endDate,
                    lastUpdated = now,
                    dateAdded = now,
                    isAdult = state.isAdult,
                    averageScore = state.averageScore
                )
                val itemWithVolume = if (state.volumesEnabled) {
                    newItem.withExtra("volumes_enabled", "true")
                } else {
                    newItem
                }
                if (!state.bannerImage.isNullOrBlank()) {
                    itemWithVolume.withExtra("banner_image", state.bannerImage!!)
                } else {
                    itemWithVolume
                }
            }

            try {
                val wasNew = state.isNew
                val savedItem = if (state.isNew) {
                    repository.add(item)
                } else {
                    repository.update(item)
                    item
                }
                originalItem = savedItem
                if (exitOnSuccess) {
                    _uiState.value = _uiState.value.copy(id = savedItem.id, isDone = true, isSaving = false)
                } else {
                    _uiState.value = _uiState.value.copy(id = savedItem.id, isNew = false, isSaving = false)
                    if (wasNew) {
                        observeItem(savedItem.id)
                    }
                }
                if (wasNew && tokenStore?.isLoggedIn == true && tokenStore.trackOnAdd && savedItem.title.isNotBlank()) {
                    autoTrackMedia(savedItem.id, savedItem.title, savedItem.mediaType)
                }
                drainPendingAutoSave(exitOnSuccess)
            } catch (e: Exception) {
                pendingAutoSave = false
                _uiState.value = _uiState.value.copy(
                    errorMsg = e.message ?: "Failed to save media item.",
                    isSaving = false,
                )
            }
        }
    }

    private fun drainPendingAutoSave(exitOnSuccess: Boolean) {
        if (pendingAutoSave && !exitOnSuccess && !_uiState.value.isDone) {
            pendingAutoSave = false
            autoSave()
        }
    }

    fun dismissDuplicateDialog() {
        _uiState.update { it.copy(duplicateCandidates = emptyList()) }
    }

    fun confirmSaveAnyway() {
        _uiState.update { it.copy(duplicateCandidates = emptyList()) }
        save(exitOnSuccess = true, allowDuplicate = true)
    }

    fun autoSave() {
        val state = _uiState.value
        if (state.isNew || state.isTitleBlank || state.id.isBlank()) return
        if (state.isSaving) {
            notesFlow.value = null
            pendingAutoSave = true
            return
        }
        save(exitOnSuccess = false)
    }

    fun syncWithAniList() {
        val mediaId = _uiState.value.id
        if (mediaId.isBlank() || _uiState.value.isSyncing) return
        val engine = syncEngine ?: return

        _uiState.value = _uiState.value.copy(isSyncing = true)
        viewModelScope.launch {
            try {
                val success = engine.pushDirtyItem(mediaId)
                if (!success) {
                    _uiState.value = _uiState.value.copy(errorMsg = "AniList sync failed.")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMsg = e.message ?: "AniList sync error.")
            } finally {
                _uiState.value = _uiState.value.copy(isSyncing = false)
            }
        }
    }

    fun acceptTrackerSuggestion() {
        val suggestion = _uiState.value.suggestedTracker ?: return
        val targetId = _uiState.value.id
        if (targetId.isBlank()) return
        val linkDao = mediaLinkDao ?: return

        viewModelScope.launch {
            val links = linkDao.getByMediaId(targetId)
            val suggestedLink = links.firstOrNull { it.id == suggestion.linkId } ?: return@launch

            // Fast forward progress if remote progress is higher (monotonic max)
            val localProgress = _uiState.value.currentProgress.toDoubleOrNull() ?: 0.0
            if (suggestion.progress > localProgress) {
                _uiState.value = _uiState.value.copy(currentProgress = suggestion.progress.toInt().toString())
                save(exitOnSuccess = false)
            }

            linkDao.upsert(
                suggestedLink.copy(
                    state = "LINKED",
                    syncStatus = "DIRTY_LOCAL",
                    updatedAt = System.currentTimeMillis()
                )
            )
            _uiState.value = _uiState.value.copy(suggestedTracker = null)
            syncWithAniList()
        }
    }

    fun dismissTrackerSuggestion() {
        val suggestion = _uiState.value.suggestedTracker ?: return
        val linkDao = mediaLinkDao ?: return
        viewModelScope.launch {
            linkDao.delete(suggestion.linkId)
            _uiState.value = _uiState.value.copy(suggestedTracker = null)
        }
    }

    fun searchAniListTracker(query: String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            _uiState.value = _uiState.value.copy(
                trackerSearchResults = emptyList(),
                trackerSearchError = null,
            )
            return
        }
        val anilistClient = client ?: return
        val mediaType = _uiState.value.mediaType.toAniListType(uppercase = true)

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSearchingTracker = true,
                trackerSearchError = null,
            )
            try {
                val results = withContext(ioDispatcher) {
                    anilistClient.searchMedia(cleanQuery, mediaType, perPage = 10)
                }
                _uiState.value = _uiState.value.copy(
                    trackerSearchResults = results,
                    isSearchingTracker = false,
                    trackerSearchError = null,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    trackerSearchResults = emptyList(),
                    isSearchingTracker = false,
                    trackerSearchError = e.message ?: "Search failed",
                )
            }
        }
    }

    fun clearTrackerSearchResults() {
        _uiState.value = _uiState.value.copy(
            trackerSearchResults = emptyList(),
            trackerSearchError = null,
        )
    }

    fun linkAniListId(remoteId: Long) {
        val targetId = _uiState.value.id
        if (targetId.isBlank() || _uiState.value.isNew) {
            _uiState.value = _uiState.value.copy(errorMsg = "Add media to library before linking tracker")
            return
        }
        val linkDao = mediaLinkDao ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val type = _uiState.value.mediaType.toAniListType(uppercase = false)

            // Remove any pending suggestion or old links for anilist on this item
            val existingLinks = linkDao.getByMediaId(targetId)
            existingLinks.filter { it.providerId == "anilist" }.forEach { linkDao.delete(it.id) }

            val newLink = MediaLinkEntity(
                id = UUID.randomUUID().toString(),
                mediaId = targetId,
                kind = "TRACKER",
                providerId = "anilist",
                remoteId = remoteId.toString(),
                remoteMediaListId = null,
                url = "https://anilist.co/$type/$remoteId",
                state = "LINKED",
                syncStatus = "DIRTY_LOCAL",
                lastSyncedAt = null,
                syncedSnapshot = "{}",
                createdAt = now,
                updatedAt = now,
            )
            linkDao.upsert(newLink)
            _uiState.value = _uiState.value.copy(suggestedTracker = null, trackerSearchResults = emptyList())
            syncWithAniList()
        }
    }

    private fun autoTrackMedia(mediaId: String, title: String, mediaType: MediaType) {
        val anilistClient = client ?: return
        val linkDao = mediaLinkDao ?: return
        viewModelScope.launch {
            try {
                val anilistType = mediaType.toAniListType(uppercase = true)
                val results = withContext(ioDispatcher) {
                    anilistClient.searchMedia(title.trim(), anilistType, perPage = 1)
                }
                val match = results.firstOrNull() ?: return@launch
                val now = System.currentTimeMillis()
                val type = mediaType.toAniListType(uppercase = false)

                val existing = linkDao.getByMediaId(mediaId)
                if (existing.none { it.providerId == "anilist" }) {
                    val newLink = MediaLinkEntity(
                        id = UUID.randomUUID().toString(),
                        mediaId = mediaId,
                        kind = "TRACKER",
                        providerId = "anilist",
                        remoteId = match.id.toString(),
                        remoteMediaListId = null,
                        url = "https://anilist.co/$type/${match.id}",
                        state = "LINKED",
                        syncStatus = "DIRTY_LOCAL",
                        lastSyncedAt = null,
                        syncedSnapshot = "{}",
                        createdAt = now,
                        updatedAt = now,
                    )
                    linkDao.upsert(newLink)
                    syncEngine?.pushDirtyItem(mediaId)
                }
            } catch (_: Exception) {
                // Silently ignore background auto-track failure
            }
        }
    }

    fun unlinkAniList() {
        val targetId = _uiState.value.id
        if (targetId.isBlank()) return
        val linkDao = mediaLinkDao ?: return
        viewModelScope.launch {
            val links = linkDao.getByMediaId(targetId)
            val link = links.firstOrNull { it.providerId == "anilist" && it.state == "LINKED" }
            if (link != null) {
                linkDao.delete(link.id)
                _uiState.value = _uiState.value.copy(
                    anilistMediaId = null,
                    anilistSyncStatus = null,
                    anilistLastSynced = null,
                )
            }
        }
    }

    fun deleteItem() {
        val id = _uiState.value.id
        if (id.isEmpty()) return

        _uiState.value = _uiState.value.copy(isSaving = true, showDeleteConfirm = false)
        viewModelScope.launch {
            try {
                repository.delete(id)
                _uiState.value = _uiState.value.copy(isDone = true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMsg = e.message ?: "Failed to delete item",
                    isSaving = false,
                )
            }
        }
    }

    fun checkBackPressAllowed(): Boolean {
        if (_uiState.value.isDone) return true

        val state = _uiState.value
        val isDirty = if (state.isNew) {
            state.title.isNotBlank() || state.sourceUrl.isNotBlank() || state.notes.isNotBlank()
        } else {
            val orig = originalItem ?: return true
            val normalizedStateFmt = normalizeInitialFormatId(
                typeId = state.typeId,
                typeName = state.availableTypes.firstOrNull { it.id.equals(state.typeId, ignoreCase = true) }?.name ?: state.mediaType.displayName,
                mediaType = state.mediaType,
                formatId = state.formatId,
            )
            val origTypeId = orig.type.ifBlank { orig.mediaType.name }
            val normalizedOrigFmt = normalizeInitialFormatId(
                typeId = origTypeId,
                typeName = state.availableTypes.firstOrNull { it.id.equals(origTypeId, ignoreCase = true) }?.name ?: orig.mediaType.displayName,
                mediaType = orig.mediaType,
                formatId = resolveFormatId(orig),
            )
            state.title.trim() != orig.title.trim() ||
            state.mediaType != orig.mediaType ||
            state.typeId != origTypeId ||
            state.alternativeTitles != orig.alternativeTitles ||
            state.titleRomaji.trim() != (orig.alternativeTitles.getOrNull(0) ?: "").trim() ||
            state.titleNative.trim() != (orig.alternativeTitles.getOrNull(2) ?: "").trim() ||
            normalizedStateFmt != normalizedOrigFmt ||
            normalizeCountryBadge(state.countryOfOrigin) != normalizeCountryBadge(orig.countryOfOrigin) ||
            state.bannerImage != orig.getExtra("banner_image") ||
            state.secondaryProgress != formatProgress(orig.secondaryProgress) ||
            state.secondaryProgressTotal != (orig.secondaryProgressTotal?.let { formatProgress(it) } ?: "") ||
            state.volumesEnabled != orig.isVolumesEnabled ||
            state.sourceUrl.trim() != (orig.sourceUrl ?: "").trim() ||
            state.coverImageUrl != (orig.coverImageUrl ?: "") ||
            state.currentProgress != orig.currentProgress.toString() ||
            state.totalItems.trim() != (orig.totalItems?.toString() ?: "").trim() ||
            state.userStatus != orig.userStatus ||
            state.rating != orig.rating ||
            state.repeat != orig.repeat ||
            state.isAdult != orig.isAdult ||
            state.averageScore != orig.averageScore ||
            state.notes != orig.notes ||
            state.author.trim() != orig.author.trim() ||
            state.description.trim() != orig.description.trim() ||
            state.genres != orig.genres ||
            state.tags != orig.tags ||
            state.startDate != orig.startDate ||
            state.endDate != orig.endDate
        }

        if (isDirty) {
            _uiState.value = _uiState.value.copy(showDiscardConfirm = true)
            return false
        }
        return true
    }

    fun onBackPress(): Boolean {
        flushNotes()
        return checkBackPressAllowed()
    }

    fun dismissDiscardConfirm() {
        _uiState.value = _uiState.value.copy(showDiscardConfirm = false)
    }

    fun showDeleteConfirm(show: Boolean) {
        _uiState.value = _uiState.value.copy(showDeleteConfirm = show)
    }

    private suspend fun promoteTempCoverIfNeeded(mediaId: String, currentPath: String): String =
        withContext(ioDispatcher) {
            val cache = coverCache ?: return@withContext currentPath
            val trimmed = currentPath.trim()
            if (trimmed.isBlank()) return@withContext currentPath

            val sourceFile = File(trimmed)
            if (!sourceFile.exists() || !sourceFile.isFile) return@withContext currentPath

            val isInCacheDir = runCatching {
                val cachePrefix = cacheDir.canonicalPath.trimEnd(File.separatorChar) + File.separatorChar
                sourceFile.canonicalPath.startsWith(cachePrefix)
            }.getOrDefault(sourceFile.parentFile == cacheDir)

            if (!isInCacheDir) return@withContext currentPath

            runCatching {
                sourceFile.inputStream().use { input ->
                    cache.setCustomCoverToCache(mediaId, input)
                }
                val permanentFile = cache.getCustomCoverFile(mediaId)
                if (permanentFile.exists()) {
                    sourceFile.delete()
                    permanentFile.absolutePath
                } else {
                    currentPath
                }
            }.getOrDefault(currentPath)
        }

    private suspend fun downloadImageToTemp(url: String): File? = withContext(ioDispatcher) {
        try {
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                val tempFile = File(cacheDir, "temp_cover_${UUID.randomUUID()}.jpg")
                FileOutputStream(tempFile).use { output ->
                    body.byteStream().copyTo(output)
                }
                tempFile
            }
        } catch (e: IOException) {
            null
        }
    }

    private fun guessTypeFromUrl(url: String): MediaType? {
        val lower = url.lowercase()
        return when {
            lower.contains("novelupdates.com") || lower.contains("royalroad.com") || lower.contains("wtr-lab.com") || lower.contains("lightnovelpub.com") -> MediaType.NOVEL
            lower.contains("mangadex.org") || lower.contains("manganato.com") || lower.contains("mangaupdates.com") || lower.contains("asuracomic.net") || lower.contains("reaperscans.com") -> MediaType.MANGA
            lower.contains("myanimelist.net/anime") || lower.contains("anilist.co/anime") -> MediaType.ANIME
            lower.contains("myanimelist.net/manga") || lower.contains("anilist.co/manga") -> MediaType.MANGA
            lower.contains("imdb.com") -> if (lower.contains("/episodes") || lower.contains("tvseries") || (lower.contains("title/tt") && lower.contains("tv"))) MediaType.TV else MediaType.MOVIE
            lower.contains("steamcharts.com") || lower.contains("steampowered.com") || lower.contains("gog.com") -> MediaType.GAME
            else -> null
        }
    }
}

/**
 * Matches [existingItems] across all media types by normalized source URL or
 * case-insensitive title / alternative title (matching Komikku's cross-source duplicate check).
 */
internal fun findDuplicateCandidates(
    title: String,
    alternativeTitles: List<String> = emptyList(),
    sourceUrl: String? = null,
    existingItems: List<MediaItem>,
): List<MediaItem> {
    val targetTitles = (listOf(title) + alternativeTitles)
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .toSet()
    val targetUrl = sourceUrl
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let(UrlNormalizer::normalize)

    if (targetTitles.isEmpty() && targetUrl == null) return emptyList()

    return existingItems.filter { existing ->
        val urlMatch = targetUrl != null &&
            existing.sourceUrl
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let(UrlNormalizer::normalize) == targetUrl
        if (urlMatch) return@filter true

        val existingTitles = (listOf(existing.title) + existing.alternativeTitles)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
        existingTitles.any { it in targetTitles }
    }
}

