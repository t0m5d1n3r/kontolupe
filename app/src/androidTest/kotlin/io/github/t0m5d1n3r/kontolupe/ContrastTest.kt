package io.github.t0m5d1n3r.kontolupe

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.t0m5d1n3r.kontolupe.ui.theme.DarkColors
import io.github.t0m5d1n3r.kontolupe.ui.theme.LightColors
import io.github.t0m5d1n3r.kontolupe.ui.theme.MoneyColors
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Kontraste der eigenen Farben (ohne Systemfarben) nach WCAG 2.1: Fließtext mindestens 4,5 : 1.
 * Die Systemfarben (Material You) liefert Android selbst mit geprüften Kontrasten.
 */
@RunWith(AndroidJUnit4::class)
class ContrastTest {
    private fun ratio(a: Color, b: Color): Double {
        val l1 = a.luminance().toDouble()
        val l2 = b.luminance().toDouble()
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    private fun check(name: String, fg: Color, bg: Color, min: Double = 4.5) {
        val r = ratio(fg, bg)
        assertTrue("$name: Kontrast ${"%.2f".format(r)} : 1 < $min : 1", r >= min)
    }

    @Test
    fun textColorsOnBackgroundsInLightAndDarkMode() {
        listOf("hell" to LightColors, "dunkel" to DarkColors).forEach { (mode, s) ->
            check("$mode onBackground", s.onBackground, s.background)
            check("$mode onSurface", s.onSurface, s.surface)
            check("$mode onSurfaceVariant", s.onSurfaceVariant, s.surface)
            check("$mode primary auf surface", s.primary, s.surface)
            check("$mode onPrimary", s.onPrimary, s.primary)
            check("$mode onPrimaryContainer", s.onPrimaryContainer, s.primaryContainer)
            check("$mode onSecondaryContainer", s.onSecondaryContainer, s.secondaryContainer)
            check("$mode error", s.error, s.surface)
        }
    }

    @Test
    fun gainLossAndWarningColors() {
        val light = listOf(LightColors.surface, LightColors.background, LightColors.surfaceContainerHighest)
        val dark = listOf(DarkColors.surface, DarkColors.background, DarkColors.surfaceContainerHighest)
        light.forEach { bg ->
            check("Gewinn hell", MoneyColors.positiveLight, bg)
            check("Verlust hell", MoneyColors.negativeLight, bg)
            check("Warnung hell", MoneyColors.warningLight, bg)
        }
        dark.forEach { bg ->
            check("Gewinn dunkel", MoneyColors.positiveDark, bg)
            check("Verlust dunkel", MoneyColors.negativeDark, bg)
            check("Warnung dunkel", MoneyColors.warningDark, bg)
        }
    }
}
