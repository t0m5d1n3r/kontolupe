package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Position
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * Depot-Auswertungen, 1:1 aus der Finance Console übernommen (app/public/insights.mjs: capitalIncome,
 * dividendCalendar, fsaStatus, isFund, partialExemption, vorabpauschale, costSummary, autoRegion, autoType, allocation).
 */

// ---------------- Kapitalerträge ----------------

enum class IncomeKind { INTEREST, DIVIDEND }

data class CapitalIncome(val t: Transaction, val date: LocalDate, val amount: Money, val name: String, val kind: IncomeKind)

private val CAPITAL = jsRegex("""dividende|ausschüttung|ausschuettung|ertragsgutschrift|ertragsausschüttung|kupon|coupon|zinsgutschrift|habenzins|zinsen|erträgnis""")
private val ZINS = Regex("zins")
private val DIVIDEND_WORDS = Regex("dividende|ausschüttung|ausschuettung")

/** Gutschriften von Zinsen, Dividenden und Ausschüttungen (gebucht). */
fun capitalIncome(txs: List<Transaction>, categorizer: Categorizer): List<CapitalIncome> =
    txs.filter { !it.pending && it.amount.cents > 0 && (categorizer.categorize(it) == "Zinsen & Dividenden" || CAPITAL.containsMatchIn(taxHay(it))) }
        .map { t ->
            val h = taxHay(t)
            val kind = if (ZINS.containsMatchIn(h) && !DIVIDEND_WORDS.containsMatchIn(h)) IncomeKind.INTEREST else IncomeKind.DIVIDEND
            CapitalIncome(t, t.bookingDate, t.amount, incomeName(t), kind)
        }

private val INCOME_WORDS = jsRegex("""\b(dividendengutschrift|dividende|ertragsgutschrift|ausschüttung|ausschuettung|gutschrift|kupon|zinsgutschrift|wkn|isin|stk\.?|stück|per|ex-tag|zahltag|depot|nr\.?)\b""", ignoreCase = true)
private val ISIN = jsRegex("""\b[A-Z]{2}[A-Z0-9]{9}\d\b""")
private val WKN = jsRegex("""\b(?=[A-Z0-9]*\d)[A-Z0-9]{6}\b""")
private val NUMBERS = Regex("""[\d.,/:-]+""")
private val SPACES = Regex("""\s{2,}""")

/** Kurzer Name eines Ertrags aus dem Verwendungszweck (ohne Fachwörter, ISIN, WKN und Zahlen). */
fun incomeName(t: Transaction): String {
    val p = t.purpose.replace(INCOME_WORDS, " ").replace(ISIN, " ").replace(WKN, " ").replace(NUMBERS, " ").replace(SPACES, " ").trim()
    return p.ifEmpty { t.counterparty.ifEmpty { "Kapitalertrag" } }.take(50)
}

data class DividendMonth(val month: LocalDate, val paid: Money, val expected: Money)

data class DividendCalendar(
    /** 24 Monate: die letzten 11, der aktuelle und die nächsten 12. */
    val months: List<DividendMonth>,
    val last12: Money,
    /** Erwartete Erträge der nächsten 12 Monate (gleiche Termine wie im Vorjahr), älteste zuerst. */
    val upcoming: List<CapitalIncome>,
    /** Erhaltene Erträge der letzten 12 Monate, neueste zuerst. */
    val received: List<CapitalIncome>,
) {
    val upcomingSum: Money get() = Money(upcoming.sumOf { it.amount.cents })
}

/** Erträge der letzten 12 Monate nach Monat + Prognose für die nächsten 12 Monate (gleiche Termine wie im Vorjahr). */
fun dividendCalendar(txs: List<Transaction>, categorizer: Categorizer, today: LocalDate): DividendCalendar {
    val from = today.addDays(-365)
    val inc = capitalIncome(txs, categorizer).filter { it.date >= from }
    val cur = today.monthStart()
    val months = (-11..12).map { cur.plus(it, DateTimeUnit.MONTH) }
    val paid = LinkedHashMap<LocalDate, Long>()
    val expected = LinkedHashMap<LocalDate, Long>()
    months.forEach { paid[it] = 0; expected[it] = 0 }
    for (x in inc) paid[x.date.monthStart()]?.let { paid[x.date.monthStart()] = it + x.amount.cents }
    val upcoming = inc.map { it.copy(date = it.date.addDays(365)) }.filter { it.date > today }.sortedBy { it.date }
    for (x in upcoming) expected[x.date.monthStart()]?.let { expected[x.date.monthStart()] = it + x.amount.cents }
    return DividendCalendar(
        months = months.map { DividendMonth(it, Money(paid.getValue(it)), Money(expected.getValue(it))) },
        last12 = Money(inc.sumOf { it.amount.cents }),
        upcoming = upcoming,
        received = inc.sortedByDescending { it.date },
    )
}

