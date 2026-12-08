package app.lazydex.scraper.source

import app.lazydex.domain.model.MediaType

interface Source {
    val id: String
    val name: String
    val baseUrl: String
    val urlPattern: Regex
    val typeHint: MediaType?

    suspend fun scrape(url: String): ScrapedMetadata?
}
