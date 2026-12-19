@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.lazydex.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lazydex.ui.components.KomikkuScaffold
import app.lazydex.ui.components.komikkuTopAppBarColors
import app.lazydex.ui.settings.components.AppThemesList
import app.lazydex.ui.settings.components.LocalHighlightKey
import app.lazydex.ui.settings.components.PreferenceGroupHeader
import app.lazydex.ui.settings.components.SwitchPreferenceWidget
import app.lazydex.ui.settings.components.ThemeModeSegmentedSelector
import app.lazydex.ui.settings.components.highlightBackground
import org.koin.androidx.compose.koinViewModel

@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    highlightKey: String? = null,
    viewModel: SettingsViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsState()

    val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val isDark = when (state.themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemDark
    }

    KomikkuScaffold(
        topBar = { scrollBehavior ->
            TopAppBar(
                title = {
                    Text(
                        text = "Appearance",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back"
                        )
                    }
                },
                colors = komikkuTopAppBarColors(),
                scrollBehavior = scrollBehavior
            )
        },
        modifier = modifier
    ) { innerPadding ->
        CompositionLocalProvider(LocalHighlightKey provides highlightKey) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                // ==================== THEME MODE ====================
                Column(modifier = Modifier.highlightBackground(highlightKey == "Theme mode")) {
                    PreferenceGroupHeader(title = "Theme mode")

                    ThemeModeSegmentedSelector(
                        selectedMode = state.themeMode,
                        onModeSelected = { viewModel.setThemeMode(it) },
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // ==================== COLOR SCHEME PRESETS ====================
                Column(modifier = Modifier.highlightBackground(highlightKey == "Color preset")) {
                    PreferenceGroupHeader(title = "Color preset")

                    AppThemesList(
                        currentPreset = state.themePreset,
                        isDark = isDark,
                        amoled = state.amoledMode,
                        onItemClick = { viewModel.setThemePreset(it) },
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

            // ==================== OPTIONS ====================
            PreferenceGroupHeader(title = "Options")

            SwitchPreferenceWidget(
                title = "Pure black dark mode",
                subtitle = "AMOLED black background in dark theme",
                checked = state.amoledMode,
                onCheckedChange = { viewModel.setAmoledMode(it) },
                enabled = state.themeMode != "LIGHT"
            )

            SwitchPreferenceWidget(
                title = "Theme based on cover",
                subtitle = "Extract accent colors dynamically from media cover art",
                checked = state.coverTheming,
                onCheckedChange = { viewModel.setCoverTheming(it) }
            )

            SwitchPreferenceWidget(
                title = "Show navigation bar labels",
                subtitle = "Display text labels under bottom navigation icons",
                checked = state.bottomBarLabels,
                onCheckedChange = { viewModel.setBottomBarLabels(it) }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
        }
    }
}
