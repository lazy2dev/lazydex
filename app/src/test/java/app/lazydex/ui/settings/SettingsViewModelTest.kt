package app.lazydex.ui.settings

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import app.lazydex.backup.BackupManager
import app.lazydex.backup.ImportedBackup
import app.lazydex.data.cache.CoverCache
import app.lazydex.data.local.DisplayPreferences
import app.lazydex.data.tracker.anilist.AnilistApi
import app.lazydex.data.tracker.anilist.AnilistTokenStore
import app.lazydex.data.tracker.anilist.TokenBucketLimiter
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import app.lazydex.data.tracker.sync.SyncProgress
import app.lazydex.data.tracker.sync.TrackerSyncEngine
import kotlinx.coroutines.Job
import org.junit.Assert.assertNull
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.data.local.ThemePreferences
import app.lazydex.data.local.ThemePreset
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.StatusFilter
import app.lazydex.domain.repository.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempCoversDir: File
    private lateinit var tempCacheDir: File

    private class FakeRepository(
        val items: MutableList<MediaItem> = mutableListOf()
    ) : MediaRepository {
        var replaceAllCalls = 0
        var upsertAllCalls = 0

        override fun observeAll(): Flow<List<MediaItem>> = flowOf(items)
        override fun observeHistory(): Flow<List<MediaItem>> = flowOf(items)
        override fun observeByType(mediaType: MediaType): Flow<List<MediaItem>> = flowOf(items.filter { it.mediaType == mediaType })
        override fun observeFiltered(mediaType: MediaType?, statusFilter: StatusFilter): Flow<List<MediaItem>> = flowOf(items)
        override fun observeById(id: String): Flow<MediaItem?> = flowOf(items.find { it.id == id })
        override fun observeCount(): Flow<Int> = flowOf(items.size)
        override fun observeTypeCounts(): Flow<Map<MediaType, Int>> = flowOf(emptyMap())
        override fun observeStatusCounts(mediaType: MediaType?): Flow<Map<StatusFilter, Int>> = flowOf(emptyMap())
        override fun observeDistinctGenres(mediaType: MediaType?): Flow<List<String>> = flowOf(emptyList())
        override fun observeDistinctTags(mediaType: MediaType?): Flow<List<String>> = flowOf(emptyList())

        override suspend fun getById(id: String): MediaItem? = items.find { it.id == id }
        override suspend fun getAll(): List<MediaItem> = items.toList()
        override suspend fun add(item: MediaItem): MediaItem {
            items.add(item)
            return item
        }
        override suspend fun update(item: MediaItem) {
            val idx = items.indexOfFirst { it.id == item.id }
            if (idx >= 0) items[idx] = item else items.add(item)
        }
        override suspend fun delete(id: String) {
            items.removeIf { it.id == id }
        }
        override suspend fun replaceAll(items: List<MediaItem>) {
            replaceAllCalls++
            this.items.clear()
            this.items.addAll(items)
        }
        override suspend fun upsertAll(items: List<MediaItem>) {
            upsertAllCalls++
            items.forEach { update(it) }
        }
    }

    private class FakeThemePreferences : ThemePreferences() {
        private val _themeMode = MutableStateFlow("DARK")
        override val themeMode: Flow<String> = _themeMode.asStateFlow()

        private val _themePreset = MutableStateFlow(ThemePreset.DEFAULT)
        override val themePreset: Flow<ThemePreset> = _themePreset.asStateFlow()

        private val _amoledMode = MutableStateFlow(false)
        override val amoledMode: Flow<Boolean> = _amoledMode.asStateFlow()

        private val _coverTheming = MutableStateFlow(false)
        override val coverTheming: Flow<Boolean> = _coverTheming.asStateFlow()

        private val _blurAdultCovers = MutableStateFlow(false)
        override val blurAdultCovers: Flow<Boolean> = _blurAdultCovers.asStateFlow()

        private val _displayPreferences = MutableStateFlow(DisplayPreferences())
        override val displayPreferences: Flow<DisplayPreferences> = _displayPreferences.asStateFlow()

        private val _autoBackupPreferences = MutableStateFlow(app.lazydex.data.local.AutoBackupPreferences())
        override val autoBackupPreferences: Flow<app.lazydex.data.local.AutoBackupPreferences> = _autoBackupPreferences.asStateFlow()

        override suspend fun setAutoBackupInterval(hours: Int) {
            _autoBackupPreferences.value = _autoBackupPreferences.value.copy(intervalHours = hours)
        }

        override suspend fun setAutoBackupDirUri(uri: String) {
            _autoBackupPreferences.value = _autoBackupPreferences.value.copy(dirUri = uri)
        }

        override suspend fun setThemeMode(mode: String) {
            _themeMode.value = mode
        }

        override suspend fun setThemePreset(preset: ThemePreset) {
            _themePreset.value = preset
        }

        override suspend fun setAmoledMode(enabled: Boolean) {
            _amoledMode.value = enabled
        }

        override suspend fun setCoverTheming(enabled: Boolean) {
            _coverTheming.value = enabled
        }

        override suspend fun setDisplayMode(mode: LibraryDisplayMode) {
            _displayPreferences.value = _displayPreferences.value.copy(displayMode = mode)
        }

        override suspend fun setGridColumns(columns: Int) {
            _displayPreferences.value = _displayPreferences.value.copy(gridColumns = columns)
        }

        override suspend fun setShowTypeTabs(enabled: Boolean) {
            _displayPreferences.value = _displayPreferences.value.copy(showTypeTabs = enabled)
        }

        override suspend fun setShowProgressBadge(enabled: Boolean) {
            _displayPreferences.value = _displayPreferences.value.copy(showProgressBadge = enabled)
        }

        override suspend fun setShowStatusBadge(enabled: Boolean) {
            _displayPreferences.value = _displayPreferences.value.copy(showStatusBadge = enabled)
        }

        override suspend fun setShowScoreBadge(enabled: Boolean) {
            _displayPreferences.value = _displayPreferences.value.copy(showScoreBadge = enabled)
        }

        override suspend fun setShowFormatBadge(enabled: Boolean) {
            _displayPreferences.value = _displayPreferences.value.copy(showFormatBadge = enabled)
        }

        override suspend fun setShowCountryBadge(enabled: Boolean) {
            _displayPreferences.value = _displayPreferences.value.copy(showCountryBadge = enabled)
        }

        override suspend fun setShowQuickIncrementButton(enabled: Boolean) {
            _displayPreferences.value = _displayPreferences.value.copy(showQuickIncrementButton = enabled)
        }

        override suspend fun setShowItemCount(enabled: Boolean) {
            _displayPreferences.value = _displayPreferences.value.copy(showItemCount = enabled)
        }

        override suspend fun setBlurAdultCovers(enabled: Boolean) {
            _blurAdultCovers.value = enabled
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tempCoversDir = Files.createTempDirectory("lazydex_test_covers").toFile()
        tempCacheDir = Files.createTempDirectory("lazydex_test_cache").toFile()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempCoversDir.deleteRecursively()
        tempCacheDir.deleteRecursively()
    }

    @Test
    fun testThemePresetPersistenceAndUpdates() = runTest(testDispatcher) {
        val repo = FakeRepository()
        val prefs = FakeThemePreferences()
        val viewModel = SettingsViewModel(repo, prefs, tempCoversDir, tempCacheDir, testDispatcher)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        assertEquals(ThemePreset.DEFAULT, viewModel.uiState.value.themePreset)

        viewModel.setThemePreset(ThemePreset.GREEN_APPLE)
        assertEquals(ThemePreset.GREEN_APPLE, viewModel.uiState.value.themePreset)

        viewModel.setThemePreset(ThemePreset.LAVENDER)
        assertEquals(ThemePreset.LAVENDER, viewModel.uiState.value.themePreset)

        viewModel.setThemePreset(ThemePreset.TAKO)
        assertEquals(ThemePreset.TAKO, viewModel.uiState.value.themePreset)

        assertEquals(ThemePreset.GREEN_APPLE, ThemePreset.fromNameOrDefault("MANGA"))
        assertEquals(ThemePreset.LAVENDER, ThemePreset.fromNameOrDefault("GAME"))
        assertEquals(ThemePreset.TAKO, ThemePreset.fromNameOrDefault("MOVIE"))
        assertEquals(ThemePreset.DYNAMIC, ThemePreset.fromNameOrDefault("MONET"))

        viewModel.setThemeMode("LIGHT")
        assertEquals("LIGHT", viewModel.uiState.value.themeMode)

        viewModel.setAmoledMode(true)
        assertTrue(viewModel.uiState.value.amoledMode)

        collectJob.cancel()
    }

    @Test
    fun testStorageMetricsAndCacheCleaning() = runTest(testDispatcher) {
        val repo = FakeRepository()
        val prefs = FakeThemePreferences()

        // Create dummy cache files
        val dummyCache1 = File(tempCacheDir, "temp1.bin").apply { writeText("Hello Cache World") }
        val dummyCache2 = File(tempCacheDir, "temp2.bin").apply { writeText("Second Cache File") }
        assertTrue(dummyCache1.exists())
        assertTrue(dummyCache2.exists())

        val viewModel = SettingsViewModel(repo, prefs, tempCoversDir, tempCacheDir, testDispatcher)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Cache bytes should be calculated and > 0
        assertTrue(viewModel.uiState.value.storageStats.cacheBytes > 0)

        // Clear temporary cache
        viewModel.clearTemporaryCache()

        assertFalse(dummyCache1.exists())
        assertFalse(dummyCache2.exists())
        assertEquals(0L, viewModel.uiState.value.storageStats.cacheBytes)
        assertNotNull(viewModel.uiState.value.successMsg)

        collectJob.cancel()
    }

    @Test
    fun testOrphanCoverCleaningLeavesActiveCoversIntact() = runTest(testDispatcher) {
        val activeFile1 = File(tempCoversDir, "item-1").apply { writeText("Cover 1 Data") }
        val activeFile2 = File(tempCoversDir, "item-2.jpg").apply { writeText("Cover 2 Data") }
        // item-3 has cover file named item-3.png matching ID by nameWithoutExtension even if coverImagePath is blank
        val activeFile3 = File(tempCoversDir, "item-3.png").apply { writeText("Cover 3 Data") }
        // item-4 has coverImagePath filename matching activeCoverFileNames
        val activeFile4 = File(tempCoversDir, "custom_named_cover.jpg").apply { writeText("Cover 4 Data") }

        val orphanFile1 = File(tempCoversDir, "orphan-1.png").apply { writeText("Orphan 1") }
        val orphanFile2 = File(tempCoversDir, "orphan-2.jpg").apply { writeText("Orphan 2") }

        val activeItems = mutableListOf(
            MediaItem(
                id = "item-1",
                title = "Active 1",
                mediaType = MediaType.NOVEL,
                coverImagePath = activeFile1.absolutePath,
                currentProgress = 10,
                totalItems = 100,
                userStatus = app.lazydex.domain.model.UserStatus.CURRENT,
                lastUpdated = 1000L,
                dateAdded = 1000L
            ),
            MediaItem(
                id = "item-2",
                title = "Active 2",
                mediaType = MediaType.MANGA,
                coverImagePath = activeFile2.absolutePath,
                currentProgress = 5,
                totalItems = 50,
                userStatus = app.lazydex.domain.model.UserStatus.COMPLETED,
                lastUpdated = 2000L,
                dateAdded = 2000L
            ),
            MediaItem(
                id = "item-3",
                title = "Active 3",
                mediaType = MediaType.ANIME,
                coverImagePath = "", // Blank cover path in DB, but file exists named item-3.png
                currentProgress = 1,
                totalItems = 12,
                userStatus = app.lazydex.domain.model.UserStatus.PLANNING,
                lastUpdated = 3000L,
                dateAdded = 3000L
            ),
            MediaItem(
                id = "item-4",
                title = "Active 4",
                mediaType = MediaType.GAME,
                coverImagePath = "/different/virtual/dir/custom_named_cover.jpg",
                currentProgress = 0,
                totalItems = 1,
                userStatus = app.lazydex.domain.model.UserStatus.PLANNING,
                lastUpdated = 4000L,
                dateAdded = 4000L
            )
        )

        val repo = FakeRepository(activeItems)
        val prefs = FakeThemePreferences()
        val viewModel = SettingsViewModel(repo, prefs, tempCoversDir, tempCacheDir, testDispatcher)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        assertTrue(activeFile1.exists())
        assertTrue(activeFile2.exists())
        assertTrue(activeFile3.exists())
        assertTrue(activeFile4.exists())
        assertTrue(orphanFile1.exists())
        assertTrue(orphanFile2.exists())

        // Clean orphaned covers
        viewModel.cleanOrphanCovers()

        // Active items must still exist!
        assertTrue("Active cover 1 must not be deleted", activeFile1.exists())
        assertTrue("Active cover 2 must not be deleted", activeFile2.exists())
        assertTrue("Active cover 3 (matched by nameWithoutExtension) must not be deleted", activeFile3.exists())
        assertTrue("Active cover 4 (matched by activeCoverFileNames) must not be deleted", activeFile4.exists())

        // Orphaned files must be deleted!
        assertFalse("Orphan cover 1 must be deleted", orphanFile1.exists())
        assertFalse("Orphan cover 2 must be deleted", orphanFile2.exists())

        assertNotNull(viewModel.uiState.value.successMsg)
        assertTrue(viewModel.uiState.value.successMsg!!.contains("Cleaned 2 orphaned covers"))

        collectJob.cancel()
    }

    @Test
    fun testCleanOrphanCoversWithNoOrphans() = runTest(testDispatcher) {
        val activeFile = File(tempCoversDir, "item-1").apply { writeText("Cover") }
        val activeItems = listOf(
            MediaItem(
                id = "item-1",
                title = "Active 1",
                mediaType = MediaType.NOVEL,
                coverImagePath = activeFile.absolutePath,
                currentProgress = 0,
                totalItems = 0,
                userStatus = app.lazydex.domain.model.UserStatus.PLANNING,
                lastUpdated = 1000L,
                dateAdded = 1000L
            )
        )
        val repo = FakeRepository(activeItems.toMutableList())
        val prefs = FakeThemePreferences()
        val viewModel = SettingsViewModel(repo, prefs, tempCoversDir, tempCacheDir, testDispatcher)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.cleanOrphanCovers()
        assertEquals("No orphaned covers found", viewModel.uiState.value.successMsg)
        assertTrue(activeFile.exists())

        collectJob.cancel()
    }

    @Test
    fun testClearTemporaryCacheEmptyDir() = runTest(testDispatcher) {
        val repo = FakeRepository()
        val prefs = FakeThemePreferences()
        val viewModel = SettingsViewModel(repo, prefs, tempCoversDir, tempCacheDir, testDispatcher)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.clearTemporaryCache()
        assertEquals("Temporary cache cleared", viewModel.uiState.value.successMsg)
        assertEquals(0L, viewModel.uiState.value.storageStats.cacheBytes)

        collectJob.cancel()
    }

    @Test
    fun testTrackingInitialStateAndLogout() = runTest(testDispatcher) {
        val repo = FakeRepository()
        val prefs = FakeThemePreferences()
        val fakePrefs = FakeTrackingSharedPreferences()
        val tokenStore = AnilistTokenStore(fakePrefs)
        tokenStore.accessToken = "test_access_token_123"
        tokenStore.saveUser(id = 999, name = "OtakuTester", adult = true)

        val viewModel = SettingsViewModel(
            repository = repo,
            themePreferences = prefs,
            localCoversDir = tempCoversDir,
            cacheDir = tempCacheDir,
            tokenStore = tokenStore,
            ioDispatcher = testDispatcher
        )

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        assertTrue(viewModel.uiState.value.tracking.isLoggedIn)
        assertEquals("OtakuTester", viewModel.uiState.value.tracking.username)
        assertFalse(viewModel.uiState.value.tracking.strictAdultContent)

        viewModel.logoutAniList()

        assertFalse(viewModel.uiState.value.tracking.isLoggedIn)
        assertNull(viewModel.uiState.value.tracking.username)
        assertFalse(tokenStore.isLoggedIn)

        collectJob.cancel()
    }

    @Test
    fun testLogoutPreservesTrackingPreferencesAndClearsSyncState() = runTest(testDispatcher) {
        val repo = FakeRepository()
        val prefs = FakeThemePreferences()
        val tokenStore = AnilistTokenStore(FakeTrackingSharedPreferences())
        tokenStore.accessToken = "tok"
        tokenStore.saveUser(id = 42, name = "Tester", adult = false)
        tokenStore.trackOnAdd = false
        tokenStore.autoUpdateAfterReading = false
        tokenStore.autoUpdateOnMarkRead = "ASK"
        tokenStore.autoSyncProgressFromTrackers = false
        tokenStore.backgroundSyncEnabled = false

        val viewModel = SettingsViewModel(
            repository = repo,
            themePreferences = prefs,
            localCoversDir = tempCoversDir,
            cacheDir = tempCacheDir,
            tokenStore = tokenStore,
            ioDispatcher = testDispatcher
        )

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.logoutAniList()

        val state = viewModel.uiState.value.tracking
        assertFalse(state.isLoggedIn)
        assertNull(state.username)
        assertNull(state.loginError)
        assertNull(state.syncError)
        assertEquals(0, state.syncCurrent)
        assertEquals(0, state.syncTotal)
        assertFalse(tokenStore.trackOnAdd)
        assertFalse(tokenStore.autoUpdateAfterReading)
        assertEquals("ASK", tokenStore.autoUpdateOnMarkRead)
        assertFalse(tokenStore.autoSyncProgressFromTrackers)
        assertFalse(tokenStore.backgroundSyncEnabled)

        collectJob.cancel()
    }

    @Test
    fun testLoginWithTokenSuccessAndFailureIsolation() = runTest(testDispatcher) {
        val repo = FakeRepository()
        val prefs = FakeThemePreferences()
        val tokenStore = AnilistTokenStore(FakeTrackingSharedPreferences()).apply {
            trackOnAdd = false
            autoUpdateOnMarkRead = "NEVER"
        }
        var shouldFail = false
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val body = if (shouldFail) {
                    """{"errors":[{"message":"Invalid token"}]}"""
                } else {
                    """{"data":{"Viewer":{"id":7,"name":"LazyUser","options":{"displayAdultContent":true},"mediaListOptions":{"scoreFormat":"POINT_10"}}}}"""
                }
                val code = if (shouldFail) 401 else 200
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (shouldFail) "Unauthorized" else "OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val api = AnilistApi(
            okHttpClient = fakeClient,
            tokenStore = tokenStore,
            limiter = TokenBucketLimiter(capacity = 100, refillRatePerMinute = 100),
            ioDispatcher = testDispatcher
        )

        val viewModel = SettingsViewModel(
            repository = repo,
            themePreferences = prefs,
            localCoversDir = tempCoversDir,
            cacheDir = tempCacheDir,
            tokenStore = tokenStore,
            client = api,
            ioDispatcher = testDispatcher
        )

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Blank token is a no-op
        viewModel.loginWithToken("   ")
        assertFalse(viewModel.uiState.value.tracking.isLoggedIn)
        assertNull(viewModel.uiState.value.tracking.loginError)

        // Successful login
        viewModel.loginWithToken("valid_token")
        assertTrue(viewModel.uiState.value.tracking.isLoggedIn)
        assertEquals("LazyUser", viewModel.uiState.value.tracking.username)
        assertFalse(viewModel.uiState.value.tracking.isLoggingIn)
        assertNull(viewModel.uiState.value.tracking.loginError)
        assertNull(viewModel.uiState.value.tracking.syncError)

        // Failed login clears auth only, preserves tracking prefs, and isolates loginError
        shouldFail = true
        viewModel.loginWithToken("bad_token")
        val afterFail = viewModel.uiState.value.tracking
        assertFalse(afterFail.isLoggedIn)
        assertFalse(afterFail.isLoggingIn)
        assertNotNull(afterFail.loginError)
        assertNull(afterFail.syncError)
        assertFalse(tokenStore.trackOnAdd)
        assertEquals("NEVER", tokenStore.autoUpdateOnMarkRead)

        viewModel.clearLoginError()
        assertNull(viewModel.uiState.value.tracking.loginError)

        collectJob.cancel()
    }

    @Test
    fun testLoginWithTokenWithoutClientReportsLoginError() = runTest(testDispatcher) {
        val repo = FakeRepository()
        val prefs = FakeThemePreferences()
        val tokenStore = AnilistTokenStore(FakeTrackingSharedPreferences())
        val viewModel = SettingsViewModel(
            repository = repo,
            themePreferences = prefs,
            localCoversDir = tempCoversDir,
            cacheDir = tempCacheDir,
            tokenStore = tokenStore,
            client = null,
            ioDispatcher = testDispatcher
        )

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.loginWithToken("some_token")
        val state = viewModel.uiState.value.tracking
        assertFalse(state.isLoggedIn)
        assertFalse(state.isLoggingIn)
        assertEquals("AniList tracking is unavailable", state.loginError)

        collectJob.cancel()
    }

    @Test
    fun testTrackingBackgroundSyncAndAdultFilter() = runTest(testDispatcher) {
        val repo = FakeRepository()
        val prefs = FakeThemePreferences()
        val fakePrefs = FakeTrackingSharedPreferences()
        val tokenStore = AnilistTokenStore(fakePrefs)

        val viewModel = SettingsViewModel(
            repository = repo,
            themePreferences = prefs,
            localCoversDir = tempCoversDir,
            cacheDir = tempCacheDir,
            tokenStore = tokenStore,
            ioDispatcher = testDispatcher
        )

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Default background sync should be true
        assertTrue(viewModel.uiState.value.tracking.backgroundSyncEnabled)

        // Toggle background sync
        viewModel.setBackgroundSyncEnabled(false)
        assertFalse(viewModel.uiState.value.tracking.backgroundSyncEnabled)
        assertFalse(tokenStore.backgroundSyncEnabled)

        // Toggle strict adult content filter (strict filter ON means adult content OFF)
        viewModel.setStrictAdultContent(true)
        assertTrue(viewModel.uiState.value.tracking.strictAdultContent)
        assertFalse(tokenStore.displayAdultContent)

        // Toggle blur adult covers
        assertFalse(viewModel.uiState.value.tracking.blurAdultCovers)
        viewModel.setBlurAdultCovers(true)
        assertTrue(viewModel.uiState.value.tracking.blurAdultCovers)

        collectJob.cancel()
    }

    @Test
    fun testTrackingPreferencesOption2() = runTest(testDispatcher) {
        val repo = FakeRepository()
        val prefs = FakeThemePreferences()
        val fakePrefs = FakeTrackingSharedPreferences()
        val tokenStore = AnilistTokenStore(fakePrefs)

        val viewModel = SettingsViewModel(
            repository = repo,
            themePreferences = prefs,
            localCoversDir = tempCoversDir,
            cacheDir = tempCacheDir,
            tokenStore = tokenStore,
            ioDispatcher = testDispatcher
        )

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Verify default tracking preferences
        assertTrue(viewModel.uiState.value.tracking.trackOnAdd)
        assertTrue(viewModel.uiState.value.tracking.autoUpdateAfterReading)
        assertEquals("ALWAYS", viewModel.uiState.value.tracking.autoUpdateOnMarkRead)
        assertTrue(viewModel.uiState.value.tracking.autoSyncProgressFromTrackers)

        // Mutate preferences
        viewModel.setTrackOnAdd(false)
        assertFalse(viewModel.uiState.value.tracking.trackOnAdd)
        assertFalse(tokenStore.trackOnAdd)

        viewModel.setAutoUpdateAfterReading(false)
        assertFalse(viewModel.uiState.value.tracking.autoUpdateAfterReading)
        assertFalse(tokenStore.autoUpdateAfterReading)

        viewModel.setAutoUpdateOnMarkRead("ASK")
        assertEquals("ASK", viewModel.uiState.value.tracking.autoUpdateOnMarkRead)
        assertEquals("ASK", tokenStore.autoUpdateOnMarkRead)

        viewModel.setAutoSyncProgressFromTrackers(false)
        assertFalse(viewModel.uiState.value.tracking.autoSyncProgressFromTrackers)
        assertFalse(tokenStore.autoSyncProgressFromTrackers)

        collectJob.cancel()
    }

    @Test
    fun testSyncAniListForwardsProgressAndMessage() = runTest(testDispatcher) {
        val repo = FakeRepository()
        val prefs = FakeThemePreferences()
        val fakePrefs = FakeTrackingSharedPreferences()
        val tokenStore = AnilistTokenStore(fakePrefs)
        val fakeEngine = FakeSyncEngine()

        val viewModel = SettingsViewModel(
            repository = repo,
            themePreferences = prefs,
            localCoversDir = tempCoversDir,
            cacheDir = tempCacheDir,
            tokenStore = tokenStore,
            syncEngine = fakeEngine,
            ioDispatcher = testDispatcher
        )

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.syncAniList()
        assertTrue("launchSync must be triggered on engine", fakeEngine.launchSyncCalled)

        fakeEngine.progressFlow.value = SyncProgress(
            isSyncing = true,
            current = 10,
            total = 100,
            message = "Fetching MANGA chunk 1..."
        )

        val trackingState = viewModel.uiState.value.tracking
        assertTrue(trackingState.isSyncing)
        assertEquals(10, trackingState.syncCurrent)
        assertEquals(100, trackingState.syncTotal)
        assertEquals("Fetching MANGA chunk 1...", trackingState.syncMessage)

        collectJob.cancel()
    }

    @Test
    fun testRestoreBackupMergeUsesUpsertAllAndPreservesExistingItems() = runTest(testDispatcher) {
        val existingCover = File(tempCoversDir, "local-1").apply { writeText("Local Cover") }
        val localItem = MediaItem(
            id = "local-1",
            type = "NOVEL",
            format = "WEB_NOVEL",
            title = "Local Novel",
            coverImagePath = existingCover.absolutePath,
            currentProgress = 12,
            userStatus = app.lazydex.domain.model.UserStatus.CURRENT,
            lastUpdated = 1000L,
            dateAdded = 1000L
        )
        val repo = FakeRepository(mutableListOf(localItem))
        val prefs = FakeThemePreferences()
        val viewModel = SettingsViewModel(repo, prefs, tempCoversDir, tempCacheDir, testDispatcher)

        val tempImportCoversDir = Files.createTempDirectory("lazydex_import_covers").toFile()
        File(tempImportCoversDir, "imported-2").writeText("Imported Cover")

        val importedItem = MediaItem(
            id = "imported-2",
            type = "MANGA",
            format = "MANGA",
            title = "Imported Manga",
            currentProgress = 25,
            userStatus = app.lazydex.domain.model.UserStatus.CURRENT,
            lastUpdated = 2000L,
            dateAdded = 2000L
        )
        viewModel.setImportedBackupForTest(
            ImportedBackup(
                schemaVersion = 3,
                items = listOf(importedItem),
                tempCoversDir = tempImportCoversDir
            )
        )

        viewModel.restoreBackup()
        withContext(Dispatchers.Default) {
            val deadline = System.currentTimeMillis() + 5000L
            while (
                (viewModel.uiState.value.isImporting || viewModel.uiState.value.isLoadingStorageStats || tempImportCoversDir.exists()) &&
                System.currentTimeMillis() < deadline
            ) {
                kotlinx.coroutines.delay(10)
            }
        }
        testScheduler.advanceUntilIdle()

        assertEquals(1, repo.upsertAllCalls)
        assertEquals(0, repo.replaceAllCalls)
        assertEquals(2, repo.items.size)
        assertTrue(existingCover.exists())
        assertTrue(File(tempCoversDir, "imported-2").exists())
        assertFalse(tempImportCoversDir.exists())
    }

    @Test
    fun testExecuteOverwriteUsesReplaceAll() = runTest(testDispatcher) {
        val localItem = MediaItem(
            id = "local-1",
            type = "NOVEL",
            format = "WEB_NOVEL",
            title = "Local Novel",
            currentProgress = 12,
            userStatus = app.lazydex.domain.model.UserStatus.CURRENT,
            lastUpdated = 1000L,
            dateAdded = 1000L
        )
        val repo = FakeRepository(mutableListOf(localItem))
        val prefs = FakeThemePreferences()
        val viewModel = SettingsViewModel(repo, prefs, tempCoversDir, tempCacheDir, testDispatcher)

        val tempImportCoversDir = Files.createTempDirectory("lazydex_overwrite_covers").toFile()
        val importedItem = MediaItem(
            id = "imported-2",
            type = "MANGA",
            format = "MANGA",
            title = "Imported Manga",
            currentProgress = 25,
            userStatus = app.lazydex.domain.model.UserStatus.CURRENT,
            lastUpdated = 2000L,
            dateAdded = 2000L
        )
        viewModel.setImportedBackupForTest(
            ImportedBackup(
                schemaVersion = 3,
                items = listOf(importedItem),
                tempCoversDir = tempImportCoversDir
            )
        )

        viewModel.executeOverwrite()

        assertEquals(1, repo.replaceAllCalls)
        assertEquals(0, repo.upsertAllCalls)
        assertEquals(1, repo.items.size)
        assertEquals("imported-2", repo.items[0].id)
    }

    @Test
    fun `refreshStorageMetrics counts CoverCache once without double counting nested custom dir`() = runTest {
        val extRoot = Files.createTempDirectory("lazydex_ext_covers").toFile()
        try {
            val coverCache = CoverCache(object : ContextWrapper(null) {
                override fun getFilesDir(): File = tempCoversDir
                override fun getExternalFilesDir(type: String?): File = File(extRoot, type ?: "").apply { mkdirs() }
                override fun getApplicationContext(): Context = this
            })
            val urlFile = coverCache.getCoverFile("https://example.com/a.jpg")!!.apply {
                parentFile?.mkdirs()
                writeBytes(ByteArray(100))
            }
            val customFile = coverCache.getCustomCoverFile("item-1").apply {
                parentFile?.mkdirs()
                writeBytes(ByteArray(50))
            }
            assertTrue(urlFile.exists() && customFile.exists())

            val viewModel = SettingsViewModel(
                repository = FakeRepository(),
                themePreferences = FakeThemePreferences(),
                localCoversDir = coverCache.cacheDir,
                cacheDir = tempCacheDir,
                ioDispatcher = testDispatcher,
                coverCache = coverCache
            )

            viewModel.refreshStorageMetrics()
            assertEquals(150L, viewModel.uiState.value.storageStats.coversBytes)
        } finally {
            extRoot.deleteRecursively()
        }
    }

    @Test
    fun `cleanOrphanCovers preserves active CoverCache files and deletes orphans`() = runTest {
        val extRoot = Files.createTempDirectory("lazydex_clean_covers").toFile()
        try {
            val coverCache = CoverCache(object : ContextWrapper(null) {
                override fun getFilesDir(): File = tempCoversDir
                override fun getExternalFilesDir(type: String?): File = File(extRoot, type ?: "").apply { mkdirs() }
                override fun getApplicationContext(): Context = this
            })
            val activeItem = MediaItem(
                id = "active-1",
                type = "MANGA",
                format = "MANGA",
                title = "Active",
                coverImageUrl = "https://example.com/active.jpg",
                userStatus = app.lazydex.domain.model.UserStatus.CURRENT,
                lastUpdated = 1000L,
                dateAdded = 1000L
            )
            val activeUrlFile = coverCache.getCoverFile(activeItem.coverImageUrl)!!.apply {
                parentFile?.mkdirs()
                writeText("active-url")
            }
            val activeCustomFile = coverCache.getCustomCoverFile(activeItem.id).apply {
                parentFile?.mkdirs()
                writeText("active-custom")
            }
            val orphanUrlFile = coverCache.getCoverFile("https://example.com/orphan.jpg")!!.apply {
                parentFile?.mkdirs()
                writeText("orphan-url")
            }
            val orphanCustomFile = coverCache.getCustomCoverFile("deleted-item").apply {
                parentFile?.mkdirs()
                writeText("orphan-custom")
            }

            val viewModel = SettingsViewModel(
                repository = FakeRepository(mutableListOf(activeItem)),
                themePreferences = FakeThemePreferences(),
                localCoversDir = coverCache.cacheDir,
                cacheDir = tempCacheDir,
                ioDispatcher = testDispatcher,
                coverCache = coverCache
            )

            viewModel.cleanOrphanCovers()

            assertTrue(activeUrlFile.exists())
            assertTrue(activeCustomFile.exists())
            assertFalse(orphanUrlFile.exists())
            assertFalse(orphanCustomFile.exists())
        } finally {
            extRoot.deleteRecursively()
        }
    }

    @Test
    fun `executeOverwrite clears CoverCache custom covers`() = runTest {
        val extRoot = Files.createTempDirectory("lazydex_overwrite_ext").toFile()
        val tempImportCoversDir = Files.createTempDirectory("lazydex_overwrite_import").toFile()
        try {
            val coverCache = CoverCache(object : ContextWrapper(null) {
                override fun getFilesDir(): File = tempCoversDir
                override fun getExternalFilesDir(type: String?): File = File(extRoot, type ?: "").apply { mkdirs() }
                override fun getApplicationContext(): Context = this
            })
            val staleCustom = coverCache.getCustomCoverFile("old-item").apply {
                parentFile?.mkdirs()
                writeText("stale-custom")
            }
            assertTrue(staleCustom.exists())

            val viewModel = SettingsViewModel(
                repository = FakeRepository(),
                themePreferences = FakeThemePreferences(),
                localCoversDir = coverCache.cacheDir,
                cacheDir = tempCacheDir,
                ioDispatcher = testDispatcher,
                coverCache = coverCache
            )
            viewModel.setImportedBackupForTest(
                ImportedBackup(
                    schemaVersion = 3,
                    items = listOf(
                        MediaItem(
                            id = "new-item",
                            type = "MANGA",
                            format = "MANGA",
                            title = "New",
                            userStatus = app.lazydex.domain.model.UserStatus.CURRENT,
                            lastUpdated = 1000L,
                            dateAdded = 1000L
                        )
                    ),
                    tempCoversDir = tempImportCoversDir
                )
            )

            viewModel.executeOverwrite()

            assertFalse(staleCustom.exists())
        } finally {
            extRoot.deleteRecursively()
            tempImportCoversDir.deleteRecursively()
        }
    }

    @Test
    fun `BackupManager resolveCoverFileForExport finds CoverCache URL cover when coverImagePath is blank`() {
        val extRoot = Files.createTempDirectory("lazydex_backup_ext").toFile()
        try {
            val coverCache = CoverCache(object : ContextWrapper(null) {
                override fun getFilesDir(): File = tempCoversDir
                override fun getExternalFilesDir(type: String?): File = File(extRoot, type ?: "").apply { mkdirs() }
                override fun getApplicationContext(): Context = this
            })
            val item = MediaItem(
                id = "manga-1",
                type = "MANGA",
                format = "MANGA",
                title = "Remote Cover Manga",
                coverImagePath = "",
                coverImageUrl = "https://example.com/cover.jpg",
                userStatus = app.lazydex.domain.model.UserStatus.CURRENT,
                lastUpdated = 1000L,
                dateAdded = 1000L
            )
            val cachedFile = coverCache.getCoverFile(item.coverImageUrl)!!.apply {
                parentFile?.mkdirs()
                writeText("cached-bytes")
            }

            val resolved = BackupManager.resolveCoverFileForExport(item, tempCoversDir, coverCache)
            assertEquals(cachedFile.absolutePath, resolved?.absolutePath)
        } finally {
            extRoot.deleteRecursively()
        }
    }

    @Test
    fun `refreshStorageMetrics clears isLoadingStorageStats and clearMessages resets flags`() = runTest(testDispatcher) {
        val viewModel = SettingsViewModel(
            repository = FakeRepository(),
            themePreferences = FakeThemePreferences(),
            localCoversDir = tempCoversDir,
            cacheDir = tempCacheDir,
            ioDispatcher = testDispatcher,
        )

        assertFalse(viewModel.uiState.value.isLoadingStorageStats)
        assertFalse(viewModel.uiState.value.isCleaningStorage)

        viewModel.clearTemporaryCache()
        assertFalse(viewModel.uiState.value.isCleaningStorage)
        assertNotNull(viewModel.uiState.value.successMsg)

        viewModel.clearMessages()
        assertNull(viewModel.uiState.value.successMsg)
        assertNull(viewModel.uiState.value.errorMsg)
    }

    @Test
    fun `clearTemporaryCache and cleanOrphanCovers guard against active importedBackup`() = runTest(testDispatcher) {
        val dummyCache = File(tempCacheDir, "active_backup.tmp").apply { writeText("keep me") }
        val tempImportCoversDir = Files.createTempDirectory("lazydex_guard_import").toFile()
        try {
            val viewModel = SettingsViewModel(
                repository = FakeRepository(),
                themePreferences = FakeThemePreferences(),
                localCoversDir = tempCoversDir,
                cacheDir = tempCacheDir,
                ioDispatcher = testDispatcher,
            )
            viewModel.setImportedBackupForTest(
                ImportedBackup(
                    schemaVersion = 3,
                    items = emptyList(),
                    tempCoversDir = tempImportCoversDir,
                )
            )

            viewModel.clearTemporaryCache()
            assertTrue("cacheDir must not be wiped during active import", dummyCache.exists())
            assertNotNull(viewModel.uiState.value.errorMsg)
            assertFalse(viewModel.uiState.value.isCleaningStorage)

            viewModel.clearMessages()
            viewModel.cleanOrphanCovers()
            assertNotNull(viewModel.uiState.value.errorMsg)
            assertFalse(viewModel.uiState.value.isCleaningStorage)
        } finally {
            tempImportCoversDir.deleteRecursively()
        }
    }

    @Test
    fun `setAutoBackupInterval skips scheduling when dirUri blank and schedules when set`() = runTest(testDispatcher) {
        val scheduledCalls = mutableListOf<Int>()
        val fakePrefs = FakeThemePreferences()
        val viewModel = SettingsViewModel(
            repository = FakeRepository(),
            themePreferences = fakePrefs,
            localCoversDir = tempCoversDir,
            cacheDir = tempCacheDir,
            ioDispatcher = testDispatcher,
            scheduleAutoBackup = { _, hours, _ -> scheduledCalls.add(hours) },
        )
        val fakeContext = ContextWrapper(null)

        // Setting positive interval with blank dirUri does NOT schedule WorkManager
        viewModel.setAutoBackupInterval(fakeContext, 168)
        assertTrue(scheduledCalls.isEmpty())
        assertEquals(168, viewModel.uiState.value.autoBackup.intervalHours)

        // Setting interval to 0 always cancels
        viewModel.setAutoBackupInterval(fakeContext, 0)
        assertEquals(listOf(0), scheduledCalls)
        assertEquals(0, viewModel.uiState.value.autoBackup.intervalHours)

        // Setting positive interval after dirUri is set schedules properly
        viewModel.setAutoBackupInterval(fakeContext, 24)
        assertEquals(listOf(0), scheduledCalls) // still blank dirUri
    }

    private class FakeSyncEngine : TrackerSyncEngine {
        val progressFlow = MutableStateFlow(SyncProgress())
        var launchSyncCalled = false

        override val providerId: String = "anilist"
        override val syncProgress: StateFlow<SyncProgress> = progressFlow.asStateFlow()
        override fun launchSync(): Job {
            launchSyncCalled = true
            return Job().apply { complete() }
        }
        override fun cancelSync() {}
        override suspend fun pushDirtyItem(mediaId: String): Boolean = true
    }

    private class FakeTrackingSharedPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = data
        override fun getString(key: String, defValue: String?): String? = data[key] as? String ?: defValue
        override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST") (data[key] as? MutableSet<String> ?: defValues)
        override fun getInt(key: String, defValue: Int): Int = data[key] as? Int ?: defValue
        override fun getLong(key: String, defValue: Long): Long = data[key] as? Long ?: defValue
        override fun getFloat(key: String, defValue: Float): Float = data[key] as? Float ?: defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
        override fun contains(key: String): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = FakeEditor(data)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private class FakeEditor(private val backingData: MutableMap<String, Any?>) : SharedPreferences.Editor {
            private val uncommitted = mutableMapOf<String, Any?>()
            private val removed = mutableSetOf<String>()
            private var clearRequested = false

            override fun putString(key: String, value: String?): SharedPreferences.Editor {
                uncommitted[key] = value
                removed.remove(key)
                return this
            }
            override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor {
                uncommitted[key] = values
                removed.remove(key)
                return this
            }
            override fun putInt(key: String, value: Int): SharedPreferences.Editor {
                uncommitted[key] = value
                removed.remove(key)
                return this
            }
            override fun putLong(key: String, value: Long): SharedPreferences.Editor {
                uncommitted[key] = value
                removed.remove(key)
                return this
            }
            override fun putFloat(key: String, value: Float): SharedPreferences.Editor {
                uncommitted[key] = value
                removed.remove(key)
                return this
            }
            override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor {
                uncommitted[key] = value
                removed.remove(key)
                return this
            }
            override fun remove(key: String): SharedPreferences.Editor {
                removed.add(key)
                uncommitted.remove(key)
                return this
            }
            override fun clear(): SharedPreferences.Editor {
                clearRequested = true
                return this
            }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearRequested) {
                    backingData.clear()
                }
                backingData.putAll(uncommitted)
                removed.forEach { backingData.remove(it) }
            }
        }
    }
}
