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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.Connection
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.UiState
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import io.github.t0m5d1n3r.kontolupe.ui.resolve
import io.github.t0m5d1n3r.kontolupe.ui.toUiText

/** Verbindungsstatus über der Übersicht: Stand der Daten, Verbinden, Aktualisieren, Warnungen. */
@Composable
fun StatusCard(state: UiState, onConnect: () -> Unit, onRefresh: () -> Unit) {
    if (state.demo) return
    val fmt = rememberFmt()
    val time = state.snapshot?.fetchedAtMillis?.let(fmt::timestamp)
    val stand = time?.let { stringResource(R.string.status_as_of, it) }

    state.guardWarning?.let { warning ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
            Text(warning.toUiText().resolve(), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
        }
    }

    AppCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(16.dp)) {
            when (state.connection) {
                Connection.Online -> {
                    Text(stringResource(R.string.status_online), style = MaterialTheme.typography.titleSmall)
                    stand?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onRefresh) { Text(stringResource(R.string.status_refresh)) }
                }
                Connection.Loading, is Connection.Connecting -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(if (state.connection == Connection.Loading) R.string.status_loading else R.string.status_connecting))
                }
                Connection.Offline -> {
                    Text(
                        stringResource(if (state.snapshot == null) R.string.status_no_data else R.string.status_offline),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        time?.let { stringResource(R.string.status_offline_with_data, it) }
                            ?: stringResource(R.string.status_offline_no_data),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onConnect, enabled = !state.guardBlocked) { Text(stringResource(R.string.status_connect)) }
                }
            }
        }
    }
}
