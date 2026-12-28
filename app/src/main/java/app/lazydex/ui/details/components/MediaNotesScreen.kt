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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

enum class NotesFormatAction {
    BOLD,
    ITALIC,
    UNDERLINE,
    BULLET_LIST,
    NUMBERED_LIST,
}

private val NUMBERED_PREFIX_REGEX = Regex("^\\d+\\.\\s")

private data class InlineSpan(
    val action: NotesFormatAction,
    val openStart: Int,
    val contentStart: Int,
    val contentEnd: Int,
    val closeEnd: Int,
)

private data class LineParseResult(
    val spans: List<InlineSpan>,
    val markers: List<IntRange>,
)

/**
 * Scans a single line for balanced inline Markdown/underline tokens.
 * Unclosed or overlapping tags are left as literal text and never throw.
 */
private fun parseInlineLine(
    line: String,
    allowEmpty: Boolean,
): LineParseResult {
    val spans = mutableListOf<InlineSpan>()
    val markers = mutableListOf<IntRange>()

    fun scan(from: Int, to: Int) {
        var i = from
        while (i < to) {
            when {
                line.startsWith("<u>", i) -> {
                    val close = line.indexOf("</u>", i + 3)
                    if (close != -1 && close + 4 <= to) {
                        val innerStart = i + 3
                        if (allowEmpty || close > innerStart) {
                            spans.add(InlineSpan(NotesFormatAction.UNDERLINE, i, innerStart, close, close + 4))
                            markers.add(i until innerStart)
                            markers.add(close until close + 4)
                            scan(innerStart, close)
                            i = close + 4
                            continue
                        }
                    }
                    i += 3
                }
                line[i] == '*' -> {
                    var runLen = 0
                    while (i + runLen < to && line[i + runLen] == '*') runLen++
                    when {
                        runLen == 3 -> {
                            val innerStart = i + 3
                            val close = line.indexOf("***", innerStart)
                            if (close != -1 && close + 3 <= to && (allowEmpty || close > innerStart)) {
                                spans.add(InlineSpan(NotesFormatAction.BOLD, i, innerStart, close, close + 3))
                                spans.add(InlineSpan(NotesFormatAction.ITALIC, i, innerStart, close, close + 3))
                                markers.add(i until innerStart)
                                markers.add(close until close + 3)
                                scan(innerStart, close)
                                i = close + 3
                                continue
                            }
                            val boldInnerStart = i + 2
                            val boldClose = findClosingDoubleStar(line, boldInnerStart, to)
                            if (boldClose != -1 && boldClose > boldInnerStart && countSingleStars(line, boldInnerStart, boldClose) % 2 == 0) {
                                spans.add(InlineSpan(NotesFormatAction.BOLD, i, boldInnerStart, boldClose, boldClose + 2))
                                markers.add(i until boldInnerStart)
                                markers.add(boldClose until boldClose + 2)
                                scan(boldInnerStart, boldClose)
                                i = boldClose + 2
                                continue
                            }
                            val italicInnerStart = i + 1
                            val italicClose = findClosingSingleStar(line, italicInnerStart, to)
                            if (italicClose != -1 && italicClose > italicInnerStart && countDoubleStarRuns(line, italicInnerStart, italicClose) % 2 == 0) {
                                spans.add(InlineSpan(NotesFormatAction.ITALIC, i, italicInnerStart, italicClose, italicClose + 1))
                                markers.add(i until italicInnerStart)
                                markers.add(italicClose until italicClose + 1)
                                scan(italicInnerStart, italicClose)
                                i = italicClose + 1
                                continue
                            }
                            i += runLen
                        }
                        runLen == 4 && allowEmpty -> {
                            spans.add(InlineSpan(NotesFormatAction.BOLD, i, i + 2, i + 2, i + 4))
                            markers.add(i until i + 2)
                            markers.add(i + 2 until i + 4)
                            i += 4
                        }
                        runLen == 2 -> {
                            val innerStart = i + 2
                            var close = findClosingDoubleStar(line, innerStart, to)
                            if (close != -1) {
                                if (close + 2 < to && line[close + 2] == '*') {
                                    val singleStarCount = countSingleStars(line, innerStart, close)
                                    if (singleStarCount % 2 == 1 && close + 3 <= to) {
                                        close += 1
                                    }
                                }
                                if (allowEmpty || close > innerStart) {
                                    spans.add(InlineSpan(NotesFormatAction.BOLD, i, innerStart, close, close + 2))
                                    markers.add(i until innerStart)
                                    markers.add(close until close + 2)
                                    scan(innerStart, close)
                                    i = close + 2
                                    continue
                                }
                            }
                            if (allowEmpty) {
                                spans.add(InlineSpan(NotesFormatAction.ITALIC, i, i + 1, i + 1, i + 2))
                                markers.add(i until i + 1)
                                markers.add(i + 1 until i + 2)
                            }
                            i += 2
                        }
                        runLen == 1 -> {
                            val innerStart = i + 1
                            val close = findClosingSingleStar(line, innerStart, to)
                            if (close != -1 && (allowEmpty || close > innerStart)) {
                                spans.add(InlineSpan(NotesFormatAction.ITALIC, i, innerStart, close, close + 1))
                                markers.add(i until innerStart)
                                markers.add(close until close + 1)
                                scan(innerStart, close)
                                i = close + 1
                                continue
                            }
                            i += 1
                        }
                        else -> i += runLen
                    }
                }
                else -> i += 1
            }
        }
    }

    scan(0, line.length)
    return LineParseResult(spans = spans, markers = markers)
}

