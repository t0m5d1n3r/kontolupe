package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.AppViewModel
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.UiState
import io.github.t0m5d1n3r.kontolupe.core.insights.CheckState
import io.github.t0m5d1n3r.kontolupe.core.insights.ChecklistEntry
import io.github.t0m5d1n3r.kontolupe.core.insights.TaxGroupResult
import io.github.t0m5d1n3r.kontolupe.core.insights.TaxProfile
import io.github.t0m5d1n3r.kontolupe.core.insights.TaxReport
import io.github.t0m5d1n3r.kontolupe.data.SharedFiles
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import io.github.t0m5d1n3r.kontolupe.ui.theme.positiveColor
import io.github.t0m5d1n3r.kontolupe.ui.theme.warningColor
import io.github.t0m5d1n3r.kontolupe.ui.webText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

/**
 * Steuer-Übersicht wie in der Finance Console: Zahlungen nach steuerlichen Bereichen mit Anlage und Summe,
 * Beleg-Checkliste mit Profil, Kapitalerträge/Freistellungsauftrag sowie Export als CSV und Steuer-Paket (ZIP).
 */
@Composable
fun TaxScreen(state: UiState, vm: AppViewModel, today: LocalDate, modifier: Modifier = Modifier) {
    val snapshot = state.snapshot
    if (snapshot == null || snapshot.transactions.isEmpty()) {
        PlaceholderScreen(stringResource(R.string.planning_no_data), modifier)
        return
    }
    val years = remember(snapshot, today) { TaxReport.years(snapshot, today) }
    var year by rememberSaveable { mutableIntStateOf(TaxReport.defaultYear(today).takeIf { it in years } ?: years.first()) }
    val report by produceState<TaxReport?>(null, snapshot, state.planning, year) {
        value = withContext(Dispatchers.Default) { TaxReport(snapshot, state.planning, year) }
    }
    val onChange: PlanningChange = vm::updatePlanning

    LazyColumn(modifier.testTag("tax-list"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        item(key = "year") {
            Text(stringResource(R.string.tax_year), style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                years.forEach { y -> FilterChip(selected = y == year, onClick = { year = y }, label = { Text(y.toString()) }) }
            }
        }
        val r = report
        if (r == null || r.year != year) {
            item(key = "loading") { Hint(stringResource(R.string.planning_loading)) }
            return@LazyColumn
        }
        item(key = "intro") {
            SectionTitle(stringResource(R.string.tax_title, year.toString()))
            Hint(stringResource(R.string.tax_accounts_hint, snapshot.accounts.size.toString()))
            if (r.incomplete) {
                val fmt = rememberFmt()
                Text(
                    stringResource(R.string.tax_incomplete, year.toString(), r.loadedFrom?.let(fmt::date) ?: "–"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = warningColor(),
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
        item(key = "export") { ExportCard(r, state, vm) }
        item(key = "capital") { CapitalCard(r, onChange) }
        item(key = "checklist") { ChecklistCard(r, onChange) }
        val groups = r.groups.filter { it.items.isNotEmpty() }
        if (groups.isEmpty()) item(key = "no-groups") { Hint(stringResource(R.string.tax_groups_empty)) }
        items(groups, key = { "g-" + it.id }) { g -> GroupCard(g, year) }
        item(key = "footer") {
            Hint(stringResource(R.string.tax_disclaimer))
            Hint(stringResource(R.string.tax_no_advice))
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ------------------------------------------------------------------ Export

@Composable
private fun ExportCard(r: TaxReport, state: UiState, vm: AppViewModel) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val year = r.year
    var withDocs by rememberSaveable { mutableStateOf(true) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var done by remember { mutableStateOf<Int?>(null) }
    val docsPossible = vm.postboxAvailable
    val shareTitle = stringResource(R.string.action_share)
    SectionTitle(stringResource(R.string.tax_pack_title, year.toString()))
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Hint(stringResource(R.string.tax_pack_text))
            Row(
                Modifier.fillMaxWidth().clickable(enabled = docsPossible) { withDocs = !withDocs },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = withDocs && docsPossible, onCheckedChange = { withDocs = it }, enabled = docsPossible)
                Text(stringResource(R.string.tax_pack_docs), style = MaterialTheme.typography.bodyMedium)
            }
            if (!docsPossible) Hint(stringResource(R.string.tax_pack_offline))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                Button(enabled = !state.busy, onClick = {
                    done = null
                    scope.launch {
                        progress = 0 to 0
                        val result = vm.taxPackFile(year, withDocs && docsPossible, resources) { i, n -> progress = i to n }
                        progress = null
                        result?.let { (file, count) ->
                            done = count
                            SharedFiles.share(context, file, "application/zip", shareTitle)
                        }
                    }
                }) { Text(stringResource(R.string.tax_pack_create)) }
                OutlinedButton(enabled = !state.busy, onClick = {
                    scope.launch {
                        vm.taxCsvFile(year, resources)?.let { SharedFiles.share(context, it, "text/csv", shareTitle) }
                    }
                }) { Text(stringResource(R.string.tax_csv)) }
            }
            progress?.let { (i, n) ->
                Hint(stringResource(R.string.tax_pack_busy))
                if (n > 0) {
                    LinearProgressIndicator(progress = { i.toFloat() / n }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 4.dp))
                }
            }
            done?.let { Hint(stringResource(R.string.tax_pack_done, it.toString())) }
        }
    }
}

// ------------------------------------------------------------------ Kapitalerträge, Einstellungen

@Composable
private fun CapitalCard(r: TaxReport, onChange: PlanningChange) {
    val fmt = rememberFmt()
    var editing by remember { mutableStateOf(false) }
    val y = r.year.toString()
    val f = r.fsa
    val basiszins = r.settings.tax.basiszinsFor(r.year)
    SectionTitle(stringResource(R.string.tax_capital_title))
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.capital_income, y, fmt.money(f.income)), style = MaterialTheme.typography.bodyLarge)
            LabeledAmount(stringResource(R.string.fsa_title, y), f.fsa)
            Bar(if (f.fsa.cents > 0) f.used.cents.toDouble() / f.fsa.cents else 1.0, color = if (f.exceeded) warningColor() else positiveColor())
            Text(
                if (f.exceeded) stringResource(R.string.fsa_exhausted) else stringResource(R.string.fsa_free, fmt.money(f.rest)),
                style = MaterialTheme.typography.bodyMedium,
            )
            Hint(stringResource(R.string.tax_basiszins_label, y) + ": " + fmt.number(basiszins))
            OutlinedButton(onClick = { editing = true }) { Text(stringResource(R.string.tax_settings)) }
        }
    }
    if (editing) {
        TaxSettingsDialog(r.year, r.settings.tax.fsa, basiszins, onDismiss = { editing = false }) { fsa, bz ->
            onChange { s -> s.copy(tax = s.tax.copy(fsa = fsa, basiszins = s.tax.basiszins + (r.year to bz))) }
            editing = false
        }
    }
}

