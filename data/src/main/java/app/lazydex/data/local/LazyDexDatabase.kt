package app.lazydex.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.lazydex.data.local.converter.Converters
import app.lazydex.data.local.dao.ActivityDao
import app.lazydex.data.local.dao.AppSettingDao
import app.lazydex.data.local.dao.MediaItemDao
import app.lazydex.data.local.dao.MediaLinkDao
import app.lazydex.data.local.dao.TypeConfigDao
import app.lazydex.data.local.entity.ActiveMediaItemView
import app.lazydex.data.local.entity.ActivityEntity
import app.lazydex.data.local.entity.AppSettingEntity
import app.lazydex.data.local.entity.MediaItemEntity
import app.lazydex.data.local.entity.MediaLinkEntity
import app.lazydex.data.local.entity.TypeConfigEntity
import app.lazydex.data.local.entity.UserDataEntity

fun SupportSQLiteDatabase.seedBuiltInTypeConfigs() {
    execSQL(
        """
        CREATE TABLE IF NOT EXISTS `type_configs` (
            `id` TEXT NOT NULL,
            `name` TEXT NOT NULL,
            `icon` TEXT NOT NULL DEFAULT 'folder',
            `unitName` TEXT NOT NULL DEFAULT 'Item',
            `actionVerb` TEXT NOT NULL DEFAULT 'Track',
            `isBuiltIn` INTEGER NOT NULL DEFAULT 0,
            `isHidden` INTEGER NOT NULL DEFAULT 0,
            `sortOrder` INTEGER NOT NULL DEFAULT 0,
            `createdAt` INTEGER NOT NULL,
            `updatedAt` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
        )
        """.trimIndent()
    )
    execSQL(
        """
        INSERT OR IGNORE INTO `type_configs`
        (`id`, `name`, `icon`, `unitName`, `actionVerb`, `isBuiltIn`, `isHidden`, `sortOrder`, `createdAt`, `updatedAt`) VALUES
        ('NOVEL', 'Novel', 'book', 'Chapter', 'Read', 1, 0, 0, 0, 0),
        ('MANGA', 'Manga', 'image', 'Chapter', 'Read', 1, 0, 1, 0, 0),
        ('ANIME', 'Anime', 'video', 'Episode', 'Watch', 1, 0, 2, 0, 0),
        ('MOVIE', 'Movie', 'movie', 'Movie', 'Watch', 1, 0, 3, 0, 0),
        ('TV', 'TV', 'tv', 'Episode', 'Watch', 1, 0, 4, 0, 0),
        ('GAME', 'Game', 'gamepad', 'Hour', 'Play', 1, 0, 5, 0, 0)
        """.trimIndent()
    )
}

fun SupportSQLiteDatabase.setupInitialTriggersAndSeeds() {
    execSQL(
        """
        INSERT OR IGNORE INTO `app_settings` (`key`, `value`) VALUES
        ('rate.READ.WORDS', '240'),
        ('rate.READ.CHARS', '500'),
        ('rate.LISTEN.WORDS', '150'),
        ('rate.LISTEN.CHARS', '250'),
        ('activity.coalesceSeconds', '30'),
        ('tombstone.retainDays', '30')
        """.trimIndent()
    )
    seedBuiltInTypeConfigs()
}

@Database(
    entities = [
        MediaItemEntity::class,
        UserDataEntity::class,
        MediaLinkEntity::class,
        ActivityEntity::class,
        AppSettingEntity::class,
        TypeConfigEntity::class
    ],
    views = [
        ActiveMediaItemView::class
    ],
    version = LazyDexDatabase.SCHEMA_VERSION,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class LazyDexDatabase : RoomDatabase() {
    abstract fun mediaItemDao(): MediaItemDao
    abstract fun mediaLinkDao(): MediaLinkDao
    abstract fun activityDao(): ActivityDao
    abstract fun appSettingDao(): AppSettingDao
    abstract fun typeConfigDao(): TypeConfigDao

    companion object {
        const val SCHEMA_VERSION = 2

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.seedBuiltInTypeConfigs()
            }
        }
    }
}
