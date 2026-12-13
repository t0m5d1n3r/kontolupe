package io.github.t0m5d1n3r.kontolupe.core.bank

import io.github.t0m5d1n3r.kontolupe.core.bank.FakeBank.Companion.CREDS
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PostboxFetcherTest {

    @Test
    fun listsDocumentsAndLoadsContentWithoutNewTan() = runTest {
        val bank = FakeBank()
        val guard = TanGuard(MemoryGuardStore())
        val client = bank.client(guard)
        client.login(CREDS)
        val challengesBefore = bank.count("/validate")
        val postbox = PostboxFetcher(client)

        val docs = postbox.list()
        assertEquals(listOf("DOC1", "DOC2"), docs.map { it.id })
        val d1 = docs[0]
        assertEquals(LocalDate(2026, 11, 2), d1.created)
        assertTrue(d1.unread)
        assertTrue(docs[1].advertisement)
        assertTrue(docs[1].isHtml)

        val bytes = postbox.content(d1)
        assertEquals("%PDF-1.4 DOC1", bytes.decodeToString())
        val req = bank.requests.last()
        assertEquals("application/pdf", req.headers["Accept"])
        assertTrue(req.binary)
        // keine weitere TAN-Anforderung, Sperrschutz unverändert
        assertEquals(challengesBefore, bank.count("/validate"))
        assertEquals(0, guard.state.openChallenges)
    }

    @Test
    fun fallsBackToSmallerPages() = runTest {
        val bank = FakeBank().apply { rejectLargeDocPages = true }
        val client = bank.client()
        client.login(CREDS)
        assertEquals(2, PostboxFetcher(client).list().size)
        assertTrue(bank.requests.any { "paging-count=100" in it.url })
    }

    @Test
    fun documentAskingForTanIsNotAnswered() = runTest {
        val bank = FakeBank().apply { documentNeedsTan = true }
        val client = bank.client()
        client.login(CREDS)
        val postbox = PostboxFetcher(client)
        val doc = postbox.list().first()
        val e = assertFailsWith<BankException.Server> { postbox.content(doc) }
        assertEquals(BankOperation.DOCUMENT, e.operation)
        assertEquals(1, bank.count("/validate"))
        assertEquals(1, bank.count("/sessions/SID1", "PATCH"))
    }

    @Test
    fun needsLogin() = runTest {
        val client = FakeBank().client()
        assertFailsWith<BankException.NotLoggedIn> { PostboxFetcher(client).list() }
    }
}
