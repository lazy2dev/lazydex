package app.lazydex.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {

    @Test
    fun `blank query returns empty list`() {
        assertTrue(filterSettingsSearch("").isEmpty())
        assertTrue(filterSettingsSearch("   ").isEmpty())
    }

    @Test
    fun `matches title case-insensitively and formats LTR breadcrumbs`() {
        val results = filterSettingsSearch("pure black", isLtr = true)
        assertEquals(1, results.size)
        val item = results.first()
        assertEquals(SettingsDestination.APPEARANCE, item.destination)
        assertEquals("Pure black dark mode", item.title)
        assertEquals("Appearance > Options", item.breadcrumbs)
        assertEquals("Pure black dark mode", item.highlightKey)
    }

    @Test
    fun `matches subtitle and formats RTL breadcrumbs`() {
        val results = filterSettingsSearch("AMOLED", isLtr = false)
        assertEquals(1, results.size)
        assertEquals("Options < Appearance", results.first().breadcrumbs)
    }

    @Test
    fun `omits group separator when groupTitle is null`() {
        val results = filterSettingsSearch("Theme mode", isLtr = true)
        assertEquals(1, results.size)
        assertEquals("Appearance", results.first().breadcrumbs)
    }

    @Test
    fun `caps results at 10`() {
        val largeCatalog = (1..15).map { idx ->
            SettingsSearchEntry(
                destination = SettingsDestination.APPEARANCE,
                screenTitle = "Appearance",
                groupTitle = "Options",
                title = "Setting $idx"
            )
        }
        val results = filterSettingsSearch("Setting", catalog = largeCatalog)
        assertEquals(10, results.size)
    }

    @Test
    fun `excludes coming soon disabled trackers`() {
        val results = filterSettingsSearch("MyAnimeList")
        assertTrue(results.isEmpty())
    }

    @Test
    fun `excludes removed restoring progress banner toggle`() {
        assertTrue(filterSettingsSearch("restoring progress banner").isEmpty())
    }

    @Test
    fun `tracking preference keys match search catalog`() {
        val screenKeys = setOf(
            TrackingPreferenceKeys.TRACK_ON_ADD,
            TrackingPreferenceKeys.AUTO_UPDATE_PROGRESS,
            TrackingPreferenceKeys.AUTO_UPDATE_COMPLETED,
            TrackingPreferenceKeys.AUTO_SYNC_PROGRESS,
            TrackingPreferenceKeys.ANILIST,
            TrackingPreferenceKeys.BLUR_ADULT_COVERS,
        )
        val catalogKeys = SETTINGS_SEARCH_CATALOG
            .filter { it.destination == SettingsDestination.TRACKING }
            .map { it.title }
            .toSet()

        assertEquals(screenKeys, catalogKeys)
    }

    @Test
    fun `retains active data and storage search entries`() {
        val location = filterSettingsSearch(DataAndStoragePreferenceKeys.STORAGE_LOCATION)
        assertEquals(1, location.size)
        assertEquals(SettingsDestination.DATA_AND_STORAGE, location.first().destination)
        assertEquals(DataAndStoragePreferenceKeys.STORAGE_LOCATION, location.first().highlightKey)

        val interval = filterSettingsSearch(DataAndStoragePreferenceKeys.AUTO_BACKUP_INTERVAL)
        assertEquals(1, interval.size)
        assertEquals(SettingsDestination.DATA_AND_STORAGE, interval.first().destination)
        assertEquals(DataAndStoragePreferenceKeys.AUTO_BACKUP_INTERVAL, interval.first().highlightKey)

        val cache = filterSettingsSearch("Clear temporary cache")
        assertEquals(1, cache.size)
        assertEquals(SettingsDestination.DATA_AND_STORAGE, cache.first().destination)
        assertEquals("Data and storage > Storage usage", cache.first().breadcrumbs)

        val orphans = filterSettingsSearch("Clean orphaned covers")
        assertEquals(1, orphans.size)
        assertEquals(SettingsDestination.DATA_AND_STORAGE, orphans.first().destination)
    }
}
