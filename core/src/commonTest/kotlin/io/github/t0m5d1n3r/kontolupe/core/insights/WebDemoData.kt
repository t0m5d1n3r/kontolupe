package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Account
import io.github.t0m5d1n3r.kontolupe.core.model.AccountType
import io.github.t0m5d1n3r.kontolupe.core.model.InstrumentType
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Position
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.core.model.TransactionKind
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/**
 * Genaue Nachbildung von `makeData` aus der Finance Console (app/demo/data.mjs), damit die
 * Vergleichstests dieselben Eingaben bekommen wie test/automation.test.mjs.
 */
object WebDemoData {
    const val GIRO_IBAN = "DE00111122223333444455"
    const val TAGESGELD_IBAN = "DE00999988887777666655"

    fun accounts(): List<Account> = listOf(
        Account("ACC1", "1234567", GIRO_IBAN, AccountType.GIRO, "Girokonto", Money(420_050)),
        Account("ACC2", "7654321", TAGESGELD_IBAN, AccountType.TAGESGELD, "Tagesgeld PLUS", Money(800_000)),
    )

    /** Depotbestand wie `positions` in makeData. */
    fun positions(): List<Position> = listOf(
        Position("P1", "iShares Core MSCI World UCITS ETF", "IE00B4L5Y983", "A0RPWH", InstrumentType.ETF, 120_000, Money(1_150_000), Money(900_000), Money(3500), "ETF", Money(9583)),
        Position("P2", "iShares Core MSCI EM IMI UCITS ETF", "IE00BKM4GZ66", "A111X9", InstrumentType.ETF, 200_000, Money(300_000), Money(320_000), Money(-500), "ETF", Money(1500)),
        Position("P3", "SAP SE", "DE0007164600", "716460", InstrumentType.SHARE, 10_000, Money(180_000), Money(150_000), Money(1200), "SHARE", Money(18000)),
    )

    fun transactions(today: LocalDate): List<Transaction> {
        val tx = mutableListOf<Transaction>()
        var ref = 1
        fun add(
            d: LocalDate, cents: Long, name: String, info: String, iban: String = "", type: String = "TRANSFER",
            typeText: String = "Übertrag / Überweisung", mandate: String = "", creditor: String = "",
        ) {
            val kind = when (type) {
                "DIRECT_DEBIT" -> TransactionKind.DIRECT_DEBIT
                "CARD" -> TransactionKind.CARD
                else -> TransactionKind.TRANSFER
            }
            tx += Transaction(
                "R${ref++}", "ACC1", d, Money(cents), name, info, kind,
                counterpartyIban = iban, typeText = typeText, typeKey = type, mandateId = mandate, creditorId = creditor,
            )
        }
        val first = LocalDate(today.year, today.month, 1)
        for (i in 13 downTo 0) {
            val base = first.minus(i, DateTimeUnit.MONTH)
            val ym = "${base.year}-${(base.month.ordinal + 1).toString().padStart(2, '0')}"
            fun day(n: Int): LocalDate? = LocalDate(base.year, base.month, n).takeIf { it <= today }
            day(1)?.let { add(it, 350000, "Arbeitgeber GmbH", "Gehalt $ym", iban = "DE11") }
            day(2)?.let { add(it, -120000, "Hausverwaltung Schmidt", "Miete Wohnung", "DE22", "DIRECT_DEBIT", "Lastschrift", "M1", "DE98ZZZ0001") }
            day(5)?.let { add(it, if (i <= 1) -1399 else -1299, "Netflix International B.V.", "Netflix Abo", "NL33", "DIRECT_DEBIT", "Lastschrift", "M2", "NL98ZZZ0002") }
            day(7)?.let { add(it, -1099, "Spotify AB", "Spotify Premium", "SE44", "DIRECT_DEBIT", "Lastschrift", "M3", "SE98ZZZ0003") }
            for (n in listOf(3, 10, 17, 24)) day(n)?.let { add(it, -(6000L + n * 100), "REWE Markt GmbH", "REWE SAGT DANKE", type = "CARD", typeText = "Kartenverfügung") }
            day(12)?.let { add(it, -25000, "Kita Sonnenschein e.V.", "Elternbeitrag Kita", iban = "DE55") }
            if (i % 3 == 0) day(20)?.let { add(it, 4550, "comdirect bank AG", "Dividendengutschrift iShares Core MSCI World WKN A0RPWH", typeText = "Kupon/Dividende") }
            if (i == 5) day(15)?.let { add(it, -145000, "Elektro Meier GmbH", "Rechnung 2025-118 Elektroinstallation", iban = "DE66") }
            if (i == 3) day(16)?.let { add(it, -10000, "UNICEF", "Spende Weihnachten", iban = "DE77") }
            if (i == 2) day(18)?.let { add(it, -85000, "Finanzamt Musterstadt", "Einkommensteuer Vorauszahlung", iban = "DE88") }
            if (i == 4) day(19)?.let {
                add(it, -18640, "Hausverwaltung Schmidt", "Nebenkostenabrechnung 2025 Nachzahlung", iban = "DE22")
                add(it, -21050, "Techniker Krankenkasse", "Beitrag freiwillige Versicherung", iban = "DE31")
                add(it, 145000, "Landeskreditbank Elterngeldstelle", "Elterngeld Bewilligung", iban = "DE32")
                add(it, -5800, "DB Vertrieb GmbH", "Deutschlandticket Abo", iban = "DE33")
                add(it, -89900, "MediaMarkt", "Unterhaltungselektronik Fernseher", iban = "DE34")
                add(it, -50000, "Bitpanda GmbH", "Einzahlung", iban = "AT35")
                add(it, -32000, "Freie Waldorfschule Musterstadt", "Schulgeld Mai", iban = "DE36")
                add(it, -65000, "Max Mustermann", "Unterhalt Mai", iban = "DE37")
            }
            day(28)?.let { add(it, -490, "comdirect bank AG", "Kontoführungsentgelt", typeText = "Abschluss") }
        }
        val r1 = today.minus(10, DateTimeUnit.DAY)
        val r2 = today.minus(9, DateTimeUnit.DAY)
        add(r1, -2990, "FitX Deutschland GmbH", "Mitgliedsbeitrag", "DE99", "DIRECT_DEBIT", "Lastschrift", "M9", "DE98ZZZ0099")
        add(r1, -7900, "Stadtwerke Muster", "Abschlag Strom", "DE12", "DIRECT_DEBIT", "Lastschrift", "M8", "DE98ZZZ0088")
        add(r2, -7900, "Stadtwerke Muster", "Abschlag Strom", "DE12", "DIRECT_DEBIT", "Lastschrift", "M8", "DE98ZZZ0088")
        // wie in JavaScript: stabil absteigend nach Buchungstag
        return tx.sortedByDescending { it.bookingDate }
    }
}
