package io.github.t0m5d1n3r.kontolupe.core.demo

import io.github.t0m5d1n3r.kontolupe.core.model.Account
import io.github.t0m5d1n3r.kontolupe.core.model.AccountType
import io.github.t0m5d1n3r.kontolupe.core.model.InstrumentType
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Position
import io.github.t0m5d1n3r.kontolupe.core.model.PostboxDocument
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.core.model.TransactionKind
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Erfundene Beispieldaten für den Demo-Modus, Screenshots und Tests.
 * Angelehnt an die Demo-Daten der Finance Console (app/demo/data.mjs).
 * Alle Namen, Konten und IBANs sind ausgedacht.
 */
object DemoData {
    const val GIRO = "ACC1"
    const val TAGESGELD = "ACC2"

    fun snapshot(today: LocalDate): Snapshot =
        Snapshot(accounts = accounts(), positions = positions(), transactions = transactions(today))

    fun accounts(): List<Account> = listOf(
        Account(GIRO, "1234567", "DE00111122223333444455", AccountType.GIRO, "Girokonto", Money.euros(4200, 50)),
        Account(TAGESGELD, "7654321", "DE00999988887777666655", AccountType.TAGESGELD, "Tagesgeld PLUS", Money.euros(8000)),
    )

    fun positions(): List<Position> = listOf(
        Position("P1", "iShares Core MSCI World UCITS ETF", "IE00B4L5Y983", "A0RPWH", InstrumentType.ETF,
            120_000, Money.euros(11500), Money.euros(9000), Money.euros(35), "ETF", Money(9583)),
        Position("P2", "iShares Core MSCI EM IMI UCITS ETF", "IE00BKM4GZ66", "A111X9", InstrumentType.ETF,
            200_000, Money.euros(3000), Money.euros(3200), Money.euros(-5), "ETF", Money.euros(15)),
        Position("P3", "SAP SE", "DE0007164600", "716460", InstrumentType.SHARE,
            10_000, Money.euros(1800), Money.euros(1500), Money.euros(12), "SHARE", Money.euros(180)),
    )

    /** Postbox-Dokumente (nur die Liste; Inhalte erzeugt die App bzw. die Testbank). Neueste zuerst. */
    fun documents(today: LocalDate): List<PostboxDocument> {
        val y = today.year
        fun d(id: String, name: String, date: LocalDate, ad: Boolean = false, unread: Boolean = false) =
            PostboxDocument(id, name, date, "application/pdf", ad, unread).takeIf { date <= today }
        return listOfNotNull(
            d("D1", "Finanzreport Nr. 11 per 01.11.$y", LocalDate(y, 11, 2), unread = true),
            d("D3", "Werbung: Neue Konditionen", LocalDate(y, 10, 1), ad = true),
            d("D2", "Dividendengutschrift iShares Core MSCI World", LocalDate(y, 9, 20)),
            d("D6", "Dividendengutschrift iShares Core MSCI World", LocalDate(y, 6, 20)),
            d("D5", "Wertpapierabrechnung Kauf SAP SE", LocalDate(y, 3, 10)),
            d("D7", "Ex-post-Kosteninformation ${y - 1}", LocalDate(y, 3, 2)),
            d("D4", "Jahressteuerbescheinigung ${y - 1}", LocalDate(y, 2, 15)),
            d("D8", "Steuerliche Mitteilung Vorabpauschale ${y - 1}", LocalDate(y, 1, 6)),
            d("D9", "Dividendengutschrift iShares Core MSCI World", LocalDate(y - 1, 12, 20)),
        ).sortedByDescending { it.created }
    }

