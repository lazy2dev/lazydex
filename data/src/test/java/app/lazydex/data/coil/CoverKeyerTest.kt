package app.lazydex.data.coil

import android.content.Context
import android.content.ContextWrapper
import app.lazydex.data.cache.CoverCache
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.UserStatus
import coil3.request.Options
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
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
    fun `CoverModelKeyer busts cache key when local file timestamp changes`() {
        val file = coverCache.getCustomCoverFile("media-1").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(1_000_000L)
        }
        val keyer = CoverModelKeyer(coverCache)
        val model = CoverModel(localPath = file.absolutePath, mediaId = "media-1")

        val keyBefore = keyer.key(model, options)

        file.writeBytes(byteArrayOf(4, 5, 6))
        file.setLastModified(2_000_000L)

        val keyAfter = keyer.key(model, options)
        assertNotEquals(keyBefore, keyAfter)
        assertEquals("${file.absolutePath};2000000", keyAfter)
    }

    @Test
    fun `CoverModelKeyer prefers existing custom cover file over url when localPath is blank`() {
        val customFile = coverCache.getCustomCoverFile("media-2")
        coverCache.setCustomCoverToCache("media-2", ByteArrayInputStream(byteArrayOf(7, 8, 9)))
        customFile.setLastModified(3_000_000L)

        val keyer = CoverModelKeyer(coverCache)
        val model = CoverModel(url = "https://example.com/cover.jpg", mediaId = "media-2")

        assertEquals("media-2;3000000", keyer.key(model, options))
    }

    @Test
    fun `MediaItemKeyer busts cache key on local file update or lastUpdated change`() {
        val keyer = MediaItemKeyer(coverCache)
        val file = coverCache.getCustomCoverFile("media-3").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2))
            setLastModified(4_000_000L)
        }

        val itemWithFile = MediaItem(
            id = "media-3",
            type = "MANGA",
            title = "Test",
            coverImagePath = file.absolutePath,
            coverImageUrl = "https://example.com/a.jpg",
            userStatus = UserStatus.CURRENT,
            lastUpdated = 100L,
            dateAdded = 100L,
        )
        val key1 = keyer.key(itemWithFile, options)
        file.setLastModified(5_000_000L)
        val key2 = keyer.key(itemWithFile, options)
        assertNotEquals(key1, key2)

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
        assertNotEquals(urlKey1, urlKey2)
    }
}
