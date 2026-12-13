package io.github.t0m5d1n3r.kontolupe.ui

import android.icu.text.DateFormat
import android.icu.text.NumberFormat
import android.icu.util.Currency
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import java.math.BigDecimal
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale

/**
 * Zahlen, Beträge und Daten in der Sprache der App (ICU des Systems).
 * Die Währung kommt aus den Bankdaten (meist EUR) und wird nicht umgerechnet.
 */
class Fmt(val locale: Locale) {
    private val currencyFormats = HashMap<String, NumberFormat>()
    private val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
    private val monthYearFormat = DateFormat.getInstanceForSkeleton("yMMMM", locale)
    private val timestampFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
    private val quantityFormat = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 3 }

    /** Betrag mit Währung; mit [signed] bekommen positive Beträge ein „+“. Minus als echtes Minuszeichen. */
    fun money(m: Money, signed: Boolean = false): String {
        val nf = currencyFormats.getOrPut(m.currency) {
            NumberFormat.getCurrencyInstance(locale).apply {
                runCatching { currency = Currency.getInstance(m.currency) }
            }
        }
        val text = nf.format(BigDecimal.valueOf(m.cents, 2)).replace('-', MINUS)
        return if (signed && m.cents > 0) "+$text" else text
    }

    fun date(d: LocalDate): String = dateFormat.format(d.toDate())

    /** z. B. „Dezember 2026“, „December 2026“, „2026年12月“. */
    fun monthYear(d: LocalDate): String = monthYearFormat.format(d.toDate())

    /** Zeitpunkt des Datenabrufs. */
    fun timestamp(millis: Long): String = timestampFormat.format(Date(millis))

    /** Stückzahl in Tausendsteln. */
    fun quantity(milli: Long): String = quantityFormat.format(BigDecimal.valueOf(milli, 3))

    /** Anteil (0.25 = 25 %) mit [decimals] Nachkommastellen, in der Schreibweise der Sprache. */
    fun percent(fraction: Double, decimals: Int = 0): String =
        NumberFormat.getPercentInstance(locale).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
        }.format(fraction).replace('-', MINUS)

    /** Zahl mit höchstens [decimals] Nachkommastellen, z. B. Prozentwerte „2,53“. */
    fun number(x: Double, decimals: Int = 2): String =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = decimals
            minimumFractionDigits = 0
        }.format(x).replace('-', MINUS)

    /** Zahl für Eingabefelder ohne Tausendertrennzeichen, z. B. „2,53“. */
    fun plainNumber(x: Double): String =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 4
            isGroupingUsed = false
        }.format(x)

    /** Betrag ohne Währung und Tausendertrennzeichen für Eingabefelder, z. B. „12,50“ oder „300“. */
    fun plainAmount(m: Money): String {
        val abs = kotlin.math.abs(m.cents)
        val sep = android.icu.text.DecimalFormatSymbols.getInstance(locale).decimalSeparator
        val whole = (if (m.cents < 0) "-" else "") + (abs / 100)
        return if (abs % 100 == 0L) whole else whole + sep + (abs % 100).toString().padStart(2, '0')
    }

    private fun LocalDate.toDate(): Date = GregorianCalendar(year, month.number - 1, day, 12, 0).time

    private companion object {
        const val MINUS = '−'
    }
}

/**
 * Liest einen eingegebenen Betrag („300“, „12,50“, „12.5“, „1 000“); Komma und Punkt gelten als Dezimaltrenner.
 * Leere oder ungültige Eingaben ergeben null.
 */
fun parseAmount(text: String): Money? =
    io.github.t0m5d1n3r.kontolupe.core.model.parseScaled(text.filterNot { it.isWhitespace() || it == '\'' || it == '€' }, 2)?.let { Money(it) }

/** Liest eine Zahl wie „2,53“ oder „2.53“; leere oder ungültige Eingaben ergeben null. */
fun parseNumber(text: String): Double? =
    text.trim().replace(',', '.').takeIf { it.matches(Regex("""-?\d{1,6}(\.\d{1,4})?""")) }?.toDoubleOrNull()

/** Formatierer für die aktuelle Sprache der Oberfläche. */
@Composable
fun rememberFmt(): Fmt {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { Fmt(locale) }
}
