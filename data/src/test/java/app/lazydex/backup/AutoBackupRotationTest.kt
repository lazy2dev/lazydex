package app.lazydex.backup

import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.UserStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AutoBackupRotationTest {

    @Test
    fun `autoBackupFilename matches UTC regex`() {
        val name = BackupManager.autoBackupFilename(1735344000000L) // 2024-12-28T00:00:00Z
        assertEquals("lazydex_2024-12-28_00-00-00.lazydex", name)
        assertTrue(BackupManager.AUTO_BACKUP_FILENAME_REGEX.matches(name))
    }

    @Test
    fun `rotateBackupFiles keeps newest MAX_AUTO_BACKUPS and ignores unrelated files`() {
        val dir = Files.createTempDirectory("rotation_test").toFile()
        try {
            val names = listOf(
                "lazydex_2026-01-01_00-00-00.lazydex",
                "lazydex_2026-01-02_00-00-00.lazydex",
                "lazydex_2026-01-03_00-00-00.lazydex",
                "lazydex_2026-01-04_00-00-00.lazydex",
                "lazydex_2026-01-05_00-00-00.lazydex",
                "notes.txt",
            )
            names.forEach { File(dir, it).writeText("data") }

            BackupManager.rotateBackupFiles(dir, maxBackups = 4)

            val remaining = dir.list()?.toSet().orEmpty()
            assertFalse("lazydex_2026-01-01_00-00-00.lazydex" in remaining)
            assertTrue("lazydex_2026-01-02_00-00-00.lazydex" in remaining)
            assertTrue("lazydex_2026-01-05_00-00-00.lazydex" in remaining)
            assertTrue("notes.txt" in remaining)
            assertEquals(5, remaining.size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `validateBackupZip succeeds for valid backup zip`() = runTest {
        val dir = Files.createTempDirectory("validate_ok").toFile()
        try {
            val zip = File(dir, "valid.lazydex")
            val item = MediaItem(
                id = "id-1",
                type = "NOVEL",
                title = "Lord of the Mysteries",
                userStatus = UserStatus.CURRENT,
                lastUpdated = 1000L,
                dateAdded = 1000L,
            )
            BackupManager.writeBackupZip(
                destFile = zip,
                items = listOf(item),
                includeCovers = false,
                localCoversDir = dir,
                coverCache = null,
            )
            BackupManager.validateBackupZip(zip)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test(expected = IllegalStateException::class)
    fun `validateBackupZip fails when backup json is missing`() = runTest {
        val dir = Files.createTempDirectory("validate_missing").toFile()
        try {
            val zip = File(dir, "missing.lazydex")
            ZipOutputStream(FileOutputStream(zip)).use { zos ->
                zos.putNextEntry(ZipEntry("other.txt"))
                zos.write("hello".toByteArray())
                zos.closeEntry()
            }
            BackupManager.validateBackupZip(zip)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test(expected = IllegalStateException::class)
    fun `validateBackupZip fails when backup contains zero items`() = runTest {
        val dir = Files.createTempDirectory("validate_empty").toFile()
        try {
            val zip = File(dir, "empty.lazydex")
            BackupManager.writeBackupZip(
                destFile = zip,
                items = emptyList(),
                includeCovers = false,
                localCoversDir = dir,
                coverCache = null,
            )
            BackupManager.validateBackupZip(zip)
        } finally {
            dir.deleteRecursively()
        }
    }
}
