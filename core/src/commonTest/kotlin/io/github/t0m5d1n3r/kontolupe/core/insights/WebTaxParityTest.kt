package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.InstrumentType
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Position
import io.github.t0m5d1n3r.kontolupe.core.model.PostboxDocument
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.core.model.TransactionKind
import kotlinx.datetime.LocalDate
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Vergleichstests Etappe 3 (Steuern, Depot, Postbox) mit der Finance Console: dieselben Eingaben wie
 * test/tax.test.mjs (makeData am 11.12.2026); Erwartungswerte in [WebExpected] stammen direkt aus der Web-App.
 */
class WebTaxParityTest {
    private val today = LocalDate(2026, 12, 11)
    private val tx = WebDemoData.transactions(today)
    private val cz = Categorizer(ownIbans = listOf(WebDemoData.GIRO_IBAN, WebDemoData.TAGESGELD_IBAN))
    private val positions = WebDemoData.positions()

    private fun month(d: LocalDate) = "${d.year}-${(d.month.ordinal + 1).toString().padStart(2, '0')}"
    private fun kind(k: IncomeKind) = if (k == IncomeKind.INTEREST) "Zinsen" else "Dividende/Ausschüttung"
    private fun close(a: Double, b: Double) = abs(a - b) < 1e-9

    @Test
    fun taxGroupsMatchWeb() {
        for ((year, expected) in listOf(2026 to WebExpected.webTax2026, 2025 to WebExpected.webTax2025)) {
            val actual = taxSummary(tx, year, cz).map { g -> WebTaxGroup(g.id, g.items.size, g.sum.cents, g.items.map { it.reference }) }
            assertEquals(expected, actual, "Steuerjahr $year")
        }
        // wie tax.test.mjs
        val g = taxSummary(tx, 2026, cz).associateBy { it.id }
        assertEquals(1, g.getValue("nebenkosten").items.size)
        assertEquals(Money(-18640), g.getValue("nebenkosten").sum)
        assertTrue(g.getValue("kinder").items.size >= 11)
        assertTrue(g.getValue("unterhalt").items.none { it.counterparty == "MediaMarkt" })
        assertEquals(TaxGroups.ALL.map { it.id }.toSet().size, TaxGroups.ALL.size)
    }

    @Test
    fun checklistMatchesWeb() {
        val groups = taxSummary(tx, 2026, cz)
        val profile = suggestProfile(groups)
        assertEquals(WebExpected.webProfile2026, profile)
        val edited = mapOf("lstb" to CheckState.DONE, "kv" to CheckState.DONE, "sanierung" to CheckState.NA, "krypto" to CheckState.NA)
        for ((check, expected) in listOf(emptyMap<String, CheckState>() to WebExpected.webChecklistOpen, edited to WebExpected.webChecklistEdited)) {
            val s = checklistStatus(groups, profile, check)
            val actual = WebChecklist(s.total, s.done, s.open, s.items.map { WebCheck(it.item.id, it.hits, it.sum.cents, it.relevant, it.state?.name?.lowercase().orEmpty()) })
            assertEquals(expected, actual)
        }
        // Gruppen der Checkliste gibt es alle, Profil-Schlüssel sind gültig, IDs eindeutig
        assertTrue(TaxChecklist.ITEMS.all { it.groups.all { id -> TaxGroups.byId(id) != null } })
        assertTrue(TaxChecklist.ITEMS.all { it.whenKey == null || TaxProfile.KEYS.any { (k, _) -> k == it.whenKey } })
        assertEquals(TaxChecklist.ITEMS.size, TaxChecklist.ITEMS.map { it.id }.toSet().size)
    }

    @Test
    fun taxCsvMatchesWebTaxPack() {
        val report = TaxReport(Snapshot(WebDemoData.accounts(), positions, tx), PlanningSettings(), 2026)
        assertEquals(WebExpected.webTaxCsv2026, report.csv())
    }

    @Test
    fun taxPackSelectsSameDocuments() {
        val docs = WebExpected.webPackDocs.map { PostboxDocument(it.id, it.name, it.date.takeIf { d -> d.isNotEmpty() }?.let(LocalDate::parse), "application/pdf", it.ad) }
        assertEquals(WebExpected.webPackFiles2026, taxDocuments(docs, 2026).map { "${taxPackFolder(it)}/${docFileName(it)}" }.sorted())
        assertEquals(WebExpected.webPackFiles2025, taxDocuments(docs, 2025).map { "${taxPackFolder(it)}/${docFileName(it)}" }.sorted())
    }

    @Test
    fun docTypesAndFileNames() {
        val types = WebExpected.webDocTypes.map { (n, _) -> n to docType(PostboxDocument("X", n, null, "application/pdf")) }
        assertEquals(WebExpected.webDocTypes, types)
        val files = WebExpected.webDocFiles.map { (n, d, _) ->
            val mime = if (d == "2026-01-01") "text/html" else "application/pdf"
            Triple(n, d, docFileName(PostboxDocument("X", n, d.takeIf { it.isNotEmpty() }?.let(LocalDate::parse), mime)))
        }
        assertEquals(WebExpected.webDocFiles, files)
    }

