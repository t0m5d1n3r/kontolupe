package io.github.t0m5d1n3r.kontolupe.core.bank

import io.github.t0m5d1n3r.kontolupe.core.bank.FakeBank.Companion.CREDS
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ComdirectClientTest {

    @Test
    fun pushLoginSucceedsAndResetsGuard() = runTest {
        val bank = FakeBank()
        val store = MemoryGuardStore(GuardState(openChallenges = 1))
        val client = bank.client(TanGuard(store))
        val steps = mutableListOf<LoginStep>()

        client.login(CREDS, onStep = { steps += it })

        assertTrue(client.isLoggedIn)
        assertEquals(GuardState(), store.load())
        assertEquals(3, bank.count("/authentications/CH1"))
        assertTrue(steps.any { it is LoginStep.AwaitingPush })
        // Session-TAN wird mit der Challenge-ID und leerer TAN aktiviert
        val patch = bank.requests.single { it.method == "PATCH" }
        assertEquals("""{"id":"CH1"}""", patch.headers["x-once-authentication-info"])
        assertEquals("", patch.headers["x-once-authentication"])
        // Jede Anfrage trägt die Sitzungskennung der Bank, sobald sie bekannt ist
        assertTrue(patch.headers.getValue("x-http-request-info").contains("\"sessionId\":\"SID1\""))
    }

    @Test
    fun loginRequestsExactlyOneChallenge() = runTest {
        val bank = FakeBank()
        bank.client().login(CREDS)
        assertEquals(1, bank.count("/validate"))
    }

    @Test
    fun credentialsNeverAppearInToString() {
        assertFalse(CREDS.toString().contains("secret"))
        assertFalse(HttpRequest("POST", "https://x/oauth/token?a=b", body = "password=pin").toString().contains("pin"))
    }

    @Test
    fun wrongClientIsReported() = runTest {
        val bank = FakeBank().apply { passwordStatus = 401; passwordBody = """{"error":"invalid_client"}""" }
        assertFailsWith<BankException.InvalidClient> { bank.client().login(CREDS) }
        assertEquals(0, bank.count("/validate"))
    }

    @Test
    fun wrongPinCountsAndBlocksAfterTwo() = runTest {
        val bank = FakeBank().apply { passwordStatus = 400; passwordBody = """{"error":"invalid_grant","error_description":"Bad credentials"}""" }
        val store = MemoryGuardStore()
        val guard = TanGuard(store)
        val e = assertFailsWith<BankException.InvalidLogin> { bank.client(guard).login(CREDS) }
        assertEquals(1, e.failuresInARow)
        assertNotNull(guard.warning)
        assertFailsWith<BankException.InvalidLogin> { bank.client(guard).login(CREDS) }
        // Dritter Versuch geht gar nicht mehr zur Bank
        val before = bank.requests.size
        assertFailsWith<BankException.GuardBlocked> { bank.client(guard).login(CREDS) }
        assertEquals(before, bank.requests.size)
        guard.resetLoginFailures()
        assertNull(guard.blockReason)
    }

    @Test
    fun lockedAccountIsRecognised() = runTest {
        val bank = FakeBank().apply { passwordStatus = 400; passwordBody = """{"error":"invalid_grant","error_description":"Zugang gesperrt"}""" }
        assertFailsWith<BankException.AccountLocked> { bank.client().login(CREDS) }
    }

    @Test
    fun pushTimeoutCountsAsOpenChallenge() = runTest {
        val bank = FakeBank().apply { pendingPolls = null }
        val store = MemoryGuardStore()
        assertFailsWith<BankException.PushTimeout> { bank.client(TanGuard(store)).login(CREDS) }
        assertEquals(1, store.load().openChallenges)
        assertEquals(0, bank.requests.count { it.method == "PATCH" })
        // 150 s Wartezeit bei 2,5 s Abstand
        assertEquals(60, bank.count("/authentications/CH1"))
    }

    @Test
    fun rejectedPushIsReported() = runTest {
        val bank = FakeBank().apply { pushFinalStatus = "REJECTED"; pendingPolls = 0 }
        val e = assertFailsWith<BankException.PushRejected> { bank.client().login(CREDS) }
        assertEquals("REJECTED", e.bankStatus)
    }

    @Test
    fun guardBlocksThirdOpenChallengeBeforeContactingBank() = runTest {
        val bank = FakeBank()
        val guard = TanGuard(MemoryGuardStore(GuardState(openChallenges = 3)))
        assertFailsWith<BankException.GuardBlocked> { bank.client(guard).login(CREDS) }
        assertTrue(bank.requests.isEmpty())
        guard.resetAfterExternalLogin()
        bank.client(guard).login(CREDS)
    }

    @Test
    fun warningFromTwoOpenChallenges() {
        val guard = TanGuard(MemoryGuardStore(GuardState(openChallenges = 2)))
        assertNotNull(guard.warning)
        assertNull(guard.blockReason)
    }

    @Test
    fun photoTanFallbackAsksForTanAndCountsWrongOnes() = runTest {
        val bank = FakeBank().apply { challengeType = "P_TAN"; activationStatus = 422 }
        val store = MemoryGuardStore()
        val guard = TanGuard(store)
        var shown: TanChallenge? = null
        assertFailsWith<BankException.WrongTan> {
            bank.client(guard).login(CREDS, tanInput = { c, left -> shown = c; assertEquals(2, left); "1234567" })
        }
        assertEquals("iVBORw0KGgo=", shown?.challenge)
        assertEquals(1, store.load().wrongTans)
        assertEquals("1234567", bank.requests.single { it.method == "PATCH" }.headers["x-once-authentication"])
        assertFailsWith<BankException.WrongTan> { bank.client(guard).login(CREDS, tanInput = { _, left -> assertEquals(1, left); "7654321" }) }
        assertFailsWith<BankException.GuardBlocked> { bank.client(guard).login(CREDS, tanInput = { _, _ -> "1111111" }) }
    }

    @Test
    fun tokenIsRefreshedBeforeExpiry() = runTest {
        val bank = FakeBank()
        val client = bank.client()
        client.login(CREDS)
        bank.clock += 540_000 // 9 Minuten später
        client.get("/banking/clients/user/v2/accounts/balances", what = BankOperation.ACCOUNTS)
        assertEquals(1, bank.requests.count { "grant_type=refresh_token" in it.body.orEmpty() })
        assertEquals("Bearer bank2", bank.requests.last().headers["Authorization"])
    }

    @Test
    fun failedRefreshEndsSession() = runTest {
        val bank = FakeBank().apply { refreshStatus = 401 }
        val client = bank.client()
        client.login(CREDS)
        bank.clock += 540_000
        assertFailsWith<BankException.SessionExpired> { client.get("/banking/clients/user/v2/accounts/balances", what = BankOperation.ACCOUNTS) }
        assertFalse(client.isLoggedIn)
    }

    @Test
    fun unauthorizedDataCallEndsSession() = runTest {
        val bank = FakeBank()
        val client = bank.client()
        client.login(CREDS)
        bank.dataStatus = 401
        assertFailsWith<BankException.SessionExpired> { client.get("/banking/clients/user/v2/accounts/balances", what = BankOperation.ACCOUNTS) }
        assertFalse(client.isLoggedIn)
    }

    @Test
    fun networkErrorsAreWrapped() = runTest {
        val client = ComdirectClient(HttpTransport { throw IllegalStateException("offline") }, TanGuard(MemoryGuardStore()), clock = { 0 })
        assertFailsWith<BankException.Network> { client.login(CREDS) }
    }

    @Test
    fun dataCallIsRetriedOnceAfterDroppedConnection() = runTest {
        // Nach der Freigabe in der photoTAN-App ist die alte Verbindung oft gekappt
        val bank = FakeBank()
        val client = bank.client()
        client.login(CREDS)
        bank.dropNextRequests = 1
        client.get("/banking/clients/user/v2/accounts/balances", what = BankOperation.ACCOUNTS)
        assertEquals(2, bank.count("/accounts/balances"))
        assertTrue(client.isLoggedIn)
    }

    @Test
    fun dataCallGivesUpAfterSecondNetworkError() = runTest {
        val bank = FakeBank()
        val client = bank.client()
        client.login(CREDS)
        bank.dropNextRequests = 2
        assertFailsWith<BankException.Network> { client.get("/banking/clients/user/v2/accounts/balances", what = BankOperation.ACCOUNTS) }
        assertEquals(2, bank.count("/accounts/balances"))
    }

    @Test
    fun loginStepsAreNeverRetried() = runTest {
        // Ein Verbindungsfehler beim Anfordern der TAN darf keine zweite Challenge auslösen
        val bank = FakeBank()
        var validateCalls = 0
        val client = ComdirectClient(
            HttpTransport { req ->
                if ("/validate" in req.url) {
                    validateCalls++
                    throw IllegalStateException("reset")
                }
                bank.transport.execute(req)
            },
            TanGuard(MemoryGuardStore()), clock = { bank.clock }, sleep = bank.sleep, throttleMs = 0,
        )
        assertFailsWith<BankException.Network> { client.login(CREDS) }
        assertEquals(1, validateCalls)
        assertFalse(client.isLoggedIn)
    }

    @Test
    fun logoutRevokesToken() = runTest {
        val bank = FakeBank()
        val client = bank.client()
        client.login(CREDS)
        client.logout()
        assertFalse(client.isLoggedIn)
        assertEquals("Bearer bank1", bank.requests.single { it.url.endsWith("/oauth/revoke") }.headers["Authorization"])
        assertFailsWith<BankException.NotLoggedIn> { client.get("/x", what = BankOperation.OTHER) }
    }

    @Test
    fun formEncodingEscapesSpecialCharacters() {
        assertEquals("a=b%26c&pin=%C3%A4%20%2B1", formEncode(mapOf("a" to "b&c", "pin" to "ä +1")))
    }
}
