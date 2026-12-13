package io.github.t0m5d1n3r.kontolupe.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import java.util.Locale

/**
 * Sprache der App: standardmäßig die Systemsprache, wählbar in „Mehr“.
 *
 * Ab Android 13 über die Sprache pro App des Systems (LocaleManager; auch in den Android-Einstellungen
 * der App sichtbar, Liste aus der erzeugten locales_config). Davor speichert die App die Wahl selbst und
 * setzt sie beim Start der Activity ([wrap]). Ohne AppCompat, damit keine zusätzliche Abhängigkeit nötig ist.
 */
object AppLanguage {
    /** Angebotene Sprachen; Namen in der jeweiligen Sprache (werden nicht übersetzt). */
    val options: List<Pair<String, String>> = listOf(
        "de" to "Deutsch",
        "en" to "English",
        "fr" to "Français",
        "es" to "Español",
        "it" to "Italiano",
        "nl" to "Nederlands",
        "pl" to "Polski",
        "pt-PT" to "Português (Portugal)",
        "tr" to "Türkçe",
        "ru" to "Русский",
        "uk" to "Українська",
        "zh-Hans" to "简体中文",
    )

    private const val PREFS = "settings"
    private const val KEY = "language"

    /** Gewählte Sprache als Tag aus [options], null = Systemsprache. */
    fun current(context: Context): String? {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.takeIf { !it.isEmpty }?.get(0)?.toLanguageTag()
        } else {
            prefs(context).getString(KEY, null)
        } ?: return null
        return match(tag)
    }

    /** Setzt die Sprache ([tag] null = Systemsprache) und baut die Oberfläche neu auf. */
    fun set(activity: Activity, tag: String?) {
        store(activity, tag)
        // Ab Android 13 erneuert das System die Activity selbst.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) activity.recreate()
    }

    /** Speichert die Wahl, ohne die Oberfläche neu aufzubauen (auch für Tests vor dem Start). */
    fun store(context: Context, tag: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            prefs(context).edit(commit = true) { if (tag == null) remove(KEY) else putString(KEY, tag) }
        }
    }

    /** Vor Android 13: gewählte Sprache in den Kontext der Activity übernehmen (in attachBaseContext). */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = prefs(base).getString(KEY, null) ?: return base
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(Locale.forLanguageTag(tag)))
        return base.createConfigurationContext(config)
    }

    /** Ordnet z. B. „zh-Hans-CN“ oder „pt-PT“ einem angebotenen Eintrag zu. */
    private fun match(tag: String): String? {
        options.firstOrNull { it.first.equals(tag, ignoreCase = true) }?.let { return it.first }
        val locale = Locale.forLanguageTag(tag)
        return when (locale.language) {
            "zh" -> "zh-Hans"
            "pt" -> "pt-PT"
            else -> options.firstOrNull { it.first == locale.language }?.first
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
