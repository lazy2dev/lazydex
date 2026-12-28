package app.lazydex.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import app.lazydex.data.local.ThemePreset
import kotlin.math.max
import kotlin.math.min

private val DarkInk = Color(0xFF1A1C1E)

internal fun wcagContrastRatio(foreground: Color, background: Color): Float {
    val l1 = foreground.luminance()
    val l2 = background.luminance()
    return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
}

internal fun bestOnColor(background: Color): Color {
    val darkContrast = wcagContrastRatio(DarkInk, background)
    val lightContrast = wcagContrastRatio(Color.White, background)
    if (darkContrast >= 4.5f && darkContrast >= lightContrast) return DarkInk
    if (lightContrast >= 4.5f) return Color.White
    val blackContrast = wcagContrastRatio(Color.Black, background)
    return when {
        blackContrast >= darkContrast && blackContrast >= lightContrast -> Color.Black
        darkContrast >= lightContrast -> DarkInk
        else -> Color.White
    }
}

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF0A1929),
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFD6E8FA),
    secondary = DarkSecondary,
    onSecondary = Color(0xFFE2E8F0),
    secondaryContainer = Color(0xFF2B323D),
    onSecondaryContainer = Color(0xFFCBD5E1),
    tertiary = Color(0xFF7FAEE0),
    onTertiary = bestOnColor(Color(0xFF7FAEE0)),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF9EA4B0),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkToolbar,
    surfaceContainerHigh = DarkToolbar,
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E8F9),
    onPrimaryContainer = Color(0xFF0E2A47),
    secondary = Color(0xFF5D738A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1E8F0),
    onSecondaryContainer = Color(0xFF212B36),
    tertiary = Color(0xFF2B6CB0),
    onTertiary = bestOnColor(Color(0xFF2B6CB0)),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = Color(0xFFE6E9ED),
    onSurfaceVariant = Color(0xFF495057),
    surfaceContainerLow = LightSurface,
    surfaceContainer = Color(0xFFE9ECEF),
    surfaceContainerHigh = Color(0xFFE9ECEF),
    surfaceContainerHighest = Color(0xFFE6E9ED),
    outline = LightOutline
)

private fun presetScheme(
    dark: Boolean,
    primaryLight: Long,
    onPrimaryLight: Long,
    primaryContainerLight: Long,
    secondaryLight: Long,
    tertiaryLight: Long,
    bgLight: Long,
    surfaceContainerLight: Long,
    primaryDark: Long,
    onPrimaryDark: Long,
    primaryContainerDark: Long,
    secondaryDark: Long,
    tertiaryDark: Long,
    bgDark: Long,
    surfaceDark: Long,
    surfaceVariantDark: Long,
    surfaceContainerDark: Long,
    onDark: Long = 0xFFE5E7EB
): ColorScheme = if (dark) {
    val p = Color(primaryDark)
    val s = Color(secondaryDark)
    val t = Color(tertiaryDark)
    val container = Color(primaryContainerDark)
    darkColorScheme(
        primary = p,
        onPrimary = Color(onPrimaryDark),
        primaryContainer = container,
        onPrimaryContainer = bestOnColor(container),
        secondary = s,
        onSecondary = bestOnColor(s),
        secondaryContainer = Color(surfaceVariantDark),
        onSecondaryContainer = Color(onDark),
        tertiary = t,
        onTertiary = bestOnColor(t),
        background = Color(bgDark),
        onBackground = Color(onDark),
        surface = Color(surfaceDark),
        onSurface = Color(onDark),
        surfaceVariant = Color(surfaceVariantDark),
        onSurfaceVariant = Color(onDark).copy(alpha = 0.72f),
        surfaceContainerLow = Color(surfaceDark),
        surfaceContainer = Color(surfaceContainerDark),
        surfaceContainerHigh = Color(surfaceContainerDark),
        surfaceContainerHighest = Color(surfaceVariantDark),
        outline = Color(onDark).copy(alpha = 0.14f)
    )
} else {
    val p = Color(primaryLight)
    val s = Color(secondaryLight)
    val t = Color(tertiaryLight)
    val container = Color(primaryContainerLight)
    lightColorScheme(
        primary = p,
        onPrimary = Color(onPrimaryLight),
        primaryContainer = container,
        onPrimaryContainer = bestOnColor(container),
        secondary = s,
        onSecondary = bestOnColor(s),
        secondaryContainer = Color(surfaceContainerLight),
        onSecondaryContainer = Color(0xFF1A1C1E),
        tertiary = t,
        onTertiary = bestOnColor(t),
        background = Color(bgLight),
        onBackground = Color(0xFF1A1C1E),
        surface = Color(bgLight),
        onSurface = Color(0xFF1A1C1E),
        surfaceVariant = Color(surfaceContainerLight),
        onSurfaceVariant = Color(0xFF49454F),
        surfaceContainerLow = Color(bgLight),
        surfaceContainer = Color(surfaceContainerLight),
        surfaceContainerHigh = Color(surfaceContainerLight),
        surfaceContainerHighest = Color(surfaceContainerLight),
        outline = Color(0xFF79747E).copy(alpha = 0.35f)
    )
}

