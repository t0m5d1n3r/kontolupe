package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToLong

/*
 * Auswertungen für die Planung, 1:1 aus der Finance Console übernommen
 * (app/public/shared.mjs: summarize, recurring; app/public/insights.mjs: budgetStatus, radar, forecast, goalStatus).
 * Gerechnet wird wie dort mit Euro als Gleitkommazahl; Ergebnisse werden auf Cent gerundet (wie Math.round).
 */

// ---------------- Helfer ----------------

/** Euro-Betrag (Gleitkomma) auf ganze Cent gerundet, halbe Cent aufwärts wie `Math.round` in JavaScript. */
fun euroMoney(euros: Double): Money = Money(floor(euros * 100 + 0.5).toLong())

internal val Transaction.euros: Double get() = amount.cents / 100.0

/** Erster Tag des Monats; dient als Monatsschlüssel. */
fun LocalDate.monthStart(): LocalDate = LocalDate(year, month, 1)

fun LocalDate.daysInMonth(): Int = monthStart().daysUntil(monthStart().plus(1, DateTimeUnit.MONTH))

internal fun LocalDate.addDays(n: Int): LocalDate = plus(n, DateTimeUnit.DAY)

private fun median(xs: List<Double>): Double {
    if (xs.isEmpty()) return 0.0
    val s = xs.sorted()
    val m = s.size shr 1
    return if (s.size % 2 == 1) s[m] else (s[m - 1] + s[m]) / 2
}

/** Schlüssel für Zahlungen an dieselbe Gegenpartei: IBAN, sonst Name (wie `recKey` in der Finance Console). */
fun recKey(t: Transaction): String =
    t.counterpartyIban.ifEmpty { t.counterparty }.lowercase().replace(Regex("""\s+"""), " ").trim()

// ---------------- Monatsauswertung ----------------

data class CategoryTotal(val cat: String, val sum: Money, val count: Int)
data class MonthTotal(val month: LocalDate, val income: Money, val expenses: Money)

data class TransactionSummary(
    val income: Money,
    val expenses: Money,
    val count: Int,
    val months: List<MonthTotal>,
    /** Nach Summe aufsteigend: größte Ausgaben zuerst, Einnahmen am Ende. */
    val categories: List<CategoryTotal>,
) {
    val net: Money get() = income + expenses
}

fun summarize(txs: List<Transaction>, categorizer: Categorizer): TransactionSummary {
    val months = LinkedHashMap<LocalDate, LongArray>()
    val cats = LinkedHashMap<String, LongArray>()
    var inSum = 0L
    var outSum = 0L
    for (t in txs) {
        val a = t.amount.cents
        val mo = months.getOrPut(t.bookingDate.monthStart()) { LongArray(2) }
        if (a >= 0) { mo[0] += a; inSum += a } else { mo[1] += a; outSum += a }
        val co = cats.getOrPut(categorizer.categorize(t)) { LongArray(2) }
        co[0] += a
        co[1]++
    }
    return TransactionSummary(
        income = Money(inSum),
        expenses = Money(outSum),
        count = txs.size,
        months = months.map { (m, v) -> MonthTotal(m, Money(v[0]), Money(v[1])) }.sortedBy { it.month },
        categories = cats.map { (c, v) -> CategoryTotal(c, Money(v[0]), v[1].toInt()) }.sortedBy { it.sum.cents },
    )
}

// ---------------- Wiederkehrende Zahlungen ----------------

enum class Interval { WEEKLY, MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY }

data class Booking(val date: LocalDate, val euros: Double)

data class RecurringPayment(
    val key: String,
    val name: String,
    val interval: Interval,
    /** Typischer Betrag (Median, positiv) in Euro. */
    val amountEuros: Double,
    val perMonthEuros: Double,
    val count: Int,
    val last: LocalDate,
    val next: LocalDate,
    val gapDays: Double,
    val directDebit: Boolean,
    val history: List<Booking>,
) {
    val amount: Money get() = euroMoney(amountEuros)
    val perMonth: Money get() = euroMoney(perMonthEuros)
}

