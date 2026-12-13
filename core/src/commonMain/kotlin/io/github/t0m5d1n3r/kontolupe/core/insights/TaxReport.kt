package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import kotlinx.datetime.LocalDate

/** Steuer-Einstellungen (wie `settings.tax` in der Finance Console). */
data class TaxSettings(
    /** Freistellungsauftrag bei comdirect. */
    val fsa: Money = DEFAULT_FSA,
    /** Basiszins für die Vorabpauschale in Prozent je Jahr. */
    val basiszins: Map<Int, Double> = emptyMap(),
    /** Eigene Angaben zur Lebenssituation; fehlende Schlüssel nimmt die App aus den Bankdaten. */
    val profile: Map<String, Boolean> = emptyMap(),
    /** Stand der Beleg-Checkliste je Steuerjahr. */
    val check: Map<Int, Map<String, CheckState>> = emptyMap(),
) {
    /** Basiszins des Jahres, sonst des Vorjahres, sonst [DEFAULT_BASISZINS]. */
    fun basiszinsFor(year: Int): Double = basiszins[year] ?: basiszins[year - 1] ?: DEFAULT_BASISZINS
}

/** Eigene Zuordnung im Depot (Region/Branche je Position) und Zielverteilung nach Region in Prozent. */
data class DepotSettings(
    val meta: Map<String, PositionMeta> = emptyMap(),
    val targets: Map<String, Double> = emptyMap(),
)

/** Steuer-Übersicht eines Jahres: Bereiche, Checkliste, Kapitalerträge und Freistellungsauftrag. */
class TaxReport(val snapshot: Snapshot, val settings: PlanningSettings, val year: Int) {
    val categorizer = Categorizer(settings.effectiveRules, snapshot.accounts.map { it.iban })
    val groups: List<TaxGroupResult> = taxSummary(snapshot.transactions, year, categorizer)

    /** Profil: Vorschlag aus den Bankdaten, überschrieben von eigenen Angaben. */
    val profile: Map<String, Boolean> = suggestProfile(groups) + settings.tax.profile
    val checklist: ChecklistStatus = checklistStatus(groups, profile, settings.tax.check[year].orEmpty())
    val fsa: FsaStatus = fsaStatus(snapshot.transactions, categorizer, year, settings.tax.fsa)

    /** Ältester geladener Buchungstag; liegt er nach dem 1. Januar, fehlen Zahlungen vom Jahresanfang. */
    val loadedFrom: LocalDate? = snapshot.transactions.filter { !it.pending }.minOfOrNull { it.bookingDate }
    val incomplete: Boolean get() = loadedFrom == null || loadedFrom > LocalDate(year, 1, 1)

    /** Alle steuerlich zugeordneten Zahlungen mit Bereich, für CSV und PDF (nach Bereich, dann Datum). */
    val rows: List<Pair<TaxGroupResult, Transaction>> = groups.flatMap { g -> g.items.sortedBy { it.bookingDate }.map { g to it } }

    /** Dieselbe Tabelle wie `Zahlungen_<Jahr>.csv` im Steuer-Paket der Finance Console (deutsch, Excel). */
    fun csv(): String = taxCsv(rows, categorizer)

    companion object {
        /** Steuerjahre mit Umsätzen, neueste zuerst; mindestens das aktuelle Jahr. */
        fun years(snapshot: Snapshot, today: LocalDate): List<Int> =
            (snapshot.transactions.map { it.bookingDate.year } + today.year).distinct().sortedDescending()

        /** Vorauswahl wie in der Finance Console: bis September das Vorjahr, danach das laufende Jahr. */
        fun defaultYear(today: LocalDate): Int = if (today.month.ordinal < 9) today.year - 1 else today.year
    }
}

/** Depot-Auswertungen zu einem Datenstand (Erträge, Freistellungsauftrag, Vorabpauschale, Kosten, Aufteilung). */
class DepotReport(val snapshot: Snapshot, val settings: PlanningSettings, val today: LocalDate) {
    val categorizer = Categorizer(settings.effectiveRules, snapshot.accounts.map { it.iban })
    val year: Int = today.year
    val dividends: DividendCalendar = dividendCalendar(snapshot.transactions, categorizer, today)
    val fsa: FsaStatus = fsaStatus(snapshot.transactions, categorizer, year, settings.tax.fsa)
    val basiszins: Double = settings.tax.basiszinsFor(year)
    val vorab: Vorabpauschale = vorabpauschale(snapshot.positions, basiszins, fsa.rest.cents / 100.0)
    val costs: CostSummary = costSummary(snapshot.transactions, categorizer, year)
    val allocation: Allocation = allocation(snapshot.positions, settings.depot.meta, settings.depot.targets)
}

// ---------------- CSV ----------------

/** Spalten wie im Steuer-Paket der Finance Console; Notiz und Tags gibt es in der App nicht (leer). */
fun taxCsv(rows: List<Pair<TaxGroupResult, Transaction>>, categorizer: Categorizer): String {
    val header = listOf("Bereich", "Buchungstag", "Betrag", "Gegenpartei", "IBAN", "Verwendungszweck", "Kategorie", "Notiz", "Tags")
    val lines = mutableListOf(header.joinToString(";") { csvCell(it) })
    for ((g, t) in rows) {
        lines += listOf(
            csvCell(g.group.label), csvCell(t.bookingDate.toString()), csvNumber(t.amount),
            csvCell(t.counterparty), csvCell(t.counterpartyIban), csvCell(t.purpose),
            csvCell(categorizer.categorize(t)), "", "",
        ).joinToString(";")
    }
    return "﻿" + lines.joinToString("\r\n") + "\r\n"
}

private val FORMULA_START = Regex("""^[=+\-@\t\r]""")
private val NEEDS_QUOTES = Regex("""["\n\r;,]""")

/** Textzelle wie `toCsv` (Format „de“) der Finance Console, mit Schutz vor Formeln in Excel. */
fun csvCell(v: String): String {
    var s = v
    if (FORMULA_START.containsMatchIn(s)) s = "'$s"
    return if (NEEDS_QUOTES.containsMatchIn(s)) "\"" + s.replace("\"", "\"\"") + "\"" else s
}

/** Zahl wie `String(Number(x))` in JavaScript mit Dezimalkomma, z. B. -186,4 oder 3500. */
fun csvNumber(m: Money): String {
    val abs = kotlin.math.abs(m.cents)
    val whole = abs / 100
    val frac = (abs % 100).toString().padStart(2, '0').trimEnd('0')
    val s = if (frac.isEmpty()) whole.toString() else "$whole,$frac"
    return if (m.cents < 0) "-$s" else s
}
