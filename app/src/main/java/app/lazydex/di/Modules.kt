package app.lazydex.di

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import app.lazydex.data.local.LazyDexDatabase
import app.lazydex.data.local.ThemePreferences
import app.lazydex.data.local.setupInitialTriggersAndSeeds
import app.lazydex.data.repository.MediaRepositoryImpl
import app.lazydex.data.tracker.anilist.AnilistApi
import app.lazydex.data.tracker.anilist.AnilistTokenStore
import app.lazydex.data.tracker.anilist.TokenBucketLimiter
import app.lazydex.data.tracker.service.DelayedTrackingStore
import app.lazydex.data.tracker.sync.AnilistSyncEngine
import app.lazydex.data.tracker.sync.TrackChapter
import app.lazydex.data.tracker.sync.TrackerSyncEngine
import app.lazydex.domain.repository.MediaRepository
import app.lazydex.scraper.MetadataScraper
import app.lazydex.scraper.SafeDns
import app.lazydex.scraper.source.GenericSource
import app.lazydex.scraper.source.SourceRegistry
import app.lazydex.ui.browse.BrowseViewModel
import app.lazydex.ui.details.MediaDetailsViewModel
import app.lazydex.ui.dex.DexViewModel
import app.lazydex.ui.settings.ManageTypesViewModel
import app.lazydex.ui.settings.SettingsViewModel
import app.lazydex.ui.statistics.StatisticsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import java.io.File
import java.time.Duration

val databaseModule = module {
    single {
        Room.databaseBuilder(
            androidContext(),
            LazyDexDatabase::class.java,
            "lazydex_db"
        )
        .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
        .addMigrations(LazyDexDatabase.MIGRATION_1_2)
        .addCallback(object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.setupInitialTriggersAndSeeds()
            }

            override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
                super.onDestructiveMigration(db)
                android.util.Log.w("LazyDexDatabase", "Room database was wiped due to a destructive migration!")
            }
        })
        .build()
    }

    single { get<LazyDexDatabase>().mediaItemDao() }
    single { get<LazyDexDatabase>().mediaLinkDao() }
    single { get<LazyDexDatabase>().activityDao() }
    single { get<LazyDexDatabase>().appSettingDao() }
    single { get<LazyDexDatabase>().typeConfigDao() }
}

val repositoryModule = module {
    single<CoroutineScope>(named("appSyncScope")) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    single<MediaRepository> {
        MediaRepositoryImpl(
            context = androidContext(),
            db = get(),
            dao = get(),
            linkDao = get(),
            activityDao = get(),
            settingDao = get(),
            typeConfigDao = get(),
            syncEngine = get(),
            trackChapter = get(),
            tokenStore = get(),
            syncScope = get(named("appSyncScope")),
            delayedTrackingStore = get()
        )
    }
}

val trackerModule = module {
    single { TokenBucketLimiter() }
    single { DelayedTrackingStore(androidContext()) }
    single {
        AnilistApi(
            okHttpClient = get<OkHttpClient>().newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .readTimeout(Duration.ofSeconds(60))
                .writeTimeout(Duration.ofSeconds(30))
                .build(),
            tokenStore = get(),
            limiter = get()
        )
    }
    single {
        AnilistSyncEngine(
            client = get(),
            db = get(),
            mediaItemDao = get(),
            mediaLinkDao = get(),
            tokenStore = get(),
            syncScope = get(named("appSyncScope")),
            onSyncCompleted = {
                app.lazydex.data.tracker.service.MediaMetadataSyncWorker.setupTask(androidContext())
            }
        )
    } bind TrackerSyncEngine::class
    single {
        TrackChapter(
            syncEngine = get(),
            tokenStore = get(),
            delayedTrackingStore = get(),
            mediaLinkDao = get()
        )
    }
}

val preferencesModule = module {
    single { ThemePreferences(androidContext()) }
    single { AnilistTokenStore(androidContext()) }
}

val scraperModule = module {
    single {
        OkHttpClient.Builder()
            .dns(SafeDns())
            .connectTimeout(Duration.ofSeconds(10))
            .readTimeout(Duration.ofSeconds(15))
            .writeTimeout(Duration.ofSeconds(10))
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
    single { GenericSource(get()) }
    single {
        SourceRegistry(
            listOf(
                get<GenericSource>()
            )
        )
    }
    single { MetadataScraper(get()) }
}

val storageModule = module {
    single(named("cacheDir")) { androidContext().cacheDir }
    single { app.lazydex.data.cache.CoverCache(androidContext()) }
    single(named("coversDir")) { get<app.lazydex.data.cache.CoverCache>().cacheDir }
}

val viewModelModule = module {
    viewModel { DexViewModel(get(), get(), syncEngine = get(), coverCache = get()) }
    viewModel { StatisticsViewModel(get(), get()) }
    viewModel { BrowseViewModel(get()) }
    viewModel { ManageTypesViewModel(get()) }
    viewModel {
        MediaDetailsViewModel(
            savedStateHandle = get(),
            repository = get(),
            scraper = get(),
            okHttpClient = get(),
            cacheDir = get(named("cacheDir")),
            mediaLinkDao = get(),
            syncEngine = get(),
            tokenStore = get(),
            client = get(),
            themePreferences = get(),
            coverCache = get(),
        )
    }
    viewModel {
        SettingsViewModel(
            repository = get(),
            themePreferences = get(),
            localCoversDir = get(named("coversDir")),
            cacheDir = get(named("cacheDir")),
            tokenStore = get(),
            syncEngine = get(),
            client = get(),
            coverCache = get()
        )
    }
}

val appModule = listOf(
    databaseModule,
    repositoryModule,
    preferencesModule,
    trackerModule,
    scraperModule,
    storageModule,
    viewModelModule
)
