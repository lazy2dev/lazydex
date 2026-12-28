package app.lazydex.ui.details.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.lazydex.data.tracker.anilist.dto.AniListMedia
import app.lazydex.domain.model.MediaType
import app.lazydex.ui.components.CoverImage
import app.lazydex.ui.components.EmptyScreen
import app.lazydex.ui.components.EmptyScreenAction
import app.lazydex.ui.components.SearchToolbar
import app.lazydex.ui.components.ToolbarTooltipIconButton
import app.lazydex.ui.components.VerticalFastScroller
import java.util.Locale

private val HTML_TAG_REGEX = Regex("<[^>]*>")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackerSearchDialog(
    initialQuery: String,
    mediaType: MediaType,
    results: List<AniListMedia>,
    isSearching: Boolean,
    searchError: String?,
    onSearch: (String) -> Unit,
    onConfirmSelection: (Long) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var selected by remember { mutableStateOf<AniListMedia?>(null) }
    var hasSearched by remember { mutableStateOf(false) }
    var showManualIdDialog by remember { mutableStateOf(false) }

    val anilistType = mediaType.toAniListType()

    val dispatchQueryAndClearFocus: () -> Unit = {
        if (query.isNotBlank()) {
            selected = null
            hasSearched = true
            onSearch(query)
        }
        focusManager.clearFocus()
    }

    LaunchedEffect(Unit) {
        if (initialQuery.isNotBlank() && results.isEmpty() && !isSearching) {
            hasSearched = true
            onSearch(initialQuery)
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Scaffold(
            modifier = modifier
                .fillMaxSize()
                .imePadding(),
            topBar = {
                Column {
                    SearchToolbar(
                        searchQuery = query,
                        onChangeSearchQuery = { query = it.orEmpty() },
                        placeholderText = "Search AniList...",
                        onSearch = { dispatchQueryAndClearFocus() },
                        onClickCloseSearch = onDismissRequest,
                        onClearSearch = {
                            query = ""
                            selected = null
                        },
                        autoRequestFocus = false,
                        focusRequester = focusRequester,
                        actions = {
                            ToolbarTooltipIconButton(
                                icon = Icons.Default.Tag,
                                contentDescription = "Enter AniList ID manually",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                onClick = { showManualIdDialog = true },
                            )
                        },
                    )
                    HorizontalDivider()
                }
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = selected != null,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = slideOutVertically { it / 2 } + fadeOut(),
                ) {
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .fillMaxWidth(),
                    ) {
                        Button(
                            onClick = {
                                selected?.let { onConfirmSelection(it.id.toLong()) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            elevation = ButtonDefaults.elevatedButtonElevation(),
                        ) {
                            Text(text = "Track")
                        }
                    }
                }
            },
        ) { innerPadding ->
            when {
                isSearching -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                searchError != null -> {
                    EmptyScreen(
                        message = searchError,
                        actions = listOf(
                            EmptyScreenAction(
                                label = "Retry",
                                icon = Icons.Outlined.Refresh,
                                onClick = { dispatchQueryAndClearFocus() },
                            )
                        ),
                        modifier = Modifier.padding(innerPadding),
                    )
                }

                hasSearched && results.isEmpty() -> {
                    EmptyScreen(
                        message = "No results found",
                        modifier = Modifier.padding(innerPadding),
                    )
                }

                !hasSearched && results.isEmpty() && query.isBlank() -> {
                    EmptyScreen(
                        message = "Search AniList by title or enter an ID",
                        modifier = Modifier.padding(innerPadding),
                    )
                }

                else -> {
                    val listState = rememberLazyListState()
                    VerticalFastScroller(
                        listState = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(
                                items = results,
                                key = { it.id },
                            ) { media ->
                                SearchResultItem(
                                    media = media,
                                    anilistType = anilistType,
                                    selected = media.id == selected?.id,
                                    onClick = {
                                        focusManager.clearFocus()
                                        selected = if (selected?.id == media.id) null else media
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManualIdDialog) {
        ManualAniListIdDialog(
            onConfirm = { id ->
                showManualIdDialog = false
                onConfirmSelection(id)
            },
            onDismiss = { showManualIdDialog = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchResultItem(
    media: AniListMedia,
    anilistType: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val title = media.title?.best ?: "Untitled"
    val type = formatEnumLabel(media.format)
    val status = formatEnumLabel(media.status)
    val startDate = formatFuzzyDate(media.startDate?.year, media.startDate?.month, media.startDate?.day)
    val description = media.description
        ?.replace(HTML_TAG_REGEX, "")
        ?.trim()
        .orEmpty()

    val shape = RoundedCornerShape(16.dp)
    val borderColor = if (selected) MaterialTheme.colorScheme.outline else Color.Transparent
    var dropDownMenuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(
                width = 2.dp,
                color = borderColor,
                shape = shape,
            )
            .combinedClickable(
                onLongClick = { dropDownMenuExpanded = true },
                onClick = onClick,
            )
            .padding(12.dp),
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Selected",
                modifier = Modifier.align(Alignment.TopEnd),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Column {
            Row {
                CoverImage(
                    coverImagePath = "",
                    coverImageUrl = media.coverImage?.best,
                    title = title,
                    modifier = Modifier.size(width = 68.dp, height = 96.dp),
                    shape = RoundedCornerShape(8.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        modifier = Modifier.padding(end = 28.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    DropdownMenu(
                        expanded = dropDownMenuExpanded,
                        onDismissRequest = { dropDownMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Copy title") },
                            onClick = {
                                dropDownMenuExpanded = false
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText(title, title))
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Open in browser") },
                            onClick = {
                                dropDownMenuExpanded = false
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://anilist.co/$anilistType/${media.id}")),
                                    )
                                } catch (_: Exception) {}
                            },
                        )
                    }
                    if (type.isNotBlank()) {
                        SearchResultItemDetails(title = "Type", text = type)
                    }
                    if (startDate.isNotBlank()) {
                        SearchResultItemDetails(title = "Started", text = startDate)
                    }
                    if (status.isNotBlank()) {
                        SearchResultItemDetails(title = "Status", text = status)
                    }
                    val score = media.averageScore
                    if (score != null && score > 0) {
                        SearchResultItemDetails(title = "Score", text = "$score%")
                    }
                }
            }
            if (description.isNotBlank()) {
                Text(
                    text = description,
                    modifier = Modifier
                        .paddingFromBaseline(top = 24.dp)
                        .alpha(0.78f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun SearchResultItemDetails(
    title: String,
    text: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            maxLines = 1,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = text,
            modifier = Modifier
                .weight(1f)
                .alpha(0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ManualAniListIdDialog(
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var manualIdText by remember { mutableStateOf("") }
    val parsedId = manualIdText.toLongOrNull()
    val isValid = parsedId != null && parsedId > 0L
    val isError = manualIdText.isNotBlank() && !isValid
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enter AniList ID") },
        text = {
            OutlinedTextField(
                value = manualIdText,
                onValueChange = { manualIdText = it.filter(Char::isDigit) },
                label = { Text("AniList Media ID") },
                placeholder = { Text("e.g. 140101") },
                isError = isError,
                supportingText = if (isError) {
                    { Text("Enter a positive numeric ID") }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    parsedId?.takeIf { it > 0L }?.let(onConfirm)
                },
                enabled = isValid,
            ) {
                Text("Link")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

private fun formatEnumLabel(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return raw.replace('_', ' ')
        .lowercase(Locale.getDefault())
        .split(' ')
        .joinToString(" ") { part ->
            part.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
            }
        }
}

private fun formatFuzzyDate(year: Int?, month: Int?, day: Int?): String {
    if (year == null) return ""
    return when {
        month != null && day != null -> String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
        month != null -> String.format(Locale.US, "%04d-%02d", year, month)
        else -> year.toString()
    }
}
