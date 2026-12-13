package io.github.t0m5d1n3r.kontolupe.core.bank

import io.github.t0m5d1n3r.kontolupe.core.bank.FakeBank.Companion.CREDS
import io.github.t0m5d1n3r.kontolupe.core.demo.DemoData
import io.github.t0m5d1n3r.kontolupe.core.model.AccountType
import io.github.t0m5d1n3r.kontolupe.core.model.InstrumentType
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.TransactionKind
import io.github.t0m5d1n3r.kontolupe.core.model.parseScaled
import io.github.t0m5d1n3r.kontolupe.core.storage.SnapshotCodec
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SnapshotFetcherTest {
    private val today = LocalDate(2026, 12, 12)

    private fun tx(ref: String, date: String, amount: String) =
        """{"reference":"$ref","bookingStatus":"BOOKED","bookingDate":"$date","amount":{"value":"$amount","unit":"EUR"},""" +
            """"remitter":{"holderName":"Arbeitgeber GmbH"},"creditor":{"holderName":"Vermieter"},""" +
            """"remittanceInfo":"01Miete Dezember                        02Wohnung 3","transactionType":{"key":"DIRECT_DEBIT"}}"""

    @Test
    fun fetchesAccountsTransactionsAndPositions() = runTest {
        val bank = FakeBank().apply {
            bookedPages = listOf("""{"paging":{"index":0,"matches":2},"values":[${tx("R2", "2026-12-02", "-1200")},${tx("R1", "2026-12-01", "3500")}]}""")
        }
        val client = bank.client()
        client.login(CREDS)
        val s = SnapshotFetcher(client) { 42L }.fetch(today)

        assertEquals(2, s.accounts.size)
        assertEquals(AccountType.GIRO, s.accounts[0].type)
        assertEquals(AccountType.TAGESGELD, s.accounts[1].type)
        assertEquals(Money(420050), s.accounts[0].balance)

        // Vormerkung zuerst, dann neueste Buchung
        assertEquals(3, s.transactions.size)
        assertTrue(s.transactions[0].pending)
        assertEquals("Bäckerei", s.transactions[0].counterparty)
        assertEquals(TransactionKind.CARD, s.transactions[0].kind)
        assertEquals("Vermieter", s.transactions[1].counterparty)
        assertEquals("Arbeitgeber GmbH", s.transactions[2].counterparty)
        assertEquals("Miete Dezember Wohnung 3", s.transactions[1].purpose)
        assertEquals(TransactionKind.DIRECT_DEBIT, s.transactions[1].kind)

        val p = s.positions.single()
        assertEquals(InstrumentType.ETF, p.type)
        assertEquals(120_500, p.quantityMilli)
        assertEquals(Money(3510), p.changeToday)
        assertEquals(Money(250_000), p.profitLoss)
        assertEquals(42L, s.fetchedAtMillis)

        val booked = bank.requests.first { "BOOKED" in it.url && "NOTBOOKED" !in it.url && "/A1/" in it.url }
        // 14 Monate, aber mindestens ab 1. Januar des Vorjahres (für die Steuer-Übersicht)
        assertTrue("min-bookingDate=2025-01-01" in booked.url, booked.url)
        assertEquals("ETF", p.instrumentType)
    }

    @Test
    fun pagesUntilAllMatchesAreLoaded() = runTest {
        val full = (1..500).joinToString(",") { tx("A$it", "2026-11-15", "-1") }
        val bank = FakeBank().apply {
            bookedPages = listOf(
                """{"paging":{"index":0,"matches":501},"values":[$full]}""",
                """{"paging":{"index":500,"matches":501},"values":[${tx("B1", "2026-11-01", "-2")}]}""",
            )
        }
        val client = bank.client()
        client.login(CREDS)
        val s = SnapshotFetcher(client) { 0L }.fetch(today)
        assertEquals(501, s.transactions.count { !it.pending })
        assertEquals(2, bank.requests.count { "/A1/transactions" in it.url && "transactionState=BOOKED" in it.url })
    }

    @Test
    fun fallsBackWhenDateFilterIsRejected() = runTest {
        val bank = FakeBank().apply {
            rejectDateFilter = true
            bookedPages = listOf("""{"values":[${tx("R1", "2026-12-01", "10")},${tx("OLD", "2020-01-01", "5")}]}""")
        }
        val client = bank.client()
        client.login(CREDS)
        val s = SnapshotFetcher(client) { 0L }.fetch(today)
        // Alte Buchungen werden lokal weggefiltert
        assertEquals(listOf("R1"), s.transactions.filter { !it.pending }.map { it.reference })
    }

    @Test
    fun parsesDecimalsExactly() {
        assertEquals(420050, parseScaled("4200.5", 2))
        assertEquals(-1399, parseScaled("-13.99", 2))
        assertEquals(101, parseScaled("1.005", 2))
        assertEquals(120_500, parseScaled("120.5", 3))
        assertEquals(1, parseScaled("0.001", 3))
        assertNull(parseScaled("abc", 2))
        assertNull(parseScaled("", 2))
        assertNull(Money.parse(null))
    }

    @Test
    fun purposeDropsLinePrefixes() {
        assertEquals("Miete Dezember Wohnung 3", SnapshotFetcher.purpose("01Miete Dezember                        02Wohnung 3"))
        assertEquals("ohne Praefix", SnapshotFetcher.purpose("ohne   Praefix"))
    }

    @Test
    fun cacheCodecRoundTrips() {
        val s = DemoData.snapshot(today).copy(fetchedAtMillis = 123L)
        val back = SnapshotCodec.decode(SnapshotCodec.encode(s))
        assertEquals(s, back)
    }

    @Test
    fun cacheCodecRejectsGarbage() {
        assertNull(SnapshotCodec.decode("kein json"))
        assertNull(SnapshotCodec.decode("""{"v":99}"""))
    }
}
