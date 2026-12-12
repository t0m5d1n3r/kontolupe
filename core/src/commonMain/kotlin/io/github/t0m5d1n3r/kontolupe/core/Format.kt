package io.github.t0m5d1n3r.kontolupe.core

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.number
import kotlin.math.abs

/**
 * Deutsche Formatierung ohne Plattform-APIs, damit Android und iPhone exakt gleich anzeigen.
 */
object Format {
    private const val MINUS = "−" // echtes Minuszeichen statt Bindestrich
    private const val NBSP = " "

    /** 123456 Cent → "1.234,56 €"; mit [signed] bekommen positive Beträge ein "+". */
    fun money(m: Money, signed: Boolean = false): String {
        val absCents = abs(m.cents)
        val euros = groupThousands(absCents / 100)
        val cents = (absCents % 100).toString().padStart(2, '0')
        val sign = when {
            m.cents < 0 -> MINUS
            signed && m.cents > 0 -> "+"
            else -> ""
        }
        return "$sign$euros,$cents$NBSP${symbol(m.currency)}"
    }

    /** 2026-12-05 → "05.12.2026" */
    fun date(d: LocalDate): String =
        "${d.day.toString().padStart(2, '0')}.${d.month.number.toString().padStart(2, '0')}.${d.year}"

    /** 2026-12-05 → "Dezember 2026" */
    fun monthYear(d: LocalDate): String = "${monthName(d.month)} ${d.year}"

    /** DE00111122223333444455 → "DE00 1111 2222 3333 4444 55" */
    fun iban(iban: String): String = iban.replace(" ", "").chunked(4).joinToString(" ")

    private fun groupThousands(value: Long): String =
        value.toString().reversed().chunked(3).joinToString(".").reversed()

    private fun symbol(currency: String): String = if (currency == "EUR") "€" else currency

    private fun monthName(m: Month): String = when (m) {
        Month.JANUARY -> "Januar"
        Month.FEBRUARY -> "Februar"
        Month.MARCH -> "März"
        Month.APRIL -> "April"
        Month.MAY -> "Mai"
        Month.JUNE -> "Juni"
        Month.JULY -> "Juli"
        Month.AUGUST -> "August"
        Month.SEPTEMBER -> "September"
        Month.OCTOBER -> "Oktober"
        Month.NOVEMBER -> "November"
        Month.DECEMBER -> "Dezember"
    }
}
