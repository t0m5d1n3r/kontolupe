package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.insights.AllocationRow
import io.github.t0m5d1n3r.kontolupe.core.insights.AllocationSlice
import io.github.t0m5d1n3r.kontolupe.core.insights.DepotReport
import io.github.t0m5d1n3r.kontolupe.core.insights.IncomeKind
import io.github.t0m5d1n3r.kontolupe.core.insights.PlanningSettings
import io.github.t0m5d1n3r.kontolupe.core.insights.euroMoney
import io.github.t0m5d1n3r.kontolupe.core.model.InstrumentType
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Position
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.model.sum
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import io.github.t0m5d1n3r.kontolupe.ui.theme.negativeColor
import io.github.t0m5d1n3r.kontolupe.ui.theme.positiveColor
import io.github.t0m5d1n3r.kontolupe.ui.theme.warningColor
import io.github.t0m5d1n3r.kontolupe.ui.webText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlin.math.abs

enum class DepotSection(@StringRes val label: Int) {
    POSITIONS(R.string.depot_sec_positions),
    INCOME(R.string.depot_sec_income),
    COSTS(R.string.depot_sec_costs),
    ALLOCATION(R.string.depot_sec_allocation),
}

/**
 * Depot wie in der Finance Console: Positionen mit Gewinn/Verlust, Erträge (Dividenden-/Zinskalender,
 * Freistellungsauftrag, Vorabpauschale), Bank- und Depotkosten sowie Aufteilung mit Zielverteilung.
 */
