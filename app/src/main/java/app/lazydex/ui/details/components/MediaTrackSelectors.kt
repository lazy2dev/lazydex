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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import app.lazydex.ui.components.StatusSelectorList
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.UserStatus
import app.lazydex.domain.model.isBuiltInTypeId
import app.lazydex.ui.components.normalizeCountryBadge
import app.lazydex.util.pluralizeUnit
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import kotlin.math.roundToInt

private val BUILT_IN_COUNTRY_OPTIONS: List<Pair<String?, String>> = listOf(
    null to "Unknown",
    "JP" to "JP",
    "KR" to "KR",
    "CN" to "CN",
    "TW" to "TW",
)

internal fun buildCountryOriginOptions(currentCountry: String?): List<Pair<String?, String>> {
    val normalized = normalizeCountryBadge(currentCountry)
    return if (normalized != null && BUILT_IN_COUNTRY_OPTIONS.none { it.first == normalized }) {
        BUILT_IN_COUNTRY_OPTIONS + (normalized to normalized)
    } else {
        BUILT_IN_COUNTRY_OPTIONS
    }
}

internal fun filterSelectableFormats(
    typeId: String,
    typeName: String,
    mediaType: MediaType,
    formats: List<TypeConfig>,
): List<TypeConfig> {
    val isBuiltInManga = isBuiltInTypeId(typeId) && mediaType == MediaType.MANGA
    return formats.filterNot { format ->
        format.id.equals(typeId, ignoreCase = true) ||
            format.name.equals(typeName, ignoreCase = true) ||
            (isBuiltInManga && format.id.uppercase(Locale.ROOT) in setOf("MANGA", "MANHWA", "MANHUA"))
    }
}

internal fun normalizeInitialFormatId(
    typeId: String,
    typeName: String,
    mediaType: MediaType,
    formatId: String?,
): String? {
    val trimmed = formatId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val upper = trimmed.uppercase(Locale.ROOT)
    val isBuiltInManga = isBuiltInTypeId(typeId) && mediaType == MediaType.MANGA
    return when {
        trimmed.equals(typeId, ignoreCase = true) -> null
        trimmed.equals(typeName, ignoreCase = true) -> null
        isBuiltInManga && upper in setOf("MANGA", "MANHWA", "MANHUA") -> null
        else -> trimmed
    }
}

internal fun resolveRepeatLabel(
    typeId: String,
    mediaType: MediaType,
): String = when {
    !isBuiltInTypeId(typeId) -> "Repeats"
    mediaType == MediaType.ANIME || mediaType == MediaType.TV || mediaType == MediaType.MOVIE -> "Rewatches"
    mediaType == MediaType.GAME -> "Replays"
    else -> "Rereads"
}

internal fun resolveProgressUnitLabel(
    typeId: String,
    mediaType: MediaType,
    unitName: String? = null,
): String {
    if (!isBuiltInTypeId(typeId)) {
        return unitName?.trim()?.takeIf { it.isNotEmpty() } ?: "Item"
    }
    return when (mediaType) {
        MediaType.MANGA, MediaType.NOVEL -> "Ch."
        MediaType.ANIME, MediaType.TV -> "Ep."
        MediaType.GAME -> "Hrs"
        MediaType.MOVIE -> "Part"
    }
}

