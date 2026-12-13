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

        /**
         * Liest einen Dezimalbetrag wie ihn die Bank liefert ("4200.5", "-13.99", "1e2" nicht).
         * Mehr als zwei Nachkommastellen werden kaufmännisch gerundet. Ungültige Werte ergeben null.
         */
        fun parse(value: String?, currency: String = "EUR"): Money? =
            parseScaled(value, 2)?.let { Money(it, currency.ifBlank { "EUR" }) }
    }
}

fun Iterable<Money>.sum(): Money = fold(Money.ZERO) { acc, m -> acc + m }

/** Dezimalzahl als ganze Zahl mit [scale] Nachkommastellen (z. B. scale 2: "1.005" -> 101). */
fun parseScaled(value: String?, scale: Int): Long? {
    val s = value?.trim().orEmpty()
    val m = Regex("""^([+-]?)(\d*)(?:[.,](\d*))?$""").matchEntire(s) ?: return null
    val (sign, intPart, fracRaw) = m.destructured
    if (intPart.isEmpty() && fracRaw.isEmpty()) return null
    if (intPart.length > 15) return null
    var factor = 1L
    repeat(scale) { factor *= 10 }
    val frac = fracRaw.padEnd(scale + 1, '0')
    var result = (intPart.ifEmpty { "0" }.toLong()) * factor + (if (scale > 0) frac.take(scale).toLong() else 0L)
    if (frac[scale] >= '5') result += 1
    return if (sign == "-") -result else result
}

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
    /** Vorgemerkt, also noch nicht gebucht. */
    val pending: Boolean = false,
    /** IBAN der Gegenpartei (leer, wenn unbekannt). Erkennt Umbuchungen und wiederkehrende Zahlungen. */
    val counterpartyIban: String = "",
    /** Umsatzart, wie die Bank sie nennt (z. B. „Lastschrift“, „Kartenverfügung“) und ihr Schlüssel. */
    val typeText: String = "",
    val typeKey: String = "",
    /** Mandatsreferenz und Gläubiger-ID bei Lastschriften. */
    val mandateId: String = "",
    val creditorId: String = "",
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
    /** Wertpapierart, wie die Bank sie liefert (z. B. „ETF“, „SHARE“, „FUND“, „CERTIFICATE“); leer, wenn unbekannt. */
    val instrumentType: String = "",
    /** Aktueller Kurs je Stück, falls die Bank ihn liefert. */
    val price: Money? = null,
) {
    val profitLoss: Money get() = currentValue - purchaseValue

    /** Gewinn/Verlust im Verhältnis zum Einstand (0.25 = +25 %), null ohne Einstand. */
    val profitLossRatio: Double? get() = if (purchaseValue.cents == 0L) null else profitLoss.cents.toDouble() / purchaseValue.cents

    /** Wertpapierart als Text für die Auswertungen (wie `instrument.staticData.instrumentType` der Bank). */
    val typeText: String get() = instrumentType.ifEmpty { if (type == InstrumentType.OTHER) "" else type.name }
}

/** Dokument aus der comdirect-Postbox (nur die Angaben der Liste, ohne Inhalt). */
data class PostboxDocument(
    val id: String,
    val name: String,
    /** Erstellungsdatum, null wenn die Bank keins liefert. */
    val created: LocalDate?,
    /** „application/pdf“ oder „text/html“. */
    val mimeType: String,
    val advertisement: Boolean = false,
    /** Noch nicht gelesen (laut Bank). */
    val unread: Boolean = false,
) {
    val isHtml: Boolean get() = mimeType.equals("text/html", ignoreCase = true)
}

/** Alles, was die App für die Anzeige braucht: aus der Bank oder aus den Demo-Daten. */
data class Snapshot(
    val accounts: List<Account>,
    val positions: List<Position>,
    val transactions: List<Transaction>,
    /** Zeitpunkt des Abrufs bei der Bank (Millisekunden seit 1970), null bei Demo-Daten. */
    val fetchedAtMillis: Long? = null,
)
