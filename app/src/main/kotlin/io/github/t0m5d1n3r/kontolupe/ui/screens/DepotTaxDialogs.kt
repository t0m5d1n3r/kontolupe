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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import io.github.t0m5d1n3r.kontolupe.core.insights.AllocationRow
import io.github.t0m5d1n3r.kontolupe.core.insights.PositionMeta
import io.github.t0m5d1n3r.kontolupe.core.insights.Regions
import io.github.t0m5d1n3r.kontolupe.core.insights.autoRegion
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.storage.PlanningCodec
import io.github.t0m5d1n3r.kontolupe.ui.parseAmount
import io.github.t0m5d1n3r.kontolupe.ui.parseNumber
import io.github.t0m5d1n3r.kontolupe.ui.rememberFmt
import io.github.t0m5d1n3r.kontolupe.ui.webText

@Composable
private fun SaveDialog(title: String, canSave: Boolean, onSave: () -> Unit, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { content() } },
        confirmButton = { TextButton(onClick = onSave, enabled = canSave) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun NumberField(label: String, text: String, onText: (String) -> Unit, invalid: Boolean) {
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

// ------------------------------------------------------------------ Zielverteilung

/** Zielanteile je Region in Prozent; leere Felder = kein Ziel. */
@Composable
internal fun TargetsDialog(targets: Map<String, Double>, onDismiss: () -> Unit, onSave: (Map<String, Double>) -> Unit) {
    val fmt = rememberFmt()
    val texts = remember { mutableStateMapOf<String, String>().apply { Regions.ALL.forEach { put(it, targets[it]?.let(fmt::plainNumber).orEmpty()) } } }
    fun value(region: String): Double? = texts[region].orEmpty().takeIf { it.isNotBlank() }?.let(::parseNumber)
    val invalid = Regions.ALL.filter { r -> texts[r].orEmpty().isNotBlank() && value(r).let { it == null || it < 0 || it > 100 } }.toSet()
    val sum = Regions.ALL.sumOf { value(it)?.coerceIn(0.0, 100.0) ?: 0.0 }
    SaveDialog(
        stringResource(R.string.alloc_targets_title),
        canSave = invalid.isEmpty(),
        onSave = { onSave(Regions.ALL.mapNotNull { r -> value(r)?.takeIf { it > 0 && it <= 100 }?.let { r to it } }.toMap(LinkedHashMap())) },
        onDismiss = onDismiss,
    ) {
        Regions.ALL.forEach { region ->
            NumberField(webText(region) + " – " + stringResource(R.string.alloc_target_label), texts[region].orEmpty(), { texts[region] = it }, region in invalid)
        }
        Text(stringResource(R.string.alloc_targets_sum, fmt.number(sum, 1)), style = MaterialTheme.typography.bodySmall)
    }
}

// ------------------------------------------------------------------ Region und Branche einer Position

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PositionMetaDialog(row: AllocationRow, current: PositionMeta?, onDismiss: () -> Unit, onSave: (PositionMeta?) -> Unit) {
    var region by remember { mutableStateOf(current?.region.orEmpty()) }
    var sector by remember { mutableStateOf(current?.sector.orEmpty()) }
    var expanded by remember { mutableStateOf(false) }
    val auto = autoRegion(row.position)
    SaveDialog(row.position.name, canSave = true, onSave = {
        val meta = PositionMeta(region = region, sector = sector.trim().take(PlanningCodec.MAX_SECTOR_LENGTH))
        onSave(meta.takeIf { it.region.isNotEmpty() || it.sector.isNotEmpty() })
    }, onDismiss = onDismiss) {
        Text(stringResource(R.string.alloc_region), style = MaterialTheme.typography.titleSmall)
        Column(Modifier.selectableGroup()) {
            (listOf("") + Regions.ALL).forEach { r ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = region == r, onClick = { region = r }, role = Role.RadioButton).padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = region == r, onClick = null)
                    Text(if (r.isEmpty()) stringResource(R.string.alloc_auto, webText(auto)) else webText(r), Modifier.padding(start = 8.dp))
                }
            }
        }
        val suggestions = Regions.SECTORS.filter { sector.isBlank() || webText(it).contains(sector, ignoreCase = true) || it.contains(sector, ignoreCase = true) }
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = sectorLabel(sector),
                onValueChange = { sector = it; expanded = true },
                singleLine = true,
                label = { Text(stringResource(R.string.alloc_sector)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
            )
            if (suggestions.isNotEmpty()) {
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    suggestions.forEach { s ->
                        DropdownMenuItem(text = { Text(webText(s)) }, onClick = { sector = s; expanded = false })
                    }
                }
            }
        }
    }
}

/** Vorgeschlagene Branchen werden übersetzt angezeigt, gespeichert bleibt der deutsche Schlüssel. */
@Composable
private fun sectorLabel(sector: String): String = if (sector in Regions.SECTORS) webText(sector) else sector

// ------------------------------------------------------------------ Steuer-Einstellungen

/** Freistellungsauftrag (gilt für alle Jahre) und Basiszins des gewählten Jahres. */
@Composable
internal fun TaxSettingsDialog(year: Int, fsa: Money, basiszins: Double, onDismiss: () -> Unit, onSave: (Money, Double) -> Unit) {
    val fmt = rememberFmt()
    var fsaText by remember { mutableStateOf(fmt.plainAmount(fsa)) }
    var bzText by remember { mutableStateOf(fmt.plainNumber(basiszins)) }
    val fsaValue = parseAmount(fsaText)?.takeIf { it.cents in 0..PlanningCodec.MAX_FSA_CENTS }
    val bzValue = parseNumber(bzText)?.takeIf { it in 0.0..10.0 }
    SaveDialog(
        stringResource(R.string.tax_settings),
        canSave = fsaValue != null && bzValue != null,
        onSave = { if (fsaValue != null && bzValue != null) onSave(fsaValue, bzValue) },
        onDismiss = onDismiss,
    ) {
        NumberField(stringResource(R.string.tax_fsa_label), fsaText, { fsaText = it }, fsaText.isNotBlank() && fsaValue == null)
        NumberField(stringResource(R.string.tax_basiszins_label, year.toString()), bzText, { bzText = it }, bzText.isNotBlank() && bzValue == null)
        Text(stringResource(R.string.tax_basiszins_text), style = MaterialTheme.typography.bodySmall)
    }
}
