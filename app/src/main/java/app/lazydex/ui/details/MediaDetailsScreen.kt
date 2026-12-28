package app.lazydex.ui.details

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.isBuiltInTypeId
import app.lazydex.ui.components.EmptyScreen
import app.lazydex.ui.components.EmptyScreenAction
import app.lazydex.ui.components.normalizeCountryBadge
import app.lazydex.ui.components.resolveFormatName
import app.lazydex.ui.components.typeOutlinedIconForKey
import app.lazydex.ui.details.components.DuplicateMediaDialog
import app.lazydex.ui.details.components.EditCoverAction
import app.lazydex.ui.details.components.MediaActionRow
import app.lazydex.ui.details.components.MediaCoverDialog
import app.lazydex.ui.details.components.MediaDescriptionSection
import app.lazydex.ui.details.components.MediaDetailsSkeleton
import app.lazydex.ui.details.components.MediaInfoHeader
import app.lazydex.ui.details.components.MediaNotesScreen
import app.lazydex.ui.details.components.MediaTrackerSyncDialog
import app.lazydex.ui.details.components.TrackerSearchDialog
import app.lazydex.ui.details.components.MediaTrackingSection
import app.lazydex.ui.details.components.TrackClassificationSelector
import app.lazydex.ui.details.components.TrackDateSelector
import app.lazydex.ui.details.components.TrackProgressSelector
import app.lazydex.ui.details.components.TrackScoreSelector
import app.lazydex.ui.details.components.TrackStatusSelector
import app.lazydex.ui.details.components.normalizeInitialFormatId
import app.lazydex.ui.details.components.resolveProgressDialogTitle
import app.lazydex.ui.details.components.saveCoverToGallery
import app.lazydex.ui.details.components.shareCover
import app.lazydex.ui.theme.coverColorScheme
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private sealed interface ActiveDialog {
    data object Classification : ActiveDialog
    data object Status : ActiveDialog
    data object Progress : ActiveDialog
    data object Score : ActiveDialog
    data object StartDate : ActiveDialog
    data object FinishDate : ActiveDialog
    data object Notes : ActiveDialog
    data object CoverViewer : ActiveDialog
    data object Cover : ActiveDialog
    data object SourceUrl : ActiveDialog
    data object Sync : ActiveDialog
    data object TrackerSearch : ActiveDialog
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaDetailsScreen(
    itemId: String? = null,
    initialUrl: String? = null,
    onBack: () -> Unit,
    onNavigateToTracking: (() -> Unit)? = null,
    onOpenExistingItem: (String) -> Unit = {},
    viewModel: MediaDetailsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val okHttpClient: OkHttpClient = koinInject()
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var activeDialog by remember { mutableStateOf<ActiveDialog?>(null) }
    var returnToSyncAfterSelector by remember { mutableStateOf(false) }
    val dismissSelector: () -> Unit = {
        activeDialog = if (returnToSyncAfterSelector) {
            returnToSyncAfterSelector = false
            ActiveDialog.Sync
        } else {
            null
        }
    }
    var isSynopsisExpanded by remember { mutableStateOf(false) }

    var isEditing by rememberSaveable { mutableStateOf(state.isNew) }
    LaunchedEffect(state.isNew, state.isNotFound) {
        if (state.isNotFound) {
            isEditing = false
        } else if (state.isNew) {
            isEditing = true
        }
    }

    DisposableEffect(isEditing) {
        viewModel.setMetadataSheetOpen(isEditing)
        onDispose {
            viewModel.setMetadataSheetOpen(false)
        }
    }

    var draftTitle by rememberSaveable { mutableStateOf(state.title) }
    var draftAuthor by rememberSaveable { mutableStateOf(state.author) }
    var draftDescription by rememberSaveable { mutableStateOf(state.description) }
    var draftFormatId by rememberSaveable { mutableStateOf(state.formatId) }
    var draftCountryOfOrigin by rememberSaveable { mutableStateOf(state.countryOfOrigin) }
    var draftTotalItems by rememberSaveable { mutableStateOf(state.totalItems) }
    var draftSecondaryProgressTotal by rememberSaveable { mutableStateOf(state.secondaryProgressTotal) }
    var draftVolumesEnabled by rememberSaveable { mutableStateOf(state.hasSecondaryProgress) }
    var draftIsAdult by rememberSaveable { mutableStateOf(state.isAdult) }
    var draftSourceUrl by rememberSaveable { mutableStateOf(state.sourceUrl) }
    var draftMediaType by rememberSaveable { mutableStateOf(state.mediaType) }
    var draftTypeId by rememberSaveable { mutableStateOf(state.typeId) }
    var draftRepeat by rememberSaveable { mutableIntStateOf(state.repeat) }
    var draftGenres by rememberSaveable { mutableStateOf(state.genres) }
    var draftTags by rememberSaveable { mutableStateOf(state.tags) }

    fun resetDraftsFromState() {
        draftTitle = state.title
        draftAuthor = state.author
        draftDescription = state.description
        draftFormatId = state.formatId
        draftCountryOfOrigin = state.countryOfOrigin
        draftTotalItems = state.totalItems
        draftSecondaryProgressTotal = state.secondaryProgressTotal
        draftVolumesEnabled = state.hasSecondaryProgress
        draftIsAdult = state.isAdult
        draftSourceUrl = state.sourceUrl
        draftMediaType = state.mediaType
        draftTypeId = state.typeId
        draftRepeat = state.repeat
        draftGenres = state.genres
        draftTags = state.tags
    }

    var hasInitializedDrafts by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.isLoading, state.title) {
        if (!state.isLoading && !hasInitializedDrafts) {
            hasInitializedDrafts = true
            resetDraftsFromState()
        }
    }

    var handledScrapeVersion by remember { mutableIntStateOf(state.scrapeVersion) }
    LaunchedEffect(state.scrapeVersion) {
        if (state.scrapeVersion != handledScrapeVersion) {
            handledScrapeVersion = state.scrapeVersion
            draftMediaType = state.mediaType
            draftTypeId = state.typeId
            draftFormatId = state.formatId
            draftCountryOfOrigin = state.countryOfOrigin
            draftTitle = state.title
            draftAuthor = state.author
            draftTotalItems = state.totalItems
            draftSecondaryProgressTotal = state.secondaryProgressTotal
            draftVolumesEnabled = state.hasSecondaryProgress
            draftDescription = state.description
            draftIsAdult = state.isAdult
            draftGenres = state.genres
            draftTags = state.tags
            if (state.sourceUrl.isNotBlank()) {
                draftSourceUrl = state.sourceUrl
            }
        }
    }

    LaunchedEffect(state.scrapeError) {
        state.scrapeError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearScrapeError()
        }
    }

    fun enterEditMode() {
        resetDraftsFromState()
        isEditing = true
    }

    val isDirty by remember(
        isEditing, draftTitle, draftAuthor, draftDescription, draftFormatId, draftCountryOfOrigin,
        draftTotalItems, draftSecondaryProgressTotal, draftVolumesEnabled,
        draftIsAdult, draftSourceUrl, draftMediaType, draftTypeId,
        draftRepeat, draftGenres, draftTags, state
    ) {
        derivedStateOf {
            if (!isEditing) false
            else {
                val baseTypeName = state.availableTypes.firstOrNull { it.id.equals(state.typeId, ignoreCase = true) }?.name
                    ?: state.mediaType.displayName
                val draftTypeName = state.availableTypes.firstOrNull { it.id.equals(draftTypeId, ignoreCase = true) }?.name
                    ?: draftMediaType.displayName
                val normDraftFmt = normalizeInitialFormatId(draftTypeId, draftTypeName, draftMediaType, draftFormatId)
                val normStateFmt = normalizeInitialFormatId(state.typeId, baseTypeName, state.mediaType, state.formatId)
                draftTitle.trim() != state.title.trim() ||
                    draftAuthor.trim() != state.author.trim() ||
                    draftDescription.trim() != state.description.trim() ||
                    normDraftFmt != normStateFmt ||
                    normalizeCountryBadge(draftCountryOfOrigin) != normalizeCountryBadge(state.countryOfOrigin) ||
                    draftTotalItems.trim() != state.totalItems.trim() ||
                    draftSecondaryProgressTotal.trim() != state.secondaryProgressTotal.trim() ||
                    draftVolumesEnabled != state.volumesEnabled ||
                    draftIsAdult != state.isAdult ||
                    draftSourceUrl.trim() != state.sourceUrl.trim() ||
                    draftMediaType != state.mediaType ||
                    draftTypeId != state.typeId ||
                    draftRepeat != state.repeat ||
                    draftGenres != state.genres ||
                    draftTags != state.tags
            }
        }
    }

    var showInlineDiscardDialog by remember { mutableStateOf(false) }
    var showDisableConfirmDialog by remember { mutableStateOf(false) }

    fun handleCancelEdit() {
        if (isDirty) {
            showInlineDiscardDialog = true
        } else {
            if (state.isNew) {
                onBack()
            } else {
                isEditing = false
            }
        }
    }

    val urlInvalid = !isHttpUrlValidOrBlank(draftSourceUrl)
    val titleBlank = draftTitle.trim().isBlank()

    fun tryCommit(): Boolean {
        if (state.isScraping) {
            scope.launch { snackbarHostState.showSnackbar("Wait for metadata fetch to finish") }
            return false
        }
        val ok = viewModel.commitMetadataEdits(
            sourceUrl = draftSourceUrl,
            mediaType = draftMediaType,
            formatId = draftFormatId,
            title = draftTitle,
            author = draftAuthor,
            totalItems = draftTotalItems,
            description = draftDescription,
            isAdult = draftIsAdult,
            secondaryProgressTotal = if (draftVolumesEnabled) draftSecondaryProgressTotal else "",
            genres = draftGenres,
            tags = draftTags,
            typeId = draftTypeId,
            repeat = draftRepeat,
            volumesEnabled = draftVolumesEnabled,
            countryOfOrigin = draftCountryOfOrigin,
        )
        if (!ok) {
            focusManager.clearFocus()
            return false
        }
        if (state.isNew) {
            viewModel.save(exitOnSuccess = true)
        } else {
            isEditing = false
        }
        return true
    }

    LaunchedEffect(itemId, initialUrl) {
        if (itemId != null || initialUrl != null) {
            viewModel.initialize(itemId, initialUrl)
        }
    }

    LaunchedEffect(state.isDone) {
        if (state.isDone) {
            onBack()
        }
    }

    LaunchedEffect(state.errorMsg) {
        state.errorMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.setError(null)
        }
    }

    BackHandler {
        if (isEditing) {
            handleCancelEdit()
        } else if (viewModel.onBackPress()) {
            onBack()
        }
    }

    var headerHeightPx by remember { mutableIntStateOf(0) }
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val fallbackThresholdPx = remember(density) { with(density) { 180.dp.roundToPx() } }

    val isHeaderScrolledOut by remember {
        derivedStateOf {
            val threshold = if (headerHeightPx > 0 && topBarHeightPx > 0) {
                (headerHeightPx - topBarHeightPx).coerceAtLeast(1)
            } else {
                fallbackThresholdPx
            }
            scrollState.value >= threshold
        }
    }

    val titleAlpha by animateFloatAsState(
        targetValue = if (isHeaderScrolledOut) 1f else 0f,
        label = "TopAppBarTitleAlpha"
    )
    val backgroundAlpha by animateFloatAsState(
        targetValue = if (scrollState.value > 0) 1f else 0f,
        label = "TopAppBarBackgroundAlpha"
    )

    val baseColorScheme = MaterialTheme.colorScheme
    val effectiveColorScheme = remember(state.coverTheming, state.seedColor, baseColorScheme) {
        if (state.coverTheming && state.seedColor != null) {
            coverColorScheme(
                seedColor = state.seedColor!!,
                isDark = baseColorScheme.background.luminance() < 0.5f,
                base = baseColorScheme
            )
        } else {
            baseColorScheme
        }
    }

    MaterialTheme(colorScheme = effectiveColorScheme) {
        Scaffold(
            topBar = {
                TopAppBar(
                    modifier = Modifier.onGloballyPositioned { topBarHeightPx = it.size.height },
                    title = {
                        Text(
                            text = (if (isEditing) draftTitle else state.title).ifBlank { "Media Details" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.alpha(titleAlpha)
                        )
                    },
                    navigationIcon = {
                        if (isEditing) {
                            IconButton(onClick = { handleCancelEdit() }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Cancel edit"
                                )
                            }
                        } else {
                            IconButton(onClick = {
                                if (viewModel.onBackPress()) onBack()
                            }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    },
                    actions = {
                        if (isEditing) {
                            IconButton(
                                onClick = { activeDialog = ActiveDialog.SourceUrl },
                                enabled = !state.isScraping
                            ) {
                                if (state.isScraping) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Link,
                                        contentDescription = "Source URL",
                                        tint = if (draftSourceUrl.isNotBlank() && !urlInvalid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            IconButton(
                                onClick = { tryCommit() },
                                enabled = !state.isScraping && !state.isSaving
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Save changes",
                                    tint = if (isDirty || state.isNew) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                    }
                                )
                            }
                        } else if (!state.isNotFound) {
                            var menuExpanded by remember { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(
                                        imageVector = Icons.Outlined.MoreVert,
                                        contentDescription = "Options"
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    if (state.sourceUrl.isNotBlank()) {
                                        DropdownMenuItem(
                                            text = { Text("Open source URL") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.OpenInBrowser,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                try {
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(state.sourceUrl))
                                                    context.startActivity(intent)
                                                } catch (e: Exception) {
                                                    scope.launch { snackbarHostState.showSnackbar("Cannot open URL") }
                                                }
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Edit notes") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.EditNote,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            activeDialog = ActiveDialog.Notes
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Edit Source URL") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Link,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            activeDialog = ActiveDialog.SourceUrl
                                        }
                                    )
                                    if (!state.isNew) {
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.Delete,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                viewModel.showDeleteConfirm(true)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp).copy(alpha = backgroundAlpha)
                    )
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            if (state.isLoading) {
                MediaDetailsSkeleton(topPadding = innerPadding.calculateTopPadding())
            } else if (state.isNotFound) {
                EmptyScreen(
                    message = "Entry not found",
                    actions = listOf(
                        EmptyScreenAction(
                            label = "Go Back",
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            onClick = onBack,
                        )
                    ),
                    modifier = Modifier.padding(innerPadding),
                )
            } else {
                val activeMediaType = if (isEditing) draftMediaType else state.mediaType
                val activeTypeId = if (isEditing) draftTypeId else state.typeId
                val activeTypeConfig = state.availableTypes.firstOrNull { it.id.equals(activeTypeId, ignoreCase = true) }
                val activeFormatId = if (isEditing) draftFormatId else state.formatId
                val activeCountry = if (isEditing) draftCountryOfOrigin else state.countryOfOrigin
                val dynamicFormats by remember(activeTypeId) {
                    viewModel.observeFormatsForType(activeTypeId)
                }.collectAsState(initial = if (activeTypeId == state.typeId) state.availableFormats else emptyList())

                val baseTypeName = activeTypeConfig?.name ?: activeMediaType.displayName
                val cleanFormatForLabel = normalizeInitialFormatId(
                    typeId = activeTypeId,
                    typeName = baseTypeName,
                    mediaType = activeMediaType,
                    formatId = activeFormatId,
                )?.takeIf { !it.startsWith("typ_", ignoreCase = true) }
                val classificationLabel = when {
                    !isBuiltInTypeId(activeTypeId) -> baseTypeName
                    cleanFormatForLabel == null && activeMediaType != MediaType.MANGA -> baseTypeName
                    else -> resolveFormatName(
                        typeId = activeTypeId,
                        extraFormat = cleanFormatForLabel,
                        mediaType = activeMediaType,
                        countryOfOrigin = activeCountry,
                    ).ifBlank { baseTypeName }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(scrollState)
                        .padding(bottom = innerPadding.calculateBottomPadding() + 16.dp)
                ) {
                    // 1. Media Info Header (Backdrop + Cover + Title + Metadata)
                    val effectiveObscured = (if (isEditing) draftIsAdult else state.isAdult) && state.blurAdultCovers
                    MediaInfoHeader(
                        modifier = Modifier.onGloballyPositioned { headerHeightPx = it.size.height },
                        title = if (isEditing) draftTitle else state.title,
                        author = if (isEditing) draftAuthor else state.author,
                        sourceUrl = if (isEditing) draftSourceUrl else state.sourceUrl,
                        coverImagePath = state.coverImagePath,
                        coverImageUrl = state.coverImageUrl,
                        bannerUrl = state.bannerImage,
                        onCoverClick = {
                            if (isEditing) {
                                activeDialog = ActiveDialog.Cover
                            } else if (!effectiveObscured) {
                                activeDialog = ActiveDialog.CoverViewer
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Adult cover blur is enabled in Appearance")
                                }
                            }
                        },
                        isUpdatingCover = state.isUpdatingArtwork,
                        isObscured = effectiveObscured,
                        topPadding = innerPadding.calculateTopPadding(),
                        isEditing = isEditing,
                        onTitleChange = { draftTitle = it },
                        onAuthorChange = { draftAuthor = it },
                        onSourceClick = { activeDialog = ActiveDialog.SourceUrl },
                        titleError = isEditing && titleBlank,
                    )

                    // 2. Action Row (Type/Format, Updated X, Sync, Edit)
                    MediaActionRow(
                        inLibrary = !state.isNew,
                        classificationLabel = classificationLabel,
                        classificationIcon = typeOutlinedIconForKey(activeTypeConfig?.icon, activeTypeId),
                        onClassificationClick = {
                            activeDialog = ActiveDialog.Classification
                        },
                        lastUpdatedMillis = state.lastUpdated,
                        onUpdatedClick = {
                            val dateStr = java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", java.util.Locale.getDefault())
                                .format(java.util.Date(state.lastUpdated))
                            scope.launch { snackbarHostState.showSnackbar("Last updated: $dateStr") }
                        },
                        isSynced = state.anilistSyncStatus == "SYNCED",
                        onSyncClick = {
                            activeDialog = if (!state.isNew && state.isAnilistLoggedIn && state.anilistMediaId == null) {
                                ActiveDialog.TrackerSearch
                            } else {
                                ActiveDialog.Sync
                            }
                        },
                        onEditClick = {
                            if (isEditing) {
                                handleCancelEdit()
                            } else {
                                enterEditMode()
                            }
                        },
                        isEditing = isEditing,
                        isDirty = isDirty,
                    )

                    // Suggested AniList Tracker Match Banner
                    state.suggestedTracker?.let { suggestion ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CloudSync,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Suggested AniList Match",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "Found matching AniList entry \"${suggestion.title}\"${if (suggestion.progress > 0) " at progress ${suggestion.progress.toInt()}" else ""}. Link tracker?",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(onClick = { viewModel.dismissTrackerSuggestion() }) {
                                        Text("Dismiss")
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(onClick = { viewModel.acceptTrackerSuggestion() }) {
                                        Text("Link Tracker")
                                    }
                                }
                            }
                        }
                    }

                    // 3. Expandable Description & Genre Chips
                    MediaDescriptionSection(
                        description = if (isEditing) draftDescription else state.description,
                        genres = if (isEditing) draftGenres else state.genres,
                        tags = if (isEditing) draftTags else state.tags,
                        isExpanded = isSynopsisExpanded,
                        onToggleExpand = { isSynopsisExpanded = !isSynopsisExpanded },
                        isEditing = isEditing,
                        onDescriptionChange = { draftDescription = it },
                        onRemoveGenre = { genre -> draftGenres = draftGenres.filterNot { it == genre } },
                        onRemoveTag = { tag -> draftTags = draftTags.filterNot { it == tag } },
                        onAddChips = { isGenre, newItems ->
                            if (isGenre) {
                                val existingLower = draftGenres.map { it.lowercase() }.toSet()
                                val toAdd = newItems.filter { it.lowercase() !in existingLower }
                                draftGenres = draftGenres + toAdd
                            } else {
                                val existingLower = draftTags.map { it.lowercase() }.toSet()
                                val toAdd = newItems.filter { it.lowercase() !in existingLower }
                                draftTags = draftTags + toAdd
                            }
                        },
                    )

                    // 4. Tracking Matrix & Personal Notes
                    MediaTrackingSection(
                        mediaType = if (isEditing) draftMediaType else state.mediaType,
                        userStatus = state.userStatus,
                        currentProgress = state.parsedProgress ?: 0,
                        totalItems = if (isEditing) draftTotalItems.toIntOrNull() else state.parsedTotal,
                        rating = state.rating,
                        startDate = state.startDate,
                        endDate = state.endDate,
                        hasSecondaryProgress = if (isEditing) draftVolumesEnabled else state.hasSecondaryProgress,
                        secondaryUnitName = state.resolvedConfig?.secondaryUnitName,
                        secondaryProgress = state.secondaryProgress,
                        secondaryProgressTotal = if (isEditing) draftSecondaryProgressTotal else state.secondaryProgressTotal,
                        notes = state.notes,
                        repeatCount = if (isEditing) draftRepeat else state.repeat,
                        onStatusClick = { activeDialog = ActiveDialog.Status },
                        onProgressClick = { activeDialog = ActiveDialog.Progress },
                        onScoreClick = { activeDialog = ActiveDialog.Score },
                        onStartDateClick = { activeDialog = ActiveDialog.StartDate },
                        onEndDateClick = { activeDialog = ActiveDialog.FinishDate },
                        onNotesClick = { activeDialog = ActiveDialog.Notes },
                        isEditing = isEditing,
                        typeId = activeTypeId,
                        primaryUnitName = activeTypeConfig?.unitName ?: state.resolvedConfig?.unitName,
                    )
                }
            }
        }

        // =========================================================================
        // MODAL DIALOGS (1:1 KOMIKKU TRACK SELECTORS)
        // =========================================================================

        if (state.duplicateCandidates.isNotEmpty()) {
            DuplicateMediaDialog(
                targetTitle = state.title.trim().ifBlank { draftTitle.trim() },
                duplicates = state.duplicateCandidates,
                blurAdultCovers = state.blurAdultCovers,
                onDismissRequest = { viewModel.dismissDuplicateDialog() },
                onConfirm = { viewModel.confirmSaveAnyway() },
                onOpenMedia = { existingItem ->
                    viewModel.dismissDuplicateDialog()
                    onOpenExistingItem(existingItem.id)
                },
            )
        }

        when (activeDialog) {
            ActiveDialog.Classification -> {
                val activeType = if (isEditing) draftMediaType else state.mediaType
                val activeTypeId = if (isEditing) draftTypeId else state.typeId
                val activeFmt = if (isEditing) draftFormatId else state.formatId
                val activeCountry = if (isEditing) draftCountryOfOrigin else state.countryOfOrigin
                val activeAdult = if (isEditing) draftIsAdult else state.isAdult
                val activeVolumes = if (isEditing) draftVolumesEnabled else state.volumesEnabled
                TrackClassificationSelector(
                    currentType = activeType,
                    currentTypeId = activeTypeId,
                    availableTypes = state.availableTypes,
                    currentFormatId = activeFmt,
                    currentCountryOfOrigin = activeCountry,
                    currentIsAdult = activeAdult,
                    currentVolumesEnabled = activeVolumes,
                    repeatCount = if (isEditing) draftRepeat else state.repeat,
                    initialFormats = state.availableFormats,
                    observeFormatsForType = viewModel::observeFormatsForType,
                    onConfirmed = { typeId, mediaType, formatId, countryOfOrigin, isAdult, volumesEnabled, repeat ->
                        val supportsVolumes = isBuiltInTypeId(typeId) && (mediaType == MediaType.MANGA || mediaType == MediaType.NOVEL)
                        val effectiveVolumes = if (supportsVolumes) volumesEnabled else false
                        if (isEditing) {
                            draftTypeId = typeId
                            draftMediaType = mediaType
                            draftFormatId = formatId
                            draftCountryOfOrigin = countryOfOrigin
                            draftIsAdult = isAdult
                            if (!effectiveVolumes && draftVolumesEnabled && (state.parsedSecondaryProgress ?: 0.0) > 0.0) {
                                showDisableConfirmDialog = true
                            } else {
                                draftVolumesEnabled = effectiveVolumes
                                if (!effectiveVolumes) draftSecondaryProgressTotal = ""
                            }
                            draftRepeat = repeat
                        } else {
                            var changed = false
                            if (
                                typeId != state.typeId ||
                                mediaType != state.mediaType ||
                                formatId != state.formatId ||
                                normalizeCountryBadge(countryOfOrigin) != normalizeCountryBadge(state.countryOfOrigin) ||
                                isAdult != state.isAdult
                            ) {
                                viewModel.updateClassification(
                                    mediaType = mediaType,
                                    formatId = formatId,
                                    isAdult = isAdult,
                                    typeId = typeId,
                                    countryOfOrigin = countryOfOrigin,
                                )
                                changed = true
                            }
                            if (repeat != state.repeat) {
                                viewModel.updateRepeat(repeat)
                                changed = true
                            }
                            if (changed) {
                                viewModel.autoSave()
                            }
                            if (effectiveVolumes != state.volumesEnabled) {
                                if (!effectiveVolumes && (state.parsedSecondaryProgress ?: 0.0) > 0.0) {
                                    showDisableConfirmDialog = true
                                } else {
                                    viewModel.setVolumesEnabled(effectiveVolumes, resetIfDisabled = !effectiveVolumes)
                                }
                            }
                        }
                    },
                    onDismissRequest = { activeDialog = null },
                )
            }
            ActiveDialog.Status -> {
                TrackStatusSelector(
                    currentStatus = state.userStatus,
                    onStatusSelected = { status ->
                        if (status != state.userStatus) {
                            viewModel.updateUserStatus(status)
                            viewModel.autoSave()
                        }
                    },
                    onDismissRequest = dismissSelector
                )
            }
            ActiveDialog.Progress -> {
                val activeTypeId = if (isEditing) draftTypeId else state.typeId
                val activeMediaType = if (isEditing) draftMediaType else state.mediaType
                val activeTypeConfig = state.availableTypes.firstOrNull { it.id.equals(activeTypeId, ignoreCase = true) }
                TrackProgressSelector(
                    title = resolveProgressDialogTitle(
                        typeId = activeTypeId,
                        mediaType = activeMediaType,
                        unitName = activeTypeConfig?.unitName ?: state.resolvedConfig?.unitName,
                        actionVerb = activeTypeConfig?.actionVerb ?: state.resolvedConfig?.actionVerb,
                    ),
                    currentProgress = state.parsedProgress ?: 0,
                    total = state.parsedTotal,
                    hasSecondaryProgress = state.hasSecondaryProgress,
                    secondaryUnitName = state.resolvedConfig?.secondaryUnitName,
                    primaryUnitName = state.resolvedConfig?.unitName,
                    currentVolume = state.parsedSecondaryProgress ?: 0.0,
                    totalVolumes = state.parsedSecondaryTotal,
                    onConfirmed = { progress, total, vol, totalVol ->
                        var changed = false
                        if (progress != (state.parsedProgress ?: 0)) {
                            viewModel.updateCurrentProgress(progress.toString())
                            changed = true
                        }
                        val currentTotalStr = state.totalItems.trim()
                        val newTotalStr = total?.toString() ?: ""
                        if (newTotalStr != currentTotalStr) {
                            viewModel.updateTotalItems(newTotalStr)
                            changed = true
                            if (isEditing) draftTotalItems = newTotalStr
                        }
                        if (state.hasSecondaryProgress) {
                            val curVol = state.parsedSecondaryProgress ?: 0.0
                            if (kotlin.math.abs(vol - curVol) > 1e-6) {
                                viewModel.updateSecondaryProgress(if (vol % 1.0 == 0.0) vol.toInt().toString() else vol.toString())
                                changed = true
                            }
                            val curTotalVol = state.secondaryProgressTotal.trim()
                            val newTotalVol = totalVol?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
                            if (newTotalVol != curTotalVol) {
                                viewModel.updateSecondaryProgressTotal(newTotalVol)
                                changed = true
                                if (isEditing) draftSecondaryProgressTotal = newTotalVol
                            }
                        }
                        if (changed) {
                            viewModel.autoSave()
                        }
                    },
                    onDismissRequest = dismissSelector
                )
            }
            ActiveDialog.Score -> {
                TrackScoreSelector(
                    currentScore = state.rating,
                    onScoreConfirmed = { score ->
                        if (score != state.rating) {
                            viewModel.updateRating(score)
                            viewModel.autoSave()
                        }
                    },
                    onDismissRequest = dismissSelector
                )
            }
            ActiveDialog.StartDate -> {
                TrackDateSelector(
                    title = "Started Date",
                    initialDateMillis = state.startDate,
                    onDateConfirmed = { date ->
                        if (date != state.startDate) {
                            viewModel.updateStartDate(date)
                            viewModel.autoSave()
                        }
                    },
                    onDismissRequest = dismissSelector
                )
            }
            ActiveDialog.FinishDate -> {
                TrackDateSelector(
                    title = "Finished Date",
                    initialDateMillis = state.endDate,
                    onDateConfirmed = { date ->
                        if (date != state.endDate) {
                            viewModel.updateEndDate(date)
                            viewModel.autoSave()
                        }
                    },
                    onDismissRequest = dismissSelector
                )
            }
            ActiveDialog.Notes -> {
                MediaNotesScreen(
                    title = if (isEditing) draftTitle else state.title,
                    initialNotes = state.notes,
                    onUpdate = { updatedNotes ->
                        if (updatedNotes != state.notes) {
                            viewModel.updateNotes(updatedNotes)
                        }
                    },
                    onFlush = {
                        viewModel.flushNotes()
                    },
                    onDismissRequest = { activeDialog = null },
                )
            }
            ActiveDialog.CoverViewer -> {
                MediaCoverDialog(
                    title = state.title,
                    coverImagePath = state.coverImagePath,
                    coverImageUrl = state.coverImageUrl,
                    snackbarHostState = snackbarHostState,
                    onShareClick = {
                        scope.launch {
                            shareCover(
                                context = context,
                                title = state.title,
                                coverImagePath = state.coverImagePath,
                                coverImageUrl = state.coverImageUrl,
                                okHttpClient = okHttpClient,
                            ).onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Failed to share cover")
                            }
                        }
                    },
                    onSaveClick = {
                        scope.launch {
                            saveCoverToGallery(
                                context = context,
                                title = state.title,
                                coverImagePath = state.coverImagePath,
                                coverImageUrl = state.coverImageUrl,
                                okHttpClient = okHttpClient,
                            ).fold(
                                onSuccess = { msg -> snackbarHostState.showSnackbar(msg) },
                                onFailure = { err -> snackbarHostState.showSnackbar(err.message ?: "Failed to save cover") },
                            )
                        }
                    },
                    onEditClick = { action ->
                        when (action) {
                            EditCoverAction.EDIT -> activeDialog = ActiveDialog.Cover
                            EditCoverAction.DELETE -> {
                                viewModel.updateArtwork("", state.bannerImage)
                                activeDialog = null
                            }
                        }
                    },
                    onDismissRequest = { activeDialog = null },
                )
            }
            ActiveDialog.Cover -> {
                var tempCoverUrl by remember(state.id) { mutableStateOf(state.coverImageUrl) }
                var tempBannerUrl by remember(state.id) { mutableStateOf(state.bannerImage ?: "") }
                val trimmedCover = tempCoverUrl.trim()
                val trimmedBanner = tempBannerUrl.trim()
                val coverInvalid = !isHttpUrlValidOrBlank(trimmedCover)
                val bannerInvalid = !isHttpUrlValidOrBlank(trimmedBanner)

                AlertDialog(
                    onDismissRequest = { activeDialog = null },
                    title = { Text("Edit Artwork") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            UrlInputTextField(
                                value = tempCoverUrl,
                                onValueChange = { tempCoverUrl = it },
                                label = "Cover Image URL",
                                isError = coverInvalid,
                                imeAction = ImeAction.Next,
                                pasteDescription = "Paste Cover URL",
                                clearDescription = "Clear Cover URL",
                            )
                            UrlInputTextField(
                                value = tempBannerUrl,
                                onValueChange = { tempBannerUrl = it },
                                label = "Backdrop Banner URL",
                                isError = bannerInvalid,
                                imeAction = ImeAction.Done,
                                pasteDescription = "Paste Banner URL",
                                clearDescription = "Clear Banner URL",
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.updateArtwork(trimmedCover, trimmedBanner)
                                activeDialog = null
                            },
                            enabled = !coverInvalid && !bannerInvalid
                        ) {
                            Text("Apply")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { activeDialog = null }) { Text("Cancel") }
                    }
                )
            }
            ActiveDialog.SourceUrl -> {
                var tempUrl by remember(state.id) { mutableStateOf(if (isEditing) draftSourceUrl else state.sourceUrl) }
                val trimmedTemp = tempUrl.trim()
                val tempInvalid = !isHttpUrlValidOrBlank(trimmedTemp)

                AlertDialog(
                    onDismissRequest = { activeDialog = null },
                    title = { Text("Source URL") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            UrlInputTextField(
                                value = tempUrl,
                                onValueChange = { tempUrl = it },
                                label = "URL",
                                isError = tempInvalid,
                                imeAction = ImeAction.Done,
                                pasteDescription = "Paste URL",
                                clearDescription = "Clear URL",
                            )
                            FilledTonalButton(
                                onClick = {
                                    if (isEditing) draftSourceUrl = trimmedTemp
                                    viewModel.clearScrapeError()
                                    viewModel.updateSourceUrl(trimmedTemp)
                                    viewModel.scrapeUrl(trimmedTemp)
                                },
                                enabled = !state.isScraping && trimmedTemp.isNotEmpty() && !tempInvalid,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (state.isScraping) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Fetching...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Fetch Metadata")
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (isEditing) {
                                    draftSourceUrl = trimmedTemp
                                } else if (trimmedTemp != state.sourceUrl) {
                                    viewModel.updateSourceUrl(trimmedTemp)
                                    viewModel.autoSave()
                                }
                                activeDialog = null
                            },
                            enabled = !tempInvalid && !state.isScraping
                        ) {
                            Text("Apply")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { activeDialog = null }) { Text("Cancel") }
                    }
                )
            }
            ActiveDialog.Sync -> {
                MediaTrackerSyncDialog(
                    inLibrary = !state.isNew,
                    isLoggedIn = state.isAnilistLoggedIn,
                    anilistMediaId = state.anilistMediaId,
                    anilistSyncStatus = state.anilistSyncStatus,
                    anilistLastSynced = state.anilistLastSynced,
                    isSyncing = state.isSyncing,
                    mediaType = state.mediaType,
                    title = state.title,
                    currentProgress = state.currentProgress,
                    totalItems = state.totalItems,
                    userStatus = state.userStatus,
                    rating = state.rating,
                    startDate = state.startDate,
                    endDate = state.endDate,
                    onSyncNow = { viewModel.syncWithAniList() },
                    onOpenSearch = {
                        returnToSyncAfterSelector = false
                        viewModel.clearTrackerSearchResults()
                        activeDialog = ActiveDialog.TrackerSearch
                    },
                    onUnlink = { viewModel.unlinkAniList() },
                    onOpenSettings = {
                        returnToSyncAfterSelector = false
                        onNavigateToTracking?.invoke()
                    },
                    onStatusClick = {
                        returnToSyncAfterSelector = true
                        activeDialog = ActiveDialog.Status
                    },
                    onProgressClick = {
                        returnToSyncAfterSelector = true
                        activeDialog = ActiveDialog.Progress
                    },
                    onScoreClick = {
                        returnToSyncAfterSelector = true
                        activeDialog = ActiveDialog.Score
                    },
                    onStartDateClick = {
                        returnToSyncAfterSelector = true
                        activeDialog = ActiveDialog.StartDate
                    },
                    onEndDateClick = {
                        returnToSyncAfterSelector = true
                        activeDialog = ActiveDialog.FinishDate
                    },
                    onDismissRequest = {
                        returnToSyncAfterSelector = false
                        activeDialog = null
                    }
                )
            }
            ActiveDialog.TrackerSearch -> {
                TrackerSearchDialog(
                    initialQuery = state.title,
                    mediaType = state.mediaType,
                    results = state.trackerSearchResults,
                    isSearching = state.isSearchingTracker,
                    searchError = state.trackerSearchError,
                    onSearch = { query -> viewModel.searchAniListTracker(query) },
                    onConfirmSelection = { id ->
                        viewModel.linkAniListId(id)
                        activeDialog = null
                    },
                    onDismissRequest = {
                        viewModel.clearTrackerSearchResults()
                        activeDialog = null
                    },
                )
            }
            null -> {}
        }

        // Delete Confirmation
        if (state.showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { viewModel.showDeleteConfirm(false) },
                title = { Text("Delete Entry") },
                text = { Text("Are you sure you want to remove \"${state.title}\" from your library? This cannot be undone.") },
                confirmButton = {
                    TextButton(
                        onClick = { viewModel.deleteItem() },
                    ) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.showDeleteConfirm(false) }) { Text("Cancel") }
                }
            )
        }

        // Discard Confirmation (shared between ViewModel and Inline Edit Mode)
        if (state.showDiscardConfirm || showInlineDiscardDialog) {
            val isVmDiscard = state.showDiscardConfirm
            val dismissDiscard: () -> Unit = {
                if (isVmDiscard) viewModel.dismissDiscardConfirm() else showInlineDiscardDialog = false
            }
            AlertDialog(
                onDismissRequest = dismissDiscard,
                title = { Text("Discard Changes?") },
                text = {
                    Text(
                        if (isVmDiscard) {
                            "You have unsaved changes. Leaving now will discard all edits."
                        } else {
                            "You have unsaved changes. Leaving edit mode will discard all edits."
                        }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (isVmDiscard) {
                                viewModel.dismissDiscardConfirm()
                                onBack()
                            } else {
                                showInlineDiscardDialog = false
                                if (state.isNew) {
                                    onBack()
                                } else {
                                    resetDraftsFromState()
                                    isEditing = false
                                }
                            }
                        },
                    ) {
                        Text("Discard", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = dismissDiscard) { Text("Keep Editing") }
                }
            )
        }
        // Disable Volume Tracking Confirmation
        if (showDisableConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showDisableConfirmDialog = false },
                title = { Text("Disable Volume Tracking?") },
                text = { Text("Disabling volume tracking will reset your volume progress to 0 and remove the volume counter.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (isEditing) {
                                draftVolumesEnabled = false
                                draftSecondaryProgressTotal = ""
                            }
                            viewModel.setVolumesEnabled(false, resetIfDisabled = true)
                            showDisableConfirmDialog = false
                        }
                    ) {
                        Text("Disable & Reset", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDisableConfirmDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

private fun isHttpUrlValidOrBlank(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.isEmpty() ||
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
}

@Composable
private fun UrlInputTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    imeAction: ImeAction,
    pasteDescription: String,
    clearDescription: String,
) {
    val clipboardManager = LocalClipboardManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text("https://...") },
        singleLine = true,
        isError = isError,
        supportingText = if (isError) {
            { Text("Must start with http:// or https://") }
        } else null,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Uri,
            imeAction = imeAction,
        ),
        trailingIcon = {
            if (value.isBlank()) {
                IconButton(
                    onClick = {
                        val clip = clipboardManager.getText()?.text?.trim()
                        if (!clip.isNullOrBlank()) onValueChange(clip)
                    }
                ) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = pasteDescription)
                }
            } else {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = clearDescription)
                }
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}

