package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.Connection
import io.github.t0m5d1n3r.kontolupe.UiState

/** Verbindungsstatus über der Übersicht: Stand der Daten, Verbinden, Aktualisieren, Warnungen. */
@Composable
fun StatusCard(state: UiState, onConnect: () -> Unit, onRefresh: () -> Unit) {
    if (state.demo) return
    val stand = state.snapshot?.fetchedAtMillis?.let { "Stand: ${formatStand(it)}" }

    state.guardWarning?.let { warning ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
            Text(warning, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
        }
    }

    AppCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(16.dp)) {
            when (state.connection) {
                Connection.Online -> {
                    Text("Mit comdirect verbunden", style = MaterialTheme.typography.titleSmall)
                    stand?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onRefresh) { Text("Aktualisieren") }
                }
                Connection.Loading, is Connection.Connecting -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(if (state.connection == Connection.Loading) "Daten werden geladen …" else "Anmeldung läuft …")
                }
                Connection.Offline -> {
                    Text(
                        if (state.snapshot == null) "Noch keine Daten geladen" else "Nicht verbunden",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        stand?.let { "$it. Für aktuelle Daten mit comdirect verbinden; die Freigabe erfolgt in der photoTAN-App." }
                            ?: "Zum Laden mit comdirect verbinden. Die Freigabe erfolgt in der photoTAN-App.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onConnect, enabled = !state.guardBlocked) { Text("Verbinden und aktualisieren") }
                }
            }
        }
    }
}
