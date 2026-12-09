package app.lazydex.ui.browse

import app.lazydex.domain.model.MediaType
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
        assertNull(state.detectedSourceForUrl)
    }

    @Test
    fun `updateSearchQuery detects specific source, generic fallback, whitespace, or null`() {
        viewModel.updateSearchQuery("https://manga.example.com/title/123")
        assertEquals("manga1", viewModel.uiState.value.detectedSourceForUrl?.id)

        viewModel.updateSearchQuery("  https://manga.example.com/title/123  ")
        assertEquals("manga1", viewModel.uiState.value.detectedSourceForUrl?.id)

        viewModel.updateSearchQuery("http://other.example.com/book/1")
        assertNotNull(viewModel.uiState.value.detectedSourceForUrl)
        assertEquals("generic", viewModel.uiState.value.detectedSourceForUrl?.id)

        viewModel.updateSearchQuery("http://")
        assertNull(viewModel.uiState.value.detectedSourceForUrl)

        viewModel.updateSearchQuery("Solo Leveling")
        assertNull(viewModel.uiState.value.detectedSourceForUrl)
    }

    @Test
    fun `clearSearch resets query and detected source`() {
        viewModel.updateSearchQuery("https://manga.example.com/title/123")
        viewModel.clearSearch()

        val state = viewModel.uiState.value
        assertEquals("", state.searchQuery)
        assertNull(state.detectedSourceForUrl)
    }
}