// ---------------- Freistellungsauftrag ----------------

data class FsaStatus(val fsa: Money, val income: Money, val used: Money, val rest: Money, val exceeded: Boolean)

fun fsaStatus(txs: List<Transaction>, categorizer: Categorizer, year: Int, fsa: Money = DEFAULT_FSA): FsaStatus {
    val inc = capitalIncome(txs, categorizer).filter { it.date.year == year }.sumOf { it.amount.cents }
    return FsaStatus(fsa, Money(inc), Money(min(fsa.cents, inc)), Money(max(0, fsa.cents - inc)), inc > fsa.cents)
}

/** Sparer-Pauschbetrag für Alleinstehende, Vorgabe für den Freistellungsauftrag. */
val DEFAULT_FSA = Money(100_000)

/** Basiszins (Prozent), wenn für das Jahr und das Vorjahr nichts eingestellt ist (wie in der Finance Console). */
const val DEFAULT_BASISZINS = 2.53

// ---------------- Vorabpauschale ----------------

private val FUND_NAME = jsRegex("""etf|ucits|ishares|xtrackers|vanguard|amundi|lyxor|spdr|invesco|wisdomtree|comstage|fonds|fund|index|msci|stoxx|s&p 500|acwi|ftse""", ignoreCase = true)
private val FUND_TYPE = Regex("FUND|ETF|ETC", RegexOption.IGNORE_CASE)

fun isFund(p: Position): Boolean = FUND_TYPE.containsMatchIn(p.typeText) || FUND_NAME.containsMatchIn(p.name)

private val TF_BOND = Regex("""bond|anleihe|treasury|govt|government|rent|geldmarkt|money market|overnight|€str|estr|aggregate""")
private val TF_MIXED = Regex("""mischfonds|multi.?asset|balanced|portfolio|strategie""")
private val TF_REAL_ESTATE = Regex("""immobilien|real estate|reit""")

/** Teilfreistellung nach Fondsart (geschätzt aus dem Namen). */
fun partialExemption(p: Position): Double {
    val n = p.name.lowercase()
    return when {
        TF_BOND.containsMatchIn(n) -> 0.0
        TF_MIXED.containsMatchIn(n) -> 0.15
        TF_REAL_ESTATE.containsMatchIn(n) -> 0.6
        else -> 0.3 // Aktienfonds/Aktien-ETF
    }
}

data class VorabRow(val position: Position, val value: Double, val vp: Double, val tf: Double, val taxable: Double)

data class Vorabpauschale(val rows: List<VorabRow>, val vp: Double, val taxable: Double, val tax: Double) {
    val taxMoney: Money get() = euroMoney(tax)
    val taxableMoney: Money get() = euroMoney(taxable)
}

/** Schätzung der Vorabpauschale (Obergrenze; Basis = aktueller Wert statt Wert am 1.1.). [fsaRest] in Euro. */
fun vorabpauschale(positions: List<Position>, basiszinsPct: Double, fsaRest: Double = 0.0): Vorabpauschale {
    val rows = positions.filter(::isFund).map { p ->
        val v = p.currentValue.cents / 100.0
        val tf = partialExemption(p)
        val vp = v * (basiszinsPct / 100) * 0.7
        VorabRow(p, v, vp, tf, vp * (1 - tf))
    }
    val taxable = rows.fold(0.0) { s, r -> s + r.taxable }
    return Vorabpauschale(rows, rows.fold(0.0) { s, r -> s + r.vp }, taxable, max(0.0, taxable - fsaRest) * 0.26375)
}

// ---------------- Kosten ----------------

private val FEES = jsRegex("""depotentgelt|depotgebühr|depotgebuehr|ordergebühr|ordergebuehr|orderentgelt|orderprovision|provision|transaktionsentgelt|börsenplatz|boersenplatz|handelsplatz|fremde spesen|maklercourtage|kontoführung|kontofuehrung|kartenpreis|jahresgebühr|jahresgebuehr|auslandseinsatz|sollzins|dispozins|überziehungszins|verwahrentgelt""")

data class CostKind(val kind: String, val sum: Money)
data class CostSummary(val total: Money, val items: List<Transaction>, val kinds: List<CostKind>)