    /** Umsätze der letzten 14 Monate bis einschließlich [today], neueste zuerst. */
    fun transactions(today: LocalDate): List<Transaction> {
        val tx = mutableListOf<Transaction>()
        var ref = 1
        // Umsatzart, IBAN, Mandat und Gläubiger-ID wie in der Finance Console, damit Radar und Kategorien greifen
        fun add(
            date: LocalDate?, amount: Money, who: String, purpose: String, kind: TransactionKind = TransactionKind.TRANSFER,
            iban: String = "", mandate: String = "", creditor: String = "",
        ) {
            if (date == null || date > today) return
            val (typeText, typeKey) = when (kind) {
                TransactionKind.DIRECT_DEBIT -> "Lastschrift" to "DIRECT_DEBIT"
                TransactionKind.CARD -> "Kartenverfügung" to "CARD"
                TransactionKind.DIVIDEND -> "Kupon/Dividende" to "TRANSFER"
                TransactionKind.FEE -> "Abschluss" to "TRANSFER"
                TransactionKind.TRANSFER -> "Übertrag / Überweisung" to "TRANSFER"
            }
            tx += Transaction(
                "R${ref++}", GIRO, date, amount, who, purpose, kind,
                counterpartyIban = iban, typeText = typeText, typeKey = typeKey, mandateId = mandate, creditorId = creditor,
            )
        }

        val firstOfThisMonth = LocalDate(today.year, today.month, 1)
        for (i in 13 downTo 0) {
            val base = firstOfThisMonth.minus(i, DateTimeUnit.MONTH)
            fun day(n: Int): LocalDate = LocalDate(base.year, base.month, n)

            add(day(1), Money.euros(3500), "Arbeitgeber GmbH", "Gehalt", iban = "DE11")
            add(day(2), Money.euros(-1200), "Hausverwaltung Schmidt", "Miete Wohnung", TransactionKind.DIRECT_DEBIT, "DE22", "M1", "DE98ZZZ0001")
            add(day(5), if (i <= 1) Money.euros(-13, -99) else Money.euros(-12, -99),
                "Netflix International B.V.", "Netflix Abo", TransactionKind.DIRECT_DEBIT, "NL33", "M2", "NL98ZZZ0002")
            add(day(7), Money.euros(-10, -99), "Spotify AB", "Spotify Premium", TransactionKind.DIRECT_DEBIT, "SE44", "M3", "SE98ZZZ0003")
            for (n in listOf(3, 10, 17, 24)) {
                add(day(n), Money.euros(-(60L + n)), "REWE Markt GmbH", "REWE SAGT DANKE", TransactionKind.CARD)
            }
            add(day(12), Money.euros(-250), "Kita Sonnenschein e.V.", "Elternbeitrag Kita", iban = "DE55")
            if (i % 3 == 0) {
                add(day(20), Money.euros(45, 50), "Depot", "Dividende iShares Core MSCI World", TransactionKind.DIVIDEND)
            }
            // Einzelne steuerlich interessante Zahlungen wie in der Finance Console (Steuer-Übersicht, Checkliste)
            if (i == 5) add(day(15), Money.euros(-1450), "Elektro Meier GmbH", "Rechnung 2025-118 Elektroinstallation", iban = "DE66")
            if (i == 3) add(day(16), Money.euros(-100), "UNICEF", "Spende Weihnachten", iban = "DE77")
            if (i == 2) add(day(18), Money.euros(-850), "Finanzamt Musterstadt", "Einkommensteuer Vorauszahlung", iban = "DE88")
            if (i == 4) {
                add(day(19), Money.euros(-186, -40), "Hausverwaltung Schmidt", "Nebenkostenabrechnung Nachzahlung")
                add(day(19), Money.euros(-210, -50), "Techniker Krankenkasse", "Beitrag freiwillige Versicherung", iban = "DE31")
                add(day(19), Money.euros(1450), "Landeskreditbank Elterngeldstelle", "Elterngeld Bewilligung", iban = "DE32")
                add(day(19), Money.euros(-58), "DB Vertrieb GmbH", "Deutschlandticket Abo", iban = "DE33")
                add(day(19), Money.euros(-500), "Bitpanda GmbH", "Einzahlung", iban = "AT35")
                add(day(19), Money.euros(-320), "Freie Waldorfschule Musterstadt", "Schulgeld", iban = "DE36")
            }
            add(day(28), Money.euros(-4, -90), "Bank", "Kontoführungsentgelt", TransactionKind.FEE)
        }

        // Kürzlich: neue Lastschrift und eine doppelte Abbuchung (für die Radar-Hinweise)
        val r1 = today.minus(10, DateTimeUnit.DAY)
        val r2 = r1.plus(1, DateTimeUnit.DAY)
        add(r1, Money.euros(-29, -90), "FitX Deutschland GmbH", "Mitgliedsbeitrag", TransactionKind.DIRECT_DEBIT, "DE99", "M9", "DE98ZZZ0099")
        add(r1, Money.euros(-79), "Stadtwerke Muster", "Abschlag Strom", TransactionKind.DIRECT_DEBIT, "DE12", "M8", "DE98ZZZ0088")
        add(r2, Money.euros(-79), "Stadtwerke Muster", "Abschlag Strom", TransactionKind.DIRECT_DEBIT, "DE12", "M8", "DE98ZZZ0088")

        return tx.sortedWith(compareByDescending<Transaction> { it.bookingDate }.thenByDescending { it.reference.drop(1).toInt() })
    }
}
