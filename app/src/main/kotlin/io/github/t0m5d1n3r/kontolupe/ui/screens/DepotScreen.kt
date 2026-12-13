package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.model.InstrumentType
import io.github.t0m5d1n3r.kontolupe.core.model.Position
import io.github.t0m5d1n3r.kontolupe.core.model.sum
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt

/** Depotbestand: Summe oben, darunter jede Position. Auswertungen folgen in Etappe 3. */
@Composable
fun DepotScreen(positions: List<Position>, modifier: Modifier = Modifier) {
    if (positions.isEmpty()) {
        PlaceholderScreen(stringResource(R.string.depot_empty), modifier)
        return
    }
    val sorted = remember(positions) { positions.sortedByDescending { it.currentValue.cents } }
    LazyColumn(modifier, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(stringResource(R.string.depot_value), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    MoneyText(positions.map { it.currentValue }.sum(), style = MaterialTheme.typography.headlineMedium)
                    LabeledAmount(stringResource(R.string.depot_today), positions.map { it.changeToday }.sum(), colored = true, signed = true)
                    LabeledAmount(stringResource(R.string.depot_profit_loss), positions.map { it.profitLoss }.sum(), colored = true, signed = true)
                }
            }
            SectionTitle(stringResource(R.string.depot_positions))
        }
        items(sorted) { p ->
            PositionRow(p)
            HorizontalDivider()
        }
    }
}

@Composable
private fun PositionRow(p: Position) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(p.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.depot_position_detail, stringResource(typeLabel(p.type)), rememberFmt().quantity(p.quantityMilli), p.wkn),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            MoneyText(p.currentValue)
            MoneyText(p.profitLoss, signed = true, colored = true, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun typeLabel(t: InstrumentType) = when (t) {
    InstrumentType.ETF -> R.string.instrument_etf
    InstrumentType.SHARE -> R.string.instrument_share
    InstrumentType.FUND -> R.string.instrument_fund
    InstrumentType.BOND -> R.string.instrument_bond
    InstrumentType.OTHER -> R.string.instrument_other
}
