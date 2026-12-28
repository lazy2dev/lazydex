package app.lazydex.ui.browse

import app.lazydex.domain.model.MediaType
import app.lazydex.scraper.MAX_URL_LENGTH
import app.lazydex.scraper.source.GenericSource
import app.lazydex.scraper.source.ScrapedMetadata
import app.lazydex.scraper.source.Source
import app.lazydex.scraper.source.SourceRegistry
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class BrowseViewModelTest {

    private class FakeSource(
        override val id: String,
        override val name: String,
        override val baseUrl: String,
        override val urlPattern: Regex,
        override val typeHint: MediaType?
    ) : Source {
        override suspend fun scrape(url: String): ScrapedMetadata? = null
    }

    private lateinit var specificSource: FakeSource
    private lateinit var genericSource: GenericSource
    private lateinit var viewModel: BrowseViewModel

    @Before
    fun setup() {
        specificSource = FakeSource(
            id = "manga1",
            name = "Manga Source",
            baseUrl = "https://manga.example.com",
            urlPattern = Regex("""https://manga\.example\.com/title/\d+"""),
            typeHint = MediaType.MANGA
        )
        genericSource = GenericSource(OkHttpClient())
        viewModel = BrowseViewModel(SourceRegistry(listOf(specificSource, genericSource)))
    }

    @Test
    fun `initial state is empty`() {
        val state = viewModel.uiState.value
        assertEquals("", state.searchQuery)
        assertNull(state.normalizedUrl)
        assertNull(state.detectedSourceForUrl)
        assertNull(state.urlError)
        assertEquals(listOf("manga1", "generic"), state.availableSources.map { it.id })
    }

    @Test
    fun `updateSearchQuery detects specific source, generic fallback, whitespace, or null`() {
        viewModel.updateSearchQuery("https://manga.example.com/title/123")
        assertEquals("manga1", viewModel.uiState.value.detectedSourceForUrl?.id)
        assertEquals("https://manga.example.com/title/123", viewModel.uiState.value.normalizedUrl)
        assertNull(viewModel.uiState.value.urlError)

        viewModel.updateSearchQuery("  https://manga.example.com/title/123  ")
        assertEquals("manga1", viewModel.uiState.value.detectedSourceForUrl?.id)
        assertNull(viewModel.uiState.value.urlError)

        viewModel.updateSearchQuery("http://other.example.com/book/1")
        assertNotNull(viewModel.uiState.value.detectedSourceForUrl)
        assertEquals("generic", viewModel.uiState.value.detectedSourceForUrl?.id)
        assertNull(viewModel.uiState.value.urlError)

        viewModel.updateSearchQuery("http://")
        assertNull(viewModel.uiState.value.detectedSourceForUrl)
        assertNull(viewModel.uiState.value.normalizedUrl)
        assertNotNull(viewModel.uiState.value.urlError)

        viewModel.updateSearchQuery("Solo Leveling")
        assertNull(viewModel.uiState.value.detectedSourceForUrl)
        assertNull(viewModel.uiState.value.normalizedUrl)
        assertNull(viewModel.uiState.value.urlError)
    }

    @Test
    fun `normalizes trailing slash, fragment, and uppercase scheme before matching`() {
        viewModel.updateSearchQuery("HTTPS://MANGA.EXAMPLE.COM/title/123/#chapter-1")
        val state = viewModel.uiState.value
        assertEquals("https://manga.example.com/title/123", state.normalizedUrl)
        assertEquals("manga1", state.detectedSourceForUrl?.id)
        assertNull(state.urlError)
    }

    @Test
    fun `accepts IDN host and keeps bare domain as manual title`() {
        viewModel.updateSearchQuery("https://例え.jp/book/1")
        assertEquals("generic", viewModel.uiState.value.detectedSourceForUrl?.id)
        assertNull(viewModel.uiState.value.urlError)

        viewModel.updateSearchQuery("anilist.co/anime/1")
        assertNull(viewModel.uiState.value.normalizedUrl)
        assertNull(viewModel.uiState.value.detectedSourceForUrl)
        assertNull(viewModel.uiState.value.urlError)
    }

    @Test
    fun `rejects oversized, whitespace, IP literals, and non-http schemes`() {
        val oversized = "https://example.com/" + "a".repeat(MAX_URL_LENGTH)
        viewModel.updateSearchQuery(oversized)
        assertEquals("URL exceeds $MAX_URL_LENGTH characters", viewModel.uiState.value.urlError)
        assertNull(viewModel.uiState.value.normalizedUrl)

        viewModel.updateSearchQuery("https://example.com/a\nb")
        assertEquals("URLs cannot contain spaces or line breaks", viewModel.uiState.value.urlError)

        viewModel.updateSearchQuery("http://127.0.0.1/a")
        assertEquals("IP addresses are not supported", viewModel.uiState.value.urlError)

        viewModel.updateSearchQuery("http://[::1]/a")
        assertEquals("IP addresses are not supported", viewModel.uiState.value.urlError)

        for (bad in listOf("ftp://example.com/file", "javascript:alert(1)", "file:///etc/passwd", "mailto:a@b.com")) {
            viewModel.updateSearchQuery(bad)
            assertEquals("Only http:// and https:// URLs are supported", viewModel.uiState.value.urlError)
            assertNull(viewModel.uiState.value.detectedSourceForUrl)
        }
    }

    @Test
    fun `clearSearch resets query, url, error, and detected source while preserving availableSources`() {
        viewModel.updateSearchQuery("https://manga.example.com/title/123")
        viewModel.clearSearch()

        val state = viewModel.uiState.value
        assertEquals("", state.searchQuery)
        assertNull(state.normalizedUrl)
        assertNull(state.detectedSourceForUrl)
        assertNull(state.urlError)
        assertEquals(listOf("manga1", "generic"), state.availableSources.map { it.id })
    }
}
