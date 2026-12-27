package app.lazydex.ui.settings

import app.lazydex.data.local.LazyDexDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutScreenTest {

    @Test
    fun buildDiagnosticsText_usesProvidedDatabaseSchemaVersion() {
        val text = buildDiagnosticsText(
            versionName = "0.23.1",
            versionCode = 82,
            androidRelease = "15",
            sdkInt = 35,
            manufacturer = "Google",
            model = "Pixel 9",
            dbVersion = LazyDexDatabase.SCHEMA_VERSION,
        )

        assertTrue(text.contains("App: LazyDex Beta v0.23.1 (82)"))
        assertTrue(text.contains("Android: 15 (API 35)"))
        assertTrue(text.contains("Device: Google Pixel 9"))
        assertTrue(text.contains("Database: v${LazyDexDatabase.SCHEMA_VERSION}"))
        assertEquals(2, LazyDexDatabase.SCHEMA_VERSION)
    }

    @Test
    fun filterLibraries_blankQueryReturnsAll() {
        assertEquals(LAZYDEX_OPEN_SOURCE_LIBRARIES, filterLibraries(LAZYDEX_OPEN_SOURCE_LIBRARIES, ""))
        assertEquals(LAZYDEX_OPEN_SOURCE_LIBRARIES, filterLibraries(LAZYDEX_OPEN_SOURCE_LIBRARIES, "   "))
    }

    @Test
    fun filterLibraries_matchesNameAndLicenseCaseInsensitively() {
        val byName = filterLibraries(LAZYDEX_OPEN_SOURCE_LIBRARIES, "  rOoM ")
        assertEquals(listOf("Room"), byName.map { it.name })

        val byLicense = filterLibraries(LAZYDEX_OPEN_SOURCE_LIBRARIES, "mit")
        assertTrue(byLicense.any { it.name == "Jsoup" })
        assertTrue(byLicense.all { it.license.contains("MIT", ignoreCase = true) })
    }

    @Test
    fun filterLibraries_noMatchesReturnsEmpty() {
        assertTrue(filterLibraries(LAZYDEX_OPEN_SOURCE_LIBRARIES, "nonexistent-lib-xyz").isEmpty())
    }

    @Test
    fun openSourceLibraries_areUniqueNonBlankAndExcludeTestOnlyDeps() {
        val names = LAZYDEX_OPEN_SOURCE_LIBRARIES.map { it.name }
        assertEquals(names.size, names.distinct().size)
        assertTrue(LAZYDEX_OPEN_SOURCE_LIBRARIES.all { it.name.isNotBlank() && it.license.isNotBlank() })
        assertFalse(names.any { it.contains("JUnit", ignoreCase = true) })
        assertFalse(names.any { it.contains("SQLite JDBC", ignoreCase = true) })
    }

    @Test
    fun launchExternalUrl_reportsErrorWhenLauncherThrowsOrUrlBlank() {
        val errors = mutableListOf<String>()
        var launched: String? = null

        launchExternalUrl(
            url = "https://github.com/lazy2dev/lazydex",
            launch = { launched = it },
            onError = { errors += it },
        )
        assertEquals("https://github.com/lazy2dev/lazydex", launched)
        assertTrue(errors.isEmpty())

        launchExternalUrl(
            url = "https://example.com",
            launch = { throw IllegalStateException("No browser") },
            onError = { errors += it },
        )
        assertEquals(listOf("https://example.com"), errors)

        launchExternalUrl(
            url = "   ",
            launch = { throw AssertionError("Should not launch blank URL") },
            onError = { errors += it },
        )
        assertEquals(listOf("https://example.com", "   "), errors)
    }

    @Test
    fun aboutPreferenceKeys_matchSettingsSearchCatalogTitles() {
        val catalogTitles = SETTINGS_SEARCH_CATALOG
            .filter { it.destination == SettingsDestination.ABOUT }
            .map { it.title }
            .toSet()

        val screenKeys = setOf(
            AboutPreferenceKeys.VERSION,
            AboutPreferenceKeys.CHECK_FOR_UPDATES,
            AboutPreferenceKeys.WHATS_NEW,
            AboutPreferenceKeys.OPEN_SOURCE_LICENSES,
            AboutPreferenceKeys.PRIVACY_POLICY,
        )

        assertEquals(catalogTitles, screenKeys)
    }
}
