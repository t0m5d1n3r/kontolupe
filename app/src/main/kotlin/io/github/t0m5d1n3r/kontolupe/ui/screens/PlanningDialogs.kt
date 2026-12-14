package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.insights.CategoryRule
import io.github.t0m5d1n3r.kontolupe.core.insights.Goal
import io.github.t0m5d1n3r.kontolupe.core.insights.RuleDirection
import io.github.t0m5d1n3r.kontolupe.core.model.Account
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.storage.PlanningCodec
import io.github.t0m5d1n3r.kontolupe.ui.categoryLabel
import io.github.t0m5d1n3r.kontolupe.ui.parseAmount
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import kotlinx.datetime.LocalDate
import java.time.ZoneOffset

/** Dialog mit Speichern, Abbrechen und optional Löschen. */
@Composable
private fun EditDialog(
    title: String,
    canSave: Boolean,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { content() } },
        confirmButton = { TextButton(onClick = onSave, enabled = canSave) { Text(stringResource(R.string.action_save)) } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

/** Betragsfeld mit Dezimaltastatur; zeigt einen Hinweis, solange die Eingabe kein Betrag über 0 ist. */
@Composable
private fun AmountField(label: String, text: String, onText: (String) -> Unit, allowZero: Boolean = false) {
    val value = parseAmount(text)
    val invalid = text.isNotBlank() && (value == null || value.cents < 0 || (!allowZero && value.cents == 0L))
    OutlinedTextField(
        value = text,
        onValueChange = onText,
        label = { Text(label) },
        singleLine = true,
        isError = invalid,
        supportingText = if (invalid) ({ Text(stringResource(R.string.amount_invalid)) }) else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    )
}

private fun positive(text: String): Money? = parseAmount(text)?.takeIf { it.cents > 0 }

/**
 * Auswahl einer Kategorie. Angezeigt werden die übersetzten Namen, gespeichert der Schlüssel.
 * Mit [editable] darf auch ein neuer Name eingetippt werden (eigene Kategorie).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CategoryField(options: List<String>, selected: String, onSelect: (String) -> Unit, editable: Boolean, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val labels = options.map { it to categoryLabel(it) }
    val selectedLabel = labels.firstOrNull { it.first == selected }?.second ?: selected
    var typed by remember { mutableStateOf<String?>(null) }
    val text = typed ?: selectedLabel
    val shown = if (editable && typed != null) labels.filter { it.second.contains(typed.orEmpty(), ignoreCase = true) } else labels
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = text,
            onValueChange = { if (editable) { typed = it; onSelect(it); expanded = true } },
            readOnly = !editable,
            singleLine = true,
            label = { Text(stringResource(R.string.rule_category)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)
                .menuAnchor(if (editable) ExposedDropdownMenuAnchorType.PrimaryEditable else ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        if (shown.isNotEmpty()) {
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                shown.forEach { (key, label) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = { onSelect(key); typed = null; expanded = false })
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Regeln

@Composable
internal fun RuleDialog(
    initial: CategoryRule?,
    known: List<String>,
    onDismiss: () -> Unit,
    onSave: (CategoryRule) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var cat by remember { mutableStateOf(initial?.cat.orEmpty()) }
    var words by remember { mutableStateOf(initial?.words.orEmpty()) }
    var dir by remember { mutableStateOf(initial?.dir ?: RuleDirection.OUT) }
    val rule = PlanningCodec.sanitizeRule(CategoryRule(cat, dir, words))
    EditDialog(stringResource(R.string.rule_dialog_title), rule != null, { rule?.let(onSave) }, onDismiss, onDelete) {
        CategoryField(known, cat, { cat = it }, editable = true)
        OutlinedTextField(
            value = words,
            onValueChange = { words = it },
            label = { Text(stringResource(R.string.rule_keywords)) },
            placeholder = { Text(stringResource(R.string.rule_keywords_hint)) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        )
        Text(stringResource(R.string.rule_applies), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge)
        Column(Modifier.selectableGroup()) {
            listOf(RuleDirection.OUT, RuleDirection.IN, RuleDirection.ALL).forEach { d ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = d == dir, onClick = { dir = d }, role = Role.RadioButton).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = d == dir, onClick = null)
                    Text(stringResource(d.label()), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Budgets

@Composable
internal fun BudgetDialog(
    category: String?,
    limit: Money,
    options: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, Money) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val fmt = rememberFmt()
    var cat by remember { mutableStateOf(category ?: options.firstOrNull().orEmpty()) }
    var text by remember { mutableStateOf(if (limit.cents > 0) fmt.plainAmount(limit) else "") }
    val value = positive(text)
    EditDialog(stringResource(R.string.budget_dialog_title), cat.isNotBlank() && value != null, { value?.let { onSave(cat, it) } }, onDismiss, onDelete) {
        CategoryField(options, cat, { cat = it }, editable = false)
        AmountField(stringResource(R.string.budget_limit), text, { text = it })
    }
}

// ------------------------------------------------------------------ Sparziele

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalDialog(
    initial: Goal?,
    accounts: List<Account>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Goal) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val fmt = rememberFmt()
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var target by remember { mutableStateOf(initial?.target?.let(fmt::plainAmount).orEmpty()) }
    var saved by remember { mutableStateOf(initial?.saved?.takeIf { it.cents != 0L }?.let(fmt::plainAmount).orEmpty()) }
    var accountId by remember { mutableStateOf(initial?.accountId?.takeIf { id -> accounts.any { it.id == id } }) }
    var deadline by remember { mutableStateOf(initial?.deadline) }
    var picking by remember { mutableStateOf(false) }
    var accountsOpen by remember { mutableStateOf(false) }

    val targetValue = positive(target)
    val savedValue = if (saved.isBlank()) Money.ZERO else parseAmount(saved)?.takeIf { it.cents >= 0 }
    val ok = name.isNotBlank() && targetValue != null && (accountId != null || savedValue != null)
    EditDialog(
        stringResource(R.string.goal_dialog_title), ok,
        {
            if (targetValue != null) {
                onSave(
                    Goal(
                        name.trim().take(PlanningCodec.MAX_GOAL_NAME_LENGTH), targetValue,
                        saved = if (accountId == null) savedValue ?: Money.ZERO else Money.ZERO,
                        accountId = accountId, deadline = deadline,
                    ),
                )
            }
        },
        onDismiss, onDelete,
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(PlanningCodec.MAX_GOAL_NAME_LENGTH) },
            label = { Text(stringResource(R.string.goal_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        )
        AmountField(stringResource(R.string.goal_target), target, { target = it })

        val manual = stringResource(R.string.goal_manual)
        val accountLabel = accounts.firstOrNull { it.id == accountId }?.label ?: manual
        ExposedDropdownMenuBox(expanded = accountsOpen, onExpandedChange = { accountsOpen = it }) {
            OutlinedTextField(
                value = accountLabel,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text(stringResource(R.string.goal_account)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountsOpen) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = accountsOpen, onDismissRequest = { accountsOpen = false }) {
                DropdownMenuItem(text = { Text(manual) }, onClick = { accountId = null; accountsOpen = false })
                accounts.forEach { a ->
                    DropdownMenuItem(text = { Text(a.label) }, onClick = { accountId = a.id; accountsOpen = false })
                }
            }
        }
        if (accountId == null) AmountField(stringResource(R.string.goal_saved), saved, { saved = it }, allowZero = true)

        Text(stringResource(R.string.goal_deadline), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { picking = true }) {
                Text(deadline?.let(fmt::date) ?: stringResource(R.string.goal_deadline_pick))
            }
            if (deadline != null) TextButton(onClick = { deadline = null }) { Text(stringResource(R.string.goal_deadline_none)) }
        }
    }

    if (picking) {
        val start = deadline ?: LocalDate(today.year + 1, today.month, 1)
        val state = rememberDatePickerState(initialSelectedDateMillis = start.toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { deadline = fromUtcMillis(it) }
                    picking = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) {
            DatePicker(state)
        }
    }
}

private fun LocalDate.toUtcMillis(): Long =
    java.time.LocalDate.of(year, month.ordinal + 1, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun fromUtcMillis(millis: Long): LocalDate =
    java.time.Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().let { LocalDate(it.year, it.monthValue, it.dayOfMonth) }