internal fun ThemePreset.toColorScheme(dark: Boolean): ColorScheme = when (this) {
    ThemePreset.DEFAULT, ThemePreset.DYNAMIC -> if (dark) DarkColorScheme else LightColorScheme
    ThemePreset.GREEN_APPLE -> presetScheme(
        dark = dark,
        primaryLight = 0xFF188140, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFA2F6B3,
        secondaryLight = 0xFF188140, tertiaryLight = 0xFF39656B,
        bgLight = 0xFFF6FBF3, surfaceContainerLight = 0xFFE6EFE2,
        primaryDark = 0xFF7ADB8F, onPrimaryDark = 0xFF003917, primaryContainerDark = 0xFF017737,
        secondaryDark = 0xFF7ADB8F, tertiaryDark = 0xFFA1CED5,
        bgDark = 0xFF0F1510, surfaceDark = 0xFF151C16, surfaceVariantDark = 0xFF202A22, surfaceContainerDark = 0xFF1B231D
    )
    ThemePreset.LAVENDER -> presetScheme(
        dark = dark,
        primaryLight = 0xFF7B46AF, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFF6B3E98,
        secondaryLight = 0xFF7B46AF, tertiaryLight = 0xFFEDE2FF,
        bgLight = 0xFFEDE2FF, surfaceContainerLight = 0xFFE0D1F7,
        primaryDark = 0xFFA177FF, onPrimaryDark = 0xFF111129, primaryContainerDark = 0xFFA177FF,
        secondaryDark = 0xFFA177FF, tertiaryDark = 0xFF5E5E7B,
        bgDark = 0xFF111129, surfaceDark = 0xFF161634, surfaceVariantDark = 0xFF22224C, surfaceContainerDark = 0xFF1B1B3E
    )
    ThemePreset.MIDNIGHT_DUSK -> presetScheme(
        dark = dark,
        primaryLight = 0xFFBB0054, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFFFD9E1,
        secondaryLight = 0xFFBB0054, tertiaryLight = 0xFF006638,
        bgLight = 0xFFFFFBFF, surfaceContainerLight = 0xFFF4EBF0,
        primaryDark = 0xFFF02475, onPrimaryDark = 0xFFFFFFFF, primaryContainerDark = 0xFFBD1C5C,
        secondaryDark = 0xFFF02475, tertiaryDark = 0xFF55971C,
        bgDark = 0xFF16151D, surfaceDark = 0xFF1C1B24, surfaceVariantDark = 0xFF2A2736, surfaceContainerDark = 0xFF23212D
    )
    ThemePreset.NORD -> presetScheme(
        dark = dark,
        primaryLight = 0xFF5E81AC, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFD8DEE9,
        secondaryLight = 0xFF81A1C1, tertiaryLight = 0xFF88C0D0,
        bgLight = 0xFFECEFF4, surfaceContainerLight = 0xFFE5E9F0,
        primaryDark = 0xFF88C0D0, onPrimaryDark = 0xFF2E3440, primaryContainerDark = 0xFF5E81AC,
        secondaryDark = 0xFF81A1C1, tertiaryDark = 0xFFA3BE8C,
        bgDark = 0xFF2E3440, surfaceDark = 0xFF333946, surfaceVariantDark = 0xFF434C5E, surfaceContainerDark = 0xFF3B4252
    )
    ThemePreset.STRAWBERRY_DAIQUIRI -> presetScheme(
        dark = dark,
        primaryLight = 0xFFB61E40, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFFFDADD,
        secondaryLight = 0xFFB61E40, tertiaryLight = 0xFF775930,
        bgLight = 0xFFFFF8F7, surfaceContainerLight = 0xFFF8E6E7,
        primaryDark = 0xFFED4A65, onPrimaryDark = 0xFFFFFFFF, primaryContainerDark = 0xFF91002A,
        secondaryDark = 0xFFED4A65, tertiaryDark = 0xFFE8C08E,
        bgDark = 0xFF1E1315, surfaceDark = 0xFF25181B, surfaceVariantDark = 0xFF382327, surfaceContainerDark = 0xFF2F1D21
    )
    ThemePreset.TAKO -> presetScheme(
        dark = dark,
        primaryLight = 0xFF66577E, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFF66577E,
        secondaryLight = 0xFF66577E, tertiaryLight = 0xFFF3B375,
        bgLight = 0xFFF7F5FF, surfaceContainerLight = 0xFFECE6F7,
        primaryDark = 0xFFF3B375, onPrimaryDark = 0xFF38294E, primaryContainerDark = 0xFFF3B375,
        secondaryDark = 0xFFF3B375, tertiaryDark = 0xFF66577E,
        bgDark = 0xFF21212E, surfaceDark = 0xFF262635, surfaceVariantDark = 0xFF343448, surfaceContainerDark = 0xFF2C2C3D
    )
    ThemePreset.TEALTURQUOISE -> presetScheme(
        dark = dark,
        primaryLight = 0xFF008080, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFF008080,
        secondaryLight = 0xFF008080, tertiaryLight = 0xFFBFDFDF,
        bgLight = 0xFFFAFAFA, surfaceContainerLight = 0xFFE6F0F0,
        primaryDark = 0xFF40E0D0, onPrimaryDark = 0xFF000000, primaryContainerDark = 0xFF40E0D0,
        secondaryDark = 0xFF40E0D0, tertiaryDark = 0xFF185454,
        bgDark = 0xFF181D1E, surfaceDark = 0xFF1E2425, surfaceVariantDark = 0xFF283133, surfaceContainerDark = 0xFF222A2B
    )
    ThemePreset.TIDAL_WAVE -> presetScheme(
        dark = dark,
        primaryLight = 0xFF006780, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFB4D4DF,
        secondaryLight = 0xFF006780, tertiaryLight = 0xFF92F7BC,
        bgLight = 0xFFF6FAFC, surfaceContainerLight = 0xFFE4EEF3,
        primaryDark = 0xFF5ED4FC, onPrimaryDark = 0xFF003544, primaryContainerDark = 0xFF004D61,
        secondaryDark = 0xFF5ED4FC, tertiaryDark = 0xFF92F7BC,
        bgDark = 0xFF0A141A, surfaceDark = 0xFF0F1C24, surfaceVariantDark = 0xFF192B36, surfaceContainerDark = 0xFF14242E
    )
    ThemePreset.YINYANG -> presetScheme(
        dark = dark,
        primaryLight = 0xFF000000, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFF000000,
        secondaryLight = 0xFF000000, tertiaryLight = 0xFF555555,
        bgLight = 0xFFFDFDFD, surfaceContainerLight = 0xFFEEEEEE,
        primaryDark = 0xFFFFFFFF, onPrimaryDark = 0xFF000000, primaryContainerDark = 0xFFFFFFFF,
        secondaryDark = 0xFFFFFFFF, tertiaryDark = 0xFFAAAAAA,
        bgDark = 0xFF141414, surfaceDark = 0xFF1B1B1B, surfaceVariantDark = 0xFF2A2A2A, surfaceContainerDark = 0xFF222222
    )
    ThemePreset.YOTSUBA -> presetScheme(
        dark = dark,
        primaryLight = 0xFFAE3200, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFFFDBCF,
        secondaryLight = 0xFFAE3200, tertiaryLight = 0xFF6B5E2F,
        bgLight = 0xFFFFF8F6, surfaceContainerLight = 0xFFF6E7E2,
        primaryDark = 0xFFFFB59D, onPrimaryDark = 0xFF5F1600, primaryContainerDark = 0xFF862200,
        secondaryDark = 0xFFFFB59D, tertiaryDark = 0xFFD7C68D,
        bgDark = 0xFF1B1210, surfaceDark = 0xFF231815, surfaceVariantDark = 0xFF33231F, surfaceContainerDark = 0xFF2B1D1A
    )
    ThemePreset.CLOUDFLARE -> presetScheme(
        dark = dark,
        primaryLight = 0xFFF38020, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFFDE0C6,
        secondaryLight = 0xFFF59340, tertiaryLight = 0xFF404242,
        bgLight = 0xFFF7F7F7, surfaceContainerLight = 0xFFECECEC,
        primaryDark = 0xFFF38020, onPrimaryDark = 0xFF1B1B1B, primaryContainerDark = 0xFF7A3B08,
        secondaryDark = 0xFFF59340, tertiaryDark = 0xFF949999,
        bgDark = 0xFF1B1B1B, surfaceDark = 0xFF222222, surfaceVariantDark = 0xFF2F2F2F, surfaceContainerDark = 0xFF282828
    )
    ThemePreset.COTTONCANDY -> presetScheme(
        dark = dark,
        primaryLight = 0xFF9E3B63, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFFFD9E4,
        secondaryLight = 0xFF3B7A9E, tertiaryLight = 0xFF7B5EA7,
        bgLight = 0xFFFFF8FA, surfaceContainerLight = 0xFFF7E8EE,
        primaryDark = 0xFFFFB1CD, onPrimaryDark = 0xFF5E1134, primaryContainerDark = 0xFF7F234B,
        secondaryDark = 0xFF9ED4F5, tertiaryDark = 0xFFCDB9F2,
        bgDark = 0xFF1A1418, surfaceDark = 0xFF221A1F, surfaceVariantDark = 0xFF31252D, surfaceContainerDark = 0xFF2A1F26
    )
    ThemePreset.DOOM -> presetScheme(
        dark = dark,
        primaryLight = 0xFFB00020, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFFFDAD6,
        secondaryLight = 0xFF7D2E2E, tertiaryLight = 0xFF6B5344,
        bgLight = 0xFFFAF6F6, surfaceContainerLight = 0xFFEFE4E4,
        primaryDark = 0xFFFF5252, onPrimaryDark = 0xFF2B0000, primaryContainerDark = 0xFF8C0009,
        secondaryDark = 0xFFFF8A80, tertiaryDark = 0xFFE0B495,
        bgDark = 0xFF140D0D, surfaceDark = 0xFF1C1313, surfaceVariantDark = 0xFF2B1C1C, surfaceContainerDark = 0xFF241717
    )
    ThemePreset.MATRIX -> presetScheme(
        dark = dark,
        primaryLight = 0xFF007E33, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFC8F7DC,
        secondaryLight = 0xFF005C24, tertiaryLight = 0xFF2E7D32,
        bgLight = 0xFFF4FBF6, surfaceContainerLight = 0xFFE2F2E6,
        primaryDark = 0xFF00FF66, onPrimaryDark = 0xFF00240D, primaryContainerDark = 0xFF005221,
        secondaryDark = 0xFF39E67D, tertiaryDark = 0xFF80FFAA,
        bgDark = 0xFF070F0A, surfaceDark = 0xFF0D1710, surfaceVariantDark = 0xFF15261A, surfaceContainerDark = 0xFF111F15
    )
    ThemePreset.MOCHA -> presetScheme(
        dark = dark,
        primaryLight = 0xFF6F4E37, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFEDD9C9,
        secondaryLight = 0xFF8B654B, tertiaryLight = 0xFF5D7052,
        bgLight = 0xFFFAF6F2, surfaceContainerLight = 0xFFEFE6DE,
        primaryDark = 0xFFD7B89C, onPrimaryDark = 0xFF3A2414, primaryContainerDark = 0xFF543924,
        secondaryDark = 0xFFC29F82, tertiaryDark = 0xFFA6C098,
        bgDark = 0xFF181310, surfaceDark = 0xFF201A16, surfaceVariantDark = 0xFF2E251F, surfaceContainerDark = 0xFF271F1A
    )
    ThemePreset.SAPPHIRE -> presetScheme(
        dark = dark,
        primaryLight = 0xFF1D4ED8, onPrimaryLight = 0xFFFFFFFF, primaryContainerLight = 0xFFDBEAFE,
        secondaryLight = 0xFF2563EB, tertiaryLight = 0xFF0284C7,
        bgLight = 0xFFF5F8FF, surfaceContainerLight = 0xFFE5ECFA,
        primaryDark = 0xFF60A5FA, onPrimaryDark = 0xFF0A2454, primaryContainerDark = 0xFF1E3A8A,
        secondaryDark = 0xFF93C5FD, tertiaryDark = 0xFF38BDF8,
        bgDark = 0xFF0B1220, surfaceDark = 0xFF10192D, surfaceVariantDark = 0xFF1B2845, surfaceContainerDark = 0xFF152138
    )
}

