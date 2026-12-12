package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.core.Format
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.summarize
import kotlinx.datetime.LocalDate

@Composable
fun OverviewScreen(
    snapshot: Snapshot,
    today: LocalDate,
    onShowAllTransactions: () -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
) {
    val summary = remember(snapshot, today) { snapshot.summarize(today) }

    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        header()
        if (snapshot.accounts.isEmpty()) return@Column

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("Gesamtvermögen", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                MoneyText(summary.netWorth, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                LabeledAmount("Konten", summary.cash)
                LabeledAmount("Depot", summary.depot)
            }
        }

        SectionTitle(Format.monthYear(today))
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                LabeledAmount("Einnahmen", summary.monthIncome, colored = true)
                LabeledAmount("Ausgaben", summary.monthExpenses, colored = true)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                LabeledAmount("Saldo", summary.monthBalance, colored = true, signed = true)
            }
        }

        SectionTitle("Konten")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                snapshot.accounts.forEachIndexed { i, acc ->
                    if (i > 0) HorizontalDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(acc.label, style = MaterialTheme.typography.bodyLarge)
                            Text(Format.iban(acc.iban), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        MoneyText(acc.balance)
                    }
                }
            }
        }

        if (snapshot.positions.isNotEmpty()) {
            SectionTitle("Depot")
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    LabeledAmount("Depotwert", summary.depot)
                    LabeledAmount("Heute", summary.depotChangeToday, colored = true, signed = true)
                    LabeledAmount("Gewinn/Verlust gesamt", summary.depotProfitLoss, colored = true, signed = true)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Letzte Umsätze")
            TextButton(onClick = onShowAllTransactions) { Text("Alle anzeigen") }
        }
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                snapshot.transactions.take(5).forEachIndexed { i, tx ->
                    if (i > 0) HorizontalDivider()
                    TransactionRow(tx)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun LabeledAmount(label: String, amount: Money, colored: Boolean = false, signed: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        MoneyText(amount, colored = colored, signed = signed, style = MaterialTheme.typography.bodyMedium)
    }
}