/** Erkennt wiederkehrende Ausgaben (Abos, Verträge, Daueraufträge) bzw. mit [incoming] wiederkehrende Eingänge. */
fun recurring(txs: List<Transaction>, incoming: Boolean = false): List<RecurringPayment> {
    class Item(val d: LocalDate, val a: Double, val mandate: Boolean)
    class Group(val key: String, val name: String, val items: MutableList<Item> = mutableListOf())

    val groups = LinkedHashMap<String, Group>()
    for (t in txs) {
        val a = t.euros
        if (t.pending || (if (incoming) a <= 0 else a >= 0)) continue
        val key = recKey(t)
        if (key.isEmpty()) continue
        groups.getOrPut(key) { Group(key, t.counterparty.ifEmpty { t.counterpartyIban }) }
            .items += Item(t.bookingDate, abs(a), t.mandateId.isNotEmpty())
    }
    val out = mutableListOf<RecurringPayment>()
    for (g in groups.values) {
        if (g.items.size < 3) continue
        val items = g.items.sortedBy { it.d }
        val gap = median(items.zipWithNext { x, y -> x.d.daysUntil(y.d).toDouble() })
        val amounts = items.map { it.a }
        val med = median(amounts)
        val stable = amounts.count { abs(it - med) <= max(1.0, med * 0.15) }.toDouble() / amounts.size
        val (interval, perMonth) = when {
            gap in 5.0..9.0 -> Interval.WEEKLY to med * 52 / 12
            gap in 25.0..35.0 -> Interval.MONTHLY to med
            gap in 80.0..100.0 -> Interval.QUARTERLY to med / 3
            gap in 170.0..200.0 -> Interval.HALF_YEARLY to med / 6
            gap in 350.0..380.0 -> Interval.YEARLY to med / 12
            else -> continue
        }
        if (stable < 0.6) continue
        val last = items.last()
        out += RecurringPayment(
            key = g.key, name = g.name, interval = interval, amountEuros = med, perMonthEuros = perMonth,
            count = items.size, last = last.d, next = last.d.addDays(floor(gap).toInt()), gapDays = gap,
            directDebit = items.any { it.mandate }, history = items.map { Booking(it.d, it.a) },
        )
    }
    return out.sortedByDescending { it.perMonthEuros }
}

// ---------------- Budgets ----------------

enum class BudgetLevel { GREEN, YELLOW, RED }

data class BudgetRow(
    val cat: String,
    /** Monatsgrenze; 0 = kein Budget gesetzt. */
    val limit: Money,
    val current: Money,
    val previous: Money,
    val lastYear: Money,
    /** Anteil des Budgets, der schon verbraucht ist (1.0 = 100 %), null ohne Budget. */
    val used: Double?,
    /** Hochrechnung auf den ganzen Monat. */
    val projected: Money,
    val level: BudgetLevel?,
)

/** Ausgaben je Kategorie: aktueller Monat, Vormonat, gleicher Monat im Vorjahr – mit Ampel gegen das Monatsbudget. */
fun budgetStatus(txs: List<Transaction>, categorizer: Categorizer, budgets: Map<String, Money>, today: LocalDate): List<BudgetRow> {
    val cur = today.monthStart()
    val prev = cur.minus(1, DateTimeUnit.MONTH)
    val ly = cur.minus(12, DateTimeUnit.MONTH)
    val pace = today.day.toDouble() / today.daysInMonth()
    val sums = LinkedHashMap<String, LongArray>()
    for (t in txs) {
        if (!t.amount.isNegative) continue
        val k = when (t.bookingDate.monthStart()) { cur -> 0; prev -> 1; ly -> 2; else -> continue }
        val c = categorizer.categorize(t)
        if (c == Categories.UMBUCHUNG) continue
        sums.getOrPut(c) { LongArray(3) }[k] += -t.amount.cents
    }
    val cats = LinkedHashSet<String>().apply {
        budgets.filter { it.value.cents > 0 }.keys.forEach(::add)
        addAll(sums.keys)
    }
    return cats.map { cat ->
        val s = sums[cat] ?: LongArray(3)
        val limit = budgets[cat]?.takeIf { it.cents > 0 } ?: Money.ZERO
        val curE = s[0] / 100.0
        val limitE = limit.cents / 100.0
        val projected = if (pace > 0) curE / pace else curE
        val level = if (limit.cents == 0L) {
            null
        } else if (curE > limitE) {
            BudgetLevel.RED
        } else if (curE >= limitE * 0.8 || projected > limitE * 1.1) {
            BudgetLevel.YELLOW
        } else {
            BudgetLevel.GREEN
        }
        BudgetRow(
            cat, limit, Money(s[0]), Money(s[1]), Money(s[2]),
            used = if (limit.cents > 0) curE / limitE else null,
            projected = euroMoney(projected), level = level,
        )
    }.sortedWith(compareByDescending<BudgetRow> { it.limit.cents > 0 }.thenByDescending { it.current.cents })
}

