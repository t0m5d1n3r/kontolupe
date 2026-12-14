package io.github.t0m5d1n3r.kontolupe.core.bank

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random

/** Eine TAN-Anforderung der Bank. */
data class TanChallenge(
    val id: String,
    /** P_TAN_PUSH, P_TAN (photoTAN-Grafik), M_TAN (SMS) oder TAN_FREI. */
    val type: String,
    val availableTypes: List<String>,
    /** Bei P_TAN die Grafik als Base64-PNG, bei M_TAN die maskierte Handynummer. */
    val challenge: String?,
    val pollPath: String?,
) {
    val isPush: Boolean get() = type == TYPE_PUSH

    companion object {
        const val TYPE_PUSH = "P_TAN_PUSH"
        const val TYPE_PHOTO = "P_TAN"
        const val TYPE_SMS = "M_TAN"
        const val TYPE_FREE = "TAN_FREI"
    }
}

/** Fortschritt der Anmeldung für die Anzeige. */
sealed interface LoginStep {
    data object CheckingCredentials : LoginStep
    data object RequestingTan : LoginStep
    data class AwaitingPush(val deadlineMillis: Long) : LoginStep
    data class AwaitingTan(val challenge: TanChallenge, val attemptsLeft: Int) : LoginStep
    data object Finishing : LoginStep
}

/**
 * Client für die comdirect REST API (nur lesend: Konten, Umsätze, Depot).
 *
 * Ablauf laut Spezifikation: Password-Flow → Session → TAN-Challenge → Session-TAN aktivieren →
 * cd_secondary. Tokens liegen nur im Arbeitsspeicher. Order-Schnittstellen gibt es bewusst nicht.
 */