@Composable
fun DepotScreen(snapshot: Snapshot, settings: PlanningSettings, today: LocalDate, onChange: PlanningChange, modifier: Modifier = Modifier) {
    var section by rememberSaveable { mutableStateOf(DepotSection.POSITIONS) }
    val report by produceState<DepotReport?>(null, snapshot, settings, today) {
        value = withContext(Dispatchers.Default) { DepotReport(snapshot, settings, today) }
    }
    Column(modifier) {
        SecondaryScrollableTabRow(selectedTabIndex = section.ordinal, edgePadding = 8.dp) {
            DepotSection.entries.forEach { s ->
                Tab(selected = s == section, onClick = { section = s }, text = { Text(stringResource(s.label)) })
            }
        }
        val r = report
        when {
            section != DepotSection.INCOME && section != DepotSection.COSTS && snapshot.positions.isEmpty() ->
                PlaceholderScreen(stringResource(R.string.depot_empty))
            // Die Positionen brauchen keine Auswertung und erscheinen sofort
            r == null && section != DepotSection.POSITIONS -> PlaceholderScreen(stringResource(R.string.planning_loading))
            else -> LazyColumn(Modifier.testTag("depot-list"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                when {
                    section == DepotSection.POSITIONS || r == null -> positionsSection(snapshot.positions)
                    section == DepotSection.INCOME -> incomeSection(r)
                    section == DepotSection.COSTS -> costsSection(r)
                    else -> allocationSection(r, onChange)
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

// ------------------------------------------------------------------ Positionen

private fun LazyListScope.positionsSection(positions: List<Position>) {
    val sorted = positions.sortedByDescending { it.currentValue.cents }
    item(key = "summary") {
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
    items(sorted, key = { "p-" + it.id }) { p ->
        PositionRow(p)
        HorizontalDivider()
    }
}

@Composable
private fun PositionRow(p: Position) {
    val fmt = rememberFmt()
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(p.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.depot_position_detail, stringResource(typeLabel(p.type)), fmt.quantity(p.quantityMilli), p.wkn),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val details = listOfNotNull(
                p.price?.let { stringResource(R.string.depot_price) + " " + fmt.money(it) },
                stringResource(R.string.depot_purchase_value) + " " + fmt.money(p.purchaseValue),
            ).joinToString(" · ")
            Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            MoneyText(p.currentValue)
            MoneyText(p.profitLoss, signed = true, colored = true, style = MaterialTheme.typography.bodySmall)
            p.profitLossRatio?.let { ratio ->
                Text(
                    (if (ratio > 0) "+" else "") + fmt.percent(ratio, 1),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ratio < 0) negativeColor() else positiveColor(),
                )
            }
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

// ------------------------------------------------------------------ Erträge

private fun LazyListScope.incomeSection(r: DepotReport) {
    item(key = "calendar") { DividendCalendarCard(r) }
    item(key = "fsa") { FsaCard(r) }
    item(key = "vorab") { VorabCard(r) }
}

@Composable
private fun DividendCalendarCard(r: DepotReport) {
    val fmt = rememberFmt()
    val div = r.dividends
    SectionTitle(stringResource(R.string.dividend_title))
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            LabeledAmount(stringResource(R.string.dividend_last12), div.last12)
            if (div.received.isEmpty()) {
                Hint(stringResource(R.string.dividend_none))
                return@Column
            }
            val max = div.months.maxOf { maxOf(it.paid.cents, it.expected.cents) }.coerceAtLeast(1)
            div.months.filter { it.paid.cents > 0 || it.expected.cents > 0 }.forEach { m ->
                val expected = m.paid.cents == 0L
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(fmt.monthYear(m.month), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    MoneyText(if (expected) m.expected else m.paid, style = MaterialTheme.typography.bodyMedium)
                }
                Bar(
                    (if (expected) m.expected.cents else m.paid.cents).toDouble() / max,
                    color = if (expected) MaterialTheme.colorScheme.outline else positiveColor(),
                )
            }
            Hint(stringResource(R.string.dividend_expected) + ": " + fmt.money(div.upcomingSum))
        }
    }
    if (div.received.isNotEmpty()) {
        AppCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                div.received.sortedByDescending { it.date }.forEachIndexed { n, inc ->
                    if (n > 0) HorizontalDivider()
                    AmountRow(
                        webText(inc.name),
                        inc.amount,
                        detail = fmt.date(inc.date) + " · " + stringResource(if (inc.kind == IncomeKind.INTEREST) R.string.dividend_interest else R.string.dividend_dividend),
                        colored = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun FsaCard(r: DepotReport) {
    val fmt = rememberFmt()
    val f = r.fsa
    SectionTitle(stringResource(R.string.fsa_title, r.year.toString()))
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.capital_income, r.year.toString(), fmt.money(f.income)), style = MaterialTheme.typography.bodyMedium)
            Bar(if (f.fsa.cents > 0) f.used.cents.toDouble() / f.fsa.cents else 1.0, color = if (f.exceeded) warningColor() else positiveColor())
            Text(
                if (f.exceeded) stringResource(R.string.fsa_exhausted) else stringResource(R.string.fsa_free, fmt.money(f.rest)),
                style = MaterialTheme.typography.bodyMedium,
                color = if (f.exceeded) warningColor() else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun VorabCard(r: DepotReport) {
    val fmt = rememberFmt()
    val v = r.vorab
    SectionTitle(stringResource(R.string.vorab_title, r.year.toString()))
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            if (v.rows.isEmpty()) {
                Text(stringResource(R.string.vorab_none))
                return@Column
            }
            MoneyText(v.taxMoney, style = MaterialTheme.typography.headlineSmall)
            Hint(stringResource(R.string.vorab_detail, fmt.money(v.taxableMoney), fmt.number(r.basiszins), (r.year + 1).toString()))
            v.rows.forEach { row ->
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text(row.position.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Hint(
                    fmt.money(euroMoney(row.value)) + " · " +
                        stringResource(R.string.vorab_tf) + " " + fmt.percent(row.tf) + " · " +
                        stringResource(R.string.vorab_vp) + " " + fmt.money(euroMoney(row.vp)) + " · " +
                        stringResource(R.string.vorab_taxable) + " " + fmt.money(euroMoney(row.taxable)),
                )
            }
            Hint(stringResource(R.string.vorab_text))
        }
    }
}

// ------------------------------------------------------------------ Kosten

private fun LazyListScope.costsSection(r: DepotReport) {
    item(key = "costs") {
        val c = r.costs
        SectionTitle(stringResource(R.string.costs_title, r.year.toString()))
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                MoneyText(c.total, style = MaterialTheme.typography.headlineSmall, colored = true)
                if (c.items.isEmpty()) Hint(stringResource(R.string.costs_none))
                c.kinds.forEach { k -> LabeledAmount(k.kind, k.sum, colored = true) }
                Hint(stringResource(R.string.costs_text))
            }
        }
    }
    if (r.costs.items.isNotEmpty()) {
        item(key = "cost-items") {
            AppCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    r.costs.items.sortedByDescending { it.bookingDate }.forEachIndexed { n, t ->
                        if (n > 0) HorizontalDivider()
                        TransactionRow(t)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Aufteilung

private fun LazyListScope.allocationSection(r: DepotReport, onChange: PlanningChange) {
    val a = r.allocation
    item(key = "alloc-intro") {
        var editTargets by remember { mutableStateOf(false) }
        SectionTitle(stringResource(R.string.alloc_title))
        Hint(stringResource(R.string.alloc_text))
        OutlinedButton(onClick = { editTargets = true }, Modifier.padding(vertical = 4.dp)) { Text(stringResource(R.string.alloc_edit)) }
        if (editTargets) {
            TargetsDialog(r.settings.depot.targets, onDismiss = { editTargets = false }) { targets ->
                onChange { s -> s.copy(depot = s.depot.copy(targets = targets)) }
                editTargets = false
            }
        }
    }
    item(key = "by-region") { SliceCard(stringResource(R.string.alloc_by_region), a.region) }
    if (a.targetSum > 0) {
        item(key = "hints") {
            val fmt = rememberFmt()
            AppCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.padding(16.dp)) {
                    if (a.hints.isEmpty()) Text(stringResource(R.string.alloc_balanced))
                    a.hints.forEach { h ->
                        val region = webText(h.region)
                        val text = when {
                            h.untargeted -> stringResource(R.string.alloc_hint_none, region, fmt.number(h.actual, 1))
                            h.diffEur > 0 -> stringResource(R.string.alloc_hint_buy, region, fmt.number(h.target, 1), fmt.number(h.actual, 1), fmt.money(h.diffMoney))
                            else -> stringResource(R.string.alloc_hint_sell, region, fmt.number(h.target, 1), fmt.number(h.actual, 1), fmt.money(Money(abs(h.diffMoney.cents))))
                        }
                        Text(text, Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                    Hint(stringResource(R.string.alloc_targets_sum, fmt.number(a.targetSum, 1)))
                }
            }
        }
    }
    item(key = "by-type") { SliceCard(stringResource(R.string.alloc_by_type), a.type) }
    item(key = "by-sector") { SliceCard(stringResource(R.string.alloc_by_sector), a.sector) }
    item(key = "rows-title") { SectionTitle(stringResource(R.string.depot_positions)) }
    items(a.rows, key = { "r-" + it.key + it.position.id }) { row -> AllocationRowItem(row, r, onChange) }
}

@Composable
private fun SliceCard(title: String, slices: List<AllocationSlice>) {
    val fmt = rememberFmt()
    SectionTitle(title)
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            slices.forEach { s ->
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(webText(s.label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(fmt.number(s.pct, 1) + " %", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
                Bar(s.pct / 100)
                Hint(fmt.money(s.value))
            }
        }
    }
}

@Composable
private fun AllocationRowItem(row: AllocationRow, r: DepotReport, onChange: PlanningChange) {
    var editing by remember { mutableStateOf(false) }
    val fmt = rememberFmt()
    Column(Modifier.fillMaxWidth().clickable { editing = true }.padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(row.position.name, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            MoneyText(row.value)
        }
        Text(
            listOf(webText(row.type), webText(row.region), webText(row.sector)).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (r.allocation.total.cents > 0) Hint(fmt.percent(row.value.cents.toDouble() / r.allocation.total.cents, 1))
    }
    HorizontalDivider()
    if (editing) {
        PositionMetaDialog(
            row = row,
            current = r.settings.depot.meta[row.key],
            onDismiss = { editing = false },
        ) { meta ->
            onChange { s ->
                val all = if (meta == null) s.depot.meta - row.key else s.depot.meta + (row.key to meta)
                s.copy(depot = s.depot.copy(meta = all))
            }
            editing = false
        }
    }
}
