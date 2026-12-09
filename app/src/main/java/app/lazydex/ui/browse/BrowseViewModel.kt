package app.lazydex.ui.browse

import androidx.lifecycle.ViewModel
import app.lazydex.scraper.source.Source
import app.lazydex.scraper.source.SourceRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.URI

data class BrowseUiState(
    val searchQuery: String = "",
    val detectedSourceForUrl: Source? = null
)

class BrowseViewModel(
    private val sourceRegistry: SourceRegistry
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowseUiState())
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    fun updateSearchQuery(query: String) {
        val trimmed = query.trim()
        val hasHttpScheme = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        val hasValidHost = hasHttpScheme &&
            runCatching { URI(trimmed).host }.getOrNull()?.isNotBlank() == true

        val detected = if (hasValidHost) {
            sourceRegistry.findSourceForUrl(trimmed)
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
