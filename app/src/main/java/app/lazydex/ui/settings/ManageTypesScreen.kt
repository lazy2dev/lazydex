@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.model.validateTypeName
import app.lazydex.ui.components.EmptyScreen
import app.lazydex.ui.components.EmptyScreenAction
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.komikkuTopAppBarColors
import app.lazydex.ui.components.typeColorForKey
import app.lazydex.ui.components.typeIconForKey
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

private val TYPE_ICON_OPTIONS = listOf(
    "book" to "Book",
    "image" to "Manga",
    "video" to "Video",
    "movie" to "Movie",
    "tv" to "TV",
    "gamepad" to "Game",
    "headphones" to "Audio",
    "star" to "Star",
    "bookmark" to "Bookmark",
    "folder" to "Folder",
)

internal fun formatTypeSubtitle(
    unitName: String?,
    itemCount: Int,
    isBuiltIn: Boolean,
): String {
    val unitLabel = unitName?.trim()?.takeIf { it.isNotEmpty() } ?: "Item"
    val countLabel = if (itemCount == 1) "1 item" else "$itemCount items"
    val builtInTag = if (isBuiltIn) " • Built-in" else ""
    return "$unitLabel • $countLabel$builtInTag"
}

internal fun hasTypeEditChanged(
    editingType: TypeConfig?,
    name: String,
    unitName: String,
    actionVerb: String,
    icon: String,
): Boolean {
    if (editingType == null) return true
    val normalizedName = name.trim()
    val normalizedUnit = unitName.trim().ifEmpty { "Item" }
    val normalizedVerb = actionVerb.trim().ifEmpty { "Track" }
    val normalizedIcon = icon.trim()

    val originalName = editingType.name.trim()
    val originalUnit = editingType.unitName.orEmpty().trim().ifEmpty { "Item" }
    val originalVerb = editingType.actionVerb.orEmpty().trim().ifEmpty { "Track" }
    val originalIcon = editingType.icon.orEmpty().trim()

    return normalizedName != originalName ||
        normalizedUnit != originalUnit ||
        normalizedVerb != originalVerb ||
        !normalizedIcon.equals(originalIcon, ignoreCase = true)
}

internal fun computeReorderedIds(
    current: List<TypeConfig>,
    fromIndex: Int,
    toIndex: Int,
): List<String>? {
    if (fromIndex == toIndex) return null
    if (fromIndex !in current.indices || toIndex !in current.indices) return null
    val mutable = current.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    val newIds = mutable.map { it.id }
    return newIds.takeIf { it != current.map { type -> type.id } }
}