class ComdirectClient(
    private val transport: HttpTransport,
    private val guard: TanGuard,
    private val clock: () -> Long,
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    random: Random = Random.Default,
    private val pollIntervalMs: Long = 2_500,
    private val pushTimeoutMs: Long = 150_000,
    private val throttleMs: Long = 120,
    private val retryDelayMs: Long = 800,
) {
    private class Tokens(val access: String, val refresh: String?, val expiresAt: Long)

    private var credentials: ApiCredentials? = null
    private var tokens: Tokens? = null
    private val refreshLock = Mutex()
    private var sessionId: String = (1..32).map { "0123456789abcdef"[random.nextInt(16)] }.joinToString("")
    private var lastRequestId = 0L

    val isLoggedIn: Boolean get() = tokens?.let { it.expiresAt > clock() } == true

    /**
     * Meldet an. Startet genau eine TAN-Anforderung und wiederholt nie selbst.
     * [tanInput] wird nur im Ausweichweg (photoTAN-Grafik, mobileTAN) aufgerufen.
     */
    suspend fun login(
        creds: ApiCredentials,
        onStep: (LoginStep) -> Unit = {},
        tanInput: suspend (TanChallenge, attemptsLeft: Int) -> String = { _, _ -> throw BankException.Cancelled() },
    ) {
        guard.checkLoginAllowed()
        tokens = null
        credentials = creds

        // 2.1 Password-Flow
        onStep(LoginStep.CheckingCredentials)
        val first = oauth(
            mapOf(
                "client_id" to creds.clientId,
                "client_secret" to creds.clientSecret,
                "grant_type" to "password",
                "username" to creds.zugangsnummer,
                "password" to creds.pin,
            ),
        )
        val firstToken = first.json["access_token"].string
        if (first.status != 200 || firstToken == null) throw loginError(first.status, first.json)
        guard.onLoginAccepted()

        // 2.2 Session
        val s = raw("GET", "$API/session/clients/user/v1/sessions", firstToken)
        val sid = parseJsonOrNull(s.body).values.firstOrNull()["identifier"].string
        if (!s.ok || sid == null) throw BankException.Server(s.status, BankOperation.SESSION)
        sessionId = sid

        // 2.3 TAN-Challenge anfordern (zählt für den Sperrschutz, bevor die Bank sie sieht)
        onStep(LoginStep.RequestingTan)
        val body = buildJsonObject {
            put("identifier", sid)
            put("sessionTanActive", true)
            put("activated2FA", true)
        }.toString()
        guard.beforeChallenge()
        val v = raw("POST", "$API/session/clients/user/v1/sessions/$sid/validate", firstToken, body = body)
        val info = v.header("x-once-authentication-info")
        if (!v.ok || info == null) throw BankException.Server(v.status, BankOperation.REQUEST_TAN)
        val challenge = parseChallenge(info)

        var tan = ""
        when (challenge.type) {
            TanChallenge.TYPE_PUSH -> pollPush(challenge, firstToken, onStep)
            TanChallenge.TYPE_FREE -> Unit
            else -> {
                val left = guard.tanAttemptsLeft
                if (left <= 0) throw BankException.GuardBlocked(guard.blockReason ?: BlockReason.WrongTans(guard.state.wrongTans))
                onStep(LoginStep.AwaitingTan(challenge, left))
                tan = tanInput(challenge, left).trim()
                if (!Regex("^[0-9A-Za-z]{4,12}$").matches(tan)) throw BankException.WrongTan()
            }
        }

        // 2.4 Session-TAN aktivieren
        onStep(LoginStep.Finishing)
        val act = raw(
            "PATCH", "$API/session/clients/user/v1/sessions/$sid", firstToken, body = body,
            extraHeaders = mapOf(
                "x-once-authentication-info" to buildJsonObject { put("id", challenge.id) }.toString(),
                "x-once-authentication" to tan,
            ),
        )
        if (!act.ok) {
            if (!challenge.isPush && act.status in 400..499) {
                guard.onWrongTan()
                throw BankException.WrongTan()
            }
            throw BankException.Server(act.status, BankOperation.ACTIVATE_TAN)
        }
        guard.onChallengeApproved()

        // 2.5 cd_secondary: Banking-Token
        val second = oauth(
            mapOf(
                "client_id" to creds.clientId,
                "client_secret" to creds.clientSecret,
                "grant_type" to "cd_secondary",
                "token" to firstToken,
            ),
        )
        if (second.status != 200 || second.json["access_token"].string == null) {
            throw BankException.Server(second.status, BankOperation.BANKING_ACCESS)
        }
        setTokens(second.json)
    }

    /** Erneuert den Token rechtzeitig. Ohne Erfolg gilt die Verbindung als beendet. */
    suspend fun keepAlive(minRemainingMs: Long = 150_000) {
        val t = tokens ?: return
        if (t.expiresAt - clock() < minRemainingMs) refresh()
    }

    /** Meldet ab und widerruft den Token bei der Bank. Fehler dabei sind egal. */
    suspend fun logout() {
        val t = tokens
        tokens = null
        if (t != null) {
            try {
                transport.execute(
                    HttpRequest(
                        "DELETE", REVOKE,
                        headers = mapOf("Accept" to "application/json", "Authorization" to "Bearer ${t.access}"),
                        contentType = "application/x-www-form-urlencoded",
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Widerruf ist ein Gefallen an die Bank; der Token verfällt ohnehin nach 10 Minuten.
            }
        }
    }

    /** GET auf die Banking-API, mit Token-Erneuerung. */
    suspend fun get(path: String, query: Map<String, String> = emptyMap(), what: BankOperation): JsonElement? {
        sleep(throttleMs) // comdirect erlaubt etwa 10 Anfragen pro Sekunde
        val token = validToken()
        val q = if (query.isEmpty()) "" else "?" + query.entries.joinToString("&") { urlEncode(it.key) + "=" + urlEncode(it.value) }
        val r = readOnly { raw("GET", API + path + q, token) }
        if (r.status == 401) {
            tokens = null
            throw BankException.SessionExpired()
        }
        if (!r.ok) throw BankException.Server(r.status, what)
        return parseJsonOrNull(r.body)
    }

    /**
     * GET auf die Banking-API mit binärer Antwort (z. B. ein PDF aus der Postbox), in der bestehenden Sitzung.
     * Fordert nie eine TAN an: Verlangt die Bank eine, endet der Abruf mit [BankException.Server].
     */
    suspend fun getBytes(path: String, accept: String, what: BankOperation): ByteArray {
        sleep(throttleMs)
        val token = validToken()
        val r = readOnly { raw("GET", API + path, token, extraHeaders = mapOf("Accept" to accept), binary = true) }
        if (r.status == 401) {
            tokens = null
            throw BankException.SessionExpired()
        }
        if (!r.ok || r.header("x-once-authentication-info") != null) throw BankException.Server(r.status, what)
        return r.bytes ?: r.body.encodeToByteArray()
    }

    // ---------------------------------------------------------------- intern

    /**
     * Lesender Abruf mit genau einer Wiederholung bei Netzwerkfehlern. Typischer Fall: Während der Freigabe
     * in der photoTAN-App lag Kontolupe im Hintergrund und Android hat die offene Verbindung gekappt –
     * der erste Abruf danach scheitert, ein zweiter über eine neue Verbindung klappt. Gilt nur für GET
     * (ändert nichts bei der Bank); Anmeldung und TAN-Schritte werden weiterhin nie wiederholt.
     */
    private suspend fun readOnly(request: suspend () -> HttpResponse): HttpResponse = try {
        request()
    } catch (_: BankException.Network) {
        sleep(retryDelayMs)
        request()
    }

    private suspend fun validToken(): String {
        val t = tokens ?: throw BankException.NotLoggedIn()
        if (t.expiresAt - clock() < 90_000) refresh()
        return tokens?.access ?: throw BankException.SessionExpired()
    }

    private suspend fun refresh() = refreshLock.withLock {
        val t = tokens ?: throw BankException.NotLoggedIn()
        if (t.expiresAt - clock() >= 150_000) return@withLock // schon erneuert
        val c = credentials ?: throw BankException.NotLoggedIn()
        val refreshToken = t.refresh ?: run { tokens = null; throw BankException.SessionExpired() }
        val r = oauth(
            mapOf(
                "client_id" to c.clientId,
                "client_secret" to c.clientSecret,
                "grant_type" to "refresh_token",
                "refresh_token" to refreshToken,
            ),
        )
        if (r.status != 200 || r.json["access_token"].string == null) {
            tokens = null
            throw BankException.SessionExpired()
        }
        setTokens(r.json)
    }

    private fun setTokens(j: JsonElement?) {
        val expiresIn = j["expires_in"].string?.toLongOrNull() ?: 599
        tokens = Tokens(
            access = j["access_token"].string ?: throw BankException.Protocol("token missing"),
            refresh = j["refresh_token"].string,
            expiresAt = clock() + expiresIn * 1000,
        )
    }

    private suspend fun pollPush(challenge: TanChallenge, token: String, onStep: (LoginStep) -> Unit) {
        val path = challenge.pollPath ?: throw BankException.Protocol("push challenge without poll link")
        val url = when {
            path.startsWith("https://") -> path
            path.startsWith("/api") -> HOST + path
            else -> API + (if (path.startsWith("/")) path else "/$path")
        }
        val deadline = clock() + pushTimeoutMs
        onStep(LoginStep.AwaitingPush(deadline))
        while (clock() < deadline) {
            sleep(pollIntervalMs)
            val r = try {
                raw("GET", url, token)
            } catch (_: BankException.Network) {
                continue // kurzer Netzaussetzer während des Wartens: weiter abfragen
            }
            val status = parseJsonOrNull(r.body)["status"].string ?: "PENDING"
            when (status) {
                "AUTHENTICATED" -> return
                "PENDING" -> Unit
                else -> throw BankException.PushRejected(status)
            }
        }
        throw BankException.PushTimeout()
    }

    private fun parseChallenge(header: String): TanChallenge {
        val j = parseJsonOrNull(header) ?: throw BankException.Protocol("unreadable TAN challenge")
        return TanChallenge(
            id = j["id"].string ?: throw BankException.Protocol("TAN challenge without id"),
            type = j["typ"].string ?: "",
            availableTypes = j["availableTypes"].array.mapNotNull { it.string },
            challenge = j["challenge"].string,
            pollPath = j["link"]["href"].string,
        )
    }

    private fun loginError(status: Int, j: JsonElement?): BankException {
        val error = j["error"].string.orEmpty()
        val description = j["error_description"].string.orEmpty().lowercase()
        return when {
            error == "invalid_client" || status == 401 -> BankException.InvalidClient()
            listOf("gesperrt", "locked", "blocked", "sperre").any { it in description } -> BankException.AccountLocked()
            error == "invalid_grant" || status == 400 -> BankException.InvalidLogin(guard.onLoginRejected())
            else -> BankException.Server(status, BankOperation.LOGIN)
        }
    }

    private class OAuthResult(val status: Int, val json: JsonElement?)

    private suspend fun oauth(form: Map<String, String>): OAuthResult {
        val r = send(
            HttpRequest(
                "POST", OAUTH,
                headers = mapOf("Accept" to "application/json"),
                body = formEncode(form),
                contentType = "application/x-www-form-urlencoded",
            ),
        )
        return OAuthResult(r.status, parseJsonOrNull(r.body))
    }

    private suspend fun raw(
        method: String,
        url: String,
        token: String,
        body: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        binary: Boolean = false,
    ): HttpResponse = send(
        HttpRequest(
            method, url,
            headers = mapOf(
                "Accept" to "application/json",
                "Authorization" to "Bearer $token",
                "x-http-request-info" to requestInfo(),
            ) + extraHeaders,
            body = body,
            contentType = if (body != null) "application/json" else null,
            binary = binary,
        ),
    )

    private suspend fun send(request: HttpRequest): HttpResponse = try {
        transport.execute(request)
    } catch (e: CancellationException) {
        throw e
    } catch (e: BankException) {
        throw e
    } catch (e: Exception) {
        throw BankException.Network(e)
    }

    private fun requestInfo(): String {
        var id = clock() % 1_000_000_000
        if (id <= lastRequestId) id = lastRequestId + 1
        lastRequestId = id
        return buildJsonObject {
            put(
                "clientRequestId",
                buildJsonObject {
                    put("sessionId", sessionId)
                    put("requestId", id.toString().padStart(9, '0').takeLast(9))
                },
            )
        }.toString()
    }

    companion object {
        const val HOST = "https://api.comdirect.de"
        const val API = "$HOST/api"
        const val OAUTH = "$HOST/oauth/token"
        const val REVOKE = "$HOST/oauth/revoke"
    }
}
