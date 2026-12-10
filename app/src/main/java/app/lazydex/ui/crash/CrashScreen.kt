package app.lazydex.ui.crash

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.lazydex.ui.components.InfoScreen
import app.lazydex.ui.theme.LazyDexTheme
import app.lazydex.util.CrashLogUtil
import kotlinx.coroutines.launch

@Composable
fun CrashScreen(
    exception: Throwable?,
    onRestartClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val traceText = exception?.message?.takeIf { it.isNotBlank() } ?: exception?.toString().orEmpty()

    InfoScreen(
        icon = Icons.Outlined.BugReport,
        headingText = "Something went wrong",
        subtitleText = "LazyDex ran into an unexpected error. You can share the crash logs or restart the app.",
        acceptText = "Dump crash logs",
        onAcceptClick = {
            scope.launch {
                CrashLogUtil(context).dumpLogs(exception)
            }
        },
        rejectText = "Restart application",
        onRejectClick = onRestartClick,
        modifier = modifier,
    ) {
        if (traceText.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .clip(MaterialTheme.shapes.small)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Text(
                    text = traceText,
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun CrashScreenPreview() {
    LazyDexTheme {
        CrashScreen(
            exception = RuntimeException("Sample crash stack trace\n\tat app.lazydex.MainActivity.onCreate(MainActivity.kt:42)"),
            onRestartClick = {},
        )
    }
}
