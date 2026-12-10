package app.lazydex.crash

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.lazydex.MainActivity
import app.lazydex.data.local.ThemePreset
import app.lazydex.data.local.ThemePreferences
import app.lazydex.ui.crash.CrashScreen
import app.lazydex.ui.theme.LazyDexTheme
import org.koin.android.ext.android.inject

class CrashActivity : ComponentActivity() {

    private val themePreferences: ThemePreferences by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val exception = GlobalExceptionHandler.getThrowableFromIntent(intent)
        setContent {
            val themeMode by themePreferences.themeMode.collectAsState(initial = "DARK")
            val themePreset by themePreferences.themePreset.collectAsState(initial = ThemePreset.DEFAULT)
            val amoledMode by themePreferences.amoledMode.collectAsState(initial = false)

            val isDark = when (themeMode) {
                "LIGHT" -> false
                "DARK" -> true
                else -> isSystemInDarkTheme()
            }

            LazyDexTheme(
                darkTheme = isDark,
                themePreset = themePreset,
                amoledMode = amoledMode,
            ) {
                CrashScreen(
                    exception = exception,
                    onRestartClick = {
                        finishAffinity()
                        startActivity(Intent(this@CrashActivity, MainActivity::class.java))
                    },
                )
            }
        }
    }
}
