package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.core.model.TransactionKind
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.measureTime

/** Etappe 4: Suchbegriff-Vorschlag, Regel aus einem Umsatz, Umsatzfilter und CSV-Export. */
class TransactionToolsTest {
    private val today = LocalDate(2026, 12, 11)
    private val tx = WebDemoData.transactions(today)

    private fun t(
        name: String, purpose: String, cents: Long, date: LocalDate = today, account: String = "ACC1",
        pending: Boolean = false, typeText: String = "", iban: String = "",
    ) = Transaction("X", account, date, Money(cents), name, purpose, TransactionKind.TRANSFER, pending = pending, typeText = typeText, counterpartyIban = iban)

    // ------------------------------------------------------------------ Suchbegriff (Vergleich mit der Web-App)

    @Test
    fun keywordsOfAllDemoTransactionsMatchWebApp() {
        val diff = tx.filter { suggestKeyword(it) != WebExpected.webKeywords[it.reference] }
            .map { "${it.reference} ${it.counterparty}: ${suggestKeyword(it)} statt ${WebExpected.webKeywords[it.reference]}" }
        assertEquals(emptyList(), diff)
    }

    @Test
    fun keywordCasesMatchWebApp() {
        val diff = WebExpected.webKeywordCases.mapNotNull { (name, purpose, expected) ->
            val k = suggestKeyword(t(name, purpose, -100))
            if (k == expected) null else "$name / $purpose: „$k“ statt „$expected“"
        }
        assertEquals(emptyList(), diff)
    }

    // ------------------------------------------------------------------ Regel aus einem Umsatz

    @Test
    fun newRuleComesFirst() {
        val existing = listOf(CategoryRule("Hobby", RuleDirection.OUT, "modellbau"))
        val r = addRuleWord(existing, "Abos & Medien", RuleDirection.OUT, " Netflix, Intl ")
        assertEquals(CategoryRule("Abos & Medien", RuleDirection.OUT, "netflix intl"), r.first())
        assertEquals(existing, r.drop(1))
    }

    @Test
    fun wordIsAddedToExistingRuleOfSameCategoryAndDirection() {
        val existing = listOf(
            CategoryRule("Hobby", RuleDirection.IN, "verkauf"),
            CategoryRule("Hobby", RuleDirection.OUT, "modellbau, "),
        )
        val r = addRuleWord(existing, "Hobby", RuleDirection.OUT, "Bastelladen")
        assertEquals(listOf(existing[0], CategoryRule("Hobby", RuleDirection.OUT, "modellbau, bastelladen")), r)
        // schon vorhanden: nichts ändern
        assertEquals(r, addRuleWord(r, "Hobby", RuleDirection.OUT, "BASTELLADEN"))
        // Regel für beide Richtungen nimmt den Begriff auch auf
        val both = listOf(CategoryRule("Geschenke", RuleDirection.ALL, "geschenk"))
        assertEquals(listOf(CategoryRule("Geschenke", RuleDirection.ALL, "geschenk, oma")), addRuleWord(both, "Geschenke", RuleDirection.IN, "oma"))
        // leere Angaben ändern nichts
        assertEquals(existing, addRuleWord(existing, "Hobby", RuleDirection.OUT, " , "))
        assertEquals(existing, addRuleWord(existing, " ", RuleDirection.OUT, "x"))
    }

    @Test
    fun ruleFromTransactionChangesItsCategory() {
        val netflix = tx.first { it.counterparty.startsWith("Netflix") }
        val rules = addRuleWord(emptyList(), "Unterhaltung", ruleDirection(netflix), suggestKeyword(netflix))
        val settings = PlanningSettings(rules = rules)
        assertEquals("Unterhaltung", Categorizer(settings.effectiveRules).categorize(netflix))
        assertEquals(RuleDirection.OUT, ruleDirection(netflix))
        assertTrue(Categorizer.ruleMatches(rules.first(), netflix))
        // Richtung zählt: dieselbe Regel trifft keine Gutschrift
        assertFalse(Categorizer.ruleMatches(rules.first(), netflix.copy(amount = Money(1399))))
        val matched = tx.count { Categorizer.ruleMatches(rules.first(), it) }
        assertEquals(tx.count { it.counterparty.startsWith("Netflix") }, matched)
    }

