package app.lazydex.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.lazydex.domain.model.SortDirection
import app.lazydex.domain.model.SortField
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings_prefs")

enum class ThemePreset(val displayName: String) {
    DEFAULT("Default"),
    DYNAMIC("Dynamic"),
    GREEN_APPLE("Green Apple"),
    LAVENDER("Lavender"),
    MIDNIGHT_DUSK("Midnight Dusk"),
    NORD("Nord"),
    STRAWBERRY_DAIQUIRI("Strawberry Daiquiri"),
    TAKO("Tako"),
    TEALTURQUOISE("Teal & Turquoise"),
    TIDAL_WAVE("Tidal Wave"),
    YINYANG("Yin & Yang"),
    YOTSUBA("Yotsuba"),
    CLOUDFLARE("Cloudflare"),
    COTTONCANDY("Cotton Candy"),
    DOOM("Doom"),
    MATRIX("Matrix"),
    MOCHA("Mocha"),
    SAPPHIRE("Sapphire");

    companion object {
        fun fromNameOrDefault(name: String?): ThemePreset {
            return when (name?.uppercase()) {
                null -> DEFAULT
                "MONET" -> DYNAMIC
                "MANGA" -> GREEN_APPLE
                "GAME" -> LAVENDER
                "MOVIE" -> TAKO
                else -> entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DEFAULT
            }
        }
    }
}

enum class LibraryDisplayMode {
    COMPACT_GRID,
    COMFORTABLE_GRID,
    LIST,
    COVER_ONLY_GRID,
    PANORAMA_COMFORTABLE_GRID;

    companion object {
        fun fromNameOrDefault(name: String?): LibraryDisplayMode {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: LIST
        }
    }
}

enum class LibraryGroupMode {
    BY_DEFAULT,
    BY_STATUS,
    UNGROUPED;

    companion object {
        fun fromNameOrDefault(name: String?): LibraryGroupMode {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BY_DEFAULT
        }
    }
}

enum class StatusShortcutMode {
    SHEET_ONLY,
    TOP_CHIP,
    FLOATING_PILL;

    companion object {
        fun fromNameOrDefault(name: String?): StatusShortcutMode {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SHEET_ONLY
        }
    }
}

data class DisplayPreferences(
    val displayMode: LibraryDisplayMode = LibraryDisplayMode.LIST,
    val gridColumns: Int = 0,
    val showTypeTabs: Boolean = true,
    val showProgressBadge: Boolean = true,
    val showStatusBadge: Boolean = true,
    val showScoreBadge: Boolean = true,
    val showFormatBadge: Boolean = false,
    val showCountryBadge: Boolean = false,
    val showQuickIncrementButton: Boolean = true,
    val showItemCount: Boolean = false,
    val blurAdultCovers: Boolean = false,
    val groupMode: LibraryGroupMode = LibraryGroupMode.BY_DEFAULT,
    val statusShortcutMode: StatusShortcutMode = StatusShortcutMode.SHEET_ONLY,
)

data class StatsChartPreferences(
    val statusStyle: String = "DONUT",
    val genresStyle: String = "HORIZONTAL_BAR",
    val tagsStyle: String = "HORIZONTAL_BAR",
) {
    val isDefault: Boolean
        get() = statusStyle == "DONUT" &&
            genresStyle == "HORIZONTAL_BAR" &&
            tagsStyle == "HORIZONTAL_BAR"
}

data class AutoBackupPreferences(
    val intervalHours: Int = 12,
    val lastBackupTimestamp: Long = 0L,
    val dirUri: String = "",
)

