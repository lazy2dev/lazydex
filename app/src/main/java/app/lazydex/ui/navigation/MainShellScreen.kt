package app.lazydex.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lazydex.R
import app.lazydex.data.local.ThemePreferences
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.resolveMediaType
import app.lazydex.ui.browse.BrowseScreen
import app.lazydex.ui.browse.BrowseViewModel
import app.lazydex.ui.dex.DexScreen
import app.lazydex.ui.dex.DexViewModel
import app.lazydex.ui.navigation.components.QuickAddBottomSheet
import app.lazydex.ui.settings.SettingsMainScreen
import app.lazydex.ui.statistics.StatisticsScreen
import app.lazydex.ui.statistics.StatisticsViewModel
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private const val TAB_FADE_DURATION = 200

enum class ShellTab {
    DEX, STATISTICS, BROWSE, SETTINGS
}

@Composable
fun MainShellScreen(
    onNavigateToAppearance: () -> Unit,
    onNavigateToTracking: () -> Unit,
    onNavigateToDataAndStorage: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToAddItem: (String?) -> Unit,
    onNavigateToEditItem: (String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToSettingsSearch: () -> Unit = {},
    onNavigateToManageTypes: () -> Unit = {},
    onNavigateToAddItemWithTitle: (String) -> Unit = {},
    onFirstContentReady: () -> Unit = {},
    dexViewModel: DexViewModel = koinViewModel(),
    statisticsViewModel: StatisticsViewModel = koinViewModel(),
    browserViewModel: BrowseViewModel = koinViewModel(),
    themePreferences: ThemePreferences = koinInject(),
) {
    var currentTab by rememberSaveable { mutableStateOf(ShellTab.DEX) }
    var showQuickAddSheet by rememberSaveable { mutableStateOf(false) }

    val alwaysShowLabel by themePreferences.bottomBarLabels.collectAsState(initial = true)

    val dexLivePageIndex by dexViewModel.activePageIndex.collectAsState()
    val dexUiState by dexViewModel.uiState.collectAsState()
    LaunchedEffect(dexUiState.isLoading, dexUiState.errorMessage) {
        if (!dexUiState.isLoading || dexUiState.errorMessage != null) {
            onFirstContentReady()
        }
    }
    val dexTabs = dexUiState.topLevelTypes
    val dexActiveTabIndex = remember(dexTabs, dexLivePageIndex, dexUiState.selectedTypeId) {
        if (dexLivePageIndex in 0..dexTabs.lastIndex) {
            dexLivePageIndex
        } else if (dexUiState.selectedTypeId != null) {
            dexTabs.indexOfFirst { it.id == dexUiState.selectedTypeId }.takeIf { it != -1 } ?: 0
        } else {
            0
        }
    }
    val dexActiveTab = remember(dexTabs, dexActiveTabIndex) {
        dexTabs.getOrNull(dexActiveTabIndex)
    }
    val dexActiveType = remember(dexActiveTab) {
        dexActiveTab?.let { resolveMediaType(it.id) }
    }

    val haptic = LocalHapticFeedback.current
    val saveableStateHolder = rememberSaveableStateHolder()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val addInteractionSource = remember { MutableInteractionSource() }
    val isAddPressed by addInteractionSource.collectIsPressedAsState()
    val addScale by animateFloatAsState(
        targetValue = if (isAddPressed) 0.88f else 1f,
        animationSpec = spring(
            stiffness = Spring.StiffnessMediumLow,
            dampingRatio = Spring.DampingRatioMediumBouncy,
        ),
        label = "addScale",
    )

    // Return to Dex tab before exiting app
    BackHandler(enabled = currentTab != ShellTab.DEX && !dexUiState.isSelectionMode) {
        currentTab = ShellTab.DEX
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AnimatedVisibility(
                visible = !dexUiState.isSelectionMode || currentTab != ShellTab.DEX,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                NavigationBar {
                    AnimatedTabNavBarItem(
                        selected = currentTab == ShellTab.DEX,
                        onClick = { currentTab = ShellTab.DEX },
                        iconRes = R.drawable.anim_library_enter,
                        label = "Dex",
                        alwaysShowLabel = alwaysShowLabel,
                    )
                    AnimatedTabNavBarItem(
                        selected = currentTab == ShellTab.STATISTICS,
                        onClick = { currentTab = ShellTab.STATISTICS },
                        iconRes = R.drawable.anim_statistics_enter,
                        label = "Statistics",
                        alwaysShowLabel = alwaysShowLabel,
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showQuickAddSheet = true
                        },
                        interactionSource = addInteractionSource,
                        icon = {
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = addScale
                                        scaleY = addScale
                                    }
                                    .size(width = 56.dp, height = 32.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(16.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        },
                        label = {
                            Text(
                                text = "Add",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        alwaysShowLabel = alwaysShowLabel,
                    )
                    AnimatedTabNavBarItem(
                        selected = currentTab == ShellTab.BROWSE,
                        onClick = { currentTab = ShellTab.BROWSE },
                        iconRes = R.drawable.anim_browse_enter,
                        label = "Browse",
                        alwaysShowLabel = alwaysShowLabel,
                    )
                    AnimatedTabNavBarItem(
                        selected = currentTab == ShellTab.SETTINGS,
                        onClick = { currentTab = ShellTab.SETTINGS },
                        iconRes = R.drawable.anim_more_enter,
                        label = "Settings",
                        alwaysShowLabel = alwaysShowLabel,
                    )
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .consumeWindowInsets(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(durationMillis = TAB_FADE_DURATION)) togetherWith
                        fadeOut(animationSpec = tween(durationMillis = TAB_FADE_DURATION))
                },
                label = "tabContent"
            ) { targetTab ->
                saveableStateHolder.SaveableStateProvider(key = targetTab) {
                    when (targetTab) {
                        ShellTab.DEX -> {
                            DexScreen(
                                onNavigateToAddItem = { showQuickAddSheet = true },
                                onNavigateToEditItem = onNavigateToEditItem,
                                onNavigateToManageTypes = onNavigateToManageTypes,
                                viewModel = dexViewModel,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        ShellTab.STATISTICS -> {
                            StatisticsScreen(
                                viewModel = statisticsViewModel,
                                onNavigateToItem = onNavigateToEditItem,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        ShellTab.BROWSE -> {
                            BrowseScreen(
                                onNavigateToCreateFromUrl = { url -> onNavigateToAddItem(url) },
                                onNavigateToManualAdd = { showQuickAddSheet = true },
                                onNavigateToCreateManual = onNavigateToAddItemWithTitle,
                                onShowMessage = { message ->
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            message = message,
                                            duration = SnackbarDuration.Short
                                        )
                                    }
                                },
                                viewModel = browserViewModel,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        ShellTab.SETTINGS -> {
                            SettingsMainScreen(
                                onNavigateToAppearance = onNavigateToAppearance,
                                onNavigateToTracking = onNavigateToTracking,
                                onNavigateToDataAndStorage = onNavigateToDataAndStorage,
                                onNavigateToAbout = onNavigateToAbout,
                                onNavigateToSearch = onNavigateToSettingsSearch,
                                onNavigateToManageTypes = onNavigateToManageTypes,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQuickAddSheet) {
        QuickAddBottomSheet(
            initialMediaType = dexActiveType ?: MediaType.NOVEL,
            initialTypeId = dexActiveTab?.id ?: dexUiState.allVisibleTypes.firstOrNull()?.id ?: "NOVEL",
            availableTypes = dexUiState.allVisibleTypes,
            onDismiss = { showQuickAddSheet = false },
            onQuickAdd = { title, typeId, format, status, progress, total, coverPath, coverUrl ->
                showQuickAddSheet = false
                dexViewModel.quickAdd(
                    title = title,
                    typeId = typeId,
                    format = format,
                    status = status,
                    currentProgress = progress,
                    totalItems = total,
                    coverImagePath = coverPath,
                    coverImageUrl = coverUrl,
                ) { createdItem ->
                    coroutineScope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = "Added \"${createdItem.title}\" to Dex",
                            actionLabel = "View",
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            onNavigateToEditItem(createdItem.id)
                        }
                    }
                }
            },
            onAddAndEdit = { title, typeId, format, status, progress, total, coverPath, coverUrl ->
                showQuickAddSheet = false
                dexViewModel.quickAdd(
                    title = title,
                    typeId = typeId,
                    format = format,
                    status = status,
                    currentProgress = progress,
                    totalItems = total,
                    coverImagePath = coverPath,
                    coverImageUrl = coverUrl,
                ) { createdItem ->
                    onNavigateToEditItem(createdItem.id)
                }
            },
            onImportUrl = { url ->
                showQuickAddSheet = false
                onNavigateToAddItem(url)
            },
            onNavigateToBrowse = { query ->
                showQuickAddSheet = false
                currentTab = ShellTab.BROWSE
                if (query.isNotBlank()) {
                    browserViewModel.updateSearchQuery(query)
                }
            },
            onNavigateToExisting = { id ->
                showQuickAddSheet = false
                onNavigateToEditItem(id)
            },
            existingItems = dexUiState.items
        )
    }
}

@OptIn(ExperimentalAnimationGraphicsApi::class)
@Composable
private fun RowScope.AnimatedTabNavBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    @DrawableRes iconRes: Int,
    label: String,
    alwaysShowLabel: Boolean,
) {
    val image = AnimatedImageVector.animatedVectorResource(iconRes)
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                painter = rememberAnimatedVectorPainter(image, selected),
                contentDescription = label,
                tint = LocalContentColor.current,
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        alwaysShowLabel = alwaysShowLabel,
    )
}

/**
 * M3 Navbar with no horizontal spacer (1:1 Tsundoku / Komikku).
 */
@Composable
private fun NavigationBar(
    modifier: Modifier = Modifier,
    containerColor: Color = NavigationBarDefaults.containerColor,
    contentColor: Color = MaterialTheme.colorScheme.contentColorFor(containerColor),
    tonalElevation: Dp = NavigationBarDefaults.Elevation,
    windowInsets: WindowInsets = NavigationBarDefaults.windowInsets,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(windowInsets)
                .height(80.dp)
                .selectableGroup(),
            content = content,
        )
    }
}
