package app.lazydex.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@Composable
fun WheelNumberPicker(
    items: List<Number>,
    modifier: Modifier = Modifier,
    startIndex: Int = 0,
    size: DpSize = DpSize(280.dp, 56.dp),
    itemWidth: Dp = 64.dp,
    onSelectionChanged: (index: Int) -> Unit = {},
    backgroundContent: (@Composable (size: DpSize) -> Unit)? = {
        WheelPickerDefaults.Background(size = DpSize(itemWidth, it.height))
    },
) {
    WheelPicker(
        modifier = modifier,
        startIndex = startIndex,
        items = items,
        size = size,
        itemWidth = itemWidth,
        onSelectionChanged = onSelectionChanged,
        manualInputType = KeyboardType.Number,
        backgroundContent = backgroundContent,
    ) {
        WheelPickerDefaults.Item(text = "$it")
    }
}

@Composable
fun WheelTextPicker(
    items: List<String>,
    modifier: Modifier = Modifier,
    startIndex: Int = 0,
    size: DpSize = DpSize(280.dp, 56.dp),
    itemWidth: Dp = 96.dp,
    onSelectionChanged: (index: Int) -> Unit = {},
    backgroundContent: (@Composable (size: DpSize) -> Unit)? = {
        WheelPickerDefaults.Background(size = DpSize(itemWidth, it.height))
    },
) {
    WheelPicker(
        modifier = modifier,
        startIndex = startIndex,
        items = items,
        size = size,
        itemWidth = itemWidth,
        onSelectionChanged = onSelectionChanged,
        backgroundContent = backgroundContent,
    ) {
        WheelPickerDefaults.Item(text = it)
    }
}

@Composable
private fun <T> WheelPicker(
    items: List<T>,
    modifier: Modifier = Modifier,
    startIndex: Int = 0,
    size: DpSize = DpSize(280.dp, 56.dp),
    itemWidth: Dp = 64.dp,
    onSelectionChanged: (index: Int) -> Unit = {},
    manualInputType: KeyboardType? = null,
    backgroundContent: (@Composable (size: DpSize) -> Unit)? = {
        WheelPickerDefaults.Background(size = DpSize(itemWidth, it.height))
    },
    itemContent: @Composable LazyItemScope.(item: T) -> Unit,
) {
    if (items.isEmpty()) return

    val safeStartIndex = startIndex.coerceIn(0, items.lastIndex)
    val haptic = LocalHapticFeedback.current
    val lazyListState = rememberLazyListState(safeStartIndex)

    var internalIndex by remember { mutableIntStateOf(safeStartIndex) }
    val internalOnSelectionChanged: (Int) -> Unit = {
        internalIndex = it.coerceIn(0, items.lastIndex)
        onSelectionChanged(internalIndex)
    }

    LaunchedEffect(items.size) {
        if (internalIndex > items.lastIndex) {
            internalOnSelectionChanged(items.lastIndex)
            lazyListState.scrollToItem(items.lastIndex)
        }
    }

    LaunchedEffect(lazyListState, onSelectionChanged, items.size) {
        snapshotFlow { lazyListState.firstVisibleItemScrollOffset }
            .map { calculateSnappedItemIndex(lazyListState) }
            .distinctUntilChanged()
            .collectLatest { snapped ->
                if (snapped != null && snapped in items.indices) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    internalOnSelectionChanged(snapped)
                }
            }
    }

    Box(
        modifier = modifier
            .height(size.height)
            .width(size.width),
        contentAlignment = Alignment.Center,
    ) {
        backgroundContent?.invoke(size)

        var showManualInput by remember { mutableStateOf(false) }
        if (showManualInput) {
            val value = rememberSaveable(saver = TextFieldState.Saver) {
                val currentString = items[internalIndex.coerceIn(0, items.lastIndex)].toString()
                TextFieldState(initialText = currentString, initialSelection = TextRange(currentString.length))
            }

            // Live-sync typed value so tapping OK immediately saves without requiring IME Done/Enter
            LaunchedEffect(value, items) {
                snapshotFlow { value.text.toString() }
                    .distinctUntilChanged()
                    .collectLatest { text ->
                        items.indexOfFirst { it.toString() == text }
                            .takeIf { it >= 0 }
                            ?.let { matchedIndex ->
                                internalOnSelectionChanged(matchedIndex)
                            }
                    }
            }

            val scope = rememberCoroutineScope()
            val processManualInput: () -> Unit = {
                scope.launch {
                    items
                        .indexOfFirst { it.toString() == value.text.toString() }
                        .takeIf { it >= 0 }
                        ?.apply {
                            internalOnSelectionChanged(this)
                            lazyListState.scrollToItem(this)
                        }
                    showManualInput = false
                }
            }
            BasicTextField(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(itemWidth)
                    .showSoftKeyboard(true)
                    .clearFocusOnSoftKeyboardHide(processManualInput),
                onKeyboardAction = { processManualInput() },
                state = value,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = manualInputType!!,
                    imeAction = ImeAction.Done,
                ),
                textStyle = MaterialTheme.typography.titleMedium +
                    TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            )
        } else {
            LazyRow(
                modifier = Modifier.let {
                    if (manualInputType != null) {
                        it.clickableNoIndication { showManualInput = true }
                    } else {
                        it
                    }
                },
                state = lazyListState,
                contentPadding = PaddingValues(horizontal = ((size.width - itemWidth) / 2).coerceAtLeast(0.dp)),
                flingBehavior = rememberSnapFlingBehavior(lazyListState = lazyListState),
            ) {
                itemsIndexed(items) { index, item ->
                    Box(
                        modifier = Modifier
                            .width(itemWidth)
                            .height(size.height)
                            .alpha(
                                calculateAnimatedAlpha(
                                    lazyListState = lazyListState,
                                    index = index,
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        itemContent(item)
                    }
                }
            }
        }
    }
}