// ---------------- Abo- und Vertrags-Radar ----------------

/** Reihenfolge = Wichtigkeit in der Liste. */
enum class RadarType { DOUBLE, PRICE, CREDITOR, MISSING, NEW, CHEAPER }

enum class RadarLevel { WARN, INFO }

/**
 * Hinweis des Radars. Die Texte baut die Oberfläche in der eingestellten Sprache aus den Feldern.
 * [amount] ist je nach Art der (typische) Betrag, [before]/[after] die Beträge vor und nach einer Preisänderung.
 */
data class RadarAlert(
    val type: RadarType,
    val level: RadarLevel,
    val name: String,
    val key: String,
    val date: LocalDate,
    val dates: List<LocalDate> = listOf(date),
    val amount: Money = Money.ZERO,
    val before: Money = Money.ZERO,
    val after: Money = Money.ZERO,
    /** Preisänderung in Prozent. */
    val changePct: Double = 0.0,
    /** Mehrkosten pro Jahr bei einer Preiserhöhung. */
    val perYear: Money = Money.ZERO,
    val interval: Interval? = null,
    /** Betrag nur ungefähr (schwankende wiederkehrende Zahlung). */
    val approximate: Boolean = false,
)

fun radar(txs: List<Transaction>, today: LocalDate, categorizer: Categorizer = Categorizer()): List<RadarAlert> {
    val booked = txs.filter { !it.pending }
    fun ago(d: LocalDate) = d.daysUntil(today)
    val alerts = mutableListOf<RadarAlert>()
    for (r in recurring(booked)) {
        val h = r.history
        val last = h.last()
        // letzter Preiswechsel: ab wann gilt der aktuelle Betrag, und war der Betrag davor fest?
        fun same(x: Double, y: Double) = abs(x - y) <= max(0.01, y * 0.01)
        var j = h.size - 1
        while (j > 0 && same(h[j - 1].euros, last.euros)) j--
        val prev3 = h.subList(0, j).takeLast(3).map { it.euros }
        val before = if (prev3.isNotEmpty()) median(prev3) else last.euros
        // Preisvergleich nur für feste Beträge (Abos/Verträge), nicht für schwankende Einkäufe
        val fixed = (prev3.size >= 2 && prev3.all { same(it, before) }) || (j == 0 && h.size >= 3)
        val perYear = if (r.amountEuros != 0.0) (r.perMonthEuros / r.amountEuros) * 12 else 12.0
        val base = RadarAlert(RadarType.NEW, RadarLevel.INFO, r.name, r.key, h[0].date, amount = r.amount, interval = r.interval)
        if (!fixed) {
            if (ago(h[0].date) <= 100) alerts += base.copy(approximate = true)
            continue
        }
        val changed = h[j].date
        if (before != 0.0 && last.euros > before * 1.02 && last.euros - before >= 0.5 && ago(changed) <= 120) {
            alerts += RadarAlert(
                RadarType.PRICE, RadarLevel.WARN, r.name, r.key, changed,
                before = euroMoney(before), after = euroMoney(last.euros), changePct = (last.euros / before - 1) * 100,
                perYear = euroMoney((last.euros - before) * perYear), interval = r.interval,
            )
        }
        if (before != 0.0 && last.euros < before * 0.98 && before - last.euros >= 0.5 && ago(changed) <= 120) {
            alerts += RadarAlert(
                RadarType.CHEAPER, RadarLevel.INFO, r.name, r.key, changed,
                before = euroMoney(before), after = euroMoney(last.euros), changePct = (last.euros / before - 1) * 100, interval = r.interval,
            )
        }
        if (ago(h[0].date) <= 100) alerts += base
        if (r.next < today && ago(r.next) > max(10.0, r.gapDays * 0.4) && ago(r.next) < r.gapDays * 2.5) {
            alerts += RadarAlert(RadarType.MISSING, RadarLevel.INFO, r.name, r.key, r.next, amount = r.amount, interval = r.interval)
        }
    }
    // doppelte Abbuchungen: gleicher Empfänger, gleicher Betrag, höchstens 3 Tage auseinander
    val skip = jsRegex("bargeld|geldautomat|gaa|umbuchung|übertrag|uebertrag", ignoreCase = true)
    class Out(val t: Transaction, val d: LocalDate, val k: String)
    val outs = booked
        .filter { it.amount.cents < -99 && ago(it.bookingDate) <= 60 }
        .filter { !skip.containsMatchIn("${it.typeText} ${categorizer.categorize(it)}") }
        .map { Out(it, it.bookingDate, recKey(it) + "|" + formatFixed2(it.euros)) }
        .sortedWith(compareBy<Out> { it.k }.thenBy { it.d })
    for (i in 1 until outs.size) {
        val a = outs[i - 1]
        val b = outs[i]
        if (a.k == b.k && !a.k.startsWith("|") && a.d.daysUntil(b.d) <= 3 && a.t.purpose.isNotEmpty() &&
            (a.t.mandateId.isNotEmpty() || a.t.purpose == b.t.purpose)
        ) {
            alerts += RadarAlert(RadarType.DOUBLE, RadarLevel.WARN, b.t.counterparty, recKey(b.t), b.d, listOf(a.d, b.d), amount = -b.t.amount)
        }
    }
    // neue Lastschrift-Gläubiger (erstmals in den letzten 45 Tagen, bei mindestens 4 Monaten Vorlauf)
    val first = LinkedHashMap<String, Transaction>()
    var oldest = today
    for (t in booked) {
        if (t.bookingDate < oldest) oldest = t.bookingDate
        val id = t.creditorId
        if (id.isEmpty() || !t.amount.isNegative) continue
        val f = first[id]
        if (f == null || t.bookingDate < f.bookingDate) first[id] = t
    }
    if (ago(oldest) > 120) {
        for (t in first.values) {
            if (ago(t.bookingDate) <= 45) {
                alerts += RadarAlert(RadarType.CREDITOR, RadarLevel.INFO, t.counterparty, recKey(t), t.bookingDate, amount = -t.amount)
            }
        }
    }
    return alerts.sortedWith(compareBy<RadarAlert> { it.type.ordinal }.thenByDescending { it.date })
}

