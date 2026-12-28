package app.lazydex.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import app.lazydex.data.cache.CoverCache
import app.lazydex.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportedBackup(
    val schemaVersion: Int,
    val items: List<MediaItem>,
    val tempCoversDir: File
)

sealed class BackupStorageTarget {
    data class LocalDir(val dir: File) : BackupStorageTarget()
    data class SafTree(val treeUri: Uri) : BackupStorageTarget()
}

object BackupManager {

    const val MAX_AUTO_BACKUPS: Int = 4
    const val AUTO_BACKUP_SUBDIR: String = "autobackup"
    const val BACKUP_MIME_TYPE: String = "application/octet-stream"
    private const val MAX_JSON_BYTES: Long = 50L * 1024L * 1024L
    private const val MAX_COVER_BYTES: Long = 25L * 1024L * 1024L
    private const val MAX_TOTAL_EXTRACTED_BYTES: Long = 512L * 1024L * 1024L

    val AUTO_BACKUP_FILENAME_REGEX: Regex =
        Regex("""lazydex_\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2}\.lazydex""")

    private val AUTO_BACKUP_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.ENGLISH)
            .withZone(ZoneOffset.UTC)

    fun autoBackupFilename(nowMillis: Long = System.currentTimeMillis()): String {
        val timestamp = AUTO_BACKUP_FORMATTER.format(Instant.ofEpochMilli(nowMillis))
        return "lazydex_$timestamp.lazydex"
    }

    fun defaultFallbackBaseDir(context: Context): File {
        val root = context.getExternalFilesDir(null) ?: context.filesDir
        return File(root, "LazyDex")
    }

    fun resolveAutoBackupTarget(uriString: String): BackupStorageTarget? {
        if (uriString.isBlank()) return null
        val uri = Uri.parse(uriString)
        return when (uri.scheme) {
            "file" -> {
                val basePath = uri.path ?: return null
                BackupStorageTarget.LocalDir(File(basePath, AUTO_BACKUP_SUBDIR))
            }
            "content" -> BackupStorageTarget.SafTree(uri)
            else -> null
        }
    }

    /**
     * Writes backup.json and optionally local cover images to [destFile] as a ZIP archive.
     */
    internal suspend fun writeBackupZip(
        destFile: File,
        items: List<MediaItem>,
        includeCovers: Boolean,
        localCoversDir: File,
        coverCache: CoverCache? = null
    ) = withContext(Dispatchers.IO) {
        ZipOutputStream(FileOutputStream(destFile)).use { zos ->
            val jsonString = BackupProcessor.serialize(items)
            val jsonEntry = ZipEntry("backup.json")
            zos.putNextEntry(jsonEntry)
            zos.write(jsonString.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            if (includeCovers) {
                items.forEach { item ->
                    val fileToExport = resolveCoverFileForExport(item, localCoversDir, coverCache)
                    if (fileToExport != null) {
                        val coverEntry = ZipEntry("covers/${item.id}")
                        zos.putNextEntry(coverEntry)
                        FileInputStream(fileToExport).use { fis ->
                            fis.copyTo(zos)
                        }
                        zos.closeEntry()
                    }
                }
            }
        }
    }

    /**
     * Validates a backup ZIP by streaming only the backup.json entry without extracting covers.
     */
    suspend fun validateBackupZip(zipFile: File) = withContext(Dispatchers.IO) {
        var foundJson = false
        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "backup.json") {
                    val jsonString = readZipEntryBytesBounded(zis, MAX_JSON_BYTES, "backup.json").decodeToString()
                    val deserialized = BackupProcessor.deserialize(jsonString)
                    if (deserialized.items.isEmpty()) {
                        throw IllegalStateException("Auto-backup contains no valid media items")
                    }
                    foundJson = true
                    break
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (!foundJson) {
            throw IllegalStateException("Auto-backup is missing backup.json")
        }
    }

    /**
     * Rotates matching auto-backup files inside [dir], retaining the newest [maxBackups].
     */
    fun rotateBackupFiles(dir: File, maxBackups: Int = MAX_AUTO_BACKUPS) {
        if (!dir.exists() || !dir.isDirectory) return
        dir.listFiles { _, name -> AUTO_BACKUP_FILENAME_REGEX.matches(name) }
            .orEmpty()
            .sortedByDescending { it.name }
            .drop(maxBackups)
            .forEach { it.delete() }
    }

    /**
     * Exports a validated, metadata-only automatic backup to [target] and rotates older backups.
     * Stages inside [context.noBackupFilesDir] so clearing cache cannot delete the temp file mid-write.
     */
    suspend fun exportAutoBackup(
        context: Context,
        target: BackupStorageTarget,
        items: List<MediaItem>,
        nowMillis: Long = System.currentTimeMillis(),
    ): String = withContext(Dispatchers.IO) {
        val stagingDir = File(context.noBackupFilesDir, "autobackup_staging")
        if (!stagingDir.exists()) stagingDir.mkdirs()
        val tempFile = File(stagingDir, "auto_${UUID.randomUUID()}.tmp")
        val filename = autoBackupFilename(nowMillis)

        try {
            writeBackupZip(
                destFile = tempFile,
                items = items,
                includeCovers = false,
                localCoversDir = stagingDir,
                coverCache = null,
            )
            validateBackupZip(tempFile)

            when (target) {
                is BackupStorageTarget.LocalDir -> writeAutoBackupToLocalDir(tempFile, target.dir, filename)
                is BackupStorageTarget.SafTree -> writeAutoBackupToSafTree(context, tempFile, target.treeUri, filename)
            }
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    private fun writeAutoBackupToLocalDir(tempFile: File, targetDir: File, filename: String): String {
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw IOException("Failed to create auto-backup directory: ${targetDir.absolutePath}")
        }
        val destFile = File(targetDir, filename)
        try {
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
            }
        } catch (e: Exception) {
            if (destFile.exists()) destFile.delete()
            throw e
        }
        rotateBackupFiles(targetDir, MAX_AUTO_BACKUPS)
        return Uri.fromFile(destFile).toString()
    }

    private fun writeAutoBackupToSafTree(
        context: Context,
        tempFile: File,
        treeUri: Uri,
        filename: String,
    ): String {
        val resolver = context.contentResolver
        val hasWritePermission = resolver.persistedUriPermissions.any {
            it.uri == treeUri && it.isWritePermission
        }
        if (!hasWritePermission) {
            throw SecurityException("Persisted write permission missing for backup folder")
        }

        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)

        val autoBackupDirDocId = findChildDocumentId(context, treeUri, rootDocId, AUTO_BACKUP_SUBDIR)
            ?: DocumentsContract.createDocument(
                resolver,
                rootDocUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                AUTO_BACKUP_SUBDIR,
            )?.let { DocumentsContract.getDocumentId(it) }
            ?: throw IOException("Failed to create autobackup folder in selected location")

        val autoBackupDirUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, autoBackupDirDocId)
        val createdDocUri = DocumentsContract.createDocument(
            resolver,
            autoBackupDirUri,
            BACKUP_MIME_TYPE,
            filename,
        ) ?: throw IOException("Failed to create backup file in autobackup folder")

        try {
            resolver.openOutputStream(createdDocUri, "wt")?.use { output ->
                FileInputStream(tempFile).use { input ->
                    input.copyTo(output)
                }
            } ?: throw IOException("Failed to open output stream for backup file")
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, createdDocUri) }
            throw e
        }

        rotateSafBackups(context, treeUri, autoBackupDirDocId, MAX_AUTO_BACKUPS)
        return createdDocUri.toString()
    }

    private fun findChildDocumentId(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        targetName: String,
    ): String? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val name = if (nameCol >= 0) cursor.getString(nameCol) else null
                val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                if (name == targetName && mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    return if (idCol >= 0) cursor.getString(idCol) else null
                }
            }
        }
        return null
    }

    private fun rotateSafBackups(
        context: Context,
        treeUri: Uri,
        autoBackupDirDocId: String,
        maxBackups: Int,
    ) {
        val resolver = context.contentResolver
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, autoBackupDirDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        val matching = mutableListOf<Pair<String, String>>()
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val id = if (idCol >= 0) cursor.getString(idCol) else null
                val name = if (nameCol >= 0) cursor.getString(nameCol) else null
                if (id != null && name != null && AUTO_BACKUP_FILENAME_REGEX.matches(name)) {
                    matching.add(name to id)
                }
            }
        }
        matching
            .sortedByDescending { it.first }
            .drop(maxBackups)
            .forEach { (_, docId) ->
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                runCatching { DocumentsContract.deleteDocument(resolver, docUri) }
            }
    }

    /**
     * Exports backup data to a .lazydex ZIP file at the target SAF URI.
     * Packages the backup.json metadata and optionally the local covers/ folder.
     */
    suspend fun export(
        context: Context,
        uri: Uri,
        items: List<MediaItem>,
        includeCovers: Boolean,
        localCoversDir: File,
        coverCache: CoverCache? = null
    ): Unit = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "backup_${UUID.randomUUID()}.tmp")
        try {
            writeBackupZip(tempFile, items, includeCovers, localCoversDir, coverCache)

            // Copy output to target SAF URI
            context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                FileInputStream(tempFile).use { input ->
                    input.copyTo(output)
                }
            } ?: throw IOException("Failed to open SAF output stream for writing")
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    /**
     * Inspects a .lazydex ZIP file from a SAF URI.
     * Extracts backup.json and unpacks covers into a temporary cache folder.
     * Returns an ImportedBackup object containing deserialized items and temp covers location.
     */
    suspend fun readZipContent(context: Context, uri: Uri): ImportedBackup = withContext(Dispatchers.IO) {
        val tempCoversDir = File(context.cacheDir, "import_covers_${UUID.randomUUID()}")
        tempCoversDir.mkdirs()

        var schemaVersion = 1
        var items: List<MediaItem> = emptyList()
        var totalExtracted = 0L

        try {
            context.contentResolver.openInputStream(uri).use { inputStream ->
                if (inputStream == null) throw IOException("Failed to open SAF input stream")
                ZipInputStream(inputStream).use { zis ->
                    val canonicalTempDir = tempCoversDir.canonicalPath.trimEnd(File.separatorChar) + File.separator
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name == "backup.json") {
                            val jsonBytes = readZipEntryBytesBounded(zis, MAX_JSON_BYTES, "backup.json")
                            totalExtracted += jsonBytes.size
                            if (totalExtracted > MAX_TOTAL_EXTRACTED_BYTES) {
                                throw IOException("Backup archive exceeds maximum extracted size ($MAX_TOTAL_EXTRACTED_BYTES bytes)")
                            }
                            val jsonString = jsonBytes.decodeToString()
                            val deserialized = BackupProcessor.deserialize(jsonString)
                            schemaVersion = deserialized.schemaVersion
                            items = deserialized.items
                        } else if (entry.name.startsWith("covers/")) {
                            val coverId = entry.name.removePrefix("covers/")
                            val coverFileName = File(coverId).name
                            if (coverId.isNotEmpty() && coverFileName != "." && coverFileName != "..") {
                                val coverFile = File(tempCoversDir, coverFileName)
                                if (coverFile.canonicalPath.startsWith(canonicalTempDir)) {
                                    coverFile.parentFile?.mkdirs()
                                    try {
                                        FileOutputStream(coverFile).use { fos ->
                                            totalExtracted += copyZipEntryBounded(
                                                input = zis,
                                                output = fos,
                                                maxEntryBytes = MAX_COVER_BYTES,
                                                alreadyExtracted = totalExtracted,
                                                maxTotalBytes = MAX_TOTAL_EXTRACTED_BYTES,
                                                label = "Cover entry $coverFileName",
                                            )
                                        }
                                    } catch (e: IOException) {
                                        coverFile.delete()
                                        throw e
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
        } catch (e: Exception) {
            cleanTempDir(tempCoversDir)
            throw e
        }

        if (items.isEmpty()) {
            cleanTempDir(tempCoversDir)
            throw IllegalArgumentException("No valid media tracker items found in backup file")
        }

        ImportedBackup(schemaVersion = schemaVersion, items = items, tempCoversDir = tempCoversDir)
    }

    /**
     * Restores all covers from temp covers directory to local covers directory (Overwrite strategy).
     */
    fun restoreAllCovers(tempCoversDir: File, localCoversDir: File) {
        if (!localCoversDir.exists()) localCoversDir.mkdirs()
        tempCoversDir.listFiles()?.forEach { file ->
            val destFile = File(localCoversDir, file.name)
            file.copyTo(destFile, overwrite = true)
        }
    }

    fun resolveCoverFileForExport(
        item: MediaItem,
        localCoversDir: File,
        coverCache: CoverCache? = null
    ): File? {
        val candidates = listOfNotNull(
            item.coverImagePath.takeIf { it.isNotBlank() }?.let { File(it) },
            coverCache?.getCustomCoverFile(item.id),
            coverCache?.getCoverFile(item.coverImageUrl),
            File(localCoversDir, item.id)
        )
        return candidates.firstOrNull { it.exists() && it.isFile }
    }

    private fun readZipEntryBytesBounded(
        input: InputStream,
        maxBytes: Long,
        label: String,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IOException("$label exceeds maximum allowed size ($maxBytes bytes)")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun copyZipEntryBounded(
        input: InputStream,
        output: OutputStream,
        maxEntryBytes: Long,
        alreadyExtracted: Long,
        maxTotalBytes: Long,
        label: String,
    ): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var entryTotal = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            entryTotal += read
            if (entryTotal > maxEntryBytes) {
                throw IOException("$label exceeds maximum allowed size ($maxEntryBytes bytes)")
            }
            if (alreadyExtracted + entryTotal > maxTotalBytes) {
                throw IOException("Backup archive exceeds maximum extracted size ($maxTotalBytes bytes)")
            }
            output.write(buffer, 0, read)
        }
        return entryTotal
    }

    /**
     * Clean up temporary covers directory.
     */
    fun cleanTempDir(tempCoversDir: File) {
        try {
            if (tempCoversDir.exists()) {
                tempCoversDir.deleteRecursively()
            }
        } catch (e: Exception) {
            // Ignore clean up errors
        }
    }
}
