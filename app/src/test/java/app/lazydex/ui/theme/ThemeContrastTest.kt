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
}
