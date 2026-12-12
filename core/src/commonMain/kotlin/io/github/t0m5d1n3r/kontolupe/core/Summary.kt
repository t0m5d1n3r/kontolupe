package io.github.t0m5d1n3r.kontolupe.core

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.model.sum
import kotlinx.datetime.LocalDate

data class Summary(
    val cash: Money,
    val depot: Money,
    val depotProfitLoss: Money,
    val depotChangeToday: Money,
    val monthIncome: Money,
    val monthExpenses: Money,
) {
    val netWorth: Money get() = cash + depot
    val monthBalance: Money get() = monthIncome + monthExpenses
}

/** Kennzahlen für die Übersicht. [today] bestimmt den laufenden Monat. */
fun Snapshot.summarize(today: LocalDate): Summary {
    val month = transactions.filter { it.bookingDate.year == today.year && it.bookingDate.month == today.month }
    return Summary(
        cash = accounts.map { it.balance }.sum(),
        depot = positions.map { it.currentValue }.sum(),
        depotProfitLoss = positions.map { it.profitLoss }.sum(),
        depotChangeToday = positions.map { it.changeToday }.sum(),
        monthIncome = month.filter { !it.amount.isNegative }.map { it.amount }.sum(),
        monthExpenses = month.filter { it.amount.isNegative }.map { it.amount }.sum(),
    )
}
