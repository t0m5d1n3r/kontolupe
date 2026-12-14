package io.github.t0m5d1n3r.kontolupe.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.t0m5d1n3r.kontolupe.data.AppAppearance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Brand = Color(0xFF1F5FA8)

internal val LightColors = lightColorScheme(
    primary = Brand,
    primaryContainer = Color(0xFFD5E3FF),
    onPrimaryContainer = Color(0xFF001B3E),
    background = Color(0xFFF8F9FC),
    surface = Color(0xFFF8F9FC),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFA7C8FF),
    primaryContainer = Color(0xFF00468C),
    onPrimaryContainer = Color(0xFFD5E3FF),
    background = Color(0xFF111318),
    surface = Color(0xFF111318),
)

/** Gewinn und Verlust: mit Text und Vorzeichen, nicht nur über die Farbe. */
object MoneyColors {
    val positiveLight = Color(0xFF1B6B3A)
    val positiveDark = Color(0xFF7FD69B)
    val negativeLight = Color(0xFFB3261E)
    val negativeDark = Color(0xFFFFB4AB)
    val warningLight = Color(0xFF8A5100)
    val warningDark = Color(0xFFFFB95C)
}

/**
 * Material 3 mit den Systemfarben des Handys (ab Android 12, abschaltbar unter „Mehr → Darstellung“),
 * sonst mit dem Kontolupe-Blau. Hell/dunkel folgt der Wahl in [AppAppearance] (über die Konfiguration).
 */
@Composable
fun KontolupeTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dynamic by AppAppearance.dynamicColors(context).collectAsState()
    val colors = when {
        dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun positiveColor(): Color = if (isSystemInDarkTheme()) MoneyColors.positiveDark else MoneyColors.positiveLight

@Composable
fun negativeColor(): Color = if (isSystemInDarkTheme()) MoneyColors.negativeDark else MoneyColors.negativeLight

/** Für „knapp“ (gelbe Ampel); immer zusammen mit Text verwenden. */
@Composable
fun warningColor(): Color = if (isSystemInDarkTheme()) MoneyColors.warningDark else MoneyColors.warningLight