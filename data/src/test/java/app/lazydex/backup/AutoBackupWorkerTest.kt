package app.lazydex.backup

import androidx.work.ListenableWorker
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.UserStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AutoBackupWorkerTest {

    private val sampleItem = MediaItem(
        id = "id-1",
        type = "NOVEL",
        title = "Dune",
        userStatus = UserStatus.CURRENT,
        lastUpdated = 1000L,
        dateAdded = 1000L,
    )

    @Test
    fun `blank dirUri returns failure without writing or updating timestamp`() = runTest {
        var wrote = false
        var updated = false
        val result = AutoBackupWorker.executeAutoBackup(
            dirUri = "",
            loadItems = { listOf(sampleItem) },
            writeBackup = { _, _ -> wrote = true; "file:///x" },
            onSuccess = { updated = true },
        )
        assertEquals(ListenableWorker.Result.failure(), result)
        assertFalse(wrote)
        assertFalse(updated)
    }

    @Test
    fun `empty library returns success without writing or updating timestamp`() = runTest {
        var wrote = false
        var updated = false
        val result = AutoBackupWorker.executeAutoBackup(
            dirUri = "content://tree/backup",
            loadItems = { emptyList() },
            writeBackup = { _, _ -> wrote = true; "file:///x" },
            onSuccess = { updated = true },
        )
        assertEquals(ListenableWorker.Result.success(), result)
        assertFalse(wrote)
        assertFalse(updated)
    }

    @Test
    fun `SecurityException returns failure without retry`() = runTest {
        var updated = false
        val result = AutoBackupWorker.executeAutoBackup(
            dirUri = "content://tree/revoked",
            loadItems = { listOf(sampleItem) },
            writeBackup = { _, _ -> throw SecurityException("revoked") },
            onSuccess = { updated = true },
        )
        assertEquals(ListenableWorker.Result.failure(), result)
        assertFalse(updated)
    }

    @Test
    fun `IOException returns retry without updating timestamp`() = runTest {
        var updated = false
        val result = AutoBackupWorker.executeAutoBackup(
            dirUri = "content://tree/backup",
            loadItems = { listOf(sampleItem) },
            writeBackup = { _, _ -> throw IOException("transient disk error") },
            onSuccess = { updated = true },
        )
        assertEquals(ListenableWorker.Result.retry(), result)
        assertFalse(updated)
    }

    @Test
    fun `success writes backup and updates timestamp`() = runTest {
        var recordedTs = 0L
        var capturedUri = ""
        val now = 1735344000000L
        val result = AutoBackupWorker.executeAutoBackup(
            dirUri = "content://tree/backup",
            loadItems = { listOf(sampleItem) },
            writeBackup = { uri, items ->
                capturedUri = uri
                assertEquals(1, items.size)
                "content://tree/backup/autobackup/lazydex_2024-12-28_00-00-00.lazydex"
            },
            onSuccess = { recordedTs = it },
            nowMillis = now,
        )
        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals("content://tree/backup", capturedUri)
        assertEquals(now, recordedTs)
        assertTrue(recordedTs > 0L)
    }
}
