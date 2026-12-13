package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.core.model.TransactionKind
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Vergleichstests mit der Finance Console: dieselben Eingaben wie test/automation.test.mjs
 * (makeData am 11.12.2026), Erwartungswerte in [WebExpected] stammen direkt aus der Web-App.
 */
class WebParityTest {
    private val today = LocalDate(2026, 12, 11)
    private val tx = WebDemoData.transactions(today)
    private val cz = Categorizer(ownIbans = listOf(WebDemoData.GIRO_IBAN, WebDemoData.TAGESGELD_IBAN))

    private val intervals = mapOf(
        "wöchentlich" to Interval.WEEKLY, "monatlich" to Interval.MONTHLY, "quartalsweise" to Interval.QUARTERLY,
        "halbjährlich" to Interval.HALF_YEARLY, "jährlich" to Interval.YEARLY,
    )

    @Test
    fun sameInputAsWebDemo() {
        assertEquals(154, tx.size)
        assertEquals(2081378L, tx.sumOf { it.amount.cents })
    }

    @Test
    fun categoriesOfAllDemoTransactions() {
        val diff = tx.filter { cz.categorize(it) != WebExpected.webDemoCategories[it.reference] }
            .map { "${it.reference} ${it.counterparty}: ${cz.categorize(it)} statt ${WebExpected.webDemoCategories[it.reference]}" }
        assertEquals(emptyList(), diff)
        assertEquals(WebExpected.webDemoCategories.keys, tx.map { it.reference }.toSet())
    }

    @Test
    fun categoryCases() {
        val diff = WebExpected.categoryCases.mapNotNull { c ->
            val t = Transaction(
                "X", "ACC1", today, Money(c.cents), c.name, c.purpose, TransactionKind.TRANSFER,
                counterpartyIban = c.iban, typeText = c.typeText, typeKey = c.typeKey,
            )
            val r = cz.classify(t)
            if (r.cat == c.cat && r.source.name.lowercase() == c.src) null else "${c.name} / ${c.purpose}: ${r.cat} (${r.source}) statt ${c.cat} (${c.src})"
        }
        assertEquals(emptyList(), diff)
    }

    @Test
    fun looksLikePerson() {
        val expected = mapOf(
            "Max Mustermann" to true, "Mustermann, Erika" to true, "Herrn Dr. Max Muster" to true, "Haarstudio Lisa" to true,
            "Arbeitgeber GmbH" to false, "max mustermann" to false, "Café Rosa" to true, "Anna von der Heide" to true,
            "A B C D E F" to false, "Jean-Luc Picard" to true, "O'Neill Sean" to true,
        )
        expected.forEach { (name, person) -> assertEquals(person, Categories.looksLikePerson(name), name) }
    }

    @Test
    fun ownRulesComeFirst() {
        val own = Categorizer(listOf(CategoryRule("Hobby", RuleDirection.OUT, "modellbau, rewe ")) + Categories.DEFAULT_RULES)
        fun t(name: String, purpose: String, cents: Long) =
            Transaction("X", "A", today, Money(cents), name, purpose, TransactionKind.CARD, typeText = "Kartenverfügung", typeKey = "CARD")
        assertEquals("Hobby", own.categorize(t("REWE Markt GmbH", "REWE SAGT DANKE", -2000)))
        assertEquals("Hobby", own.categorize(t("Modellbau Kramer", "Bausatz", -4000)))
        // Regel nur für Ausgaben: die Gutschrift fällt durch
        assertEquals("Zahlungen von Firmen & Institutionen", own.categorize(t("REWE Markt GmbH", "Rückgabe", 2000)))
    }

    @Test
    fun monthSummaryNovember() {
        val nov = tx.filter { it.bookingDate.year == 2026 && it.bookingDate.month.ordinal == 10 }
        val s = summarize(nov, cz)
        assertEquals(Money(350000), s.income)
        assertEquals(Money(-177388), s.expenses)
        assertEquals(10, s.count)
        assertEquals(WebExpected.webNovCategories, s.categories.map { Triple(it.cat, it.sum.cents, it.count) })
    }

    @Test
    fun budgets() {
        val budgets = linkedMapOf("Lebensmittel & Drogerie" to Money(30000), "Abos & Medien" to Money(2000))
        val rows = budgetStatus(tx, cz, budgets, today)
        val actual = rows.map {
            WebBudget(it.cat, it.limit.cents, it.current.cents, it.previous.cents, it.lastYear.cents, it.projected.cents, it.level?.name?.lowercase().orEmpty())
        }
        assertEquals(WebExpected.webBudgets, actual)
        // wie in automation.test.mjs
        val food = rows.first { it.cat == "Lebensmittel & Drogerie" }
        assertEquals(Money((63 + 70) * 100L), food.current)
        assertEquals(Money((63 + 70 + 77 + 84) * 100L), food.previous)
    }

