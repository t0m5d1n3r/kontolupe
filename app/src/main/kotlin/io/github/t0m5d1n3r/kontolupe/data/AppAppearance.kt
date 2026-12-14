package io.github.t0m5d1n3r.kontolupe.data

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Darstellung: hell, dunkel oder wie das System, und ob die Systemfarben (Material You, ab Android 12) gelten.
 *
 * Hell/dunkel wirkt auf die ganze App, auch auf Ressourcen (values-night, Illustrationen):
 * ab Android 12 über den Nachtmodus pro App des Systems (UiModeManager), davor setzt die App ihn beim Start
 * der Activity selbst ([wrap]), wie die Sprache in [AppLanguage]. Die Wahl liegt in den Einstellungen der App.
 */
object AppAppearance {
    enum class Mode { SYSTEM, LIGHT, DARK }

    private const val PREFS = "settings"
    private const val KEY_MODE = "theme"
    private const val KEY_DYNAMIC = "dynamic_colors"

    /** Systemfarben gibt es erst ab Android 12. */
    val dynamicAvailable: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    private var dynamicState: MutableStateFlow<Boolean>? = null

    fun mode(context: Context): Mode =
        prefs(context).getString(KEY_MODE, null)?.let { runCatching { Mode.valueOf(it) }.getOrNull() } ?: Mode.SYSTEM

    /** Speichert die Wahl und baut die Oberfläche neu auf (ab Android 12 macht das das System). */
    fun setMode(activity: Activity, mode: Mode) {
        prefs(activity).edit(commit = true) { if (mode == Mode.SYSTEM) remove(KEY_MODE) else putString(KEY_MODE, mode.name) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            activity.getSystemService(UiModeManager::class.java).setApplicationNightMode(
                when (mode) {
                    Mode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                    Mode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    Mode.DARK -> UiModeManager.MODE_NIGHT_YES
                },
            )
        } else {
            activity.recreate()
        }
    }

    /** Systemfarben an (Standard) oder Kontolupe-Blau; wirkt sofort. */
    fun dynamicColors(context: Context): StateFlow<Boolean> = dynamicFlow(context)

    fun setDynamicColors(context: Context, on: Boolean) {
        prefs(context).edit { putBoolean(KEY_DYNAMIC, on) }
        dynamicFlow(context).value = on
    }

    @Synchronized
    private fun dynamicFlow(context: Context): MutableStateFlow<Boolean> =
        dynamicState ?: MutableStateFlow(prefs(context).getBoolean(KEY_DYNAMIC, true)).also { dynamicState = it }

    /** Vor Android 12: gewählten Hell-/Dunkelmodus in den Kontext der Activity übernehmen (in attachBaseContext). */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return base
        val night = when (mode(base)) {
            Mode.SYSTEM -> return base
            Mode.LIGHT -> Configuration.UI_MODE_NIGHT_NO
            Mode.DARK -> Configuration.UI_MODE_NIGHT_YES
        }
        val config = Configuration(base.resources.configuration)
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        return base.createConfigurationContext(config)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
