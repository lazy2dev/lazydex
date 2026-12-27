package app.lazydex.ui.dex

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterListOff
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.data.local.LibraryGroupMode
import app.lazydex.data.local.StatusShortcutMode
import app.lazydex.data.local.ThemePreferences
import app.lazydex.domain.model.StatusFilter
import app.lazydex.ui.components.AdaptiveSheet
import app.lazydex.ui.components.ChangeStatusDialog
import app.lazydex.ui.components.DeleteDexItemsDialog
import app.lazydex.ui.components.DexBottomActionMenu
import app.lazydex.ui.components.DexLabelTabs
import app.lazydex.ui.components.DexSettingsSheet
import app.lazydex.ui.components.EmptyScreen
import app.lazydex.ui.components.EmptyScreenAction
import app.lazydex.ui.components.KomikkuBadgeTitle
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.komikkuTopAppBarColors
import app.lazydex.ui.components.MediaCard
import app.lazydex.ui.components.Pill
import app.lazydex.domain.model.MediaType
import app.lazydex.ui.details.components.TrackProgressSelector
import app.lazydex.ui.components.VerticalFastScroller
import app.lazydex.ui.components.VerticalGridFastScroller
import app.lazydex.domain.model.MediaItem
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import app.lazydex.domain.model.resolveMediaType
import app.lazydex.ui.dex.DexViewModel.Companion.getItemsForType
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DexScreen(
    onNavigateToAddItem: () -> Unit,
    onNavigateToEditItem: (String) -> Unit,
    viewModel: DexViewModel,
    modifier: Modifier = Modifier,
    onSearchClick: (() -> Unit)? = null,
    onNavigateToManageTypes: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showQuickFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showChangeStatusDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var progressDialogItem by remember { mutableStateOf<MediaItem?>(null) }
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(message)
        } finally {
            viewModel.clearStatusMessage()
        }
    }

    BackHandler(enabled = uiState.isSelectionMode) {
        viewModel.clearSelection()
    }
    BackHandler(enabled = searchQuery != null && !uiState.isSelectionMode) {
        viewModel.setSearchQuery(null)
    }

    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(searchQuery != null) {
        if (searchQuery != null) {
            searchFocusRequester.requestFocus()
        }
    }

    val isFilterActive = uiState.selectedFormatId != null ||
            uiState.selectedGenres.isNotEmpty() ||
            uiState.excludedGenres.isNotEmpty() ||
            uiState.selectedTags.isNotEmpty() ||
            uiState.excludedTags.isNotEmpty() ||
            uiState.minRating != null ||
            uiState.maxRating != null ||
            uiState.dateRangeStart != null ||
            uiState.dateRangeEnd != null

    val tabs = uiState.topLevelTypes
    val groupMode = uiState.groupMode
    val statusPages = remember { StatusFilter.entries }
    val pageLabels = remember(groupMode, tabs, statusPages) {
        when (groupMode) {
            LibraryGroupMode.BY_DEFAULT -> tabs.map { it.name }
            LibraryGroupMode.BY_STATUS -> statusPages.map { it.displayName }
            LibraryGroupMode.UNGROUPED -> listOf("All")
        }
    }
    val pageIds = remember(groupMode, tabs, statusPages) {
        when (groupMode) {
            LibraryGroupMode.BY_DEFAULT -> tabs.map { it.id }
            LibraryGroupMode.BY_STATUS -> statusPages.map { it.name }
            LibraryGroupMode.UNGROUPED -> listOf("UNGROUPED")
        }
    }
    val initialTabIndex = remember(groupMode, tabs, uiState.selectedTypeId) {
        if (groupMode == LibraryGroupMode.BY_DEFAULT && uiState.selectedTypeId != null) {
            tabs.indexOfFirst { it.id == uiState.selectedTypeId }.takeIf { it != -1 } ?: 0
        } else {
            0
        }
    }
    val pagerState = rememberPagerState(
        initialPage = initialTabIndex.coerceIn(0, (pageIds.size - 1).coerceAtLeast(0))
    ) { pageIds.size }

    val itemsByTabId = remember(uiState.items, tabs) {
        tabs.associate { tab ->
            tab.id to getItemsForType(uiState.items, tab.id)
        }
    }
    val itemsByStatusName = remember(uiState.items, statusPages) {
        statusPages.associate { status ->
            val target = status.toUserStatus()
            status.name to if (target == null) uiState.items else uiState.items.filter { it.userStatus == target }
        }
    }
    val itemsForPageIndex: (Int) -> List<MediaItem> = { index ->
        when (groupMode) {
            LibraryGroupMode.BY_DEFAULT -> tabs.getOrNull(index)?.let { itemsByTabId[it.id] }.orEmpty()
            LibraryGroupMode.BY_STATUS -> statusPages.getOrNull(index)?.let { itemsByStatusName[it.name] }.orEmpty()
            LibraryGroupMode.UNGROUPED -> uiState.items
        }
    }

    val safeCurrentPage = pagerState.currentPage.coerceIn(0, (pageIds.size - 1).coerceAtLeast(0))
    val activePageLabel = pageLabels.getOrNull(safeCurrentPage)
    val activeTabItemsCount = itemsForPageIndex(safeCurrentPage).size
    val isCurrentTabEmpty = activeTabItemsCount == 0
    val isDefaultFilter = groupMode == LibraryGroupMode.BY_STATUS || uiState.selectedStatus == StatusFilter.ALL
    val hasAnyFilterActive = isFilterActive || !isDefaultFilter
    val showTabsStrip = uiState.showTypeTabs && pageIds.size > 1

    val filterPillText = remember(
        uiState.selectedStatus,
        uiState.perStatusCounts,
        uiState.selectedTypeId,
        uiState.items
    ) {
        val tabItems = getItemsForType(uiState.items, uiState.selectedTypeId)
        val count = if (uiState.selectedStatus == StatusFilter.ALL) {
            uiState.perStatusCounts[StatusFilter.ALL] ?: tabItems.size
        } else {
            uiState.perStatusCounts[uiState.selectedStatus] ?: 0
        }
        "${uiState.selectedStatus.displayName} $count"
    }

    val shouldShowQuickFilter = !uiState.isSelectionMode &&
        groupMode != LibraryGroupMode.BY_STATUS &&
        uiState.totalCount > 0 &&
        pageIds.isNotEmpty() &&
        (!isCurrentTabEmpty || !isDefaultFilter)
    val showFloatingQuickFilter = shouldShowQuickFilter && uiState.statusShortcutMode == StatusShortcutMode.FLOATING_PILL
    val showTopQuickFilter = shouldShowQuickFilter && uiState.statusShortcutMode == StatusShortcutMode.TOP_CHIP
    val fabBottomClearance = if (showFloatingQuickFilter) 80.dp else 0.dp

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            if (uiState.isSelectionMode) {
                TopAppBar(
                    title = {
                        Text(
                            text = "${uiState.selectedIds.size}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close selection mode"
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.selectAll() }) {
                            Icon(
                                imageVector = Icons.Outlined.SelectAll,
                                contentDescription = "Select all"
                            )
                        }
                        IconButton(onClick = { viewModel.invertSelection() }) {
                            Icon(
                                imageVector = Icons.Outlined.FlipToBack,
                                contentDescription = "Invert selection"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        if (searchQuery != null) {
                            BasicTextField(
                                value = searchQuery.orEmpty(),
                                onValueChange = { viewModel.setSearchQuery(it) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester),
                                decorationBox = { innerTextField ->
                                    if (searchQuery.isNullOrEmpty()) {
                                        Text(
                                            text = "Search dex...",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                        } else {
                            KomikkuBadgeTitle(
                                title = "Dex",
                                badge = if (!showTabsStrip && groupMode != LibraryGroupMode.UNGROUPED) activePageLabel else null,
                            ) {
                                if (uiState.showItemCount && pageIds.isNotEmpty() && !showTabsStrip) {
                                    Pill(
                                        text = "$activeTabItemsCount",
                                        fontSize = 14.sp,
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        if (searchQuery != null) {
                            IconButton(onClick = { viewModel.setSearchQuery(null) }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Close search"
                                )
                            }
                        }
                    },
                    actions = {
                        if (searchQuery != null) {
                            if (!searchQuery.isNullOrEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear search"
                                    )
                                }
                            }
                        } else {
                            IconButton(onClick = {
                                if (onSearchClick != null) onSearchClick() else viewModel.setSearchQuery("")
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        IconButton(onClick = { showFilterSheet = true }) {
                            BadgedBox(
                                badge = {
                                    if (hasAnyFilterActive) {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(7.dp)
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FilterList,
                                    contentDescription = "Filter and Sort",
                                    tint = if (hasAnyFilterActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    },
                    colors = komikkuTopAppBarColors(),
                    scrollBehavior = scrollBehavior
                )
            }
        },
        floatingActionButton = {
            if (showFloatingQuickFilter) {
                Surface(
                    onClick = { showQuickFilterSheet = true },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = filterPillText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    )
                }
            }
        },
        bottomBar = {
            DexBottomActionMenu(
                visible = uiState.isSelectionMode,
                onChangeStatusClicked = { showChangeStatusDialog = true },
                onDeleteClicked = { showDeleteDialog = true }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) { innerPadding ->
        val onCardClick: (String) -> Unit = remember(onNavigateToEditItem) {
            { id -> onNavigateToEditItem(id) }
        }
        val onItemClick: (String) -> Unit = { id ->
            if (uiState.isSelectionMode) {
                viewModel.toggleSelection(id)
            } else {
                onCardClick(id)
            }
        }
        val onItemLongClick: (String) -> Unit = { id ->
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (uiState.isSelectionMode) {
                viewModel.toggleRangeSelection(id)
            } else {
                viewModel.toggleSelection(id)
            }
        }

        // Initial sync when tabs or groupMode change (clamp safely when page count shrinks)
        LaunchedEffect(groupMode, tabs) {
            if (pageIds.isNotEmpty()) {
                val targetIndex = if (groupMode == LibraryGroupMode.BY_DEFAULT && uiState.selectedTypeId != null) {
                    tabs.indexOfFirst { it.id == uiState.selectedTypeId }.takeIf { it != -1 } ?: 0
                } else {
                    pagerState.currentPage.coerceIn(0, pageIds.lastIndex)
                }
                if (targetIndex != pagerState.currentPage) {
                    pagerState.scrollToPage(targetIndex)
                }
            }
        }

        // Synchronize in-memory active page index for real-time bottom nav carousel animations
        LaunchedEffect(pagerState.currentPage) {
            viewModel.setActivePageIndex(pagerState.currentPage)
        }

        // Notify ViewModel when active type page settles (only in BY_DEFAULT type-tab mode)
        LaunchedEffect(pagerState, tabs, groupMode) {
            if (groupMode != LibraryGroupMode.BY_DEFAULT) return@LaunchedEffect
            snapshotFlow { pagerState.settledPage }
                .collect { settledPage ->
                    if (tabs.isNotEmpty()) {
                        val activeTab = tabs.getOrNull(settledPage)
                        if (activeTab != null && activeTab.id != uiState.selectedTypeId) {
                            viewModel.selectTypeId(activeTab.id)
                        }
                    }
                }
        }

        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            pageIds.isEmpty() && searchQuery.isNullOrEmpty() && !hasAnyFilterActive -> {
                EmptyScreen(
                    message = "Nothing here yet. Tap Add to start tracking.",
                    actions = if (onNavigateToAddItem != null) {
                        listOf(
                            EmptyScreenAction(
                                label = "Add Item",
                                icon = Icons.Default.Add,
                                onClick = onNavigateToAddItem,
                            )
                        )
                    } else {
                        emptyList()
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            else -> {
                val layoutDirection = LocalLayoutDirection.current
                val bottomBarPadding = innerPadding.calculateBottomPadding()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = innerPadding.calculateTopPadding(),
                            start = innerPadding.calculateStartPadding(layoutDirection),
                            end = innerPadding.calculateEndPadding(layoutDirection),
                        )
                ) {
                    if (showTabsStrip) {
                        DexLabelTabs(
                            labels = pageLabels,
                            pagerState = pagerState,
                            getBadgeCount = { index ->
                                if (uiState.showItemCount) itemsForPageIndex(index).size else null
                            },
                            onTabItemClick = { index ->
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            },
                        )
                    }
                    if (showTopQuickFilter) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = !isDefaultFilter,
                                onClick = { showQuickFilterSheet = true },
                                label = { Text(filterPillText) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                            if (!isDefaultFilter) {
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.selectStatus(StatusFilter.ALL) },
                                    label = { Text("Reset") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Reset status filter",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.Top
                    ) { page ->
                        if (page !in ((pagerState.currentPage - 1)..(pagerState.currentPage + 1))) {
                            return@HorizontalPager
                        }
                        val pageId = pageIds.getOrNull(page) ?: return@HorizontalPager
                        val pageLabel = pageLabels.getOrNull(page) ?: "Items"
                        val itemsForPage = itemsForPageIndex(page)

                        val pageListState = rememberSaveable(groupMode.name, pageId, saver = LazyListState.Saver) {
                            LazyListState()
                        }
                        val pageGridState = rememberSaveable(groupMode.name, pageId, saver = LazyGridState.Saver) {
                            LazyGridState()
                        }

                        if (itemsForPage.isEmpty()) {
                            val currentQuery = searchQuery?.trim()
                            val isSearchActive = !currentQuery.isNullOrEmpty()
                            val entityName = if (groupMode == LibraryGroupMode.BY_DEFAULT) pageLabel else "items"
                            val message = when {
                                isSearchActive -> "No $entityName matching '$currentQuery'"
                                hasAnyFilterActive -> "No $entityName match your filters"
                                groupMode == LibraryGroupMode.BY_STATUS && pageLabel != "All" -> "No $pageLabel items yet."
                                else -> "No $entityName in your library yet."
                            }
                            val actions = when {
                                isSearchActive -> listOf(
                                    EmptyScreenAction(
                                        label = "Clear Search",
                                        icon = Icons.Outlined.Close,
                                        onClick = { viewModel.setSearchQuery("") }
                                    )
                                )
                                hasAnyFilterActive -> listOf(
                                    EmptyScreenAction(
                                        label = "Clear Filters",
                                        icon = Icons.Outlined.FilterListOff,
                                        onClick = { viewModel.clearFilters() }
                                    )
                                )
                                onNavigateToAddItem != null -> listOf(
                                    EmptyScreenAction(
                                        label = "Add Item",
                                        icon = Icons.Default.Add,
                                        onClick = onNavigateToAddItem
                                    )
                                )
                                else -> emptyList()
                            }

                            EmptyScreen(
                                message = message,
                                actions = actions,
                                modifier = Modifier.padding(bottom = bottomBarPadding)
                            )
                        } else {
                            if (uiState.displayMode == LibraryDisplayMode.LIST) {
                                val listContentPadding = PaddingValues(
                                    top = 4.dp,
                                    bottom = 4.dp + fabBottomClearance + bottomBarPadding
                                )
                                VerticalFastScroller(
                                    listState = pageListState,
                                    topContentPadding = listContentPadding.calculateTopPadding(),
                                    endContentPadding = listContentPadding.calculateEndPadding(layoutDirection),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    LazyColumn(
                                        state = pageListState,
                                        contentPadding = listContentPadding,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(
                                            items = itemsForPage,
                                            key = { it.id },
                                            contentType = { uiState.listVariant }
                                        ) { item ->
                                            MediaCard(
                                                item = item,
                                                onClick = { onItemClick(item.id) },
                                                onLongClick = { onItemLongClick(item.id) },
                                                onIncrementProgress = { id -> viewModel.incrementProgress(id, 1.0) },
                                                onOpenProgressDialog = { mediaItem -> progressDialogItem = mediaItem },
                                                isSelected = item.id in uiState.selectedIds,
                                                displayMode = uiState.displayMode,
                                                listVariant = uiState.listVariant,
                                                showProgressBadge = uiState.showProgressBadge,
                                                showStatusBadge = uiState.showStatusBadge,
                                                showScoreBadge = uiState.showScoreBadge,
                                                blurAdultCovers = uiState.blurAdultCovers,
                                            )
                                        }
                                    }
                                }
                            } else {
                                val gridCells = when {
                                    uiState.gridColumns > 0 -> GridCells.Fixed(
                                        uiState.gridColumns.coerceIn(1, ThemePreferences.MAX_GRID_COLUMNS)
                                    )
                                    uiState.displayMode == LibraryDisplayMode.PANORAMA_COMFORTABLE_GRID -> GridCells.Adaptive(minSize = 160.dp)
                                    else -> GridCells.Adaptive(minSize = 128.dp)
                                }
                                val horizontalArrangement = Arrangement.spacedBy(4.dp)
                                val gridContentPadding = PaddingValues(
                                    start = 8.dp,
                                    top = 8.dp,
                                    end = 8.dp,
                                    bottom = 8.dp + fabBottomClearance + bottomBarPadding
                                )

                                VerticalGridFastScroller(
                                    state = pageGridState,
                                    columns = gridCells,
                                    arrangement = horizontalArrangement,
                                    contentPadding = gridContentPadding,
                                    topContentPadding = gridContentPadding.calculateTopPadding(),
                                    endContentPadding = gridContentPadding.calculateEndPadding(layoutDirection),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    LazyVerticalGrid(
                                        columns = gridCells,
                                        state = pageGridState,
                                        contentPadding = gridContentPadding,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        horizontalArrangement = horizontalArrangement,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(
                                            items = itemsForPage,
                                            key = { it.id },
                                            contentType = { uiState.displayMode }
                                        ) { item ->
                                            MediaCard(
                                                item = item,
                                                onClick = { onItemClick(item.id) },
                                                onLongClick = { onItemLongClick(item.id) },
                                                onIncrementProgress = { id -> viewModel.incrementProgress(id, 1.0) },
                                                onOpenProgressDialog = { mediaItem -> progressDialogItem = mediaItem },
                                                isSelected = item.id in uiState.selectedIds,
                                                displayMode = uiState.displayMode,
                                                listVariant = uiState.listVariant,
                                                showProgressBadge = uiState.showProgressBadge,
                                                showStatusBadge = uiState.showStatusBadge,
                                                showScoreBadge = uiState.showScoreBadge,
                                                blurAdultCovers = uiState.blurAdultCovers,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        DexSettingsSheet(
            onDismissRequest = { showFilterSheet = false },
            selectedFormatId = uiState.selectedFormatId,
            availableFormats = uiState.formatsForSelectedType,
            onSelectFormatId = { viewModel.selectFormatId(it) },
            selectedGenres = uiState.selectedGenres,
            excludedGenres = uiState.excludedGenres,
            availableGenres = uiState.availableGenres,
            selectedTags = uiState.selectedTags,
            excludedTags = uiState.excludedTags,
            availableTags = uiState.availableTags,
            sortField = uiState.sortField,
            sortDirection = uiState.sortDirection,
            onSetGenreFilters = { inc, exc -> viewModel.setGenreFilters(inc, exc) },
            onSetTagFilters = { inc, exc -> viewModel.setTagFilters(inc, exc) },
            onSelectSortField = { viewModel.selectSortField(it) },
            onSelectSortDirection = { viewModel.selectSortDirection(it) },
            displayMode = uiState.displayMode,
            onSelectDisplayMode = { viewModel.setDisplayMode(it) },
            listVariant = uiState.listVariant,
            onSelectListVariant = viewModel::setListVariant,
            gridColumns = uiState.gridColumns,
            onSelectGridColumns = { viewModel.setGridColumns(it) },
            showProgressBadge = uiState.showProgressBadge,
            onToggleProgressBadge = { viewModel.setShowProgressBadge(it) },
            showStatusBadge = uiState.showStatusBadge,
            onToggleStatusBadge = { viewModel.setShowStatusBadge(it) },
            showScoreBadge = uiState.showScoreBadge,
            onToggleScoreBadge = { viewModel.setShowScoreBadge(it) },
            showTypeTabs = uiState.showTypeTabs,
            onToggleShowTypeTabs = { viewModel.setShowTypeTabs(it) },
            showItemCount = uiState.showItemCount,
            onToggleShowItemCount = { viewModel.setShowItemCount(it) },
            selectedStatus = uiState.selectedStatus,
            perStatusCounts = uiState.perStatusCounts,
            onSelectStatus = { viewModel.selectStatus(it) },
            statusShortcutMode = uiState.statusShortcutMode,
            onSelectStatusShortcutMode = { viewModel.setStatusShortcutMode(it) },
            onNavigateToManageTypes = onNavigateToManageTypes,
            minRating = uiState.minRating,
            onSelectMinRating = { viewModel.setRatingRange(it, null) },
            dateRangeStart = uiState.dateRangeStart,
            onSelectDateRangeStart = { viewModel.setDateRange(it, null) },
            groupMode = groupMode,
            onSelectGroupMode = { viewModel.setGroupMode(it) },
            availableTypes = tabs,
            selectedTypeId = uiState.selectedTypeId,
            onSelectTypeId = { viewModel.selectTypeId(it) },
            showTypeSwitcher = !uiState.showTypeTabs && tabs.size > 1,
            onClearAll = { viewModel.clearFilters() }
        )
    }

    if (showChangeStatusDialog) {
        ChangeStatusDialog(
            selectedCount = uiState.selectedIds.size,
            initialStatus = uiState.initialBatchStatus,
            isMixedSelection = uiState.isMixedBatchSelection,
            onConfirm = { status ->
                viewModel.updateStatusForSelected(status)
            },
            onDismissRequest = { showChangeStatusDialog = false }
        )
    }

    if (showDeleteDialog) {
        DeleteDexItemsDialog(
            selectedCount = uiState.selectedIds.size,
            onConfirm = {
                viewModel.deleteSelected()
                showDeleteDialog = false
            },
            onDismissRequest = { showDeleteDialog = false }
        )
    }

    if (showQuickFilterSheet) {
        AdaptiveSheet(
            onDismissRequest = { showQuickFilterSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 16.dp, bottom = 24.dp)
            ) {
                Text(
                    text = "Filter by Status",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 12.dp, start = 8.dp)
                )

                val quickFilterTabItems = getItemsForType(uiState.items, uiState.selectedTypeId)
                StatusFilter.entries.forEach { status ->
                    val count = if (status == StatusFilter.ALL) {
                        uiState.perStatusCounts[StatusFilter.ALL] ?: quickFilterTabItems.size
                    } else {
                        uiState.perStatusCounts[status] ?: 0
                    }
                    DexFilterSelectRow(
                        label = status.displayName,
                        isSelected = uiState.selectedStatus == status,
                        count = count,
                        onClick = {
                            viewModel.selectStatus(status)
                            showQuickFilterSheet = false
                        }
                    )
                }
            }
        }
    }

    progressDialogItem?.let { item ->
        val title = when (item.mediaType) {
            MediaType.MANGA, MediaType.NOVEL -> "Chapters Read"
            MediaType.ANIME, MediaType.TV -> "Episodes Watched"
            MediaType.GAME -> "Hours Played"
            else -> "Progress"
        }
        TrackProgressSelector(
            title = title,
            currentProgress = item.currentProgress,
            total = item.totalItems,
            hasSecondaryProgress = item.secondaryProgress > 0.0 || ((item.secondaryProgressTotal ?: 0.0) > 0.0),
            secondaryUnitName = if (item.mediaType == MediaType.MANGA) "Volume" else null,
            currentVolume = item.secondaryProgress,
            totalVolumes = item.secondaryProgressTotal,
            onConfirmed = { progress, total, volume, totalVolumes ->
                viewModel.updateProgressDetailed(item.id, progress, total, volume, totalVolumes, item.repeat)
                progressDialogItem = null
            },
            onDismissRequest = {
                progressDialogItem = null
            }
        )
    }
}

@Composable
private fun DexFilterSelectRow(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .selectable(
                selected = isSelected,
                onClick = onClick
            )
            .minimumInteractiveComponentSize()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        RadioButton(
            selected = isSelected,
            onClick = null
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (count != null) {
            Pill(
                text = "$count",
                style = MaterialTheme.typography.labelSmall,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
