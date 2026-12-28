@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.settings

import android.content.ActivityNotFoundException
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import app.lazydex.backup.BackupManager
import app.lazydex.ui.settings.components.ListPreferenceWidget
import app.lazydex.util.formatRelativeTime
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MultiChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.komikkuTopAppBarColors
import app.lazydex.ui.settings.components.InfoWidget
import app.lazydex.ui.settings.components.LocalHighlightKey
import app.lazydex.ui.settings.components.PreferenceGroupHeader
import app.lazydex.ui.settings.components.StorageInfo
import app.lazydex.ui.settings.components.TextPreferenceWidget
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

internal object DataAndStoragePreferenceKeys {
    const val STORAGE_LOCATION = "Storage location"
    const val AUTO_BACKUP_INTERVAL = "Automatic backup frequency"
    const val STORAGE_USAGE_GROUP = "Storage usage"
}

private val SAF_VOLUME_ID_REGEX = Regex("""^[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}$""")

internal fun formatTreeDocumentId(docId: String): String {
    val colonIndex = docId.indexOf(':')
    if (colonIndex <= 0) return docId
    val prefix = docId.substring(0, colonIndex)
    val rawRel = docId.substring(colonIndex + 1)
    val rel = rawRel.trimStart('/')
    return when {
        prefix == "raw" && rawRel.startsWith('/') -> rawRel
        prefix == "primary" -> if (rel.isEmpty()) "/storage/emulated/0" else "/storage/emulated/0/$rel"
        prefix == "home" -> if (rel.isEmpty()) "/storage/emulated/0/Documents" else "/storage/emulated/0/Documents/$rel"
        SAF_VOLUME_ID_REGEX.matches(prefix) -> if (rel.isEmpty()) "/storage/$prefix" else "/storage/$prefix/$rel"
        else -> docId
    }
}

private val AUTO_BACKUP_INTERVAL_ENTRIES: Map<Int, String> = linkedMapOf(
    0 to "Off",
    1 to "Every 1 hour",
    3 to "Every 3 hours",
    6 to "Every 6 hours",
    12 to "Every 12 hours",
    24 to "Daily",
    48 to "Every 2 days",
    168 to "Weekly",
)

internal fun formatBackupLocationSubtitle(uriString: String): String {
    if (uriString.isBlank()) return "No location set"
    val uri = Uri.parse(uriString)
    return when (uri.scheme) {
        "file" -> uri.path?.takeIf { it.isNotBlank() } ?: "No location set"
        "content" -> runCatching {
            formatTreeDocumentId(DocumentsContract.getTreeDocumentId(uri))
        }.getOrElse { uri.lastPathSegment ?: uriString }
        else -> uriString
    }
}

internal fun formatAutoBackupInfoText(lastBackupTimestamp: Long): String {
    val relative = formatRelativeTime(lastBackupTimestamp.takeIf { it > 0L }) ?: "Never"
    return "You should keep copies of backups in other places as well. Backups may contain sensitive data; be careful if sharing.\n\nLast automatically backed up: $relative"
}

internal fun formatCacheSubtitle(
    stats: StorageStats,
    isLoading: Boolean,
): String = when {
    isLoading -> "Calculating…"
    stats.cacheBytes <= 0L -> "No temporary cache used (0 B)"
    else -> "Free space from transient image & network cache (${formatBytes(stats.cacheBytes)})"
}

internal fun formatCoversSubtitle(
    stats: StorageStats,
    isLoading: Boolean,
): String = when {
    isLoading -> "Calculating…"
    stats.coversBytes <= 0L -> "No local covers stored (0 B)"
    else -> "Delete cached covers no longer linked to any library item (${formatBytes(stats.coversBytes)} cover storage)"
}

internal fun launchBackupDocumentPicker(
    launch: () -> Unit,
    onPickerUnavailable: () -> Unit,
) {
    try {
        launch()
    } catch (_: ActivityNotFoundException) {
        onPickerUnavailable()
    }
}

