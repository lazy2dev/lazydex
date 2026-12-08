package app.lazydex.data.coil

import android.content.Context
import android.content.ContextWrapper
import app.lazydex.data.cache.CoverCache
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.fetch.SourceFetchResult
import coil3.request.CachePolicy
import coil3.request.Options
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.Path.Companion.toOkioPath
import okio.Source
import okio.Timeout
import okio.buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class CoverFetcherTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private lateinit var coverCache: CoverCache
    private lateinit var testContext: Context
    private lateinit var imageLoader: ImageLoader
    private lateinit var options: Options

    private val dummyCallFactory = object : Call.Factory {
        override fun newCall(request: Request): Call = throw UnsupportedOperationException("No network expected in disk cache test")
    }

    private class FakeCoverContext(private val baseDir: File) : ContextWrapper(null) {
        private val fakeCacheDir = File(baseDir, "cache").apply { mkdirs() }
        override fun getFilesDir(): File = baseDir
        override fun getCacheDir(): File = fakeCacheDir
        override fun getExternalFilesDir(type: String?): File? = null
        override fun getApplicationContext(): Context = this
    }

    private class TrackingResponseBody(
        private val bytes: ByteArray,
        private val failAfterBytes: Int? = null,
    ) : ResponseBody() {
        val closeCount = AtomicInteger(0)

        override fun contentType(): MediaType = "image/jpeg".toMediaType()
        override fun contentLength(): Long = bytes.size.toLong()
        override fun source(): BufferedSource {
            if (failAfterBytes == null) {
                return Buffer().write(bytes)
            }
            var emitted = 0
            return object : Source {
                override fun read(sink: Buffer, byteCount: Long): Long {
                    if (emitted >= failAfterBytes) {
                        throw IOException("Simulated stream interruption")
                    }
                    val toWrite = minOf(byteCount.toInt(), failAfterBytes - emitted)
                    sink.write(bytes, emitted, toWrite)
                    emitted += toWrite
                    return toWrite.toLong()
                }

                override fun timeout(): Timeout = Timeout.NONE
                override fun close() {
                    closeCount.incrementAndGet()
                }
            }.buffer()
        }

        override fun close() {
            closeCount.incrementAndGet()
            super.close()
        }
    }

    @Before
    fun setUp() {
        val root = tempFolder.newFolder("cover_fetcher_test")
        testContext = FakeCoverContext(root)
        coverCache = CoverCache(testContext)
        val diskCache = DiskCache.Builder()
            .directory(File(testContext.cacheDir, "coil_disk").toOkioPath())
            .maxSizeBytes(10L * 1024 * 1024)
            .build()
        imageLoader = ImageLoader.Builder(testContext)
            .components {
                add(CoverModelKeyer())
                add(MediaItemKeyer())
            }
            .diskCache(diskCache)
            .build()
        options = Options(testContext)
    }

    @Test
    fun fetch_returnsDiskDataSourceWhenLocalFilePathExists() = runTest {
        val testFile = File(testContext.filesDir, "local_cover.jpg").apply { writeText("img") }
        val model = CoverModel(localPath = testFile.absolutePath)

        val fetcher = CoverFetcher.CoverModelFactory(coverCache, dummyCallFactory)
            .create(model, options, imageLoader)

        val result = fetcher.fetch()
        assertTrue(result is SourceFetchResult)
        assertEquals(DataSource.DISK, (result as SourceFetchResult).dataSource)
    }

    @Test
    fun fetch_returnsDiskDataSourceWithoutNetworkWhenCacheFileExists() = runTest {
        val url = "https://example.com/cached_cover.jpg"
        val cachedFile = coverCache.getCoverFile(url)!!
        cachedFile.parentFile?.mkdirs()
        cachedFile.writeText("cached_bytes")

        val model = CoverModel(url = url)
        val fetcher = CoverFetcher.CoverModelFactory(coverCache, dummyCallFactory)
            .create(model, options, imageLoader)

        val result = fetcher.fetch()
        assertTrue(result is SourceFetchResult)
        assertEquals(DataSource.DISK, (result as SourceFetchResult).dataSource)
    }

    @Test
    fun fetch_closesResponseBodyAfterCachingRemoteCover() = runTest {
        val url = "https://example.com/remote_cover.jpg"
        val payload = "jpeg-cover-payload".toByteArray()
        val trackedBody = TrackingResponseBody(payload)
        var capturedCacheControl: String? = null

        val callFactory = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedCacheControl = req.header("Cache-Control")
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(trackedBody)
                    .build()
            }
            .build()

        val model = CoverModel(url = url)
        val fetcher = CoverFetcher.CoverModelFactory(coverCache, callFactory)
            .create(model, options, imageLoader)

        val result = fetcher.fetch() as SourceFetchResult
        assertEquals(DataSource.DISK, result.dataSource)
        assertEquals("no-store", capturedCacheControl)
        assertTrue("Expected ResponseBody to be closed after caching", trackedBody.closeCount.get() >= 1)

        val cacheFile = coverCache.getCoverFile(url)!!
        assertTrue(cacheFile.exists())
        assertArrayEquals(payload, cacheFile.readBytes())
        val tempFiles = cacheFile.parentFile?.listFiles { f -> f.name.endsWith(".tmp") } ?: emptyArray()
        assertEquals(0, tempFiles.size)
    }

    @Test
    fun fetch_promotesExistingDiskCacheSnapshotToCoverCache() = runTest {
        val url = "https://example.com/disk_snapshot_cover.jpg"
        val payload = "snapshot-cover-bytes".toByteArray()
        val model = CoverModel(url = url)
        val key = imageLoader.components.key(model, options)!!

        val editor = imageLoader.diskCache!!.openEditor(key)!!
        imageLoader.diskCache!!.fileSystem.write(editor.data) {
            write(payload)
        }
        editor.commit()

        val fetcher = CoverFetcher.CoverModelFactory(coverCache, dummyCallFactory)
            .create(model, options, imageLoader)

        val result = fetcher.fetch() as SourceFetchResult
        assertEquals(DataSource.DISK, result.dataSource)
        val cacheFile = coverCache.getCoverFile(url)!!
        assertTrue(cacheFile.exists())
        assertArrayEquals(payload, cacheFile.readBytes())
    }

    @Test
    fun fetch_concurrentDownloadsProduceIntactCacheFileAndCloseAllResponses() = runTest {
        val url = "https://example.com/concurrent_cover.jpg"
        val payload = ByteArray(16 * 1024) { (it % 127).toByte() }
        val bodies = mutableListOf<TrackingResponseBody>()

        val callFactory = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val body = TrackingResponseBody(payload)
                synchronized(bodies) { bodies.add(body) }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body)
                    .build()
            }
            .build()

        val model = CoverModel(url = url)
        val factory = CoverFetcher.CoverModelFactory(coverCache, callFactory)

        val results = (1..8).map {
            async {
                delay(5)
                factory.create(model, options, imageLoader).fetch()
            }
        }.awaitAll()

        assertEquals(8, results.size)
        val cacheFile = coverCache.getCoverFile(url)!!
        assertTrue(cacheFile.exists())
        assertArrayEquals(payload, cacheFile.readBytes())
        assertTrue(bodies.isNotEmpty())
        assertTrue("All downloaded ResponseBody instances must be closed", bodies.all { it.closeCount.get() >= 1 })
        val tempFiles = cacheFile.parentFile?.listFiles { f -> f.name.endsWith(".tmp") } ?: emptyArray()
        assertEquals(0, tempFiles.size)
    }

    @Test
    fun fetch_failedRefreshDoesNotDeleteExistingCacheFileAndClosesResponse() = runTest {
        val url = "https://example.com/refresh_fail_cover.jpg"
        val existingBytes = "valid-existing-cover".toByteArray()
        val cacheFile = coverCache.getCoverFile(url)!!
        cacheFile.parentFile?.mkdirs()
        cacheFile.writeBytes(existingBytes)

        val brokenBody = TrackingResponseBody("partial-data".toByteArray(), failAfterBytes = 4)
        val callFactory = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(brokenBody)
                    .build()
            }
            .build()

        val refreshOptions = Options(testContext, diskCachePolicy = CachePolicy.WRITE_ONLY)
        val fetcher = CoverFetcher.CoverModelFactory(coverCache, callFactory)
            .create(CoverModel(url = url), refreshOptions, imageLoader)

        var failed = false
        try {
            fetcher.fetch()
        } catch (_: IOException) {
            failed = true
        }

        assertTrue("Expected stream failure to throw IOException", failed)
        assertTrue("Existing valid cover must not be deleted on failed refresh", cacheFile.exists())
        assertArrayEquals(existingBytes, cacheFile.readBytes())
        assertTrue("ResponseBody must be closed on failure", brokenBody.closeCount.get() >= 1)
        val tempFiles = cacheFile.parentFile?.listFiles { f -> f.name.endsWith(".tmp") } ?: emptyArray()
        assertEquals(0, tempFiles.size)
    }
}
