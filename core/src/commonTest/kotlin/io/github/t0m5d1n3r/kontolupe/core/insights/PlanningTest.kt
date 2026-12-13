package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.demo.DemoData
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.storage.PlanningCodec
import io.github.t0m5d1n3r.kontolupe.core.storage.SnapshotCodec
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Auswertungen auf den Demo-Daten der App und Speichern der Einstellungen. */
class PlanningTest {
    private val today = LocalDate(2026, 12, 12)
    private val snapshot = DemoData.snapshot(today)
    private val settings = PlanningSettings(
        budgets = linkedMapOf("Lebensmittel & Drogerie" to Money(30000), "Abos & Medien" to Money(2000)),
        goals = listOf(Goal("Urlaub", Money(1_000_000), accountId = DemoData.TAGESGELD, deadline = LocalDate(2027, 6, 30))),
    )
    private val report = PlanningReport(snapshot, settings, today)

    @Test
    fun demoCategories() {
        val c = report.categorizer
        fun cat(name: String) = c.categorize(snapshot.transactions.first { it.counterparty == name })
        assertEquals("Gehalt & Einkommen", cat("Arbeitgeber GmbH"))
        assertEquals("Wohnen", cat("Hausverwaltung Schmidt"))
        assertEquals("Abos & Medien", cat("Netflix International B.V."))
        assertEquals("Lebensmittel & Drogerie", cat("REWE Markt GmbH"))
        assertEquals("Bildung & Kinder", cat("Kita Sonnenschein e.V."))
        assertEquals("Zinsen & Dividenden", cat("Depot"))
        assertEquals("Bankgebühren", cat("Bank"))
        assertEquals("Energie & Wasser", cat("Stadtwerke Muster"))
        assertEquals("Freizeit, Sport & Reisen", cat("FitX Deutschland GmbH"))
    }

    @Test
    fun demoMonthOverview() {
        assertEquals(14, report.months.size)
        assertEquals(LocalDate(2026, 12, 1), report.months.first())
        val nov = report.month(LocalDate(2026, 11, 1))
        assertEquals(Money(350000), nov.income)
        assertEquals("Wohnen", nov.categories.first().cat)
        assertEquals(Money(-29400), nov.categories.first { it.cat == "Lebensmittel & Drogerie" }.sum)
        assertEquals(nov.net, nov.income + nov.expenses)
    }

    @Test
    fun demoBudgets() {
        val food = report.budgets.first { it.cat == "Lebensmittel & Drogerie" }
        assertEquals(Money(13300), food.current)
        assertEquals(Money(29400), food.previous)
        // 133 € nach 12 von 31 Tagen: Hochrechnung 343,58 € > 330 € → gelb
        assertEquals(BudgetLevel.YELLOW, food.level)
        assertEquals(BudgetLevel.RED, report.budgets.first { it.cat == "Abos & Medien" }.level)
        // Budgets zuerst, Kategorien ohne Budget danach
        assertEquals(listOf("Lebensmittel & Drogerie", "Abos & Medien"), report.budgets.take(2).map { it.cat })
        assertTrue(report.budgets.drop(2).all { it.level == null && it.limit == Money.ZERO })
    }

    @Test
    fun demoRadar() {
        val types = report.radar.map { it.type to it.name }
        assertTrue(RadarType.DOUBLE to "Stadtwerke Muster" in types, types.toString())
        assertTrue(RadarType.PRICE to "Netflix International B.V." in types, types.toString())
        assertTrue(RadarType.CREDITOR to "FitX Deutschland GmbH" in types, types.toString())
        assertTrue(report.radar.none { it.name.contains("REWE") })
        // Sprung zu den Buchungen: der Schlüssel findet die Netflix-Abbuchungen
        val netflix = report.radar.first { it.type == RadarType.PRICE }
        assertEquals(14, snapshot.transactions.count { recKey(it) == netflix.key })
    }

    @Test
    fun demoForecast() {
        val fc = report.forecast
        assertEquals(Money(1_220_050), fc.start)
        assertTrue(fc.end < fc.start)
        assertEquals(19, fc.remaining)
        assertEquals(20, fc.points.size)
        assertTrue(fc.events.none { it.amount.cents > 300000 })
        assertEquals(fc.points.minOf { it.balance.cents }, fc.low.cents)
    }

    @Test
    fun demoGoal() {
        val (goal, s) = report.goals.single()
        assertEquals("Urlaub", goal.name)
        assertEquals(Money(800_000), s.current)
        assertEquals(6, s.months)
        assertEquals(Money(33333), s.perMonth)
    }

    @Test
    fun ownAccountsAreTransfers() {
        val t = snapshot.transactions.first().copy(counterpartyIban = "DE00 9999 8888 7777 6666 55", counterparty = "Ich", purpose = "Sparen", amount = Money(-10000))
        assertEquals(Categories.UMBUCHUNG, report.categorizer.categorize(t))
    }

    @Test
    fun knownCategoriesIncludeOwnRules() {
        val r = PlanningReport(snapshot, PlanningSettings(rules = listOf(CategoryRule("Hobby", RuleDirection.OUT, "modellbau"))), today)
        assertEquals("Hobby", r.knownCategories.first())
        assertTrue("Lebensmittel & Drogerie" in r.knownCategories)
        assertTrue(Categories.BUILT_IN.size > 40)
    }

    @Test
    fun settingsRoundTrip() {
        val s = settings.copy(
            goals = settings.goals + Goal("Auto", Money(500_000), saved = Money(125_050)),
            rules = listOf(CategoryRule("Hobby", RuleDirection.OUT, "modellbau, rewe "), CategoryRule("Nebenjob", RuleDirection.IN, "typ:gutschrift")),
        )
        assertEquals(s, PlanningCodec.decode(PlanningCodec.encode(s)))
        assertEquals(PlanningSettings(), PlanningCodec.decode(PlanningCodec.encode(PlanningSettings())))
    }

    @Test
    fun settingsRejectGarbageAndSkipBrokenEntries() {
        assertNull(PlanningCodec.decode("kein json"))
        assertNull(PlanningCodec.decode("""{"v":2}"""))
        val s = assertNotNull(
            PlanningCodec.decode(
                """{"v":1,"budgets":{"A":1000,"B":0,"C":"x"},"goals":[{"name":"","target":5},{"name":"Z","target":100,"deadline":"kaputt"}],""" +
                    """"rules":[{"cat":"","words":"x"},{"cat":"R","dir":"??","words":"y"}]}""",
            ),
        )
        assertEquals(mapOf("A" to Money(1000)), s.budgets)
        assertEquals(listOf(Goal("Z", Money(100))), s.goals)
        assertEquals(listOf(CategoryRule("R", RuleDirection.ALL, "y")), s.rules)
    }

    @Test
    fun oldCacheWithoutNewFieldsStillLoads() {
        val old = """{"v":1,"accounts":[],"positions":[],"transactions":[{"ref":"R1","acc":"A","date":"2026-12-01","amount":{"c":-100,"u":"EUR"},"cp":"X","purpose":"Y","kind":"CARD","pending":false}]}"""
        val t = assertNotNull(SnapshotCodec.decode(old)).transactions.single()
        assertEquals("", t.counterpartyIban)
        assertEquals("", t.typeText)
        assertEquals("", t.mandateId)
    }
}
