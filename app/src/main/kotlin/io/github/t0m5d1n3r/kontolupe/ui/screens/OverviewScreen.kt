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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.testTag
import io.github.t0m5d1n3r.kontolupe.core.insights.Categorizer
import io.github.t0m5d1n3r.kontolupe.core.insights.PlanningSettings
import io.github.t0m5d1n3r.kontolupe.core.insights.RadarAlert
import io.github.t0m5d1n3r.kontolupe.core.insights.RadarLevel
import io.github.t0m5d1n3r.kontolupe.core.insights.radar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.Format
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.summarize
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import kotlinx.datetime.LocalDate

@Composable
fun OverviewScreen(
    snapshot: Snapshot,
    today: LocalDate,
    settings: PlanningSettings,
    onShowAllTransactions: () -> Unit,
    onShowTransactions: (TxFilter) -> Unit,
    onShowRadar: () -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
) {
    val summary = remember(snapshot, today) { snapshot.summarize(today) }
    val fmt = rememberFmt()
    // Hinweise aus dem Radar (Preiserhöhungen, Doppelabbuchungen …), im Hintergrund berechnet
    val alerts by produceState(emptyList<RadarAlert>(), snapshot, settings.rules, today) {
        value = withContext(Dispatchers.Default) {
            radar(snapshot.transactions, today, Categorizer(settings.effectiveRules, snapshot.accounts.map { it.iban }))
        }
    }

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
                Text(stringResource(R.string.overview_net_worth), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                MoneyText(summary.netWorth, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                LabeledAmount(stringResource(R.string.overview_accounts), summary.cash)
                LabeledAmount(stringResource(R.string.overview_depot), summary.depot)
            }
        }

        if (alerts.isNotEmpty()) {
            SectionTitle(stringResource(R.string.overview_hints))
            // Warnungen zuerst, höchstens drei; der Rest steht in der Planung unter „Radar“
            alerts.sortedBy { if (it.level == RadarLevel.WARN) 0 else 1 }.take(OVERVIEW_ALERTS).forEach { RadarCard(it, onShowTransactions) }
            if (alerts.size > OVERVIEW_ALERTS) {
                TextButton(onClick = onShowRadar, Modifier.testTag("overview-all-hints")) {
                    Text(stringResource(R.string.overview_hints_all, alerts.size.toString()))
                }
            }
        }

        SectionTitle(fmt.monthYear(today))
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                LabeledAmount(stringResource(R.string.overview_income), summary.monthIncome, colored = true)
                LabeledAmount(stringResource(R.string.overview_expenses), summary.monthExpenses, colored = true)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                LabeledAmount(stringResource(R.string.overview_balance), summary.monthBalance, colored = true, signed = true)
            }
        }

        SectionTitle(stringResource(R.string.overview_accounts))
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                snapshot.accounts.forEachIndexed { i, acc ->
                    if (i > 0) HorizontalDivider()
                    AdaptiveAmountRow(
                        Modifier.padding(vertical = 12.dp).semantics(mergeDescendants = true) {},
                        text = {
                            Text(acc.label, style = MaterialTheme.typography.bodyLarge)
                            Text(Format.iban(acc.iban), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        amount = { MoneyText(acc.balance) },
                    )
                }
            }
        }

        if (snapshot.positions.isNotEmpty()) {
            SectionTitle(stringResource(R.string.overview_depot))
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    LabeledAmount(stringResource(R.string.depot_value), summary.depot)
                    LabeledAmount(stringResource(R.string.depot_today), summary.depotChangeToday, colored = true, signed = true)
                    LabeledAmount(stringResource(R.string.depot_profit_loss), summary.depotProfitLoss, colored = true, signed = true)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.overview_recent))
            TextButton(onClick = onShowAllTransactions) { Text(stringResource(R.string.overview_show_all)) }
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

private const val OVERVIEW_ALERTS = 3

@Composable
fun LabeledAmount(label: String, amount: Money, colored: Boolean = false, signed: Boolean = false) {
    AdaptiveAmountRow(
        Modifier.padding(vertical = 4.dp).semantics(mergeDescendants = true) {},
        text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        amount = { MoneyText(amount, colored = colored, signed = signed, style = MaterialTheme.typography.bodyMedium) },
    )
}