    @Test
    fun dividendCalendarMatchesWeb() {
        val div = dividendCalendar(tx, cz, today)
        assertEquals(Money(18200), div.last12)
        assertEquals(WebExpected.webDivMonths, div.months.map { Triple(month(it.month), it.paid.cents, it.expected.cents) })
        assertEquals(WebExpected.webDivUpcoming, div.upcoming.map { WebIncome(it.date.toString(), it.amount.cents, it.name, kind(it.kind)) })
        assertEquals(WebExpected.webDivReceived, div.received.map { WebIncome(it.date.toString(), it.amount.cents, it.name, kind(it.kind)) })
    }

    @Test
    fun incomeNamesAndKinds() {
        val actual = WebExpected.webIncomeCases.map { c ->
            val t = Transaction("I", "A", LocalDate(2026, 3, 15), Money(1000), c.counterparty, c.purpose, TransactionKind.TRANSFER, typeText = c.typeText, typeKey = "TRANSFER")
            val hit = capitalIncome(listOf(t), cz).firstOrNull()
            c.copy(name = hit?.name, kind = hit?.let { kind(it.kind) })
        }
        assertEquals(WebExpected.webIncomeCases, actual)
    }

    @Test
    fun fsaAndCostsMatchWeb() {
        val f = fsaStatus(tx, cz, 2026, Money(100_000))
        assertEquals(FsaStatus(Money(100_000), Money(13650), Money(13650), Money(86350), false), f)
        assertEquals(FsaStatus(Money(10_000), Money(13650), Money(10_000), Money(0), true), fsaStatus(tx, cz, 2026, Money(10_000)))
        val c26 = costSummary(tx, cz, 2026)
        assertEquals(Money(-5390), c26.total)
        assertEquals(11, c26.items.size)
        assertEquals(WebExpected.webCostKinds2026, c26.kinds.map { it.kind to it.sum.cents })
        val c25 = costSummary(tx, cz, 2025)
        assertEquals(Money(-980), c25.total)
        assertEquals(WebExpected.webCostKinds2025, c25.kinds.map { it.kind to it.sum.cents })
    }

    @Test
    fun vorabpauschaleMatchesWeb() {
        fun check(bz: Double, rest: Double, vp: Long, taxable: Long, tax: Long, rows: List<Triple<Long, Double, Long>>) {
            val v = vorabpauschale(positions, bz, rest)
            assertEquals(Money(vp), euroMoney(v.vp), "vp $bz")
            assertEquals(Money(taxable), v.taxableMoney, "taxable $bz")
            assertEquals(Money(tax), v.taxMoney, "tax $bz")
            assertEquals(rows, v.rows.map { Triple(euroMoney(it.vp).cents, it.tf, euroMoney(it.taxable).cents) })
        }
        // Werte aus den Kommentaren „vorab …“ in WebExpected
        check(2.53, 863.5, 25680, 17976, 0, listOf(Triple(20367L, 0.3, 14257L), Triple(5313L, 0.3, 3719L)))
        check(2.29, 0.0, 23244, 16270, 4291, listOf(Triple(18435L, 0.3, 12904L), Triple(4809L, 0.3, 3366L)))
        check(3.1, 50.0, 31465, 22025, 4490, listOf(Triple(24955L, 0.3, 17468L), Triple(6510L, 0.3, 4557L)))
    }

    @Test
    fun allocationMatchesWeb() {
        fun slices(xs: List<AllocationSlice>) = xs.map { WebSlice(it.label, it.value.cents, it.pct) }
        fun same(expected: WebAllocation, actual: Allocation) {
            for ((e, a) in listOf(expected.type to slices(actual.type), expected.region to slices(actual.region), expected.sector to slices(actual.sector))) {
                assertEquals(e.map { it.label to it.cents }, a.map { it.label to it.cents })
                assertTrue(e.zip(a).all { (x, y) -> close(x.pct, y.pct) }, "$e / $a")
            }
            assertEquals(expected.hints.map { Triple(it.region, it.target, it.diffEur) }, actual.hints.map { Triple(it.region, it.target, it.diffMoney.cents) })
            assertTrue(expected.hints.zip(actual.hints).all { (x, y) -> close(x.actual, y.actual) && close(x.diffPct, y.diffPct) })
            assertEquals(expected.targetSum, actual.targetSum)
        }
        same(WebExpected.webAllocPlain, allocation(positions))
        same(
            WebExpected.webAllocTargets,
            allocation(
                positions,
                mapOf("DE0007164600" to PositionMeta(sector = "Technologie"), "IE00BKM4GZ66" to PositionMeta(region = "Asien/Pazifik")),
                linkedMapOf("Welt (gemischt)" to 60.0, "Schwellenländer" to 30.0, "Deutschland" to 10.0),
            ),
        )
    }

    @Test
    fun regionTypeFundAndExemption() {
        val actual = WebExpected.webPositions.map { w ->
            val p = Position("X", w.name, w.isin, "", InstrumentType.OTHER, 1000, Money(100_000), Money(100_000), Money.ZERO, w.type)
            w.copy(region = autoRegion(p), assetType = autoType(p), fund = isFund(p), tf = partialExemption(p))
        }
        assertEquals(WebExpected.webPositions, actual)
    }
}
