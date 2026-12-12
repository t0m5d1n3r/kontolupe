package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.core.Format
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction

/** Alle Umsätze, nach Monaten gruppiert, neueste zuerst. */
@Composable
fun TransactionsScreen(transactions: List<Transaction>, modifier: Modifier = Modifier) {
    val byMonth = remember(transactions) {
        transactions.groupBy { if (it.pending) "Vorgemerkt" else Format.monthYear(it.bookingDate) }
    }
    if (transactions.isEmpty()) {
        PlaceholderScreen("Noch keine Umsätze geladen.", modifier)
        return
    }
    LazyColumn(modifier, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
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