/** Wie `Number.toFixed(2)` für Beträge, die aus Cent stammen. */
private fun formatFixed2(euros: Double): String {
    val cents = (euros * 100).roundToLong()
    val sign = if (cents < 0) "-" else ""
    val a = abs(cents)
    return "$sign${a / 100}.${(a % 100).toString().padStart(2, '0')}"
}

// ---------------- Kontostand-Prognose ----------------

data class ForecastEvent(val date: LocalDate, val amount: Money, val name: String)
data class ForecastPoint(val date: LocalDate, val balance: Money)

data class Forecast(
    val start: Money,
    val end: Money,
    val events: List<ForecastEvent>,
    /** Durchschnittliche variable Ausgaben pro Tag (positiv). */
    val varDaily: Money,
    val remaining: Int,
    val sumIn: Money,
    val sumOut: Money,
    val varTotal: Money,
    val points: List<ForecastPoint>,
    val low: Money,
)

/** Erwarteter Kontostand am Monatsende: Saldo + bekannte wiederkehrende Ein-/Ausgänge + durchschnittliche variable Ausgaben. */
fun forecast(balance: Money, txs: List<Transaction>, today: LocalDate, categorizer: Categorizer = Categorizer()): Forecast {
    val booked = txs.filter { !it.pending }
    val end = today.monthStart().plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
    class Ev(val d: LocalDate, val a: Double, val name: String)
    val events = mutableListOf<Ev>()
    val recOut = recurring(booked)
    val recIn = recurring(booked, incoming = true)
    fun plan(r: RecurringPayment, sign: Int) {
        val step = jsRound(r.gapDays)
        var d = r.next
        while (d < today && d.daysUntil(today) > 5) d = d.addDays(step)
        var i = 0
        while (i < 40 && d <= end) {
            events += Ev(if (d < today) today else d, sign * r.amountEuros, r.name)
            d = d.addDays(step)
            i++
        }
    }
    recOut.forEach { plan(it, -1) }
    recIn.forEach { plan(it, 1) }
    // variable Ausgaben: alles Ausgehende der letzten 90 Tage ohne wiederkehrende Empfänger und ohne Umbuchungen
    val recKeys = recOut.map { it.key }.toSet()
    val from = today.addDays(-90)
    val variable = booked.filter {
        it.bookingDate >= from && it.bookingDate < today && it.amount.isNegative &&
            recKey(it) !in recKeys && categorizer.categorize(it) != Categories.UMBUCHUNG
    }.sumOf { -it.euros }
    val varDaily = variable / 90
    val remaining = max(0, today.daysUntil(end))
    val sorted = events.sortedBy { it.d }
    val points = mutableListOf<ForecastPoint>()
    var bal = balance.cents / 100.0
    var low = Double.MAX_VALUE
    for (i in 0..remaining) {
        val d = today.addDays(i)
        for (e in sorted) if (e.d == d) bal += e.a
        if (i > 0) bal -= varDaily
        points += ForecastPoint(d, euroMoney(bal))
        low = minOf(low, bal)
    }
    return Forecast(
        start = balance,
        end = euroMoney(bal),
        events = sorted.map { ForecastEvent(it.d, euroMoney(it.a), it.name) },
        varDaily = euroMoney(varDaily),
        remaining = remaining,
        sumIn = euroMoney(sorted.filter { it.a > 0 }.sumOf { it.a }),
        sumOut = euroMoney(sorted.filter { it.a < 0 }.sumOf { it.a }),
        varTotal = euroMoney(varDaily * remaining),
        points = points,
        low = euroMoney(low),
    )
}

