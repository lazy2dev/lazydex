package app.lazydex.data.repository

import android.content.Context
import androidx.room.withTransaction
import app.lazydex.data.local.LazyDexDatabase
import app.lazydex.data.local.converter.Converters
import app.lazydex.data.local.dao.ActivityDao
import app.lazydex.data.local.dao.AppSettingDao
import app.lazydex.data.local.dao.MediaItemDao
import app.lazydex.data.local.dao.MediaLinkDao
import app.lazydex.data.local.dao.TypeConfigDao
import app.lazydex.data.local.entity.ActiveMediaItemView
import app.lazydex.data.local.entity.ActivityEntity
import app.lazydex.data.local.entity.MediaItemEntity
import app.lazydex.data.local.entity.TypeConfigEntity
import app.lazydex.data.local.entity.UserDataEntity
import app.lazydex.data.tracker.anilist.AnilistTokenStore
import app.lazydex.data.tracker.service.DelayedTrackingStore
import app.lazydex.data.tracker.service.DelayedTrackingUpdateJob
import app.lazydex.data.tracker.sync.AnilistSyncEngine
import app.lazydex.data.tracker.sync.TrackChapter
import app.lazydex.domain.model.ActivityDatePoint
import app.lazydex.domain.model.ActivityLog
import kotlin.math.abs
import app.lazydex.domain.model.LengthUnit
import app.lazydex.domain.model.MediaItem
import app.lazydex.util.fuzzyDateToMillis
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.ResolvedTypeConfig
import app.lazydex.domain.model.StatusFilter
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.UserStatus
import app.lazydex.domain.model.resolveMediaType
import app.lazydex.domain.repository.MediaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID

class MediaRepositoryImpl(
    private val context: Context? = null,
    private val db: LazyDexDatabase? = null,
    private val dao: MediaItemDao,
    private val linkDao: MediaLinkDao,
    private val activityDao: ActivityDao,
    private val settingDao: AppSettingDao,
    private val typeConfigDao: TypeConfigDao? = null,
    private val syncEngine: AnilistSyncEngine? = null,
    private val trackChapter: TrackChapter? = null,
    private val tokenStore: AnilistTokenStore? = null,
    private val syncScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val transactionRunner: (suspend (suspend () -> Any?) -> Any?)? = null,
    private val delayedTrackingStore: DelayedTrackingStore? = null,
    private val scheduleRetryJob: (Context) -> Unit = DelayedTrackingUpdateJob::setupTask
) : MediaRepository {

    private val converters = Converters()

    private suspend fun <T> runInTransaction(block: suspend () -> T): T {
        val runner = transactionRunner
        if (runner != null) {
            @Suppress("UNCHECKED_CAST")
            return runner { block() } as T
        }
        val database = db
        if (database != null) {
            return database.withTransaction { block() }
        }
        return block()
    }

    override fun observeAll(): Flow<List<MediaItem>> = dao.observeAll()
        .map { list -> list.map { it.toDomain() } }
        .distinctUntilChanged()

    override fun observeHistory(): Flow<List<MediaItem>> = dao.observeHistory()
        .map { list -> list.map { it.toDomain() } }
        .distinctUntilChanged()

    override fun observeByType(type: String): Flow<List<MediaItem>> = dao.observeByType(type)
        .map { list -> list.map { it.toDomain() } }
        .distinctUntilChanged()

    override fun observeByType(mediaType: MediaType): Flow<List<MediaItem>> {
        val type = mediaTypeToDbType(mediaType)
        return dao.observeByType(type)
            .map { list -> list.map { it.toDomain() } }
            .distinctUntilChanged()
    }

    override fun observeByTypeId(typeId: String): Flow<List<MediaItem>> {
        val (type, format) = resolveTypeAndFormat(typeId)
        return observeFiltered(type, format, StatusFilter.ALL)
    }

    override fun observeFiltered(mediaType: MediaType?, statusFilter: StatusFilter): Flow<List<MediaItem>> {
        val type = mediaType?.let { mediaTypeToDbType(it) }
        return observeFiltered(type, null, statusFilter)
    }

    override fun observeFiltered(type: String?, format: String?, statusFilter: StatusFilter): Flow<List<MediaItem>> {
        val filterType = if (statusFilter == StatusFilter.ALL) "ALL" else statusFilter.name
        return dao.observeFiltered(type, format, filterType)
            .map { list -> list.map { it.toDomain() } }
            .distinctUntilChanged()
    }

    override fun observeFilteredByTypeId(typeId: String?, statusFilter: StatusFilter): Flow<List<MediaItem>> {
        val (type, format) = resolveTypeAndFormat(typeId)
        return observeFiltered(type, format, statusFilter)
    }

    override fun observeById(id: String): Flow<MediaItem?> = dao.observeById(id)
        .map { it?.toDomain() }
        .distinctUntilChanged()

    override fun observeCount(): Flow<Int> = dao.observeCount().distinctUntilChanged()

    override fun observeTypeCounts(): Flow<Map<MediaType, Int>> = dao.observeTypeCounts()
        .map { list ->
            val counts = list
                .groupingBy { resolveMediaType(it.type) }
                .fold(0) { acc, tc -> acc + tc.count }
            MediaType.entries.associateWith { counts[it] ?: 0 }
        }
        .flowOn(Dispatchers.IO)
        .distinctUntilChanged()

    override fun observeRawTypeCounts(): Flow<Map<String, Int>> = dao.observeTypeCounts()
        .map { list ->
            list.groupingBy { it.type.uppercase() }
                .fold(0) { acc, tc -> acc + tc.count }
        }
        .flowOn(Dispatchers.IO)
        .distinctUntilChanged()

    override fun observeStatusCounts(mediaType: MediaType?): Flow<Map<StatusFilter, Int>> {
        val type = mediaType?.let { mediaTypeToDbType(it) }
        return dao.observeStatusCounts(type)
            .map { list ->
                val raw = list.associate { it.userStatus to it.count }
                val current = (raw["CURRENT"] ?: 0) + (raw["READING"] ?: 0) + (raw["WATCHING"] ?: 0) + (raw["PLAYING"] ?: 0) + (raw["IN_PROGRESS"] ?: 0)
                val planning = (raw["PLANNING"] ?: 0) + (raw["PLAN_TO"] ?: 0)
                val paused = (raw["PAUSED"] ?: 0) + (raw["ON_HOLD"] ?: 0)
                val completed = raw["COMPLETED"] ?: 0
                val dropped = raw["DROPPED"] ?: 0
                val repeating = raw["REPEATING"] ?: 0
                val allCount = current + planning + paused + completed + dropped + repeating
                mapOf(
                    StatusFilter.ALL to allCount,
                    StatusFilter.CURRENT to current,
                    StatusFilter.PLANNING to planning,
                    StatusFilter.COMPLETED to completed,
                    StatusFilter.PAUSED to paused,
                    StatusFilter.DROPPED to dropped,
                    StatusFilter.REPEATING to repeating
                )
            }
            .flowOn(Dispatchers.IO)
            .distinctUntilChanged()
    }

    override fun observeDistinctGenres(mediaType: MediaType?): Flow<List<String>> {
        val type = mediaType?.let { mediaTypeToDbType(it) }
        val source = if (type != null) dao.observeByType(type) else dao.observeAll()
        return source.map { entities ->
            entities.flatMap { converters.toList(it.genres) }
                .distinctBy { it.lowercase() }
                .sorted()
        }.flowOn(Dispatchers.IO).distinctUntilChanged()
    }

    override fun observeDistinctTags(mediaType: MediaType?): Flow<List<String>> {
        val type = mediaType?.let { mediaTypeToDbType(it) }
        val source = if (type != null) dao.observeByType(type) else dao.observeAll()
        return source.map { entities ->
            entities.flatMap { converters.toList(it.tags) }
                .distinctBy { it.lowercase() }
                .sorted()
        }.flowOn(Dispatchers.IO).distinctUntilChanged()
    }

    private val staticTopLevelTypes = listOf(
        TypeConfig(id = "NOVEL", name = "Novel", icon = "book", unitName = "Chapter", actionVerb = "Read", sortOrder = 0),
        TypeConfig(id = "MANGA", name = "Manga", icon = "image", unitName = "Chapter", actionVerb = "Read", sortOrder = 1),
        TypeConfig(id = "ANIME", name = "Anime", icon = "tv", unitName = "Episode", actionVerb = "Watch", sortOrder = 2),
        TypeConfig(id = "MOVIE", name = "Movie", icon = "movie", unitName = "Movie", actionVerb = "Watch", sortOrder = 3),
        TypeConfig(id = "TV", name = "TV", icon = "tv", unitName = "Episode", actionVerb = "Watch", sortOrder = 4),
        TypeConfig(id = "GAME", name = "Game", icon = "gamepad", unitName = "Hour", actionVerb = "Play", sortOrder = 5)
    )

    private val staticFormats = mapOf(
        "NOVEL" to listOf(
            TypeConfig(id = "LIGHT_NOVEL", parentId = "NOVEL", name = "Light Novel", unitName = "Volume", sortOrder = 0),
            TypeConfig(id = "WEB_NOVEL", parentId = "NOVEL", name = "Web Novel", unitName = "Chapter", sortOrder = 1)
        ),
        "MANGA" to listOf(
            TypeConfig(id = "MANGA", parentId = "MANGA", name = "Manga", unitName = "Volume", sortOrder = 0),
            TypeConfig(id = "MANHWA", parentId = "MANGA", name = "Manhwa", unitName = "Chapter", sortOrder = 1),
            TypeConfig(id = "MANHUA", parentId = "MANGA", name = "Manhua", unitName = "Chapter", sortOrder = 2),
            TypeConfig(id = "ONE_SHOT", parentId = "MANGA", name = "One Shot", unitName = "Chapter", sortOrder = 3)
        ),
        "ANIME" to listOf(
            TypeConfig(id = "TV", parentId = "ANIME", name = "TV Series", unitName = "Episode", sortOrder = 0),
            TypeConfig(id = "MOVIE", parentId = "ANIME", name = "Movie", unitName = "Minute", sortOrder = 1),
            TypeConfig(id = "OVA", parentId = "ANIME", name = "OVA / Special", unitName = "Episode", sortOrder = 2)
        ),
        "GAME" to listOf(
            TypeConfig(id = "PC", parentId = "GAME", name = "PC", unitName = "Hour", sortOrder = 0),
            TypeConfig(id = "ANDROID", parentId = "GAME", name = "Android", unitName = "Hour", sortOrder = 1),
            TypeConfig(id = "CONSOLE", parentId = "GAME", name = "Console", unitName = "Hour", sortOrder = 2),
            TypeConfig(id = "WEB", parentId = "GAME", name = "Web", unitName = "Hour", sortOrder = 3),
            TypeConfig(id = "CROSS_PLATFORM", parentId = "GAME", name = "Cross Platform", unitName = "Hour", sortOrder = 4)
        )
    )

    override fun observeTypeConfigs(): Flow<List<TypeConfig>> {
        val daoFlow = typeConfigDao?.observeTopLevelTypes()?.map { entities ->
            entities.map { it.toDomain() } + staticFormats.values.flatten()
        }
        return daoFlow ?: flowOf(staticTopLevelTypes + staticFormats.values.flatten())
    }

    override fun observeTopLevelTypes(): Flow<List<TypeConfig>> {
        return typeConfigDao?.observeTopLevelTypes()
            ?.map { entities ->
                if (entities.isEmpty()) staticTopLevelTypes else entities.map { it.toDomain() }
            }
            ?.distinctUntilChanged()
            ?: flowOf(staticTopLevelTypes)
    }

    private fun validateTypeName(name: String, existing: List<TypeConfigEntity>, editingId: String? = null) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Type name cannot be empty" }
        val builtInReserved = MediaType.entries.any { builtIn ->
            (builtIn.name.equals(trimmed, ignoreCase = true) ||
                builtIn.displayName.equals(trimmed, ignoreCase = true)) &&
                !builtIn.name.equals(editingId, ignoreCase = true)
        }
        require(!builtInReserved) { "\"$trimmed\" is a reserved built-in type name" }
        val duplicate = existing.any {
            it.name.trim().equals(trimmed, ignoreCase = true) && !it.id.equals(editingId, ignoreCase = true)
        }
        require(!duplicate) { "A type named \"$trimmed\" already exists" }
    }

    override suspend fun createCustomType(
        name: String,
        unitName: String,
        actionVerb: String,
        icon: String,
    ): TypeConfig = withContext(Dispatchers.IO) {
        val typeDao = requireNotNull(typeConfigDao) { "TypeConfigDao not configured" }
        val trimmedName = name.trim()
        val existing = typeDao.getAll()
        validateTypeName(trimmedName, existing)
        val now = System.currentTimeMillis()
        val nextSortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val entity = TypeConfigEntity(
            id = "CUSTOM_${UUID.randomUUID().toString().replace("-", "").take(8).uppercase()}",
            name = trimmedName,
            icon = icon.trim().ifEmpty { "folder" },
            unitName = unitName.trim().ifEmpty { "Item" },
            actionVerb = actionVerb.trim().ifEmpty { "Track" },
            isBuiltIn = false,
            isHidden = false,
            sortOrder = nextSortOrder,
            createdAt = now,
            updatedAt = now,
        )
        typeDao.upsert(entity)
        entity.toDomain()
    }

    override suspend fun updateType(
        id: String,
        name: String,
        unitName: String,
        actionVerb: String,
        icon: String,
    ) = withContext(Dispatchers.IO) {
        val typeDao = requireNotNull(typeConfigDao) { "TypeConfigDao not configured" }
        val trimmedName = name.trim()
        val existing = typeDao.getAll()
        validateTypeName(trimmedName, existing, editingId = id)
        typeDao.updateMetadata(
            id = id,
            name = trimmedName,
            unitName = unitName.trim().ifEmpty { "Item" },
            actionVerb = actionVerb.trim().ifEmpty { "Track" },
            icon = icon.trim().ifEmpty { "folder" },
            now = System.currentTimeMillis(),
        )
    }

    override suspend fun setTypeHidden(id: String, hidden: Boolean) = withContext(Dispatchers.IO) {
        val typeDao = requireNotNull(typeConfigDao) { "TypeConfigDao not configured" }
        if (hidden) {
            val target = typeDao.getById(id)
            if (target != null && !target.isHidden && typeDao.countVisible() <= 1) {
                throw IllegalStateException("At least one type must remain visible")
            }
        }
        typeDao.setHidden(id = id, hidden = hidden, now = System.currentTimeMillis())
    }

    override suspend fun reorderTypes(orderedIds: List<String>) = withContext(Dispatchers.IO) {
        val typeDao = requireNotNull(typeConfigDao) { "TypeConfigDao not configured" }
        if (orderedIds.isEmpty()) return@withContext
        typeDao.reorderAll(orderedIds = orderedIds, now = System.currentTimeMillis())
    }

    override suspend fun deleteCustomType(id: String) = withContext(Dispatchers.IO) {
        val typeDao = requireNotNull(typeConfigDao) { "TypeConfigDao not configured" }
        val existing = typeDao.getById(id) ?: return@withContext
        require(!existing.isBuiltIn) { "Built-in types cannot be deleted" }
        val now = System.currentTimeMillis()
        runInTransaction {
            typeDao.reassignMediaType(oldType = existing.id, newType = "NOVEL", now = now)
            typeDao.deleteCustomById(existing.id)
        }
        Unit
    }

    override fun observeFormats(parentId: String): Flow<List<TypeConfig>> {
        val normalizedParent = resolveTypeAndFormat(parentId).first ?: parentId.uppercase()
        return flowOf(staticFormats[normalizedParent] ?: emptyList())
    }

    override fun observeResolvedConfig(typeId: String): Flow<ResolvedTypeConfig> = flow {
        emit(getResolvedConfig(typeId))
    }

    override suspend fun getResolvedConfig(typeId: String): ResolvedTypeConfig {
        val customOrDb = typeConfigDao?.getById(typeId)
        if (customOrDb != null && !customOrDb.isBuiltIn) {
            return ResolvedTypeConfig(
                typeId = customOrDb.id,
                topLevelId = customOrDb.id,
                displayName = customOrDb.name,
                icon = customOrDb.icon,
                unitName = customOrDb.unitName,
                secondaryUnitName = null,
                actionVerb = customOrDb.actionVerb,
                hasSecondaryProgress = false,
                hasCharEstimate = false,
                hasAudioSpeed = false,
                lengthUnit = LengthUnit.WORDS,
            )
        }
        val (type, format) = resolveTypeAndFormat(typeId)
        val actualType = type ?: "NOVEL"
        return when (actualType) {
            "MANGA" -> ResolvedTypeConfig(
                typeId = typeId,
                topLevelId = "MANGA",
                displayName = format ?: "Manga",
                icon = "image",
                unitName = "Chapter",
                secondaryUnitName = if (format == null || format == "MANGA") "Volume" else null,
                actionVerb = "Read",
                hasSecondaryProgress = true,
                hasCharEstimate = false,
                hasAudioSpeed = false,
                lengthUnit = LengthUnit.WORDS
            )
            "ANIME" -> ResolvedTypeConfig(
                typeId = typeId,
                topLevelId = "ANIME",
                displayName = format ?: "Anime",
                icon = "tv",
                unitName = if (format == "MOVIE") "Minute" else "Episode",
                secondaryUnitName = null,
                actionVerb = "Watch",
                hasSecondaryProgress = false,
                hasCharEstimate = false,
                hasAudioSpeed = false,
                lengthUnit = LengthUnit.WORDS
            )
            "MOVIE" -> ResolvedTypeConfig(
                typeId = typeId,
                topLevelId = "MOVIE",
                displayName = format ?: "Movie",
                icon = "movie",
                unitName = "Movie",
                secondaryUnitName = null,
                actionVerb = "Watch",
                hasSecondaryProgress = false,
                hasCharEstimate = false,
                hasAudioSpeed = false,
                lengthUnit = LengthUnit.WORDS
            )
            "TV" -> ResolvedTypeConfig(
                typeId = typeId,
                topLevelId = "TV",
                displayName = format ?: "TV",
                icon = "tv",
                unitName = "Episode",
                secondaryUnitName = null,
                actionVerb = "Watch",
                hasSecondaryProgress = false,
                hasCharEstimate = false,
                hasAudioSpeed = false,
                lengthUnit = LengthUnit.WORDS
            )
            "GAME" -> ResolvedTypeConfig(
                typeId = typeId,
                topLevelId = "GAME",
                displayName = format ?: "Game",
                icon = "gamepad",
                unitName = "Hour",
                secondaryUnitName = null,
                actionVerb = "Play",
                hasSecondaryProgress = false,
                hasCharEstimate = false,
                hasAudioSpeed = false,
                lengthUnit = LengthUnit.WORDS
            )
            else -> ResolvedTypeConfig(
                typeId = typeId,
                topLevelId = "NOVEL",
                displayName = format ?: "Novel",
                icon = "book",
                unitName = "Chapter",
                secondaryUnitName = if (format == "LIGHT_NOVEL") "Volume" else null,
                actionVerb = "Read",
                hasSecondaryProgress = false,
                hasCharEstimate = true,
                hasAudioSpeed = true,
                lengthUnit = LengthUnit.WORDS
            )
        }
    }

    override fun observeActivity(mediaId: String): Flow<List<ActivityLog>> = activityDao.observeByMediaId(mediaId)
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.IO)
        .distinctUntilChanged()

    override fun observeActivityPoints(startMs: Long?, endMs: Long?): Flow<List<ActivityDatePoint>> =
        activityDao.observeActivityPoints(startMs, endMs)
            .flowOn(Dispatchers.IO)
            .distinctUntilChanged()

    override suspend fun getTimeSpentMinutes(mediaId: String): Pair<Double, Double> = withContext(Dispatchers.IO) {
        val updates = activityDao.getCountedProgressUpdates(mediaId)
        var readMinutes = 0.0
        var listenMinutes = 0.0

        for (act in updates) {
            val delta = act.delta ?: continue
            if (delta <= 0.0) continue
            val actMode = act.mode?.uppercase() ?: "READ"
            val length = act.lengthSnapshot?.toDouble() ?: 0.0

            if (length > 0.0) {
                val rate = act.rateSnapshot ?: if (actMode == "LISTEN") 250.0 else 500.0
                val spd = if (actMode == "LISTEN") (act.speed ?: 1.0) else 1.0
                val minutes = (delta * length) / (rate * spd)
                if (actMode == "LISTEN") {
                    listenMinutes += minutes
                } else {
                    readMinutes += minutes
                }
            }
        }
        Pair(readMinutes, listenMinutes)
    }

    override suspend fun getById(id: String): MediaItem? = withContext(Dispatchers.IO) {
        dao.getActiveById(id)?.toDomain() ?: dao.getById(id)?.let { media ->
            media.toDomain(dao.getUserData(id))
        }
    }

    override suspend fun getAll(): List<MediaItem> = withContext(Dispatchers.IO) {
        dao.getAll().map { it.toDomain() }
    }

    override suspend fun getLinkedMediaIds(providerId: String): Set<String> = withContext(Dispatchers.IO) {
        linkDao.getByProviderId(providerId).map { it.mediaId }.toSet()
    }

    private fun shouldAutoPush(
        isCompleted: Boolean,
        isCompletionTransition: Boolean = isCompleted
    ): Boolean {
        val store = tokenStore ?: return true
        if (!store.isLoggedIn) return false
        if (isCompleted && isCompletionTransition && store.autoUpdateOnMarkRead != "ALWAYS") {
            return false
        }
        return store.autoUpdateAfterReading
    }

    private fun launchPush(
        mediaId: String,
        fallbackStatus: String? = null,
        progressForRetry: Double? = null
    ) {
        syncScope.launch {
            runCatching {
                val ctx = context
                if (progressForRetry != null && trackChapter != null && ctx != null) {
                    trackChapter.await(ctx, mediaId, progressForRetry, setupJobOnFailure = true)
                    return@runCatching
                }
                val engine = syncEngine ?: return@runCatching
                val pushed = engine.pushDirtyItem(mediaId)
                val store = delayedTrackingStore ?: ctx?.let { DelayedTrackingStore(it) }
                if (pushed) {
                    store?.remove(mediaId)
                } else if (ctx != null && store != null) {
                    when {
                        fallbackStatus != null -> store.addStatus(mediaId, fallbackStatus)
                        progressForRetry != null -> store.addProgress(mediaId, progressForRetry)
                        else -> store.addStatus(mediaId, "SYNC")
                    }
                    scheduleRetryJob(ctx)
                }
            }.onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                android.util.Log.w("MediaRepositoryImpl", "launchPush failed for $mediaId", error)
            }
        }
    }

    override suspend fun add(item: MediaItem): MediaItem = withContext(Dispatchers.IO) {
        val normalized = item.normalize()
        val now = System.currentTimeMillis()
        val mediaEntity = normalized.toEntity()
        val userEntity = normalized.toUserDataEntity(
            updatedAtOverride = now
        )

        runInTransaction {
            dao.upsert(mediaEntity)
            dao.upsertUserData(userEntity)
        }

        if (shouldAutoPush(isCompleted = normalized.userStatus == UserStatus.COMPLETED) &&
            linkDao.getByMediaId(item.id).any { it.providerId == AnilistSyncEngine.PROVIDER_ID && it.state == "LINKED" }
        ) {
            launchPush(item.id, fallbackStatus = normalized.userStatus.name)
        }

        normalized
    }

    override suspend fun update(item: MediaItem) = withContext(Dispatchers.IO) {
        val normalized = item.normalize()
        val existingActive = dao.getActiveById(item.id)
        val currentDomain = existingActive?.toDomain()
        val currentUserData = dao.getUserData(item.id)

        if (currentDomain == null) {
            val now = System.currentTimeMillis()
            runInTransaction {
                dao.upsert(normalized.toEntity().copy(updatedAt = now))
                dao.upsertUserData(
                    normalized.toUserDataEntity(
                        updatedAtOverride = now
                    )
                )
            }
            return@withContext
        }

        val userdataChanged = normalized.hasUserdataChangedFrom(currentDomain)
        val itemDataChanged = normalized.hasItemDataChangedFrom(currentDomain)

        if (!userdataChanged && !itemDataChanged) {
            return@withContext
        }

        val now = System.currentTimeMillis()
        val existingRawStatus = currentUserData?.userStatus ?: currentDomain.userStatus.name
        val statusChanged = normalized.userStatus != currentDomain.userStatus
        val progressDelta = normalized.progress - currentDomain.progress
        var dirtyRows = 0

        runInTransaction {
            if (itemDataChanged) {
                dao.upsert(normalized.toEntity().copy(updatedAt = now))
            }

            if (userdataChanged) {
                val updatedUserData = normalized.toUserDataEntity(
                    updatedAtOverride = now,
                    existing = currentUserData
                )
                dao.upsertUserData(updatedUserData)

                dirtyRows = linkDao.updateSyncStatusByMediaId(item.id, "DIRTY_LOCAL", now)

                if (abs(progressDelta) > 1e-6) {
                    recordProgressActivity(
                        mediaId = item.id,
                        itemType = currentDomain.type,
                        avgChapterLength = currentDomain.avgChapterLength,
                        oldProgress = currentDomain.progress,
                        newProgress = normalized.progress,
                        delta = progressDelta,
                        mode = null,
                        speed = 1.0,
                        now = now
                    )
                }

                if (statusChanged) {
                    activityDao.upsert(
                        ActivityEntity(
                            id = UUID.randomUUID().toString(),
                            mediaId = item.id,
                            type = "STATUS_CHANGE",
                            oldValue = existingRawStatus,
                            newValue = normalized.userStatus.name,
                            counted = 0,
                            timestamp = now
                        )
                    )
                }
            }
        }

        if (dirtyRows > 0 && userdataChanged && shouldAutoPush(
                isCompleted = normalized.userStatus == UserStatus.COMPLETED,
                isCompletionTransition = statusChanged && normalized.userStatus == UserStatus.COMPLETED
            )
        ) {
            val retryProgress = if (!statusChanged && abs(progressDelta) > 1e-6) normalized.progress else null
            launchPush(
                mediaId = item.id,
                fallbackStatus = if (retryProgress == null) normalized.userStatus.name else null,
                progressForRetry = retryProgress
            )
        }
    }

    override suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.softDelete(id, now)
    }

    override suspend fun updateStatus(ids: Collection<String>, status: UserStatus) {
        withContext(Dispatchers.IO) {
            if (ids.isEmpty()) return@withContext
            val now = System.currentTimeMillis()
            val dirtyLinkedIds = mutableListOf<String>()

            runInTransaction {
                ids.forEach { id ->
                    val existingActive = dao.getActiveById(id) ?: return@forEach
                    val currentDomain = existingActive.toDomain()
                    val targetStatus = status

                    if (currentDomain.userStatus == targetStatus) return@forEach

                    val currentUserData = dao.getUserData(id)
                    val updated = currentDomain.copy(userStatus = targetStatus)
                    val updatedUserData = updated.toUserDataEntity(
                        updatedAtOverride = now,
                        existing = currentUserData
                    )
                    dao.upsertUserData(updatedUserData)
                    val dirtyRows = linkDao.updateSyncStatusByMediaId(id, "DIRTY_LOCAL", now)
                    if (dirtyRows > 0) {
                        dirtyLinkedIds.add(id)
                    }

                    activityDao.upsert(
                        ActivityEntity(
                            id = UUID.randomUUID().toString(),
                            mediaId = id,
                            type = "STATUS_CHANGE",
                            oldValue = currentDomain.userStatus.name,
                            newValue = targetStatus.name,
                            counted = 0,
                            timestamp = now
                        )
                    )
                }
            }

            if (dirtyLinkedIds.isNotEmpty() && shouldAutoPush(isCompleted = status == UserStatus.COMPLETED)) {
                dirtyLinkedIds.forEach { id ->
                    launchPush(id, fallbackStatus = status.name)
                }
            }
        }
    }

    override suspend fun updateRepeat(id: String, repeat: Int) {
        withContext(Dispatchers.IO) {
            val safeRepeat = repeat.coerceAtLeast(0)
            val now = System.currentTimeMillis()
            var shouldPush = false
            var fallbackStatus: String? = null
            runInTransaction {
                val existingUser = dao.getUserData(id) ?: return@runInTransaction
                if (existingUser.repeat == safeRepeat) return@runInTransaction

                val updatedUser = existingUser.copy(repeat = safeRepeat, updatedAt = now)
                dao.upsertUserData(updatedUser)
                val dirtyRows = linkDao.updateSyncStatusByMediaId(id, "DIRTY_LOCAL", now)
                if (dirtyRows > 0 && shouldAutoPush(
                        isCompleted = existingUser.userStatus == "COMPLETED",
                        isCompletionTransition = false
                    )
                ) {
                    shouldPush = true
                    fallbackStatus = existingUser.userStatus
                }
            }
            if (shouldPush) {
                launchPush(id, fallbackStatus = fallbackStatus)
            }
        }
    }

    override suspend fun deleteItems(ids: Collection<String>) {
        withContext(Dispatchers.IO) {
            if (ids.isEmpty()) return@withContext
            val now = System.currentTimeMillis()
            runInTransaction {
                ids.forEach { id ->
                    dao.softDelete(id, now)
                }
            }
        }
    }

    override suspend fun incrementProgress(
        id: String,
        delta: Double,
        mode: String?,
        speed: Double
    ): MediaItem? = withContext(Dispatchers.IO) {
        var shouldPush = false
        val updatedDomain = runInTransaction {
            val activeView = dao.getActiveById(id) ?: return@runInTransaction null
            val mediaEntity = dao.getById(id) ?: return@runInTransaction null
            val existingUser = dao.getUserData(id) ?: UserDataEntity(
                mediaId = id,
                userStatus = activeView.userStatus,
                progress = activeView.progress,
                secondaryProgress = activeView.secondaryProgress,
                scoreRaw = activeView.scoreRaw,
                repeat = activeView.repeat,
                notes = activeView.notes,
                isPrivate = activeView.isPrivate,
                startYear = activeView.startYear,
                startMonth = activeView.startMonth,
                startDay = activeView.startDay,
                endYear = activeView.endYear,
                endMonth = activeView.endMonth,
                endDay = activeView.endDay,
                updatedAt = activeView.userUpdatedAt
            )
            val now = System.currentTimeMillis()

            val maxProgress = activeView.progressTotal
            val newProgress = existingUser.progress + delta
            val clampedProgress = if (maxProgress != null) {
                newProgress.coerceIn(0.0, maxProgress)
            } else {
                newProgress.coerceAtLeast(0.0)
            }

            var newStatus = existingUser.userStatus
            var newRepeat = existingUser.repeat
            if ((existingUser.userStatus == "PLANNING" || existingUser.userStatus == "PLAN_TO") && clampedProgress > 0.0) {
                newStatus = "CURRENT"
            }
            if (maxProgress != null && clampedProgress >= maxProgress && existingUser.userStatus != "COMPLETED") {
                if (existingUser.userStatus == "REPEATING") {
                    newRepeat = existingUser.repeat + 1
                }
                newStatus = "COMPLETED"
            } else if (existingUser.userStatus == "COMPLETED" && maxProgress != null && clampedProgress < maxProgress) {
                newStatus = "CURRENT"
            }

            val progressChanged = abs(clampedProgress - existingUser.progress) > 1e-6 || newStatus != existingUser.userStatus || newRepeat != existingUser.repeat
            if (!progressChanged) {
                return@runInTransaction activeView.toDomain()
            }

            val updatedUser = existingUser.copy(
                progress = clampedProgress,
                userStatus = newStatus,
                repeat = newRepeat,
                updatedAt = now
            )
            dao.upsertUserData(updatedUser)

            val dirtyRows = linkDao.updateSyncStatusByMediaId(id, "DIRTY_LOCAL", now)
            if (dirtyRows > 0) {
                shouldPush = shouldAutoPush(
                    isCompleted = newStatus == "COMPLETED",
                    isCompletionTransition = newStatus == "COMPLETED" && existingUser.userStatus != "COMPLETED"
                )
            }

            if (abs(delta) > 1e-6) {
                recordProgressActivity(
                    mediaId = id,
                    itemType = activeView.type,
                    avgChapterLength = activeView.avgChapterLength,
                    oldProgress = existingUser.progress,
                    newProgress = clampedProgress,
                    delta = delta,
                    mode = mode,
                    speed = speed,
                    now = now
                )
            }

            if (newStatus != existingUser.userStatus) {
                activityDao.upsert(
                    ActivityEntity(
                        id = UUID.randomUUID().toString(),
                        mediaId = id,
                        type = "STATUS_CHANGE",
                        oldValue = existingUser.userStatus,
                        newValue = newStatus,
                        counted = 0,
                        timestamp = now
                    )
                )
            }

            mediaEntity.toDomain(updatedUser)
        }

        if (shouldPush) {
            launchPush(id, progressForRetry = updatedDomain?.progress)
        }

        updatedDomain
    }

    private suspend fun recordProgressActivity(
        mediaId: String,
        itemType: String,
        avgChapterLength: Int?,
        oldProgress: Double,
        newProgress: Double,
        delta: Double,
        mode: String?,
        speed: Double,
        now: Long
    ) {
        val coalesceSec = settingDao.get("activity.coalesceSeconds")?.toLongOrNull() ?: 30L
        val minTs = now - (coalesceSec * 1000L)
        val existing = activityDao.findCoalescableProgress(mediaId, mode, minTs)
        val config = getResolvedConfig(itemType)
        val rateKey = "rate.${mode ?: config.actionVerb.uppercase()}.${config.lengthUnit.name}"
        val baseRate = settingDao.get(rateKey)?.toDoubleOrNull() ?: (if (mode == "LISTEN") 250.0 else 500.0)

        if (existing != null) {
            val combinedDelta = (existing.delta ?: 0.0) + delta
            if (abs(combinedDelta) <= 1e-6) {
                activityDao.delete(existing.id)
            } else {
                activityDao.upsert(
                    existing.copy(
                        delta = combinedDelta,
                        newValue = newProgress.toString(),
                        timestamp = now
                    )
                )
            }
        } else {
            activityDao.upsert(
                ActivityEntity(
                    id = UUID.randomUUID().toString(),
                    mediaId = mediaId,
                    type = "PROGRESS_UPDATE",
                    oldValue = oldProgress.toString(),
                    newValue = newProgress.toString(),
                    delta = delta,
                    mode = mode ?: config.actionVerb.uppercase(),
                    speed = if (mode == "LISTEN") speed else 1.0,
                    lengthSnapshot = avgChapterLength,
                    lengthUnit = config.lengthUnit.name,
                    rateSnapshot = baseRate,
                    counted = 1,
                    timestamp = now
                )
            )
        }
    }

    override suspend fun updateMetadata(
        id: String,
        description: String?,
        tags: List<String>?,
        genres: List<String>?
    ) = withContext(Dispatchers.IO) {
        dao.updateMetadata(
            id = id,
            description = description,
            tags = tags?.let { converters.fromList(it) },
            genres = genres?.let { converters.fromList(it) }
        )
        Unit
    }

    override suspend fun replaceAll(items: List<MediaItem>) = withContext(Dispatchers.IO) {
        runInTransaction {
            val normalizedItems = items.map { it.normalize() }
            dao.replaceAllWithUserData(
                normalizedItems.map { it.toEntity() },
                normalizedItems.map {
                    it.toUserDataEntity()
                }
            )
        }
    }

    override suspend fun upsertAll(items: List<MediaItem>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        runInTransaction {
            val normalizedItems = items.map { it.normalize() }
            val existingUserData = dao.getAllUserData().associateBy { it.mediaId }
            val dirtyMediaIds = mutableListOf<String>()
            val userEntities = normalizedItems.map { item ->
                val existing = existingUserData[item.id]
                val updated = item.toUserDataEntity(existing = existing)
                if (existing != null && updated.copy(updatedAt = existing.updatedAt) != existing) {
                    dirtyMediaIds.add(item.id)
                }
                updated
            }
            dao.upsertAll(normalizedItems.map { it.toEntity() })
            dao.upsertUserDataAll(userEntities)
            dirtyMediaIds.forEach { mediaId ->
                linkDao.updateSyncStatusByMediaId(mediaId, "DIRTY_LOCAL", now)
            }
        }
    }

    private fun mediaTypeToDbType(mediaType: MediaType): String = when (mediaType) {
        MediaType.NOVEL -> "NOVEL"
        MediaType.MANGA -> "MANGA"
        MediaType.ANIME -> "ANIME"
        MediaType.MOVIE -> "MOVIE"
        MediaType.TV -> "TV"
        MediaType.GAME -> "GAME"
    }

    private fun resolveTypeAndFormat(typeId: String?): Pair<String?, String?> {
        if (typeId == null) return null to null
        return when (typeId.uppercase()) {
            "NOVEL", "TYP_NOVEL" -> "NOVEL" to null
            "MANGA", "TYP_MANGA" -> "MANGA" to null
            "ANIME", "TYP_ANIME" -> "ANIME" to null
            "MOVIE", "TYP_MOVIE" -> "MOVIE" to null
            "TV", "TYP_TV" -> "TV" to null
            "GAME", "TYP_GAME" -> "GAME" to null
            "LIGHT_NOVEL", "TYP_NOVEL_LN" -> "NOVEL" to "LIGHT_NOVEL"
            "WEB_NOVEL", "TYP_NOVEL_CN", "TYP_NOVEL_KR" -> "NOVEL" to "WEB_NOVEL"
            "MANHWA", "TYP_MANHWA" -> "MANGA" to "MANHWA"
            "MANHUA", "TYP_MANHUA" -> "MANGA" to "MANHUA"
            "ONE_SHOT" -> "MANGA" to "ONE_SHOT"
            "TYP_ANIME_SERIES" -> "ANIME" to "TV"
            "TYP_ANIME_MOVIE" -> "ANIME" to "MOVIE"
            "OVA", "TYP_ANIME_OVA" -> "ANIME" to "OVA"
            "PC" -> "GAME" to "PC"
            "ANDROID" -> "GAME" to "ANDROID"
            "CONSOLE" -> "GAME" to "CONSOLE"
            "WEB" -> "GAME" to "WEB"
            "CROSS_PLATFORM" -> "GAME" to "CROSS_PLATFORM"
            else -> typeId to null
        }
    }

    private fun ActiveMediaItemView.toDomain(): MediaItem = buildDomainMediaItem(
        id = id,
        type = type,
        format = format,
        countryOfOrigin = countryOfOrigin,
        title = title,
        titleRomaji = titleRomaji,
        titleEnglish = titleEnglish,
        titleNative = titleNative,
        coverImagePath = coverImagePath,
        coverImageUrl = coverImageUrl,
        progress = progress,
        progressTotal = progressTotal,
        secondaryProgress = secondaryProgress,
        secondaryProgressTotal = secondaryProgressTotal,
        avgChapterLength = avgChapterLength,
        lengthUnitOverride = lengthUnitOverride,
        playbackSpeed = playbackSpeed,
        userStatus = userStatus,
        scoreRaw = scoreRaw,
        notes = notes,
        genres = genres,
        tags = tags,
        author = author,
        description = description,
        startYear = startYear,
        startMonth = startMonth,
        startDay = startDay,
        endYear = endYear,
        endMonth = endMonth,
        endDay = endDay,
        lastUpdated = userUpdatedAt ?: catalogUpdatedAt,
        createdAt = createdAt,
        bannerImage = bannerImage,
        deletedAt = deletedAt,
        isAdult = isAdult,
        repeat = repeat,
        durationMinutes = durationMinutes,
        averageScore = averageScore
    )

    private fun MediaItemEntity.toDomain(userData: UserDataEntity? = null): MediaItem = buildDomainMediaItem(
        id = id,
        type = type,
        format = format,
        countryOfOrigin = countryOfOrigin,
        title = title,
        titleRomaji = titleRomaji,
        titleEnglish = titleEnglish,
        titleNative = titleNative,
        coverImagePath = coverImagePath,
        coverImageUrl = coverImageUrl,
        progress = userData?.progress ?: 0.0,
        progressTotal = progressTotal,
        secondaryProgress = userData?.secondaryProgress ?: 0.0,
        secondaryProgressTotal = secondaryProgressTotal,
        avgChapterLength = avgChapterLength,
        lengthUnitOverride = lengthUnitOverride,
        playbackSpeed = playbackSpeed,
        userStatus = userData?.userStatus,
        scoreRaw = userData?.scoreRaw,
        notes = userData?.notes ?: "",
        genres = genres,
        tags = tags,
        author = author,
        description = description,
        startYear = userData?.startYear,
        startMonth = userData?.startMonth,
        startDay = userData?.startDay,
        endYear = userData?.endYear,
        endMonth = userData?.endMonth,
        endDay = userData?.endDay,
        lastUpdated = userData?.updatedAt ?: updatedAt,
        createdAt = createdAt,
        bannerImage = bannerImage,
        deletedAt = deletedAt,
        isAdult = isAdult,
        repeat = userData?.repeat ?: 0,
        durationMinutes = durationMinutes,
        averageScore = averageScore
    )

    private fun buildDomainMediaItem(
        id: String,
        type: String,
        format: String,
        countryOfOrigin: String?,
        title: String,
        titleRomaji: String?,
        titleEnglish: String?,
        titleNative: String?,
        coverImagePath: String,
        coverImageUrl: String?,
        progress: Double,
        progressTotal: Double?,
        secondaryProgress: Double,
        secondaryProgressTotal: Double?,
        avgChapterLength: Int?,
        lengthUnitOverride: String?,
        playbackSpeed: Double,
        userStatus: String?,
        scoreRaw: Int?,
        notes: String,
        genres: String,
        tags: String,
        author: String,
        description: String,
        startYear: Int?,
        startMonth: Int?,
        startDay: Int?,
        endYear: Int?,
        endMonth: Int?,
        endDay: Int?,
        lastUpdated: Long,
        createdAt: Long,
        bannerImage: String?,
        deletedAt: Long?,
        isAdult: Boolean,
        repeat: Int,
        durationMinutes: Int?,
        averageScore: Int?
    ): MediaItem = MediaItem(
        id = id,
        type = type,
        format = format,
        countryOfOrigin = countryOfOrigin,
        title = title,
        alternativeTitles = listOfNotNull(titleRomaji, titleEnglish, titleNative),
        sourceUrl = null,
        coverImagePath = coverImagePath,
        coverImageUrl = coverImageUrl,
        currentProgress = progress.toInt(),
        totalItems = progressTotal?.toInt(),
        progress = progress,
        progressTotal = progressTotal,
        secondaryProgress = secondaryProgress,
        secondaryProgressTotal = secondaryProgressTotal,
        actionOverride = null,
        avgChapterLength = avgChapterLength,
        lengthUnitOverride = lengthUnitOverride,
        playbackSpeed = playbackSpeed,
        userStatus = UserStatus.fromString(userStatus) ?: UserStatus.PLANNING,
        rating = scoreRaw?.let { it / 20.0 },
        notes = notes,
        genres = converters.toList(genres),
        tags = converters.toList(tags),
        author = author,
        description = description,
        startDate = fuzzyDateToMillis(startYear, startMonth, startDay),
        endDate = fuzzyDateToMillis(endYear, endMonth, endDay),
        lastUpdated = lastUpdated,
        dateAdded = createdAt,
        extraData = MediaItem.bannerExtraData(bannerImage),
        deletedAt = deletedAt,
        isAdult = isAdult,
        repeat = repeat,
        durationMinutes = durationMinutes,
        averageScore = averageScore
    )

    private fun MediaItem.toEntity(): MediaItemEntity {
        val genresJson = converters.fromList(genres)
        val tagsJson = converters.fromList(tags)
        return MediaItemEntity(
            id = id,
            type = type,
            format = format,
            countryOfOrigin = countryOfOrigin,
            title = title,
            titleEnglish = alternativeTitles.getOrNull(1),
            titleRomaji = alternativeTitles.getOrNull(0),
            titleNative = alternativeTitles.getOrNull(2),
            coverImagePath = coverImagePath,
            coverImageUrl = coverImageUrl,
            bannerImage = getExtra("banner_image"),
            description = description,
            author = author,
            progressTotal = progressTotal,
            secondaryProgressTotal = secondaryProgressTotal,
            genres = genresJson,
            tags = tagsJson,
            isAdult = isAdult,
            durationMinutes = durationMinutes,
            avgChapterLength = avgChapterLength,
            lengthUnitOverride = lengthUnitOverride,
            playbackSpeed = playbackSpeed,
            averageScore = averageScore,
            createdAt = dateAdded,
            updatedAt = lastUpdated,
            deletedAt = deletedAt
        )
    }

    private fun MediaItem.toUserDataEntity(
        updatedAtOverride: Long? = null,
        existing: UserDataEntity? = null
    ): UserDataEntity {
        val rawScore = rating?.let { kotlin.math.round(it * 20.0).toInt().coerceIn(0, 100) }
        val (sYear, sMonth, sDay) = millisToFuzzyDate(startDate)
        val (eYear, eMonth, eDay) = millisToFuzzyDate(endDate)
        return UserDataEntity(
            mediaId = id,
            userStatus = userStatus.name,
            progress = progress,
            secondaryProgress = if (hasSecondaryProgress) secondaryProgress else 0.0,
            scoreRaw = rawScore,
            repeat = repeat,
            notes = notes,
            isPrivate = existing?.isPrivate ?: false,
            startYear = sYear,
            startMonth = sMonth,
            startDay = sDay,
            endYear = eYear,
            endMonth = eMonth,
            endDay = eDay,
            createdAt = existing?.createdAt ?: dateAdded,
            updatedAt = updatedAtOverride ?: lastUpdated
        )
    }

    private fun ActivityEntity.toDomain(): ActivityLog = ActivityLog(
        id = id,
        mediaId = mediaId,
        type = type,
        oldValue = oldValue,
        newValue = newValue,
        delta = delta,
        mode = mode,
        speed = speed,
        lengthSnapshot = lengthSnapshot,
        lengthUnit = lengthUnit?.let { LengthUnit.valueOf(it) },
        rateSnapshot = rateSnapshot,
        counted = counted == 1,
        timestamp = timestamp
    )

    private fun millisToFuzzyDate(millis: Long?): Triple<Int?, Int?, Int?> {
        if (millis == null || millis <= 0L) return Triple(null, null, null)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = millis
        return Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }
}
