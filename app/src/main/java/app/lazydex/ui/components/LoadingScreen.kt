package app.lazydex.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * 1:1 port of Komikku's `tachiyomi.presentation.core.screens.LoadingScreen`.
 * Centered Material 3 indicator styled dynamically by [androidx.compose.material3.MaterialTheme].
 */
@Composable
fun LoadingScreen(
    modifier: Modifier = Modifier,
    accessibilityLabel: String? = null,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = if (accessibilityLabel != null) {
                Modifier.semantics { contentDescription = accessibilityLabel }
            } else {
                Modifier
            },
        )
    }
}
