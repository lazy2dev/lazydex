package app.lazydex.ui.settings.components

import org.junit.Assert.assertEquals
import org.junit.Test

class StorageInfoTest {

    @Test
    fun `computeStorageProgress returns used ratio for normal storage`() {
        val progress = computeStorageProgress(availableBytes = 25L, totalBytes = 100L)
        assertEquals(0.75f, progress, 0.0001f)
    }

    @Test
    fun `computeStorageProgress returns zero when total is zero or negative`() {
        assertEquals(0f, computeStorageProgress(availableBytes = 10L, totalBytes = 0L))
        assertEquals(0f, computeStorageProgress(availableBytes = 10L, totalBytes = -1L))
    }

    @Test
    fun `computeStorageProgress returns zero when available is negative`() {
        assertEquals(0f, computeStorageProgress(availableBytes = -1L, totalBytes = 100L))
    }

    @Test
    fun `computeStorageProgress clamps to zero when available exceeds total`() {
        assertEquals(0f, computeStorageProgress(availableBytes = 150L, totalBytes = 100L))
    }
}
