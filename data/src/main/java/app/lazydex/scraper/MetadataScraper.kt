package app.lazydex.scraper

import app.lazydex.scraper.source.ScrapedMetadata
import app.lazydex.scraper.source.SourceRegistry
import app.lazydex.util.UrlNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import java.net.InetAddress

const val MAX_URL_LENGTH = 2048

private val IPV4_LITERAL_REGEX = Regex("""^(\d{1,3}\.){3}\d{1,3}$""")

/**
 * Validates a public HTTP/HTTPS URL string using OkHttp's RFC-3986/IDN parser.
 * Returns a concise user-facing error message, or `null` when valid.
 */
fun validateHttpUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "Enter a valid http:// or https:// URL"
    if (trimmed.length > MAX_URL_LENGTH) return "URL exceeds $MAX_URL_LENGTH characters"
    if (trimmed.any(Char::isWhitespace)) return "URLs cannot contain spaces or line breaks"
    if (!trimmed.startsWith("https://", ignoreCase = true) &&
        !trimmed.startsWith("http://", ignoreCase = true)
    ) {
        return "Only http:// and https:// URLs are supported"
    }
    val host = trimmed.toHttpUrlOrNull()?.host ?: return "Enter a valid http:// or https:// URL"
    if (IPV4_LITERAL_REGEX.matches(host) ||
        host.contains(':') ||
        (host.startsWith("[") && host.endsWith("]"))
    ) {
        return "IP addresses are not supported"
    }
    return null
}

class SafeDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = Dns.SYSTEM.lookup(hostname)
        for (address in addresses) {
            if (address.isLoopbackAddress || 
                address.isSiteLocalAddress || 
                address.isLinkLocalAddress || 
                address.isAnyLocalAddress) {
                throw IOException("Access to local/private network addresses is blocked")
            }
        }
        return addresses
    }
}

class MetadataScraper(
    private val sourceRegistry: SourceRegistry,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    suspend fun scrape(url: String): Result<ScrapedMetadata> = withTimeout(30_000L) {
        withContext(ioDispatcher) {
            try {
                val normalizedUrl = UrlNormalizer.normalize(url)
                if (!validateUrl(normalizedUrl)) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid URL or unsafe format. Only public HTTP/HTTPS URLs are supported."))
                }

                var metadata = sourceRegistry.scrape(normalizedUrl)
                if (metadata == null || metadata.title.isBlank()) {
                    if (url != normalizedUrl) {
                        metadata = sourceRegistry.scrape(url)
                    }
                }

                val hasValidContent = metadata != null && (
                    (metadata.title.isNotBlank() && !metadata.title.equals("Untitled", ignoreCase = true)) ||
                    metadata.description.isNotBlank() ||
                    metadata.author.isNotBlank()
                )

                if (hasValidContent) {
                    Result.success(metadata!!)
                } else {
                    Result.failure(IOException("Failed to scrape metadata from URL: $url"))
                }
            } catch (e: TimeoutCancellationException) {
                Result.failure(Exception("Request timed out. The site may be slow or unreachable.", e))
            } catch (e: Exception) {
                if (e is IOException && e.message == "Canceled" || !currentCoroutineContext().isActive) {
                    throw CancellationException("Scrape cancelled", e)
                }
                Result.failure(e)
            }
        }
    }

    private fun validateUrl(url: String): Boolean = validateHttpUrl(url) == null
}
