package app.lazydex.ui.navigation

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import app.lazydex.ui.details.MediaDetailsScreen
import app.lazydex.ui.onboarding.OnboardingScreen
import app.lazydex.ui.settings.AboutScreen
import app.lazydex.ui.settings.AppearanceScreen
import app.lazydex.ui.settings.CreateBackupScreen
import app.lazydex.ui.settings.DataAndStorageScreen
import app.lazydex.ui.settings.ManageTypesScreen
import app.lazydex.ui.settings.RestoreBackupScreen
import app.lazydex.ui.settings.SettingsDestination
import app.lazydex.ui.settings.SettingsSearchScreen
import app.lazydex.ui.settings.SettingsTrackingScreen
import app.lazydex.ui.settings.SettingsViewModel
import androidx.compose.ui.platform.LocalContext
import org.koin.androidx.compose.koinViewModel
import kotlinx.serialization.Serializable

@Serializable
object OnboardingRoute

@Serializable
object MainShellRoute

@Serializable
data class MediaDetailsRoute(
    val itemId: String? = null,
    val initialUrl: String? = null,
    val initialTitle: String? = null
)

@Serializable
data class AppearanceRoute(val highlightKey: String? = null)

@Serializable
data class TrackingRoute(val highlightKey: String? = null)

@Serializable
data class DataAndStorageRoute(val highlightKey: String? = null)

@Serializable
object CreateBackupRoute

@Serializable
data class RestoreBackupRoute(val uriString: String)

@Serializable
data class AboutRoute(val highlightKey: String? = null)

@Serializable
object SettingsSearchRoute

@Serializable
object ManageTypesRoute

@Composable
fun LazyDexNavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: Any = MainShellRoute,
    onCompleteOnboarding: () -> Unit = {},
    onFirstContentReady: () -> Unit = {},
) {
    val slideDistance = with(LocalDensity.current) { 32.dp.roundToPx() }
    val moveSpec = tween<IntOffset>(durationMillis = 300, easing = FastOutSlowInEasing)
    val inFadeSpec = tween<Float>(durationMillis = 210, delayMillis = 90, easing = LinearOutSlowInEasing)
    val outFadeSpec = tween<Float>(durationMillis = 90, easing = FastOutLinearInEasing)

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { slideInHorizontally(moveSpec) { slideDistance } + fadeIn(inFadeSpec) },
        exitTransition = { slideOutHorizontally(moveSpec) { -slideDistance } + fadeOut(outFadeSpec) },
        popEnterTransition = { slideInHorizontally(moveSpec) { -slideDistance } + fadeIn(inFadeSpec) },
        popExitTransition = { slideOutHorizontally(moveSpec) { slideDistance } + fadeOut(outFadeSpec) },
        modifier = modifier
    ) {
        composable<OnboardingRoute> {
            OnboardingScreen(
                onComplete = {
                    onCompleteOnboarding()
                    navController.navigate(MainShellRoute) {
                        popUpTo<OnboardingRoute> { inclusive = true }
                    }
                },
                onNavigateToRestoreBackup = { uri ->
                    navController.navigate(RestoreBackupRoute(uri.toString()))
                }
            )
        }
        composable<MainShellRoute> {
            MainShellScreen(
                onNavigateToAppearance = {
                    navController.navigate(AppearanceRoute())
                },
                onNavigateToTracking = {
                    navController.navigate(TrackingRoute())
                },
                onNavigateToDataAndStorage = {
                    navController.navigate(DataAndStorageRoute())
                },
                onNavigateToAbout = {
                    navController.navigate(AboutRoute())
                },
                onNavigateToSettingsSearch = {
                    navController.navigate(SettingsSearchRoute)
                },
                onNavigateToManageTypes = {
                    navController.navigate(ManageTypesRoute)
                },
                onNavigateToAddItem = { initialUrl ->
                    navController.navigate(MediaDetailsRoute(itemId = null, initialUrl = initialUrl))
                },
                onNavigateToAddItemWithTitle = { title ->
                    navController.navigate(MediaDetailsRoute(itemId = null, initialTitle = title))
                },
                onNavigateToEditItem = { itemId ->
                    navController.navigate(MediaDetailsRoute(itemId = itemId, initialUrl = null))
                },
                onFirstContentReady = onFirstContentReady,
            )
        }

        composable<MediaDetailsRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<MediaDetailsRoute>()
            MediaDetailsScreen(
                itemId = route.itemId,
                initialUrl = route.initialUrl,
                onBack = {
                    navController.popBackStack()
                },
                onNavigateToTracking = {
                    navController.navigate(TrackingRoute())
                },
                onOpenExistingItem = { existingId ->
                    navController.navigate(MediaDetailsRoute(itemId = existingId)) {
                        popUpTo<MediaDetailsRoute> { inclusive = true }
                    }
                }
            )
        }

        composable<SettingsSearchRoute> {
            SettingsSearchScreen(
                onBack = {
                    navController.popBackStack()
                },
                onNavigateToResult = { destination, highlightKey ->
                    val targetRoute: Any = when (destination) {
                        SettingsDestination.APPEARANCE -> AppearanceRoute(highlightKey)
                        SettingsDestination.TRACKING -> TrackingRoute(highlightKey)
                        SettingsDestination.DATA_AND_STORAGE -> DataAndStorageRoute(highlightKey)
                        SettingsDestination.ABOUT -> AboutRoute(highlightKey)
                        SettingsDestination.MANAGE_TYPES -> ManageTypesRoute
                    }
                    navController.navigate(targetRoute) {
                        popUpTo<SettingsSearchRoute> { inclusive = true }
                    }
                }
            )
        }

        composable<AppearanceRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<AppearanceRoute>()
            AppearanceScreen(
                highlightKey = route.highlightKey,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<TrackingRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<TrackingRoute>()
            SettingsTrackingScreen(
                highlightKey = route.highlightKey,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<DataAndStorageRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<DataAndStorageRoute>()
            DataAndStorageScreen(
                highlightKey = route.highlightKey,
                onBack = {
                    navController.popBackStack()
                },
                onNavigateToCreateBackup = {
                    navController.navigate(CreateBackupRoute)
                },
                onNavigateToRestoreBackup = { uri ->
                    navController.navigate(RestoreBackupRoute(uri.toString()))
                }
            )
        }

        composable<CreateBackupRoute> {
            val parentEntry = navController.getBackStackEntry<DataAndStorageRoute>()
            val settingsViewModel: SettingsViewModel = koinViewModel(viewModelStoreOwner = parentEntry)
            val availableTypes by settingsViewModel.availableTypes.collectAsState()
            val context = LocalContext.current
            CreateBackupScreen(
                onBack = {
                    navController.popBackStack()
                },
                onCreateBackup = { uri, options ->
                    settingsViewModel.exportBackup(context, uri, options)
                },
                availableTypes = availableTypes,
            )
        }

        composable<RestoreBackupRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<RestoreBackupRoute>()
            val parentEntry = navController.previousBackStackEntry
            val settingsViewModel: SettingsViewModel = if (parentEntry != null) {
                koinViewModel(viewModelStoreOwner = parentEntry)
            } else {
                koinViewModel()
            }
            RestoreBackupScreen(
                uriString = route.uriString,
                onBack = {
                    navController.popBackStack()
                },
                viewModel = settingsViewModel
            )
        }

        composable<AboutRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<AboutRoute>()
            AboutScreen(
                highlightKey = route.highlightKey,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<ManageTypesRoute> {
            ManageTypesScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
