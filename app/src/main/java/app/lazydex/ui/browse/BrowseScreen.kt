package app.lazydex.ui.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lazydex.ui.components.KomikkuBadgeTitle
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.color
import app.lazydex.ui.components.icon
import app.lazydex.ui.components.komikkuTopAppBarColors
import org.koin.androidx.compose.koinViewModel

private const val SECONDARY_ALPHA = 0.78f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    onNavigateToCreateFromUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToManualAdd: () -> Unit = {},
    onNavigateToCreateManual: (String) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    viewModel: BrowseViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val clipboardManager = LocalClipboardManager.current

    val pasteFromClipboard: () -> Unit = {
        val clip = clipboardManager.getText()?.text
        if (!clip.isNullOrBlank()) {
            viewModel.updateSearchQuery(clip)
        } else {
            onShowMessage("Clipboard is empty")
        }
    }

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            TopAppBar(
                title = {
                    KomikkuBadgeTitle(
                        title = "Browse",
                        badge = null,
                    )
                },
                colors = komikkuTopAppBarColors(),
                scrollBehavior = scrollBehavior
            )
        },
        modifier = modifier
    ) { innerPadding ->
        BrowseContent(
            uiState = uiState,
            onSearchQueryChanged = { viewModel.updateSearchQuery(it) },
            onClearSearch = { viewModel.clearSearch() },
            onPasteClipboard = pasteFromClipboard,
            onNavigateToCreateFromUrl = onNavigateToCreateFromUrl,
            onNavigateToManualAdd = onNavigateToManualAdd,
            onNavigateToCreateManual = onNavigateToCreateManual,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }
}

@Composable
private fun BrowseContent(
    uiState: BrowseUiState,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onPasteClipboard: () -> Unit,
    onNavigateToCreateFromUrl: (String) -> Unit,
    onNavigateToManualAdd: () -> Unit,
    onNavigateToCreateManual: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val detectedSource = uiState.detectedSourceForUrl
    val trimmedQuery = uiState.searchQuery.trim()
    val isUrlInput = trimmedQuery.startsWith("http://", ignoreCase = true) ||
        trimmedQuery.startsWith("https://", ignoreCase = true)

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // 1. Komikku-style borderless pill search box
        item {
            BrowseSearchBox(
                searchQuery = uiState.searchQuery,
                onChangeSearchQuery = onSearchQueryChanged,
                onClearSearch = onClearSearch,
                onPasteClipboard = onPasteClipboard,
                onSubmit = {
                    if (detectedSource != null) {
                        onNavigateToCreateFromUrl(trimmedQuery)
                    } else if (trimmedQuery.isNotBlank()) {
                        onNavigateToCreateManual(trimmedQuery)
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        // 2. Contextual flat list rows matching Komikku's SourcesScreen / BaseBrowseItem
        if (detectedSource != null) {
            item {
                BrowseSectionHeader(text = "Source detected")
            }
            item {
                BrowseActionRow(
                    title = "Import from ${detectedSource.name}",
                    subtitle = "Tap to auto-fetch metadata",
                    icon = detectedSource.typeHint?.icon() ?: Icons.Default.Language,
                    iconTint = detectedSource.typeHint?.color() ?: MaterialTheme.colorScheme.primary,
                    trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                    onClick = { onNavigateToCreateFromUrl(trimmedQuery) }
                )
            }
        } else if (trimmedQuery.isNotBlank() && !isUrlInput) {
            item {
                BrowseSectionHeader(text = "Manual entry")
            }
            item {
                BrowseActionRow(
                    title = "Create manual entry for \"$trimmedQuery\"",
                    subtitle = "Tap to enter details manually, or paste a URL to auto-scrape",
                    icon = Icons.Default.Edit,
                    iconTint = MaterialTheme.colorScheme.primary,
                    trailingIcon = Icons.Default.Add,
                    onClick = { onNavigateToCreateManual(trimmedQuery) }
                )
            }
        } else {
            item {
                BrowseSectionHeader(text = "Quick actions")
            }
            item {
                BrowseActionRow(
                    title = "Paste URL from clipboard",
                    subtitle = "Auto-scrape MAL, AniList, MangaDex, IMDb, NovelUpdates, Royal Road",
                    icon = Icons.Default.ContentPaste,
                    iconTint = MaterialTheme.colorScheme.primary,
                    trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                    onClick = onPasteClipboard
                )
            }
            item {
                BrowseActionRow(
                    title = "Add entry manually",
                    subtitle = "Create a title without a web link",
                    icon = Icons.Default.Edit,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    trailingIcon = Icons.Default.Add,
                    onClick = onNavigateToManualAdd
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowseSearchBox(
    searchQuery: String,
    onChangeSearchQuery: (String) -> Unit,
    onClearSearch: () -> Unit,
    onPasteClipboard: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }

    val onClickCloseSearch: () -> Unit = {
        onClearSearch()
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    BasicTextField(
        value = searchQuery,
        onValueChange = onChangeSearchQuery,
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.isFocused },
        enabled = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onBackground,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
                keyboardController?.hide()
                onSubmit()
            }
        ),
        singleLine = true,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
        decorationBox = { innerTextField ->
            TextFieldDefaults.DecorationBox(
                value = searchQuery,
                innerTextField = innerTextField,
                enabled = true,
                singleLine = true,
                visualTransformation = VisualTransformation.None,
                interactionSource = remember { MutableInteractionSource() },
                placeholder = {
                    Text(
                        modifier = Modifier.alpha(SECONDARY_ALPHA),
                        text = "Search title or paste URL...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                leadingIcon = {
                    if (isFocused || searchQuery.isNotEmpty()) {
                        IconButton(onClick = onClickCloseSearch) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close",
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                        )
                    }
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            onClearSearch()
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear",
                            )
                        }
                    } else {
                        IconButton(onClick = onPasteClipboard) {
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = "Paste from clipboard",
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    errorIndicatorColor = Color.Transparent,
                    cursorColor = MaterialTheme.colorScheme.onBackground,
                ),
                contentPadding = PaddingValues(8.dp),
            )
        },
    )
}

@Composable
private fun BrowseSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        ),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun BrowseActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    trailingIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp),
        )
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .weight(1f),
        ) {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = subtitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.alpha(SECONDARY_ALPHA),
            )
        }
        Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
