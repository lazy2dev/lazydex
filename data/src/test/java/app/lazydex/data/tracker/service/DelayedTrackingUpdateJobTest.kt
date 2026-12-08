package app.lazydex.data.tracker.service

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.work.ListenableWorker
import app.lazydex.data.local.entity.MediaLinkEntity
import app.lazydex.data.tracker.anilist.AnilistApi
import app.lazydex.data.tracker.anilist.AnilistTokenStore
import app.lazydex.data.tracker.anilist.TokenBucketLimiter
import app.lazydex.data.tracker.sync.AnilistSyncEngine
import app.lazydex.data.tracker.sync.AnilistSyncEngineTest
import app.lazydex.data.tracker.sync.TrackChapter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DelayedTrackingUpdateJobTest {

    private lateinit var fakePrefs: AnilistSyncEngineTest.FakeSharedPreferences
    private lateinit var fakeContext: Context
    private lateinit var tokenStore: AnilistTokenStore
    private lateinit var delayedTrackingStore: DelayedTrackingStore

    private class FakeTestContext(private val prefs: SharedPreferences) : ContextWrapper(null) {
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
    }

    private class StubSyncEngine(
        tokenStore: AnilistTokenStore,
        ioDispatcher: CoroutineDispatcher,
        private val onPush: (String) -> Boolean,
    ) : AnilistSyncEngine(
        client = AnilistApi(
            okHttpClient = OkHttpClient(),
            tokenStore = tokenStore,
            limiter = TokenBucketLimiter(),
            ioDispatcher = ioDispatcher,
        ),
        mediaItemDao = AnilistSyncEngineTest.FakeMediaItemDao(),
        mediaLinkDao = AnilistSyncEngineTest.FakeMediaLinkDao(),
        tokenStore = tokenStore,
        ioDispatcher = ioDispatcher,
    ) {
        override suspend fun pushDirtyItem(mediaId: String): Boolean = onPush(mediaId)
    }

    @Before
    fun setUp() {
        fakePrefs = AnilistSyncEngineTest.FakeSharedPreferences()
        fakeContext = FakeTestContext(fakePrefs)
        tokenStore = AnilistTokenStore(AnilistSyncEngineTest.FakeSharedPreferences()).apply {
            accessToken = "valid_token"
            userId = 1234
        }
        delayedTrackingStore = DelayedTrackingStore(fakeContext)
    }

    @Test
    fun `progress-only item is retained and returns retry when push fails`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        delayedTrackingStore.addProgress("media-1", 12.0)

        val stubEngine = StubSyncEngine(tokenStore, dispatcher) { false }
        val trackChapter = TrackChapter(stubEngine, tokenStore, delayedTrackingStore)

        val result = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 0,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            ioDispatcher = dispatcher,
        )

        assertEquals(ListenableWorker.Result.retry(), result)
        val remaining = delayedTrackingStore.getItems()
        assertEquals(1, remaining.size)
        assertEquals("media-1", remaining.first().mediaId)
        assertEquals(12f, remaining.first().lastProgressRead)
    }

    @Test
    fun `progress-only item is removed and returns success when push succeeds`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        delayedTrackingStore.addProgress("media-1", 12.0)

        val stubEngine = StubSyncEngine(tokenStore, dispatcher) { true }
        val trackChapter = TrackChapter(stubEngine, tokenStore, delayedTrackingStore)

        val result = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 0,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            ioDispatcher = dispatcher,
        )

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(delayedTrackingStore.getItems().isEmpty())
    }

    @Test
    fun `status-only item is retained on failure and removed on success`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        delayedTrackingStore.addStatus("media-1", "COMPLETED")

        var shouldSucceed = false
        val stubEngine = StubSyncEngine(tokenStore, dispatcher) { shouldSucceed }
        val trackChapter = TrackChapter(stubEngine, tokenStore, delayedTrackingStore)

        val retryResult = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 0,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            ioDispatcher = dispatcher,
        )
        assertEquals(ListenableWorker.Result.retry(), retryResult)
        assertEquals(1, delayedTrackingStore.getItems().size)

        shouldSucceed = true
        val successResult = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 1,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            ioDispatcher = dispatcher,
        )
        assertEquals(ListenableWorker.Result.success(), successResult)
        assertTrue(delayedTrackingStore.getItems().isEmpty())
    }

    @Test
    fun `combined status and progress item pushes only once`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        delayedTrackingStore.addStatus("media-1", "CURRENT")
        delayedTrackingStore.addProgress("media-1", 5.0)

        var pushCount = 0
        var shouldSucceed = false
        val stubEngine = StubSyncEngine(tokenStore, dispatcher) {
            pushCount++
            shouldSucceed
        }
        val trackChapter = TrackChapter(stubEngine, tokenStore, delayedTrackingStore)

        val retryResult = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 0,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            ioDispatcher = dispatcher,
        )
        assertEquals(1, pushCount)
        assertEquals(ListenableWorker.Result.retry(), retryResult)
        assertEquals(1, delayedTrackingStore.getItems().size)

        shouldSucceed = true
        val successResult = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 1,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            ioDispatcher = dispatcher,
        )
        assertEquals(2, pushCount)
        assertEquals(ListenableWorker.Result.success(), successResult)
        assertTrue(delayedTrackingStore.getItems().isEmpty())
    }

    @Test
    fun `mixed queue removes succeeded item and retains failed item for retry`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        delayedTrackingStore.addProgress("media-ok", 7.0)
        delayedTrackingStore.addProgress("media-fail", 14.0)

        val stubEngine = StubSyncEngine(tokenStore, dispatcher) { id -> id == "media-ok" }
        val trackChapter = TrackChapter(stubEngine, tokenStore, delayedTrackingStore)

        val result = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 0,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            ioDispatcher = dispatcher,
        )

        assertEquals(ListenableWorker.Result.retry(), result)
        val remaining = delayedTrackingStore.getItems()
        assertEquals(1, remaining.size)
        assertEquals("media-fail", remaining.first().mediaId)
    }

    @Test
    fun `exceeding max attempts returns failure without pushing`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        delayedTrackingStore.addProgress("media-1", 3.0)

        var pushed = false
        val stubEngine = StubSyncEngine(tokenStore, dispatcher) {
            pushed = true
            true
        }
        val trackChapter = TrackChapter(stubEngine, tokenStore, delayedTrackingStore)

        val result = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 4,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            ioDispatcher = dispatcher,
        )

        assertEquals(ListenableWorker.Result.failure(), result)
        assertEquals(false, pushed)
        assertEquals(1, delayedTrackingStore.getItems().size)
    }

    @Test
    fun `malformed item with null status and progress is pruned`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        fakePrefs.edit()
            .putString("bad-1", Json.encodeToString(DelayedTrackingItem(mediaId = "bad-1")))
            .commit()

        val stubEngine = StubSyncEngine(tokenStore, dispatcher) { true }
        val trackChapter = TrackChapter(stubEngine, tokenStore, delayedTrackingStore)

        val result = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 0,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            ioDispatcher = dispatcher,
        )

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(delayedTrackingStore.getItems().isEmpty())
    }

    @Test
    fun `unlinked queued item is pruned without pushing`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        delayedTrackingStore.addProgress("media-unlinked", 11.0)
        val linkDao = AnilistSyncEngineTest.FakeMediaLinkDao()
        linkDao.links["l1"] = MediaLinkEntity(
            id = "l1",
            mediaId = "media-unlinked",
            kind = "TRACKER",
            providerId = "anilist",
            remoteId = "42",
            url = "https://anilist.co/manga/42",
            state = "UNLINKED",
            createdAt = 1L,
            updatedAt = 1L,
        )

        val pushed = mutableListOf<String>()
        val stubEngine = StubSyncEngine(tokenStore, dispatcher) {
            pushed.add(it)
            false
        }
        val trackChapter = TrackChapter(stubEngine, tokenStore, delayedTrackingStore, mediaLinkDao = linkDao)

        val result = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 0,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            mediaLinkDao = linkDao,
            ioDispatcher = dispatcher,
        )

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(pushed.isEmpty())
        assertTrue(delayedTrackingStore.getItems().isEmpty())
    }

    @Test
    fun `logged out queue prunes status and progress items and returns success`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val loggedOutStore = AnilistTokenStore(AnilistSyncEngineTest.FakeSharedPreferences())
        delayedTrackingStore.addStatus("media-status", "COMPLETED")
        delayedTrackingStore.addProgress("media-prog", 18.0)

        val pushed = mutableListOf<String>()
        val stubEngine = StubSyncEngine(loggedOutStore, dispatcher) {
            pushed.add(it)
            false
        }
        val trackChapter = TrackChapter(stubEngine, loggedOutStore, delayedTrackingStore)

        val result = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 0,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            tokenStore = loggedOutStore,
            ioDispatcher = dispatcher,
        )

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(pushed.isEmpty())
        assertTrue(delayedTrackingStore.getItems().isEmpty())
    }

    @Test
    fun `disabled autoUpdateAfterReading prunes queued progress item and returns success`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        tokenStore.autoUpdateAfterReading = false
        delayedTrackingStore.addProgress("media-prog", 9.0)

        val pushed = mutableListOf<String>()
        val stubEngine = StubSyncEngine(tokenStore, dispatcher) {
            pushed.add(it)
            false
        }
        val trackChapter = TrackChapter(stubEngine, tokenStore, delayedTrackingStore)

        val result = DelayedTrackingUpdateJob.processQueue(
            context = fakeContext,
            runAttemptCount = 0,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = stubEngine,
            tokenStore = tokenStore,
            ioDispatcher = dispatcher,
        )

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(pushed.isEmpty())
        assertTrue(delayedTrackingStore.getItems().isEmpty())
    }
}