private fun findClosingDoubleStar(line: String, from: Int, to: Int): Int {
    var idx = from
    while (idx + 1 < to) {
        if (line[idx] == '*' && line[idx + 1] == '*') {
            return idx
        }
        idx++
    }
    return -1
}

private fun findClosingSingleStar(line: String, from: Int, to: Int): Int {
    var idx = from
    while (idx < to) {
        if (line[idx] == '*') {
            val prevIsStar = idx > from && line[idx - 1] == '*'
            val nextIsStar = idx + 1 < to && line[idx + 1] == '*'
            if (!prevIsStar && !nextIsStar) {
                return idx
            }
            while (idx < to && line[idx] == '*') idx++
            continue
        }
        idx++
    }
    return -1
}

private fun countSingleStars(line: String, from: Int, to: Int): Int {
    var count = 0
    var idx = from
    while (idx < to) {
        if (line[idx] == '*') {
            var runEnd = idx
            while (runEnd < to && line[runEnd] == '*') runEnd++
            if (runEnd - idx == 1) count++
            idx = runEnd
        } else {
            idx++
        }
    }
    return count
}

private fun countDoubleStarRuns(line: String, from: Int, to: Int): Int {
    var count = 0
    var idx = from
    while (idx < to) {
        if (line[idx] == '*') {
            var runEnd = idx
            while (runEnd < to && line[runEnd] == '*') runEnd++
            if (runEnd - idx == 2) count++
            idx = runEnd
        } else {
            idx++
        }
    }
    return count
}

private fun actionToSpanStyle(action: NotesFormatAction): SpanStyle = when (action) {
    NotesFormatAction.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
    NotesFormatAction.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
    NotesFormatAction.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
    NotesFormatAction.BULLET_LIST, NotesFormatAction.NUMBERED_LIST -> SpanStyle()
}

/**
 * Parses LazyDex notes syntax (`**bold**`, `*italic*`, `<u>underline</u>`, `- `, `1. `)
 * into a styled [AnnotatedString].
 *
 * When [markerColor] is null (details card display), syntax markers are stripped and `- `
 * is rendered as `• ` with hanging list indentation.
 * When [markerColor] is non-null (live editor), original characters are preserved 1:1 and
 * markers are tinted with [markerColor].
 */