@Composable
fun DataAndStorageScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    highlightKey: String? = null,
    onNavigateToCreateBackup: () -> Unit = {},
    onNavigateToRestoreBackup: (Uri) -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val isBusy = state.isExporting || state.isImporting || state.isCleaningStorage
    var showCleanOrphansDialog by rememberSaveable { mutableStateOf(false) }

    // Launcher for picking persistent auto-backup storage folder (SAF OpenDocumentTree)
    val storageLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.setAutoBackupDirUri(context, uri)
            }
        }
    )

    // Launcher for importing database (SAF OpenDocument)
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                onNavigateToRestoreBackup(uri)
            }
        }
    )

    // Clear message before suspending showSnackbar so navigation cannot replay stale messages
    LaunchedEffect(state.successMsg, state.errorMsg) {
        val success = state.successMsg
        val error = state.errorMsg
        if (success != null || error != null) {
            viewModel.clearMessages()
            if (success != null) {
                snackbarHostState.showSnackbar(
                    message = success,
                    duration = SnackbarDuration.Short,
                )
            } else if (error != null) {
                snackbarHostState.showSnackbar(
                    message = error,
                    duration = SnackbarDuration.Long,
                )
            }
        }
    }

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            TopAppBar(
                title = {
                    Text(
                        text = "Data and storage",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back"
                        )
                    }
                },
                colors = komikkuTopAppBarColors(),
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = modifier
    ) { innerPadding ->
        CompositionLocalProvider(LocalHighlightKey provides highlightKey) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                // ==================== STORAGE LOCATION (Komikku 1:1 order) ====================
                TextPreferenceWidget(
                    title = DataAndStoragePreferenceKeys.STORAGE_LOCATION,
                    subtitle = formatBackupLocationSubtitle(state.autoBackup.dirUri),
                    enabled = !isBusy,
                    onClick = {
                        launchBackupDocumentPicker(
                            launch = { storageLocationLauncher.launch(null) },
                            onPickerUnavailable = {
                                val fallbackDir = BackupManager.defaultFallbackBaseDir(context)
                                if (!fallbackDir.exists()) fallbackDir.mkdirs()
                                val fallbackUri = Uri.fromFile(fallbackDir)
                                viewModel.setAutoBackupDirUri(context, fallbackUri)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = "Using default directory: ${fallbackDir.absolutePath}",
                                        duration = SnackbarDuration.Short,
                                    )
                                }
                            },
                        )
                    }
                )

                InfoWidget(
                    text = "Used for automatic backups."
                )

                // ==================== BACKUP & RESTORE (Komikku 1:1 order) ====================
                PreferenceGroupHeader(title = "Backup and restore")

                MultiChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(intrinsicSize = IntrinsicSize.Min)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    SegmentedButton(
                        modifier = Modifier.fillMaxHeight(),
                        checked = false,
                        enabled = !isBusy,
                        onCheckedChange = { onNavigateToCreateBackup() },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) {
                        Text(
                            text = "Create backup",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    SegmentedButton(
                        modifier = Modifier.fillMaxHeight(),
                        checked = false,
                        enabled = !isBusy,
                        onCheckedChange = {
                            launchBackupDocumentPicker(
                                launch = { importLauncher.launch(arrayOf("*/*")) },
                                onPickerUnavailable = {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            message = "Unable to open file picker",
                                            duration = SnackbarDuration.Long,
                                        )
                                    }
                                },
                            )
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) {
                        Text(
                            text = "Restore backup",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (isBusy) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                ListPreferenceWidget(
                    title = DataAndStoragePreferenceKeys.AUTO_BACKUP_INTERVAL,
                    value = state.autoBackup.intervalHours,
                    entries = AUTO_BACKUP_INTERVAL_ENTRIES,
                    onValueChange = { hours ->
                        viewModel.setAutoBackupInterval(context, hours)
                    },
                    enabled = !isBusy,
                )

                InfoWidget(
                    text = formatAutoBackupInfoText(state.autoBackup.lastBackupTimestamp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // ==================== STORAGE SECTION ====================
                PreferenceGroupHeader(title = DataAndStoragePreferenceKeys.STORAGE_USAGE_GROUP)

                StorageInfo(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )

                TextPreferenceWidget(
                    title = "Clear temporary cache",
                    subtitle = formatCacheSubtitle(state.storageStats, state.isLoadingStorageStats),
                    icon = Icons.Default.CleaningServices,
                    enabled = !isBusy,
                    onClick = { viewModel.clearTemporaryCache() }
                )

                TextPreferenceWidget(
                    title = "Clean orphaned covers",
                    subtitle = formatCoversSubtitle(state.storageStats, state.isLoadingStorageStats),
                    icon = Icons.Default.DeleteSweep,
                    enabled = !isBusy,
                    onClick = { showCleanOrphansDialog = true }
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showCleanOrphansDialog) {
        AlertDialog(
            onDismissRequest = { showCleanOrphansDialog = false },
            title = { Text("Clean orphaned covers?") },
            text = { Text("This permanently deletes local cover files not linked to any item in your library.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCleanOrphansDialog = false
                        viewModel.cleanOrphanCovers()
                    }
                ) {
                    Text("Clean", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCleanOrphansDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
