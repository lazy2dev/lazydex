package app.lazydex.data.coil

import app.lazydex.domain.model.MediaItem
import coil3.key.Keyer
import coil3.request.Options

class CoverModelKeyer : Keyer<CoverModel> {
    override fun key(data: CoverModel, options: Options): String =
        buildCoverKey(
            localPath = data.localPath,
            url = data.url,
            mediaId = data.mediaId,
        )
}

class MediaItemKeyer : Keyer<MediaItem> {
    override fun key(data: MediaItem, options: Options): String =
        buildCoverKey(
            localPath = data.coverImagePath,
            url = data.coverImageUrl,
            mediaId = data.id,
        )
}

private fun buildCoverKey(
    localPath: String?,
    url: String?,
    mediaId: String?,
): String {
    return localPath?.trim()?.takeIf { it.isNotBlank() }
        ?: url?.trim()?.takeIf { it.isNotBlank() }
        ?: mediaId?.trim().orEmpty()
}
