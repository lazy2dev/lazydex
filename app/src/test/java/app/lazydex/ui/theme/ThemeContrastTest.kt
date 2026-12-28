package app.lazydex.ui.theme

import androidx.compose.ui.graphics.Color
import app.lazydex.data.local.ThemePreset
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    @Test
    fun `all theme presets meet WCAG AA contrast for badge and button token pairs`() {
        val minTextContrast = 4.5f
        ThemePreset.entries.filter { it != ThemePreset.DYNAMIC }.forEach { preset ->
            listOf(false, true).forEach { dark ->
                val base = preset.toColorScheme(dark)
                val schemes = if (dark) listOf(base, base.applyAmoledOverrides()) else listOf(base)
                schemes.forEachIndexed { idx, scheme ->
                    val variant = if (!dark) "Light" else if (idx == 0) "Dark" else "AMOLED"
                    val label = "${preset.name} ($variant)"

                    val sec = wcagContrastRatio(scheme.onSecondary, scheme.secondary)
                    assertTrue("$label onSecondary/secondary too low: $sec", sec >= minTextContrast)

                    val ter = wcagContrastRatio(scheme.onTertiary, scheme.tertiary)
                    assertTrue("$label onTertiary/tertiary too low: $ter", ter >= minTextContrast)

                    val pc = wcagContrastRatio(scheme.onPrimaryContainer, scheme.primaryContainer)
                    assertTrue("$label onPrimaryContainer/primaryContainer too low: $pc", pc >= minTextContrast)

                    val sv = wcagContrastRatio(scheme.onSurfaceVariant, scheme.surfaceVariant)
                    assertTrue("$label onSurfaceVariant/surfaceVariant too low: $sv", sv >= minTextContrast)

                    if (idx == 1) {
                        val amoledLift = wcagContrastRatio(scheme.surfaceVariant, Color.Black)
                        assertTrue("$label AMOLED surfaceVariant too close to black: $amoledLift", amoledLift >= 1.25f)
                    }
                }
            }
        }
    }

    @Test
    fun `coverColorScheme meets WCAG AA contrast across extreme seeds`() {
        val seeds = listOf(
            "Coral" to Color(0xFFD97B6C),
            "Black" to Color.Black,
            "Navy" to Color(0xFF000080),
            "White" to Color.White,
            "Yellow" to Color.Yellow,
        )
        val baseDark = ThemePreset.DEFAULT.toColorScheme(dark = true)
        val baseAmoled = baseDark.applyAmoledOverrides()
        val baseLight = ThemePreset.DEFAULT.toColorScheme(dark = false)

        val bases = listOf(
            Triple("Dark", true, baseDark),
            Triple("AMOLED", true, baseAmoled),
            Triple("Light", false, baseLight),
        )

        bases.forEach { (mode, isDark, base) ->
            seeds.forEach { (seedName, seed) ->
                val scheme = coverColorScheme(seed, isDark = isDark, base = base)
                val label = "$seedName ($mode)"

                assertTrue(
                    "$label primary/bg too low: ${wcagContrastRatio(scheme.primary, base.background)}",
                    wcagContrastRatio(scheme.primary, base.background) >= 4.5f,
                )
                assertTrue(
                    "$label onPrimary/primary too low: ${wcagContrastRatio(scheme.onPrimary, scheme.primary)}",
                    wcagContrastRatio(scheme.onPrimary, scheme.primary) >= 4.5f,
                )
                assertTrue(
                    "$label onSecondary/secondary too low: ${wcagContrastRatio(scheme.onSecondary, scheme.secondary)}",
                    wcagContrastRatio(scheme.onSecondary, scheme.secondary) >= 4.5f,
                )
                assertTrue(
                    "$label onPrimaryContainer/primaryContainer too low: ${wcagContrastRatio(scheme.onPrimaryContainer, scheme.primaryContainer)}",
                    wcagContrastRatio(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5f,
                )
                assertTrue(
                    "$label onSecondaryContainer/secondaryContainer too low: ${wcagContrastRatio(scheme.onSecondaryContainer, scheme.secondaryContainer)}",
                    wcagContrastRatio(scheme.onSecondaryContainer, scheme.secondaryContainer) >= 4.5f,
                )
                assertTrue(
                    "$label FilterChip secondaryContainer vs surfaceContainerHigh too close: ${wcagContrastRatio(scheme.secondaryContainer, scheme.surfaceContainerHigh)}",
                    wcagContrastRatio(scheme.secondaryContainer, scheme.surfaceContainerHigh) >= 1.15f,
                )
            }
        }
    }
}