fun parseNotesAnnotatedString(
    raw: String,
    markerColor: Color? = null,
): AnnotatedString {
    if (raw.isEmpty()) return AnnotatedString("")

    val keepMarkers = markerColor != null
    val lines = raw.split('\n')

    return buildAnnotatedString {
        lines.forEachIndexed { lineIndex, line ->
            val bulletMatch = line.startsWith("- ")
            val numberedMatch = if (!bulletMatch) NUMBERED_PREFIX_REGEX.find(line) else null
            val prefixLen = when {
                bulletMatch -> 2
                numberedMatch != null -> numberedMatch.value.length
                else -> 0
            }

            val lineContentStart = if (keepMarkers) 0 else prefixLen
            val parsed = parseInlineLine(line, allowEmpty = false)

            fun appendLineBody() {
                if (markerColor != null) {
                    val bodyStart = length
                    append(line)
                    if (prefixLen > 0) {
                        addStyle(SpanStyle(color = markerColor), bodyStart, bodyStart + prefixLen)
                    }
                    parsed.markers.forEach { range ->
                        if (range.first >= lineContentStart && range.last < line.length) {
                            addStyle(SpanStyle(color = markerColor), bodyStart + range.first, bodyStart + range.last + 1)
                        }
                    }
                    parsed.spans.forEach { span ->
                        if (span.contentEnd > span.contentStart) {
                            addStyle(
                                actionToSpanStyle(span.action),
                                bodyStart + span.contentStart,
                                bodyStart + span.contentEnd,
                            )
                        }
                    }
                } else {
                    val body = line.substring(prefixLen)
                    val markerMask = BooleanArray(body.length)
                    parsed.markers.forEach { range ->
                        for (idx in range) {
                            val local = idx - prefixLen
                            if (local in markerMask.indices) {
                                markerMask[local] = true
                            }
                        }
                    }
                    val indexMap = IntArray(body.length + 1)
                    val bodyStart = length
                    if (bulletMatch) {
                        append("• ")
                    } else if (numberedMatch != null) {
                        append(numberedMatch.value)
                    }
                    var outOffset = length - bodyStart
                    for (idx in body.indices) {
                        indexMap[idx] = outOffset
                        if (!markerMask[idx]) {
                            append(body[idx])
                            outOffset++
                        }
                    }
                    indexMap[body.length] = outOffset
                    parsed.spans.forEach { span ->
                        val localStart = (span.contentStart - prefixLen).coerceIn(0, body.length)
                        val localEnd = (span.contentEnd - prefixLen).coerceIn(localStart, body.length)
                        val mappedStart = bodyStart + indexMap[localStart]
                        val mappedEnd = bodyStart + indexMap[localEnd]
                        if (mappedEnd > mappedStart) {
                            addStyle(actionToSpanStyle(span.action), mappedStart, mappedEnd)
                        }
                    }
                }
            }

            if (!keepMarkers && prefixLen > 0) {
                val restIndent = if (bulletMatch) 16.sp else 20.sp
                pushStyle(ParagraphStyle(textIndent = TextIndent(firstLine = 4.sp, restLine = restIndent)))
                appendLineBody()
                pop()
            } else {
                appendLineBody()
            }

            if (lineIndex < lines.lastIndex) {
                append('\n')
            }
        }
    }
}

/**
 * Live editor [VisualTransformation] that styles inline tokens while keeping raw markers
 * visible and dimmed with [OffsetMapping.Identity] for rock-solid cursor stability.
 */
fun notesVisualTransformation(markerColor: Color): VisualTransformation =
    VisualTransformation { text ->
        TransformedText(
            text = parseNotesAnnotatedString(text.text, markerColor = markerColor),
            offsetMapping = OffsetMapping.Identity,
        )
    }

/**
 * Returns the rendered visible character count (excluding stripped formatting markers).
 */
fun visibleNotesLength(raw: String): Int = parseNotesAnnotatedString(raw).text.length

/**
 * Returns the set of formatting actions currently active at [value]'s selection or cursor.
 */
