@file:OptIn(ExperimentalLayoutApi::class)

package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.insights.Categorizer
import io.github.t0m5d1n3r.kontolupe.core.insights.Direction
import io.github.t0m5d1n3r.kontolupe.core.insights.Period
import io.github.t0m5d1n3r.kontolupe.core.insights.PlanningSettings
import io.github.t0m5d1n3r.kontolupe.core.insights.TxIndex
import io.github.t0m5d1n3r.kontolupe.core.insights.TxQuery
import io.github.t0m5d1n3r.kontolupe.core.insights.addRuleWord
import io.github.t0m5d1n3r.kontolupe.core.insights.suggestKeyword
import io.github.t0m5d1n3r.kontolupe.core.insights.totals
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.data.ExportFormat
import io.github.t0m5d1n3r.kontolupe.data.SharedFiles
import io.github.t0m5d1n3r.kontolupe.ui.Fmt
import io.github.t0m5d1n3r.kontolupe.ui.categoryLabel
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import java.io.File

/** Auswahl von Umsätzen, z. B. aus der Planung („Netflix“, „Lebensmittel · November 2026“). */
class TxFilter(val label: String, val matches: (Transaction) -> Boolean)

/** Erstellt eine Exportdatei der angezeigten Umsätze (null bei Fehlern; die Meldung zeigt das ViewModel). */
typealias TxExport = suspend (entries: List<TxIndex.Entry>, format: ExportFormat, description: String) -> File?

/** Zeile der Umsatzliste: Monatsüberschrift oder Buchung. Schlüssel eindeutig je Datenstand. */
private sealed interface TxListRow {
    val key: Any
}

private class MonthHeader(val label: String) : TxListRow {
    override val key: Any get() = "m-$label"
}

private class TxItem(val entry: TxIndex.Entry) : TxListRow {
    override val key: Any get() = entry.position
}

/**
 * Alle Umsätze, nach Monaten gruppiert, neueste zuerst. Suche und Filter (Zeitraum, Konto, Kategorie, Richtung),
 * Details zu jeder Buchung, Kategorie ändern (als Regel) und Export der Auswahl als CSV oder PDF.
 * Kategorien und Filter werden im Hintergrund berechnet, damit auch lange Listen flüssig bleiben.
 */