/** Separat gebuchte Bank- und Depotentgelte eines Jahres, nach Art. */
fun costSummary(txs: List<Transaction>, categorizer: Categorizer, year: Int): CostSummary {
    val items = txs.filter { !it.pending && it.bookingDate.year == year && it.amount.cents < 0 && (categorizer.categorize(it) == "Bankgebühren" || FEES.containsMatchIn(taxHay(it))) }
    val kinds = LinkedHashMap<String, Long>()
    for (t in items) {
        val m = FEES.find(taxHay(t))
        val k = m?.value?.replaceFirst("gebuehr", "gebühr") ?: t.typeText.ifEmpty { "Entgelt" }
        val key = k.replaceFirstChar { it.uppercaseChar() }
        kinds[key] = (kinds[key] ?: 0) + t.amount.cents
    }
    return CostSummary(Money(items.sumOf { it.amount.cents }), items, kinds.map { (k, v) -> CostKind(k, Money(v)) }.sortedBy { it.sum.cents })
}

// ---------------- Aufteilung ----------------

object Regions {
    const val GERMANY = "Deutschland"
    const val EUROPE = "Europa"
    const val NORTH_AMERICA = "Nordamerika"
    const val ASIA_PACIFIC = "Asien/Pazifik"
    const val EMERGING = "Schwellenländer"
    const val WORLD = "Welt (gemischt)"
    const val OTHER = "Sonstige"
    val ALL = listOf(GERMANY, EUROPE, NORTH_AMERICA, ASIA_PACIFIC, EMERGING, WORLD, OTHER)

    /** Branche ohne Zuordnung: Fonds gelten als breit gestreut. */
    const val SECTOR_BROAD = "breit gestreut"
    const val SECTOR_NONE = "nicht zugeordnet"

    /** Vorschläge für die Branche (wie in der Finance Console). */
    val SECTORS = listOf("Technologie", "Gesundheit", "Finanzen", "Industrie", "Konsum", "Energie", "Versorger", "Immobilien", "Rohstoffe", "Telekommunikation", SECTOR_BROAD)
}

private val COUNTRY_REGION = mapOf(
    "DE" to Regions.GERMANY, "US" to Regions.NORTH_AMERICA, "CA" to Regions.NORTH_AMERICA, "JP" to Regions.ASIA_PACIFIC, "AU" to Regions.ASIA_PACIFIC,
    "HK" to Regions.ASIA_PACIFIC, "SG" to Regions.ASIA_PACIFIC, "KR" to Regions.ASIA_PACIFIC, "TW" to Regions.EMERGING, "CN" to Regions.EMERGING,
    "IN" to Regions.EMERGING, "BR" to Regions.EMERGING, "MX" to Regions.EMERGING, "ZA" to Regions.EMERGING,
)
private val EUROPE_CC = setOf("AT", "BE", "CH", "DK", "ES", "FI", "FR", "GB", "IE", "IT", "LU", "NL", "NO", "PT", "SE")
private val R_EM = jsRegex("""emerging|em imi|schwellen|\bem\b""")
private val R_WORLD = jsRegex("""all.?world|acwi|world|global|welt""")
private val R_DE = jsRegex("""dax|germany|deutschland|mdax|sdax""")
private val R_EU = jsRegex("""europe|euro stoxx|stoxx 600|europa|emu|eurozone""")
private val R_US = jsRegex("""s&p|usa|\bus\b|nasdaq|north america|dow jones|russell""")
private val R_ASIA = jsRegex("""japan|pacific|asia|china|india|korea""")
private val R_ASIA_EM = jsRegex("""china|india|korea""")

/** Region aus Name (Fonds) bzw. ISIN-Land (Einzelwerte), wie `autoRegion` in der Finance Console. */
fun autoRegion(p: Position): String {
    val n = p.name.lowercase()
    if (isFund(p)) {
        return when {
            R_EM.containsMatchIn(n) -> Regions.EMERGING
            R_WORLD.containsMatchIn(n) -> Regions.WORLD
            R_DE.containsMatchIn(n) -> Regions.GERMANY
            R_EU.containsMatchIn(n) -> Regions.EUROPE
            R_US.containsMatchIn(n) -> Regions.NORTH_AMERICA
            R_ASIA.containsMatchIn(n) -> if (R_ASIA_EM.containsMatchIn(n)) Regions.EMERGING else Regions.ASIA_PACIFIC
            else -> Regions.WORLD
        }
    }
    val cc = p.isin.take(2)
    COUNTRY_REGION[cc]?.let { return it }
    return if (cc in EUROPE_CC) Regions.EUROPE else Regions.OTHER
}

