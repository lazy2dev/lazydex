@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.komikkuTopAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.lazydex.ui.components.EmptyScreen

enum class SettingsDestination {
    APPEARANCE,
    TRACKING,
    DATA_AND_STORAGE,
    ABOUT,
    MANAGE_TYPES
}

data class SettingsSearchEntry(
    val destination: SettingsDestination,
    val screenTitle: String,
    val groupTitle: String?,
    val title: String,
    val subtitle: String? = null
)

data class SettingsSearchResult(
    val destination: SettingsDestination,
    val title: String,
    val breadcrumbs: String,
    val highlightKey: String
)

internal val SETTINGS_SEARCH_CATALOG: List<SettingsSearchEntry> = listOf(
    // Appearance
    SettingsSearchEntry(
        destination = SettingsDestination.APPEARANCE,
        screenTitle = "Appearance",
        groupTitle = null,
        title = "Theme mode",
        subtitle = "System, Light, or Dark"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.APPEARANCE,
        screenTitle = "Appearance",
        groupTitle = null,
        title = "Color preset",
        subtitle = "App accent color theme"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.APPEARANCE,
        screenTitle = "Appearance",
        groupTitle = "Options",
        title = "Pure black dark mode",
        subtitle = "AMOLED black background in dark theme"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.APPEARANCE,
        screenTitle = "Appearance",
        groupTitle = "Options",
        title = "Theme based on cover",
        subtitle = "Extract accent colors dynamically from media cover art"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.MANAGE_TYPES,
        screenTitle = "Manage types",
        groupTitle = null,
        title = "Manage types",
        subtitle = "Create custom types, hide or reorder tabs"
    ),

    // Tracking (active settings only, matching Komikku's enabled-only index)
    SettingsSearchEntry(
        destination = SettingsDestination.TRACKING,
        screenTitle = "Tracking",
        groupTitle = null,
        title = "Track on adding to library",
        subtitle = "Automatically track items when added to library"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.TRACKING,
        screenTitle = "Tracking",
        groupTitle = null,
        title = "Update tracker on progress change",
        subtitle = "Sync latest chapter, episode, or volume progress to tracker"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.TRACKING,
        screenTitle = "Tracking",
        groupTitle = null,
        title = "Update tracker when marked completed",
        subtitle = "Ask or automatically sync completed items"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.TRACKING,
        screenTitle = "Tracking",
        groupTitle = null,
        title = "Auto sync progress from trackers",
        subtitle = "Fetch latest progress from linked tracking services"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.TRACKING,
        screenTitle = "Tracking",
        groupTitle = "Services",
        title = "AniList",
        subtitle = "Connect AniList account and 2-way sync"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.TRACKING,
        screenTitle = "Tracking",
        groupTitle = "Content & privacy",
        title = "Blur 18+ Adult Covers",
        subtitle = "Obscure 18+ adult covers across library and details"
    ),

    // Data and storage
    SettingsSearchEntry(
        destination = SettingsDestination.DATA_AND_STORAGE,
        screenTitle = "Data and storage",
        groupTitle = null,
        title = DataAndStoragePreferenceKeys.STORAGE_LOCATION,
        subtitle = "Folder for automatic backups"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.DATA_AND_STORAGE,
        screenTitle = "Data and storage",
        groupTitle = "Backup and restore",
        title = DataAndStoragePreferenceKeys.AUTO_BACKUP_INTERVAL,
        subtitle = "Off, hourly, daily, or weekly"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.DATA_AND_STORAGE,
        screenTitle = "Data and storage",
        groupTitle = DataAndStoragePreferenceKeys.STORAGE_USAGE_GROUP,
        title = "Clear temporary cache",
        subtitle = "Free space from transient image & network cache"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.DATA_AND_STORAGE,
        screenTitle = "Data and storage",
        groupTitle = DataAndStoragePreferenceKeys.STORAGE_USAGE_GROUP,
        title = "Clean orphaned covers",
        subtitle = "Delete cached covers no longer linked to any library item"
    ),

    // About
    SettingsSearchEntry(
        destination = SettingsDestination.ABOUT,
        screenTitle = "About",
        groupTitle = null,
        title = "Version",
        subtitle = "Tap to copy diagnostics"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.ABOUT,
        screenTitle = "About",
        groupTitle = null,
        title = "Check for updates",
        subtitle = "GitHub releases"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.ABOUT,
        screenTitle = "About",
        groupTitle = null,
        title = "What's new",
        subtitle = "Recent commits & changelog"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.ABOUT,
        screenTitle = "About",
        groupTitle = null,
        title = "Open source licenses",
        subtitle = "Third-party libraries used in LazyDex"
    ),
    SettingsSearchEntry(
        destination = SettingsDestination.ABOUT,
        screenTitle = "About",
        groupTitle = null,
        title = "Privacy policy",
        subtitle = "Local-only storage & license statement"
    )
)