    // ------------------------------------------------------------------ Zeiträume und Filter

    @Test
    fun periodRanges() {
        val d = LocalDate(2026, 3, 15)
        assertEquals(LocalDate(2026, 2, 1)..LocalDate(2026, 2, 28), Period.LAST_MONTH.range(d))
        assertEquals(LocalDate(2026, 3, 1)..d, Period.THIS_MONTH.range(d))
        assertEquals(LocalDate(2026, 1, 1)..d, Period.THIS_YEAR.range(d))
        assertEquals(LocalDate(2025, 1, 1)..LocalDate(2025, 12, 31), Period.LAST_YEAR.range(d))
        assertEquals(LocalDate(2026, 2, 13)..d, Period.DAYS_30.range(d))
        assertEquals(null, Period.ALL.range(d))
        // Januar: Vormonat ist Dezember des Vorjahres
        assertEquals(LocalDate(2025, 12, 1)..LocalDate(2025, 12, 31), Period.LAST_MONTH.range(LocalDate(2026, 1, 5)))
    }

    @Test
    fun filterByTextAccountCategoryDirectionAndPeriod() {
        val list = listOf(
            t("REWE Markt GmbH", "REWE SAGT DANKE", -2345, typeText = "Kartenverfügung"),
            t("Netflix International B.V.", "Netflix Abo", -1399, today.minus(40, DateTimeUnit.DAY)),
            t("Arbeitgeber GmbH", "Gehalt", 350000, today.minus(10, DateTimeUnit.DAY), iban = "DE11"),
            t("Bäckerei Korn", "Kartenzahlung", -350, account = "ACC2", pending = true),
        )
        val index = TxIndex(list, Categorizer())
        fun names(q: TxQuery, labels: Map<String, String> = emptyMap()) = index.filter(q, today, labels).map { it.tx.counterparty }

        assertEquals(list.map { it.counterparty }, names(TxQuery()))
        assertEquals(listOf("REWE Markt GmbH"), names(TxQuery(text = "rewe")))
        assertEquals(listOf("REWE Markt GmbH"), names(TxQuery(text = "  Danke   REWE ")))
        assertEquals(listOf("Netflix International B.V."), names(TxQuery(text = "13,99")))
        assertEquals(listOf("Netflix International B.V."), names(TxQuery(text = "13.99")))
        assertEquals(listOf("Arbeitgeber GmbH"), names(TxQuery(text = "de11")))
        assertEquals(listOf("Bäckerei Korn"), names(TxQuery(accountId = "ACC2")))
        assertEquals(listOf("Arbeitgeber GmbH"), names(TxQuery(direction = Direction.IN)))
        assertEquals(3, names(TxQuery(direction = Direction.OUT)).size)
        // Bäckerei schätzt die Heuristik ebenfalls als Lebensmittel
        assertEquals(listOf("REWE Markt GmbH", "Bäckerei Korn"), names(TxQuery(category = "Lebensmittel & Drogerie")))
        // Zeitraum: Netflix liegt 40 Tage zurück; Vorgemerktes gehört zum laufenden Zeitraum
        assertEquals(listOf("REWE Markt GmbH", "Arbeitgeber GmbH", "Bäckerei Korn"), names(TxQuery(period = Period.DAYS_30)))
        assertEquals(listOf("Netflix International B.V."), names(TxQuery(period = Period.LAST_MONTH)))
        // übersetzte Kategorienamen sind durchsuchbar
        assertEquals(listOf("REWE Markt GmbH", "Bäckerei Korn"), names(TxQuery(text = "groceries"),mapOf("Lebensmittel & Drogerie" to "Groceries & drugstore")))
        assertTrue(TxQuery().isEmpty)
        assertFalse(TxQuery(text = "x").isEmpty)
    }

    @Test
    fun categoriesAndTotals() {
        val index = TxIndex(tx, Categorizer(ownIbans = listOf(WebDemoData.GIRO_IBAN, WebDemoData.TAGESGELD_IBAN)))
        val cats = index.categories.toMap()
        assertEquals(tx.size, cats.values.sum())
        assertEquals(WebExpected.webDemoCategories.values.groupingBy { it }.eachCount(), cats)
        // häufigste zuerst
        assertEquals(index.categories.map { it.second }.sortedDescending(), index.categories.map { it.second })

        val s = totals(tx)
        assertEquals(tx.size, s.count)
        assertEquals(tx.filter { !it.amount.isNegative }.sumOf { it.amount.cents }, s.income.cents)
        assertEquals(tx.filter { it.amount.isNegative }.sumOf { it.amount.cents }, s.expenses.cents)
        assertEquals(2081378L, s.balance.cents)
    }

