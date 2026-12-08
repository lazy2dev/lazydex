package app.lazydex.util

import java.net.URI

object UrlNormalizer {
    /**
     * Canonical URL normalization for duplicate detection + scrape validation.
     * - Lowercase scheme + host
     * - Trim whitespace
     * - Remove trailing slash
     * - Strip fragment (#...)
     */
    fun normalize(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return trimmed
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return trimmed
            val host = uri.host?.lowercase() ?: return trimmed
            val port = if (
                uri.port != -1 &&
                !((scheme == "http" && uri.port == 80) || (scheme == "https" && uri.port == 443))
            ) ":${uri.port}" else ""
            val path = uri.rawPath.orEmpty().removeSuffix("/")
            val query = uri.rawQuery?.let { "?$it" }.orEmpty()
            "$scheme://$host$port$path$query"
        } catch (_: Exception) {
            trimmed
        }
    }
}
