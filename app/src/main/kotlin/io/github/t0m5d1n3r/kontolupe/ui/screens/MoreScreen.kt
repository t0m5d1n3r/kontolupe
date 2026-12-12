package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.BuildConfig
import io.github.t0m5d1n3r.kontolupe.Connection
import io.github.t0m5d1n3r.kontolupe.UiState
import io.github.t0m5d1n3r.kontolupe.core.bank.TanGuard

@Composable
fun MoreScreen(
    state: UiState,
    onDisconnect: () -> Unit,
    onLock: () -> Unit,
    onResetGuard: () -> Unit,
    onChangeCredentials: () -> Unit,
    onWipe: () -> Unit,
    onEndDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmReset by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }

    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (state.demo) {
            SectionTitle("Demo")
            InfoCard("Sie sehen erfundene Beispieldaten. Mit echten Daten arbeiten Sie nach der Einrichtung.") {
                OutlinedButton(onClick = onEndDemo) { Text("Demo beenden") }
            }
        } else {
            SectionTitle("Verbindung")
            val online = state.connection == Connection.Online
            InfoCard(
                (if (online) "Verbunden mit comdirect." else "Nicht verbunden.") +
                    (state.snapshot?.fetchedAtMillis?.let { " Daten vom ${formatStand(it)}." } ?: ""),
            ) {
                if (online) OutlinedButton(onClick = onDisconnect) { Text("Verbindung trennen") }
                OutlinedButton(onClick = onLock) { Text("App sperren") }
            }

            SectionTitle("Schutz vor Kontosperre")
            val g = state.guard
            InfoCard(
                "Die comdirect sperrt den Zugang nach ${TanGuard.BANK_LIMIT_OPEN} nicht bestätigten TAN-Anfragen oder 3 falschen Eingaben. " +
                    "Kontolupe hört lange vorher auf und fragt nie von selbst nach einer TAN.\n\n" +
                    "Nicht bestätigte Anfragen: ${g.openChallenges} (App stoppt bei ${TanGuard.BLOCK_OPEN})\n" +
                    "Falsche TANs: ${g.wrongTans} (App stoppt bei ${TanGuard.BLOCK_WRONG_TANS})\n" +
                    "Abgelehnte Anmeldungen: ${g.wrongLogins} (App stoppt bei ${TanGuard.BLOCK_LOGINS})",
            ) {
                if (g.openChallenges > 0 || g.wrongTans > 0) {
                    OutlinedButton(onClick = { confirmReset = true }) { Text("Zähler zurücksetzen") }
                }
            }

            SectionTitle("Zugangsdaten")
            InfoCard("Client-ID, Client-Secret, Zugangsnummer und PIN liegen verschlüsselt nur auf diesem Handy.") {
                OutlinedButton(onClick = onChangeCredentials) { Text("Zugangsdaten ändern") }
                OutlinedButton(onClick = { confirmWipe = true }) { Text("Alles von diesem Handy löschen") }
            }
        }

        SectionTitle("Über Kontolupe")
        InfoCard(
            "Version ${BuildConfig.VERSION_NAME}\n\n" +
                "Kostenlos und quelloffen (MIT-Lizenz). Kontolupe liest nur: kein Handel, keine Überweisungen. " +
                "Ihre Daten gehen ausschließlich an die comdirect, nie an Dritte oder den Entwickler. " +
                "Kontolupe ist kein Angebot der comdirect bank AG.",
        )
        Spacer(Modifier.height(16.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Zähler zurücksetzen?") },
            text = {
                Text(
                    "Nur zurücksetzen, wenn Sie sich gerade erfolgreich auf der comdirect-Website oder in der comdirect-App angemeldet haben. " +
                        "Erst dann setzt auch die Bank ihren Zähler zurück. Sonst droht die Sperre des Zugangs.",
                )
            },
            confirmButton = { TextButton(onClick = { confirmReset = false; onResetGuard() }) { Text("Ich habe mich angemeldet") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Abbrechen") } },
        )
    }
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Alles löschen?") },
            text = { Text("Zugangsdaten, zwischengespeicherte Kontodaten und Schlüssel werden von diesem Handy entfernt. Das lässt sich nicht rückgängig machen. Ihr Konto bei der comdirect bleibt unberührt.") },
            confirmButton = { TextButton(onClick = { confirmWipe = false; onWipe() }) { Text("Endgültig löschen") } },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun InfoCard(text: String, actions: @Composable () -> Unit = {}) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            actions()
        }
    }
}
