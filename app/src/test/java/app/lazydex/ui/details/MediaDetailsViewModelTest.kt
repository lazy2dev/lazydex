package app.lazydex.ui.details

import android.content.SharedPreferences
import androidx.lifecycle.SavedStateHandle
import app.lazydex.data.local.dao.MediaItemDao
import app.lazydex.data.local.dao.MediaLinkDao
import app.lazydex.data.local.dao.StatusCount
import app.lazydex.data.local.dao.TypeCount
import app.lazydex.data.local.entity.ActiveMediaItemView
import app.lazydex.data.local.entity.MediaItemEntity
import app.lazydex.data.local.entity.MediaLinkEntity
import app.lazydex.data.local.entity.UserDataEntity
import app.lazydex.data.tracker.anilist.AnilistApi
import app.lazydex.data.tracker.anilist.AnilistTokenStore
import app.lazydex.data.tracker.anilist.TokenBucketLimiter
import app.lazydex.data.tracker.sync.AnilistSyncEngine
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.StatusFilter
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.UserStatus
import app.lazydex.domain.repository.MediaRepository
import app.lazydex.scraper.MetadataScraper
import app.lazydex.scraper.source.SourceRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MediaDetailsViewModelTest {

    private class FakeRepository : MediaRepository {
        val items = mutableListOf<MediaItem>()
        val itemFlows = mutableMapOf<String, kotlinx.coroutines.flow.MutableSharedFlow<MediaItem?>>()

        override fun observeAll(): Flow<List<MediaItem>> = flowOf(items)
        override fun observeHistory(): Flow<List<MediaItem>> = flowOf(items.filter { it.progress > 0 }.sortedByDescending { it.lastUpdated })
        override fun observeByType(mediaType: MediaType): Flow<List<MediaItem>> = flowOf(items.filter { it.mediaType == mediaType })
        override fun observeFiltered(mediaType: MediaType?, statusFilter: StatusFilter): Flow<List<MediaItem>> = flowOf(items)
        override fun observeById(id: String): Flow<MediaItem?> {
            return itemFlows.getOrPut(id) {
                kotlinx.coroutines.flow.MutableSharedFlow<MediaItem?>(replay = 1).apply {
                    tryEmit(items.find { it.id == id })
                }
            }
        }
        override fun observeCount(): Flow<Int> = flowOf(items.size)
        override fun observeTypeCounts(): Flow<Map<MediaType, Int>> = flowOf(emptyMap())
        override fun observeStatusCounts(mediaType: MediaType?): Flow<Map<StatusFilter, Int>> = flowOf(emptyMap())
        override fun observeDistinctGenres(mediaType: MediaType?): Flow<List<String>> = flowOf(emptyList())
        override fun observeDistinctTags(mediaType: MediaType?): Flow<List<String>> = flowOf(emptyList())
        override fun observeTopLevelTypes(): Flow<List<TypeConfig>> = flowOf(
            listOf(
                TypeConfig(id = "NOVEL", name = "Novel", unitName = "Chapter"),
                TypeConfig(id = "MANGA", name = "Manga", unitName = "Chapter"),
                TypeConfig(id = "ANIME", name = "Anime", unitName = "Episode"),
                TypeConfig(id = "GAME", name = "Game", unitName = "Hour"),
            )
        )
        override fun observeFormats(parentId: String): Flow<List<TypeConfig>> = flowOf(
            when (parentId.uppercase()) {
                "NOVEL", "TYP_NOVEL" -> listOf(
                    TypeConfig(id = "LIGHT_NOVEL", parentId = "NOVEL", name = "Light Novel", unitName = "Volume"),
                    TypeConfig(id = "WEB_NOVEL", parentId = "NOVEL", name = "Web Novel", unitName = "Chapter"),
                )
                "MANGA", "TYP_MANGA" -> listOf(
                    TypeConfig(id = "MANGA", parentId = "MANGA", name = "Manga", unitName = "Volume"),
                    TypeConfig(id = "MANHWA", parentId = "MANGA", name = "Manhwa", unitName = "Chapter"),
                    TypeConfig(id = "MANHUA", parentId = "MANGA", name = "Manhua", unitName = "Chapter"),
                    TypeConfig(id = "ONE_SHOT", parentId = "MANGA", name = "One Shot", unitName = "Chapter"),
                )
                "ANIME", "TYP_ANIME" -> listOf(
                    TypeConfig(id = "TV", parentId = "ANIME", name = "TV Series", unitName = "Episode", secondaryUnitName = "Season"),
                    TypeConfig(id = "MOVIE", parentId = "ANIME", name = "Movie", unitName = "Minute"),
                    TypeConfig(id = "OVA", parentId = "ANIME", name = "OVA / Special", unitName = "Episode"),
                )
                "GAME", "TYP_GAME" -> listOf(
                    TypeConfig(id = "PC", parentId = "GAME", name = "PC", unitName = "Hour"),
                )
                else -> emptyList()
            }
        )

        override suspend fun getById(id: String): MediaItem? = items.find { it.id == id }
        override suspend fun getAll(): List<MediaItem> = items
        override suspend fun add(item: MediaItem): MediaItem {
            val toAdd = if (item.id.isBlank()) item.copy(id = "gen-id-123") else item
            items.add(toAdd)
            itemFlows[toAdd.id]?.emit(toAdd)
            return toAdd
        }
        override suspend fun update(item: MediaItem) {
            val idx = items.indexOfFirst { it.id == item.id }
            if (idx >= 0) items[idx] = item else items.add(item)
            itemFlows[item.id]?.emit(item)
        }
        override suspend fun delete(id: String) {
            items.removeIf { it.id == id }
            itemFlows[id]?.emit(null)
        }
        override suspend fun replaceAll(items: List<MediaItem>) {
            this.items.clear()
            this.items.addAll(items)
        }
    }

    private class FakeMediaLinkDao : MediaLinkDao {
        val links = mutableListOf<MediaLinkEntity>()
        override fun observeByMediaId(mediaId: String): Flow<List<MediaLinkEntity>> =
            flowOf(links.filter { it.mediaId == mediaId })
        override suspend fun getByMediaId(mediaId: String): List<MediaLinkEntity> =
            links.filter { it.mediaId == mediaId }
        override suspend fun getByRemoteId(providerId: String, remoteId: String): MediaLinkEntity? =
            links.find { it.providerId == providerId && it.remoteId == remoteId }
        override suspend fun getDirtyLinks(providerId: String): List<MediaLinkEntity> =
            links.filter { it.providerId == providerId && it.syncStatus == "DIRTY_LOCAL" }
        override suspend fun getByProviderAndState(providerId: String, state: String): List<MediaLinkEntity> =
            links.filter { it.providerId == providerId && it.state == state }
        override suspend fun getByProviderId(providerId: String): List<MediaLinkEntity> =
            links.filter { it.providerId == providerId }
        override suspend fun getByMediaIdAndProvider(mediaId: String, providerId: String): MediaLinkEntity? =
            links.find { it.mediaId == mediaId && it.providerId == providerId }
        override suspend fun getLinksNeedingMetadata(providerId: String, limit: Int): List<MediaLinkEntity> =
            links.filter { it.providerId == providerId && it.state == "LINKED" && it.metadataFetchedAt == null }.take(limit)
        override suspend fun markMetadataFetched(providerId: String, remoteIds: List<String>, timestamp: Long): Int {
            var updated = 0
            links.forEachIndexed { idx, link ->
                if (link.providerId == providerId && link.remoteId in remoteIds) {
                    links[idx] = link.copy(metadataFetchedAt = timestamp, updatedAt = timestamp)
                    updated++
                }
            }
            return updated
        }
        override suspend fun updateSyncStatusByMediaId(mediaId: String, syncStatus: String, updatedAt: Long): Int = 0
        override suspend fun upsert(link: MediaLinkEntity) {
            val idx = links.indexOfFirst { it.id == link.id }
            if (idx >= 0) links[idx] = link else links.add(link)
        }
        override suspend fun upsertAll(links: List<MediaLinkEntity>) {
            links.forEach { upsert(it) }
        }
        override suspend fun delete(id: String) {
            links.removeIf { it.id == id }
        }
    }

    private class FakeSharedPreferences : SharedPreferences {
        private val map = mutableMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = map
        override fun getString(key: String?, defValue: String?): String? = (map[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = (map[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (map[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (map[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (map[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            override fun putString(key: String?, value: String?) = apply { if (key != null) map[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) map[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) map[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) map[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) map[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) map[key] = value }
            override fun remove(key: String?) = apply { map.remove(key) }
            override fun clear() = apply { map.clear() }
            override fun commit(): Boolean = true
            override fun apply() {}
        }
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }

    private class NoOpMediaItemDao : MediaItemDao {
        override fun observeAll(): Flow<List<ActiveMediaItemView>> = flowOf(emptyList())
        override fun observeHistory(): Flow<List<ActiveMediaItemView>> = flowOf(emptyList())
        override fun observeByType(type: String): Flow<List<ActiveMediaItemView>> = flowOf(emptyList())
        override fun observeTypeCounts(): Flow<List<TypeCount>> = flowOf(emptyList())
        override fun observeStatusCounts(type: String?): Flow<List<StatusCount>> = flowOf(emptyList())
        override fun observeFiltered(type: String?, format: String?, filterType: String): Flow<List<ActiveMediaItemView>> = flowOf(emptyList())
        override fun observeFilteredLegacy(type: String?, filterType: String): Flow<List<ActiveMediaItemView>> = flowOf(emptyList())
        override fun observeCount(): Flow<Int> = flowOf(0)
        override fun observeById(id: String): Flow<ActiveMediaItemView?> = flowOf(null)
        override suspend fun getById(id: String): MediaItemEntity? = null
        override suspend fun getActiveById(id: String): ActiveMediaItemView? = null
        override suspend fun getAll(): List<ActiveMediaItemView> = emptyList()
        override suspend fun getActiveByType(type: String): List<MediaItemEntity> = emptyList()
        override suspend fun upsert(item: MediaItemEntity) {}
        override suspend fun upsertAll(items: List<MediaItemEntity>) {}
        override suspend fun getUserData(mediaId: String): UserDataEntity? = null
        override suspend fun getAllUserData(): List<UserDataEntity> = emptyList()
        override suspend fun upsertUserData(userData: UserDataEntity) {}
        override suspend fun upsertUserDataAll(items: List<UserDataEntity>) {}
        override suspend fun atomicIncrementProgress(id: String, delta: Double, now: Long): Int = 0
        override suspend fun softDelete(id: String, now: Long) {}
        override suspend fun restore(id: String, now: Long) {}
        override suspend fun updateMetadata(id: String, description: String?, tags: String?, genres: String?): Int = 0
        override suspend fun hardDelete(id: String) {}
        override suspend fun deleteAll() {}
        override suspend fun replaceAll(items: List<MediaItemEntity>) {}
        override suspend fun replaceAllWithUserData(items: List<MediaItemEntity>, userDataList: List<UserDataEntity>) {}
    }

    private class TestSyncEngine : AnilistSyncEngine(
        client = AnilistApi(
            okHttpClient = OkHttpClient(),
            tokenStore = AnilistTokenStore(FakeSharedPreferences()),
            limiter = TokenBucketLimiter(60, 60, 15)
        ),
        mediaItemDao = NoOpMediaItemDao(),
        mediaLinkDao = FakeMediaLinkDao(),
        tokenStore = AnilistTokenStore(FakeSharedPreferences())
    ) {
        var pushedMediaId: String? = null
        var shouldSucceed: Boolean = true

        override suspend fun pushDirtyItem(mediaId: String): Boolean {
            pushedMediaId = mediaId
            return shouldSucceed
        }
    }

    private val testDispatcher = kotlinx.coroutines.test.UnconfinedTestDispatcher()
    private val viewModelStore = androidx.lifecycle.ViewModelStore()
    private var vmCounter = 0

    private fun createViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        repository: MediaRepository = FakeRepository(),
        scraper: MetadataScraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
        okHttpClient: OkHttpClient = OkHttpClient(),
        cacheDir: File = File("."),
        mediaLinkDao: MediaLinkDao? = null,
        syncEngine: AnilistSyncEngine? = null,
        tokenStore: AnilistTokenStore? = null,
        coverCache: app.lazydex.data.cache.CoverCache? = null,
        client: AnilistApi? = null,
    ): MediaDetailsViewModel {
        val instance = MediaDetailsViewModel(
            savedStateHandle = savedStateHandle,
            repository = repository,
            scraper = scraper,
            okHttpClient = okHttpClient,
            cacheDir = cacheDir,
            mediaLinkDao = mediaLinkDao,
            syncEngine = syncEngine,
            tokenStore = tokenStore,
            client = client,
            ioDispatcher = testDispatcher,
            coverCache = coverCache,
        )
        val factory = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <V : androidx.lifecycle.ViewModel> create(modelClass: Class<V>): V = instance as V
        }
        return androidx.lifecycle.ViewModelProvider(viewModelStore, factory)["vm-${vmCounter++}", MediaDetailsViewModel::class.java]
    }

    @Before
    fun setUp() {
        kotlinx.coroutines.Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        kotlinx.coroutines.Dispatchers.resetMain()
    }

    @Test
    fun newEntry_startsBlank_saveWithoutTitleSetsError() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        val state = vm.uiState.value
        assertTrue(state.isNew)
        assertTrue(state.isTitleBlank)
        assertFalse(state.canSave)

        // Attempt save without title
        vm.save()
        assertEquals("Title is required", vm.uiState.value.errorMsg)
        assertFalse(vm.uiState.value.isDone)

        // Enter title and save
        vm.updateTitle("Lord of the Mysteries")
        assertNull(vm.uiState.value.errorMsg)
        assertTrue(vm.uiState.value.canSave)

        vm.save()
        assertTrue(vm.uiState.value.isDone)
        assertEquals(1, repo.items.size)
        assertEquals("Lord of the Mysteries", repo.items[0].title)
    }

    @Test
    fun initialize_withItemId_loadsItem() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "existing-1",
            mediaType = MediaType.NOVEL,
            title = "Omniscient Reader",
            currentProgress = 100,
            totalItems = 551,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.initialize("existing-1", null)
        val state = vm.uiState.value
        assertFalse(state.isNew)
        assertFalse(state.isLoading)
        assertEquals(100L, state.lastUpdated)
        assertEquals("Omniscient Reader", state.title)
        assertEquals("100", state.currentProgress)
        assertEquals("551", state.totalItems)
    }

    @Test
    fun initialize_withMissingItemId_clearsLoading() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.initialize("non-existent-id", null)
        val state = vm.uiState.value
        assertFalse(state.isNew)
        assertFalse(state.isLoading)
    }

    @Test
    fun save_withMetadataAndFormat_preservesFormatAndSecondaryProgress() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.updateTitle("The Beginning After the End")
        vm.updateMediaType(MediaType.MANGA)
        vm.updateFormatId("MANHWA")
        vm.updateCurrentProgress("175")
        vm.updateTotalItems("200")
        vm.updateSecondaryProgress("3")
        vm.updateBannerImage("https://example.com/tbate_banner.jpg")

        assertTrue(vm.uiState.value.hasSecondaryProgress)
        vm.save()

        assertTrue(vm.uiState.value.isDone)
        assertEquals(1, repo.items.size)
        val saved = repo.items[0]
        assertEquals("The Beginning After the End", saved.title)
        assertEquals("MANHWA", saved.format)
        assertEquals("KR", saved.countryOfOrigin)
        assertEquals("typ_manhwa", saved.typeId)
        assertEquals(175.0, saved.progress, 0.001)
        assertEquals(200.0, saved.progressTotal!!, 0.001)
        assertEquals(3.0, saved.secondaryProgress, 0.001)
        assertEquals("https://example.com/tbate_banner.jpg", saved.getExtra("banner_image"))
    }

    @Test
    fun autoSave_existingItem_updatesDatabaseWithoutExiting() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "existing-2",
            mediaType = MediaType.MANGA,
            title = "Solo Leveling",
            currentProgress = 50,
            totalItems = 200,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.initialize("existing-2", null)
        vm.updateCurrentProgress("55")
        vm.updateRating(4.5)
        vm.autoSave()

        assertFalse(vm.uiState.value.isDone) // Must stay on screen
        assertFalse(vm.uiState.value.isNew)
        val updated = repo.items.find { it.id == "existing-2" }
        assertEquals(55, updated?.currentProgress)
        assertEquals(4.5, updated?.rating)
    }

    @Test
    fun deleteItem_removesFromRepositoryAndSetsDone() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "existing-3",
            mediaType = MediaType.ANIME,
            title = "Frieren",
            currentProgress = 28,
            totalItems = 28,
            userStatus = UserStatus.COMPLETED,
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.initialize("existing-3", null)
        vm.deleteItem()

        assertTrue(vm.uiState.value.isDone)
        assertTrue(repo.items.isEmpty())
    }

    @Test
    fun checkBackPressAllowed_uninitializedExistingItem_allowsBackPressWithoutDiscardPrompt() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        // Initialize with missing id so originalItem is null and isNew is false
        vm.initialize("missing-id", null)
        val allowed = vm.checkBackPressAllowed()

        assertTrue(allowed)
        assertFalse(vm.uiState.value.showDiscardConfirm)
    }

    @Test
    fun checkBackPressAllowed_modifiedExistingItem_showsDiscardPrompt() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "existing-back",
            mediaType = MediaType.NOVEL,
            title = "Original Title",
            currentProgress = 0,
            userStatus = UserStatus.PLANNING,
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.initialize("existing-back", null)
        assertTrue(vm.checkBackPressAllowed()) // Unmodified -> allowed

        vm.updateTitle("Modified Title")
        assertFalse(vm.checkBackPressAllowed()) // Modified -> disallowed
        assertTrue(vm.uiState.value.showDiscardConfirm)
    }

    @Test
    fun updateNotes_debouncedAutoSave_persistsAfterDelay() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "existing-notes",
            mediaType = MediaType.NOVEL,
            title = "Notes Test",
            currentProgress = 10,
            userStatus = UserStatus.CURRENT,
            notes = "Initial",
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.initialize("existing-notes", null)
        vm.updateNotes("Updated debounced note")

        // Before debounce, repo still has initial
        assertEquals("Initial", repo.items.find { it.id == "existing-notes" }?.notes)

        // Advance debounce duration
        testScheduler.advanceTimeBy(600L)

        assertEquals("Updated debounced note", repo.items.find { it.id == "existing-notes" }?.notes)
    }

    @Test
    fun flushNotes_immediatelyPersistsPendingNotes() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "existing-flush",
            mediaType = MediaType.NOVEL,
            title = "Flush Test",
            currentProgress = 10,
            userStatus = UserStatus.CURRENT,
            notes = "Initial",
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.initialize("existing-flush", null)
        vm.updateNotes("Immediately flushed note")

        // Flush immediately without waiting 500ms
        vm.flushNotes()

        assertEquals("Immediately flushed note", repo.items.find { it.id == "existing-flush" }?.notes)
    }

    @Test
    fun scrapeUrl_onFailure_surfacesErrorMessage() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.scrapeUrl("https://example.com/notfound")
        testScheduler.advanceUntilIdle()

        assertFalse(vm.uiState.value.isScraping)
        assertNull(vm.uiState.value.errorMsg)
        assertEquals("Failed to scrape metadata from URL: https://example.com/notfound", vm.uiState.value.scrapeError)
    }

    @Test
    fun initialize_observesMediaLinkAndTokenStore() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "item-sync-1",
            mediaType = MediaType.NOVEL,
            title = "Sync Test",
            currentProgress = 10,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val linkDao = FakeMediaLinkDao()
        linkDao.links.add(
            MediaLinkEntity(
                id = "link-1",
                mediaId = "item-sync-1",
                kind = "NOVEL",
                providerId = "anilist",
                remoteId = "12345",
                url = null,
                syncStatus = "SYNCED",
                lastSyncedAt = 999999L,
                createdAt = 100L,
                updatedAt = 100L
            )
        )

        val prefs = FakeSharedPreferences()
        val tokenStore = AnilistTokenStore(prefs)
        tokenStore.accessToken = "mock_token"

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File("."),
            mediaLinkDao = linkDao,
            tokenStore = tokenStore
        )

        vm.initialize("item-sync-1", null)
        val state = vm.uiState.value

        assertTrue(state.isAnilistLoggedIn)
        assertEquals(12345L, state.anilistMediaId)
        assertEquals("SYNCED", state.anilistSyncStatus)
        assertEquals(999999L, state.anilistLastSynced)
    }

    @Test
    fun syncWithAniList_callsPushDirtyItem() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "item-sync-2",
            mediaType = MediaType.NOVEL,
            title = "Push Test",
            currentProgress = 10,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val syncEngine = TestSyncEngine()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File("."),
            syncEngine = syncEngine
        )

        vm.initialize("item-sync-2", null)
        vm.syncWithAniList()

        assertEquals("item-sync-2", syncEngine.pushedMediaId)
        assertFalse(vm.uiState.value.isSyncing)
        assertNull(vm.uiState.value.errorMsg)
    }

    @Test
    fun syncWithAniList_failure_surfacesErrorMessage() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "item-sync-3",
            mediaType = MediaType.NOVEL,
            title = "Push Fail Test",
            currentProgress = 10,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val syncEngine = TestSyncEngine()
        syncEngine.shouldSucceed = false

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File("."),
            syncEngine = syncEngine
        )

        vm.initialize("item-sync-3", null)
        vm.syncWithAniList()

        assertEquals("item-sync-3", syncEngine.pushedMediaId)
        assertFalse(vm.uiState.value.isSyncing)
        assertEquals("AniList sync failed.", vm.uiState.value.errorMsg)
    }

    @Test
    fun liveDatabaseUpdate_updatesUiStateWithoutDeadlock() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "live-item-1",
            mediaType = MediaType.NOVEL,
            title = "Live Test",
            currentProgress = 10,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.initialize("live-item-1", null)
        assertEquals("10", vm.uiState.value.currentProgress)

        // Simulate database update while screen is open
        repo.update(existing.copy(currentProgress = 15))
        testScheduler.advanceUntilIdle()

        // UiState should reflect new progress from database without being deadlocked
        assertEquals("15", vm.uiState.value.currentProgress)
    }

    @Test
    fun linkAniListId_whenItemIsNew_setsError() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        // Item is new (not in library)
        vm.linkAniListId(12345L)
        assertEquals("Add media to library before linking tracker", vm.uiState.value.errorMsg)
    }

    @Test
    fun updateArtwork_setsArtworkUrlAndBanner() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "art-item-1",
            mediaType = MediaType.MANGA,
            title = "Artwork Test",
            currentProgress = 1,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.initialize("art-item-1", null)
        vm.updateArtwork("https://example.com/cover.jpg", "https://example.com/banner.jpg")

        assertEquals("https://example.com/cover.jpg", vm.uiState.value.coverImageUrl)
        assertEquals("https://example.com/banner.jpg", vm.uiState.value.bannerImage)
    }

    @Test
    fun acceptTrackerSuggestion_updatesStateToLinkedAndAdvancesProgress() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "item-sugg-1",
            title = "Frieren",
            mediaType = MediaType.MANGA,
            currentProgress = 10,
            totalItems = 100,
            lastUpdated = 1000L,
            dateAdded = 1000L,
            userStatus = UserStatus.CURRENT,
            rating = null
        )
        repo.items.add(existing)

        val linkDao = FakeMediaLinkDao()
        val suggestedLink = MediaLinkEntity(
            id = "link-sugg-1",
            mediaId = "item-sugg-1",
            kind = "TRACKER",
            providerId = "anilist",
            remoteId = "140101",
            remoteMediaListId = "999",
            url = "https://anilist.co/manga/140101",
            state = "SUGGESTED",
            syncStatus = "SYNCED",
            lastSyncedAt = null,
            syncedSnapshot = """{"progress": 25.0, "status": "IN_PROGRESS"}""",
            createdAt = 1000L,
            updatedAt = 1000L
        )
        linkDao.links.add(suggestedLink)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File("."),
            mediaLinkDao = linkDao
        )

        vm.initialize("item-sugg-1", null)
        testScheduler.advanceUntilIdle()

        assertNotNull(vm.uiState.value.suggestedTracker)
        assertEquals("link-sugg-1", vm.uiState.value.suggestedTracker?.linkId)
        assertEquals(25.0, vm.uiState.value.suggestedTracker?.progress)

        vm.acceptTrackerSuggestion()
        testScheduler.advanceUntilIdle()

        // Verify link is now LINKED and marked DIRTY_LOCAL
        val updatedLink = linkDao.links.find { it.id == "link-sugg-1" }
        assertNotNull(updatedLink)
        assertEquals("LINKED", updatedLink?.state)
        assertEquals("DIRTY_LOCAL", updatedLink?.syncStatus)

        // Progress was fast-forwarded to remote 25
        assertEquals("25", vm.uiState.value.currentProgress)
        assertNull(vm.uiState.value.suggestedTracker)
    }

    @Test
    fun dismissTrackerSuggestion_deletesSuggestedLink() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "item-sugg-2",
            title = "Sousou no Frieren",
            mediaType = MediaType.MANGA,
            currentProgress = 5,
            totalItems = 100,
            lastUpdated = 1000L,
            dateAdded = 1000L,
            userStatus = UserStatus.CURRENT,
            rating = null
        )
        repo.items.add(existing)

        val linkDao = FakeMediaLinkDao()
        val suggestedLink = MediaLinkEntity(
            id = "link-sugg-2",
            mediaId = "item-sugg-2",
            kind = "TRACKER",
            providerId = "anilist",
            remoteId = "140101",
            state = "SUGGESTED",
            url = null,
            createdAt = 1000L,
            updatedAt = 1000L
        )
        linkDao.links.add(suggestedLink)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File("."),
            mediaLinkDao = linkDao
        )

        vm.initialize("item-sugg-2", null)
        testScheduler.advanceUntilIdle()

        assertNotNull(vm.uiState.value.suggestedTracker)

        vm.dismissTrackerSuggestion()
        testScheduler.advanceUntilIdle()

        assertTrue(linkDao.links.none { it.id == "link-sugg-2" })
        assertNull(vm.uiState.value.suggestedTracker)
    }

    @Test
    fun coverTheming_defaultsToTrue_and_setSeedColorUpdatesState() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        assertTrue(vm.uiState.value.coverTheming)
        assertNull(vm.uiState.value.seedColor)

        val vibrant = androidx.compose.ui.graphics.Color(0xFF3498DB)
        vm.setSeedColor(vibrant)
        assertEquals(vibrant, vm.uiState.value.seedColor)
    }

    @Test
    fun initialize_resetsSeedColor() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        val vibrant = androidx.compose.ui.graphics.Color(0xFF3498DB)
        vm.setSeedColor(vibrant)
        assertEquals(vibrant, vm.uiState.value.seedColor)

        vm.initialize("new-id", null)
        assertNull(vm.uiState.value.seedColor)
    }

    @Test
    fun initialize_loadsAvailableTypesAndDynamicallyObservesFormats() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        val state = vm.uiState.value
        assertEquals(listOf("NOVEL", "MANGA", "ANIME", "GAME"), state.availableTypes.map { it.id })
        assertEquals(listOf("LIGHT_NOVEL", "WEB_NOVEL"), state.availableFormats.map { it.id })

        val animeFormats = vm.observeFormatsForType("ANIME").first()
        assertEquals(listOf("TV", "MOVIE", "OVA"), animeFormats.map { it.id })
    }

    @Test
    fun commitMetadataEdits_existingItem_preservesDurationRepeatGenresTagsAndFormat() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "anime-1",
            type = "ANIME",
            format = "MOVIE",
            countryOfOrigin = "JP",
            title = "Your Name",
            genres = listOf("Drama", "Romance"),
            tags = listOf("Time Travel"),
            author = "Makoto Shinkai",
            description = "Old desc",
            currentProgress = 1,
            totalItems = 1,
            userStatus = UserStatus.COMPLETED,
            repeat = 2,
            durationMinutes = 106,
            extraData = """{"custom":"keep"}""",
            lengthUnitOverride = "WORDS",
            lastUpdated = 1000L,
            dateAdded = 500L,
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )
        vm.initialize("anime-1", null)

        val ok = vm.commitMetadataEdits(
            sourceUrl = "https://anilist.co/anime/21519",
            mediaType = MediaType.ANIME,
            formatId = "TV",
            title = "Your Name Edited",
            author = "CoMix Wave Films",
            totalItems = "12",
            description = "Updated desc",
        )

        assertTrue(ok)
        val saved = repo.items.single()
        assertEquals("Your Name Edited", saved.title)
        assertEquals("TV", saved.format)
        assertEquals("JP", saved.countryOfOrigin)
        assertEquals(2, saved.repeat)
        assertEquals(106, saved.durationMinutes)
        assertEquals(listOf("Drama", "Romance"), saved.genres)
        assertEquals(listOf("Time Travel"), saved.tags)
        assertEquals(500L, saved.dateAdded)
        assertEquals("""{"custom":"keep"}""", saved.extraData)
        assertEquals("WORDS", saved.lengthUnitOverride)
    }

    @Test
    fun commitMetadataEdits_updatesIsAdultSuccessfully() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "item-adult-1",
            type = "MANGA",
            format = "MANGA",
            title = "Berserk",
            currentProgress = 10,
            totalItems = 40,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 1000L,
            dateAdded = 500L,
            isAdult = false
        )
        repo.items.add(existing)

        val vm = createViewModel(
            repository = repo,
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )
        vm.initialize("item-adult-1", null)

        val ok = vm.commitMetadataEdits(
            sourceUrl = "",
            mediaType = MediaType.MANGA,
            formatId = "MANGA",
            title = "Berserk",
            author = "Kentaro Miura",
            totalItems = "40",
            description = "Dark fantasy",
            isAdult = true
        )

        assertTrue(ok)
        val saved = repo.items.single()
        assertTrue(saved.isAdult)
    }

    @Test
    fun commitMetadataEdits_invalidUrlOrProgressExceedsTotal_returnsFalseWithoutSaving() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "item-val-1",
            type = "NOVEL",
            format = "WEB_NOVEL",
            title = "Original",
            currentProgress = 25,
            totalItems = 100,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 1000L,
            dateAdded = 1000L,
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )
        vm.initialize("item-val-1", null)

        assertFalse(
            vm.commitMetadataEdits(
                sourceUrl = "not-a-url",
                mediaType = MediaType.NOVEL,
                formatId = "WEB_NOVEL",
                title = "Changed",
                author = "",
                totalItems = "100",
                description = "",
            )
        )
        assertEquals("Source URL must start with http:// or https://", vm.uiState.value.errorMsg)
        assertEquals("Original", repo.items.single().title)

        assertFalse(
            vm.commitMetadataEdits(
                sourceUrl = "",
                mediaType = MediaType.NOVEL,
                formatId = "WEB_NOVEL",
                title = "Changed",
                author = "",
                totalItems = "10",
                description = "",
            )
        )
        assertEquals("Progress cannot exceed total items", vm.uiState.value.errorMsg)
        assertEquals("Original", repo.items.single().title)
    }

    @Test
    fun commitMetadataEdits_newItem_updatesDraftWithoutImmediateDbWrite() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        val ok = vm.commitMetadataEdits(
            sourceUrl = "https://example.com/novel",
            mediaType = MediaType.MANGA,
            formatId = "MANHWA",
            title = "New Manhwa",
            author = "Studio",
            totalItems = "50",
            description = "Synopsis",
        )

        assertTrue(ok)
        assertTrue(vm.uiState.value.isNew)
        assertEquals(0, repo.items.size)
        assertEquals("New Manhwa", vm.uiState.value.title)
        assertEquals("MANHWA", vm.uiState.value.formatId)

        vm.save()
        assertEquals(1, repo.items.size)
        assertEquals("MANHWA", repo.items.single().format)
        assertEquals("KR", repo.items.single().countryOfOrigin)
    }

    @Test
    fun observeItem_whileMetadataSheetOpen_ignoresDbEmissionsUntilClosed() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "sheet-guard-1",
            type = "NOVEL",
            title = "Initial Title",
            currentProgress = 5,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 1000L,
            dateAdded = 1000L,
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )
        vm.initialize("sheet-guard-1", null)
        assertEquals("Initial Title", vm.uiState.value.title)

        vm.setMetadataSheetOpen(true)
        repo.update(existing.copy(title = "Background Update"))
        assertEquals("Initial Title", vm.uiState.value.title)

        vm.setMetadataSheetOpen(false)
        repo.update(existing.copy(title = "Background Update 2"))
        assertEquals("Background Update 2", vm.uiState.value.title)
    }

    @Test
    fun observeItem_mangaKr_normalizesFormatToManhwa_andSwitchingToMangaClearsKr() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "manhwa-kr-1",
            type = "MANGA",
            format = "MANGA",
            countryOfOrigin = "KR",
            title = "Omniscient Reader",
            userStatus = UserStatus.CURRENT,
            lastUpdated = 1000L,
            dateAdded = 1000L,
        )
        repo.items.add(existing)

        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )
        vm.initialize("manhwa-kr-1", null)
        assertEquals("MANHWA", vm.uiState.value.formatId)

        assertTrue(
            vm.commitMetadataEdits(
                sourceUrl = "",
                mediaType = MediaType.MANGA,
                formatId = "MANGA",
                title = "Omniscient Reader",
                author = "",
                totalItems = "",
                description = "",
            )
        )
        val saved = repo.items.single()
        assertEquals("MANGA", saved.format)
        assertNull(saved.countryOfOrigin)
        assertEquals("typ_manga", saved.typeId)
    }

    @Test
    fun scrapeUrl_failure_setsScrapeErrorWithoutSettingScreenErrorMsg() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(
            savedStateHandle = SavedStateHandle(),
            repository = repo,
            scraper = MetadataScraper(SourceRegistry(emptyList()), ioDispatcher = testDispatcher),
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )

        vm.scrapeUrl("http://127.0.0.1/blocked")
        testScheduler.advanceUntilIdle()

        assertFalse(vm.uiState.value.isScraping)
        assertNotNull(vm.uiState.value.scrapeError)
        assertNull(vm.uiState.value.errorMsg)
    }

    @Test
    fun commitMetadataEdits_updatesAverageScoreSuccessfully() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "item-score-1",
            type = "ANIME",
            format = "TV",
            title = "Frieren",
            currentProgress = 12,
            totalItems = 28,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 1000L,
            dateAdded = 500L,
            averageScore = 85
        )
        repo.items.add(existing)

        val vm = createViewModel(
            repository = repo,
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )
        vm.initialize("item-score-1", null)
        assertEquals(85, vm.uiState.value.averageScore)

        val ok = vm.commitMetadataEdits(
            sourceUrl = "",
            mediaType = MediaType.ANIME,
            formatId = "TV",
            title = "Frieren",
            author = "Madhouse",
            totalItems = "28",
            description = "Fantasy",
            averageScore = "92"
        )

        assertTrue(ok)
        assertEquals(92, vm.uiState.value.averageScore)
        val saved = repo.items.single()
        assertEquals(92, saved.averageScore)
    }

    @Test
    fun commitMetadataEdits_invalidAverageScore_returnsFalseWithoutSaving() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "item-score-2",
            type = "ANIME",
            format = "TV",
            title = "Test",
            currentProgress = 0,
            userStatus = UserStatus.PLANNING,
            lastUpdated = 1000L,
            dateAdded = 500L,
            averageScore = 50
        )
        repo.items.add(existing)

        val vm = createViewModel(
            repository = repo,
            okHttpClient = OkHttpClient(),
            cacheDir = File(".")
        )
        vm.initialize("item-score-2", null)

        val ok = vm.commitMetadataEdits(
            sourceUrl = "",
            mediaType = MediaType.ANIME,
            formatId = "TV",
            title = "Test",
            author = "",
            totalItems = "",
            description = "",
            averageScore = "150"
        )

        assertFalse(ok)
        assertEquals("Average score must be between 0 and 100", vm.uiState.value.errorMsg)
        val saved = repo.items.single()
        assertEquals(50, saved.averageScore)
    }

    @Test
    fun save_existingItem_doesNotTriggerDuplicatePushFromViewModel() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "existing-no-dup-push",
            mediaType = MediaType.MANGA,
            title = "Dandadan",
            currentProgress = 50,
            totalItems = 100,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L
        )
        repo.items.add(existing)

        val prefs = FakeSharedPreferences()
        val tokenStore = AnilistTokenStore(prefs).apply {
            accessToken = "mock_token"
            autoUpdateAfterReading = true
            autoUpdateOnMarkRead = "NEVER"
        }
        val syncEngine = TestSyncEngine()

        val vm = createViewModel(
            repository = repo,
            syncEngine = syncEngine,
            tokenStore = tokenStore
        )
        vm.initialize("existing-no-dup-push", null)
        vm.updateUserStatus(UserStatus.COMPLETED)
        vm.save()

        assertNull(syncEngine.pushedMediaId)
    }

    @Test
    fun save_withTempCoverInCacheDir_promotesToCoverCacheAndSurvivesCacheClear() = runTest {
        val tempRoot = kotlin.io.path.createTempDirectory("lazydex_cover_test").toFile()
        try {
            val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
            val filesDir = File(tempRoot, "files").apply { mkdirs() }
            val fakeContext = object : android.content.ContextWrapper(null) {
                override fun getFilesDir(): File = filesDir
                override fun getExternalFilesDir(type: String?): File? = null
                override fun getApplicationContext(): android.content.Context = this
            }
            val coverCache = app.lazydex.data.cache.CoverCache(fakeContext)
            val tempCover = File(cacheDir, "temp_cover_123.jpg").apply {
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }

            val repo = FakeRepository()
            val vm = createViewModel(
                repository = repo,
                cacheDir = cacheDir,
                coverCache = coverCache,
            )

            vm.initialize(null, null)
            vm.updateTitle("Promoted Cover Manga")
            vm.updateCoverImagePath(tempCover.absolutePath)
            vm.save()

            val saved = repo.items.single()
            val expectedPermanentFile = coverCache.getCustomCoverFile(saved.id)
            assertEquals(expectedPermanentFile.absolutePath, saved.coverImagePath)
            assertEquals(expectedPermanentFile.absolutePath, vm.uiState.value.coverImagePath)
            assertTrue(expectedPermanentFile.exists())
            assertFalse(tempCover.exists())

            // Simulates SettingsViewModel.clearTemporaryCache()
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            assertTrue(expectedPermanentFile.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun save_withCoverOutsideCacheDir_leavesPathUntouched() = runTest {
        val tempRoot = kotlin.io.path.createTempDirectory("lazydex_cover_outside_test").toFile()
        try {
            val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
            val filesDir = File(tempRoot, "files").apply { mkdirs() }
            val externalDir = File(tempRoot, "external").apply { mkdirs() }
            val fakeContext = object : android.content.ContextWrapper(null) {
                override fun getFilesDir(): File = filesDir
                override fun getExternalFilesDir(type: String?): File? = null
                override fun getApplicationContext(): android.content.Context = this
            }
            val coverCache = app.lazydex.data.cache.CoverCache(fakeContext)
            val externalCover = File(externalDir, "user_cover.jpg").apply {
                writeBytes(byteArrayOf(5, 6, 7, 8))
            }

            val repo = FakeRepository()
            val vm = createViewModel(
                repository = repo,
                cacheDir = cacheDir,
                coverCache = coverCache,
            )

            vm.initialize(null, null)
            vm.updateTitle("External Cover Manga")
            vm.updateCoverImagePath(externalCover.absolutePath)
            vm.save()

            val saved = repo.items.single()
            assertEquals(externalCover.absolutePath, saved.coverImagePath)
            assertTrue(externalCover.exists())
            assertFalse(coverCache.getCustomCoverFile(saved.id).exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun searchAniListTracker_success_updatesResultsAndClearsError() = runTest {
        val jsonBody = """
            {"data":{"Page":{"media":[{
                "id": 105398,
                "title": {"userPreferred": "Solo Leveling", "english": "Solo Leveling"},
                "format": "MANGA",
                "status": "FINISHED",
                "averageScore": 86,
                "description": "In a world where hunters battle monsters."
            }]}}}
        """.trimIndent()
        val fakeOkHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                okhttp3.Response.Builder()
                    .request(chain.request())
                    .protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(jsonBody.toResponseBody())
                    .build()
            }
            .build()
        val api = AnilistApi(
            okHttpClient = fakeOkHttp,
            tokenStore = AnilistTokenStore(FakeSharedPreferences()),
            limiter = TokenBucketLimiter(),
            ioDispatcher = testDispatcher,
        )
        val vm = createViewModel(client = api)

        vm.searchAniListTracker("Solo Leveling")

        val state = vm.uiState.value
        assertFalse(state.isSearchingTracker)
        assertNull(state.trackerSearchError)
        assertEquals(1, state.trackerSearchResults.size)
        assertEquals(105398, state.trackerSearchResults.first().id)
        assertEquals("In a world where hunters battle monsters.", state.trackerSearchResults.first().description)
    }

    @Test
    fun searchAniListTracker_failure_setsError_andClearResets() = runTest {
        val fakeOkHttp = OkHttpClient.Builder()
            .addInterceptor { throw java.io.IOException("Network unavailable") }
            .build()
        val api = AnilistApi(
            okHttpClient = fakeOkHttp,
            tokenStore = AnilistTokenStore(FakeSharedPreferences()),
            limiter = TokenBucketLimiter(),
            ioDispatcher = testDispatcher,
        )
        val vm = createViewModel(client = api)

        vm.searchAniListTracker("Solo Leveling")

        assertFalse(vm.uiState.value.isSearchingTracker)
        assertEquals("Network unavailable", vm.uiState.value.trackerSearchError)
        assertTrue(vm.uiState.value.trackerSearchResults.isEmpty())

        vm.clearTrackerSearchResults()
        assertNull(vm.uiState.value.trackerSearchError)
        assertTrue(vm.uiState.value.trackerSearchResults.isEmpty())
    }

    @Test
    fun commitMetadataEdits_updatesGenresAndTags_andDeduplicates() = runTest {
        val repo = FakeRepository()
        repo.items.add(
            MediaItem(
                id = "item-1",
                mediaType = MediaType.MANGA,
                title = "Solo Leveling",
                userStatus = UserStatus.PLANNING,
                genres = listOf("Action"),
                tags = listOf("hunters"),
            )
        )
        val vm = createViewModel(repository = repo)
        vm.initialize("item-1", null)

        val ok = vm.commitMetadataEdits(
            sourceUrl = "",
            mediaType = MediaType.MANGA,
            formatId = null,
            title = "Solo Leveling",
            author = "Chugong",
            totalItems = "",
            description = "",
            genres = listOf(" Action ", "Fantasy", "Action", " "),
            tags = listOf("magic", " ", "magic"),
        )

        assertTrue(ok)
        assertEquals(listOf("Action", "Fantasy"), vm.uiState.value.genres)
        assertEquals(listOf("magic"), vm.uiState.value.tags)
        assertEquals(listOf("Action", "Fantasy"), repo.getById("item-1")?.genres)
        assertEquals(listOf("magic"), repo.getById("item-1")?.tags)
    }

    @Test
    fun commitMetadataEdits_updatesRepeatAndVolumesEnabledAtomically() = runTest {
        val repo = FakeRepository()
        repo.items.add(
            MediaItem(
                id = "item-1",
                mediaType = MediaType.MANGA,
                title = "Solo Leveling",
                userStatus = UserStatus.CURRENT,
                repeat = 1,
            )
        )
        val vm = createViewModel(repository = repo)
        vm.initialize("item-1", null)

        val okBoth = vm.commitMetadataEdits(
            sourceUrl = "",
            mediaType = MediaType.MANGA,
            formatId = null,
            title = "Solo Leveling (Re)",
            author = "",
            totalItems = "",
            description = "",
            repeat = 3,
            volumesEnabled = true,
        )
        assertTrue(okBoth)
        assertEquals("Solo Leveling (Re)", repo.getById("item-1")?.title)
        assertEquals(3, repo.getById("item-1")?.repeat)
        assertEquals(true, repo.getById("item-1")?.isVolumesEnabled)

        val okRepeatOnly = vm.commitMetadataEdits(
            sourceUrl = "",
            mediaType = MediaType.MANGA,
            formatId = null,
            title = "Solo Leveling (Re)",
            author = "",
            totalItems = "",
            description = "",
            repeat = 5,
            volumesEnabled = true,
        )
        assertTrue(okRepeatOnly)
        assertEquals(5, repo.getById("item-1")?.repeat)

        val okVolumesOnly = vm.commitMetadataEdits(
            sourceUrl = "",
            mediaType = MediaType.MANGA,
            formatId = null,
            title = "Solo Leveling (Re)",
            author = "",
            totalItems = "",
            description = "",
            repeat = 5,
            volumesEnabled = false,
        )
        assertTrue(okVolumesOnly)
        assertEquals(false, repo.getById("item-1")?.isVolumesEnabled)
    }

    @Test
    fun flushNotes_whileSaveInFlight_queuesPendingAutoSaveAndPersistsFinalEdit() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        var blockFirstUpdate = true
        val savedNotes = mutableListOf<String>()
        val innerRepo = FakeRepository()
        val blockingRepo = object : MediaRepository by innerRepo {
            override suspend fun update(item: MediaItem) {
                if (blockFirstUpdate) {
                    blockFirstUpdate = false
                    gate.await()
                }
                savedNotes.add(item.notes)
                innerRepo.update(item)
            }
        }
        val existing = MediaItem(
            id = "existing-race",
            mediaType = MediaType.NOVEL,
            title = "Race Test",
            currentProgress = 10,
            userStatus = UserStatus.CURRENT,
            notes = "v1",
            lastUpdated = 100L,
            dateAdded = 100L,
        )
        innerRepo.items.add(existing)

        val vm = createViewModel(repository = blockingRepo)
        vm.initialize("existing-race", null)

        // Start first auto-save ("v2") which suspends inside update()
        vm.updateNotes("v2")
        vm.flushNotes()
        assertTrue(vm.uiState.value.isSaving)

        // While first save is in flight, edit notes to "v3" and flush on dismiss
        vm.updateNotes("v3")
        vm.flushNotes()

        // Release the first update; queued pendingAutoSave must drain and persist "v3"
        gate.complete(Unit)
        testScheduler.advanceUntilIdle()

        assertFalse(vm.uiState.value.isSaving)
        assertEquals(listOf("v2", "v3"), savedNotes)
        assertEquals("v3", innerRepo.items.find { it.id == "existing-race" }?.notes)
    }

    @Test
    fun flushNotes_whileSaveInFlightAndThrows_clearsPendingAndKeepsLatestNoteInState() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        var attempts = 0
        val innerRepo = FakeRepository()
        val failingRepo = object : MediaRepository by innerRepo {
            override suspend fun update(item: MediaItem) {
                attempts++
                if (attempts == 1) {
                    gate.await()
                    throw RuntimeException("disk full")
                }
                innerRepo.update(item)
            }
        }
        val existing = MediaItem(
            id = "existing-throw",
            mediaType = MediaType.NOVEL,
            title = "Throw Test",
            currentProgress = 5,
            userStatus = UserStatus.CURRENT,
            notes = "v1",
            lastUpdated = 100L,
            dateAdded = 100L,
        )
        innerRepo.items.add(existing)

        val vm = createViewModel(repository = failingRepo)
        vm.initialize("existing-throw", null)

        vm.updateNotes("v2")
        vm.flushNotes()
        assertTrue(vm.uiState.value.isSaving)

        vm.updateNotes("v3")
        vm.flushNotes()

        gate.complete(Unit)
        testScheduler.advanceUntilIdle()

        assertFalse(vm.uiState.value.isSaving)
        assertEquals(1, attempts)
        assertEquals("disk full", vm.uiState.value.errorMsg)
        assertEquals("v3", vm.uiState.value.notes)
    }

    @Test
    fun flushNotes_withValidationError_doesNotCrashOrDropNote() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "existing-invalid",
            mediaType = MediaType.ANIME,
            title = "Invalid Test",
            currentProgress = 2,
            totalItems = 12,
            userStatus = UserStatus.CURRENT,
            notes = "v1",
            lastUpdated = 100L,
            dateAdded = 100L,
        )
        repo.items.add(existing)

        val vm = createViewModel(repository = repo)
        vm.initialize("existing-invalid", null)

        // Introduce invalid progress (> totalItems) so save() fails validation
        vm.updateCurrentProgress("99")
        vm.updateNotes("v2")
        vm.flushNotes()
        testScheduler.advanceUntilIdle()

        assertNotNull(vm.uiState.value.errorMsg)
        assertEquals("v2", vm.uiState.value.notes)

        // Fix progress and save -> "v2" is persisted
        vm.updateCurrentProgress("3")
        vm.save(exitOnSuccess = false)
        testScheduler.advanceUntilIdle()

        assertEquals("v2", repo.items.find { it.id == "existing-invalid" }?.notes)
    }

    @Test
    fun save_mangaStandardWithCountry_setsFormatAndCountry_andOneShotKeepsCountry() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "manga-origin-1",
            type = "MANGA",
            format = "MANHWA",
            countryOfOrigin = "KR",
            title = "Tower of God",
            userStatus = UserStatus.CURRENT,
            lastUpdated = 1000L,
            dateAdded = 1000L,
        )
        repo.items.add(existing)

        val vm = createViewModel(repository = repo)
        vm.initialize("manga-origin-1", null)

        // Switch country to JP with Standard (formatId = null) -> MANGA / JP
        assertTrue(
            vm.commitMetadataEdits(
                sourceUrl = "",
                mediaType = MediaType.MANGA,
                formatId = null,
                title = "Tower of God",
                author = "",
                totalItems = "",
                description = "",
                countryOfOrigin = "JP",
            )
        )
        var saved = repo.items.single()
        assertEquals("MANGA", saved.format)
        assertEquals("JP", saved.countryOfOrigin)

        // Switch to One Shot + KR -> preserves ONE_SHOT and KR
        assertTrue(
            vm.commitMetadataEdits(
                sourceUrl = "",
                mediaType = MediaType.MANGA,
                formatId = "ONE_SHOT",
                title = "Tower of God",
                author = "",
                totalItems = "",
                description = "",
                countryOfOrigin = "KR",
            )
        )
        saved = repo.items.single()
        assertEquals("ONE_SHOT", saved.format)
        assertEquals("KR", saved.countryOfOrigin)

        // Switch back to Standard + KR -> MANHWA / KR
        assertTrue(
            vm.commitMetadataEdits(
                sourceUrl = "",
                mediaType = MediaType.MANGA,
                formatId = null,
                title = "Tower of God",
                author = "",
                totalItems = "",
                description = "",
                countryOfOrigin = "KR",
            )
        )
        saved = repo.items.single()
        assertEquals("MANHWA", saved.format)
        assertEquals("KR", saved.countryOfOrigin)
    }

    @Test
    fun save_novelToCustomType_doesNotLeakLightNovelFormat_andDisablesSecondaryProgress() = runTest {
        val repo = FakeRepository()
        val existing = MediaItem(
            id = "novel-custom-1",
            type = "NOVEL",
            format = "LIGHT_NOVEL",
            title = "Spice and Wolf",
            secondaryProgress = 2.0,
            userStatus = UserStatus.CURRENT,
            lastUpdated = 1000L,
            dateAdded = 1000L,
        )
        repo.items.add(existing)

        val vm = createViewModel(repository = repo)
        vm.initialize("novel-custom-1", null)

        assertTrue(
            vm.commitMetadataEdits(
                sourceUrl = "",
                mediaType = MediaType.NOVEL,
                formatId = null,
                title = "Spice and Wolf",
                author = "",
                totalItems = "",
                description = "",
                typeId = "CUSTOM_PODCAST",
                countryOfOrigin = "US",
            )
        )
        val saved = repo.items.single()
        assertEquals("CUSTOM_PODCAST", saved.type)
        assertEquals("", saved.format)
        assertEquals("US", saved.countryOfOrigin)
        assertFalse(vm.uiState.value.hasSecondaryProgress)
    }

    @Test
    fun clearScrapeError_preservesScreenErrorMsg() = runTest {
        val repo = FakeRepository()
        val vm = createViewModel(repository = repo)

        vm.scrapeUrl("http://127.0.0.1/blocked")
        testScheduler.advanceUntilIdle()
        vm.setError("unrelated error")

        assertNotNull(vm.uiState.value.scrapeError)
        assertEquals("unrelated error", vm.uiState.value.errorMsg)

        vm.clearScrapeError()
        assertNull(vm.uiState.value.scrapeError)
        assertEquals("unrelated error", vm.uiState.value.errorMsg)
    }

    @Test
    fun checkBackPressAllowed_cleanAfterLoadingMangaFormat_returnsTrue() = runTest {
        val repo = FakeRepository()
        repo.items.add(
            MediaItem(
                id = "manga-clean-1",
                type = "MANGA",
                format = "MANGA",
                title = "Berserk",
                userStatus = UserStatus.CURRENT,
                lastUpdated = 1000L,
                dateAdded = 1000L,
            )
        )
        val vm = createViewModel(repository = repo)
        vm.initialize("manga-clean-1", null)

        assertTrue(vm.checkBackPressAllowed())
        vm.updateRepeat(2)
        assertFalse(vm.checkBackPressAllowed())
    }
}