// ------------------------------------------------------------------ Beleg-Checkliste

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChecklistCard(r: TaxReport, onChange: PlanningChange) {
    val cl = r.checklist
    val y = r.year
    var showAll by rememberSaveable { mutableStateOf(false) }
    val hidden = cl.items.count { !it.relevant }
    fun setCheck(id: String, st: CheckState?) = onChange { s ->
        val year = s.tax.check[y].orEmpty().let { if (st == null) it - id else it + (id to st) }
        s.copy(tax = s.tax.copy(check = if (year.isEmpty()) s.tax.check - y else s.tax.check + (y to year)))
    }

    SectionTitle(stringResource(R.string.tax_checklist_title, y.toString()))
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.tax_checklist_progress, cl.done.toString(), cl.total.toString()), style = MaterialTheme.typography.titleSmall)
            Bar(if (cl.total > 0) cl.done.toDouble() / cl.total else 0.0, color = positiveColor())
            Hint(stringResource(R.string.tax_checklist_text))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaxProfile.KEYS.forEach { (key, label) ->
                    val on = r.profile[key] == true
                    FilterChip(
                        selected = on,
                        onClick = { onChange { s -> s.copy(tax = s.tax.copy(profile = s.tax.profile + (key to !on))) } },
                        label = { Text(webText(label)) },
                    )
                }
            }
            var sec = ""
            cl.items.filter { showAll || it.relevant }.forEach { e ->
                if (e.item.sec != sec) {
                    sec = e.item.sec
                    Text(webText(sec), Modifier.padding(top = 12.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider()
                ChecklistRow(e, y) { setCheck(e.item.id, it) }
            }
            if (hidden > 0) {
                TextButton(onClick = { showAll = !showAll }) {
                    Text(if (showAll) stringResource(R.string.tax_less_items) else stringResource(R.string.tax_more_items, hidden.toString()))
                }
            }
            Hint(stringResource(R.string.tax_checklist_note))
        }
    }
}

@Composable
private fun ChecklistRow(e: ChecklistEntry, year: Int, onState: (CheckState?) -> Unit) {
    val fmt = rememberFmt()
    val next = when (e.state) {
        null -> CheckState.DONE
        CheckState.DONE -> CheckState.NA
        CheckState.NA -> null
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(webText(e.item.label), style = MaterialTheme.typography.bodyMedium, color = if (e.relevant) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            if (e.item.hint.isNotEmpty()) Hint(webText(e.item.hint))
            if (e.hits > 0) Text(stringResource(R.string.tax_hits, e.hits.toString(), year.toString(), fmt.money(e.sum)), style = MaterialTheme.typography.bodySmall)
        }
        FilterChip(
            selected = e.state == CheckState.DONE,
            onClick = { onState(next) },
            label = {
                Text(
                    stringResource(
                        when (e.state) {
                            CheckState.DONE -> R.string.tax_state_done
                            CheckState.NA -> R.string.tax_state_na
                            null -> R.string.tax_state_open
                        },
                    ),
                )
            },
        )
    }
}

// ------------------------------------------------------------------ Bereiche

@Composable
private fun GroupCard(g: TaxGroupResult, year: Int) {
    val fmt = rememberFmt()
    var open by rememberSaveable(g.id, year) { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.clickable { open = !open }.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(webText(g.group.label), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(webText(g.group.anlage), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                MoneyText(g.sum, colored = true, signed = true)
            }
            Hint(stringResource(R.string.tax_group_summary, g.items.size.toString(), fmt.money(g.sum)) + (if (open) "" else "  ›"))
            if (open) {
                Hint(webText(g.group.hint))
                Spacer(Modifier.width(4.dp))
                g.items.sortedByDescending { it.bookingDate }.forEachIndexed { n, t ->
                    if (n > 0) HorizontalDivider()
                    TransactionRow(t)
                }
            }
        }
    }
}
