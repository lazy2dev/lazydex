package app.lazydex.ui.navigation.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.UserStatus
import app.lazydex.domain.model.resolveMediaType
import app.lazydex.ui.components.CoverImage
import app.lazydex.ui.components.color
import app.lazydex.ui.components.icon
import app.lazydex.ui.components.typeColorForKey
import app.lazydex.ui.components.typeIconForKey
import app.lazydex.ui.theme.StatusPaused
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddBottomSheet(
    onDismiss: () -> Unit,
    onQuickAdd: (
        title: String,
        type: MediaType,
        format: String,
        status: UserStatus,
        currentProgress: Int,
        totalItems: Int?,
        coverImagePath: String,
        coverImageUrl: String?
    ) -> Unit,
    onAddAndEdit: (
        title: String,
        type: MediaType,
        format: String,
        status: UserStatus,
        currentProgress: Int,
        totalItems: Int?,
        coverImagePath: String,
        coverImageUrl: String?
    ) -> Unit,
    onImportUrl: (url: String) -> Unit,
    onNavigateToBrowse: (query: String) -> Unit,
    onNavigateToExisting: (id: String) -> Unit,
    existingItems: List<MediaItem>,
    modifier: Modifier = Modifier,
    initialMediaType: MediaType = MediaType.NOVEL,
    initialTypeId: String = initialMediaType.name,
    availableTypes: List<TypeConfig> = emptyList(),
    onQuickAddWithTypeId: ((
        title: String,
        typeId: String,
        type: MediaType,
        format: String,
        status: UserStatus,
        currentProgress: Int,
        totalItems: Int?,
        coverImagePath: String,
        coverImageUrl: String?
    ) -> Unit)? = null,
    onAddAndEditWithTypeId: ((
        title: String,
        typeId: String,
        type: MediaType,
        format: String,
        status: UserStatus,
        currentProgress: Int,
        totalItems: Int?,
        coverImagePath: String,
        coverImageUrl: String?
    ) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    val selectableTypes = remember(availableTypes) {
        if (availableTypes.isNotEmpty()) {
            availableTypes
        } else {
            MediaType.entries.map { TypeConfig(id = it.name, name = it.displayName) }
        }
    }
    var title by rememberSaveable { mutableStateOf("") }
    var selectedTypeId by rememberSaveable {
        mutableStateOf(
            selectableTypes.firstOrNull { it.id.equals(initialTypeId, ignoreCase = true) }?.id
                ?: selectableTypes.firstOrNull()?.id
                ?: initialMediaType.name
        )
    }
    var selectedType by rememberSaveable {
        mutableStateOf(MediaType.fromString(selectedTypeId) ?: initialMediaType)
    }
    var selectedFormat by rememberSaveable { mutableStateOf("") }
    var selectedStatus by rememberSaveable { mutableStateOf(UserStatus.CURRENT) }
    var currentProgressText by rememberSaveable { mutableStateOf("") }
    var totalUnitsText by rememberSaveable { mutableStateOf("") }
    var coverUriOrUrl by rememberSaveable { mutableStateOf("") }
    var coverUrlDraft by rememberSaveable { mutableStateOf("") }
    var showCoverEditor by rememberSaveable { mutableStateOf(false) }
    var showDetails by rememberSaveable { mutableStateOf(false) }
    var isClipboardDismissed by rememberSaveable { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

    fun deleteTempCoverIfOwned(path: String) {
        if (path.isNotBlank() && !path.startsWith("http", ignoreCase = true)) {
            val file = File(path)
            if (file.name.startsWith("quick_add_")) {
                file.delete()
            }
        }
    }

    // Clean up orphaned temp cover file if sheet is dismissed without submitting
    DisposableEffect(Unit) {
        onDispose {
            if (!isSubmitting) {
                deleteTempCoverIfOwned(coverUriOrUrl)
            }
        }
    }

    // Device Image Picker with off-main-thread caching to internal cacheDir
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val previousCover = coverUriOrUrl
            scope.launch {
                val cachedPath = withContext(Dispatchers.IO) {
                    runCatching {
                        val tempFile = File(context.cacheDir, "quick_add_${System.currentTimeMillis()}.jpg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            tempFile.outputStream().use { output -> input.copyTo(output) }
                        }
                        if (tempFile.exists() && tempFile.length() > 0L) {
                            deleteTempCoverIfOwned(previousCover)
                            tempFile.absolutePath
                        } else {
                            tempFile.delete()
                            null
                        }
                    }.getOrNull()
                }
                if (cachedPath != null) {
                    coverUriOrUrl = cachedPath
                    coverUrlDraft = ""
                    showCoverEditor = false
                }
            }
        }
    }

    // Smart clipboard detection: URL vs short plain-text title
    val clipboardText = remember {
        clipboardManager.getText()?.text?.toString()?.trim()
    }
    val clipboardUrl = remember(clipboardText) {
        if (!clipboardText.isNullOrBlank() &&
            (clipboardText.startsWith("http://", ignoreCase = true) ||
                clipboardText.startsWith("https://", ignoreCase = true))
        ) {
            clipboardText
        } else null
    }
    val clipboardDomain = remember(clipboardUrl) {
        if (clipboardUrl == null) ""
        else try {
            Uri.parse(clipboardUrl).host?.removePrefix("www.") ?: clipboardUrl
        } catch (_: Exception) {
            clipboardUrl
        }
    }
    val clipboardTitleCandidate = remember(clipboardText, clipboardUrl) {
        if (clipboardUrl == null && !clipboardText.isNullOrBlank() && clipboardText.length <= 80) {
            clipboardText.replace('\n', ' ').trim()
        } else null
    }

    // Type-aware duplicate detection (exact match on title + type first, then cross-type)
    val matchingEntry = remember(title, selectedTypeId, existingItems) {
        val trimmed = title.trim()
        if (trimmed.length >= 2) {
            val exact = existingItems.firstOrNull {
                it.title.equals(trimmed, ignoreCase = true) && it.type.equals(selectedTypeId, ignoreCase = true)
            }
            if (exact != null) {
                exact to true
            } else {
                existingItems.firstOrNull { it.title.equals(trimmed, ignoreCase = true) }?.let { it to false }
            }
        } else null
    }

    val isBuiltInSelected = MediaType.fromString(selectedTypeId) != null
    val selectedTypeConfig = selectableTypes.firstOrNull { it.id.equals(selectedTypeId, ignoreCase = true) }
    val formats = remember(selectedTypeId, isBuiltInSelected, selectedType) {
        if (isBuiltInSelected) getFormatsForMediaType(selectedType) else emptyList()
    }
    val unitLabel = remember(selectedTypeId, selectedTypeConfig, isBuiltInSelected, selectedType) {
        if (isBuiltInSelected) {
            getUnitLabel(selectedType)
        } else {
            selectedTypeConfig?.unitName?.takeIf { it.isNotBlank() }?.let { "${it}s" } ?: "Items"
        }
    }
    val quickStatuses = remember {
        listOf(
            UserStatus.CURRENT,
            UserStatus.PLANNING,
            UserStatus.COMPLETED,
            UserStatus.PAUSED
        )
    }

    fun submit(editAfter: Boolean) {
        if (title.isBlank() || isSubmitting) return
        isSubmitting = true
        val trimmedCover = coverUriOrUrl.trim()
        val isRemote = trimmedCover.startsWith("http://", ignoreCase = true) ||
            trimmedCover.startsWith("https://", ignoreCase = true)
        val finalCoverImagePath = if (!isRemote && trimmedCover.isNotBlank()) trimmedCover else ""
        val finalCoverImageUrl = if (isRemote && trimmedCover.isNotBlank()) trimmedCover else null
        val totalInt = totalUnitsText.toIntOrNull()
        val rawProgress = if (selectedStatus == UserStatus.PLANNING) 0 else (currentProgressText.toIntOrNull() ?: 0)
        val clampedProgress = if (totalInt != null && totalInt > 0) rawProgress.coerceAtMost(totalInt) else rawProgress

        val typeIdCallback = if (editAfter) onAddAndEditWithTypeId else onQuickAddWithTypeId
        if (typeIdCallback != null) {
            typeIdCallback(
                title.trim(),
                selectedTypeId,
                selectedType,
                selectedFormat,
                selectedStatus,
                clampedProgress,
                totalInt,
                finalCoverImagePath,
                finalCoverImageUrl
            )
        } else {
            val callback = if (editAfter) onAddAndEdit else onQuickAdd
            callback(
                title.trim(),
                selectedType,
                selectedFormat,
                selectedStatus,
                clampedProgress,
                totalInt,
                finalCoverImagePath,
                finalCoverImageUrl
            )
        }
    }

    // Skip auto-focusing IME when a clipboard URL is waiting so Import stays unobstructed
    LaunchedEffect(clipboardUrl) {
        if (clipboardUrl == null) {
            focusRequester.requestFocus()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            // 1. Header Row (Quiet Browse action, no X close button per Komikku style)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick Add",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { onNavigateToBrowse(title.trim()) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Browse",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // 2. Smart Clipboard Strip (1-line URL import OR short title paste)
            if (!isClipboardDismissed && (clipboardUrl != null || (clipboardTitleCandidate != null && title.isBlank()))) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { mod ->
                            if (clipboardUrl == null && clipboardTitleCandidate != null) {
                                mod.clickable {
                                    title = clipboardTitleCandidate
                                    isClipboardDismissed = true
                                }
                            } else mod
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (clipboardUrl != null) Icons.Default.Link else Icons.Default.ContentPaste,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (clipboardUrl != null) clipboardDomain else "Paste: \"$clipboardTitleCandidate\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (clipboardUrl != null) {
                            TextButton(
                                onClick = { onImportUrl(clipboardUrl) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Import", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        IconButton(
                            onClick = { isClipboardDismissed = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss clipboard suggestion",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 3. Hero Row: CoverImage (4dp radius) + Title OutlinedTextField
            val isRemoteCover = coverUriOrUrl.startsWith("http://", ignoreCase = true) ||
                coverUriOrUrl.startsWith("https://", ignoreCase = true)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 52.dp, height = 78.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable {
                            if (!showCoverEditor && isRemoteCover) {
                                coverUrlDraft = coverUriOrUrl
                            }
                            showCoverEditor = !showCoverEditor
                        }
                ) {
                    CoverImage(
                        coverImagePath = if (!isRemoteCover) coverUriOrUrl else "",
                        title = title.ifBlank { "New Item" },
                        coverImageUrl = if (isRemoteCover) coverUriOrUrl else null,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit cover",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    placeholder = { Text("Enter title...") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    trailingIcon = {
                        if (title.isNotEmpty()) {
                            IconButton(onClick = { title = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear title",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (showDetails) ImeAction.Next else ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submit(editAfter = false) }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                )
            }

            // Inline Cover Editor Bar (replaces nested AlertDialog)
            AnimatedVisibility(
                visible = showCoverEditor,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(durationMillis = 150))
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = { imagePickerLauncher.launch("image/*") },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery", style = MaterialTheme.typography.labelMedium)
                            }

                            Spacer(Modifier.weight(1f))

                            if (coverUriOrUrl.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        deleteTempCoverIfOwned(coverUriOrUrl)
                                        coverUriOrUrl = ""
                                        coverUrlDraft = ""
                                        showCoverEditor = false
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = coverUrlDraft,
                            onValueChange = { coverUrlDraft = it },
                            label = { Text("Cover URL") },
                            placeholder = { Text("https://...") },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            trailingIcon = {
                                if (coverUrlDraft.isNotBlank()) {
                                    TextButton(
                                        onClick = {
                                            deleteTempCoverIfOwned(coverUriOrUrl)
                                            coverUriOrUrl = coverUrlDraft.trim()
                                            showCoverEditor = false
                                        }
                                    ) {
                                        Text("Apply")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 4. Media Type Selector (3x2 FlowRow, zero horizontal scroll)
            Text(
                text = "Media Type",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3
            ) {
                selectableTypes.forEach { tConfig ->
                    val isSelected = selectedTypeId.equals(tConfig.id, ignoreCase = true)
                    val accent = typeColorForKey(tConfig.id, tConfig.icon)
                    Surface(
                        onClick = {
                            selectedTypeId = tConfig.id
                            selectedType = MediaType.fromString(tConfig.id) ?: MediaType.NOVEL
                            selectedFormat = ""
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (isSelected) BorderStroke(1.dp, accent) else null,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = typeIconForKey(tConfig.icon, tConfig.id),
                                contentDescription = null,
                                tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = tConfig.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 5. Status Selector (4-up 1 row with UserStatus.icon() & UserStatus.color())
            Text(
                text = "Status",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickStatuses.forEach { status ->
                    val isSelected = selectedStatus == status
                    val accent = status.color()
                    Surface(
                        onClick = {
                            selectedStatus = status
                            if (status == UserStatus.COMPLETED && totalUnitsText.isNotBlank() && currentProgressText.isBlank()) {
                                currentProgressText = totalUnitsText
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (isSelected) BorderStroke(1.dp, accent) else null,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = status.icon(),
                                contentDescription = null,
                                tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = status.displayName,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 6. Collapsible Format & Progress Section
            val detailsSummary = remember(selectedFormat, formats, currentProgressText, totalUnitsText, selectedStatus, unitLabel) {
                val parts = mutableListOf<String>()
                val formatLabel = formats.firstOrNull { it.first == selectedFormat }?.second
                if (formatLabel != null) parts.add(formatLabel)
                if (selectedStatus != UserStatus.PLANNING) {
                    val cur = currentProgressText.toIntOrNull()
                    val tot = totalUnitsText.toIntOrNull()
                    if (cur != null && cur > 0) {
                        parts.add(if (tot != null) "$cur/$tot $unitLabel" else "$cur $unitLabel")
                    } else if (tot != null) {
                        parts.add("0/$tot $unitLabel")
                    }
                }
                if (parts.isEmpty()) "Optional" else parts.joinToString(" • ")
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showDetails = !showDetails }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Format & Progress",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = detailsSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (showDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (showDetails) "Collapse details" else "Expand details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(
                visible = showDetails,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(durationMillis = 150))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (formats.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            formats.forEach { (formatKey, formatLabel) ->
                                val isSelected = selectedFormat == formatKey
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedFormat = if (isSelected) "" else formatKey
                                    },
                                    label = {
                                        Text(
                                            text = formatLabel,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = selectedType.color().copy(alpha = 0.14f),
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.height(30.dp)
                                )
                            }
                        }
                    }

                    if (selectedStatus != UserStatus.PLANNING) {
                        val totalInt = totalUnitsText.toIntOrNull()
                        val currentInt = currentProgressText.toIntOrNull() ?: 0

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    val next = (currentInt - 1).coerceAtLeast(0)
                                    currentProgressText = if (next == 0) "" else next.toString()
                                },
                                enabled = currentInt > 0,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Decrease $unitLabel",
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            OutlinedTextField(
                                value = currentProgressText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }
                                    val num = digits.toIntOrNull()
                                    currentProgressText = if (num != null && totalInt != null && totalInt > 0 && num > totalInt) {
                                        totalInt.toString()
                                    } else {
                                        digits
                                    }
                                },
                                label = { Text(unitLabel) },
                                placeholder = { Text("0") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            FilledTonalIconButton(
                                onClick = {
                                    val next = currentInt + 1
                                    val clamped = if (totalInt != null && totalInt > 0) next.coerceAtMost(totalInt) else next
                                    currentProgressText = clamped.toString()
                                },
                                enabled = totalInt == null || totalInt <= 0 || currentInt < totalInt,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Increase $unitLabel",
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            OutlinedTextField(
                                value = totalUnitsText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }
                                    totalUnitsText = digits
                                    val newTotal = digits.toIntOrNull()
                                    if (newTotal != null && newTotal > 0) {
                                        if (selectedStatus == UserStatus.COMPLETED && currentProgressText.isBlank()) {
                                            currentProgressText = newTotal.toString()
                                        } else if (currentInt > newTotal) {
                                            currentProgressText = newTotal.toString()
                                        }
                                    }
                                },
                                label = { Text("Total") },
                                placeholder = { Text("Opt") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { submit(editAfter = false) }
                                ),
                                modifier = Modifier.weight(0.85f)
                            )
                        }
                    }
                }
            }

            // 7. Type-Aware Duplicate Warning
            if (matchingEntry != null) {
                val (matchedItem, isSameType) = matchingEntry
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, StatusPaused.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = StatusPaused,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isSameType) {
                                "Already in Dex • ${matchedItem.userStatus.displayName}"
                            } else {
                                "In Dex as ${resolveMediaType(matchedItem.type).displayName} • ${matchedItem.userStatus.displayName}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onNavigateToExisting(matchedItem.id) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("View")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 8. Sticky Action Row: Dominant Primary CTA + Compact Secondary Edit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { submit(editAfter = false) },
                    enabled = title.isNotBlank() && !isSubmitting,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Add to Dex")
                }

                OutlinedButton(
                    onClick = { submit(editAfter = true) },
                    enabled = title.isNotBlank() && !isSubmitting,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Edit")
                }
            }
        }
    }
}

/**
 * Maps MediaType to valid TypeConfig format keys and labels in LazyDex schema.
 */
private fun getFormatsForMediaType(type: MediaType): List<Pair<String, String>> = when (type) {
    MediaType.NOVEL -> listOf(
        "LIGHT_NOVEL" to "Light Novel",
        "WEB_NOVEL" to "Web Novel"
    )
    MediaType.MANGA -> listOf(
        "MANGA" to "Manga",
        "MANHWA" to "Manhwa",
        "MANHUA" to "Manhua",
        "ONE_SHOT" to "One Shot"
    )
    MediaType.ANIME -> listOf(
        "TV" to "TV Series",
        "MOVIE" to "Movie",
        "OVA" to "OVA"
    )
    MediaType.GAME -> listOf(
        "PC" to "PC",
        "ANDROID" to "Android",
        "CONSOLE" to "Console",
        "WEB" to "Web",
        "CROSS_PLATFORM" to "Cross Platform"
    )
    MediaType.MOVIE -> emptyList()
    MediaType.TV -> emptyList()
}

/**
 * Returns unit label for the given MediaType matching TypeConfig definitions.
 */
private fun getUnitLabel(type: MediaType): String = when (type) {
    MediaType.NOVEL, MediaType.MANGA -> "Chapters"
    MediaType.ANIME, MediaType.TV -> "Episodes"
    MediaType.GAME -> "Hours"
    MediaType.MOVIE -> "Minutes"
}
