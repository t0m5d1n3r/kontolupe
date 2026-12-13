package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.demo.DemoData
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.storage.PlanningCodec
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TaxSettingsTest {
    private val today = LocalDate(2026, 12, 12)

    @Test
    fun settingsRoundTrip() {
        val s = PlanningSettings(
            tax = TaxSettings(
                fsa = Money(80_100),
                basiszins = mapOf(2025 to 2.53, 2026 to 3.2),
                profile = mapOf("kids" to false, "rent" to true),
                check = mapOf(2026 to mapOf("lstb" to CheckState.DONE, "kita" to CheckState.NA)),
            ),
            depot = DepotSettings(
                meta = mapOf("DE0007164600" to PositionMeta(sector = "Technologie")),
                targets = linkedMapOf("Welt (gemischt)" to 70.0, "Schwellenländer" to 30.0),
            ),
        )
        assertEquals(s, PlanningCodec.decode(PlanningCodec.encode(s)))
    }

    @Test
    fun olderSettingsWithoutTaxStayReadable() {
        val old = """{"v":1,"budgets":{"Wohnen":120000},"goals":[],"rules":[]}"""
        val s = assertNotNull(PlanningCodec.decode(old))
        assertEquals(TaxSettings(), s.tax)
        assertEquals(DepotSettings(), s.depot)
        assertEquals(Money(120000), s.budgets["Wohnen"])
    }

    @Test
    fun invalidTaxEntriesAreDropped() {
        val text = """{"v":1,"tax":{"fsa":-5,"basiszins":{"x":1,"2026":99},"profile":{"job":true,"hack":true},"check":{"2026":{"lstb":"DONE","unknown":"DONE","kv":"MAYBE"}}},
            "depot":{"meta":{"":{"region":"Europa"},"DE1":{"region":"","sector":""}},"targets":{"Europa":150,"Asien/Pazifik":20}}}"""
        val s = assertNotNull(PlanningCodec.decode(text))
        assertEquals(DEFAULT_FSA, s.tax.fsa)
        assertEquals(emptyMap(), s.tax.basiszins)
        assertEquals(mapOf("job" to true), s.tax.profile)
        assertEquals(mapOf(2026 to mapOf("lstb" to CheckState.DONE)), s.tax.check)
        assertEquals(emptyMap(), s.depot.meta)
        assertEquals(mapOf("Asien/Pazifik" to 20.0), s.depot.targets)
    }

    @Test
    fun basiszinsFallsBackToPreviousYear() {
        val t = TaxSettings(basiszins = mapOf(2025 to 2.53))
        assertEquals(2.53, t.basiszinsFor(2026))
        assertEquals(DEFAULT_BASISZINS, t.basiszinsFor(2028))
    }

    @Test
    fun demoDataFillsTaxOverviewAndDepot() {
        val snap = DemoData.snapshot(today)
        val r = TaxReport(snap, PlanningSettings(), 2026)
        val ids = r.groups.filter { it.items.isNotEmpty() }.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("steuern", "lohnersatz", "kapital", "krypto", "kranken", "spenden", "schulgeld", "kinder", "nebenkosten", "handwerker", "fahrt")), ids.toString())
        assertTrue(r.profile.getValue("kids"))
        assertFalse(r.incomplete) // Demo-Daten reichen bis Oktober des Vorjahres zurück
        assertTrue(TaxReport(snap, PlanningSettings(), 2025).incomplete)
        assertTrue(r.csv().startsWith("﻿Bereich;"))

        val d = DepotReport(snap, PlanningSettings(), today)
        assertEquals(2, d.vorab.rows.size)
        assertTrue(d.dividends.last12.cents > 0)
        assertTrue(d.costs.total.isNegative)
        assertEquals(Money.euros(16300), d.allocation.total)

        assertEquals(listOf("D1", "D3", "D2"), DemoData.documents(today).take(3).map { it.id })
        assertTrue(taxDocuments(DemoData.documents(today), 2025).any { it.name.startsWith("Jahressteuerbescheinigung") })
    }

    @Test
    fun defaultYearLikeWeb() {
        assertEquals(2025, TaxReport.defaultYear(LocalDate(2026, 9, 30)))
        assertEquals(2026, TaxReport.defaultYear(LocalDate(2026, 10, 1)))
    }
}
