package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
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
    // Beträge nie umbrechen oder abschneiden: passt der Betrag auch allein nicht in die Zeile
    // (sehr große Schrift, schmales Display), wird er so weit wie nötig verkleinert.
    Text(
        rememberFmt().money(amount, signed),
        modifier = modifier,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 1.sp),
    )
}

/** Ab diesem Schriftgrößen-Faktor stehen Beschreibung und Betrag untereinander. */
internal const val LARGE_FONT_SCALE = 1.5f

/** Große Schrift in den Android-Einstellungen (ab 150 %). */
@Composable
fun largeFont(): Boolean = LocalDensity.current.fontScale >= LARGE_FONT_SCALE

/**
 * Beschreibung links, Betrag rechts. Bei großer Schrift ([largeFont]) untereinander, Betrag rechtsbündig,
 * damit weder Text noch Betrag abgeschnitten werden.
 */
@Composable
fun AdaptiveAmountRow(modifier: Modifier = Modifier, text: @Composable ColumnScope.() -> Unit, amount: @Composable () -> Unit) {
    if (largeFont()) {
        Column(modifier.fillMaxWidth()) {
            text()
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { amount() }
        }
    } else {
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp), content = text)
            amount()
        }
    }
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
        // Überschrift für Bildschirmleser (TalkBack springt von Überschrift zu Überschrift)
        modifier = modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
}

/**
 * Eine Buchung: Gegenpartei, darunter Datum und Verwendungszweck (oder mit [category] die Kategorie).
 * Für Bildschirmleser eine Einheit.
 */
@Composable
fun TransactionRow(tx: Transaction, modifier: Modifier = Modifier, category: String? = null) {
    val lines = if (largeFont()) 2 else 1
    AdaptiveAmountRow(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 10.dp),
        text = {
            val fallback = stringResource(R.string.transaction_fallback)
            val title = tx.counterparty.ifBlank { tx.purpose.ifBlank { fallback } }
            val detail = when {
                category != null -> " · $category"
                tx.counterparty.isBlank() -> ""
                else -> " · ${tx.purpose}"
            }
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = lines, overflow = TextOverflow.Ellipsis)
            Text(
                (if (tx.pending) stringResource(R.string.transaction_pending) else rememberFmt().date(tx.bookingDate)) + detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = lines,
                overflow = TextOverflow.Ellipsis,
            )
        },
        amount = { MoneyText(tx.amount, signed = true, colored = true) },
    )
}

@Composable
fun PlaceholderScreen(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