open class ThemePreferences(
    private val context: Context? = null,
    private val customDataStore: DataStore<Preferences>? = null
) {
    companion object {
        const val MAX_GRID_COLUMNS = 10

        val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
        val THEME_PRESET_KEY = stringPreferencesKey("theme_preset")
        val AMOLED_MODE_KEY = booleanPreferencesKey("amoled_mode")
        val COVER_THEMING_KEY = booleanPreferencesKey("cover_theming")
        val BOTTOM_BAR_LABELS_KEY = booleanPreferencesKey("bottom_bar_labels")
        val SHOW_ITEM_COUNT_KEY = booleanPreferencesKey("show_item_count")
        val BLUR_ADULT_COVERS_KEY = booleanPreferencesKey("blur_adult_covers")

        val DISPLAY_MODE_KEY = stringPreferencesKey("display_mode")
        val GRID_COLUMNS_KEY = intPreferencesKey("grid_columns")
        val SHOW_TYPE_TABS_KEY = booleanPreferencesKey("show_type_tabs")
        val SHOW_PROGRESS_BADGE_KEY = booleanPreferencesKey("show_progress_badge")
        val SHOW_STATUS_BADGE_KEY = booleanPreferencesKey("show_status_badge")
        val SHOW_SCORE_BADGE_KEY = booleanPreferencesKey("show_score_badge")
        val SHOW_FORMAT_BADGE_KEY = booleanPreferencesKey("show_format_badge")
        val SHOW_COUNTRY_BADGE_KEY = booleanPreferencesKey("show_country_badge")
        val SHOW_QUICK_INCREMENT_BUTTON_KEY = booleanPreferencesKey("show_quick_increment_button")
        val SORT_FIELD_KEY = stringPreferencesKey("sort_field")
        val SORT_DIRECTION_KEY = stringPreferencesKey("sort_direction")
        val LIBRARY_GROUP_MODE_KEY = stringPreferencesKey("library_group_mode")
        val STATUS_SHORTCUT_MODE_KEY = stringPreferencesKey("status_shortcut_mode")
        val HAS_COMPLETED_ONBOARDING_KEY = booleanPreferencesKey("has_completed_onboarding")
        val STATS_STATUS_CHART_STYLE_KEY = stringPreferencesKey("stats_status_chart_style")
        val STATS_GENRES_CHART_STYLE_KEY = stringPreferencesKey("stats_genres_chart_style")
        val STATS_TAGS_CHART_STYLE_KEY = stringPreferencesKey("stats_tags_chart_style")
        val AUTO_BACKUP_INTERVAL_KEY = intPreferencesKey("auto_backup_interval")
        val LAST_AUTO_BACKUP_TIMESTAMP_KEY = longPreferencesKey("last_auto_backup_timestamp")
        val AUTO_BACKUP_DIR_URI_KEY = stringPreferencesKey("auto_backup_dir_uri")
    }

    private val dataStore: DataStore<Preferences>
        get() = customDataStore
            ?: requireNotNull(context) { "Context is required when using default DataStore" }.dataStore

    open val themeMode: Flow<String> by lazy {
        dataStore.data.map { preferences ->
            preferences[THEME_MODE_KEY] ?: "DARK" // Dark mode by default
        }
    }

    open val themePreset: Flow<ThemePreset> by lazy {
        dataStore.data.map { preferences ->
            ThemePreset.fromNameOrDefault(preferences[THEME_PRESET_KEY])
        }
    }

    open val amoledMode: Flow<Boolean> by lazy {
        dataStore.data.map { preferences ->
            preferences[AMOLED_MODE_KEY] ?: false
        }
    }

    open val coverTheming: Flow<Boolean> by lazy {
        dataStore.data.map { preferences ->
            preferences[COVER_THEMING_KEY] ?: true
        }
    }

    open val bottomBarLabels: Flow<Boolean> by lazy {
        if (context == null && customDataStore == null) {
            flowOf(true)
        } else {
            dataStore.data.map { preferences ->
                preferences[BOTTOM_BAR_LABELS_KEY] ?: true
            }
        }
    }

    open val showItemCount: Flow<Boolean> by lazy {
        dataStore.data.map { preferences ->
            preferences[SHOW_ITEM_COUNT_KEY] ?: false
        }
    }

    open val sortField: Flow<SortField> by lazy {
        dataStore.data.map { preferences ->
            SortField.fromNameOrDefault(preferences[SORT_FIELD_KEY])
        }
    }

    open val sortDirection: Flow<SortDirection> by lazy {
        dataStore.data.map { preferences ->
            SortDirection.fromNameOrDefault(preferences[SORT_DIRECTION_KEY])
        }
    }

    open val displayPreferences: Flow<DisplayPreferences> by lazy {
        dataStore.data.map { preferences ->
            DisplayPreferences(
                displayMode = LibraryDisplayMode.fromNameOrDefault(preferences[DISPLAY_MODE_KEY]),
                gridColumns = (preferences[GRID_COLUMNS_KEY] ?: 0).coerceIn(0, MAX_GRID_COLUMNS),
                showTypeTabs = preferences[SHOW_TYPE_TABS_KEY] ?: true,
                showProgressBadge = preferences[SHOW_PROGRESS_BADGE_KEY] ?: true,
                showStatusBadge = preferences[SHOW_STATUS_BADGE_KEY] ?: true,
                showScoreBadge = preferences[SHOW_SCORE_BADGE_KEY] ?: true,
                showFormatBadge = preferences[SHOW_FORMAT_BADGE_KEY] ?: false,
                showCountryBadge = preferences[SHOW_COUNTRY_BADGE_KEY] ?: false,
                showQuickIncrementButton = preferences[SHOW_QUICK_INCREMENT_BUTTON_KEY] ?: true,
                showItemCount = preferences[SHOW_ITEM_COUNT_KEY] ?: false,
                blurAdultCovers = preferences[BLUR_ADULT_COVERS_KEY] ?: false,
                groupMode = LibraryGroupMode.fromNameOrDefault(preferences[LIBRARY_GROUP_MODE_KEY]),
                statusShortcutMode = StatusShortcutMode.fromNameOrDefault(preferences[STATUS_SHORTCUT_MODE_KEY]),
            )
        }
    }

    open val blurAdultCovers: Flow<Boolean> by lazy {
        if (context == null) {
            flowOf(false)
        } else {
            dataStore.data.map { preferences ->
                preferences[BLUR_ADULT_COVERS_KEY] ?: false
            }
        }
    }

    open val hasCompletedOnboarding: Flow<Boolean> by lazy {
        dataStore.data.map { preferences ->
            preferences[HAS_COMPLETED_ONBOARDING_KEY] ?: false
        }
    }

    open suspend fun setThemeMode(mode: String) {
        dataStore.edit { preferences ->
            preferences[THEME_MODE_KEY] = mode
        }
    }

    open suspend fun setThemePreset(preset: ThemePreset) {
        dataStore.edit { preferences ->
            preferences[THEME_PRESET_KEY] = preset.name
        }
    }

    open suspend fun setAmoledMode(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[AMOLED_MODE_KEY] = enabled
        }
    }

    open suspend fun setCoverTheming(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[COVER_THEMING_KEY] = enabled
        }
    }

    open suspend fun setBottomBarLabels(enabled: Boolean) {
        if (context == null && customDataStore == null) return
        dataStore.edit { preferences ->
            preferences[BOTTOM_BAR_LABELS_KEY] = enabled
        }
    }

    open suspend fun setShowItemCount(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_ITEM_COUNT_KEY] = enabled
        }
    }

    open suspend fun setDisplayMode(mode: LibraryDisplayMode) {
        dataStore.edit { preferences ->
            preferences[DISPLAY_MODE_KEY] = mode.name
        }
    }

    open suspend fun setGridColumns(columns: Int) {
        dataStore.edit { preferences ->
            preferences[GRID_COLUMNS_KEY] = columns.coerceIn(0, MAX_GRID_COLUMNS)
        }
    }

    open suspend fun setShowTypeTabs(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_TYPE_TABS_KEY] = enabled
        }
    }

    open suspend fun setShowProgressBadge(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_PROGRESS_BADGE_KEY] = enabled
        }
    }

    open suspend fun setShowStatusBadge(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_STATUS_BADGE_KEY] = enabled
        }
    }

    open suspend fun setShowScoreBadge(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_SCORE_BADGE_KEY] = enabled
        }
    }

    open suspend fun setShowFormatBadge(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_FORMAT_BADGE_KEY] = enabled
        }
    }

    open suspend fun setShowCountryBadge(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_COUNTRY_BADGE_KEY] = enabled
        }
    }

    open suspend fun setShowQuickIncrementButton(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHOW_QUICK_INCREMENT_BUTTON_KEY] = enabled
        }
    }

    open suspend fun setSortField(field: SortField) {
        dataStore.edit { preferences ->
            preferences[SORT_FIELD_KEY] = field.name
        }
    }

    open suspend fun setSortDirection(direction: SortDirection) {
        dataStore.edit { preferences ->
            preferences[SORT_DIRECTION_KEY] = direction.name
        }
    }

    open suspend fun setBlurAdultCovers(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[BLUR_ADULT_COVERS_KEY] = enabled
        }
    }

    open suspend fun setGroupMode(mode: LibraryGroupMode) {
        dataStore.edit { preferences ->
            preferences[LIBRARY_GROUP_MODE_KEY] = mode.name
        }
    }

    open suspend fun setStatusShortcutMode(mode: StatusShortcutMode) {
        dataStore.edit { preferences ->
            preferences[STATUS_SHORTCUT_MODE_KEY] = mode.name
        }
    }

    open suspend fun setHasCompletedOnboarding(completed: Boolean) {
        dataStore.edit { preferences ->
            preferences[HAS_COMPLETED_ONBOARDING_KEY] = completed
        }
    }

    open val statsChartPreferences: Flow<StatsChartPreferences> by lazy {
        if (context == null && customDataStore == null) {
            flowOf(StatsChartPreferences())
        } else {
            dataStore.data.map { preferences ->
                StatsChartPreferences(
                    statusStyle = preferences[STATS_STATUS_CHART_STYLE_KEY] ?: "DONUT",
                    genresStyle = preferences[STATS_GENRES_CHART_STYLE_KEY] ?: "HORIZONTAL_BAR",
                    tagsStyle = preferences[STATS_TAGS_CHART_STYLE_KEY] ?: "HORIZONTAL_BAR",
                )
            }
        }
    }

    open suspend fun setStatsChartStyle(sectionKey: String, styleName: String) {
        if (context == null && customDataStore == null) return
        val key = when (sectionKey) {
            "status" -> STATS_STATUS_CHART_STYLE_KEY
            "genres" -> STATS_GENRES_CHART_STYLE_KEY
            "tags" -> STATS_TAGS_CHART_STYLE_KEY
            else -> return
        }
        dataStore.edit { preferences ->
            preferences[key] = styleName
        }
    }

    open suspend fun resetStatsChartStyles() {
        if (context == null && customDataStore == null) return
        dataStore.edit { preferences ->
            preferences.remove(STATS_STATUS_CHART_STYLE_KEY)
            preferences.remove(STATS_GENRES_CHART_STYLE_KEY)
            preferences.remove(STATS_TAGS_CHART_STYLE_KEY)
        }
    }

    open val autoBackupPreferences: Flow<AutoBackupPreferences> by lazy {
        if (context == null && customDataStore == null) {
            flowOf(AutoBackupPreferences())
        } else {
            dataStore.data.map { preferences ->
                AutoBackupPreferences(
                    intervalHours = preferences[AUTO_BACKUP_INTERVAL_KEY] ?: 12,
                    lastBackupTimestamp = preferences[LAST_AUTO_BACKUP_TIMESTAMP_KEY] ?: 0L,
                    dirUri = preferences[AUTO_BACKUP_DIR_URI_KEY] ?: "",
                )
            }
        }
    }

    open suspend fun setAutoBackupInterval(hours: Int) {
        if (context == null && customDataStore == null) return
        dataStore.edit { preferences ->
            preferences[AUTO_BACKUP_INTERVAL_KEY] = hours
        }
    }

    open suspend fun setLastAutoBackupTimestamp(timestamp: Long) {
        if (context == null && customDataStore == null) return
        dataStore.edit { preferences ->
            preferences[LAST_AUTO_BACKUP_TIMESTAMP_KEY] = timestamp
        }
    }

    open suspend fun setAutoBackupDirUri(uri: String) {
        if (context == null && customDataStore == null) return
        dataStore.edit { preferences ->
            preferences[AUTO_BACKUP_DIR_URI_KEY] = uri
        }
    }
}
