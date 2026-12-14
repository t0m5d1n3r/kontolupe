@file:OptIn(ExperimentalLayoutApi::class)

package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import io.github.t0m5d1n3r.kontolupe.data.ExportFormat
import io.github.t0m5d1n3r.kontolupe.data.SharedFiles
import kotlinx.coroutines.launch
import java.io.File
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.BuildConfig
import io.github.t0m5d1n3r.kontolupe.Connection
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.UiState
import io.github.t0m5d1n3r.kontolupe.core.bank.TanGuard
import io.github.t0m5d1n3r.kontolupe.ui.LanguageButton
import io.github.t0m5d1n3r.kontolupe.ui.currentLanguageName
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt

@Composable
fun MoreScreen(
    state: UiState,
    onDisconnect: () -> Unit,
    onLock: () -> Unit,
    onResetGuard: () -> Unit,
    onChangeCredentials: () -> Unit,
    onWipe: () -> Unit,
    onEndDemo: () -> Unit,
    onOpenTax: () -> Unit,
    onOpenPostbox: () -> Unit,
    onExportTransactions: suspend (ExportFormat) -> File?,
    onExportPositions: suspend () -> File?,
    modifier: Modifier = Modifier,
) {
    var confirmReset by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }
    val fmt = rememberFmt()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareTitle = stringResource(R.string.action_share)
    fun share(mime: String, make: suspend () -> File?) {
        scope.launch { make()?.let { SharedFiles.share(context, it, mime, shareTitle) } }
    }

    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        SectionTitle(stringResource(R.string.more_tax))
        InfoCard(stringResource(R.string.more_tax_text)) {
            OutlinedButton(onClick = onOpenTax, Modifier.testTag("open-tax")) { Text(stringResource(R.string.action_open)) }
        }
        SectionTitle(stringResource(R.string.more_postbox))
        InfoCard(stringResource(R.string.more_postbox_text)) {
            OutlinedButton(onClick = onOpenPostbox, Modifier.testTag("open-postbox")) { Text(stringResource(R.string.action_open)) }
        }

        SectionTitle(stringResource(R.string.more_export))
        val snapshot = state.snapshot
        val canExport = snapshot != null && !state.busy
        InfoCard(stringResource(R.string.more_export_text)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { share(ExportFormat.CSV.mime) { onExportTransactions(ExportFormat.CSV) } },
                    enabled = canExport && snapshot.transactions.isNotEmpty(),
                    modifier = Modifier.testTag("export-tx-csv"),
                ) { Text(stringResource(R.string.export_tx_csv)) }
                OutlinedButton(
                    onClick = { share(ExportFormat.PDF.mime) { onExportTransactions(ExportFormat.PDF) } },
                    enabled = canExport && snapshot.transactions.isNotEmpty(),
                ) { Text(stringResource(R.string.export_tx_pdf)) }
                OutlinedButton(
                    onClick = { share(ExportFormat.CSV.mime, onExportPositions) },
                    enabled = canExport && snapshot.positions.isNotEmpty(),
                ) { Text(stringResource(R.string.export_positions_csv)) }
            }
        }

        if (state.demo) {
            SectionTitle(stringResource(R.string.chip_demo))
            InfoCard(stringResource(R.string.more_demo_text)) {
                OutlinedButton(onClick = onEndDemo) { Text(stringResource(R.string.more_end_demo)) }
            }
        } else {
            SectionTitle(stringResource(R.string.more_connection))
            val online = state.connection == Connection.Online
            val status = stringResource(if (online) R.string.more_connected else R.string.more_not_connected)
            val dataFrom = state.snapshot?.fetchedAtMillis?.let { stringResource(R.string.more_data_from, fmt.timestamp(it)) }
            InfoCard(listOfNotNull(status, dataFrom).joinToString(" ")) {
                if (online) OutlinedButton(onClick = onDisconnect) { Text(stringResource(R.string.more_disconnect)) }
                OutlinedButton(onClick = onLock) { Text(stringResource(R.string.more_lock)) }
            }

            SectionTitle(stringResource(R.string.more_guard_title))
            val g = state.guard
            InfoCard(
                stringResource(R.string.more_guard_text, TanGuard.BANK_LIMIT_OPEN, 3) + "\n\n" +
                    stringResource(R.string.more_guard_open, g.openChallenges, TanGuard.BLOCK_OPEN) + "\n" +
                    stringResource(R.string.more_guard_wrong_tans, g.wrongTans, TanGuard.BLOCK_WRONG_TANS) + "\n" +
                    stringResource(R.string.more_guard_wrong_logins, g.wrongLogins, TanGuard.BLOCK_LOGINS),
            ) {
                if (g.openChallenges > 0 || g.wrongTans > 0) {
                    OutlinedButton(onClick = { confirmReset = true }) { Text(stringResource(R.string.more_guard_reset)) }
                }
            }

            SectionTitle(stringResource(R.string.more_credentials))
            InfoCard(stringResource(R.string.more_credentials_text)) {
                OutlinedButton(onClick = onChangeCredentials) { Text(stringResource(R.string.more_change_credentials)) }
                OutlinedButton(onClick = { confirmWipe = true }) { Text(stringResource(R.string.more_wipe)) }
            }
        }

        SectionTitle(stringResource(R.string.more_language))
        InfoCard(currentLanguageName()) {
            LanguageButton { onClick -> OutlinedButton(onClick = onClick) { Text(stringResource(R.string.more_language_change)) } }
        }

        SectionTitle(stringResource(R.string.more_about))
        InfoCard(stringResource(R.string.more_version, BuildConfig.VERSION_NAME) + "\n\n" + stringResource(R.string.more_about_text))
        Spacer(Modifier.height(16.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.reset_title)) },
            text = { Text(stringResource(R.string.reset_text)) },
            confirmButton = { TextButton(onClick = { confirmReset = false; onResetGuard() }) { Text(stringResource(R.string.reset_confirm)) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text(stringResource(R.string.wipe_title)) },
            text = { Text(stringResource(R.string.wipe_text)) },
            confirmButton = { TextButton(onClick = { confirmWipe = false; onWipe() }) { Text(stringResource(R.string.wipe_confirm)) } },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text(stringResource(R.string.action_cancel)) } },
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
