package app.lazydex.data.local

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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
    fun `setDisplayMode persists COMPACT_GRID instead of resetting to LIST`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "test_prefs.preferences_pb") }
        )
        val prefs = ThemePreferences(customDataStore = dataStore)

        assertEquals(LibraryDisplayMode.LIST, prefs.displayPreferences.first().displayMode)

        prefs.setDisplayMode(LibraryDisplayMode.COMPACT_GRID)
        assertEquals(LibraryDisplayMode.COMPACT_GRID, prefs.displayPreferences.first().displayMode)

        prefs.setDisplayMode(LibraryDisplayMode.COMFORTABLE_GRID)
        assertEquals(LibraryDisplayMode.COMFORTABLE_GRID, prefs.displayPreferences.first().displayMode)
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
}
