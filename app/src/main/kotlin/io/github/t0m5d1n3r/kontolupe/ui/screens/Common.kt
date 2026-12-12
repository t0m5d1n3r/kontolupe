package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.core.Format
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.ui.theme.negativeColor
import io.github.t0m5d1n3r.kontolupe.ui.theme.positiveColor

@Composable
fun MoneyText(
    amount: Money,
    modifier: Modifier = Modifier,
    signed: Boolean = false,
    colored: Boolean = false,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val color = when {
        !colored || amount.cents == 0L -> Color.Unspecified
        amount.isNegative -> negativeColor()
        else -> positiveColor()
    }
    Text(Format.money(amount, signed), modifier = modifier, style = style, color = color, maxLines = 1)
}

/**
 * Karte mit voller Textfarbe. Neuere Material-3-Versionen setzen Kartentext gedämpft (onSurfaceVariant);
 * Kontostände sollen aber kräftig lesbar sein.
 */
@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.material3.Card(
        modifier,
        colors = androidx.compose.material3.CardDefaults.cardColors(contentColor = MaterialTheme.colorScheme.onSurface),
        content = content,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun TransactionRow(tx: Transaction, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            val title = tx.counterparty.ifBlank { tx.purpose.ifBlank { "Umsatz" } }
            val detail = if (tx.counterparty.isBlank()) "" else " · ${tx.purpose}"
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (if (tx.pending) "vorgemerkt" else Format.date(tx.bookingDate)) + detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MoneyText(tx.amount, signed = true, colored = true)
    }
}

/** Zeitpunkt des Datenabrufs, z. B. "12.12.2026, 14:03 Uhr". */
fun formatStand(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm 'Uhr'", java.util.Locale.GERMANY))

@Composable
fun PlaceholderScreen(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
