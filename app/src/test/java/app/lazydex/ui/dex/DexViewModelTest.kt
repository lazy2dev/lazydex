package app.lazydex.ui.dex

import app.lazydex.data.local.DisplayPreferences
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.data.local.LibraryGroupMode
import app.lazydex.data.local.StatusShortcutMode
import app.lazydex.data.local.ThemePreferences
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.SortDirection
import app.lazydex.domain.model.SortField
import app.lazydex.domain.model.StatusFilter
import app.lazydex.domain.model.UserStatus
import app.lazydex.domain.repository.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DexViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeThemePreferences : ThemePreferences(null) {
        val sortFieldFlow = MutableStateFlow(SortField.DATE_ADDED)
        val sortDirectionFlow = MutableStateFlow(SortDirection.DESCENDING)
        val displayPrefsFlow = MutableStateFlow(DisplayPreferences())
        override val sortField: Flow<SortField> = sortFieldFlow
        override val sortDirection: Flow<SortDirection> = sortDirectionFlow
        override val displayPreferences: Flow<DisplayPreferences> = displayPrefsFlow

        override suspend fun setSortField(field: SortField) {
            sortFieldFlow.value = field
        }

        override suspend fun setSortDirection(direction: SortDirection) {
            sortDirectionFlow.value = direction
        }

        override suspend fun setGroupMode(mode: LibraryGroupMode) {
            displayPrefsFlow.value = displayPrefsFlow.value.copy(groupMode = mode)
        }

        override suspend fun setShowFormatBadge(enabled: Boolean) {
            displayPrefsFlow.value = displayPrefsFlow.value.copy(showFormatBadge = enabled)
        }

        override suspend fun setShowCountryBadge(enabled: Boolean) {
            displayPrefsFlow.value = displayPrefsFlow.value.copy(showCountryBadge = enabled)
        }

        override suspend fun setShowQuickIncrementButton(enabled: Boolean) {
            displayPrefsFlow.value = displayPrefsFlow.value.copy(showQuickIncrementButton = enabled)
        }

        var lastGridColumnsArg: Int? = null

        override suspend fun setDisplayMode(mode: LibraryDisplayMode) {
            displayPrefsFlow.value = displayPrefsFlow.value.copy(displayMode = mode)
        }

        override suspend fun setGridColumns(columns: Int) {
            lastGridColumnsArg = columns
            displayPrefsFlow.value = displayPrefsFlow.value.copy(gridColumns = columns)
        }

        override suspend fun setShowTypeTabs(enabled: Boolean) {
            displayPrefsFlow.value = displayPrefsFlow.value.copy(showTypeTabs = enabled)
        }

        override suspend fun setStatusShortcutMode(mode: StatusShortcutMode) {
            displayPrefsFlow.value = displayPrefsFlow.value.copy(statusShortcutMode = mode)
        }
    }

    private class FakeMediaRepository(
        val itemsFlow: MutableStateFlow<List<MediaItem>> = MutableStateFlow(emptyList())
    ) : MediaRepository {
        override fun observeFilteredByTypeId(typeId: String?, statusFilter: StatusFilter): Flow<List<MediaItem>> = itemsFlow
        override fun observeAll(): Flow<List<MediaItem>> = itemsFlow
        override fun observeHistory(): Flow<List<MediaItem>> = itemsFlow
        override fun observeByType(mediaType: MediaType): Flow<List<MediaItem>> = itemsFlow
        override fun observeFiltered(mediaType: MediaType?, statusFilter: StatusFilter): Flow<List<MediaItem>> = itemsFlow
        override fun observeById(id: String): Flow<MediaItem?> = flowOf(itemsFlow.value.find { it.id == id })
        override fun observeCount(): Flow<Int> = flowOf(itemsFlow.value.size)
        override fun observeTypeCounts(): Flow<Map<MediaType, Int>> = itemsFlow.map { list ->
            list.groupBy { it.mediaType }.mapValues { it.value.size }
        }
        override fun observeRawTypeCounts(): Flow<Map<String, Int>> = itemsFlow.map { list ->
            list.groupBy { it.type.uppercase() }.mapValues { it.value.size }
        }
        override fun observeStatusCounts(mediaType: MediaType?): Flow<Map<StatusFilter, Int>> = flowOf(emptyMap())
        override fun observeDistinctGenres(mediaType: MediaType?): Flow<List<String>> = flowOf(emptyList())
        override fun observeDistinctTags(mediaType: MediaType?): Flow<List<String>> = flowOf(emptyList())
        override fun observeTopLevelTypes(): Flow<List<TypeConfig>> = flowOf(
            listOf(
                TypeConfig(id = "NOVEL", name = "Novel"),
                TypeConfig(id = "MANGA", name = "Manga"),
                TypeConfig(id = "ANIME", name = "Anime"),
                TypeConfig(id = "MOVIE", name = "Movie"),
                TypeConfig(id = "TV", name = "TV"),
                TypeConfig(id = "GAME", name = "Game")
            )
        )
        override fun observeFormats(parentId: String): Flow<List<TypeConfig>> = flowOf(emptyList())

        override suspend fun getById(id: String): MediaItem? = itemsFlow.value.find { it.id == id }
        override suspend fun getAll(): List<MediaItem> = itemsFlow.value
        override suspend fun add(item: MediaItem): MediaItem = item
        override suspend fun update(item: MediaItem) {}
        override suspend fun delete(id: String) {}
        override suspend fun replaceAll(items: List<MediaItem>) {}
        override suspend fun updateStatus(ids: Collection<String>, status: UserStatus) {
            updateStatusError?.let { throw it }
            itemsFlow.value = itemsFlow.value.map { item ->
                if (item.id in ids) item.copy(userStatus = status) else item
            }
        }
        var updateStatusError: Throwable? = null
        override suspend fun deleteItems(ids: Collection<String>) {
            itemsFlow.value = itemsFlow.value.filterNot { it.id in ids }
        }
    }

    private lateinit var repository: FakeMediaRepository
    private lateinit var themePreferences: FakeThemePreferences
    private lateinit var viewModel: DexViewModel

    private val testItems = listOf(
        MediaItem(
            id = "1",
            title = "Solo Leveling",
            author = "Chugong",
            alternativeTitles = listOf("Only I Level Up"),
            userStatus = UserStatus.CURRENT,
            lastUpdated = 1000L,
            dateAdded = 1000L
        ),
        MediaItem(
            id = "2",
            title = "Omniscient Reader",
            author = "Sing Shong",
            alternativeTitles = listOf("ORV"),
            userStatus = UserStatus.PLANNING,
            lastUpdated = 2000L,
            dateAdded = 2000L
        ),
        MediaItem(
            id = "3",
            title = "The Beginning After The End",
            author = "TurtleMe",
            alternativeTitles = listOf("TBATE"),
            userStatus = UserStatus.COMPLETED,
            lastUpdated = 3000L,
            dateAdded = 3000L
        )
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeMediaRepository(MutableStateFlow(testItems))
        themePreferences = FakeThemePreferences()
        viewModel = DexViewModel(repository, themePreferences, testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `empty query returns all items`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.items.size)

        viewModel.setSearchQuery("")
        advanceTimeBy(300)
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.items.size)

        viewModel.setSearchQuery(null)
        advanceTimeBy(300)
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.items.size)
    }

    @Test
    fun `query matching title filters correctly`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.setSearchQuery("Solo")
        advanceTimeBy(300)
        advanceUntilIdle()

        val items = viewModel.uiState.value.items
        assertEquals(1, items.size)
        assertEquals("Solo Leveling", items[0].title)
    }

    @Test
    fun `query matching author filters correctly`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.setSearchQuery("TurtleMe")
        advanceTimeBy(300)
        advanceUntilIdle()

        val items = viewModel.uiState.value.items
        assertEquals(1, items.size)
        assertEquals("The Beginning After The End", items[0].title)
    }

    @Test
    fun `whitespace trimming and case-insensitive matching`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.setSearchQuery("   sInG sHoNg   ")
        advanceTimeBy(300)
        advanceUntilIdle()

        val items = viewModel.uiState.value.items
        assertEquals(1, items.size)
        assertEquals("Omniscient Reader", items[0].title)
    }

    @Test
    fun `query matching alternative title or titleRomaji filters correctly`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.setSearchQuery("ORV")
        advanceTimeBy(300)
        advanceUntilIdle()

        val items = viewModel.uiState.value.items
        assertEquals(1, items.size)
        assertEquals("Omniscient Reader", items[0].title)
    }

    @Test
    fun `default display mode is LIST and selectTypeId resolves manhwa type`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(app.lazydex.data.local.LibraryDisplayMode.LIST, viewModel.uiState.value.displayMode)

        viewModel.selectTypeId("typ_manhwa")
        advanceUntilIdle()
        assertEquals(MediaType.MANGA, viewModel.uiState.value.selectedType)
    }

    @Test
    fun `alphabetical sorting sorts case-insensitively ascending and descending`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectSortField(SortField.ALPHABETICAL)
        viewModel.selectSortDirection(SortDirection.ASCENDING)
        advanceUntilIdle()

        val ascItems = viewModel.uiState.value.items
        assertEquals("Omniscient Reader", ascItems[0].title)
        assertEquals("Solo Leveling", ascItems[1].title)
        assertEquals("The Beginning After The End", ascItems[2].title)

        viewModel.selectSortDirection(SortDirection.DESCENDING)
        advanceUntilIdle()

        val descItems = viewModel.uiState.value.items
        assertEquals("The Beginning After The End", descItems[0].title)
        assertEquals("Solo Leveling", descItems[1].title)
        assertEquals("Omniscient Reader", descItems[2].title)
    }

    @Test
    fun `toggleSelection enters selection mode and toggles item id`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSelectionMode)
        assertTrue(viewModel.uiState.value.selectedIds.isEmpty())

        viewModel.toggleSelection("1")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSelectionMode)
        assertEquals(setOf("1"), viewModel.uiState.value.selectedIds)

        viewModel.toggleSelection("2")
        advanceUntilIdle()
        assertEquals(setOf("1", "2"), viewModel.uiState.value.selectedIds)

        viewModel.toggleSelection("1")
        viewModel.toggleSelection("2")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isSelectionMode)
        assertTrue(viewModel.uiState.value.selectedIds.isEmpty())
    }

    @Test
    fun `selectAll selects all items in current list and invertSelection flips selection`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.toggleSelection("1")
        advanceUntilIdle()
        assertEquals(setOf("1"), viewModel.uiState.value.selectedIds)

        viewModel.selectAll()
        advanceUntilIdle()
        assertEquals(setOf("1", "2", "3"), viewModel.uiState.value.selectedIds)

        viewModel.invertSelection()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.selectedIds.isEmpty())
        assertFalse(viewModel.uiState.value.isSelectionMode)

        viewModel.toggleSelection("1")
        advanceUntilIdle()
        viewModel.invertSelection()
        advanceUntilIdle()
        assertEquals(setOf("2", "3"), viewModel.uiState.value.selectedIds)
    }

    @Test
    fun `toggleRangeSelection selects range between last selected and target`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.toggleSelection("1")
        advanceUntilIdle()
        viewModel.toggleRangeSelection("3")
        advanceUntilIdle()

        assertEquals(setOf("1", "2", "3"), viewModel.uiState.value.selectedIds)
    }

    @Test
    fun `updateStatusForSelected updates repository and clears selection`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.toggleSelection("1")
        viewModel.toggleSelection("2")
        advanceUntilIdle()

        viewModel.updateStatusForSelected(UserStatus.COMPLETED)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSelectionMode)
        assertTrue(viewModel.uiState.value.selectedIds.isEmpty())

        val updatedItems = repository.itemsFlow.value
        assertEquals(UserStatus.COMPLETED, updatedItems.find { it.id == "1" }?.userStatus)
        assertEquals(UserStatus.COMPLETED, updatedItems.find { it.id == "2" }?.userStatus)
    }

    @Test
    fun `selectStatus re-clicking active status toggles back to ALL`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(StatusFilter.ALL, viewModel.uiState.value.selectedStatus)
        assertEquals(3, viewModel.uiState.value.items.size)

        viewModel.selectStatus(StatusFilter.CURRENT)
        advanceUntilIdle()
        assertEquals(StatusFilter.CURRENT, viewModel.uiState.value.selectedStatus)
        assertEquals(listOf("1"), viewModel.uiState.value.items.map { it.id })

        // Clicking same status again toggles back to ALL
        viewModel.selectStatus(StatusFilter.CURRENT)
        advanceUntilIdle()
        assertEquals(StatusFilter.ALL, viewModel.uiState.value.selectedStatus)
        assertEquals(3, viewModel.uiState.value.items.size)
    }

    @Test
    fun `setGroupMode updates preferences and uiState`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(LibraryGroupMode.BY_DEFAULT, viewModel.uiState.value.groupMode)

        viewModel.setGroupMode(LibraryGroupMode.BY_STATUS)
        advanceUntilIdle()
        assertEquals(LibraryGroupMode.BY_STATUS, viewModel.uiState.value.groupMode)
    }

    @Test
    fun `setShowFormatBadge and setShowQuickIncrementButton update uiState`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(false, viewModel.uiState.value.showFormatBadge)
        assertEquals(false, viewModel.uiState.value.showCountryBadge)
        assertEquals(true, viewModel.uiState.value.showQuickIncrementButton)

        viewModel.setShowFormatBadge(true)
        viewModel.setShowCountryBadge(true)
        viewModel.setShowQuickIncrementButton(false)
        advanceUntilIdle()

        assertEquals(true, viewModel.uiState.value.showFormatBadge)
        assertEquals(true, viewModel.uiState.value.showCountryBadge)
        assertEquals(false, viewModel.uiState.value.showQuickIncrementButton)
    }

    @Test
    fun `DisplayPreferences defaults showFormatBadge false and showQuickIncrementButton true`() {
        val prefs = DisplayPreferences()
        assertEquals(false, prefs.showFormatBadge)
        assertEquals(false, prefs.showCountryBadge)
        assertEquals(true, prefs.showQuickIncrementButton)
    }

    @Test
    fun `getItemsForType correctly partitions media items by type`() {
        val novel = MediaItem(id = "n1", type = "NOVEL", title = "Novel 1", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val manga = MediaItem(id = "m1", type = "MANGA", title = "Manga 1", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val anime = MediaItem(id = "a1", type = "ANIME", title = "Anime 1", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val game = MediaItem(id = "g1", type = "GAME", title = "Game 1", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val list = listOf(novel, manga, anime, game)

        assertEquals(4, DexViewModel.getItemsForType(list, null).size)
        assertEquals(listOf(novel), DexViewModel.getItemsForType(list, "NOVEL"))
        assertEquals(listOf(manga), DexViewModel.getItemsForType(list, "MANGA"))
        assertEquals(listOf(anime), DexViewModel.getItemsForType(list, "ANIME"))
        assertEquals(listOf(game), DexViewModel.getItemsForType(list, "GAME"))
    }

    @Test
    fun `selectAll on active type tab selects only items of that type`() = runTest(testDispatcher) {
        val mixedItems = listOf(
            MediaItem(id = "n1", type = "NOVEL", title = "Novel 1", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L),
            MediaItem(id = "m1", type = "MANGA", title = "Manga 1", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        )
        repository.itemsFlow.value = mixedItems
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectTypeId("MANGA")
        advanceUntilIdle()

        viewModel.selectAll()
        advanceUntilIdle()

        assertEquals(setOf("m1"), viewModel.uiState.value.selectedIds)
    }

    @Test
    fun `per-tab format filter isolation preserves independent format filter per category`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        // 1. On Manga tab, select MANHWA
        viewModel.selectTypeId("MANGA")
        viewModel.selectFormatId("MANHWA")
        advanceUntilIdle()
        assertEquals("MANHWA", viewModel.uiState.value.selectedFormatId)

        // 2. Switch to Anime tab: defaults to null
        viewModel.selectTypeId("ANIME")
        advanceUntilIdle()
        assertEquals(null, viewModel.uiState.value.selectedFormatId)

        // 3. Switch back to Manga tab: restores MANHWA
        viewModel.selectTypeId("MANGA")
        advanceUntilIdle()
        assertEquals("MANHWA", viewModel.uiState.value.selectedFormatId)
    }

    @Test
    fun `matchesFormat correctly handles Manhwa, Manhua and Manga`() {
        val manhwa = MediaItem(id = "1", type = "MANGA", format = "MANGA", countryOfOrigin = "KR", title = "Solo", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val manhua = MediaItem(id = "2", type = "MANGA", format = "MANGA", countryOfOrigin = "CN", title = "Tales", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val manga = MediaItem(id = "3", type = "MANGA", format = "MANGA", countryOfOrigin = "JP", title = "One Piece", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val oneShot = MediaItem(id = "4", type = "MANGA", format = "ONE_SHOT", countryOfOrigin = "JP", title = "Pilot", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)

        // MANHWA filter
        assertTrue(manhwa.matchesFormat("MANHWA"))
        assertFalse(manhua.matchesFormat("MANHWA"))
        assertFalse(manga.matchesFormat("MANHWA"))
        assertFalse(oneShot.matchesFormat("MANHWA"))

        // MANHUA filter
        assertFalse(manhwa.matchesFormat("MANHUA"))
        assertTrue(manhua.matchesFormat("MANHUA"))
        assertFalse(manga.matchesFormat("MANHUA"))
        assertFalse(oneShot.matchesFormat("MANHUA"))

        // MANGA filter
        assertFalse(manhwa.matchesFormat("MANGA"))
        assertFalse(manhua.matchesFormat("MANGA"))
        assertTrue(manga.matchesFormat("MANGA"))
        assertFalse(oneShot.matchesFormat("MANGA"))

        // ONE_SHOT filter
        assertFalse(manhwa.matchesFormat("ONE_SHOT"))
        assertFalse(manhua.matchesFormat("ONE_SHOT"))
        assertFalse(manga.matchesFormat("ONE_SHOT"))
        assertTrue(oneShot.matchesFormat("ONE_SHOT"))
    }

    @Test
    fun `format filter on one tab does not affect items on another tab`() = runTest(testDispatcher) {
        val manga = MediaItem(id = "m1", type = "MANGA", format = "MANGA", countryOfOrigin = "KR", title = "Solo", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val anime = MediaItem(id = "a1", type = "ANIME", format = "TV", title = "Frieren", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        repository.itemsFlow.value = listOf(manga, anime)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectTypeId("MANGA")
        viewModel.selectFormatId("MANHWA")
        advanceUntilIdle()

        // Manga items filtered to Manhwa
        val mangaItems = DexViewModel.getItemsForType(viewModel.uiState.value.items, "MANGA")
        assertEquals(1, mangaItems.size)
        assertEquals("m1", mangaItems[0].id)

        // Anime items NOT filtered out by Manga's MANHWA filter
        val animeItems = DexViewModel.getItemsForType(viewModel.uiState.value.items, "ANIME")
        assertEquals(1, animeItems.size)
        assertEquals("a1", animeItems[0].id)
    }

    @Test
    fun `selectTypeId preserves items instance reference without re-sorting`() = runTest(testDispatcher) {
        val mixedItems = listOf(
            MediaItem(id = "n1", type = "NOVEL", title = "Novel 1", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L),
            MediaItem(id = "m1", type = "MANGA", title = "Manga 1", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        )
        repository.itemsFlow.value = mixedItems
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val initialItems = viewModel.uiState.value.items
        viewModel.selectTypeId("MANGA")
        advanceUntilIdle()
        val afterItems = viewModel.uiState.value.items

        assertTrue("Items list reference must remain identical on tab switch", initialItems === afterItems)
    }

    @Test
    fun `topLevelTypes prunes empty categories and keeps only categories with items`() = runTest(testDispatcher) {
        val animeOnly = listOf(
            MediaItem(id = "a1", type = "ANIME", title = "Anime 1", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        )
        repository.itemsFlow.value = animeOnly
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val types = viewModel.uiState.value.topLevelTypes
        assertEquals(1, types.size)
        assertEquals("ANIME", types[0].id)
    }

    @Test
    fun `topLevelTypes emits empty list when entire library has zero items`() = runTest(testDispatcher) {
        repository.itemsFlow.value = emptyList()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val types = viewModel.uiState.value.topLevelTypes
        assertTrue(types.isEmpty())
    }

    @Test
    fun `topLevelTypes keeps MOVIE tab and excludes NOVEL for movie-only library`() = runTest(testDispatcher) {
        repository.itemsFlow.value = listOf(
            MediaItem(id = "mv1", type = "MOVIE", title = "Spirited Away", userStatus = UserStatus.COMPLETED, lastUpdated = 1L, dateAdded = 1L)
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val types = viewModel.uiState.value.topLevelTypes
        assertEquals(listOf("MOVIE"), types.map { it.id })
    }

    @Test
    fun `topLevelTypes keeps TV tab and excludes NOVEL for tv-only library`() = runTest(testDispatcher) {
        repository.itemsFlow.value = listOf(
            MediaItem(id = "tv1", type = "TV", title = "Severance", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val types = viewModel.uiState.value.topLevelTypes
        assertEquals(listOf("TV"), types.map { it.id })
    }

    @Test
    fun `per-tab status filter isolation preserves independent filter per category`() = runTest(testDispatcher) {
        val mixedItems = listOf(
            MediaItem(id = "m1", type = "MANGA", title = "Manga Plan", userStatus = UserStatus.PLANNING, lastUpdated = 1L, dateAdded = 1L),
            MediaItem(id = "m2", type = "MANGA", title = "Manga Curr", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L),
            MediaItem(id = "a1", type = "ANIME", title = "Anime Plan", userStatus = UserStatus.PLANNING, lastUpdated = 1L, dateAdded = 1L),
            MediaItem(id = "a2", type = "ANIME", title = "Anime Curr", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        )
        repository.itemsFlow.value = mixedItems
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        // 1. On Manga tab, select CURRENT
        viewModel.selectTypeId("MANGA")
        viewModel.selectStatus(StatusFilter.CURRENT)
        advanceUntilIdle()
        assertEquals(StatusFilter.CURRENT, viewModel.uiState.value.selectedStatus)
        assertEquals(
            listOf("m2"),
            DexViewModel.getItemsForType(viewModel.uiState.value.items, "MANGA").map { it.id }
        )
        assertEquals(
            setOf("a1", "a2"),
            DexViewModel.getItemsForType(viewModel.uiState.value.items, "ANIME").map { it.id }.toSet()
        )

        // 2. Switch to Anime tab: should default to ALL (not CURRENT)
        viewModel.selectTypeId("ANIME")
        advanceUntilIdle()
        assertEquals(StatusFilter.ALL, viewModel.uiState.value.selectedStatus)

        // 3. Switch back to Manga tab: should restore CURRENT
        viewModel.selectTypeId("MANGA")
        advanceUntilIdle()
        assertEquals(StatusFilter.CURRENT, viewModel.uiState.value.selectedStatus)
    }

    @Test
    fun `clearFilters resets format, ratings, dates, genres and tags`() = runTest(testDispatcher) {
        val testItem = MediaItem(
            id = "m1",
            type = "MANGA",
            format = "MANGA",
            title = "Test Manga",
            author = "Oda",
            genres = listOf("Action"),
            tags = listOf("Pirates"),
            userStatus = UserStatus.CURRENT,
            lastUpdated = 1L,
            dateAdded = 1L
        )
        val otherItem = MediaItem(
            id = "m2",
            type = "MANGA",
            format = "MANHWA",
            countryOfOrigin = "KR",
            title = "Other Manhwa",
            author = "Chugong",
            genres = listOf("Fantasy"),
            tags = listOf("Dungeons"),
            userStatus = UserStatus.PLANNING,
            lastUpdated = 2L,
            dateAdded = 2L
        )
        repository.itemsFlow.value = listOf(testItem, otherItem)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectFormatId("MANGA")
        viewModel.setGenreFilters(included = setOf("Action"), excluded = emptySet())
        viewModel.setTagFilters(included = setOf("Pirates"), excluded = emptySet())
        viewModel.setRatingRange(8.0, 10.0)
        viewModel.setDateRange(100L, 200L)
        advanceUntilIdle()

        assertEquals("MANGA", viewModel.uiState.value.selectedFormatId)
        assertTrue(viewModel.uiState.value.selectedGenres.contains("action"))
        assertTrue(viewModel.uiState.value.selectedTags.contains("pirates"))
        assertTrue(viewModel.uiState.value.items.isEmpty())

        viewModel.clearFilters()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.selectedFormatId)
        assertTrue(viewModel.uiState.value.selectedGenres.isEmpty())
        assertTrue(viewModel.uiState.value.selectedTags.isEmpty())
        assertNull(viewModel.uiState.value.minRating)
        assertNull(viewModel.uiState.value.maxRating)
        assertNull(viewModel.uiState.value.dateRangeStart)
        assertNull(viewModel.uiState.value.dateRangeEnd)
        assertEquals(2, viewModel.uiState.value.items.size)
    }

    @Test
    fun `selectFormatId when selectedTypeId is null filters items by format`() = runTest(testDispatcher) {
        val manhwa = MediaItem(id = "m1", type = "MANGA", format = "MANHWA", countryOfOrigin = "KR", title = "Solo", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val manga = MediaItem(id = "m2", type = "MANGA", format = "MANGA", countryOfOrigin = "JP", title = "One Piece", userStatus = UserStatus.CURRENT, lastUpdated = 2L, dateAdded = 2L)
        repository.itemsFlow.value = listOf(manhwa, manga)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectFormatId("MANHWA")
        advanceUntilIdle()

        assertEquals("MANHWA", viewModel.uiState.value.selectedFormatId)
        assertEquals(listOf("m1"), viewModel.uiState.value.items.map { it.id })
    }

    @Test
    fun `selectType and typ_ prefix share filter state and filter items`() = runTest(testDispatcher) {
        val manhwa = MediaItem(id = "m1", type = "MANGA", format = "MANHWA", countryOfOrigin = "KR", title = "Solo", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val manga = MediaItem(id = "m2", type = "MANGA", format = "MANGA", countryOfOrigin = "JP", title = "One Piece", userStatus = UserStatus.PLANNING, lastUpdated = 2L, dateAdded = 2L)
        val anime = MediaItem(id = "a1", type = "ANIME", format = "TV", title = "Frieren", userStatus = UserStatus.PLANNING, lastUpdated = 3L, dateAdded = 3L)
        repository.itemsFlow.value = listOf(manhwa, manga, anime)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectType(MediaType.MANGA)
        viewModel.selectStatus(StatusFilter.CURRENT)
        viewModel.selectFormatId("MANHWA")
        advanceUntilIdle()

        assertEquals(StatusFilter.CURRENT, viewModel.uiState.value.selectedStatus)
        assertEquals("MANHWA", viewModel.uiState.value.selectedFormatId)
        assertEquals(
            listOf("m1"),
            DexViewModel.getItemsForType(viewModel.uiState.value.items, "MANGA").map { it.id }
        )

        // Switching to canonical "MANGA" ID retains same filters
        viewModel.selectTypeId("MANGA")
        advanceUntilIdle()
        assertEquals(StatusFilter.CURRENT, viewModel.uiState.value.selectedStatus)
        assertEquals("MANHWA", viewModel.uiState.value.selectedFormatId)
        assertEquals(
            listOf("a1"),
            DexViewModel.getItemsForType(viewModel.uiState.value.items, "ANIME").map { it.id }
        )
    }

    @Test
    fun `selecting specific tab clears ALL fallback filter so UI and items stay in sync`() = runTest(testDispatcher) {
        val mangaCurr = MediaItem(id = "m1", type = "MANGA", title = "Manga Curr", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val mangaPlan = MediaItem(id = "m2", type = "MANGA", title = "Manga Plan", userStatus = UserStatus.PLANNING, lastUpdated = 2L, dateAdded = 2L)
        repository.itemsFlow.value = listOf(mangaCurr, mangaPlan)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectStatus(StatusFilter.CURRENT)
        advanceUntilIdle()
        assertEquals(StatusFilter.CURRENT, viewModel.uiState.value.selectedStatus)
        assertEquals(listOf("m1"), viewModel.uiState.value.items.map { it.id })

        viewModel.selectTypeId("MANGA")
        advanceUntilIdle()
        assertEquals(StatusFilter.ALL, viewModel.uiState.value.selectedStatus)
        assertEquals(setOf("m1", "m2"), viewModel.uiState.value.items.map { it.id }.toSet())
    }

    @Test
    fun `deleteSelected removes selected items and clears selection`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.toggleSelection("1")
        viewModel.toggleSelection("3")
        advanceUntilIdle()
        assertEquals(setOf("1", "3"), viewModel.uiState.value.selectedIds)

        viewModel.deleteSelected()
        advanceUntilIdle()

        assertEquals(emptySet<String>(), viewModel.uiState.value.selectedIds)
        assertEquals(listOf("2"), viewModel.uiState.value.items.map { it.id })
    }

    @Test
    fun `setGenreFilters supports tri-state include and exclude case-insensitively`() = runTest(testDispatcher) {
        val a = MediaItem(id = "a", mediaType = MediaType.ANIME, userStatus = UserStatus.CURRENT, title = "A", genres = listOf("Action", "Fantasy"), lastUpdated = 1L, dateAdded = 1L)
        val b = MediaItem(id = "b", mediaType = MediaType.ANIME, userStatus = UserStatus.CURRENT, title = "B", genres = listOf("Action", "Horror"), lastUpdated = 2L, dateAdded = 2L)
        val c = MediaItem(id = "c", mediaType = MediaType.ANIME, userStatus = UserStatus.CURRENT, title = "C", genres = listOf("Comedy"), lastUpdated = 3L, dateAdded = 3L)
        repository.itemsFlow.value = listOf(a, b, c)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        // Include Action, exclude Horror -> only "a"
        viewModel.setGenreFilters(included = setOf("Action"), excluded = setOf("HORROR"))
        advanceUntilIdle()
        assertEquals(listOf("a"), viewModel.uiState.value.items.map { it.id })
        assertEquals(setOf("action"), viewModel.uiState.value.selectedGenres)
        assertEquals(setOf("horror"), viewModel.uiState.value.excludedGenres)

        // Exclude-only -> "a" and "c"
        viewModel.setGenreFilters(included = emptySet(), excluded = setOf("Horror"))
        advanceUntilIdle()
        assertEquals(setOf("a", "c"), viewModel.uiState.value.items.map { it.id }.toSet())

        // clearFilters resets both included and excluded
        viewModel.clearFilters()
        advanceUntilIdle()
        assertEquals(emptySet<String>(), viewModel.uiState.value.selectedGenres)
        assertEquals(emptySet<String>(), viewModel.uiState.value.excludedGenres)
        assertEquals(3, viewModel.uiState.value.items.size)
    }

    @Test
    fun `setTagFilters supports tri-state include and exclude`() = runTest(testDispatcher) {
        val a = MediaItem(id = "a", mediaType = MediaType.ANIME, userStatus = UserStatus.CURRENT, title = "A", tags = listOf("Isekai", "Magic"), lastUpdated = 1L, dateAdded = 1L)
        val b = MediaItem(id = "b", mediaType = MediaType.ANIME, userStatus = UserStatus.CURRENT, title = "B", tags = listOf("Isekai", "Harem"), lastUpdated = 2L, dateAdded = 2L)
        repository.itemsFlow.value = listOf(a, b)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.setTagFilters(included = setOf("Isekai"), excluded = setOf("Harem"))
        advanceUntilIdle()
        assertEquals(listOf("a"), viewModel.uiState.value.items.map { it.id })
    }

    @Test
    fun `getItemsForType isolates custom types from NOVEL`() {
        val novel = MediaItem(id = "n1", type = "NOVEL", title = "Novel Item", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val custom = MediaItem(id = "c1", type = "CUSTOM_AUDIOBOOK", title = "Audiobook Item", userStatus = UserStatus.CURRENT, lastUpdated = 2L, dateAdded = 2L)
        val items = listOf(novel, custom)

        val novelFiltered = DexViewModel.getItemsForType(items, "NOVEL")
        val customFiltered = DexViewModel.getItemsForType(items, "CUSTOM_AUDIOBOOK")

        assertEquals(listOf("n1"), novelFiltered.map { it.id })
        assertEquals(listOf("c1"), customFiltered.map { it.id })
    }

    @Test
    fun `showTypeTabs and statusShortcutMode toggles update uiState`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showTypeTabs)
        assertEquals(StatusShortcutMode.SHEET_ONLY, viewModel.uiState.value.statusShortcutMode)

        viewModel.setShowTypeTabs(false)
        viewModel.setStatusShortcutMode(StatusShortcutMode.TOP_CHIP)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showTypeTabs)
        assertEquals(StatusShortcutMode.TOP_CHIP, viewModel.uiState.value.statusShortcutMode)
    }

    @Test
    fun `batchSelectionSummary resolves uniform and mixed statuses across all items`() = runTest(testDispatcher) {
        val novelCurrent = MediaItem(id = "n1", mediaType = MediaType.NOVEL, userStatus = UserStatus.CURRENT, title = "N1", lastUpdated = 1L, dateAdded = 1L)
        val novelCompleted = MediaItem(id = "n2", mediaType = MediaType.NOVEL, userStatus = UserStatus.COMPLETED, title = "N2", lastUpdated = 2L, dateAdded = 2L)
        val animeCompleted = MediaItem(id = "a1", mediaType = MediaType.ANIME, userStatus = UserStatus.COMPLETED, title = "A1", lastUpdated = 3L, dateAdded = 3L)
        repository.itemsFlow.value = listOf(novelCurrent, novelCompleted, animeCompleted)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        // Uniform across different tabs (Novel + Anime both COMPLETED)
        viewModel.toggleSelection("n2")
        viewModel.toggleSelection("a1")
        advanceUntilIdle()
        assertEquals(UserStatus.COMPLETED, viewModel.uiState.value.initialBatchStatus)
        assertFalse(viewModel.uiState.value.isMixedBatchSelection)

        // Mixed when adding hidden/off-filter CURRENT item
        viewModel.setSearchQuery("A1")
        viewModel.toggleSelection("n1")
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.initialBatchStatus)
        assertTrue(viewModel.uiState.value.isMixedBatchSelection)
    }

    @Test
    fun `updateStatusForSelected retains selection and sets statusMessage on failure`() = runTest(testDispatcher) {
        val item = MediaItem(id = "i1", mediaType = MediaType.GAME, userStatus = UserStatus.PLANNING, title = "Game", lastUpdated = 1L, dateAdded = 1L)
        repository.itemsFlow.value = listOf(item)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.toggleSelection("i1")
        advanceUntilIdle()
        repository.updateStatusError = IllegalStateException("DB write failed")

        viewModel.updateStatusForSelected(UserStatus.COMPLETED)
        advanceUntilIdle()

        assertEquals(setOf("i1"), viewModel.uiState.value.selectedIds)
        assertEquals("Couldn't update status. Please try again.", viewModel.uiState.value.statusMessage)

        viewModel.clearStatusMessage()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.statusMessage)
    }

    @Test
    fun `updateStatusForSelected clears only updated ids on success`() = runTest(testDispatcher) {
        val a = MediaItem(id = "a", mediaType = MediaType.MOVIE, userStatus = UserStatus.CURRENT, title = "A", lastUpdated = 1L, dateAdded = 1L)
        val b = MediaItem(id = "b", mediaType = MediaType.TV, userStatus = UserStatus.PLANNING, title = "B", lastUpdated = 2L, dateAdded = 2L)
        repository.itemsFlow.value = listOf(a, b)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.toggleSelection("a")
        viewModel.toggleSelection("b")
        advanceUntilIdle()

        viewModel.updateStatusForSelected(UserStatus.PAUSED)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.selectedIds.isEmpty())
        assertEquals(UserStatus.PAUSED, repository.itemsFlow.value.first { it.id == "a" }.userStatus)
        assertEquals(UserStatus.PAUSED, repository.itemsFlow.value.first { it.id == "b" }.userStatus)
        assertNull(viewModel.uiState.value.statusMessage)
    }

    @Test
    fun `setDisplayMode updates uiState for all 5 modes`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        LibraryDisplayMode.entries.forEach { mode ->
            viewModel.setDisplayMode(mode)
            advanceUntilIdle()
            assertEquals(mode, viewModel.uiState.value.displayMode)
        }
    }

    @Test
    fun `setGridColumns delegates value to ThemePreferences`() = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.setGridColumns(4)
        advanceUntilIdle()
        assertEquals(4, themePreferences.lastGridColumnsArg)
        assertEquals(4, viewModel.uiState.value.gridColumns)

        viewModel.setGridColumns(0)
        advanceUntilIdle()
        assertEquals(0, themePreferences.lastGridColumnsArg)
        assertEquals(0, viewModel.uiState.value.gridColumns)
    }

    @Test
    fun `rating sort keeps unrated items last in both directions`() = runTest(testDispatcher) {
        val unrated = MediaItem(id = "u", mediaType = MediaType.ANIME, userStatus = UserStatus.CURRENT, title = "Unrated", rating = null, lastUpdated = 1L, dateAdded = 1L)
        val low = MediaItem(id = "l", mediaType = MediaType.ANIME, userStatus = UserStatus.CURRENT, title = "Low", rating = 2.0, lastUpdated = 2L, dateAdded = 2L)
        val high = MediaItem(id = "h", mediaType = MediaType.ANIME, userStatus = UserStatus.CURRENT, title = "High", rating = 4.5, lastUpdated = 3L, dateAdded = 3L)
        repository.itemsFlow.value = listOf(unrated, high, low)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectSortField(SortField.RATING)
        viewModel.selectSortDirection(SortDirection.ASCENDING)
        advanceUntilIdle()
        assertEquals(listOf("l", "h", "u"), viewModel.uiState.value.items.map { it.id })

        viewModel.selectSortDirection(SortDirection.DESCENDING)
        advanceUntilIdle()
        assertEquals(listOf("h", "l", "u"), viewModel.uiState.value.items.map { it.id })
    }

    @Test
    fun `unread count sort keeps unknown totals last in both directions`() = runTest(testDispatcher) {
        val unknown = MediaItem(id = "x", mediaType = MediaType.MANGA, userStatus = UserStatus.CURRENT, title = "Unknown", currentProgress = 5, totalItems = null, lastUpdated = 1L, dateAdded = 1L)
        val few = MediaItem(id = "f", mediaType = MediaType.MANGA, userStatus = UserStatus.CURRENT, title = "Few", currentProgress = 8, totalItems = 10, lastUpdated = 2L, dateAdded = 2L)
        val many = MediaItem(id = "m", mediaType = MediaType.MANGA, userStatus = UserStatus.CURRENT, title = "Many", currentProgress = 2, totalItems = 12, lastUpdated = 3L, dateAdded = 3L)
        repository.itemsFlow.value = listOf(unknown, few, many)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectSortField(SortField.UNREAD_COUNT)
        viewModel.selectSortDirection(SortDirection.ASCENDING)
        advanceUntilIdle()
        assertEquals(listOf("f", "m", "x"), viewModel.uiState.value.items.map { it.id })

        viewModel.selectSortDirection(SortDirection.DESCENDING)
        advanceUntilIdle()
        assertEquals(listOf("m", "f", "x"), viewModel.uiState.value.items.map { it.id })
    }

    @Test
    fun `groupMode BY_STATUS ignores per-tab status filter so all status tabs stay populated`() = runTest(testDispatcher) {
        val current = MediaItem(id = "c", mediaType = MediaType.NOVEL, userStatus = UserStatus.CURRENT, title = "Current", lastUpdated = 1L, dateAdded = 1L)
        val completed = MediaItem(id = "d", mediaType = MediaType.NOVEL, userStatus = UserStatus.COMPLETED, title = "Completed", lastUpdated = 2L, dateAdded = 2L)
        repository.itemsFlow.value = listOf(current, completed)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectTypeId("NOVEL")
        viewModel.selectStatus(StatusFilter.CURRENT)
        advanceUntilIdle()
        assertEquals(listOf("c"), viewModel.uiState.value.items.map { it.id })

        viewModel.setGroupMode(LibraryGroupMode.BY_STATUS)
        advanceUntilIdle()
        assertEquals(setOf("c", "d"), viewModel.uiState.value.items.map { it.id }.toSet())
    }

    @Test
    fun `stays isLoading true until repository emits real data and handles empty emission cleanly`() = runTest(testDispatcher) {
        val deferredItems = MutableSharedFlow<List<MediaItem>>(replay = 0)
        val slowRepo = object : MediaRepository by repository {
            override fun observeFilteredByTypeId(typeId: String?, statusFilter: StatusFilter): Flow<List<MediaItem>> = deferredItems
        }
        val slowVm = DexViewModel(slowRepo, themePreferences, defaultDispatcher = testDispatcher)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { slowVm.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(slowVm.uiState.value.isLoading)
        assertNull(slowVm.uiState.value.errorMessage)
        assertTrue(slowVm.uiState.value.items.isEmpty())

        deferredItems.emit(emptyList())
        advanceUntilIdle()
        assertFalse(slowVm.uiState.value.isLoading)
        assertNull(slowVm.uiState.value.errorMessage)
        assertEquals(0, slowVm.uiState.value.totalCount)
        assertTrue(slowVm.uiState.value.topLevelTypes.isEmpty())
    }

    @Test
    fun `db error transitions to error state and retry recovers cleanly`() = runTest(testDispatcher) {
        var attempt = 0
        val sample = MediaItem(id = "ok1", type = "ANIME", title = "Recovered", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L)
        val flakyRepo = object : MediaRepository by repository {
            override fun observeFilteredByTypeId(typeId: String?, statusFilter: StatusFilter): Flow<List<MediaItem>> = flow {
                attempt++
                if (attempt == 1) {
                    throw IllegalStateException("CursorWindow overflow")
                }
                emit(listOf(sample))
            }
        }
        val vm = DexViewModel(flakyRepo, themePreferences, defaultDispatcher = testDispatcher)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("CursorWindow overflow", vm.uiState.value.errorMessage)

        vm.retry()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.errorMessage)
        assertEquals(1, vm.uiState.value.totalCount)
        assertEquals(listOf("ok1"), vm.uiState.value.items.map { it.id })
    }

    @Test
    fun `derived genres tags and status counts respect custom types and display groupMode dynamically`() = runTest(testDispatcher) {
        val novel = MediaItem(
            id = "n1", type = "NOVEL", title = "N1", userStatus = UserStatus.CURRENT,
            genres = listOf("Fantasy"), tags = listOf("Magic"), lastUpdated = 1L, dateAdded = 1L,
        )
        val custom = MediaItem(
            id = "p1", type = "PODCAST", title = "P1", userStatus = UserStatus.COMPLETED,
            genres = listOf("Tech"), tags = listOf("News"), lastUpdated = 2L, dateAdded = 2L,
        )
        val types = listOf(
            TypeConfig(id = "NOVEL", name = "Novel", isBuiltIn = true),
            TypeConfig(id = "PODCAST", name = "Podcast", isBuiltIn = false),
        )
        val customRepo = object : MediaRepository by repository {
            override fun observeTopLevelTypes(): Flow<List<TypeConfig>> = flowOf(types)
        }
        repository.itemsFlow.value = listOf(novel, custom)
        val vm = DexViewModel(customRepo, themePreferences, defaultDispatcher = testDispatcher)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceUntilIdle()

        // BY_DEFAULT scopes to custom tab (no Novel leak!)
        vm.selectTypeId("PODCAST")
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.totalCount)
        assertEquals(listOf("Tech"), vm.uiState.value.availableGenres)
        assertEquals(listOf("News"), vm.uiState.value.availableTags)
        assertEquals(1, vm.uiState.value.perStatusCounts[StatusFilter.ALL])
        assertEquals(1, vm.uiState.value.perStatusCounts[StatusFilter.COMPLETED])
        assertEquals(0, vm.uiState.value.perStatusCounts[StatusFilter.CURRENT])

        // Switching groupMode in display settings dynamically widens metadata & counts to whole library
        vm.setGroupMode(LibraryGroupMode.UNGROUPED)
        advanceUntilIdle()
        assertEquals(listOf("Fantasy", "Tech"), vm.uiState.value.availableGenres)
        assertEquals(listOf("Magic", "News"), vm.uiState.value.availableTags)
        assertEquals(2, vm.uiState.value.perStatusCounts[StatusFilter.ALL])
        assertEquals(1, vm.uiState.value.perStatusCounts[StatusFilter.CURRENT])
        assertEquals(1, vm.uiState.value.perStatusCounts[StatusFilter.COMPLETED])
    }

    @Test
    fun `uiState never emits torn non-empty topLevelTypes with empty items across initial load or retry`() = runTest(testDispatcher) {
        val sample = listOf(
            MediaItem(id = "n1", type = "NOVEL", title = "Novel 1", userStatus = UserStatus.CURRENT, lastUpdated = 1L, dateAdded = 1L),
            MediaItem(id = "m1", type = "MANGA", title = "Manga 1", userStatus = UserStatus.COMPLETED, lastUpdated = 2L, dateAdded = 2L),
        )
        var attempt = 0
        val deferred = MutableSharedFlow<List<MediaItem>>(replay = 0)
        val repo = object : MediaRepository by repository {
            override fun observeFilteredByTypeId(typeId: String?, statusFilter: StatusFilter): Flow<List<MediaItem>> = flow {
                attempt++
                if (attempt == 1) {
                    deferred.collect { emit(it) }
                } else {
                    emit(sample)
                }
            }
        }
        val workerDispatcher = StandardTestDispatcher(testScheduler)
        val vm = DexViewModel(repo, themePreferences, defaultDispatcher = workerDispatcher)
        val emissions = mutableListOf<DexUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect { emissions.add(it) }
        }

        // First step: loading state emitted while DB has not responded
        testScheduler.runCurrent()
        assertTrue(vm.uiState.value.isLoading)

        // Emit real items and step scheduler incrementally to catch any intermediate torn combine emission
        deferred.emit(sample)
        repeat(20) { testScheduler.runCurrent() }
        advanceUntilIdle()

        // Retry with groupMode switch under incremental stepping
        vm.setGroupMode(LibraryGroupMode.BY_STATUS)
        vm.retry()
        repeat(20) { testScheduler.runCurrent() }
        advanceUntilIdle()

        val torn = emissions.filter { state ->
            !state.isLoading &&
                state.errorMessage == null &&
                state.topLevelTypes.isNotEmpty() &&
                state.items.isEmpty()
        }
        assertTrue("Unexpected torn emissions: $torn", torn.isEmpty())
        assertEquals(2, vm.uiState.value.items.size)
        assertEquals(LibraryGroupMode.BY_STATUS, vm.uiState.value.groupMode)
    }

    @Test
    fun `switching groupMode never tears ahead of sortedItems when status filter is active`() = runTest(testDispatcher) {
        val current = MediaItem(id = "c", mediaType = MediaType.NOVEL, userStatus = UserStatus.CURRENT, title = "Current", lastUpdated = 1L, dateAdded = 1L)
        val completed = MediaItem(id = "d", mediaType = MediaType.NOVEL, userStatus = UserStatus.COMPLETED, title = "Completed", lastUpdated = 2L, dateAdded = 2L)
        repository.itemsFlow.value = listOf(current, completed)

        val workerDispatcher = StandardTestDispatcher(testScheduler)
        val vm = DexViewModel(repository, themePreferences, defaultDispatcher = workerDispatcher)
        val emissions = mutableListOf<DexUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect { emissions.add(it) }
        }
        advanceUntilIdle()

        vm.selectTypeId("NOVEL")
        vm.selectStatus(StatusFilter.CURRENT)
        advanceUntilIdle()
        emissions.clear()

        vm.setGroupMode(LibraryGroupMode.BY_STATUS)
        repeat(20) { testScheduler.runCurrent() }
        advanceUntilIdle()

        // Whenever BY_STATUS is visible on uiState, completed item must already be present
        val tornGroupEmissions = emissions.filter { state ->
            !state.isLoading &&
                state.groupMode == LibraryGroupMode.BY_STATUS &&
                state.items.none { it.id == "d" }
        }
        assertTrue("Unexpected torn groupMode emissions: $tornGroupEmissions", tornGroupEmissions.isEmpty())
    }

    @Test
    fun `3000-item library never emits torn empty state on load, retry, clearFilters, or clear search`() = runTest(testDispatcher) {
        val types = listOf("NOVEL", "MANGA", "ANIME", "MOVIE", "TV", "GAME")
        val largeLibrary = types.flatMap { type ->
            List(500) { idx ->
                MediaItem(
                    id = "${type}_$idx",
                    type = type,
                    title = "$type Item $idx",
                    userStatus = if (idx % 2 == 0) UserStatus.CURRENT else UserStatus.COMPLETED,
                    genres = listOf("Genre${idx % 5}"),
                    tags = listOf("Tag${idx % 3}"),
                    lastUpdated = idx.toLong(),
                    dateAdded = idx.toLong(),
                )
            }
        }
        repository.itemsFlow.value = largeLibrary

        val workerDispatcher = StandardTestDispatcher(testScheduler)
        val vm = DexViewModel(repository, themePreferences, defaultDispatcher = workerDispatcher)
        val emissions = mutableListOf<DexUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect { emissions.add(it) }
        }

        // 1. Initial load
        repeat(20) { testScheduler.runCurrent() }
        advanceUntilIdle()
        assertEquals(3000, vm.uiState.value.items.size)
        assertTrue(
            "Initial load tore empty: ${emissions.filter { !it.isLoading && it.items.isEmpty() }}",
            emissions.none { !it.isLoading && it.errorMessage == null && it.items.isEmpty() },
        )

        // 2. Retry
        emissions.clear()
        vm.retry()
        repeat(20) { testScheduler.runCurrent() }
        advanceUntilIdle()
        assertTrue(
            "Retry tore empty: ${emissions.filter { !it.isLoading && it.items.isEmpty() }}",
            emissions.none { !it.isLoading && it.errorMessage == null && it.items.isEmpty() },
        )

        // 3. Clear 0-match filter
        vm.setGenreFilters(included = setOf("nonexistent_genre"), excluded = emptySet())
        advanceUntilIdle()
        assertTrue(vm.uiState.value.items.isEmpty())
        assertTrue(vm.uiState.value.selectedGenres.isNotEmpty())
        emissions.clear()

        vm.clearFilters()
        repeat(20) { testScheduler.runCurrent() }
        advanceUntilIdle()
        val tornFilterClear = emissions.filter { state ->
            !state.isLoading && state.selectedGenres.isEmpty() && state.items.isEmpty()
        }
        assertTrue("clearFilters tore empty: $tornFilterClear", tornFilterClear.isEmpty())
        assertEquals(3000, vm.uiState.value.items.size)

        // 4. Clear 0-match search
        vm.setSearchQuery("zzzz_no_match_query")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.items.isEmpty())
        assertEquals("zzzz_no_match_query", vm.uiState.value.appliedSearchQuery)
        emissions.clear()

        vm.setSearchQuery(null)
        repeat(20) { testScheduler.runCurrent() }
        advanceUntilIdle()
        val tornSearchClear = emissions.filter { state ->
            !state.isLoading && state.appliedSearchQuery.isNullOrEmpty() && state.items.isEmpty()
        }
        assertTrue("setSearchQuery(null) tore empty: $tornSearchClear", tornSearchClear.isEmpty())
        assertEquals(3000, vm.uiState.value.items.size)
    }
}

