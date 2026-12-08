package app.lazydex.ui.browser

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

class BrowserViewModelTest {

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
    private lateinit var viewModel: BrowserViewModel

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
        viewModel = BrowserViewModel(SourceRegistry(listOf(specificSource, genericSource)))
    }

    @Test
    fun `initial state is empty`() {
        val state = viewModel.uiState.value
        assertNull(state.selectedType)
        assertEquals("", state.searchQuery)
        assertNull(state.detectedSourceForUrl)
    }

    @Test
    fun `setType updates selectedType`() {
        viewModel.setType(MediaType.NOVEL)
        assertEquals(MediaType.NOVEL, viewModel.uiState.value.selectedType)
        viewModel.setType(null)
        assertNull(viewModel.uiState.value.selectedType)
    }

    @Test
    fun `updateSearchQuery detects specific source, generic fallback, or null`() {
        viewModel.updateSearchQuery("https://manga.example.com/title/123")
        assertEquals("manga1", viewModel.uiState.value.detectedSourceForUrl?.id)

        viewModel.updateSearchQuery("https://other.example.com/book/1")
        assertNotNull(viewModel.uiState.value.detectedSourceForUrl)
        assertEquals("generic", viewModel.uiState.value.detectedSourceForUrl?.id)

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
