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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.domain.model.TypeConfig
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
    val availableTypes: List<String> = DEFAULT_BACKUP_TYPES,
) {
    val allSelected: Boolean
        get() = availableTypes.isNotEmpty() && selectedTypes.containsAll(availableTypes)

    val canCreate: Boolean
        get() = selectedTypes.any { it in availableTypes }

    fun toggleAll(selectAll: Boolean): CreateBackupState = copy(
        selectedTypes = if (selectAll) availableTypes.toSet() else emptySet()
    )

    fun toggleType(type: String, checked: Boolean): CreateBackupState = copy(
        selectedTypes = if (checked) selectedTypes + type else selectedTypes - type
    )

    fun withAvailableTypes(
        types: List<String>,
        selectNewByDefault: Boolean = allSelected,
    ): CreateBackupState {
        val normalized = types.distinct()
        if (normalized.isEmpty() || normalized == availableTypes) return this
        val added = normalized.filter { it !in availableTypes }
        val newSelected = if (selectNewByDefault) {
            (selectedTypes + added).intersect(normalized.toSet())
        } else {
            selectedTypes.intersect(normalized.toSet())
        }
        return copy(availableTypes = normalized, selectedTypes = newSelected)
    }

    fun toBackupExportOptions(): BackupExportOptions = BackupExportOptions(
        includeCovers = includeCovers,
        excludeAniList = excludeAniList,
        selectedTypes = if (allSelected) emptySet() else selectedTypes,
    )

    companion object {
        val Saver: Saver<CreateBackupState, List<Any>> = Saver(
            save = { listOf(it.includeCovers, it.excludeAniList, it.selectedTypes.toList(), it.availableTypes) },
            restore = { saved ->
                CreateBackupState(
                    includeCovers = saved[0] as Boolean,
                    excludeAniList = saved[1] as Boolean,
                    selectedTypes = (saved[2] as? List<*>)?.filterIsInstance<String>()?.toSet().orEmpty(),
                    availableTypes = (saved.getOrNull(3) as? List<*>)?.filterIsInstance<String>() ?: DEFAULT_BACKUP_TYPES,
                )
            }
        )
    }
}

private fun formatBackupTypeLabel(typeId: String): String =
    if (typeId == "TV") "TV" else typeId.lowercase().replaceFirstChar { it.uppercase() }

/**
 * Full-screen backup configuration flow ported 1:1 from Komikku's `CreateBackupScreen`.
 */
@Composable
fun CreateBackupScreen(
    onBack: () -> Unit,
    onCreateBackup: (Uri, BackupExportOptions) -> Unit,
    modifier: Modifier = Modifier,
    availableTypes: List<TypeConfig> = emptyList(),
) {
    val context = LocalContext.current
    val typeOptions = remember(availableTypes) {
        val labelsById = linkedMapOf<String, String>()
        DEFAULT_BACKUP_TYPES.forEach { id ->
            labelsById[id] = formatBackupTypeLabel(id)
        }
        availableTypes.forEach { typeConfig ->
            val id = typeConfig.id.uppercase()
            if (id !in labelsById || typeConfig.name.isNotBlank()) {
                labelsById[id] = typeConfig.name.ifBlank { formatBackupTypeLabel(id) }
            }
        }
        labelsById.entries.map { it.key to it.value }
    }
    val typeIds = remember(typeOptions) { typeOptions.map { it.first } }
    var state by rememberSaveable(stateSaver = CreateBackupState.Saver) {
        mutableStateOf(CreateBackupState())
    }
    var hasReceivedDbTypes by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(availableTypes, typeIds) {
        if (availableTypes.isNotEmpty() && !hasReceivedDbTypes) {
            hasReceivedDbTypes = true
            state = state.withAvailableTypes(typeIds, selectNewByDefault = state.selectedTypes.isNotEmpty())
        } else {
            state = state.withAvailableTypes(typeIds)
        }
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
                    typeOptions.forEach { (typeId, label) ->
                        LabeledCheckbox(
                            label = label,
                            checked = typeId in state.selectedTypes,
                            onCheckedChange = { checked -> state = state.toggleType(typeId, checked) },
                        )
                    }
                }
            }
        }
    }
}