object AssetTypes {
    const val ETF = "ETF"
    const val FUND = "Fonds"
    const val BOND = "Anleihe"
    const val CERTIFICATE = "Zertifikat/ETC"
    const val SHARE = "Aktie"
    const val OTHER = "Sonstige"
}

private val T_ETF_NAME = jsRegex("""\betf\b|ucits etf""")
private val T_FUND_NAME = Regex("""fonds|fund""")
private val T_BOND_NAME = Regex("""anleihe|bond""")
private val T_CERT = Regex("""ETC|CERT|WARRANT""")
private val T_SHARE = Regex("""SHARE|STOCK""")

/** Wertpapierart für die Aufteilung, wie `autoType` in der Finance Console. */
fun autoType(p: Position): String {
    val t = p.typeText.uppercase()
    val n = p.name.lowercase()
    return when {
        "ETF" in t || T_ETF_NAME.containsMatchIn(n) -> AssetTypes.ETF
        "FUND" in t || T_FUND_NAME.containsMatchIn(n) -> AssetTypes.FUND
        "BOND" in t || T_BOND_NAME.containsMatchIn(n) -> AssetTypes.BOND
        T_CERT.containsMatchIn(t) -> AssetTypes.CERTIFICATE
        T_SHARE.containsMatchIn(t) || t.isEmpty() -> AssetTypes.SHARE
        else -> AssetTypes.OTHER
    }
}

/** Eigene Zuordnung einer Position (Schlüssel ISIN, sonst WKN); leere Felder = automatisch. */
data class PositionMeta(val region: String = "", val sector: String = "")

data class AllocationRow(val key: String, val position: Position, val value: Money, val type: String, val region: String, val regionAuto: Boolean, val sector: String)
data class AllocationSlice(val label: String, val value: Money, val pct: Double)
data class RebalanceHint(val region: String, val target: Double, val actual: Double, val diffPct: Double, val diffEur: Double) {
    val diffMoney: Money get() = euroMoney(diffEur)
    /** Ohne Zielvorgabe für diese Region. */
    val untargeted: Boolean get() = target == 0.0 && diffPct == -actual
}

data class Allocation(
    val total: Money,
    val rows: List<AllocationRow>,
    val type: List<AllocationSlice>,
    val region: List<AllocationSlice>,
    val sector: List<AllocationSlice>,
    val hints: List<RebalanceHint>,
    val targetSum: Double,
)

/** Schlüssel einer Position für die eigene Zuordnung (wie in der Finance Console: ISIN, sonst WKN). */
fun Position.metaKey(): String = isin.ifEmpty { wkn }

/** Aufteilung nach Art, Region und Branche (Branche nur manuell bzw. „breit gestreut“ für Fonds) + Umschicht-Hinweise. */
fun allocation(positions: List<Position>, meta: Map<String, PositionMeta> = emptyMap(), targets: Map<String, Double> = emptyMap()): Allocation {
    val total = positions.sumOf { it.currentValue.cents }
    val rows = positions.map { p ->
        val key = p.metaKey()
        val m = meta[key] ?: PositionMeta()
        AllocationRow(
            key, p, p.currentValue, autoType(p),
            region = m.region.ifEmpty { autoRegion(p) },
            regionAuto = m.region.isEmpty(),
            sector = m.sector.ifEmpty { if (isFund(p)) Regions.SECTOR_BROAD else Regions.SECTOR_NONE },
        )
    }
    fun by(f: (AllocationRow) -> String): List<AllocationSlice> {
        val mm = LinkedHashMap<String, Long>()
        for (r in rows) mm[f(r)] = (mm[f(r)] ?: 0) + r.value.cents
        return mm.map { (label, v) -> AllocationSlice(label, Money(v), if (total != 0L) v.toDouble() / total * 100 else 0.0) }
            .sortedByDescending { it.value.cents }
    }
    val region = by { it.region }
    val hints = mutableListOf<RebalanceHint>()
    val tgtSum = targets.values.sum()
    val totalEur = total / 100.0
    if (tgtSum > 0) {
        for ((reg, tp) in targets) {
            val act = region.firstOrNull { it.label == reg }?.pct ?: 0.0
            val diff = tp - act
            if (abs(diff) >= 5) hints += RebalanceHint(reg, tp, act, diff, diff / 100 * totalEur)
        }
        for (r in region) if (r.label !in targets && r.pct >= 5) hints += RebalanceHint(r.label, 0.0, r.pct, -r.pct, -(r.value.cents / 100.0))
    }
    return Allocation(Money(total), rows, by { it.type }, region, by { it.sector }, hints, tgtSum)
}
