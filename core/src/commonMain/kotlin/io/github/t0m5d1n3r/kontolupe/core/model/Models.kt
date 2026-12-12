package io.github.t0m5d1n3r.kontolupe.core.model

import kotlinx.datetime.LocalDate

/** Geldbetrag in Cent. Ganzzahlig, damit beim Rechnen keine Rundungsfehler entstehen. */
data class Money(val cents: Long, val currency: String = "EUR") : Comparable<Money> {
    operator fun plus(other: Money): Money = Money(cents + other.cents, currency)
    operator fun minus(other: Money): Money = Money(cents - other.cents, currency)
    operator fun unaryMinus(): Money = Money(-cents, currency)
    override fun compareTo(other: Money): Int = cents.compareTo(other.cents)

    val isNegative: Boolean get() = cents < 0

    companion object {
        val ZERO = Money(0)
        fun euros(euros: Long, cents: Long = 0): Money = Money(euros * 100 + cents)
    }
}

fun Iterable<Money>.sum(): Money = fold(Money.ZERO) { acc, m -> acc + m }

enum class AccountType { GIRO, TAGESGELD, OTHER }

data class Account(
    val id: String,
    val displayId: String,
    val iban: String,
    val type: AccountType,
    val label: String,
    val balance: Money,
)

enum class TransactionKind { TRANSFER, DIRECT_DEBIT, CARD, DIVIDEND, FEE }

data class Transaction(
    val reference: String,
    val accountId: String,
    val bookingDate: LocalDate,
    val amount: Money,
    val counterparty: String,
    val purpose: String,
    val kind: TransactionKind,
)

enum class InstrumentType { ETF, SHARE, FUND, BOND, OTHER }

data class Position(
    val id: String,
    val name: String,
    val isin: String,
    val wkn: String,
    val type: InstrumentType,
    /** Stückzahl in Tausendstel, damit auch Bruchstücke exakt bleiben. */
    val quantityMilli: Long,
    val currentValue: Money,
    val purchaseValue: Money,
    val changeToday: Money,
) {
    val profitLoss: Money get() = currentValue - purchaseValue
}

/** Alles, was die App für die Anzeige braucht: aus der Bank oder aus den Demo-Daten. */
data class Snapshot(
    val accounts: List<Account>,
    val positions: List<Position>,
    val transactions: List<Transaction>,
)