/** `Math.round` aus JavaScript (halbe Werte aufwärts). */
private fun jsRound(x: Double): Int = floor(x + 0.5).toInt()

// ---------------- Sparziele ----------------

/**
 * Sparziel. Mit [accountId] zählt der Saldo des Kontos (z. B. Tagesgeld) als Stand, sonst [saved].
 * [deadline] ist optional; gerechnet wird in ganzen Monaten.
 */
data class Goal(
    val name: String,
    val target: Money,
    val saved: Money = Money.ZERO,
    val accountId: String? = null,
    val deadline: LocalDate? = null,
)

data class GoalStatus(
    val current: Money,
    val target: Money,
    val rest: Money,
    /** Fortschritt 0.0 … 1.0. */
    val pct: Double,
    val months: Int?,
    val perMonth: Money?,
    val done: Boolean,
)

fun goalStatus(g: Goal, balances: Map<String, Money>, today: LocalDate): GoalStatus {
    val current = g.accountId?.let { balances[it] } ?: g.saved
    val target = g.target
    val rest = Money(max(0L, target.cents - current.cents))
    var months: Int? = null
    var perMonth: Money? = null
    if (g.deadline != null) {
        val m = max(0, (g.deadline.year - today.year) * 12 + g.deadline.month.ordinal - today.month.ordinal)
        months = m
        perMonth = if (m > 0) euroMoney(rest.cents / 100.0 / m) else rest
    }
    return GoalStatus(
        current = current,
        target = target,
        rest = rest,
        pct = if (target.cents != 0L) minOf(1.0, current.cents.toDouble() / target.cents) else 0.0,
        months = months,
        perMonth = perMonth,
        done = target.cents > 0 && current >= target,
    )
}
