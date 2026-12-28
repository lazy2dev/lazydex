package app.lazydex

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import app.lazydex.data.local.ThemePreferences
import app.lazydex.data.local.ThemePreset
import app.lazydex.data.tracker.anilist.AnilistApi
import app.lazydex.data.tracker.anilist.AnilistTokenStore
import app.lazydex.ui.navigation.LazyDexNavGraph
import app.lazydex.ui.navigation.MainShellRoute
import app.lazydex.ui.navigation.OnboardingRoute
import app.lazydex.ui.theme.LazyDexTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val themePreferences: ThemePreferences by inject()
    private val tokenStore: AnilistTokenStore by inject()
    private val client: AnilistApi by inject()

    private var ready = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Prevent splash screen showing up on configuration changes
        val splashScreen = if (savedInstanceState == null) installSplashScreen() else null

        super.onCreate(savedInstanceState)

        handleAniListAuthIntent(intent)

        enableEdgeToEdge()
        setContent {
            val themeMode by themePreferences.themeMode.collectAsState(initial = "DARK")
            val themePreset by themePreferences.themePreset.collectAsState(initial = ThemePreset.DEFAULT)
            val amoledMode by themePreferences.amoledMode.collectAsState(initial = false)
            val hasCompletedOnboarding by themePreferences.hasCompletedOnboarding.collectAsState(initial = null)
            if (hasCompletedOnboarding == false) {
                ready = true
            }

            val isDark = when (themeMode) {
                "LIGHT" -> false
                "DARK" -> true
                else -> isSystemInDarkTheme()
            }

            LazyDexTheme(
                darkTheme = isDark,
                themePreset = themePreset,
                amoledMode = amoledMode
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    hasCompletedOnboarding?.let { completed ->
                        val navController = rememberNavController()
                        LazyDexNavGraph(
                            navController = navController,
                            startDestination = if (completed) MainShellRoute else OnboardingRoute,
                            onCompleteOnboarding = {
                                lifecycleScope.launch {
                                    themePreferences.setHasCompletedOnboarding(true)
                                }
                            },
                            onFirstContentReady = {
                                ready = true
                            },
                        )
                    }
                }
            }
        }

        val startTime = System.currentTimeMillis()
        splashScreen?.setKeepOnScreenCondition {
            val elapsed = System.currentTimeMillis() - startTime
            elapsed <= SPLASH_MIN_DURATION || (!ready && elapsed <= SPLASH_MAX_DURATION)
        }
        setSplashScreenExitAnimation(splashScreen)
    }

    @Suppress("DEPRECATION")
    private fun setSplashScreenExitAnimation(splashScreen: SplashScreen?) {
        val root = findViewById<View>(android.R.id.content) ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && splashScreen != null) {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT

            splashScreen.setOnExitAnimationListener { splashProvider ->
                // For some reason the SplashScreen applies (incorrect) Y translation to the iconView
                splashProvider.iconView.translationY = 0F

                val density = resources.displayMetrics.density
                val activityAnim = ValueAnimator.ofFloat(1F, 0F).apply {
                    interpolator = DecelerateInterpolator()
                    duration = SPLASH_EXIT_ANIM_DURATION
                    addUpdateListener { va ->
                        val value = va.animatedValue as Float
                        root.translationY = value * 16f * density
                    }
                }

                val splashAnim = ValueAnimator.ofFloat(1F, 0F).apply {
                    interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
                    duration = SPLASH_EXIT_ANIM_DURATION
                    addUpdateListener { va ->
                        val value = va.animatedValue as Float
                        splashProvider.view.alpha = value
                    }
                    doOnEnd {
                        splashProvider.remove()
                    }
                }

                activityAnim.start()
                splashAnim.start()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAniListAuthIntent(intent)
    }

    private fun handleAniListAuthIntent(intent: Intent?) {
        val rawUri = intent?.data?.toString() ?: return
        val token = extractAniListToken(rawUri) ?: return
        lifecycleScope.launch {
            try {
                tokenStore.accessToken = token
                val viewer = withContext(Dispatchers.IO) { client.getCurrentUser() }
                tokenStore.saveUser(
                    id = viewer.id,
                    name = viewer.name,
                    adult = viewer.options?.displayAdultContent ?: false,
                    scoreFmt = viewer.mediaListOptions?.scoreFormat
                )
                Toast.makeText(this@MainActivity, "Logged in to AniList as ${viewer.name}", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "AniList login failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    companion object {
        private const val SPLASH_MIN_DURATION = 500L
        private const val SPLASH_MAX_DURATION = 5000L
        private const val SPLASH_EXIT_ANIM_DURATION = 400L

        fun extractAniListToken(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            if (!raw.startsWith("lazydex://anilist-auth", ignoreCase = true)) return null
            val fragmentOrQuery = raw.substringAfter('#', "").ifBlank { raw.substringAfter('?', "") }
            val match = Regex("""access_token=([^&]+)""").find(fragmentOrQuery)
            return match?.groupValues?.get(1)?.trim()
        }
    }
}