@Composable
fun ManageTypesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ManageTypesViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val lazyListState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var editingTypeId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingTypeId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingType = editingTypeId?.let { id -> state.types.firstOrNull { it.id == id } }
    val deletingType = deletingTypeId?.let { id -> state.types.firstOrNull { it.id == id } }

    val isFabExpanded by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 20
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val showFab = !state.isLoading && state.errorMessage == null && state.types.isNotEmpty()

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            TopAppBar(
                title = {
                    Text(
                        text = "Manage types",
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
        floatingActionButton = {
            if (showFab) {
                ExtendedFloatingActionButton(
                    text = { Text(text = "Add") },
                    icon = { Icon(imageVector = Icons.Outlined.Add, contentDescription = null) },
                    onClick = { showCreateDialog = true },
                    expanded = isFabExpanded,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier,
    ) { paddingValues ->
        val errorMessage = state.errorMessage
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.semantics { contentDescription = "Loading types" },
                    )
                }
            }
            errorMessage != null -> {
                EmptyScreen(
                    message = errorMessage,
                    actions = listOf(
                        EmptyScreenAction(
                            label = "Retry",
                            icon = Icons.Outlined.Refresh,
                            onClick = { viewModel.retry() },
                        ),
                    ),
                    modifier = Modifier.padding(paddingValues),
                )
            }
            state.types.isEmpty() -> {
                EmptyScreen(
                    message = "No types configured yet.",
                    actions = listOf(
                        EmptyScreenAction(
                            label = "Add type",
                            icon = Icons.Outlined.Add,
                            onClick = { showCreateDialog = true },
                        ),
                    ),
                    modifier = Modifier.padding(paddingValues),
                )
            }
            else -> {
                ManageTypesContent(
                    types = state.types,
                    itemCounts = state.itemCounts,
                    reorderRevision = state.reorderRevision,
                    lazyListState = lazyListState,
                    paddingValues = paddingValues,
                    onEdit = { editingTypeId = it.id },
                    onToggleHide = { viewModel.toggleHidden(it) },
                    onDelete = { deletingTypeId = it.id },
                    onReorder = { orderedIds -> viewModel.reorderTypes(orderedIds) },
                )
            }
        }
    }

    if (showCreateDialog) {
        TypeEditDialog(
            title = "Add type",
            confirmLabel = "Add",
            existingTypes = state.types,
            editingType = null,
            onDismissRequest = { showCreateDialog = false },
            onConfirm = { name, unitName, actionVerb, icon ->
                viewModel.createType(name = name, unitName = unitName, actionVerb = actionVerb, icon = icon)
            },
        )
    }

    editingType?.let { target ->
        TypeEditDialog(
            title = if (target.isBuiltIn) "Edit ${target.name}" else "Edit type",
            confirmLabel = "Save",
            existingTypes = state.types,
            editingType = target,
            onDismissRequest = { editingTypeId = null },
            onConfirm = { name, unitName, actionVerb, icon ->
                viewModel.updateType(
                    id = target.id,
                    name = name,
                    unitName = unitName,
                    actionVerb = actionVerb,
                    icon = icon,
                )
            },
        )
    }

    deletingType?.let { target ->
        val itemCount = state.itemCounts[target.id.uppercase()] ?: 0
        AlertDialog(
            onDismissRequest = { deletingTypeId = null },
            title = { Text("Delete \"${target.name}\"?") },
            text = {
                val suffix = if (itemCount > 0) {
                    " $itemCount item${if (itemCount == 1) "" else "s"} in this type will be moved to Novel."
                } else {
                    ""
                }
                Text("This removes the custom type \"${target.name}\".$suffix")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCustomType(target)
                        deletingTypeId = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTypeId = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ManageTypesContent(
    types: List<TypeConfig>,
    itemCounts: Map<String, Int>,
    reorderRevision: Int,
    lazyListState: LazyListState,
    paddingValues: PaddingValues,
    onEdit: (TypeConfig) -> Unit,
    onToggleHide: (TypeConfig) -> Unit,
    onDelete: (TypeConfig) -> Unit,
    onReorder: (List<String>) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val typesState = remember { mutableStateListOf<TypeConfig>() }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var pendingOrderedIds by remember { mutableStateOf<List<String>?>(null) }
    val canReorder = types.size > 1

    // Clear optimistic pending order if a reorder request failed in the ViewModel
    LaunchedEffect(reorderRevision) {
        if (pendingOrderedIds != null) {
            pendingOrderedIds = null
            if (draggedId == null) {
                typesState.clear()
                typesState.addAll(types)
            }
        }
    }

    LaunchedEffect(types, draggedId, pendingOrderedIds) {
        if (draggedId != null) return@LaunchedEffect
        val incomingIds = types.map { it.id }
        val pending = pendingOrderedIds
        if (pending != null && incomingIds != pending) {
            return@LaunchedEffect
        }
        pendingOrderedIds = null
        typesState.clear()
        typesState.addAll(types)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = lazyListState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = paddingValues.calculateTopPadding() + 8.dp,
            bottom = paddingValues.calculateBottomPadding() + 88.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(
            items = typesState,
            key = { _, item -> item.id },
        ) { index, type ->
            val isDragging = draggedId == type.id
            val elevation by animateDpAsState(if (isDragging) 8.dp else 1.dp, label = "dragElevation")

            TypeListItem(
                type = type,
                itemCount = itemCounts[type.id.uppercase()] ?: 0,
                canReorder = canReorder,
                isDragging = isDragging,
                elevation = elevation,
                onEdit = { onEdit(type) },
                onToggleHide = { onToggleHide(type) },
                onDelete = { onDelete(type) },
                onDragStart = {
                    if (!canReorder) return@TypeListItem
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    draggedId = type.id
                    dragOffsetY = 0f
                },
                onDragDelta = { deltaY ->
                    if (!canReorder) return@TypeListItem
                    dragOffsetY += deltaY
                    val currentIdx = typesState.indexOfFirst { it.id == type.id }
                    if (currentIdx == -1) return@TypeListItem
                    val visibleInfo = lazyListState.layoutInfo.visibleItemsInfo
                    val currentInfo = visibleInfo.firstOrNull { it.key == type.id } ?: return@TypeListItem
                    val displacedCenter = currentInfo.offset + dragOffsetY + currentInfo.size / 2f

                    val prevIdx = currentIdx - 1
                    val nextIdx = currentIdx + 1
                    val prevInfo = if (prevIdx >= 0) visibleInfo.firstOrNull { it.key == typesState[prevIdx].id } else null
                    val nextInfo = if (nextIdx <= typesState.lastIndex) visibleInfo.firstOrNull { it.key == typesState[nextIdx].id } else null

                    when {
                        prevInfo != null && displacedCenter < prevInfo.offset + prevInfo.size / 2f -> {
                            val moved = typesState.removeAt(currentIdx)
                            typesState.add(prevIdx, moved)
                            dragOffsetY -= (prevInfo.offset - currentInfo.offset)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        nextInfo != null && displacedCenter > nextInfo.offset + nextInfo.size / 2f -> {
                            val moved = typesState.removeAt(currentIdx)
                            typesState.add(nextIdx, moved)
                            dragOffsetY -= (nextInfo.offset - currentInfo.offset)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                },
                onDragEnd = {
                    val newIds = typesState.map { it.id }
                    val originalIds = types.map { it.id }
                    draggedId = null
                    dragOffsetY = 0f
                    if (newIds != originalIds) {
                        pendingOrderedIds = newIds
                        onReorder(newIds)
                    }
                },
                onDragCancel = {
                    draggedId = null
                    dragOffsetY = 0f
                    pendingOrderedIds = null
                    typesState.clear()
                    typesState.addAll(types)
                },
                onMoveUp = if (canReorder && index > 0) {
                    {
                        computeReorderedIds(typesState, index, index - 1)?.let { newIds ->
                            val moved = typesState.removeAt(index)
                            typesState.add(index - 1, moved)
                            pendingOrderedIds = newIds
                            onReorder(newIds)
                        }
                    }
                } else null,
                onMoveDown = if (canReorder && index in 0 until typesState.lastIndex) {
                    {
                        computeReorderedIds(typesState, index, index + 1)?.let { newIds ->
                            val moved = typesState.removeAt(index)
                            typesState.add(index + 1, moved)
                            pendingOrderedIds = newIds
                            onReorder(newIds)
                        }
                    }
                } else null,
                modifier = Modifier
                    .then(
                        if (isDragging) {
                            Modifier
                                .zIndex(1f)
                                .graphicsLayer { translationY = dragOffsetY }
                        } else {
                            Modifier.animateItem()
                        },
                    ),
            )
        }
    }
}

@Composable
private fun TypeListItem(
    type: TypeConfig,
    itemCount: Int,
    canReorder: Boolean,
    isDragging: Boolean,
    elevation: androidx.compose.ui.unit.Dp,
    onEdit: () -> Unit,
    onToggleHide: () -> Unit,
    onDelete: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val accentColor = typeColorForKey(type.id, type.icon)
    val a11yActions = if (canReorder) {
        buildList {
            onMoveUp?.let { add(CustomAccessibilityAction("Move up") { it(); true }) }
            onMoveDown?.let { add(CustomAccessibilityAction("Move down") { it(); true }) }
        }
    } else {
        emptyList()
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                if (a11yActions.isNotEmpty()) {
                    customActions = a11yActions
                }
            },
        elevation = androidx.compose.material3.CardDefaults.elevatedCardElevation(defaultElevation = elevation),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit)
                .padding(vertical = 8.dp)
                .padding(start = 4.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .then(
                        if (canReorder) {
                            Modifier.pointerInput(type.id, canReorder) {
                                detectDragGestures(
                                    onDragStart = { onDragStart() },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        onDragDelta(dragAmount.y)
                                    },
                                    onDragEnd = { onDragEnd() },
                                    onDragCancel = { onDragCancel() },
                                )
                            }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.DragHandle,
                    contentDescription = if (canReorder) "Reorder ${type.name}" else null,
                    tint = when {
                        !canReorder -> LocalContentColor.current.copy(alpha = 0.25f)
                        isDragging -> MaterialTheme.colorScheme.primary
                        else -> LocalContentColor.current.copy(alpha = 0.7f)
                    },
                )
            }

            Icon(
                imageVector = typeIconForKey(type.icon, type.id),
                contentDescription = null,
                tint = if (type.isHidden) accentColor.copy(alpha = 0.45f) else accentColor,
                modifier = Modifier.size(20.dp),
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = type.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = LocalContentColor.current.let { if (type.isHidden) it.copy(alpha = 0.55f) else it },
                    textDecoration = TextDecoration.LineThrough.takeIf { type.isHidden },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatTypeSubtitle(
                        unitName = type.unitName,
                        itemCount = itemCount,
                        isBuiltIn = type.isBuiltIn,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.let {
                        if (type.isHidden) it.copy(alpha = 0.6f) else it
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit ${type.name}",
                )
            }

            IconButton(onClick = onToggleHide) {
                Icon(
                    imageVector = if (type.isHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = if (type.isHidden) "Show ${type.name}" else "Hide ${type.name}",
                )
            }

            if (type.isBuiltIn) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Built-in type cannot be deleted",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete ${type.name}",
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeEditDialog(
    title: String,
    confirmLabel: String,
    existingTypes: List<TypeConfig>,
    editingType: TypeConfig?,
    onDismissRequest: () -> Unit,
    onConfirm: (name: String, unitName: String, actionVerb: String, icon: String) -> Unit,
) {
    var name by remember(editingType) { mutableStateOf(editingType?.name.orEmpty()) }
    var unitName by remember(editingType) { mutableStateOf(editingType?.unitName ?: "Item") }
    var actionVerb by remember(editingType) { mutableStateOf(editingType?.actionVerb ?: "Track") }
    var selectedIcon by remember(editingType) { mutableStateOf(editingType?.icon ?: "folder") }

    val focusRequester = remember { FocusRequester() }
    val trimmed = name.trim()

    val reservedError = remember(trimmed, existingTypes, editingType) {
        if (trimmed.isEmpty()) null else validateTypeName(trimmed, existingTypes, editingType?.id)
    }

    val hasChanged = remember(editingType, name, unitName, actionVerb, selectedIcon) {
        hasTypeEditChanged(
            editingType = editingType,
            name = name,
            unitName = unitName,
            actionVerb = actionVerb,
            icon = selectedIcon,
        )
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    supportingText = {
                        Text(reservedError ?: "Required")
                    },
                    isError = reservedError != null,
                    singleLine = true,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        modifier = Modifier.weight(1f),
                        value = unitName,
                        onValueChange = { unitName = it },
                        label = { Text("Progress unit") },
                        placeholder = { Text("Chapter, Hour...") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        modifier = Modifier.weight(1f),
                        value = actionVerb,
                        onValueChange = { actionVerb = it },
                        label = { Text("Action verb") },
                        placeholder = { Text("Read, Watch...") },
                        singleLine = true,
                    )
                }

                Text(
                    text = "Icon",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TYPE_ICON_OPTIONS.forEach { (key, label) ->
                        val isSelected = selectedIcon.equals(key, ignoreCase = true)
                        Surface(
                            onClick = { selectedIcon = key },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = if (isSelected) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            },
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = typeIconForKey(key),
                                    contentDescription = label,
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = trimmed.isNotEmpty() && reservedError == null && hasChanged,
                onClick = {
                    onConfirm(
                        trimmed,
                        unitName.trim().ifEmpty { "Item" },
                        actionVerb.trim().ifEmpty { "Track" },
                        selectedIcon,
                    )
                    onDismissRequest()
                },
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel")
            }
        },
    )

    LaunchedEffect(focusRequester) {
        delay(100)
        focusRequester.requestFocus()
    }
}
