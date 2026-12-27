package app.lazydex.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Komikku-aligned adaptive sheet:
 * - Phone (`smallestScreenWidthDp < 600`): M3 [ModalBottomSheet] with no drag handle,
 *   full expand, [BottomSheetDefaults.ExpandedShape] (rounded top corners only), and
 *   `surface` background (AMOLED-safe).
 * - Tablet (`smallestScreenWidthDp >= 600`): Centered [Dialog] capped at `460.dp` width
 *   with [MaterialTheme.shapes.extraLarge] (rounded all corners).
 *
 * [sheetState] is allocated lazily inside the phone branch only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState? = null,
    skipPartiallyExpanded: Boolean = true,
    sheetShape: Shape = BottomSheetDefaults.ExpandedShape,
    dialogShape: Shape = MaterialTheme.shapes.extraLarge,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    dragHandle: (@Composable () -> Unit)? = null,
    maxDialogHeight: Dp = 680.dp,
    content: @Composable () -> Unit,
) {
    val movableContent = remember(content) { movableContentOf { content() } }
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    if (isTablet) {
        Dialog(
            onDismissRequest = onDismissRequest,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = modifier
                    .padding(horizontal = 24.dp, vertical = 24.dp)
                    .imePadding()
                    .widthIn(max = 460.dp)
                    .heightIn(max = maxDialogHeight),
                shape = dialogShape,
                color = containerColor,
                content = movableContent,
            )
        }
    } else {
        val resolvedSheetState = sheetState ?: rememberModalBottomSheetState(
            skipPartiallyExpanded = skipPartiallyExpanded,
        )
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = resolvedSheetState,
            dragHandle = dragHandle,
            shape = sheetShape,
            containerColor = containerColor,
            modifier = modifier,
        ) {
            movableContent()
        }
    }
}
