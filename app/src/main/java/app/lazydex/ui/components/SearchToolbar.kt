@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class SearchToolbarMode {
    REGULAR,
    SEARCH,
    ACTION_MODE,
}

internal fun resolveSearchToolbarMode(
    actionModeCounter: Int,
    searchQuery: String?,
): SearchToolbarMode = when {
    actionModeCounter > 0 -> SearchToolbarMode.ACTION_MODE
    searchQuery != null -> SearchToolbarMode.SEARCH
    else -> SearchToolbarMode.REGULAR
}

/**
 * Unified Material 3 searchable [TopAppBar] with optional action/selection mode,
 * ported from Komikku's `SearchToolbar` + `AppBar` pattern.
 */
@Composable
fun SearchToolbar(
    searchQuery: String?,
    onChangeSearchQuery: (String?) -> Unit,
    modifier: Modifier = Modifier,
    titleContent: @Composable () -> Unit = {},
    navigateUp: (() -> Unit)? = null,
    searchEnabled: Boolean = true,
    placeholderText: String = "Search...",
    onSearch: (String) -> Unit = {},
    onClickSearch: (() -> Unit)? = null,
    onClickCloseSearch: () -> Unit = { onChangeSearchQuery(null) },
    onClearSearch: () -> Unit = { onChangeSearchQuery("") },
    actionModeCounter: Int = 0,
    onCancelActionMode: () -> Unit = {},
    actionModeActions: @Composable RowScope.() -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    colors: TopAppBarColors? = null,
    autoRequestFocus: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val mode = resolveSearchToolbarMode(
        actionModeCounter = actionModeCounter,
        searchQuery = searchQuery,
    )
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(mode, autoRequestFocus) {
        if (mode == SearchToolbarMode.SEARCH && autoRequestFocus) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val resolvedColors = colors ?: when (mode) {
        SearchToolbarMode.ACTION_MODE -> TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        else -> komikkuTopAppBarColors()
    }

    TopAppBar(
        modifier = modifier,
        title = {
            when (mode) {
                SearchToolbarMode.ACTION_MODE -> {
                    Text(
                        text = "$actionModeCounter",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SearchToolbarMode.REGULAR -> titleContent()
                SearchToolbarMode.SEARCH -> {
                    val currentQuery = searchQuery.orEmpty()
                    val submitAndClearFocus: () -> Unit = {
                        if (currentQuery.isNotBlank()) {
                            onSearch(currentQuery)
                        }
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }

                    BasicTextField(
                        value = currentQuery,
                        onValueChange = onChangeSearchQuery,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { submitAndClearFocus() },
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        visualTransformation = visualTransformation,
                        interactionSource = interactionSource,
                        decorationBox = { innerTextField ->
                            TextFieldDefaults.DecorationBox(
                                value = currentQuery,
                                innerTextField = innerTextField,
                                enabled = true,
                                singleLine = true,
                                visualTransformation = visualTransformation,
                                interactionSource = interactionSource,
                                placeholder = {
                                    Text(
                                        text = placeholderText,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent,
                                ),
                                contentPadding = PaddingValues(0.dp),
                            )
                        },
                    )
                }
            }
        },
        navigationIcon = {
            when (mode) {
                SearchToolbarMode.ACTION_MODE -> {
                    ToolbarTooltipIconButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = "Close selection mode",
                        onClick = onCancelActionMode,
                    )
                }
                SearchToolbarMode.SEARCH -> {
                    ToolbarTooltipIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Close search",
                        onClick = onClickCloseSearch,
                    )
                }
                SearchToolbarMode.REGULAR -> {
                    if (navigateUp != null) {
                        ToolbarTooltipIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Go back",
                            onClick = navigateUp,
                        )
                    }
                }
            }
        },
        actions = {
            when (mode) {
                SearchToolbarMode.ACTION_MODE -> actionModeActions()
                SearchToolbarMode.SEARCH -> {
                    if (!searchQuery.isNullOrEmpty()) {
                        ToolbarTooltipIconButton(
                            icon = Icons.Outlined.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = {
                                onClearSearch()
                                focusRequester.requestFocus()
                            },
                        )
                    }
                    actions()
                }
                SearchToolbarMode.REGULAR -> {
                    if (searchEnabled) {
                        ToolbarTooltipIconButton(
                            icon = Icons.Outlined.Search,
                            contentDescription = "Search",
                            onClick = {
                                if (onClickSearch != null) {
                                    onClickSearch()
                                } else {
                                    onChangeSearchQuery("")
                                }
                            },
                        )
                    }
                    actions()
                }
            }
        },
        colors = resolvedColors,
        scrollBehavior = scrollBehavior,
    )
}

@Composable
internal fun ToolbarTooltipIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    enabled: Boolean = true,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip {
                Text(text = contentDescription)
            }
        },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
            )
        }
    }
}