fun activeFormatActions(value: TextFieldValue): Set<NotesFormatAction> {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(0, text.length)
    val lineStart = if (start == 0) 0 else text.lastIndexOf('\n', start - 1) + 1
    val lineEnd = text.indexOf('\n', lineStart).let { if (it == -1) text.length else it }
    val line = text.substring(lineStart, lineEnd)

    val active = mutableSetOf<NotesFormatAction>()
    if (line.startsWith("- ")) {
        active.add(NotesFormatAction.BULLET_LIST)
    } else if (NUMBERED_PREFIX_REGEX.containsMatchIn(line)) {
        active.add(NotesFormatAction.NUMBERED_LIST)
    }

    // Inline active state only applies when selection stays on a single line.
    if (end <= lineEnd) {
        val localStart = start - lineStart
        val localEnd = end - lineStart
        val parsed = parseInlineLine(line, allowEmpty = true)
        parsed.spans.forEach { span ->
            val insideContent = localStart >= span.contentStart && localEnd <= span.contentEnd
            val exactSpan = localStart == span.openStart && localEnd == span.closeEnd
            if (insideContent || exactSpan) {
                active.add(span.action)
            }
        }
    }

    return active
}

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
        NotesFormatAction.BOLD -> toggleWrap(text, start, end, "**", "**", action)
        NotesFormatAction.ITALIC -> toggleWrap(text, start, end, "*", "*", action)
        NotesFormatAction.UNDERLINE -> toggleWrap(text, start, end, "<u>", "</u>", action)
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
    action: NotesFormatAction,
): TextFieldValue {
    // 1. Exact outer selection or cursor/selection inside a single balanced span on the same line
    val lineStart = if (start == 0) 0 else text.lastIndexOf('\n', start - 1) + 1
    val lineEnd = text.indexOf('\n', lineStart).let { if (it == -1) text.length else it }
    if (end <= lineEnd) {
        val line = text.substring(lineStart, lineEnd)
        val localStart = start - lineStart
        val localEnd = end - lineStart
        val parsed = parseInlineLine(line, allowEmpty = true)

        val exactOuter = if (start < end) {
            parsed.spans.lastOrNull { span ->
                span.action == action && localStart == span.openStart && localEnd == span.closeEnd
            }
        } else {
            null
        }
        if (exactOuter != null) {
            val absOpenStart = lineStart + exactOuter.openStart
            val absContentEnd = lineStart + exactOuter.contentEnd
            val updated = text
                .removeRange(absContentEnd, absContentEnd + suffix.length)
                .removeRange(absOpenStart, absOpenStart + prefix.length)
            val newEnd = (end - prefix.length - suffix.length).coerceIn(start, updated.length)
            return TextFieldValue(updated, TextRange(start, newEnd))
        }

        val enclosing = parsed.spans.lastOrNull { span ->
            span.action == action && localStart >= span.contentStart && localEnd <= span.contentEnd
        }
        if (enclosing != null) {
            val absOpenStart = lineStart + enclosing.openStart
            val absContentEnd = lineStart + enclosing.contentEnd
            val updated = text
                .removeRange(absContentEnd, absContentEnd + suffix.length)
                .removeRange(absOpenStart, absOpenStart + prefix.length)
            val newStart = (start - prefix.length).coerceIn(0, updated.length)
            val newEnd = (end - prefix.length).coerceIn(newStart, updated.length)
            return TextFieldValue(updated, TextRange(newStart, newEnd))
        }
    }

    // 2. Wrap selection or insert empty pair with cursor inside
    if (start == end) {
        val updated = text.substring(0, start) + prefix + suffix + text.substring(end)
        val cursor = start + prefix.length
        return TextFieldValue(updated, TextRange(cursor))
    }
    val selected = text.substring(start, end)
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
    val numberedMatch = NUMBERED_PREFIX_REGEX.find(line)

    return when {
        line.startsWith(prefix) -> {
            val updated = text.removeRange(lineStart, lineStart + prefix.length)
            val delta = -prefix.length
            val newStart = (start + delta).coerceIn(lineStart, updated.length)
            val newEnd = (end + delta).coerceIn(newStart, updated.length)
            TextFieldValue(updated, TextRange(newStart, newEnd))
        }
        line.startsWith("- ") -> {
            val updated = text.replaceRange(lineStart, lineStart + 2, prefix)
            val delta = prefix.length - 2
            val newStart = (start + delta).coerceIn(lineStart, updated.length)
            val newEnd = (end + delta).coerceIn(newStart, updated.length)
            TextFieldValue(updated, TextRange(newStart, newEnd))
        }
        numberedMatch != null -> {
            val oldLen = numberedMatch.value.length
            val updated = text.replaceRange(lineStart, lineStart + oldLen, prefix)
            val delta = prefix.length - oldLen
            val newStart = (start + delta).coerceIn(lineStart, updated.length)
            val newEnd = (end + delta).coerceIn(newStart, updated.length)
            TextFieldValue(updated, TextRange(newStart, newEnd))
        }
        else -> {
            val updated = text.substring(0, lineStart) + prefix + text.substring(lineStart)
            TextFieldValue(updated, TextRange(start + prefix.length, end + prefix.length))
        }
    }
}

