package io.github.t0m5d1n3r.kontolupe.core.bank

/**
 * Nachgebauter comdirect-Server für Tests. Verhalten über die Felder steuerbar;
 * jede Anfrage wird mitgeschrieben.
 */
class FakeBank {
    var clock = 1_000_000_000_000L
    val requests = mutableListOf<HttpRequest>()

    var passwordStatus = 200
    var passwordBody = """{"access_token":"first","token_type":"bearer","expires_in":599}"""
    var challengeType = "P_TAN_PUSH"
    /** Wie viele Abfragen noch PENDING liefern, bevor die Freigabe kommt (null: nie). */
    var pendingPolls: Int? = 2
    var pushFinalStatus = "AUTHENTICATED"
    var activationStatus = 200
    var refreshStatus = 200
    var dataStatus = 200
    var bookedPages: List<String> = listOf("""{"paging":{"index":0,"matches":0},"values":[]}""")
    var rejectDateFilter = false
    private var pollCount = 0
    private var tokenCounter = 0

    val sleep: suspend (Long) -> Unit = { clock += it }

    /** So viele der nächsten Anfragen scheitern mit einem Verbindungsfehler (z. B. gekappte Verbindung nach App-Wechsel). */
    var dropNextRequests = 0

    val transport = HttpTransport { req ->
        requests += req
        if (dropNextRequests > 0) {
            dropNextRequests--
            throw IllegalStateException("connection reset")
        }
        handle(req)
    }

    fun count(pathPart: String, method: String? = null) =
        requests.count { pathPart in it.url && (method == null || it.method == method) }

    private fun handle(req: HttpRequest): HttpResponse {
        val url = req.url
        val form = req.body.orEmpty()
        return when {
            url.endsWith("/oauth/token") && "grant_type=password" in form -> HttpResponse(passwordStatus, body = passwordBody)
            url.endsWith("/oauth/token") && "grant_type=cd_secondary" in form ->
                HttpResponse(200, body = """{"access_token":"bank${++tokenCounter}","refresh_token":"r$tokenCounter","expires_in":599,"scope":"BANKING_RO"}""")
            url.endsWith("/oauth/token") && "grant_type=refresh_token" in form ->
                if (refreshStatus == 200) HttpResponse(200, body = """{"access_token":"bank${++tokenCounter}","refresh_token":"r$tokenCounter","expires_in":599}""")
                else HttpResponse(refreshStatus, body = """{"error":"invalid_grant"}""")
            url.endsWith("/oauth/revoke") -> HttpResponse(204)
            url.endsWith("/session/clients/user/v1/sessions") && req.method == "GET" ->
                HttpResponse(200, body = """[{"identifier":"SID1","sessionTanActive":false,"activated2FA":false}]""")
            url.endsWith("/sessions/SID1/validate") -> HttpResponse(
                201,
                headers = mapOf(
                    "x-once-authentication-info" to
                        """{"id":"CH1","typ":"$challengeType","challenge":"${if (challengeType == "P_TAN") "iVBORw0KGgo=" else ""}","availableTypes":["P_TAN_PUSH","P_TAN"],"link":{"href":"/api/session/v1/authentications/CH1","rel":"self","method":"GET","type":"application/json"}}""",
                ),
                body = "{}",
            )
            url.endsWith("/session/v1/authentications/CH1") -> {
                val pending = pendingPolls
                val status = if (pending == null || pollCount++ < pending) "PENDING" else pushFinalStatus
                HttpResponse(200, body = """{"status":"$status"}""")
            }
            url.endsWith("/sessions/SID1") && req.method == "PATCH" -> HttpResponse(activationStatus, body = "{}")
            "/accounts/balances" in url -> data(
                """{"values":[
                  {"accountId":"A1","account":{"accountId":"A1","accountDisplayId":"1234567","iban":"DE00111122223333444455","accountType":{"key":"CA","text":"Girokonto"}},"balance":{"value":"4200.5","unit":"EUR"}},
                  {"accountId":"A2","account":{"accountId":"A2","accountDisplayId":"7654321","iban":"DE00999988887777666655","accountType":{"key":"DAS","text":"Tagesgeld PLUS-Konto"}},"balance":{"value":"8000","unit":"EUR"}}
                ]}""",
            )
            "/transactions" in url && "NOTBOOKED" in url -> data(
                if ("/A1/" in url) """{"values":[{"bookingStatus":"NOTBOOKED","amount":{"value":"-12.5","unit":"EUR"},"creditor":{"holderName":"Bäckerei"},"remittanceInfo":"01Kartenzahlung","transactionType":{"key":"CARD_TRANSACTION"},"valutaDate":"2026-12-12"}]}"""
                else """{"values":[]}""",
            )
            "/transactions" in url -> when {
                rejectDateFilter && "min-bookingDate" in url -> HttpResponse(422, body = "{}")
                "/A1/" in url -> data(bookedPages[(Regex("paging-first=(\\d+)").find(url)!!.groupValues[1].toInt() / 500).coerceAtMost(bookedPages.lastIndex)])
                else -> data("""{"paging":{"index":0,"matches":0},"values":[]}""")
            }
            url.endsWith("/brokerage/clients/user/v3/depots") -> data("""{"values":[{"depotId":"D1","depotDisplayId":"999"}]}""")
            "/depots/D1/positions" in url -> data(
                """{"aggregated":{},"values":[
                  {"positionId":"P1","wkn":"A0RPWH","quantity":{"value":"120.5","unit":"XXX"},"currentValue":{"value":"11500","unit":"EUR"},"purchaseValue":{"value":"9000","unit":"EUR"},"profitLossPrevDayAbs":{"value":"35.1","unit":"EUR"},"instrument":{"name":"iShares Core MSCI World UCITS ETF","isin":"IE00B4L5Y983","wkn":"A0RPWH","staticData":{"instrumentType":"ETF"}}}
                ]}""",
            )
            "/messages/clients/user/v2/documents" in url -> when {
                rejectLargeDocPages && "paging-count=500" in url -> HttpResponse(422, body = "{}")
                else -> data(
                    """{"paging":{"index":0,"matches":2},"values":[
                      {"documentId":"DOC1","name":"Finanzreport Nr. 11 per 01.11.2026","dateCreation":"2026-11-02","mimeType":"application/pdf","advertisement":false,"documentMetaData":{"alreadyRead":false}},
                      {"documentId":"DOC2","name":"Werbung","dateCreation":"2026-10-01","mimeType":"text/html","advertisement":true,"documentMetaData":{"alreadyRead":true}}
                    ]}""",
                )
            }
            "/messages/v2/documents/" in url ->
                if (documentNeedsTan) {
                    HttpResponse(200, headers = mapOf("x-once-authentication-info" to """{"id":"CH9","typ":"P_TAN_PUSH"}"""), body = "{}")
                } else {
                    HttpResponse(200, bytes = "%PDF-1.4 ${url.substringAfterLast('/')}".encodeToByteArray())
                }
            else -> HttpResponse(404, body = "{}")
        }
    }

    var rejectLargeDocPages = false
    var documentNeedsTan = false

    private fun data(body: String) = if (dataStatus == 200) HttpResponse(200, body = body) else HttpResponse(dataStatus, body = "{}")

    fun client(guard: TanGuard = TanGuard(MemoryGuardStore())) =
        ComdirectClient(transport, guard, clock = { clock }, sleep = sleep, throttleMs = 0)

    companion object {
        val CREDS = ApiCredentials("User_test", "secret", "12345678", "pin")
    }
}
