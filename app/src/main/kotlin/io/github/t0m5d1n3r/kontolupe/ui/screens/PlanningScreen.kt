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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.insights.BudgetLevel
import io.github.t0m5d1n3r.kontolupe.core.insights.BudgetRow
import io.github.t0m5d1n3r.kontolupe.core.insights.Categories
import io.github.t0m5d1n3r.kontolupe.core.insights.CategoryRule
import io.github.t0m5d1n3r.kontolupe.core.insights.CategoryTotal
import io.github.t0m5d1n3r.kontolupe.core.insights.PlanningReport
import io.github.t0m5d1n3r.kontolupe.core.insights.PlanningSettings
import io.github.t0m5d1n3r.kontolupe.core.insights.RuleDirection
import io.github.t0m5d1n3r.kontolupe.core.insights.monthStart
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.ui.categoryLabel
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import io.github.t0m5d1n3r.kontolupe.ui.theme.negativeColor
import io.github.t0m5d1n3r.kontolupe.ui.theme.positiveColor
import io.github.t0m5d1n3r.kontolupe.ui.theme.warningColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

enum class PlanningSection(@StringRes val label: Int) {
    CATEGORIES(R.string.planning_categories),
    BUDGETS(R.string.planning_budgets),
    RADAR(R.string.planning_radar),
    FORECAST(R.string.planning_forecast),
    GOALS(R.string.planning_goals),
}

/** Änderung der Planungseinstellungen (wird im ViewModel gespeichert). */
typealias PlanningChange = ((PlanningSettings) -> PlanningSettings) -> Unit

/**
 * Planung wie in der Finance Console: Kategorien je Monat, Budgets, Abo-Radar, Prognose und Sparziele.
 * Gerechnet wird im Hintergrund; bis dahin bleibt der vorige Stand sichtbar.
 */
