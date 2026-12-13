package io.github.t0m5d1n3r.kontolupe.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * Übersetzt einen deutschen Text des Kerns (Steuerbereiche, Beleg-Checkliste, Regionen, Wertpapierarten).
 * Die Übersetzungen stammen aus der Finance Console (tools/web-strings.mjs). Unbekannte Texte – etwa eine
 * selbst eingetippte Branche – bleiben unverändert.
 */
@Composable
fun webText(de: String): String = WEB_TEXTS[de]?.let { stringResource(it) } ?: de

fun Resources.webText(de: String): String = WEB_TEXTS[de]?.let(::getString) ?: de