    // ------------------------------------------------------------------ CSV

    @Test
    fun transactionsCsvForExcel() {
        val list = listOf(
            t("=Böse; Firma", "Zweck \"mit\" Anführungszeichen", -1234, typeText = "Lastschrift").copy(reference = "R9", mandateId = "M1", creditorId = "DE98"),
            t("Bäckerei", "Brötchen", -350, account = "ACC2", pending = true),
        )
        val csv = transactionsCsv(list, WebDemoData.accounts()) { "Kat" }
        assertTrue(csv.startsWith("﻿Konto;IBAN Konto;Buchungstag;Status;Betrag;Währung;Gegenpartei;"))
        val lines = csv.removePrefix("﻿").split("\r\n")
        assertEquals(4, lines.size) // Kopf, 2 Zeilen, leere Zeile nach dem letzten Umbruch
        assertEquals(
            "Girokonto;${WebDemoData.GIRO_IBAN};2026-12-11;gebucht;-12,34;EUR;\"'=Böse; Firma\";;\"Zweck \"\"mit\"\" Anführungszeichen\";Lastschrift;Kat;R9;DE98;M1",
            lines[1],
        )
        assertEquals("Tagesgeld PLUS;${WebDemoData.TAGESGELD_IBAN};;vorgemerkt;-3,5;EUR;Bäckerei;;Brötchen;;Kat;X;;", lines[2])
    }

    @Test
    fun positionsCsvForExcel() {
        val csv = positionsCsv(WebDemoData.positions())
        val lines = csv.removePrefix("﻿").split("\r\n")
        assertEquals("Wertpapier;WKN;ISIN;Art;Stück;Kurs;Einstandswert;Aktueller Wert;G/V absolut;Vortag absolut;Währung", lines[0])
        assertEquals("iShares Core MSCI World UCITS ETF;A0RPWH;IE00B4L5Y983;ETF;120;95,83;9000;11500;2500;35;EUR", lines[1])
        assertEquals("0,5", quantityNumber(500))
        assertEquals("1,25", quantityNumber(1250))
        assertEquals("-2", quantityNumber(-2000))
    }

    // ------------------------------------------------------------------ Leistung

    /** 5000 Buchungen: Index, Filter und Planung bleiben deutlich unter einer Sekunde je Schritt (großzügige Grenzen für die CI). */
    @Test
    fun manyTransactionsStayFast() {
        val base = WebDemoData.transactions(today)
        val many = (0 until 5000).map { i ->
            val b = base[i % base.size]
            b.copy(reference = "M$i", bookingDate = b.bookingDate.minus(i / base.size * 14, DateTimeUnit.MONTH).let { if (it > today) today else it }, purpose = b.purpose + " " + (i % 97))
        }
        val categorizer = Categorizer(ownIbans = listOf(WebDemoData.GIRO_IBAN))
        lateinit var index: TxIndex
        val build = measureTime { index = TxIndex(many, categorizer) }
        var hits = 0
        val search = measureTime {
            repeat(20) { n -> hits += index.filter(TxQuery(text = "rewe ${n % 9}", period = Period.MONTHS_12), today).size }
        }
        val planning = measureTime {
            val r = PlanningReport(io.github.t0m5d1n3r.kontolupe.core.model.Snapshot(WebDemoData.accounts(), emptyList(), many), PlanningSettings(), today)
            check(r.radar.size + r.budgets.size + r.forecast.points.size >= 0)
        }
        println("5000 Buchungen: Index $build, 20 Suchen $search ($hits Treffer), Planung $planning")
        assertEquals(5000, index.entries.size)
        assertTrue(build.inWholeMilliseconds < 5_000, "Index zu langsam: $build")
        assertTrue(search.inWholeMilliseconds < 5_000, "Suche zu langsam: $search")
        assertTrue(planning.inWholeMilliseconds < 10_000, "Planung zu langsam: $planning")
    }
}
