@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.details.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

enum class NotesFormatAction {
    BOLD,
    ITALIC,
    UNDERLINE,
    BULLET_LIST,
    NUMBERED_LIST,
}

private val NUMBERED_PREFIX_REGEX = Regex("^\\d+\\.\\s")

/**
 * Applies Markdown formatting to [value] at its current selection or line,
 * toggling off when the target syntax is already present.
 */
fun applyNotesFormatting(
    value: TextFieldValue,
    action: NotesFormatAction,
): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(0, text.length)

    return when (action) {
        NotesFormatAction.BOLD -> toggleWrap(text, start, end, "**", "**")
        NotesFormatAction.ITALIC -> toggleWrap(text, start, end, "*", "*")
        NotesFormatAction.UNDERLINE -> toggleWrap(text, start, end, "<u>", "</u>")
        NotesFormatAction.BULLET_LIST -> toggleLinePrefix(text, start, end, "- ")
        NotesFormatAction.NUMBERED_LIST -> toggleLinePrefix(text, start, end, "1. ")
    }
}

private fun toggleWrap(
    text: String,
    start: Int,
    end: Int,
    prefix: String,
    suffix: String,
): TextFieldValue {
    if (start == end) {
        val updated = text.substring(0, start) + prefix + suffix + text.substring(end)
        val cursor = start + prefix.length
        return TextFieldValue(updated, TextRange(cursor))
    }
    val selected = text.substring(start, end)
    if (selected.startsWith(prefix) && selected.endsWith(suffix) && selected.length >= prefix.length + suffix.length) {
        val inner = selected.substring(prefix.length, selected.length - suffix.length)
        val updated = text.substring(0, start) + inner + text.substring(end)
        return TextFieldValue(updated, TextRange(start, start + inner.length))
    }
    val wrapped = prefix + selected + suffix
    val updated = text.substring(0, start) + wrapped + text.substring(end)
    return TextFieldValue(updated, TextRange(start + prefix.length, start + prefix.length + selected.length))
}

private fun toggleLinePrefix(
    text: String,
    start: Int,
    end: Int,
    prefix: String,
): TextFieldValue {
    val lineStart = if (start == 0) 0 else (text.lastIndexOf('\n', start - 1) + 1)
    val lineEnd = text.indexOf('\n', lineStart).let { if (it == -1) text.length else it }
    val line = text.substring(lineStart, lineEnd)

    return when {
        line.startsWith(prefix) -> {
            val updated = text.removeRange(lineStart, lineStart + prefix.length)
            val delta = -prefix.length
            TextFieldValue(
                text = updated,
                selection = TextRange(
                    (start + delta).coerceAtLeast(lineStart),
                    (end + delta).coerceAtLeast(lineStart),
                ),
            )
        }
        line.startsWith("- ") -> {
            val updated = text.replaceRange(lineStart, lineStart + 2, prefix)
            val delta = prefix.length - 2
            TextFieldValue(updated, TextRange(start + delta, end + delta))
        }
        NUMBERED_PREFIX_REGEX.containsMatchIn(line) -> {
            val match = NUMBERED_PREFIX_REGEX.find(line)!!
            val oldLen = match.value.length
            val updated = text.replaceRange(lineStart, lineStart + oldLen, prefix)
            val delta = prefix.length - oldLen
            TextFieldValue(updated, TextRange(start + delta, end + delta))
        }
        else -> {
            val updated = text.substring(0, lineStart) + prefix + text.substring(lineStart)
            TextFieldValue(updated, TextRange(start + prefix.length, end + prefix.length))
        }
    }
}

/**
 * 1:1 port of Komikku's `MangaNotesScreen` + `MangaNotesTextArea`:
 * full-screen distraction-free notes editor with debounced auto-save and formatting toolbar.
 */
@OptIn(FlowPreview::class)
@Composable
fun MediaNotesScreen(
    title: String,
    initialNotes: String,
    onUpdate: (String) -> Unit,
    onFlush: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var textFieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = initialNotes,
                selection = TextRange(initialNotes.length),
            ),
        )
    }
    val latestText by rememberUpdatedState(textFieldValue.text)
    val latestOnUpdate by rememberUpdatedState(onUpdate)
    val latestOnFlush by rememberUpdatedState(onFlush)
    val focusRequester = remember { FocusRequester() }

    val handleDismiss = {
        latestOnUpdate(latestText.trim())
        latestOnFlush()
        onDismissRequest()
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        snapshotFlow { textFieldValue.text }
            .debounce(250)
            .distinctUntilChanged()
            .collect { latestOnUpdate(it.trim()) }
    }

    DisposableEffect(Unit) {
        onDispose {
            latestOnUpdate(latestText.trim())
            latestOnFlush()
        }
    }

    Dialog(
        onDismissRequest = handleDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler(onBack = handleDismiss)

        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Edit notes",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = title.ifBlank { "Untitled" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = handleDismiss) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
        ) { contentPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .consumeWindowInsets(contentPadding)
                    .imePadding()
                    .padding(horizontal = 8.dp),
            ) {
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { textFieldValue = it },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .focusRequester(focusRequester),
                    decorationBox = { innerTextField ->
                        if (textFieldValue.text.isEmpty()) {
                            Text(
                                text = "Write personal notes...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                        innerTextField()
                    },
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .fillMaxWidth(),
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        item {
                            NotesFormatButton(
                                icon = Icons.Outlined.FormatBold,
                                contentDescription = "Bold",
                                onClick = {
                                    textFieldValue = applyNotesFormatting(textFieldValue, NotesFormatAction.BOLD)
                                },
                            )
                        }
                        item {
                            NotesFormatButton(
                                icon = Icons.Outlined.FormatItalic,
                                contentDescription = "Italic",
                                onClick = {
                                    textFieldValue = applyNotesFormatting(textFieldValue, NotesFormatAction.ITALIC)
                                },
                            )
                        }
                        item {
                            NotesFormatButton(
                                icon = Icons.Outlined.FormatUnderlined,
                                contentDescription = "Underline",
                                onClick = {
                                    textFieldValue = applyNotesFormatting(textFieldValue, NotesFormatAction.UNDERLINE)
                                },
                            )
                        }
                        item {
                            VerticalDivider(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .height(24.dp),
                            )
                        }
                        item {
                            NotesFormatButton(
                                icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                                contentDescription = "Bulleted list",
                                onClick = {
                                    textFieldValue = applyNotesFormatting(textFieldValue, NotesFormatAction.BULLET_LIST)
                                },
                            )
                        }
                        item {
                            NotesFormatButton(
                                icon = Icons.Outlined.FormatListNumbered,
                                contentDescription = "Numbered list",
                                onClick = {
                                    textFieldValue = applyNotesFormatting(textFieldValue, NotesFormatAction.NUMBERED_LIST)
                                },
                            )
                        }
                    }

                    Text(
                        text = textFieldValue.text.length.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesFormatButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(
                onClick = onClick,
                role = Role.Button,
            )
            .background(Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(6.dp),
        )
    }
}
