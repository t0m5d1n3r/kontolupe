package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Account
import io.github.t0m5d1n3r.kontolupe.core.model.Position
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction

/*
 * Export als CSV für Excel (deutsch: Semikolon, Dezimalkomma, BOM), Spalten wie die Exporte der Finance Console
 * (`COLS.accountTx`, `COLS.positions` in shared.mjs), soweit die App die Angaben hat. Die Spaltennamen bleiben
 * deutsch wie in der Web-App, damit Vorlagen und Steuerprogramme beide Dateien gleich lesen.
 */

private fun csv(header: List<String>, rows: List<List<String>>): String {
    val lines = ArrayList<String>(rows.size + 1)
    lines += header.joinToString(";") { csvCell(it) }
    rows.forEach { lines += it.joinToString(";") }
    return "﻿" + lines.joinToString("\r\n") + "\r\n"
}

/** Kontoumsätze mit Konto und Kategorie. [categoryOf] liefert die Kategorie (z. B. aus einem [TxIndex]). */
fun transactionsCsv(txs: List<Transaction>, accounts: List<Account>, categoryOf: (Transaction) -> String): String {
    val byId = accounts.associateBy { it.id }
    val header = listOf(
        "Konto", "IBAN Konto", "Buchungstag", "Status", "Betrag", "Währung", "Gegenpartei", "IBAN Gegenpartei",
        "Verwendungszweck", "Umsatzart", "Kategorie", "Referenz", "Gläubiger-ID", "Mandatsreferenz",
    )
    val rows = txs.map { t ->
        val a = byId[t.accountId]
        listOf(
            csvCell(a?.label ?: t.accountId), csvCell(a?.iban.orEmpty()),
            if (t.pending) "" else csvCell(t.bookingDate.toString()),
            csvCell(if (t.pending) "vorgemerkt" else "gebucht"),
            csvNumber(t.amount), csvCell(t.amount.currency),
            csvCell(t.counterparty), csvCell(t.counterpartyIban), csvCell(t.purpose),
            csvCell(t.typeText.ifEmpty { t.typeKey }), csvCell(categoryOf(t)), csvCell(t.reference),
            csvCell(t.creditorId), csvCell(t.mandateId),
        )
    }
    return csv(header, rows)
}

/** Depotbestand (Stand des letzten Abrufs). */
fun positionsCsv(positions: List<Position>): String {
    val header = listOf(
        "Wertpapier", "WKN", "ISIN", "Art", "Stück", "Kurs", "Einstandswert", "Aktueller Wert", "G/V absolut", "Vortag absolut", "Währung",
    )
    val rows = positions.map { p ->
        listOf(
            csvCell(p.name), csvCell(p.wkn), csvCell(p.isin), csvCell(p.typeText),
            quantityNumber(p.quantityMilli), p.price?.let(::csvNumber).orEmpty(),
            csvNumber(p.purchaseValue), csvNumber(p.currentValue), csvNumber(p.profitLoss), csvNumber(p.changeToday),
            csvCell(p.currentValue.currency),
        )
    }
    return csv(header, rows)
}

/** Stückzahl (in Tausendsteln) wie `String(Number(x))` mit Dezimalkomma, z. B. 120 oder 0,5. */
internal fun quantityNumber(milli: Long): String {
    val abs = kotlin.math.abs(milli)
    val frac = (abs % 1000).toString().padStart(3, '0').trimEnd('0')
    val s = if (frac.isEmpty()) (abs / 1000).toString() else "${abs / 1000},$frac"
    return if (milli < 0) "-$s" else s
}