internal fun resolveProgressDialogTitle(
    typeId: String,
    mediaType: MediaType,
    unitName: String? = null,
    actionVerb: String? = null,
): String {
    if (!isBuiltInTypeId(typeId)) {
        val cleanUnit = unitName?.trim()?.takeIf { it.isNotEmpty() }?.let(::pluralizeUnit)
            ?: return "Progress"
        val cleanVerb = actionVerb?.trim()?.takeIf { it.isNotEmpty() }
        return if (cleanVerb != null) "$cleanUnit ($cleanVerb)" else cleanUnit
    }
    return when (mediaType) {
        MediaType.MANGA, MediaType.NOVEL -> "Chapters Read"
        MediaType.ANIME, MediaType.TV -> "Episodes Watched"
        MediaType.GAME -> "Hours Played"
        MediaType.MOVIE -> "Progress"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackClassificationSelector(
    currentType: MediaType,
    currentTypeId: String = currentType.name,
    availableTypes: List<TypeConfig> = emptyList(),
    currentFormatId: String?,
    currentCountryOfOrigin: String? = null,
    currentIsAdult: Boolean,
    currentVolumesEnabled: Boolean,
    repeatCount: Int = 0,
    initialFormats: List<TypeConfig>,
    observeFormatsForType: (String) -> Flow<List<TypeConfig>>,
    onConfirmed: (
        typeId: String,
        mediaType: MediaType,
        formatId: String?,
        countryOfOrigin: String?,
        isAdult: Boolean,
        volumesEnabled: Boolean,
        repeatCount: Int,
    ) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val selectableTypes = remember(availableTypes, currentTypeId) {
        val base = if (availableTypes.isNotEmpty()) {
            availableTypes.filter { !it.isHidden || it.id.equals(currentTypeId, ignoreCase = true) }
        } else {
            MediaType.entries.map { TypeConfig(id = it.name, name = it.displayName) }
        }
        if (base.any { it.id.equals(currentTypeId, ignoreCase = true) }) {
            base
        } else {
            base + TypeConfig(id = currentTypeId, name = currentTypeId)
        }
    }
    val initialTypeName = selectableTypes.firstOrNull { it.id.equals(currentTypeId, ignoreCase = true) }?.name
        ?: currentType.displayName

    var selectedTypeId by remember { mutableStateOf(currentTypeId) }
    var selectedType by remember { mutableStateOf(currentType) }
    var selectedFormatId by remember {
        mutableStateOf(
            normalizeInitialFormatId(
                typeId = currentTypeId,
                typeName = initialTypeName,
                mediaType = currentType,
                formatId = currentFormatId,
            )
        )
    }
    var selectedCountry by remember { mutableStateOf(normalizeCountryBadge(currentCountryOfOrigin)) }
    var isAdult by remember { mutableStateOf(currentIsAdult) }
    var volumesEnabled by remember { mutableStateOf(currentVolumesEnabled) }
    var count by remember { mutableIntStateOf(repeatCount.coerceAtLeast(0)) }
    val scrollState = rememberScrollState()
    val isBuiltInSelected = isBuiltInTypeId(selectedTypeId)
    val repeatLabel = resolveRepeatLabel(selectedTypeId, selectedType)

    val availableFormats by remember(selectedTypeId) {
        observeFormatsForType(selectedTypeId)
    }.collectAsState(initial = if (selectedTypeId == currentTypeId) initialFormats else emptyList())

    val selectedTypeName = selectableTypes.firstOrNull { it.id.equals(selectedTypeId, ignoreCase = true) }?.name
        ?: selectedType.displayName
    val filteredFormats = remember(selectedTypeId, selectedTypeName, selectedType, availableFormats) {
        filterSelectableFormats(selectedTypeId, selectedTypeName, selectedType, availableFormats)
    }
    val countryOptions = remember(currentCountryOfOrigin) {
        buildCountryOriginOptions(currentCountryOfOrigin)
    }

    BaseSelector(
        title = "Type & Format",
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Media Type",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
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
                                label = {
                                    Text(
                                        text = tConfig.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }

                if (filteredFormats.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Format",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = selectedFormatId == null,
                                onClick = { selectedFormatId = null },
                                label = {
                                    Text(
                                        text = "Standard",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                            filteredFormats.forEach { format ->
                                FilterChip(
                                    selected = selectedFormatId.equals(format.id, ignoreCase = true),
                                    onClick = { selectedFormatId = format.id },
                                    label = {
                                        Text(
                                            text = format.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Country / Origin",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        countryOptions.forEach { (code, label) ->
                            val isSelected = selectedCountry == code
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCountry = code },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                text = "Blur cover and apply 18+ filter",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                                    text = "Show volume counter with progress",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Switch(
                                checked = volumesEnabled,
                                onCheckedChange = { volumesEnabled = it },
                            )
                        }
                    }
                }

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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
            if (scrollState.canScrollBackward) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
            if (scrollState.canScrollForward) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        },
        onConfirm = {
            onConfirmed(selectedTypeId, selectedType, selectedFormatId, selectedCountry, isAdult, volumesEnabled, count)
            onDismissRequest()
        },
        onDismissRequest = onDismissRequest,
    )
}

@Composable
fun TrackStatusSelector(
    currentStatus: UserStatus,
    onStatusSelected: (UserStatus) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var selected by remember(currentStatus) { mutableStateOf(currentStatus) }

    BaseSelector(
        title = "Status",
        content = {
            StatusSelectorList(
                selectedStatus = selected,
                onSelect = { selected = it },
            )
        },
        onConfirm = {
            onStatusSelected(selected)
            onDismissRequest()
        },
        onDismissRequest = onDismissRequest,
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
    primaryUnitName: String? = null,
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
                        val primaryLabel = primaryUnitName?.trim()?.takeIf { it.isNotEmpty() }
                            ?.let(::pluralizeUnit)
                            ?: if (title.contains("Episode", ignoreCase = true)) "Episodes" else "Chapters"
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
                            Text(pluralizeUnit(unitName))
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
            TextButton(onClick = onConfirm) {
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

