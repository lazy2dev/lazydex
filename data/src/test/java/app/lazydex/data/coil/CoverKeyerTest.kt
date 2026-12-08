package app.lazydex.data.coil

import android.content.Context
import android.content.ContextWrapper
import app.lazydex.data.cache.CoverCache
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.UserStatus
import coil3.request.Options
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CoverKeyerTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private lateinit var testContext: Context
    private lateinit var coverCache: CoverCache
    private lateinit var options: Options

    private class FakeCoverContext(private val baseDir: File) : ContextWrapper(null) {
        private val fakeCacheDir = File(baseDir, "cache").apply { mkdirs() }
        override fun getFilesDir(): File = baseDir
        override fun getCacheDir(): File = fakeCacheDir
        override fun getExternalFilesDir(type: String?): File? = null
        override fun getApplicationContext(): Context = this
    }

    @Before
    fun setUp() {
        val root = tempFolder.newFolder("cover_keyer_test")
        testContext = FakeCoverContext(root)
        coverCache = CoverCache(testContext)
        options = Options(testContext)
    }

    @Test
    fun `CoverModelKeyer keeps stable key without disk stat calls`() {
        val file = coverCache.getCustomCoverFile("media-1").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(1_000_000L)
        }
        val keyer = CoverModelKeyer()
        val model = CoverModel(localPath = file.absolutePath, mediaId = "media-1")

        val keyBefore = keyer.key(model, options)

        file.writeBytes(byteArrayOf(4, 5, 6))
        file.setLastModified(2_000_000L)

        val keyAfter = keyer.key(model, options)
        assertEquals(keyBefore, keyAfter)
        assertEquals(file.absolutePath, keyAfter)
    }

    @Test
    fun `CoverModelKeyer keeps remote url key stable before and after CoverCache write`() {
        val url = "https://example.com/cover.jpg"
        val keyer = CoverModelKeyer()
        val model = CoverModel(url = "  $url  ", mediaId = "media-2")

        val keyBeforeDownload = keyer.key(model, options)

        coverCache.getCoverFile(url)!!.apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(7, 8, 9))
            setLastModified(3_000_000L)
        }

        val keyAfterDownload = keyer.key(model, options)
        assertEquals(url, keyBeforeDownload)
        assertEquals(keyBeforeDownload, keyAfterDownload)
    }

    @Test
    fun `MediaItemKeyer keeps key stable when lastUpdated changes and prioritizes localPath`() {
        val keyer = MediaItemKeyer()
        val itemWithFile = MediaItem(
            id = "media-3",
            type = "MANGA",
            title = "Test",
            coverImagePath = "/covers/local.jpg",
            coverImageUrl = "https://example.com/a.jpg",
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L,
        )
        assertEquals("/covers/local.jpg", keyer.key(itemWithFile, options))

        val itemWithUrl = MediaItem(
            id = "media-4",
            type = "MANGA",
            title = "Remote",
            coverImageUrl = "https://example.com/b.jpg",
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L,
        )
        val urlKey1 = keyer.key(itemWithUrl, options)
        val urlKey2 = keyer.key(itemWithUrl.copy(lastUpdated = 200L), options)
        assertEquals("https://example.com/b.jpg", urlKey1)
        assertEquals(urlKey1, urlKey2)
    }
}
