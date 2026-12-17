package app.lazydex.ui.details.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import app.lazydex.ui.components.WheelNumberPicker
import app.lazydex.ui.components.WheelTextPicker
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.UserStatus
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackClassificationSelector(
    currentType: MediaType,
    currentTypeId: String = currentType.name,
    availableTypes: List<TypeConfig> = emptyList(),
    currentFormatId: String?,
    currentIsAdult: Boolean,
    currentVolumesEnabled: Boolean,
    repeatCount: Int = 0,
    initialFormats: List<TypeConfig>,
    observeFormatsForType: (String) -> Flow<List<TypeConfig>>,
    onConfirmed: (mediaType: MediaType, formatId: String?, isAdult: Boolean, volumesEnabled: Boolean, repeatCount: Int) -> Unit = { _, _, _, _, _ -> },
    onConfirmedWithTypeId: ((typeId: String, mediaType: MediaType, formatId: String?, isAdult: Boolean, volumesEnabled: Boolean, repeatCount: Int) -> Unit)? = null,
    onDismissRequest: () -> Unit,
) {
    var selectedTypeId by remember { mutableStateOf(currentTypeId) }
    var selectedType by remember { mutableStateOf(currentType) }
    var selectedFormatId by remember { mutableStateOf(currentFormatId) }
    var isAdult by remember { mutableStateOf(currentIsAdult) }
    var volumesEnabled by remember { mutableStateOf(currentVolumesEnabled) }
    var count by remember { mutableIntStateOf(repeatCount.coerceAtLeast(0)) }
    val scrollState = rememberScrollState()
    val isBuiltInSelected = MediaType.fromString(selectedTypeId) != null
    val repeatLabel = when {
        !isBuiltInSelected -> "Repeats"
        selectedType == MediaType.ANIME || selectedType == MediaType.TV || selectedType == MediaType.MOVIE -> "Rewatches"
        selectedType == MediaType.GAME -> "Replays"
        else -> "Rereads"
    }

    val availableFormats by remember(selectedTypeId) {
        observeFormatsForType(selectedTypeId)
    }.collectAsState(initial = if (selectedTypeId == currentTypeId) initialFormats else emptyList())

    val selectableTypes = remember(availableTypes, selectedTypeId) {
        val base = if (availableTypes.isNotEmpty()) {
            availableTypes
        } else {
            MediaType.entries.map { TypeConfig(id = it.name, name = it.displayName) }
        }
        if (base.any { it.id.equals(selectedTypeId, ignoreCase = true) }) {
            base
        } else {
            base + TypeConfig(id = selectedTypeId, name = selectedTypeId)
        }
    }
    val selectedTypeName = selectableTypes.firstOrNull { it.id.equals(selectedTypeId, ignoreCase = true) }?.name
        ?: selectedType.displayName

    BaseSelector(
        title = "Type & Format",
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Media Type",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    selectableTypes.forEach { tConfig ->
                        val isSelected = selectedTypeId.equals(tConfig.id, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (!isSelected) {
                                    selectedTypeId = tConfig.id
                                    selectedType = MediaType.fromString(tConfig.id) ?: MediaType.NOVEL
                                    selectedFormatId = null
                                }
                            },
                            label = { Text(tConfig.name) },
                        )
                    }
                }

                if (availableFormats.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Text(
                        text = "Format / Origin",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip(
                            selected = selectedFormatId == null,
                            onClick = { selectedFormatId = null },
                            label = { Text("Standard ($selectedTypeName)") },
                        )
                        availableFormats.forEach { format ->
                            FilterChip(
                                selected = selectedFormatId == format.id,
                                onClick = { selectedFormatId = format.id },
                                label = { Text(format.name) },
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { isAdult = !isAdult }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "18+ Adult Content",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Apply adult cover blur and content filters",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isAdult,
                        onCheckedChange = { isAdult = it },
                    )
                }

                if (isBuiltInSelected && (selectedType == MediaType.MANGA || selectedType == MediaType.NOVEL)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { volumesEnabled = !volumesEnabled }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Track Volumes",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Show secondary volume counter in progress",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = volumesEnabled,
                            onCheckedChange = { volumesEnabled = it },
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = repeatLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Completed repeat cycles",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalIconButton(
                            onClick = { count = (count - 1).coerceAtLeast(0) },
                        ) {
                            Icon(imageVector = Icons.Default.Remove, contentDescription = "Decrease repeat")
                        }

                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )

                        FilledTonalIconButton(
                            onClick = { count += 1 },
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Increase repeat")
                        }
                    }
                }
            }
        },
        onConfirm = {
            onConfirmedWithTypeId?.invoke(selectedTypeId, selectedType, selectedFormatId, isAdult, volumesEnabled, count)
                ?: onConfirmed(selectedType, selectedFormatId, isAdult, volumesEnabled, count)
            onDismissRequest()
        },
        onDismissRequest = onDismissRequest,
    )
}