@Composable
fun PlanningScreen(
    snapshot: Snapshot,
    settings: PlanningSettings,
    today: LocalDate,
    onChange: PlanningChange,
    onShowTransactions: (TxFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    var section by rememberSaveable { mutableStateOf(PlanningSection.CATEGORIES) }
    val report by produceState<PlanningReport?>(null, snapshot, settings, today) {
        value = withContext(Dispatchers.Default) { PlanningReport(snapshot, settings, today) }
    }

    Column(modifier) {
        SecondaryScrollableTabRow(selectedTabIndex = section.ordinal, edgePadding = 8.dp) {
            PlanningSection.entries.forEach { s ->
                Tab(selected = s == section, onClick = { section = s }, text = { Text(stringResource(s.label)) })
            }
        }
        val r = report
        when {
            snapshot.transactions.isEmpty() -> PlaceholderScreen(stringResource(R.string.planning_no_data))
            r == null -> PlaceholderScreen(stringResource(R.string.planning_loading))
            else -> LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                when (section) {
                    PlanningSection.CATEGORIES -> categoriesSection(r, onChange, onShowTransactions)
                    PlanningSection.BUDGETS -> budgetsSection(r, onChange)
                    PlanningSection.RADAR -> radarSection(r, onShowTransactions)
                    PlanningSection.FORECAST -> forecastSection(r)
                    PlanningSection.GOALS -> goalsSection(r, onChange)
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

// ------------------------------------------------------------------ gemeinsame Bausteine

@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Bar(fraction: Double, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0.0, 1.0).toFloat() },
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

/** Zeile mit Text links und Betrag rechts, optional antippbar. */
@Composable
internal fun AmountRow(
    title: String,
    amount: Money,
    modifier: Modifier = Modifier,
    detail: String? = null,
    colored: Boolean = false,
    signed: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MoneyText(amount, colored = colored, signed = signed)
    }
}

// ------------------------------------------------------------------ Kategorien

private fun LazyListScope.categoriesSection(r: PlanningReport, onChange: PlanningChange, onShow: (TxFilter) -> Unit) {
    item(key = "months") { CategoriesMonth(r, onShow) }
    item(key = "rules") { RulesCard(r.settings.rules, r.knownCategories, onChange) }
}

@Composable
private fun CategoriesMonth(r: PlanningReport, onShow: (TxFilter) -> Unit) {
    val fmt = rememberFmt()
    var index by rememberSaveable { mutableIntStateOf(0) }
    val i = index.coerceIn(0, (r.months.size - 1).coerceAtLeast(0))
    val month = r.months.getOrNull(i) ?: r.today.monthStart()
    val summary = remember(r, month) { r.month(month) }
    val monthText = fmt.monthYear(month)

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val prev = stringResource(R.string.categories_prev_month)
        val next = stringResource(R.string.categories_next_month)
        TextButton(onClick = { index = i + 1 }, enabled = i < r.months.size - 1, modifier = Modifier.semantics { contentDescription = prev }) { Text("‹") }
        Text(monthText, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        TextButton(onClick = { index = i - 1 }, enabled = i > 0, modifier = Modifier.semantics { contentDescription = next }) { Text("›") }
    }
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            LabeledAmount(stringResource(R.string.overview_income), summary.income, colored = true)
            LabeledAmount(stringResource(R.string.overview_expenses), summary.expenses, colored = true)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            LabeledAmount(stringResource(R.string.overview_balance), summary.net, colored = true, signed = true)
        }
    }
    if (summary.count == 0) {
        Hint(stringResource(R.string.categories_none))
        return
    }
    Hint(stringResource(R.string.categories_hint))

    val expenses = summary.categories.filter { it.sum.isNegative }
    val income = summary.categories.filter { !it.sum.isNegative }.sortedByDescending { it.sum.cents }
    if (expenses.isNotEmpty()) {
        SectionTitle(stringResource(R.string.categories_expenses_title))
        CategoryList(expenses, r, month, monthText, negativeColor(), onShow)
    }
    if (income.isNotEmpty()) {
        SectionTitle(stringResource(R.string.categories_income_title))
        CategoryList(income, r, month, monthText, positiveColor(), onShow)
    }
}

@Composable
private fun CategoryList(list: List<CategoryTotal>, r: PlanningReport, month: LocalDate, monthText: String, color: Color, onShow: (TxFilter) -> Unit) {
    val max = list.maxOf { kotlin.math.abs(it.sum.cents) }.coerceAtLeast(1)
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            list.forEachIndexed { n, c ->
                if (n > 0) HorizontalDivider()
                val label = categoryLabel(c.cat)
                Column(
                    Modifier.fillMaxWidth().clickable {
                        onShow(TxFilter("$label · $monthText") { t -> t.bookingDate.monthStart() == month && r.categorizer.categorize(t) == c.cat })
                    }.padding(vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                pluralStringResource(R.plurals.categories_count, c.count, c.count),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        MoneyText(c.sum, colored = true, signed = true)
                    }
                    Bar(kotlin.math.abs(c.sum.cents).toDouble() / max, color = color)
                }
            }
        }
    }
}

@Composable
private fun RulesCard(rules: List<CategoryRule>, known: List<String>, onChange: PlanningChange) {
    var editing by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    SectionTitle(stringResource(R.string.rules_title))
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Hint(stringResource(R.string.rules_text))
            if (rules.isEmpty()) Text(stringResource(R.string.rules_empty), Modifier.padding(vertical = 8.dp))
            rules.forEachIndexed { n, rule ->
                if (n > 0) HorizontalDivider()
                Column(Modifier.fillMaxWidth().clickable { editing = n }.padding(vertical = 10.dp)) {
                    Text(categoryLabel(rule.cat), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(rule.dir.label()) + " · " + rule.words,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            OutlinedButton(onClick = { adding = true }, Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.rules_add)) }
        }
    }
    val index = editing
    if (adding || index != null) {
        RuleDialog(
            initial = index?.let { rules.getOrNull(it) },
            known = known,
            onDismiss = { adding = false; editing = null },
            onSave = { rule ->
                onChange { s -> s.copy(rules = if (index == null) s.rules + rule else s.rules.mapIndexed { k, x -> if (k == index) rule else x }) }
                adding = false; editing = null
            },
            onDelete = index?.let { k ->
                {
                    onChange { s -> s.copy(rules = s.rules.filterIndexed { j, _ -> j != k }) }
                    editing = null
                }
            },
        )
    }
}

@StringRes
internal fun RuleDirection.label(): Int = when (this) {
    RuleDirection.ALL -> R.string.rule_dir_all
    RuleDirection.OUT -> R.string.rule_dir_out
    RuleDirection.IN -> R.string.rule_dir_in
}

// ------------------------------------------------------------------ Budgets

