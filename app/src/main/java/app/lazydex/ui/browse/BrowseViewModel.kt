package app.lazydex.ui.browse

import androidx.lifecycle.ViewModel
import app.lazydex.scraper.source.Source
import app.lazydex.scraper.source.SourceRegistry
import app.lazydex.scraper.validateHttpUrl
import app.lazydex.util.UrlNormalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BrowseUiState(
    val searchQuery: String = "",
    val normalizedUrl: String? = null,
    val detectedSourceForUrl: Source? = null,
    val urlError: String? = null,
    val availableSources: List<Source> = emptyList(),
)

private val URL_LIKE_SCHEME_PREFIXES = listOf("javascript:", "file:", "mailto:")

class BrowseViewModel(
    private val sourceRegistry: SourceRegistry
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BrowseUiState(availableSources = sourceRegistry.sources.toList())
    )
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    fun updateSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(
                    searchQuery = query,
                    normalizedUrl = null,
                    detectedSourceForUrl = null,
                    urlError = null,
                )
            }
            return
        }

        if (!isUrlLikeInput(trimmed)) {
            _uiState.update {
                it.copy(
                    searchQuery = query,
                    normalizedUrl = null,
                    detectedSourceForUrl = null,
                    urlError = null,
                )
            }
            return
        }

        val preError = validateHttpUrl(trimmed)
        if (preError != null) {
            _uiState.update {
                it.copy(
                    searchQuery = query,
                    normalizedUrl = null,
                    detectedSourceForUrl = null,
                    urlError = preError,
                )
            }
            return
        }

        val normalized = UrlNormalizer.normalize(trimmed)
        val postError = validateHttpUrl(normalized)
        if (postError != null) {
            _uiState.update {
                it.copy(
                    searchQuery = query,
                    normalizedUrl = null,
                    detectedSourceForUrl = null,
                    urlError = postError,
                )
            }
            return
        }

        val detected = sourceRegistry.findSourceForUrl(normalized)
        _uiState.update {
            it.copy(
                searchQuery = query,
                normalizedUrl = normalized,
                detectedSourceForUrl = detected,
                urlError = null,
            )
        }
    }

    fun clearSearch() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                normalizedUrl = null,
                detectedSourceForUrl = null,
                urlError = null,
            )
        }
    }

    private fun isUrlLikeInput(trimmed: String): Boolean {
        val lower = trimmed.lowercase()
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            trimmed.contains("://") ||
            URL_LIKE_SCHEME_PREFIXES.any { lower.startsWith(it) }
    }
}
