package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** Zeiträume zum Filtern der Umsätze (Auswahl wie `PRESETS` in der Finance Console). */
enum class Period { ALL, DAYS_30, DAYS_90, MONTHS_12, THIS_MONTH, LAST_MONTH, THIS_YEAR, LAST_YEAR }

/** Erster und letzter Tag des Zeitraums (jeweils einschließlich); null bei [Period.ALL]. */
fun Period.range(today: LocalDate): ClosedRange<LocalDate>? {
    val month = today.monthStart()
    return when (this) {
        Period.ALL -> null
        Period.DAYS_30 -> today.minus(30, DateTimeUnit.DAY)..today
        Period.DAYS_90 -> today.minus(90, DateTimeUnit.DAY)..today
        Period.MONTHS_12 -> today.minus(365, DateTimeUnit.DAY)..today
        Period.THIS_MONTH -> month..today
        Period.LAST_MONTH -> month.minus(1, DateTimeUnit.MONTH)..month.minus(1, DateTimeUnit.DAY)
        Period.THIS_YEAR -> LocalDate(today.year, 1, 1)..today
        Period.LAST_YEAR -> LocalDate(today.year - 1, 1, 1)..LocalDate(today.year - 1, 12, 31)
    }
}

/** Ein- oder Ausgänge. */
enum class Direction { IN, OUT }

/**
 * Filter der Umsatzliste. Alle Angaben sind optional und werden kombiniert.
 * [text] sucht in Gegenpartei, Verwendungszweck, Umsatzart, IBAN, Betrag und Kategorie.
 */
data class TxQuery(
    val text: String = "",
    val period: Period = Period.ALL,
    val accountId: String? = null,
    val category: String? = null,
    val direction: Direction? = null,
) {
    val isEmpty: Boolean get() = text.isBlank() && period == Period.ALL && accountId == null && category == null && direction == null
}

/** Summen einer Auswahl von Umsätzen. */
data class TxTotals(val count: Int, val income: Money, val expenses: Money) {
    val balance: Money get() = income + expenses
}

fun totals(txs: List<Transaction>): TxTotals {
    var inc = 0L
    var out = 0L
    for (t in txs) if (t.amount.isNegative) out += t.amount.cents else inc += t.amount.cents
    return TxTotals(txs.size, Money(inc), Money(out))
}

/**
 * Umsätze mit vorab berechneter Kategorie und Suchtext, damit das Filtern auch bei vielen tausend
 * Buchungen schnell bleibt. Einmal je Datenstand und Regeln im Hintergrund erstellen.
 */
class TxIndex(transactions: List<Transaction>, val categorizer: Categorizer) {
    /** [position]: Stelle in der Liste aller Umsätze; eindeutig und stabil je Datenstand (Schlüssel für Listen). */
    class Entry(val tx: Transaction, val category: String, val source: CategorySource, val position: Int, internal val text: String)

    val entries: List<Entry> = transactions.mapIndexed { i, t ->
        val c = categorizer.classify(t)
        Entry(t, c.cat, c.source, i, searchText(t, c.cat))
    }

    /** Vorkommende Kategorien mit Anzahl, häufigste zuerst. */
    val categories: List<Pair<String, Int>> =
        entries.groupingBy { it.category }.eachCount().entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }

    /**
     * Umsätze zum Filter [q], Reihenfolge wie geliefert. [labels] ergänzt den Suchtext um übersetzte
     * Kategorienamen (Schlüssel = Kategorie wie im Kern, Wert = Anzeigename).
     */
    fun filter(q: TxQuery, today: LocalDate, labels: Map<String, String> = emptyMap()): List<Entry> {
        val range = q.period.range(today)
        val words = q.text.lowercase().split(' ').map { it.trim() }.filter { it.isNotEmpty() }
        val labelText = labels.mapValues { it.value.lowercase() }
        return entries.filter { e ->
            val t = e.tx
            if (q.accountId != null && t.accountId != q.accountId) return@filter false
            if (q.category != null && e.category != q.category) return@filter false
            if (q.direction == Direction.IN && t.amount.isNegative) return@filter false
            if (q.direction == Direction.OUT && !t.amount.isNegative) return@filter false
            // Vorgemerkte Umsätze gehören zum laufenden Zeitraum
            if (range != null && !t.pending && t.bookingDate !in range) return@filter false
            if (range != null && t.pending && today !in range) return@filter false
            words.all { w -> e.text.contains(w) || labelText[e.category]?.contains(w) == true }
        }
    }

    private fun searchText(t: Transaction, cat: String): String {
        val abs = kotlin.math.abs(t.amount.cents)
        val amount = "${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
        return listOf(t.counterparty, t.purpose, t.typeText, t.counterpartyIban, cat, amount, amount.replace('.', ','))
            .joinToString(" ").lowercase()
    }
}
