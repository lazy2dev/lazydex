package app.lazydex.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.StatFs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import app.lazydex.backup.AutoBackupWorker
import app.lazydex.backup.BackupCoordinator
import app.lazydex.backup.BackupManager
import app.lazydex.backup.BackupProcessor
import app.lazydex.backup.ImportedBackup
import app.lazydex.data.cache.CoverCache
import app.lazydex.data.local.AutoBackupPreferences
import app.lazydex.data.local.ThemePreferences
import kotlinx.coroutines.sync.withLock
import app.lazydex.data.local.ThemePreset
import app.lazydex.data.tracker.anilist.AnilistApi
import app.lazydex.data.tracker.anilist.AnilistTokenStore
import app.lazydex.data.tracker.sync.TrackerSyncEngine
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.repository.MediaRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class StorageStats(
    val totalBytes: Long = 0L,
    val availableBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val coversBytes: Long = 0L
)

data class TrackingSettingsUiState(
    val isLoggedIn: Boolean = false,
    val username: String? = null,
    val avatarUrl: String? = null,
    val isLoggingIn: Boolean = false,
    val loginError: String? = null,
    val isSyncing: Boolean = false,
    val syncCurrent: Int = 0,
    val syncTotal: Int = 0,
    val syncMessage: String? = null,
    val syncError: String? = null,
    val backgroundSyncEnabled: Boolean = true,
    val strictAdultContent: Boolean = false,
    val blurAdultCovers: Boolean = false,
    val trackOnAdd: Boolean = true,
    val autoUpdateAfterReading: Boolean = true,
    val autoUpdateOnMarkRead: String = "ALWAYS",
    val autoSyncProgressFromTrackers: Boolean = true
)

data class BackupExportOptions(
    val includeCovers: Boolean = true,
    val excludeAniList: Boolean = false,
    val selectedTypes: Set<String> = emptySet()
)

data class SettingsUiState(
    val themeMode: String = "DARK",
    val themePreset: ThemePreset = ThemePreset.DEFAULT,
    val amoledMode: Boolean = false,
    val coverTheming: Boolean = true,
    val bottomBarLabels: Boolean = true,
    val storageStats: StorageStats = StorageStats(),
    val isLoadingStorageStats: Boolean = true,
    val isCleaningStorage: Boolean = false,
    val importedBackup: ImportedBackup? = null,
    val importError: String? = null,
    val isExporting: Boolean = false,
    val isImporting: Boolean = false,
    val errorMsg: String? = null,
    val successMsg: String? = null,
    val tracking: TrackingSettingsUiState = TrackingSettingsUiState(),
    val autoBackup: AutoBackupPreferences = AutoBackupPreferences(),
)

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
        .coerceIn(0, units.size - 1)
    val value = bytes / Math.pow(1024.0, digitGroups.toDouble())
    return String.format(Locale.US, "%.1f %s", value, units[digitGroups])
}

