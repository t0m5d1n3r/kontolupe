package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt

/** Auswahl von Umsätzen, z. B. aus der Planung („Netflix“, „Lebensmittel · November 2026“). */
class TxFilter(val label: String, val matches: (Transaction) -> Boolean)

/** Alle Umsätze, nach Monaten gruppiert, neueste zuerst; mit [filter] nur die passenden. */
@Composable
fun TransactionsScreen(
    transactions: List<Transaction>,
    modifier: Modifier = Modifier,
    filter: TxFilter? = null,
    onClearFilter: () -> Unit = {},
) {
    val fmt = rememberFmt()
    val pendingHeader = stringResource(R.string.transactions_pending_header)
    val shown = remember(transactions, filter) { if (filter == null) transactions else transactions.filter(filter.matches) }
    val byMonth = remember(shown, fmt, pendingHeader) {
        shown.groupBy { if (it.pending) pendingHeader else fmt.monthYear(it.bookingDate) }
    }
    if (transactions.isEmpty()) {
        PlaceholderScreen(stringResource(R.string.transactions_empty), modifier)
        return
    }
    LazyColumn(modifier, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        if (filter != null) {
            item(key = "filter") {
                val clear = stringResource(R.string.transactions_filter_clear)
                InputChip(
                    selected = true,
                    onClick = onClearFilter,
                    label = { Text("${filter.label}  ✕", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.semantics { contentDescription = "${filter.label}. $clear" },
                )
                if (shown.isEmpty()) {
                    Text(
                        stringResource(R.string.transactions_filter_empty),
                        Modifier.padding(vertical = 16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        byMonth.forEach { (month, list) ->
            item(key = month) {
                Text(
                    month,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            // Keine eigenen Schlüssel: Bank-Referenzen sind nicht garantiert eindeutig (z. B. Vormerkungen).
            items(list) { tx ->
                TransactionRow(tx)
                HorizontalDivider()
            }
        }
    }
}