internal fun ColorScheme.applyAmoledOverrides(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF1F2126),
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color(0xFF0A0A0A),
    surfaceContainerHigh = Color(0xFF0E0E0E),
    surfaceContainerHighest = Color(0xFF1F2126),
)

@Composable
fun LazyDexTheme(
    darkTheme: Boolean = true, // Default to Dark mode
    dynamicColor: Boolean = true,
    themePreset: ThemePreset = ThemePreset.DEFAULT,
    amoledMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var colorScheme = when {
        themePreset == ThemePreset.DYNAMIC && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> themePreset.toColorScheme(darkTheme)
    }

    if (darkTheme && amoledMode) {
        colorScheme = colorScheme.applyAmoledOverrides()
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

private fun ensureReadableOnBackground(
    seedColor: Color,
    background: Color,
    isDark: Boolean,
    minContrast: Float = 4.5f,
): Color {
    var candidate = seedColor.copy(alpha = 1f)
    if (wcagContrastRatio(candidate, background) >= minContrast) return candidate
    val target = if (isDark) Color.White else Color.Black
    repeat(16) {
        val t = (it + 1) / 16f
        val next = Color(
            red = candidate.red + (target.red - candidate.red) * t,
            green = candidate.green + (target.green - candidate.green) * t,
            blue = candidate.blue + (target.blue - candidate.blue) * t,
            alpha = 1f,
        )
        if (wcagContrastRatio(next, background) >= minContrast) {
            return next
        }
    }
    return target
}

/**
 * Derives a dynamic ColorScheme for the Media Details screen based on the cover's vibrant seed color.
 */
fun coverColorScheme(
    seedColor: Color,
    isDark: Boolean,
    base: ColorScheme
): ColorScheme {
    val adjustedPrimary = ensureReadableOnBackground(
        seedColor = seedColor,
        background = base.background,
        isDark = isDark,
    )
    val containerBase = if (isDark) base.surface else base.surfaceContainerHigh
    val containerAlpha = if (isDark) 0.26f else 0.22f
    val pc = adjustedPrimary.copy(alpha = containerAlpha).compositeOver(containerBase)
    val sc = adjustedPrimary.copy(alpha = containerAlpha).compositeOver(containerBase)

    return base.copy(
        primary = adjustedPrimary,
        onPrimary = bestOnColor(adjustedPrimary),
        primaryContainer = pc,
        onPrimaryContainer = bestOnColor(pc),
        surfaceTint = adjustedPrimary,
        secondary = adjustedPrimary,
        onSecondary = bestOnColor(adjustedPrimary),
        secondaryContainer = sc,
        onSecondaryContainer = bestOnColor(sc),
        outlineVariant = base.onSurface.copy(alpha = 0.16f),
    )
}