/**
 * 1:1 port of Komikku's `MangaNotesScreen` + `MangaNotesTextArea`:
 * full-screen distraction-free notes editor with live styled preview, active format state,
 * visible character count, and ViewModel-debounced auto-save.
 */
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
    var hasEdited by remember { mutableStateOf(false) }
    var flushed by remember { mutableStateOf(false) }
    val latestText by rememberUpdatedState(textFieldValue.text)
    val latestOnUpdate by rememberUpdatedState(onUpdate)
    val latestOnFlush by rememberUpdatedState(onFlush)
    val focusRequester = remember { FocusRequester() }

    val markerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val visualTransformation = remember(markerColor) { notesVisualTransformation(markerColor) }
    val activeActions = remember(textFieldValue) { activeFormatActions(textFieldValue) }
    val visibleLength = remember(textFieldValue.text) { visibleNotesLength(textFieldValue.text) }

    val flushOnce: () -> Unit = {
        if (!flushed) {
            flushed = true
            if (hasEdited) {
                latestOnUpdate(latestText.trim())
            }
            latestOnFlush()
        }
    }

    val handleDismiss = {
        flushOnce()
        onDismissRequest()
    }

    val applyAction: (NotesFormatAction) -> Unit = { action ->
        val updated = applyNotesFormatting(textFieldValue, action)
        if (updated.text != textFieldValue.text) {
            hasEdited = true
        }
        textFieldValue = updated
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        snapshotFlow { textFieldValue.text }
            .drop(1)
            .distinctUntilChanged()
            .collect { text ->
                hasEdited = true
                latestOnUpdate(text.trim())
            }
    }

    DisposableEffect(Unit) {
        onDispose {
            flushOnce()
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
                    onValueChange = { updated ->
                        if (updated.text != textFieldValue.text) {
                            hasEdited = true
                        }
                        textFieldValue = updated
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    visualTransformation = visualTransformation,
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
                                isSelected = NotesFormatAction.BOLD in activeActions,
                                onClick = { applyAction(NotesFormatAction.BOLD) },
                            )
                        }
                        item {
                            NotesFormatButton(
                                icon = Icons.Outlined.FormatItalic,
                                contentDescription = "Italic",
                                isSelected = NotesFormatAction.ITALIC in activeActions,
                                onClick = { applyAction(NotesFormatAction.ITALIC) },
                            )
                        }
                        item {
                            NotesFormatButton(
                                icon = Icons.Outlined.FormatUnderlined,
                                contentDescription = "Underline",
                                isSelected = NotesFormatAction.UNDERLINE in activeActions,
                                onClick = { applyAction(NotesFormatAction.UNDERLINE) },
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
                                isSelected = NotesFormatAction.BULLET_LIST in activeActions,
                                onClick = { applyAction(NotesFormatAction.BULLET_LIST) },
                            )
                        }
                        item {
                            NotesFormatButton(
                                icon = Icons.Outlined.FormatListNumbered,
                                contentDescription = "Numbered list",
                                isSelected = NotesFormatAction.NUMBERED_LIST in activeActions,
                                onClick = { applyAction(NotesFormatAction.NUMBERED_LIST) },
                            )
                        }
                    }

                    Text(
                        text = visibleLength.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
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
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
    val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(
                onClick = onClick,
                role = Role.Button,
            )
            .semantics { selected = isSelected },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .background(containerColor)
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
            )
        }
    }
}