class SettingsViewModel(
    private val repository: MediaRepository,
    private val themePreferences: ThemePreferences,
    private val localCoversDir: File,
    private val cacheDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val tokenStore: AnilistTokenStore? = null,
    private val syncEngine: TrackerSyncEngine? = null,
    private val client: AnilistApi? = null,
    private val coverCache: CoverCache? = null,
    private val scheduleAutoBackup: (Context, Int, ExistingPeriodicWorkPolicy) -> Unit = AutoBackupWorker::setupTask,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    val availableTypes: StateFlow<List<TypeConfig>> = repository.observeTopLevelTypes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            themePreferences.themeMode.collect { mode ->
                _uiState.value = _uiState.value.copy(themeMode = mode)
            }
        }
        viewModelScope.launch {
            themePreferences.themePreset.collect { preset ->
                _uiState.value = _uiState.value.copy(themePreset = preset)
            }
        }
        viewModelScope.launch {
            themePreferences.amoledMode.collect { amoled ->
                _uiState.value = _uiState.value.copy(amoledMode = amoled)
            }
        }
        viewModelScope.launch {
            themePreferences.coverTheming.collect { coverTheme ->
                _uiState.value = _uiState.value.copy(coverTheming = coverTheme)
            }
        }
        viewModelScope.launch {
            themePreferences.bottomBarLabels.collect { showLabels ->
                _uiState.value = _uiState.value.copy(bottomBarLabels = showLabels)
            }
        }
        viewModelScope.launch {
            themePreferences.blurAdultCovers.collect { blur ->
                _uiState.update { current ->
                    current.copy(
                        tracking = current.tracking.copy(blurAdultCovers = blur)
                    )
                }
            }
        }
        viewModelScope.launch {
            themePreferences.autoBackupPreferences.collect { prefs ->
                _uiState.update { current ->
                    current.copy(autoBackup = prefs)
                }
            }
        }
        syncEngine?.let { engine ->
            viewModelScope.launch {
                engine.syncProgress.collect { progress ->
                    _uiState.update { current ->
                        current.copy(
                            tracking = current.tracking.copy(
                                isSyncing = progress.isSyncing,
                                syncCurrent = progress.current,
                                syncTotal = progress.total,
                                syncMessage = progress.message,
                                syncError = progress.error
                            )
                        )
                    }
                }
            }
        }
        refreshTrackingState()
        refreshStorageMetrics()
    }

    // ==================== THEME PREFERENCES ====================

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
        }
    }

    fun setThemePreset(preset: ThemePreset) {
        viewModelScope.launch {
            themePreferences.setThemePreset(preset)
        }
    }

    fun setAmoledMode(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setAmoledMode(enabled)
        }
    }

    fun setCoverTheming(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setCoverTheming(enabled)
        }
    }

    fun setBottomBarLabels(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setBottomBarLabels(enabled)
        }
    }

    // ==================== STORAGE & CACHE CLEANING ====================

    fun calculateDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun coverDirectories(): List<File> {
        return listOfNotNull(localCoversDir, coverCache?.cacheDir, coverCache?.customCoverCacheDir)
            .distinctBy { dir -> runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath) }
    }

    fun refreshStorageMetrics() {
        viewModelScope.launch {
            try {
                val stats = withContext(ioDispatcher) {
                    val (total, available) = try {
                        val statFs = StatFs(cacheDir.absolutePath)
                        statFs.totalBytes to statFs.availableBytes
                    } catch (_: Throwable) {
                        0L to 0L
                    }

                    val cacheSize = calculateDirectorySize(cacheDir)
                    val distinctTopLevelDirs = coverDirectories().let { dirs ->
                        val canonicals = dirs.map { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
                        dirs.filterIndexed { index, _ ->
                            val path = canonicals[index]
                            canonicals.none { other ->
                                other != path && path.startsWith(other.trimEnd(File.separatorChar) + File.separatorChar)
                            }
                        }
                    }
                    val coversSize = distinctTopLevelDirs.sumOf { calculateDirectorySize(it) }

                    StorageStats(
                        totalBytes = total,
                        availableBytes = available,
                        cacheBytes = cacheSize,
                        coversBytes = coversSize
                    )
                }
                _uiState.update { it.copy(storageStats = stats) }
            } finally {
                _uiState.update { it.copy(isLoadingStorageStats = false) }
            }
        }
    }

    private fun isBackupOrStorageBusy(): Boolean {
        val current = _uiState.value
        return current.isExporting || current.isImporting || current.isCleaningStorage || current.importedBackup != null
    }

    fun clearTemporaryCache() {
        if (isBackupOrStorageBusy()) {
            _uiState.update { it.copy(errorMsg = "Wait for the current backup or storage task to finish") }
            return
        }
        _uiState.update { it.copy(isCleaningStorage = true) }
        viewModelScope.launch {
            try {
                BackupCoordinator.mutex.withLock {
                    withContext(ioDispatcher) {
                        if (cacheDir.exists()) {
                            cacheDir.listFiles()?.forEach { file ->
                                file.deleteRecursively()
                            }
                        }
                    }
                }
                refreshStorageMetrics()
                _uiState.update { it.copy(successMsg = "Temporary cache cleared") }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMsg = "Failed to clear cache: ${e.message}") }
            } finally {
                _uiState.update { it.copy(isCleaningStorage = false) }
            }
        }
    }

    fun cleanOrphanCovers() {
        if (isBackupOrStorageBusy()) {
            _uiState.update { it.copy(errorMsg = "Wait for the current backup or storage task to finish") }
            return
        }
        _uiState.update { it.copy(isCleaningStorage = true) }
        viewModelScope.launch {
            try {
                val (deletedCount, freedBytes) = BackupCoordinator.mutex.withLock {
                    withContext(ioDispatcher) {
                        val items = repository.getAll()
                        val activeIds = items.map { it.id }.toSet()
                        val activeCoverFileNames = items.mapNotNull { item ->
                            item.coverImagePath.takeIf { it.isNotBlank() }?.let { File(it).name }
                        }.toSet()
                        val activePaths = buildSet {
                            items.forEach { item ->
                                item.coverImagePath.takeIf { it.isNotBlank() }?.let { add(it) }
                                coverCache?.getCustomCoverFile(item.id)?.absolutePath?.let { add(it) }
                                coverCache?.getCoverFile(item.coverImageUrl)?.absolutePath?.let { add(it) }
                            }
                        }
                        val activeCanonicalPaths = activePaths.mapNotNull { path ->
                            runCatching { File(path).canonicalPath }.getOrNull()
                        }.toSet()

                        var count = 0
                        var freed = 0L

                        for (dir in coverDirectories()) {
                            if (dir.exists() && dir.isDirectory) {
                                val files = dir.listFiles() ?: emptyArray()
                                for (file in files) {
                                    if (file.isFile) {
                                        val canonical = runCatching { file.canonicalPath }.getOrNull()
                                        val isReferenced = activeIds.contains(file.name) ||
                                                activeIds.contains(file.nameWithoutExtension) ||
                                                activeCoverFileNames.contains(file.name) ||
                                                activePaths.contains(file.absolutePath) ||
                                                (canonical != null && activeCanonicalPaths.contains(canonical))
                                        if (!isReferenced) {
                                            val size = file.length()
                                            if (file.delete()) {
                                                count++
                                                freed += size
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        count to freed
                    }
                }
                refreshStorageMetrics()
                if (deletedCount > 0) {
                    _uiState.update {
                        it.copy(successMsg = "Cleaned $deletedCount orphaned covers (${formatBytes(freedBytes)} freed)")
                    }
                } else {
                    _uiState.update { it.copy(successMsg = "No orphaned covers found") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMsg = "Failed to clean orphan covers: ${e.message}") }
            } finally {
                _uiState.update { it.copy(isCleaningStorage = false) }
            }
        }
    }

    // ==================== BACKUP & RESTORE ====================

    fun setAutoBackupInterval(context: Context, hours: Int) {
        _uiState.update { it.copy(autoBackup = it.autoBackup.copy(intervalHours = hours)) }
        viewModelScope.launch {
            themePreferences.setAutoBackupInterval(hours)
            val dirUri = _uiState.value.autoBackup.dirUri
            if (hours <= 0) {
                scheduleAutoBackup(context, 0, ExistingPeriodicWorkPolicy.UPDATE)
            } else if (dirUri.isNotBlank()) {
                scheduleAutoBackup(context, hours, ExistingPeriodicWorkPolicy.UPDATE)
            }
        }
    }

    fun setAutoBackupDirUri(context: Context, uri: Uri) {
        val oldUriString = _uiState.value.autoBackup.dirUri
        val newUriString = uri.toString()

        if (uri.scheme == "content") {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            if (oldUriString.isNotBlank() && oldUriString != newUriString) {
                val oldUri = Uri.parse(oldUriString)
                if (oldUri.scheme == "content") {
                    runCatching {
                        context.contentResolver.releasePersistableUriPermission(oldUri, flags)
                    }
                }
            }
        }

        _uiState.update { it.copy(autoBackup = it.autoBackup.copy(dirUri = newUriString)) }
        viewModelScope.launch {
            themePreferences.setAutoBackupDirUri(newUriString)
            val interval = _uiState.value.autoBackup.intervalHours
            if (interval > 0 && newUriString.isNotBlank()) {
                scheduleAutoBackup(context, interval, ExistingPeriodicWorkPolicy.UPDATE)
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMsg = null, successMsg = null) }
    }

    fun exportBackup(context: Context, uri: Uri, options: BackupExportOptions = BackupExportOptions()) {
        _uiState.update {
            it.copy(
                isExporting = true,
                errorMsg = null,
                successMsg = null
            )
        }
        viewModelScope.launch {
            try {
                val exportedCount = BackupCoordinator.mutex.withLock {
                    var items = repository.getAll()
                    if (options.selectedTypes.isNotEmpty()) {
                        items = items.filter {
                            it.type.uppercase() in options.selectedTypes || it.format.uppercase() in options.selectedTypes
                        }
                    }
                    if (options.excludeAniList) {
                        val linkedIds = repository.getLinkedMediaIds("anilist")
                        items = items.filter { item ->
                            !linkedIds.contains(item.id) &&
                            item.anilistId == null &&
                            item.sourceUrl?.contains("anilist.co", ignoreCase = true) != true &&
                            item.coverImageUrl?.contains("anilist.co", ignoreCase = true) != true
                        }
                    }
                    BackupManager.export(context, uri, items, options.includeCovers, localCoversDir, coverCache)
                    items.size
                }
                refreshStorageMetrics()
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        successMsg = "Backup exported successfully ($exportedCount items)"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        errorMsg = "Export failed: ${e.message}"
                    )
                }
            }
        }
    }

    fun exportBackup(context: Context, uri: Uri, includeCovers: Boolean) {
        exportBackup(context, uri, BackupExportOptions(includeCovers = includeCovers))
    }

    fun importBackup(context: Context, uri: Uri) {
        _uiState.update {
            it.copy(
                isImporting = true,
                importedBackup = null,
                importError = null,
                errorMsg = null,
                successMsg = null,
            )
        }
        viewModelScope.launch {
            try {
                val imported = BackupManager.readZipContent(context, uri)

                _uiState.update {
                    it.copy(
                        isImporting = false,
                        importedBackup = imported,
                        importError = null,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        importedBackup = null,
                        importError = e.message ?: "Failed to read backup file",
                    )
                }
            }
        }
    }

    fun cancelImport() {
        val imported = _uiState.value.importedBackup
        if (imported != null) {
            BackupManager.cleanTempDir(imported.tempCoversDir)
        }
        _uiState.update { it.copy(importedBackup = null, importError = null) }
    }

    @androidx.annotation.VisibleForTesting
    internal fun setImportedBackupForTest(imported: ImportedBackup?) {
        _uiState.update { it.copy(importedBackup = imported) }
    }

    fun restoreBackup(restoreCovers: Boolean = true) {
        val imported = _uiState.value.importedBackup ?: return
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            try {
                BackupCoordinator.mutex.withLock {
                    withContext(ioDispatcher) {
                        val local = repository.getAll()
                        val mergeResult = BackupProcessor.merge(local, imported.items, imported.schemaVersion)

                        if (restoreCovers && !localCoversDir.exists()) localCoversDir.mkdirs()

                        val finalItems = mergeResult.mergedItems.map { mergedItem ->
                            val matchedImported = imported.items.firstOrNull {
                                it.id == mergedItem.id ||
                                (it.sourceUrl != null && it.sourceUrl == mergedItem.sourceUrl) ||
                                (it.title.trim().equals(mergedItem.title.trim(), ignoreCase = true) && it.type.equals(mergedItem.type, ignoreCase = true))
                            }
                            if (restoreCovers && matchedImported != null && mergeResult.coverIdsToRestore.contains(matchedImported.id)) {
                                val srcFile = File(imported.tempCoversDir, matchedImported.id)
                                if (srcFile.exists()) {
                                    val destFile = File(localCoversDir, mergedItem.id)
                                    srcFile.copyTo(destFile, overwrite = true)
                                    return@map mergedItem.copy(coverImagePath = destFile.absolutePath)
                                }
                            }
                            if (mergedItem.coverImagePath.isNotBlank() && !File(mergedItem.coverImagePath).exists()) {
                                mergedItem.copy(coverImagePath = "")
                            } else {
                                mergedItem
                            }
                        }

                        repository.upsertAll(finalItems)
                    }
                }
                refreshStorageMetrics()

                _uiState.update {
                    it.copy(
                        isImporting = false,
                        importedBackup = null,
                        successMsg = "Backup restored successfully"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        importedBackup = null,
                        errorMsg = "Restore failed: ${e.message}"
                    )
                }
            } finally {
                withContext(ioDispatcher) {
                    BackupManager.cleanTempDir(imported.tempCoversDir)
                }
            }
        }
    }

    fun executeOverwrite(restoreCovers: Boolean = true) {
        val imported = _uiState.value.importedBackup ?: return
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            try {
                BackupCoordinator.mutex.withLock {
                    withContext(ioDispatcher) {
                        coverDirectories().forEach { dir ->
                            if (dir.exists()) {
                                dir.deleteRecursively()
                            }
                        }
                        if (restoreCovers) {
                            localCoversDir.mkdirs()
                        }

                        val finalItems = imported.items.map { item ->
                            val srcFile = File(imported.tempCoversDir, item.id)
                            if (restoreCovers && srcFile.exists()) {
                                val destFile = File(localCoversDir, item.id)
                                srcFile.copyTo(destFile, overwrite = true)
                                item.copy(coverImagePath = destFile.absolutePath)
                            } else {
                                item.copy(coverImagePath = if (File(item.coverImagePath).exists()) item.coverImagePath else "")
                            }
                        }

                        repository.replaceAll(finalItems)
                    }
                }
                refreshStorageMetrics()

                _uiState.update {
                    it.copy(
                        isImporting = false,
                        importedBackup = null,
                        successMsg = "Backup restored successfully (database overwritten)"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        importedBackup = null,
                        errorMsg = "Overwrite failed: ${e.message}"
                    )
                }
            } finally {
                withContext(ioDispatcher) {
                    BackupManager.cleanTempDir(imported.tempCoversDir)
                }
            }
        }
    }

    // ==================== TRACKING & ANILIST SYNC ====================

    fun refreshTrackingState() {
        val store = tokenStore ?: return
        _uiState.update { current ->
            current.copy(
                tracking = current.tracking.copy(
                    isLoggedIn = store.isLoggedIn,
                    username = store.username,
                    avatarUrl = store.avatarUrl,
                    backgroundSyncEnabled = store.backgroundSyncEnabled,
                    strictAdultContent = !store.displayAdultContent,
                    trackOnAdd = store.trackOnAdd,
                    autoUpdateAfterReading = store.autoUpdateAfterReading,
                    autoUpdateOnMarkRead = store.autoUpdateOnMarkRead,
                    autoSyncProgressFromTrackers = store.autoSyncProgressFromTrackers
                )
            )
        }
    }

    fun setTrackOnAdd(enabled: Boolean) {
        tokenStore?.trackOnAdd = enabled
        refreshTrackingState()
    }

    fun setAutoUpdateAfterReading(enabled: Boolean) {
        tokenStore?.autoUpdateAfterReading = enabled
        refreshTrackingState()
    }

    fun setAutoUpdateOnMarkRead(option: String) {
        tokenStore?.autoUpdateOnMarkRead = option
        refreshTrackingState()
    }

    fun setAutoSyncProgressFromTrackers(enabled: Boolean) {
        tokenStore?.autoSyncProgressFromTrackers = enabled
        refreshTrackingState()
    }

    fun syncAniList() {
        val engine = syncEngine ?: return
        engine.launchSync()
    }

    fun logoutAniList() {
        tokenStore?.clearAuth()
        _uiState.update { current ->
            current.copy(
                tracking = current.tracking.copy(
                    isLoggedIn = false,
                    username = null,
                    avatarUrl = null,
                    isLoggingIn = false,
                    loginError = null,
                    syncCurrent = 0,
                    syncTotal = 0,
                    syncMessage = null,
                    syncError = null
                )
            )
        }
        refreshTrackingState()
    }

    fun loginWithToken(token: String) {
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) return

        val store = tokenStore
        val api = client
        if (store == null || api == null) {
            _uiState.update {
                it.copy(
                    tracking = it.tracking.copy(
                        isLoggingIn = false,
                        loginError = "AniList tracking is unavailable"
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    tracking = it.tracking.copy(
                        isLoggingIn = true,
                        loginError = null
                    )
                )
            }
            try {
                store.accessToken = cleanToken
                val viewer = withContext(ioDispatcher) {
                    api.getCurrentUser()
                }
                store.saveUser(
                    id = viewer.id,
                    name = viewer.name,
                    adult = viewer.options?.displayAdultContent ?: false,
                    scoreFmt = viewer.mediaListOptions?.scoreFormat
                )
                refreshTrackingState()
                _uiState.update {
                    it.copy(
                        tracking = it.tracking.copy(
                            isLoggingIn = false,
                            loginError = null
                        )
                    )
                }
            } catch (e: Exception) {
                store.clearAuth()
                refreshTrackingState()
                _uiState.update {
                    it.copy(
                        tracking = it.tracking.copy(
                            isLoggedIn = false,
                            isLoggingIn = false,
                            loginError = "Login failed: ${e.message}"
                        )
                    )
                }
            }
        }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        tokenStore?.backgroundSyncEnabled = enabled
        _uiState.update { it.copy(tracking = it.tracking.copy(backgroundSyncEnabled = enabled)) }
    }

    fun setStrictAdultContent(enabled: Boolean) {
        tokenStore?.displayAdultContent = !enabled
        _uiState.update { it.copy(tracking = it.tracking.copy(strictAdultContent = enabled)) }
    }

    fun setBlurAdultCovers(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setBlurAdultCovers(enabled)
        }
    }

    fun clearLoginError() {
        _uiState.update { it.copy(tracking = it.tracking.copy(loginError = null)) }
    }

    fun clearSyncError() {
        _uiState.update { it.copy(tracking = it.tracking.copy(syncError = null)) }
    }
}
