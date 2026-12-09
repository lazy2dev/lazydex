@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.LabeledCheckbox
import app.lazydex.ui.components.komikkuTopAppBarColors
import app.lazydex.ui.components.LazyColumnWithAction
import app.lazydex.ui.components.SectionCard

@Immutable
internal data class RestoreBackupOptionsState(
    val restoreEntries: Boolean = true,
    val restoreCovers: Boolean = true,
    val overwriteExisting: Boolean = false,
) {
    val canRestore: Boolean
        get() = restoreEntries

    companion object {
        val Saver: Saver<RestoreBackupOptionsState, List<Boolean>> = Saver(
            save = { listOf(it.restoreEntries, it.restoreCovers, it.overwriteExisting) },
            restore = { saved ->
                RestoreBackupOptionsState(
                    restoreEntries = saved[0],
                    restoreCovers = saved[1],
                    overwriteExisting = saved[2],
                )
            },
        )
    }
}

/**
 * Full-screen backup validation & restore configuration flow ported 1:1 from Komikku's `RestoreBackupScreen`.
 */
@Composable
fun RestoreBackupScreen(
    uriString: String,
    onBack: () -> Unit,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var options by rememberSaveable(stateSaver = RestoreBackupOptionsState.Saver) {
        mutableStateOf(RestoreBackupOptionsState())
    }

    LaunchedEffect(uriString) {
        viewModel.importBackup(context, uriString.toUri())
    }

    val handleBack: () -> Unit = {
        viewModel.cancelImport()
        onBack()
    }

    BackHandler(onBack = handleBack)

    val imported = uiState.importedBackup
    val hasCovers = remember(imported) {
        imported?.tempCoversDir?.listFiles()?.isNotEmpty() == true
    }
    val canRestore = !uiState.isImporting && imported != null && uiState.importError == null && options.canRestore

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            TopAppBar(
                title = {
                    Text(
                        text = "Restore backup",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = handleBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back",
                        )
                    }
                },
                colors = komikkuTopAppBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
        modifier = modifier,
    ) { innerPadding ->
        LazyColumnWithAction(
            contentPadding = innerPadding,
            actionLabel = "Restore",
            actionEnabled = canRestore,
            onClickAction = {
                val effectiveCovers = options.restoreCovers && hasCovers
                if (options.overwriteExisting) {
                    viewModel.executeOverwrite(restoreCovers = effectiveCovers)
                } else {
                    viewModel.restoreBackup(restoreCovers = effectiveCovers)
                }
                onBack()
            },
        ) {
            if (uiState.isImporting && imported == null && uiState.importError == null) {
                item {
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = "Validating backup…",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            if (imported != null) {
                item {
                    SectionCard(title = "Backup summary") {
                        Text(
                            text = "${imported.items.size} media items • Schema v${imported.schemaVersion}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (hasCovers) {
                                "Local cover images included"
                            } else {
                                "No local cover images in backup"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }

                item {
                    SectionCard(title = "Restore options") {
                        LabeledCheckbox(
                            label = "Library entries",
                            subtitle = "Restore media items, progress, and notes",
                            checked = options.restoreEntries,
                            onCheckedChange = { options = options.copy(restoreEntries = it) },
                        )
                        LabeledCheckbox(
                            label = "Cover images",
                            subtitle = if (hasCovers) {
                                "Restore packaged local cover artwork"
                            } else {
                                "No cover images available in this backup"
                            },
                            checked = options.restoreCovers && hasCovers,
                            enabled = hasCovers,
                            onCheckedChange = { options = options.copy(restoreCovers = it) },
                        )
                        LabeledCheckbox(
                            label = "Overwrite existing library",
                            subtitle = if (options.overwriteExisting) {
                                "Clean overwrite: replaces your entire current library"
                            } else {
                                "Merge: combines backup with current library, protecting newer progress"
                            },
                            checked = options.overwriteExisting,
                            onCheckedChange = { options = options.copy(overwriteExisting = it) },
                        )
                    }
                }
            }

            val errorMessage = uiState.importError
            if (errorMessage != null) {
                item {
                    SectionCard {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val msg = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    appendLine("Invalid backup file")
                                }
                                appendLine(uriString)
                                appendLine()
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    appendLine("Error")
                                }
                                append(errorMessage)
                            }
                            SelectionContainer {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
