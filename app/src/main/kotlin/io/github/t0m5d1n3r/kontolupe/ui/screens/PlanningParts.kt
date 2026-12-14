package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.insights.Goal
import io.github.t0m5d1n3r.kontolupe.core.insights.GoalStatus
import io.github.t0m5d1n3r.kontolupe.core.insights.PlanningReport
import io.github.t0m5d1n3r.kontolupe.core.insights.RadarAlert
import io.github.t0m5d1n3r.kontolupe.core.insights.RadarLevel
import io.github.t0m5d1n3r.kontolupe.core.insights.RadarType
import io.github.t0m5d1n3r.kontolupe.core.insights.recKey
import io.github.t0m5d1n3r.kontolupe.core.model.sum
import io.github.t0m5d1n3r.kontolupe.ui.label
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import io.github.t0m5d1n3r.kontolupe.ui.theme.negativeColor
import io.github.t0m5d1n3r.kontolupe.ui.theme.positiveColor

// ------------------------------------------------------------------ Radar

internal fun LazyListScope.radarSection(r: PlanningReport, onShow: (TxFilter) -> Unit) {
    item(key = "radar-intro") {
        SectionTitle(stringResource(R.string.planning_radar_title))
        Hint(stringResource(R.string.radar_text))
        if (r.radar.isEmpty()) {
            AppCard(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(stringResource(R.string.radar_none), Modifier.padding(16.dp))
            }
        }
    }
    items(r.radar, key = { "a-${it.type}-${it.key}-${it.date}" }) { a -> RadarCard(a, onShow) }
    item(key = "rec-title") {
        SectionTitle(stringResource(R.string.recurring_title))
        val total = r.recurringOut.map { it.perMonth }.sum()
        Hint(pluralStringResource(R.plurals.recurring_summary, r.recurringOut.size, r.recurringOut.size, rememberFmt().money(total)))
    }
    if (r.recurringOut.isNotEmpty()) {
        item(key = "rec-list") {
            val fmt = rememberFmt()
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    r.recurringOut.forEachIndexed { n, p ->
                        if (n > 0) HorizontalDivider()
                        AmountRow(
                            p.name.ifBlank { p.key },
                            p.perMonth,
                            detail = stringResource(R.string.recurring_detail, stringResource(p.interval.label()), fmt.money(p.amount), fmt.date(p.next)),
                            onClick = { onShow(TxFilter(p.name.ifBlank { p.key }) { t -> recKey(t) == p.key }) },
                        )
                    }
                }
            }
            Hint(stringResource(R.string.recurring_per_month_hint))
        }
    }
}

