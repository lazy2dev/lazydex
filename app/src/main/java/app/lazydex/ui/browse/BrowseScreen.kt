package app.lazydex.ui.browse

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.lazydex.scraper.MAX_URL_LENGTH
import app.lazydex.ui.components.EmptyScreen
import app.lazydex.ui.components.EmptyScreenAction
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
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var hasClipboardText by remember { mutableStateOf(false) }

    // Read MIME metadata only on resume to avoid Android 12+ clipboard paste toasts.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val systemClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val desc = systemClipboard?.primaryClipDescription
        hasClipboardText = desc != null && (
            desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
                desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
        )
    }

    val pasteFromClipboard: () -> Unit = {
        val clip = clipboardManager.getText()?.text
        when {
            clip.isNullOrBlank() -> onShowMessage("Clipboard is empty")
            clip.length > MAX_URL_LENGTH -> onShowMessage("URL exceeds $MAX_URL_LENGTH characters")
            else -> viewModel.updateSearchQuery(clip)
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
            hasClipboardText = hasClipboardText,
            onSearchQueryChanged = { viewModel.updateSearchQuery(it) },
            onClearSearch = { viewModel.clearSearch() },
            onPasteClipboard = pasteFromClipboard,
            onNavigateToCreateFromUrl = onNavigateToCreateFromUrl,
            onNavigateToManualAdd = onNavigateToManualAdd,
            onNavigateToCreateManual = onNavigateToCreateManual,
            onShowMessage = onShowMessage,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }
}

@Composable
private fun BrowseContent(
    uiState: BrowseUiState,
    hasClipboardText: Boolean,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onPasteClipboard: () -> Unit,
    onNavigateToCreateFromUrl: (String) -> Unit,
    onNavigateToManualAdd: () -> Unit,
    onNavigateToCreateManual: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val trimmedQuery = uiState.searchQuery.trim()
    val normalizedUrl = uiState.normalizedUrl
    val detectedSource = uiState.detectedSourceForUrl

    Column(modifier = modifier.fillMaxSize()) {
        BrowseSearchBox(
            searchQuery = uiState.searchQuery,
            onChangeSearchQuery = onSearchQueryChanged,
            onClearSearch = onClearSearch,
            onPasteClipboard = onPasteClipboard,
            canSubmit = uiState.urlError == null && trimmedQuery.isNotBlank(),
            focusRequester = focusRequester,
            onSubmit = {
                when {
                    trimmedQuery.isBlank() -> onShowMessage("Paste a URL or enter a title")
                    uiState.urlError != null -> Unit
                    normalizedUrl != null && detectedSource != null -> onNavigateToCreateFromUrl(normalizedUrl)
                    else -> onNavigateToCreateManual(trimmedQuery)
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        if (uiState.urlError != null) {
            WarningBanner(message = uiState.urlError)
            EmptyScreen(
                message = "Invalid URL",
                actions = listOf(
                    EmptyScreenAction(
                        label = "Clear input",
                        icon = Icons.Default.Close,
                        onClick = {
                            onClearSearch()
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        },
                    )
                ),
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    normalizedUrl != null && detectedSource != null -> {
                        val hostSubtitle = runCatching {
                            Uri.parse(normalizedUrl).host?.removePrefix("www.")
                        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Tap to auto-fetch metadata"
                        item {
                            ListGroupHeader(text = "Source detected")
                        }
                        item {
                            BrowseActionRow(
                                title = "Import from ${detectedSource.name}",
                                subtitle = hostSubtitle,
                                icon = detectedSource.typeHint?.icon() ?: Icons.Default.Language,
                                iconTint = detectedSource.typeHint?.color() ?: MaterialTheme.colorScheme.primary,
                                trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                                onClick = { onNavigateToCreateFromUrl(normalizedUrl) },
                            )
                        }
                    }

                    trimmedQuery.isNotBlank() -> {
                        item {
                            ListGroupHeader(text = "Manual entry")
                        }
                        item {
                            BrowseActionRow(
                                title = "Create manual entry for \"$trimmedQuery\"",
                                subtitle = "Tap to enter details manually, or paste a URL to auto-scrape",
                                icon = Icons.Default.Edit,
                                iconTint = MaterialTheme.colorScheme.primary,
                                trailingIcon = Icons.Default.Add,
                                onClick = { onNavigateToCreateManual(trimmedQuery) },
                            )
                        }
                    }

                    else -> {
                        item {
                            ListGroupHeader(text = "Quick actions", count = 2)
                        }
                        item {
                            BrowseActionRow(
                                title = "Paste URL from clipboard",
                                subtitle = "Check clipboard for an http:// or https:// link",
                                icon = Icons.Default.ContentPaste,
                                iconTint = MaterialTheme.colorScheme.primary,
                                trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                                badgeText = if (hasClipboardText) "Ready" else null,
                                onClick = onPasteClipboard,
                            )
                        }
                        item {
                            BrowseActionRow(
                                title = "Add entry manually",
                                subtitle = "Create a title without a web link",
                                icon = Icons.Default.Edit,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                trailingIcon = Icons.Default.Add,
                                onClick = onNavigateToManualAdd,
                            )
                        }

                        if (uiState.availableSources.isNotEmpty()) {
                            item {
                                ListGroupHeader(
                                    text = "Built-in scrapers",
                                    count = uiState.availableSources.size,
                                )
                            }
                            items(
                                items = uiState.availableSources,
                                key = { it.id },
                            ) { source ->
                                BrowseScraperRow(
                                    title = source.name,
                                    subtitle = if (source.baseUrl.isNotBlank()) {
                                        source.baseUrl
                                    } else {
                                        "Any http/https webpage (API fast-path for AniList & MangaDex)"
                                    },
                                    icon = source.typeHint?.icon() ?: Icons.Default.Language,
                                    iconTint = source.typeHint?.color() ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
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
    canSubmit: Boolean,
    focusRequester: FocusRequester,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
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
            color = MaterialTheme.colorScheme.onSurface,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                if (canSubmit) {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
                onSubmit()
            }
        ),
        singleLine = true,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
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
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    errorIndicatorColor = Color.Transparent,
                    cursorColor = MaterialTheme.colorScheme.onSurface,
                ),
                contentPadding = PaddingValues(8.dp),
            )
        },
    )
}

@Composable
private fun ListGroupHeader(
    text: String,
    modifier: Modifier = Modifier,
    tonalElevation: Dp = 0.dp,
    count: Int? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        tonalElevation = tonalElevation,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (count != null) {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Text("$count")
                }
            }
        }
    }
}

@Composable
private fun WarningBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = message,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        color = MaterialTheme.colorScheme.onErrorContainer,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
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
    badgeText: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (badgeText != null) {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(badgeText)
                    }
                }
            }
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

@Composable
private fun BrowseScraperRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
                .padding(start = 16.dp)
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
    }
}
