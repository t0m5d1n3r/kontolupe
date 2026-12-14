package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.Format
import io.github.t0m5d1n3r.kontolupe.core.insights.Categories
import io.github.t0m5d1n3r.kontolupe.core.insights.Categorizer
import io.github.t0m5d1n3r.kontolupe.core.insights.CategoryRule
import io.github.t0m5d1n3r.kontolupe.core.insights.CategorySource
import io.github.t0m5d1n3r.kontolupe.core.insights.RuleDirection
import io.github.t0m5d1n3r.kontolupe.core.insights.TxIndex
import io.github.t0m5d1n3r.kontolupe.core.insights.cleanRuleWord
import io.github.t0m5d1n3r.kontolupe.core.insights.ruleDirection
import io.github.t0m5d1n3r.kontolupe.core.insights.suggestKeyword
import io.github.t0m5d1n3r.kontolupe.core.model.Account
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.core.storage.PlanningCodec
import io.github.t0m5d1n3r.kontolupe.ui.categoryLabel
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Alle Angaben zu einer Buchung, mit „Kategorie ändern“ und „Ähnliche Umsätze anzeigen“. */
@Composable
internal fun TransactionDetailDialog(
    entry: TxIndex.Entry,
    account: Account?,
    onDismiss: () -> Unit,
    onChangeCategory: () -> Unit,
    onShowSimilar: () -> Unit,
) {
    val tx = entry.tx
    val fmt = rememberFmt()
    val fallback = stringResource(R.string.transaction_fallback)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tx.counterparty.ifBlank { fallback }, maxLines = 3, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("tx-detail")) {
                MoneyText(tx.amount, signed = true, colored = true, style = MaterialTheme.typography.headlineSmall)
                Detail(
                    stringResource(R.string.tx_booking_date),
                    if (tx.pending) stringResource(R.string.transaction_pending) else fmt.date(tx.bookingDate),
                )
                Detail(stringResource(R.string.tx_account), account?.label ?: tx.accountId)
                Detail(stringResource(R.string.tx_purpose), tx.purpose)
                Detail(stringResource(R.string.tx_counterparty_iban), tx.counterpartyIban.takeIf { it.isNotBlank() }?.let(Format::iban).orEmpty())
                Detail(stringResource(R.string.tx_type), tx.typeText)
                Detail(stringResource(R.string.tx_mandate), tx.mandateId)
                Detail(stringResource(R.string.tx_creditor_id), tx.creditorId)
                val cat = categoryLabel(entry.category)
                Detail(
                    stringResource(R.string.tx_category),
                    when (entry.source) {
                        CategorySource.AUTO -> cat + " (" + stringResource(R.string.tx_estimated) + ")"
                        CategorySource.OTHER -> cat + " (" + stringResource(R.string.tx_unassigned) + ")"
                        else -> cat
                    },
                )
                TextButton(onClick = onShowSimilar, Modifier.padding(top = 4.dp)) { Text(stringResource(R.string.tx_show_similar)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
        dismissButton = {
            TextButton(onClick = onChangeCategory, Modifier.testTag("tx-change-category")) { Text(stringResource(R.string.tx_change_category)) }
        },
    )
}

/** Beschriftete Angabe; leere Werte entfallen. Für Bildschirmleser als Einheit („Konto: Girokonto“). */
@Composable
private fun Detail(label: String, value: String) {
    if (value.isBlank()) return
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Kategorie über einen Suchbegriff ändern (wie „Zuordnen“ in der Finance Console): Die App ergänzt eine eigene Regel,
 * die auch für künftige Umsätze mit diesem Begriff gilt. Zeigt vorab, wie viele geladene Umsätze der Begriff trifft.
 */
@Composable
internal fun AssignCategoryDialog(
    entry: TxIndex.Entry,
    all: List<Transaction>,
    known: List<String>,
    onDismiss: () -> Unit,
    onSave: (cat: String, dir: RuleDirection, word: String) -> Unit,
) {
    val tx = entry.tx
    val dir = ruleDirection(tx)
    var word by remember { mutableStateOf(suggestKeyword(tx)) }
    var cat by remember { mutableStateOf(entry.category.takeIf { !Categories.isOther(it) }.orEmpty()) }
    val clean = cleanRuleWord(word)
    val catClean = cat.trim().take(PlanningCodec.MAX_CATEGORY_LENGTH)
    // Wie viele geladene Umsätze trifft der Begriff? Im Hintergrund, die Liste kann lang sein.
    val preview by produceState<Pair<Int, Boolean>?>(null, clean, dir) {
        value = if (clean.isEmpty()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                val rule = CategoryRule("-", dir, clean)
                all.count { Categorizer.ruleMatches(rule, it) } to Categorizer.ruleMatches(rule, tx)
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tx_change_category)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Hint(stringResource(R.string.tx_assign_text))
                CategoryField(known, cat, { cat = it }, editable = true, modifier = Modifier.testTag("tx-assign-category"))
                OutlinedTextField(
                    value = word,
                    onValueChange = { word = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.tx_keyword)) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("tx-keyword"),
                )
                Hint(stringResource(R.string.rule_applies) + ": " + stringResource(dir.label()))
                preview?.let { (count, self) ->
                    Hint(stringResource(R.string.tx_assign_matches, count.toString()))
                    if (!self) {
                        Text(
                            stringResource(R.string.tx_assign_no_self),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(catClean, dir, clean) }, enabled = clean.isNotEmpty() && catClean.isNotEmpty(), modifier = Modifier.testTag("tx-assign-save")) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
