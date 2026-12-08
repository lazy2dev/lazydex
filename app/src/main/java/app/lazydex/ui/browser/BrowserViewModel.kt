package app.lazydex.ui.browser

import androidx.lifecycle.ViewModel
import app.lazydex.domain.model.MediaType
import app.lazydex.scraper.source.GenericSource
import app.lazydex.scraper.source.Source
import app.lazydex.scraper.source.SourceRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BrowserUiState(
    val selectedType: MediaType? = null,
    val searchQuery: String = "",
    val detectedSourceForUrl: Source? = null
)

class BrowserViewModel(
    private val sourceRegistry: SourceRegistry
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    fun setType(mediaType: MediaType?) {
        _uiState.update { it.copy(selectedType = mediaType) }
    }

    fun updateSearchQuery(query: String) {
        val trimmed = query.trim()
        val detected = if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            sourceRegistry.sources.firstOrNull { it !is GenericSource && it.urlPattern.matches(trimmed) }
                ?: sourceRegistry.sources.firstOrNull { it is GenericSource }
        } else {
            null
        }

        _uiState.update {
            it.copy(
                searchQuery = query,
                detectedSourceForUrl = detected
            )
        }
    }

    fun clearSearch() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                detectedSourceForUrl = null
            )
        }
    }
}
