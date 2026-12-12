package io.github.t0m5d1n3r.kontolupe.core

import io.github.t0m5d1n3r.kontolupe.core.demo.DemoData
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DemoDataTest {
    private val today = LocalDate(2026, 12, 12)
    private val snapshot = DemoData.snapshot(today)

    @Test
    fun noFutureBookingsAndNewestFirst() {
        val dates = snapshot.transactions.map { it.bookingDate }
        assertTrue(dates.all { it <= today })
        assertEquals(dates.sortedDescending(), dates)
    }

    @Test
    fun coversFourteenMonths() {
        val months = snapshot.transactions.map { it.bookingDate.year * 12 + it.bookingDate.month.ordinal }.toSet()
        assertEquals(14, months.size)
    }

    @Test
    fun referencesAreUnique() {
        val refs = snapshot.transactions.map { it.reference }
        assertEquals(refs.size, refs.toSet().size)
    }

    @Test
    fun summary() {
        val s = snapshot.summarize(today)
        assertEquals(Money.euros(12200, 50), s.cash)
        assertEquals(Money.euros(16300), s.depot)
        assertEquals(Money.euros(28500, 50), s.netWorth)
        assertEquals(Money.euros(2600), s.depotProfitLoss)
        assertEquals(Money.euros(42), s.depotChangeToday)
        // 1.12.–12.12.: Gehalt, Miete, REWE (3., 10.), Netflix, Spotify, Kita sowie
        // Fitnessstudio und zweimal Strom (2. und 3.12.); Dividende (20.) liegt noch in der Zukunft
        assertEquals(Money.euros(3500), s.monthIncome)
        val expected = -(1200_00L + 63_00 + 70_00 + 13_99 + 10_99 + 250_00 + 29_90 + 79_00 + 79_00)
        assertEquals(Money(expected), s.monthExpenses)
    }
}
