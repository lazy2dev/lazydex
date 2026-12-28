package app.lazydex.ui.onboarding

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lazydex.data.local.ThemePreset
import app.lazydex.ui.settings.components.AppThemesList
import app.lazydex.ui.settings.components.PreferenceGroupHeader
import app.lazydex.ui.settings.components.ThemeModeSegmentedSelector

internal sealed interface OnboardingStep {
    val isComplete: Boolean
        get() = true

    @Composable
    fun Content()
}

internal class ThemeStep(
    private val themeModeProvider: () -> String,
    private val themePresetProvider: () -> ThemePreset,
    private val amoledProvider: () -> Boolean,
    private val onThemeModeChange: (String) -> Unit,
    private val onThemePresetChange: (ThemePreset) -> Unit,
) : OnboardingStep {

    @Composable
    override fun Content() {
        val themeMode = themeModeProvider()
        val themePreset = themePresetProvider()
        val amoled = amoledProvider()
        val isSystemDark = isSystemInDarkTheme()
        val isDark = when (themeMode) {
            "LIGHT" -> false
            "DARK" -> true
            else -> isSystemDark
        }

        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            PreferenceGroupHeader(title = "Theme mode")
            ThemeModeSegmentedSelector(
                selectedMode = themeMode,
                onModeSelected = onThemeModeChange,
            )

            Spacer(modifier = Modifier.height(8.dp))

            PreferenceGroupHeader(title = "Color preset")
            AppThemesList(
                currentPreset = themePreset,
                isDark = isDark,
                amoled = amoled,
                onItemClick = onThemePresetChange,
            )
        }
    }
}

internal class GuidesStep(
    private val onRestoreBackup: () -> Unit,
) : OnboardingStep {

    @Composable
    override fun Content() {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "New to LazyDex? Use the + button or Browse tab to add novels, anime, manga, games, movies, and TV.",
                style = MaterialTheme.typography.bodyMedium,
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
            )

            Text(
                text = "Returning user? Restore an existing LazyDex backup (.lazydex) to bring back your library.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = onRestoreBackup,
            ) {
                Text(text = "Restore a backup")
            }
        }
    }
}