internal fun filterSettingsSearch(
    query: String,
    catalog: List<SettingsSearchEntry> = SETTINGS_SEARCH_CATALOG,
    isLtr: Boolean = true,
    limit: Int = 10
): List<SettingsSearchResult> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return emptyList()

    return catalog.asSequence()
        .filter { entry ->
            entry.title.contains(trimmed, ignoreCase = true) ||
                (entry.subtitle?.contains(trimmed, ignoreCase = true) == true)
        }
        .map { entry ->
            val breadcrumbs = if (entry.groupTitle.isNullOrBlank()) {
                entry.screenTitle
            } else if (isLtr) {
                "${entry.screenTitle} > ${entry.groupTitle}"
            } else {
                "${entry.groupTitle} < ${entry.screenTitle}"
            }
            SettingsSearchResult(
                destination = entry.destination,
                title = entry.title,
                breadcrumbs = breadcrumbs,
                highlightKey = entry.title
            )
        }
        .take(limit)
        .toList()
}

@Composable
fun SettingsSearchScreen(
    onBack: () -> Unit,
    onNavigateToResult: (SettingsDestination, highlightKey: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val softKeyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var searchQuery by rememberSaveable { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose {
            softKeyboardController?.hide()
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
    }

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Go back"
                            )
                        }
                    },
                    title = {
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { focusManager.clearFocus() }
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { innerTextField ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search settings...",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                                innerTextField()
                            }
                        )
                    },
                    actions = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    colors = komikkuTopAppBarColors(),
                    scrollBehavior = scrollBehavior
                )
                HorizontalDivider()
            }
        },
        modifier = modifier
    ) { contentPadding ->
        SettingsSearchResults(
            searchQuery = searchQuery,
            listState = listState,
            contentPadding = contentPadding,
            onItemClick = { result ->
                onNavigateToResult(result.destination, result.highlightKey)
            }
        )
    }
}

@Composable
private fun SettingsSearchResults(
    searchQuery: String,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onItemClick: (SettingsSearchResult) -> Unit
) {
    if (searchQuery.isBlank()) {
        EmptyScreen(
            message = "Search across Appearance, Tracking, Data and About",
            modifier = Modifier.padding(contentPadding)
        )
        return
    }

    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val results = remember(searchQuery, isLtr) {
        filterSettingsSearch(query = searchQuery, isLtr = isLtr)
    }

    Crossfade(targetState = results, label = "settings_search_results") { currentResults ->
        when {
            currentResults.isEmpty() -> {
                EmptyScreen(
                    message = "No results found",
                    modifier = Modifier.padding(contentPadding)
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = contentPadding,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    items(
                        items = currentResults,
                        key = { "${it.destination.name}-${it.title}" }
                    ) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onItemClick(item) }
                                .padding(horizontal = 24.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = item.title,
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 1,
                                fontWeight = FontWeight.Normal,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.breadcrumbs,
                                modifier = Modifier.paddingFromBaseline(top = 16.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}