@Composable
fun TransactionsScreen(
    snapshot: Snapshot,
    settings: PlanningSettings,
    today: LocalDate,
    onChange: PlanningChange,
    onExport: TxExport,
    modifier: Modifier = Modifier,
    filter: TxFilter? = null,
    onClearFilter: () -> Unit = {},
) {
    if (snapshot.transactions.isEmpty()) {
        PlaceholderScreen(stringResource(R.string.transactions_empty), modifier)
        return
    }
    var text by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableStateOf(Period.ALL) }
    var accountId by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var direction by rememberSaveable { mutableStateOf<Direction?>(null) }
    var selected by remember { mutableStateOf<TxIndex.Entry?>(null) }
    var assigning by remember { mutableStateOf<TxIndex.Entry?>(null) }
    var exportOpen by remember { mutableStateOf(false) }

    val res = LocalResources.current
    val fmt = rememberFmt()
    val index by produceState<TxIndex?>(null, snapshot, settings.rules) {
        value = withContext(Dispatchers.Default) {
            TxIndex(snapshot.transactions, Categorizer(settings.effectiveRules, snapshot.accounts.map { it.iban }))
        }
    }
    val labels = remember(index, res) { index?.categories?.associate { (c, _) -> c to res.categoryLabel(c) }.orEmpty() }
    val query = TxQuery(text, period, accountId, category, direction)
    val pendingHeader = stringResource(R.string.transactions_pending_header)
    // Gefilterte Buchungen und Listenzeilen (mit Monatsüberschriften), im Hintergrund berechnet
    val result by produceState<Pair<List<TxIndex.Entry>, List<TxListRow>>?>(null, index, query, filter, labels, fmt.locale) {
        val idx = index ?: return@produceState
        value = withContext(Dispatchers.Default) {
            val f = Fmt(fmt.locale)
            val shown = idx.filter(query, today, labels).let { l -> if (filter == null) l else l.filter { filter.matches(it.tx) } }
            val rows = ArrayList<TxListRow>(shown.size + 16)
            var month: String? = null
            for (e in shown) {
                val m = if (e.tx.pending) pendingHeader else f.monthYear(e.tx.bookingDate)
                if (m != month) {
                    rows += MonthHeader(m)
                    month = m
                }
                rows += TxItem(e)
            }
            shown to rows
        }
    }
    val shown = result?.first.orEmpty()

    LazyColumn(modifier.testTag("tx-list"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        item(key = "filters", contentType = "filters") {
            Column {
                SearchField(text) { text = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        stringResource(R.string.tx_period), period, Period.ALL,
                        Period.entries.map { it to stringResource(it.label()) }, "tx-period",
                    ) { period = it }
                    if (snapshot.accounts.size > 1) {
                        ChoiceChip(
                            stringResource(R.string.tx_account), accountId, null,
                            listOf<Pair<String?, String>>(null to stringResource(R.string.tx_all_accounts)) + snapshot.accounts.map { it.id to it.label },
                            "tx-account",
                        ) { accountId = it }
                    }
                    val categories = index?.categories.orEmpty().map { (c, n) -> c to "${labels[c] ?: c} ($n)" }.sortedBy { it.second.lowercase() }
                    ChoiceChip(
                        stringResource(R.string.tx_category), category, null,
                        listOf<Pair<String?, String>>(null to stringResource(R.string.tx_all_categories)) + categories +
                            listOfNotNull(category?.takeIf { c -> categories.none { it.first == c } }?.let { it to (labels[it] ?: it) }),
                        "tx-category",
                    ) { category = it }
                    ChoiceChip(
                        stringResource(R.string.tx_direction), direction, null,
                        listOf(
                            null to stringResource(R.string.tx_all_directions),
                            Direction.IN to stringResource(R.string.tx_only_in),
                            Direction.OUT to stringResource(R.string.tx_only_out),
                        ),
                        "tx-direction",
                    ) { direction = it }
                }
                if (filter != null) {
                    val clear = stringResource(R.string.transactions_filter_clear)
                    InputChip(
                        selected = true,
                        onClick = onClearFilter,
                        label = { Text("${filter.label}  ✕", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.semantics { contentDescription = "${filter.label}. $clear" },
                    )
                }
                val r = result
                if (r != null) {
                    val s = totals(shown.map { it.tx })
                    Hint(stringResource(R.string.tx_summary, s.count.toString(), fmt.money(s.income), fmt.money(s.expenses)))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!query.isEmpty) {
                        TextButton(onClick = {
                            text = ""; period = Period.ALL; accountId = null; category = null; direction = null
                        }) { Text(stringResource(R.string.tx_clear_filters)) }
                    }
                    TextButton(onClick = { exportOpen = true }, enabled = r != null && shown.isNotEmpty(), modifier = Modifier.testTag("tx-export")) {
                        Text(stringResource(R.string.tx_export))
                    }
                }
                if (r != null && shown.isEmpty()) {
                    Text(
                        stringResource(R.string.transactions_filter_empty),
                        Modifier.padding(vertical = 16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        val rows = result?.second
        if (rows == null) {
            // Bis Kategorien und Filter berechnet sind (Hintergrund), steht hier ein Ladehinweis
            item(key = "loading") { Hint(stringResource(R.string.planning_loading), Modifier.testTag("tx-loading")) }
        } else {
            items(rows, key = { it.key }, contentType = { if (it is MonthHeader) 0 else 1 }) { row ->
                when (row) {
                    is MonthHeader -> Text(
                        row.label,
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    is TxItem -> Column {
                        TransactionRow(
                            row.entry.tx,
                            Modifier.clickable { selected = row.entry }.testTag("tx-row"),
                            category = labels[row.entry.category] ?: row.entry.category,
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    selected?.let { e ->
        TransactionDetailDialog(
            e,
            account = snapshot.accounts.firstOrNull { it.id == e.tx.accountId },
            onDismiss = { selected = null },
            onChangeCategory = { selected = null; assigning = e },
            onShowSimilar = { selected = null; text = suggestKeyword(e.tx) },
        )
    }
    assigning?.let { e ->
        AssignCategoryDialog(
            e,
            all = snapshot.transactions,
            known = (settings.rules.map { it.cat } + io.github.t0m5d1n3r.kontolupe.core.insights.Categories.BUILT_IN).distinct(),
            onDismiss = { assigning = null },
            onSave = { cat, dir, word ->
                onChange { s -> s.copy(rules = addRuleWord(s.rules, cat, dir, word)) }
                assigning = null
            },
        )
    }
    if (exportOpen) {
        val parts = listOfNotNull(
            stringResource(period.label()),
            accountId?.let { id -> snapshot.accounts.firstOrNull { it.id == id }?.label },
            category?.let { labels[it] ?: it },
            direction?.let { stringResource(if (it == Direction.IN) R.string.tx_only_in else R.string.tx_only_out) },
            text.trim().takeIf { it.isNotEmpty() }?.let { "„$it“" },
            filter?.label,
        )
        ExportDialog(
            count = shown.size,
            onDismiss = { exportOpen = false },
            export = { format -> onExport(shown, format, parts.joinToString(" · ")) },
        )
    }
}

/** Beschriftung eines Zeitraums. */
internal fun Period.label(): Int = when (this) {
    Period.ALL -> R.string.period_all
    Period.DAYS_30 -> R.string.period_30d
    Period.DAYS_90 -> R.string.period_90d
    Period.MONTHS_12 -> R.string.period_12m
    Period.THIS_MONTH -> R.string.period_this_month
    Period.LAST_MONTH -> R.string.period_last_month
    Period.THIS_YEAR -> R.string.period_this_year
    Period.LAST_YEAR -> R.string.period_last_year
}

@Composable
private fun SearchField(text: String, onText: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = text,
        onValueChange = onText,
        singleLine = true,
        label = { Text(stringResource(R.string.tx_search)) },
        trailingIcon = if (text.isEmpty()) null else {
            {
                IconButton(onClick = { onText("") }) {
                    Icon(painterResource(R.drawable.ic_clear), contentDescription = stringResource(R.string.tx_search_clear))
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = Modifier.fillMaxWidth().testTag("tx-search"),
    )
}

/**
 * Filter-Chip mit Auswahlliste. Zeigt den Namen des Filters, solange nichts gewählt ist, sonst die Auswahl;
 * Bildschirmleser hören beides („Zeitraum, Letzte 30 Tage“).
 */
@Composable
private fun <T> ChoiceChip(title: String, current: T, default: T, options: List<Pair<T, String>>, tag: String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val active = current != default
    val currentLabel = options.firstOrNull { it.first == current }?.second ?: title
    Box {
        FilterChip(
            selected = active,
            onClick = { open = true },
            label = { Text(if (active) currentLabel else title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_arrow_drop_down), contentDescription = null, Modifier.size(18.dp)) },
            modifier = Modifier.testTag(tag).semantics { stateDescription = currentLabel; contentDescription = title },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = { onSelect(value); open = false },
                    trailingIcon = if (value == current) ({ Text("✓") }) else null,
                )
            }
        }
    }
}

/** Auswahl CSV oder PDF; erstellt die Datei und öffnet das Teilen-Menü. */
@Composable
private fun ExportDialog(count: Int, onDismiss: () -> Unit, export: suspend (ExportFormat) -> File?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareTitle = stringResource(R.string.action_share)
    var running by remember { mutableStateOf(false) }
    fun run(format: ExportFormat) {
        if (running) return
        running = true
        scope.launch {
            val file = export(format)
            running = false
            onDismiss()
            file?.let { SharedFiles.share(context, it, format.mime, shareTitle) }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tx_export_title)) },
        text = { Text(stringResource(R.string.tx_export_text, count.toString())) },
        confirmButton = {
            FlowRow {
                TextButton(onClick = { run(ExportFormat.CSV) }, enabled = !running) { Text(stringResource(R.string.tax_csv)) }
                TextButton(onClick = { run(ExportFormat.PDF) }, enabled = !running) { Text(stringResource(R.string.export_pdf)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
