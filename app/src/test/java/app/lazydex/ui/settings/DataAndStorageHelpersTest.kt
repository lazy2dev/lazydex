package app.lazydex.ui.settings

import android.content.ActivityNotFoundException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataAndStorageHelpersTest {

    @Test
    fun `formatCacheSubtitle shows Calculating while loading`() {
        assertEquals(
            "Calculating…",
            formatCacheSubtitle(StorageStats(totalBytes = 0L, cacheBytes = 0L), isLoading = true),
        )
        assertEquals(
            "Calculating…",
            formatCacheSubtitle(StorageStats(totalBytes = 1024L, cacheBytes = 512L), isLoading = true),
        )
    }

    @Test
    fun `formatCacheSubtitle shows empty copy when loaded with zero bytes even if totalBytes is zero`() {
        assertEquals(
            "No temporary cache used (0 B)",
            formatCacheSubtitle(StorageStats(totalBytes = 0L, cacheBytes = 0L), isLoading = false),
        )
    }

    @Test
    fun `formatCacheSubtitle shows formatted size when loaded with positive cache`() {
        val subtitle = formatCacheSubtitle(
            StorageStats(totalBytes = 10_000L, cacheBytes = 2048L),
            isLoading = false,
        )
        assertTrue(subtitle.contains("2.0 KB"))
    }

    @Test
    fun `formatCoversSubtitle handles loading empty and active states`() {
        assertEquals(
            "Calculating…",
            formatCoversSubtitle(StorageStats(totalBytes = 0L, coversBytes = 0L), isLoading = true),
        )
        assertEquals(
            "No local covers stored (0 B)",
            formatCoversSubtitle(StorageStats(totalBytes = 0L, coversBytes = 0L), isLoading = false),
        )
        val active = formatCoversSubtitle(
            StorageStats(totalBytes = 10_000L, coversBytes = 1024L * 1024L),
            isLoading = false,
        )
        assertTrue(active.contains("1.0 MB"))
    }

    @Test
    fun `launchBackupDocumentPicker invokes callback on ActivityNotFoundException`() {
        var unavailableCalled = false
        launchBackupDocumentPicker(
            launch = { throw ActivityNotFoundException("no picker") },
            onPickerUnavailable = { unavailableCalled = true },
        )
        assertTrue(unavailableCalled)
    }

    @Test
    fun `launchBackupDocumentPicker does not invoke error callback on success`() {
        var launched = false
        var unavailableCalled = false
        launchBackupDocumentPicker(
            launch = { launched = true },
            onPickerUnavailable = { unavailableCalled = true },
        )
        assertTrue(launched)
        assertFalse(unavailableCalled)
    }

    @Test
    fun `formatTreeDocumentId maps primary home volume and raw SAF document IDs`() {
        assertEquals("/storage/emulated/0/LazyDex/Backups", formatTreeDocumentId("primary:LazyDex/Backups"))
        assertEquals("/storage/emulated/0", formatTreeDocumentId("primary:"))
        assertEquals("/storage/emulated/0/Backups", formatTreeDocumentId("primary:/Backups"))
        assertEquals("/storage/emulated/0/Backups:2026", formatTreeDocumentId("primary:Backups:2026"))
        assertEquals("/storage/emulated/0/Documents/LazyDex", formatTreeDocumentId("home:LazyDex"))
        assertEquals("/storage/1234-5678/Backups", formatTreeDocumentId("1234-5678:Backups"))
        assertEquals("/storage/emulated/0/Backups", formatTreeDocumentId("raw:/storage/emulated/0/Backups"))
    }

    @Test
    fun `formatTreeDocumentId preserves unknown and non-volume prefixes`() {
        assertEquals("msf:1000001234", formatTreeDocumentId("msf:1000001234"))
        assertEquals("downloads:public_downloads", formatTreeDocumentId("downloads:public_downloads"))
        assertEquals("custom-provider-id", formatTreeDocumentId("custom-provider-id"))
    }

    @Test
    fun `formatBackupLocationSubtitle returns fallback when blank`() {
        assertEquals("No location set", formatBackupLocationSubtitle(""))
        assertEquals("No location set", formatBackupLocationSubtitle("   "))
    }

    @Test
    fun `formatAutoBackupInfoText shows Never when timestamp is zero`() {
        assertTrue(formatAutoBackupInfoText(0L).contains("Never"))
    }
}
