@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.settings

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.ui.components.LabeledCheckbox
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.LazyColumnWithAction
import app.lazydex.ui.components.SectionCard
import app.lazydex.ui.components.komikkuTopAppBarColors
import androidx.compose.foundation.layout.padding

internal val DEFAULT_BACKUP_TYPES = listOf("NOVEL", "MANGA", "ANIME", "GAME", "MOVIE", "TV")

@Immutable
internal data class CreateBackupState(
    val includeCovers: Boolean = true,
    val excludeAniList: Boolean = false,
    val selectedTypes: Set<String> = DEFAULT_BACKUP_TYPES.toSet(),
) {
    val allSelected: Boolean
        get() = selectedTypes.containsAll(DEFAULT_BACKUP_TYPES)

    val canCreate: Boolean
        get() = selectedTypes.isNotEmpty()

    fun toggleAll(selectAll: Boolean): CreateBackupState = copy(
        selectedTypes = if (selectAll) DEFAULT_BACKUP_TYPES.toSet() else emptySet()
    )

    fun toggleType(type: String, checked: Boolean): CreateBackupState = copy(
        selectedTypes = if (checked) selectedTypes + type else selectedTypes - type
    )

    fun toBackupExportOptions(): BackupExportOptions = BackupExportOptions(
        includeCovers = includeCovers,
        excludeAniList = excludeAniList,
        selectedTypes = if (allSelected) emptySet() else selectedTypes,
    )

    companion object {
        val Saver: Saver<CreateBackupState, List<Any>> = Saver(
            save = { listOf(it.includeCovers, it.excludeAniList, it.selectedTypes.toList()) },
            restore = { saved ->
                @Suppress("UNCHECKED_CAST")
                CreateBackupState(
                    includeCovers = saved[0] as Boolean,
                    excludeAniList = saved[1] as Boolean,
                    selectedTypes = (saved[2] as List<String>).toSet(),
                )
            }
        )
    }
}

/**
 * Full-screen backup configuration flow ported 1:1 from Komikku's `CreateBackupScreen`.
 */
@Composable
fun CreateBackupScreen(
    onBack: () -> Unit,
    onCreateBackup: (Uri, BackupExportOptions) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var state by rememberSaveable(stateSaver = CreateBackupState.Saver) {
        mutableStateOf(CreateBackupState())
    }

    val chooseBackupUri = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        onResult = { uri ->
            if (uri != null) {
                onCreateBackup(uri, state.toBackupExportOptions())
                onBack()
            }
        }
    )

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            TopAppBar(
                title = {
                    Text(
                        text = "Create backup",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            actionLabel = "Create",
            actionEnabled = state.canCreate,
            onClickAction = {
                try {
                    chooseBackupUri.launch("backup_${System.currentTimeMillis()}.lazydex")
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, "Unable to open file picker", Toast.LENGTH_LONG).show()
                }
            },
        ) {
            item {
                SectionCard(title = "Options") {
                    LabeledCheckbox(
                        label = "Include local cover images",
                        subtitle = "Packages covers into backup file",
                        checked = state.includeCovers,
                        onCheckedChange = { state = state.copy(includeCovers = it) },
                    )
                    LabeledCheckbox(
                        label = "Exclude AniList synced items",
                        subtitle = "Keeps only pure local media (e.g. novels)",
                        checked = state.excludeAniList,
                        onCheckedChange = { state = state.copy(excludeAniList = it) },
                    )
                }
            }

            item {
                SectionCard(title = "Media types") {
                    LabeledCheckbox(
                        label = "All media types",
                        checked = state.allSelected,
                        onCheckedChange = { state = state.toggleAll(it) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DEFAULT_BACKUP_TYPES.forEach { type ->
                        val label = if (type == "TV") "TV" else type.lowercase().replaceFirstChar { it.uppercase() }
                        LabeledCheckbox(
                            label = label,
                            checked = type in state.selectedTypes,
                            onCheckedChange = { checked -> state = state.toggleType(type, checked) },
                        )
                    }
                }
            }
        }
    }
}
