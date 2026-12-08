package app.lazydex.data.coil

import app.lazydex.data.cache.CoverCache
import app.lazydex.domain.model.MediaItem
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import okio.Source
import okio.buffer
import okio.sink
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Fetcher based on Komikku's eu.kanade.tachiyomi.data.coil.MangaCoverFetcher.
 * Checks CoverCache and Coil's DiskCache on disk first; only downloads over HTTP if missing,
 * atomically staging into CoverCache (or falling back to DiskCache) and closing responses.
 */
class CoverFetcher(
    private val url: String?,
    private val localPath: String?,
    private val mediaId: String?,
    private val options: Options,
    private val coverCache: CoverCache,
    private val callFactory: Call.Factory,
    private val imageLoader: ImageLoader,
    private val diskCacheKeyLazy: Lazy<String> = lazy { localPath?.takeIf { it.isNotBlank() } ?: url?.trim().orEmpty() },
) : Fetcher {

    private val diskCacheKey: String
        get() = diskCacheKeyLazy.value

    override suspend fun fetch(): FetchResult {
        // 1. Custom / local path if specified and exists
        if (!localPath.isNullOrBlank()) {
            val localFile = File(localPath)
            if (localFile.exists()) {
                return fileLoader(localFile)
            }
        }

        // 2. Custom cover file by mediaId if exists
        if (!mediaId.isNullOrBlank()) {
            val customCoverFile = coverCache.getCustomCoverFile(mediaId)
            if (customCoverFile.exists()) {
                return fileLoader(customCoverFile)
            }
        }

        // 3. Remote URL
        val rawUrl = url?.trim()
        if (rawUrl.isNullOrBlank()) error("No cover specified")

        return when {
            rawUrl.startsWith("/") || rawUrl.startsWith("file://") -> {
                val path = if (rawUrl.startsWith("file://")) rawUrl.substringAfter("file://") else rawUrl
                fileLoader(File(path))
            }
            rawUrl.startsWith("http://", ignoreCase = true) || rawUrl.startsWith("https://", ignoreCase = true) -> {
                httpLoader(rawUrl)
            }
            else -> error("Invalid cover source: $rawUrl")
        }
    }

    private suspend fun httpLoader(rawUrl: String): FetchResult {
        val cacheFile = coverCache.getCoverFile(rawUrl)
        if (cacheFile != null && cacheFile.exists() && options.diskCachePolicy.readEnabled) {
            return fileLoader(cacheFile)
        }

        var snapshot = readFromDiskCache()
        try {
            // Promote existing Coil DiskCache snapshot into CoverCache when available
            if (snapshot != null) {
                val snapshotCoverCache = if (options.diskCachePolicy.writeEnabled) {
                    moveSnapshotToCoverCache(snapshot, cacheFile)
                } else {
                    null
                }
                if (snapshotCoverCache != null) {
                    snapshot.close()
                    return fileLoader(snapshotCoverCache)
                }

                return SourceFetchResult(
                    source = snapshot.toImageSource(),
                    mimeType = "image/*",
                    dataSource = DataSource.DISK,
                )
            }

            // Fetch from network
            val response = executeNetworkRequest(rawUrl)
            val responseBody = response.body ?: run {
                response.close()
                error("Empty response body")
            }
            try {
                if (options.diskCachePolicy.writeEnabled) {
                    val responseCoverCache = writeResponseToCoverCache(response, cacheFile)
                    if (responseCoverCache != null) {
                        response.close()
                        return fileLoader(responseCoverCache)
                    }

                    snapshot = writeToDiskCache(response)
                    if (snapshot != null) {
                        response.close()
                        return SourceFetchResult(
                            source = snapshot.toImageSource(),
                            mimeType = "image/*",
                            dataSource = DataSource.NETWORK,
                        )
                    }
                }

                return SourceFetchResult(
                    source = ImageSource(source = responseBody.source(), fileSystem = FileSystem.SYSTEM),
                    mimeType = "image/*",
                    dataSource = if (response.cacheResponse != null) DataSource.DISK else DataSource.NETWORK,
                )
            } catch (t: Throwable) {
                response.close()
                throw t
            }
        } catch (t: Throwable) {
            snapshot?.close()
            throw t
        }
    }

    private suspend fun executeNetworkRequest(rawUrl: String): Response {
        val response = callFactory.newCall(newRequest(rawUrl)).await()
        if (!response.isSuccessful && response.code != HTTP_NOT_MODIFIED) {
            response.close()
            throw IOException("Failed to download cover: HTTP ${response.code} ${response.message}")
        }
        return response
    }

    private fun newRequest(rawUrl: String): Request {
        val request = Request.Builder().url(rawUrl)
        if (options.networkCachePolicy.readEnabled) {
            request.cacheControl(CACHE_CONTROL_NO_STORE)
        } else {
            request.cacheControl(CACHE_CONTROL_NO_NETWORK_NO_CACHE)
        }
        return request.build()
    }

    private fun moveSnapshotToCoverCache(snapshot: DiskCache.Snapshot, cacheFile: File?): File? {
        if (cacheFile == null) return null
        return try {
            imageLoader.diskCache?.run {
                fileSystem.source(snapshot.data).use { input ->
                    writeSourceToCoverCache(input, cacheFile)
                }
                remove(diskCacheKey)
            }
            cacheFile.takeIf { it.exists() }
        } catch (_: Exception) {
            null
        }
    }

    private fun writeResponseToCoverCache(response: Response, cacheFile: File?): File? {
        if (cacheFile == null || !options.diskCachePolicy.writeEnabled) return null
        return try {
            response.peekBody(Long.MAX_VALUE).source().use { input ->
                writeSourceToCoverCache(input, cacheFile)
            }
            cacheFile.takeIf { it.exists() }
        } catch (_: Exception) {
            null
        }
    }

    private fun writeSourceToCoverCache(input: Source, cacheFile: File) {
        val parentDir = cacheFile.parentFile?.apply { mkdirs() }
        val tempFile = File.createTempFile("${cacheFile.name}.", ".tmp", parentDir)
        try {
            tempFile.sink().buffer().use { output ->
                output.writeAll(input)
            }
            Files.move(tempFile.toPath(), cacheFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tempFile.delete()
        }
    }

    private fun readFromDiskCache(): DiskCache.Snapshot? {
        if (!options.diskCachePolicy.readEnabled || diskCacheKey.isBlank()) return null
        return imageLoader.diskCache?.openSnapshot(diskCacheKey)
    }

    private fun writeToDiskCache(response: Response): DiskCache.Snapshot? {
        if (diskCacheKey.isBlank()) return null
        val diskCache = imageLoader.diskCache ?: return null
        val editor = diskCache.openEditor(diskCacheKey) ?: return null
        return try {
            val body = response.body ?: run {
                editor.abort()
                return null
            }
            diskCache.fileSystem.write(editor.data) {
                body.source().readAll(this)
            }
            editor.commitAndOpenSnapshot()
        } catch (t: Throwable) {
            try {
                editor.abort()
            } catch (_: Exception) {}
            throw t
        }
    }

    private fun DiskCache.Snapshot.toImageSource(): ImageSource {
        return ImageSource(
            file = data,
            fileSystem = FileSystem.SYSTEM,
            diskCacheKey = diskCacheKey,
            closeable = this,
        )
    }

    private fun fileLoader(file: File): FetchResult {
        return SourceFetchResult(
            source = ImageSource(
                file = file.toOkioPath(),
                fileSystem = FileSystem.SYSTEM,
                diskCacheKey = diskCacheKey.ifBlank { file.absolutePath },
            ),
            mimeType = "image/*",
            dataSource = DataSource.DISK,
        )
    }

    class CoverModelFactory(
        private val coverCache: CoverCache,
        private val callFactory: Call.Factory,
    ) : Fetcher.Factory<CoverModel> {
        override fun create(data: CoverModel, options: Options, imageLoader: ImageLoader): Fetcher {
            return CoverFetcher(
                url = data.url,
                localPath = data.localPath,
                mediaId = data.mediaId,
                options = options,
                coverCache = coverCache,
                callFactory = callFactory,
                imageLoader = imageLoader,
                diskCacheKeyLazy = lazy { imageLoader.components.key(data, options) ?: data.url?.trim().orEmpty() },
            )
        }
    }

    class MediaItemFactory(
        private val coverCache: CoverCache,
        private val callFactory: Call.Factory,
    ) : Fetcher.Factory<MediaItem> {
        override fun create(data: MediaItem, options: Options, imageLoader: ImageLoader): Fetcher {
            return CoverFetcher(
                url = data.coverImageUrl,
                localPath = data.coverImagePath,
                mediaId = data.id,
                options = options,
                coverCache = coverCache,
                callFactory = callFactory,
                imageLoader = imageLoader,
                diskCacheKeyLazy = lazy { imageLoader.components.key(data, options) ?: data.coverImageUrl?.trim().orEmpty() },
            )
        }
    }

    companion object {
        private val CACHE_CONTROL_NO_STORE = CacheControl.Builder().noStore().build()
        private val CACHE_CONTROL_NO_NETWORK_NO_CACHE = CacheControl.Builder().noCache().onlyIfCached().build()

        private const val HTTP_NOT_MODIFIED = 304
    }
}

private suspend fun Call.await(): Response {
    return suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation {
            try {
                cancel()
            } catch (_: Throwable) {}
        }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isCancelled) return
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isCancelled) {
                    response.close()
                    return
                }
                continuation.resume(response)
            }
        })
    }
}
