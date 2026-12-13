package io.github.t0m5d1n3r.kontolupe.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.data.AppLanguage

/** Name der eingestellten Sprache („Systemsprache“ oder der Name in der Sprache selbst). */
@Composable
fun currentLanguageName(): String {
    val context = LocalContext.current
    val tag = remember { AppLanguage.current(context) }
    return AppLanguage.options.firstOrNull { it.first == tag }?.second ?: stringResource(R.string.language_system)
}

/**
 * Knopf (vom Aufrufer gestaltet), der die Sprachauswahl öffnet: „Systemsprache“ zuerst,
 * dann die angebotenen Sprachen mit ihrem eigenen Namen.
 */
@Composable
fun LanguageButton(button: @Composable (onClick: () -> Unit) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    button { open = true }
    if (!open) return

    val activity = LocalActivity.current ?: return
    val current = remember { AppLanguage.current(activity) }
    val entries = listOf<Pair<String?, String>>(null to stringResource(R.string.language_system)) + AppLanguage.options
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.language_dialog_title)) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                entries.forEach { (tag, name) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = tag == current, role = Role.RadioButton) {
                                open = false
                                if (tag != current) AppLanguage.set(activity, tag)
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = tag == current, onClick = null)
                        // Sprachnamen in ihrer eigenen Sprache auszeichnen (richtige Schrift, Vorlesen)
                        Text(
                            name,
                            Modifier.padding(start = 12.dp),
                            style = MaterialTheme.typography.bodyLarge.copy(localeList = tag?.let { LocaleList(it) }),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}