private fun LazyListScope.budgetsSection(r: PlanningReport, onChange: PlanningChange) {
    val withLimit = r.budgets.filter { it.limit.cents > 0 }
    val others = r.budgets.filter { it.limit.cents == 0L && (it.current.cents > 0 || it.previous.cents > 0) }
    item(key = "intro") { BudgetsIntro(r, onChange) }
    items(withLimit, key = { "b-" + it.cat }) { b -> BudgetCard(b, r, onChange) }
    if (others.isNotEmpty()) {
        item(key = "others") { SectionTitle(stringResource(R.string.budgets_without)) }
        item(key = "others-list") { UnbudgetedList(others, r, onChange) }
    }
    if (r.budgets.isEmpty()) item(key = "empty") { Hint(stringResource(R.string.budgets_empty)) }
}

@Composable
private fun BudgetsIntro(r: PlanningReport, onChange: PlanningChange) {
    var adding by remember { mutableStateOf(false) }
    SectionTitle(stringResource(R.string.budgets_title, rememberFmt().monthYear(r.today)))
    Hint(stringResource(R.string.budgets_text))
    OutlinedButton(onClick = { adding = true }, Modifier.padding(vertical = 8.dp)) { Text(stringResource(R.string.budgets_add)) }
    if (adding) {
        BudgetDialog(null, Money.ZERO, budgetCategories(r), onDismiss = { adding = false }, onSave = { cat, limit ->
            onChange { s -> s.copy(budgets = s.budgets + (cat to limit)) }
            adding = false
        })
    }
}

private fun budgetCategories(r: PlanningReport): List<String> =
    (r.budgets.map { it.cat } + r.knownCategories).distinct().filter { it != Categories.UMBUCHUNG }

@Composable
private fun BudgetCard(b: BudgetRow, r: PlanningReport, onChange: PlanningChange) {
    val fmt = rememberFmt()
    var editing by remember { mutableStateOf(false) }
    val color = when (b.level) {
        BudgetLevel.RED -> negativeColor()
        BudgetLevel.YELLOW -> warningColor()
        else -> positiveColor()
    }
    val levelText = stringResource(
        when (b.level) {
            BudgetLevel.RED -> R.string.budget_level_red
            BudgetLevel.YELLOW -> R.string.budget_level_yellow
            else -> R.string.budget_level_green
        },
    )
    AppCard(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { editing = true }) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(categoryLabel(b.cat), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text("$levelText · ${fmt.percent(b.used ?: 0.0)}", color = color, style = MaterialTheme.typography.labelLarge)
            }
            Text(stringResource(R.string.budget_spent, fmt.money(b.current), fmt.money(b.limit)), style = MaterialTheme.typography.bodyMedium)
            Bar(b.used ?: 0.0, color = color)
            Hint(
                stringResource(R.string.budget_projection, fmt.money(b.projected)) + "\n" +
                    stringResource(R.string.budget_previous, fmt.money(b.previous)) + "\n" +
                    stringResource(R.string.budget_last_year, fmt.money(b.lastYear)),
            )
        }
    }
    if (editing) {
        BudgetDialog(
            b.cat, b.limit, budgetCategories(r),
            onDismiss = { editing = false },
            onSave = { cat, limit ->
                onChange { s -> s.copy(budgets = (s.budgets - b.cat) + (cat to limit)) }
                editing = false
            },
            onDelete = {
                onChange { s -> s.copy(budgets = s.budgets - b.cat) }
                editing = false
            },
        )
    }
}

@Composable
private fun UnbudgetedList(rows: List<BudgetRow>, r: PlanningReport, onChange: PlanningChange) {
    val fmt = rememberFmt()
    var editing by remember { mutableStateOf<String?>(null) }
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            rows.forEachIndexed { n, b ->
                if (n > 0) HorizontalDivider()
                AmountRow(
                    categoryLabel(b.cat), b.current,
                    detail = stringResource(R.string.budget_previous, fmt.money(b.previous)),
                    onClick = { editing = b.cat },
                )
            }
        }
    }
    editing?.let { cat ->
        BudgetDialog(cat, Money.ZERO, budgetCategories(r), onDismiss = { editing = null }, onSave = { c, limit ->
            onChange { s -> s.copy(budgets = s.budgets + (c to limit)) }
            editing = null
        })
    }
}
