package io.github.t0m5d1n3r.kontolupe.core

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class FormatTest {
    private val nbsp = " "
    private val minus = "−"

    @Test
    fun money() {
        assertEquals("0,00${nbsp}€", Format.money(Money.ZERO))
        assertEquals("0,05${nbsp}€", Format.money(Money(5)))
        assertEquals("999,99${nbsp}€", Format.money(Money(99_999)))
        assertEquals("1.234,56${nbsp}€", Format.money(Money(123_456)))
        assertEquals("1.000.000,00${nbsp}€", Format.money(Money.euros(1_000_000)))
        assertEquals("${minus}12,99${nbsp}€", Format.money(Money.euros(-12, -99)))
        assertEquals("+3.500,00${nbsp}€", Format.money(Money.euros(3500), signed = true))
        assertEquals("0,00${nbsp}€", Format.money(Money.ZERO, signed = true))
        assertEquals("5,00${nbsp}USD", Format.money(Money(500, "USD")))
    }

    @Test
    fun date() {
        assertEquals("05.03.2026", Format.date(LocalDate(2026, 3, 5)))
        assertEquals("März 2026", Format.monthYear(LocalDate(2026, 3, 5)))
    }

    @Test
    fun iban() {
        assertEquals("DE00 1111 2222 3333 4444 55", Format.iban("DE00111122223333444455"))
    }
}