    @Test
    fun recurringPayments() {
        fun map(list: List<RecurringPayment>) = list.map {
            WebRec(it.key, intervals.entries.first { e -> e.value == it.interval }.key, it.amount.cents, it.perMonth.cents, it.count, it.last.toString(), it.next.toString(), it.gapDays, it.directDebit)
        }
        fun norm(list: List<WebRec>) = list.map { it.copy(gapDays = it.gapDays.toDouble()) }
        assertEquals(norm(WebExpected.webRecurringOut), norm(map(recurring(tx))))
        assertEquals(norm(WebExpected.webRecurringIn), norm(map(recurring(tx, incoming = true))))
    }

    @Test
    fun radarMatchesWeb() {
        val alerts = radar(tx, today, cz)
        val actual = alerts.map { WebAlert(it.type.name.lowercase(), it.level.name.lowercase(), it.name, it.key, it.date.toString()) }
        assertEquals(WebExpected.webRadar, actual)
        val price = alerts.first { it.type == RadarType.PRICE }
        assertEquals(Money(1299), price.before)
        assertEquals(Money(1399), price.after)
        assertEquals(Money(1200), price.perYear)
        assertEquals("7.7", ((price.changePct * 10).let { kotlin.math.round(it) } / 10).toString())
        val double = alerts.first { it.type == RadarType.DOUBLE }
        assertEquals(listOf(LocalDate(2026, 12, 1), LocalDate(2026, 12, 2)), double.dates)
        assertEquals(Money(7900), double.amount)
        // keine Fehlalarme bei schwankenden Einkäufen (wie in automation.test.mjs)
        assertTrue(alerts.none { it.name.contains("REWE") })
    }

    @Test
    fun forecastMatchesWeb() {
        val fc = forecast(Money(420050), tx, today, cz)
        assertEquals(Money(352823), fc.end)
        assertEquals(Money(352823), fc.low)
        assertEquals(Money(4550), fc.sumIn)
        assertEquals(Money(-46490), fc.sumOut)
        assertEquals(Money(1264), fc.varDaily)
        assertEquals(20, fc.remaining)
        assertEquals(WebExpected.webForecastEvents, fc.events.map { Triple(it.date.toString(), it.amount.cents, it.name) })
        assertEquals(WebExpected.webForecastPoints, fc.points.map { it.balance.cents })
        // Gehalt kommt erst im Januar (wie in automation.test.mjs)
        assertTrue(fc.events.none { it.amount.cents > 300000 })
    }

    @Test
    fun forecastAtStartOfMonth() {
        val fc = forecast(Money(100000), tx.filter { it.bookingDate <= LocalDate(2026, 10, 31) }, LocalDate(2026, 11, 1), cz)
        assertEquals(Money(149765), fc.end)
        assertEquals(Money(149765), fc.low)
        assertEquals(Money(350000), fc.sumIn)
        assertEquals(Money(-184638), fc.sumOut)
        assertEquals(Money(3986), fc.varDaily)
        assertEquals(29, fc.remaining)
        assertEquals(11, fc.events.size)
    }

    @Test
    fun goals() {
        val s = goalStatus(Goal("Urlaub", Money(1_000_000), accountId = "ACC2", deadline = LocalDate(2027, 6, 30)), mapOf("ACC2" to Money(800_000)), today)
        assertEquals(Money(800_000), s.current)
        assertEquals(Money(200_000), s.rest)
        assertEquals(0.8, s.pct)
        assertEquals(6, s.months)
        assertEquals(Money(33333), s.perMonth)
        assertEquals(false, s.done)

        val s2 = goalStatus(Goal("Auto", Money(500_000), saved = Money(125_050), deadline = LocalDate(2026, 12, 31)), emptyMap(), today)
        assertEquals(Money(125_050), s2.current)
        assertEquals(Money(374_950), s2.rest)
        assertEquals(0.2501, s2.pct)
        assertEquals(0, s2.months)
        assertEquals(Money(374_950), s2.perMonth)

        val done = goalStatus(Goal("Fertig", Money(100), saved = Money(150)), emptyMap(), today)
        assertTrue(done.done)
        assertEquals(1.0, done.pct)
        assertEquals(null, done.months)
    }
}
