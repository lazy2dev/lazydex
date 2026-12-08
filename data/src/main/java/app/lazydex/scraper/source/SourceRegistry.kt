package app.lazydex.scraper.source

class SourceRegistry(
    val builtInSources: List<Source>
) {
    val sources: List<Source>
        get() = builtInSources

    fun findSourceForUrl(url: String): Source? {
        val specificSource = sources.firstOrNull { it !is GenericSource && it.baseUrl.isNotBlank() && it.urlPattern.matches(url) }
        if (specificSource != null) return specificSource

        val nonGenericFallback = sources.firstOrNull { it !is GenericSource && it.urlPattern.matches(url) }
        if (nonGenericFallback != null) return nonGenericFallback

        return sources.firstOrNull { it is GenericSource } ?: sources.firstOrNull()
    }

    suspend fun scrape(url: String): ScrapedMetadata? {
        val source = findSourceForUrl(url) ?: return null
        return source.scrape(url)
    }
}
