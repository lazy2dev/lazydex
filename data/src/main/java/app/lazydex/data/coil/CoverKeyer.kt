package app.lazydex.data.coil

import app.lazydex.data.cache.CoverCache
import app.lazydex.domain.model.MediaItem
import coil3.key.Keyer
import coil3.request.Options
import java.io.File

class CoverModelKeyer(
    private val coverCache: CoverCache? = null,
) : Keyer<CoverModel> {
    override fun key(data: CoverModel, options: Options): String =
        buildCoverKey(
            localPath = data.localPath,
            url = data.url,
            mediaId = data.mediaId,
            coverCache = coverCache,
        )
}

class MediaItemKeyer(
    private val coverCache: CoverCache? = null,
) : Keyer<MediaItem> {
    override fun key(data: MediaItem, options: Options): String =
        buildCoverKey(
            localPath = data.coverImagePath,
            url = data.coverImageUrl,
            mediaId = data.id,
            fallbackTimestamp = data.lastUpdated,
            coverCache = coverCache,
        )
}

private fun buildCoverKey(
    localPath: String?,
    url: String?,
    mediaId: String?,
    fallbackTimestamp: Long = 0L,
    coverCache: CoverCache? = null,
): String {
    val trimmedLocal = localPath?.trim()?.takeIf { it.isNotBlank() }
    if (trimmedLocal != null) {
        return "$trimmedLocal;${File(trimmedLocal).lastModified()}"
    }

    val trimmedId = mediaId?.trim()?.takeIf { it.isNotBlank() }
    if (trimmedId != null && coverCache != null) {
        val customFile = coverCache.getCustomCoverFile(trimmedId)
        if (customFile.exists()) {
            return "$trimmedId;${customFile.lastModified()}"
        }
    }

    val trimmedUrl = url?.trim()?.takeIf { it.isNotBlank() }
    if (trimmedUrl != null) {
        val cachedFile = coverCache?.getCoverFile(trimmedUrl)
        if (cachedFile != null && cachedFile.exists()) {
            return "$trimmedUrl;${cachedFile.lastModified()}"
        }
        return if (fallbackTimestamp > 0L) "$trimmedUrl;$fallbackTimestamp" else trimmedUrl
    }

    return trimmedId.orEmpty()
}