@Composable
internal fun RadarCard(a: RadarAlert, onShow: (TxFilter) -> Unit) {
    val fmt = rememberFmt()
    val text = when (a.type) {
        RadarType.PRICE -> stringResource(R.string.radar_price, fmt.money(a.before), fmt.money(a.after), fmt.percent(a.changePct / 100, 1), fmt.money(a.perYear))
        RadarType.CHEAPER -> stringResource(R.string.radar_cheaper, fmt.money(a.before), fmt.money(a.after))
        RadarType.NEW -> stringResource(
            if (a.approximate) R.string.radar_new_approx else R.string.radar_new,
            a.interval?.let { stringResource(it.label()) }.orEmpty(), fmt.money(a.amount), fmt.date(a.date),
        )
        RadarType.MISSING -> stringResource(R.string.radar_missing, fmt.money(a.amount), fmt.date(a.date))
        RadarType.DOUBLE -> stringResource(R.string.radar_double, fmt.money(a.amount), fmt.date(a.dates.first()), fmt.date(a.dates.last()))
        RadarType.CREDITOR -> stringResource(R.string.radar_creditor, fmt.date(a.date), fmt.money(a.amount))
    }
    val symbol = when (a.type) {
        RadarType.PRICE -> "↑"
        RadarType.CHEAPER -> "↓"
        RadarType.NEW -> "+"
        RadarType.MISSING -> "?"
        RadarType.DOUBLE -> "‼"
        RadarType.CREDITOR -> "★"
    }
    val warn = a.level == RadarLevel.WARN
    AppCard(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                // Nur Schmuck: der Text nennt die Art des Hinweises bereits (Bildschirmleser überspringen das Zeichen)
                Text(
                    symbol,
                    Modifier.width(28.dp).clearAndSetSemantics {},
                    style = MaterialTheme.typography.titleMedium,
                    color = if (warn) negativeColor() else MaterialTheme.colorScheme.primary,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        a.name.ifBlank { a.key },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (warn) negativeColor() else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (a.key.isNotEmpty()) {
                val label = a.name.ifBlank { a.key }
                TextButton(onClick = { onShow(TxFilter(label) { t -> recKey(t) == a.key }) }, Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.radar_show))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Prognose

internal fun LazyListScope.forecastSection(r: PlanningReport) {
    val fc = r.forecast
    item(key = "fc-card") {
        val fmt = rememberFmt()
        SectionTitle(stringResource(R.string.forecast_title))
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                MoneyText(fc.end, colored = true, style = MaterialTheme.typography.headlineMedium)
                Hint(stringResource(R.string.forecast_today, fmt.money(fc.start), fmt.money(fc.low)))
                ForecastChart(r)
                Row {
                    Text(fmt.date(fc.points.first().date), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(fmt.date(fc.points.last().date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Hint(
            stringResource(
                R.string.forecast_explain,
                fmt.money(fc.sumIn), fmt.money(fc.sumOut), fmt.money(fc.varDaily), fc.remaining, fmt.money(-fc.varTotal),
            ),
        )
        Hint(stringResource(R.string.forecast_basis))
        SectionTitle(stringResource(R.string.forecast_events))
        if (fc.events.isEmpty()) Hint(stringResource(R.string.forecast_no_events))
    }
    if (fc.events.isNotEmpty()) {
        item(key = "fc-events") {
            val fmt = rememberFmt()
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    fc.events.forEachIndexed { n, e ->
                        if (n > 0) HorizontalDivider()
                        AmountRow(e.name, e.amount, detail = fmt.date(e.date), colored = true, signed = true)
                    }
                }
            }
        }
    }
}

/** Verlauf des erwarteten Kontostands; Nulllinie gestrichelt, wenn sie im Bereich liegt. */
@Composable
private fun ForecastChart(r: PlanningReport) {
    val points = r.forecast.points
    val line = MaterialTheme.colorScheme.primary
    val axis = MaterialTheme.colorScheme.outline
    val fmt = rememberFmt()
    val description = stringResource(R.string.forecast_chart, fmt.money(r.forecast.start), fmt.money(r.forecast.end), fmt.money(r.forecast.low))
    Canvas(Modifier.fillMaxWidth().height(140.dp).padding(vertical = 12.dp).semantics { contentDescription = description }) {
        if (points.size < 2) return@Canvas
        val values = points.map { it.balance.cents.toFloat() }
        var min = values.min()
        var max = values.max()
        if (max - min < 1f) { max += 1f; min -= 1f }
        fun y(v: Float) = size.height - (v - min) / (max - min) * size.height
        fun x(i: Int) = i * size.width / (points.size - 1)
        if (min < 0f && max > 0f) {
            drawLine(axis, Offset(0f, y(0f)), Offset(size.width, y(0f)), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        }
        val path = Path()
        values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
        drawPath(path, line, style = Stroke(width = 2.5.dp.toPx()))
        drawCircle(line, radius = 3.dp.toPx(), center = Offset(x(values.size - 1), y(values.last())))
    }
}

// ------------------------------------------------------------------ Sparziele

internal fun LazyListScope.goalsSection(r: PlanningReport, onChange: PlanningChange) {
    item(key = "goals-intro") {
        var adding by remember { mutableStateOf(false) }
        SectionTitle(stringResource(R.string.planning_goals_title))
        Hint(stringResource(R.string.goals_text))
        if (r.goals.isEmpty()) Hint(stringResource(R.string.goals_empty))
        OutlinedButton(onClick = { adding = true }, Modifier.padding(vertical = 8.dp)) { Text(stringResource(R.string.goals_add)) }
        if (adding) {
            GoalDialog(null, r.snapshot.accounts, r.today, onDismiss = { adding = false }, onSave = { g ->
                onChange { s -> s.copy(goals = s.goals + g) }
                adding = false
            })
        }
    }
    r.goals.forEachIndexed { index, (goal, status) ->
        item(key = "goal-$index") { GoalCard(index, goal, status, r, onChange) }
    }
}

@Composable
private fun GoalCard(index: Int, g: Goal, s: GoalStatus, r: PlanningReport, onChange: PlanningChange) {
    val fmt = rememberFmt()
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val account = g.accountId?.let { id -> r.snapshot.accounts.firstOrNull { it.id == id } }
    AppCard(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { editing = true }) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(g.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(fmt.percent(s.pct), style = MaterialTheme.typography.labelLarge)
            }
            Text(stringResource(R.string.goal_progress, fmt.money(s.current), fmt.money(s.target)), style = MaterialTheme.typography.bodyMedium)
            Bar(s.pct, color = if (s.done) positiveColor() else MaterialTheme.colorScheme.primary)
            val source = if (account != null) stringResource(R.string.goal_linked, account.label) else stringResource(R.string.goal_manual_note)
            val deadline = g.deadline?.let { "\n" + stringResource(R.string.goal_deadline_label, fmt.date(it)) }.orEmpty()
            val months = s.months
            val perMonth = s.perMonth
            val state = when {
                s.done -> stringResource(R.string.goal_done)
                perMonth != null && months != null && months > 0 ->
                    pluralStringResource(R.plurals.goal_needed, months, fmt.money(perMonth), months)
                else -> stringResource(R.string.goal_missing, fmt.money(s.rest))
            }
            Hint("$source$deadline\n$state")
        }
    }
    if (editing) {
        GoalDialog(
            g, r.snapshot.accounts, r.today,
            onDismiss = { editing = false },
            onSave = { ng ->
                onChange { st -> st.copy(goals = st.goals.mapIndexed { k, x -> if (k == index) ng else x }) }
                editing = false
            },
            onDelete = { editing = false; confirmDelete = true },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.goal_delete_title, g.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onChange { st -> st.copy(goals = st.goals.filterIndexed { k, _ -> k != index }) }
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
