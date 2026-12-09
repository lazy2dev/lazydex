package app.lazydex.ui.onboarding

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.lazydex.ui.components.InfoScreen
import app.lazydex.ui.components.RestoreBackupDialog
import app.lazydex.ui.settings.SettingsViewModel
import org.koin.androidx.compose.koinViewModel

/**
 * 1:1 port of Komikku's `OnboardingScreen`: 2-step first-run flow with live theme selection
 * and quick-start / backup restore.
 */
@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val slideDistance = with(LocalDensity.current) { 30.dp.roundToPx() }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importBackup(context, uri)
            }
        },
    )

    LaunchedEffect(state.successMsg, state.errorMsg) {
        state.successMsg?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearMessages()
        }
        state.errorMsg?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearMessages()
        }
    }

    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    val steps = remember(viewModel) {
        listOf(
            ThemeStep(
                themeModeProvider = { state.themeMode },
                themePresetProvider = { state.themePreset },
                amoledProvider = { state.amoledMode },
                onThemeModeChange = { viewModel.setThemeMode(it) },
                onThemePresetChange = { viewModel.setThemePreset(it) },
            ),
            GuidesStep(
                onRestoreBackup = {
                    importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                },
            ),
        )
    }
    val isLastStep = currentStep == steps.lastIndex

    BackHandler(enabled = currentStep != 0) {
        currentStep--
    }

    InfoScreen(
        icon = Icons.Outlined.RocketLaunch,
        headingText = "Welcome to LazyDex",
        subtitleText = "Track your novels, anime, manga, games, movies, and TV in one local-first dex.",
        acceptText = if (isLastStep) "Get started" else "Next",
        canAccept = steps[currentStep].isComplete,
        onAcceptClick = {
            if (isLastStep) {
                onComplete()
            } else {
                currentStep++
            }
        },
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .clip(MaterialTheme.shapes.small)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    val forward = targetState > initialState
                    val moveSpec = tween<IntOffset>(durationMillis = 300, easing = FastOutSlowInEasing)
                    val fadeInSpec = tween<Float>(durationMillis = 210, delayMillis = 90, easing = LinearOutSlowInEasing)
                    val fadeOutSpec = tween<Float>(durationMillis = 90, easing = FastOutLinearInEasing)
                    val inSlide = slideInHorizontally(moveSpec) { if (forward) slideDistance else -slideDistance }
                    val outSlide = slideOutHorizontally(moveSpec) { if (forward) -slideDistance else slideDistance }
                    (inSlide + fadeIn(fadeInSpec)) togetherWith (outSlide + fadeOut(fadeOutSpec))
                },
                label = "onboardingStepContent",
            ) { stepIndex ->
                steps[stepIndex].Content()
            }
        }
    }

    state.importedBackup?.let { backup ->
        RestoreBackupDialog(
            backup = backup,
            onOverwrite = { viewModel.executeOverwrite() },
            onMerge = { viewModel.restoreBackup() },
            onDismiss = { viewModel.cancelImport() },
        )
    }
}
