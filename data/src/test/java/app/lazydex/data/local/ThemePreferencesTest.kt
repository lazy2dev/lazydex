package app.lazydex.data.local

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ThemePreferencesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `setDisplayMode persists all 5 modes instead of resetting to LIST`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "test_prefs.preferences_pb") }
        )
        val prefs = ThemePreferences(customDataStore = dataStore)

        assertEquals(LibraryDisplayMode.LIST, prefs.displayPreferences.first().displayMode)

        LibraryDisplayMode.entries.forEach { mode ->
            prefs.setDisplayMode(mode)
            assertEquals(mode, prefs.displayPreferences.first().displayMode)
        }
    }

    @Test
    fun `displayMode parsing is case-insensitive and falls back to LIST on invalid value`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "display_mode_fallback.preferences_pb") }
        )
        val prefs = ThemePreferences(customDataStore = dataStore)

        dataStore.edit { it[ThemePreferences.DISPLAY_MODE_KEY] = "panorama_comfortable_grid" }
        assertEquals(
            LibraryDisplayMode.PANORAMA_COMFORTABLE_GRID,
            prefs.displayPreferences.first().displayMode
        )

        dataStore.edit { it[ThemePreferences.DISPLAY_MODE_KEY] = "CORRUPTED_MODE" }
        assertEquals(LibraryDisplayMode.LIST, prefs.displayPreferences.first().displayMode)
    }

    @Test
    fun `gridColumns clamps out-of-range values on both write and read`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "grid_columns_prefs.preferences_pb") }
        )
        val prefs = ThemePreferences(customDataStore = dataStore)

        prefs.setGridColumns(-1)
        assertEquals(0, prefs.displayPreferences.first().gridColumns)

        prefs.setGridColumns(4)
        assertEquals(4, prefs.displayPreferences.first().gridColumns)

        prefs.setGridColumns(11)
        assertEquals(ThemePreferences.MAX_GRID_COLUMNS, prefs.displayPreferences.first().gridColumns)

        dataStore.edit { it[ThemePreferences.GRID_COLUMNS_KEY] = -3 }
        assertEquals(0, prefs.displayPreferences.first().gridColumns)

        dataStore.edit { it[ThemePreferences.GRID_COLUMNS_KEY] = 99 }
        assertEquals(ThemePreferences.MAX_GRID_COLUMNS, prefs.displayPreferences.first().gridColumns)
    }

    @Test
    fun `hasCompletedOnboarding defaults to false and persists true`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "onboarding_prefs.preferences_pb") }
        )
        val prefs = ThemePreferences(customDataStore = dataStore)

        assertEquals(false, prefs.hasCompletedOnboarding.first())

        prefs.setHasCompletedOnboarding(true)
        assertEquals(true, prefs.hasCompletedOnboarding.first())
    }

    @Test
    fun `showCountryBadge defaults to false and persists true`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "country_badge_prefs.preferences_pb") }
        )
        val prefs = ThemePreferences(customDataStore = dataStore)

        assertEquals(false, prefs.displayPreferences.first().showCountryBadge)

        prefs.setShowCountryBadge(true)
        assertEquals(true, prefs.displayPreferences.first().showCountryBadge)
    }
}