@Composable
fun TrackStatusSelector(
    currentStatus: UserStatus,
    mediaType: MediaType = MediaType.NOVEL,
    onStatusSelected: (UserStatus) -> Unit,
    onDismissRequest: () -> Unit
) {
    var selected by remember { mutableStateOf(currentStatus) }
    val availableStatuses = remember { UserStatus.entries }

    BaseSelector(
        title = "Status",
        content = {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(availableStatuses) { status ->
                    val isSelected = status == selected

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selected = status }
                            .padding(vertical = 12.dp, horizontal = 8.dp)
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { selected = status }
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = status.displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        onConfirm = {
            onStatusSelected(selected)
            onDismissRequest()
        },
        onDismissRequest = onDismissRequest
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackProgressSelector(
    title: String,
    currentProgress: Int,
    total: Int?,
    hasSecondaryProgress: Boolean = false,
    secondaryUnitName: String? = null,
    currentVolume: Double = 0.0,
    totalVolumes: Double? = null,
    onConfirmed: (progress: Int, total: Int?, volume: Double, totalVolumes: Double?) -> Unit,
    onDismissRequest: () -> Unit
) {
    var progress by remember { mutableIntStateOf(currentProgress.coerceAtLeast(0)) }
    var totalTextValue by remember { mutableStateOf(total?.toString() ?: "") }

    var volume by remember { mutableDoubleStateOf(currentVolume.coerceAtLeast(0.0)) }
    var volumeTextValue by remember {
        mutableStateOf(if (volume % 1.0 == 0.0) volume.toInt().toString() else volume.toString())
    }
    var totalVolumesTextValue by remember {
        mutableStateOf(totalVolumes?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "")
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val scrollState = rememberScrollState()

    val unitName = secondaryUnitName ?: "Volume"
    val parsedTotalVol = totalVolumesTextValue.trim().toDoubleOrNull()
    val displayVol = if (volume % 1.0 == 0.0) volume.toInt().toString() else volume.toString()
    val displayTotalVol = parsedTotalVol?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }

    BaseSelector(
        title = title,
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hasSecondaryProgress) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                    ) {
                        val primaryLabel = if (title.contains("Episode", ignoreCase = true)) "Episodes" else "Chapters"
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text(primaryLabel)
                        }
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text("${unitName}s")
                        }
                    }
                }

                if (selectedTab == 0 || !hasSecondaryProgress) {
                    // --- 1. PRIMARY PROGRESS (KOMIKKU WHEEL NUMBER PICKER) ---
                    val parsedTotal = totalTextValue.trim().toIntOrNull()?.takeIf { it > 0 }
                    val maxProgress = parsedTotal ?: maxOf(currentProgress + 500, 1000)
                    val progressItems = remember(maxProgress) { (0..maxProgress).toList() }

                    WheelNumberPicker(
                        items = progressItems,
                        startIndex = progress.coerceIn(0, maxProgress),
                        size = DpSize(280.dp, 56.dp),
                        itemWidth = 64.dp,
                        onSelectionChanged = { progress = it },
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = totalTextValue,
                        onValueChange = { input ->
                            totalTextValue = input.filter { it.isDigit() }
                        },
                        label = { Text("Total", maxLines = 1) },
                        placeholder = { Text("Unknown") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    // --- 2. SECONDARY VOLUME PROGRESS ---
                    Text(
                        text = if (displayTotalVol != null) "$displayVol / $displayTotalVol" else displayVol,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val next = (volume - 5.0).coerceAtLeast(0.0)
                                volume = next
                                volumeTextValue = if (next % 1.0 == 0.0) next.toInt().toString() else next.toString()
                            }
                        ) {
                            Text("-5")
                        }

                        FilledTonalIconButton(
                            onClick = {
                                val next = (volume - 1.0).coerceAtLeast(0.0)
                                volume = next
                                volumeTextValue = if (next % 1.0 == 0.0) next.toInt().toString() else next.toString()
                            }
                        ) {
                            Icon(imageVector = Icons.Default.Remove, contentDescription = "Decrease 1 $unitName")
                        }

                        FilledTonalIconButton(
                            onClick = {
                                val max = parsedTotalVol ?: Double.MAX_VALUE
                                val next = (volume + 1.0).coerceAtMost(max)
                                volume = next
                                volumeTextValue = if (next % 1.0 == 0.0) next.toInt().toString() else next.toString()
                            }
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Increase 1 $unitName")
                        }

                        FilledTonalButton(
                            onClick = {
                                val max = parsedTotalVol ?: Double.MAX_VALUE
                                val next = (volume + 5.0).coerceAtMost(max)
                                volume = next
                                volumeTextValue = if (next % 1.0 == 0.0) next.toInt().toString() else next.toString()
                            }
                        ) {
                            Text("+5")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = volumeTextValue,
                            onValueChange = { input ->
                                val filtered = input.filter { it.isDigit() || it == '.' }
                                val parsed = filtered.toDoubleOrNull()
                                if (parsed != null) {
                                    val max = parsedTotalVol ?: Double.MAX_VALUE
                                    val clamped = parsed.coerceIn(0.0, max)
                                    volume = clamped
                                    volumeTextValue = if (parsed > max) {
                                        if (clamped % 1.0 == 0.0) clamped.toInt().toString() else clamped.toString()
                                    } else {
                                        filtered
                                    }
                                } else {
                                    volumeTextValue = filtered
                                }
                            },
                            label = { Text(unitName, maxLines = 1) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = totalVolumesTextValue,
                            onValueChange = { input ->
                                val filtered = input.filter { it.isDigit() || it == '.' }
                                totalVolumesTextValue = filtered
                            },
                            label = { Text("Total", maxLines = 1) },
                            placeholder = { Text("—") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

            }
        },
        onConfirm = {
            val finalTotal = totalTextValue.trim().toIntOrNull()
            val finalTotalVolumes = totalVolumesTextValue.trim().toDoubleOrNull()
            val clampedProgress = finalTotal?.takeIf { it > 0 }?.let { progress.coerceIn(0, it) } ?: progress
            onConfirmed(
                clampedProgress,
                finalTotal,
                volume,
                finalTotalVolumes,
            )
            onDismissRequest()
        },
        onDismissRequest = onDismissRequest
    )
}

private val SCORE_WHEEL_ITEMS: List<String> by lazy {
    listOf("No Rating") + (10..50).map { String.format(Locale.US, "%.1f ★", it / 10.0) }
}

internal fun scoreToWheelIndex(score: Double?): Int =
    if (score == null || score <= 0.0) 0
    else (score * 10.0).roundToInt().coerceIn(10, 50) - 9

internal fun wheelIndexToScore(index: Int): Double? =
    if (index <= 0) null else (index + 9).coerceIn(10, 50) / 10.0

@Composable
fun TrackScoreSelector(
    currentScore: Double?,
    onScoreConfirmed: (Double?) -> Unit,
    onDismissRequest: () -> Unit
) {
    var selectedIndex by remember { mutableIntStateOf(scoreToWheelIndex(currentScore)) }

    BaseSelector(
        title = "Score",
        content = {
            WheelTextPicker(
                items = SCORE_WHEEL_ITEMS,
                modifier = Modifier.align(Alignment.Center),
                startIndex = selectedIndex,
                size = DpSize(280.dp, 56.dp),
                itemWidth = 96.dp,
                onSelectionChanged = { selectedIndex = it },
            )
        },
        onConfirm = {
            onScoreConfirmed(wheelIndexToScore(selectedIndex))
            onDismissRequest()
        },
        onDismissRequest = onDismissRequest
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackDateSelector(
    title: String,
    initialDateMillis: Long?,
    onDateConfirmed: (Long?) -> Unit,
    onDismissRequest: () -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDateMillis ?: System.currentTimeMillis()
    )

    DatePickerDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(
                onClick = {
                    onDateConfirmed(datePickerState.selectedDateMillis)
                    onDismissRequest()
                }
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (initialDateMillis != null) {
                    TextButton(
                        onClick = {
                            onDateConfirmed(null)
                            onDismissRequest()
                        }
                    ) {
                        Text("Remove")
                    }
                }
                TextButton(onClick = onDismissRequest) {
                    Text("Cancel")
                }
            }
        }
    ) {
        DatePicker(
            state = datePickerState,
            title = {
                Text(
                    text = title,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        )
    }
}

@Composable
fun BaseSelector(
    title: String,
    content: @Composable BoxScope.() -> Unit,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    thirdButton: @Composable (RowScope.() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                content = content
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("OK")
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (thirdButton != null) {
                    thirdButton()
                    Spacer(modifier = Modifier.width(8.dp))
                }
                TextButton(onClick = onDismissRequest) {
                    Text("Cancel")
                }
            }
        }
    )
}

