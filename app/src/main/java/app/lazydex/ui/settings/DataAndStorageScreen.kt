@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.settings

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MultiChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val isBusy = state.isExporting || state.isImporting || state.isCleaningStorage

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

                InfoWidget(
                    text = "You should keep copies of backups in other places as well. Backups may contain sensitive data; be careful if sharing."
                )

                Spacer(modifier = Modifier.height(8.dp))

                // ==================== STORAGE SECTION ====================
                PreferenceGroupHeader(title = "Storage space")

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
                    onClick = { viewModel.cleanOrphanCovers() }
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
