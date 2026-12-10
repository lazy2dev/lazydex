package app.lazydex

import android.app.Application
import android.content.Context
import android.os.Build
import app.lazydex.crash.CrashActivity
import app.lazydex.crash.GlobalExceptionHandler
import app.lazydex.data.cache.CoverCache
import app.lazydex.data.coil.CoverFetcher
import app.lazydex.data.coil.CoverModelKeyer
import app.lazydex.data.coil.MediaItemKeyer
import app.lazydex.di.appModule
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class LazyDexApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()

        val koinApp = startKoin {
            androidLogger(Level.ERROR)
            androidContext(this@LazyDexApp)
            modules(appModule)
        }

        if (isErrorHandlerProcess()) return

        GlobalExceptionHandler.initialize(applicationContext, CrashActivity::class.java)

        val tokenStore = koinApp.koin.get<app.lazydex.data.tracker.anilist.AnilistTokenStore>()
        val delayedStore = koinApp.koin.get<app.lazydex.data.tracker.service.DelayedTrackingStore>()
        if (tokenStore.isLoggedIn && delayedStore.getItems().isNotEmpty()) {
            app.lazydex.data.tracker.service.DelayedTrackingUpdateJob.setupTask(this)
        }
        if (tokenStore.isLoggedIn) {
            app.lazydex.data.tracker.service.MediaMetadataSyncWorker.setupTask(this)
        }
    }

    private fun isErrorHandlerProcess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getProcessName().endsWith(":error_handler")
        } else {
            false
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val okHttpClient: OkHttpClient = get()
        val coverCache: CoverCache = get()

        return ImageLoader.Builder(this).apply {
            components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
                add(CoverFetcher.CoverModelFactory(coverCache, okHttpClient))
                add(CoverFetcher.MediaItemFactory(coverCache, okHttpClient))
                add(CoverModelKeyer())
                add(MediaItemKeyer())
            }
            diskCache(
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            )
            memoryCache(
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            )
            crossfade(false)
            fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(8))
            decoderCoroutineContext(Dispatchers.IO.limitedParallelism(4))
        }.build()
    }
}