private fun LazyListState.snapOffsetForItem(itemInfo: LazyListItemInfo): Int {
    val startScrollOffset = 0
    val endScrollOffset = layoutInfo.let { it.viewportEndOffset - it.afterContentPadding }
    return startScrollOffset + (endScrollOffset - startScrollOffset - itemInfo.size) / 2
}

private fun LazyListState.distanceToSnapForIndex(index: Int): Int {
    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (itemInfo != null) {
        return itemInfo.offset - snapOffsetForItem(itemInfo)
    }
    return 0
}

private fun calculateAnimatedAlpha(
    lazyListState: LazyListState,
    index: Int,
): Float {
    val itemInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
        ?: return 0.2f
    val distanceToIndexSnap = (itemInfo.offset - lazyListState.snapOffsetForItem(itemInfo)).absoluteValue
    val itemSize = itemInfo.size.toFloat()
    if (itemSize <= 0f) return 1f
    return if (distanceToIndexSnap <= itemSize) {
        (1.2f - (distanceToIndexSnap / itemSize)).coerceIn(0.2f, 1f)
    } else {
        0.2f
    }
}

private fun calculateSnappedItemIndex(lazyListState: LazyListState): Int? {
    return lazyListState.layoutInfo.visibleItemsInfo
        .maxByOrNull { calculateAnimatedAlpha(lazyListState, it.index) }
        ?.index
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.clickableNoIndication(
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = this.combinedClickable(
    interactionSource = null,
    indication = null,
    onLongClick = onLongClick,
    onClick = onClick,
)

@Composable
private fun Modifier.showSoftKeyboard(show: Boolean): Modifier {
    if (!show) return this
    val focusRequester = remember { FocusRequester() }
    var openKeyboard by rememberSaveable { mutableStateOf(show) }
    LaunchedEffect(focusRequester) {
        if (openKeyboard) {
            focusRequester.requestFocus()
            openKeyboard = false
        }
    }
    return this.focusRequester(focusRequester)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Modifier.clearFocusOnSoftKeyboardHide(
    onFocusCleared: (() -> Unit)? = null,
): Modifier {
    var isFocused by remember { mutableStateOf(false) }
    var keyboardShowedSinceFocused by remember { mutableStateOf(false) }
    if (isFocused) {
        val imeVisible = WindowInsets.isImeVisible
        val focusManager = LocalFocusManager.current
        LaunchedEffect(imeVisible) {
            if (imeVisible) {
                keyboardShowedSinceFocused = true
            } else if (keyboardShowedSinceFocused) {
                focusManager.clearFocus()
                onFocusCleared?.invoke()
            }
        }
    }
    return this.onFocusChanged {
        if (isFocused != it.isFocused) {
            if (isFocused) {
                keyboardShowedSinceFocused = false
            }
            isFocused = it.isFocused
        }
    }
}

object WheelPickerDefaults {
    @Composable
    fun Background(size: DpSize) {
        Surface(
            modifier = Modifier.size(size.width, size.height),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            content = {},
        )
    }

    @Composable
    fun Item(text: String) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
        )
    }
}
