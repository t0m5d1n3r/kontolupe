package io.github.t0m5d1n3r.kontolupe.mock

import io.github.t0m5d1n3r.kontolupe.core.bank.HttpRequest
import io.github.t0m5d1n3r.kontolupe.core.bank.HttpResponse
import io.github.t0m5d1n3r.kontolupe.core.bank.HttpTransport
import io.github.t0m5d1n3r.kontolupe.core.demo.DemoData
import io.github.t0m5d1n3r.kontolupe.core.model.AccountType
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.TransactionKind
import io.github.t0m5d1n3r.kontolupe.data.DemoDocuments
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder

/**
 * Nachgebaute comdirect REST API für Tests im Emulator. Das Verhalten wählt man über die PIN:
 *
 * | PIN    | Verhalten                                              |
 * |--------|--------------------------------------------------------|
 * | 0000   | PIN falsch (invalid_grant)                             |
 * | 9999   | Client-ID/Secret falsch (invalid_client)               |
 * | 8888   | Zugang gesperrt                                        |
 * | 1111   | Push wird nie bestätigt (Zeitüberschreitung)           |
 * | 2222   | photoTAN-Grafik statt Push, richtige TAN ist 123456    |
 * | 3333   | Push wird abgelehnt                                    |
 * | 4444   | Anmeldung klappt, Datenabruf meldet Serverfehler       |
 * | andere | Push wird nach etwa 5 Sekunden bestätigt               |
 */
class MockBankTransport : HttpTransport {
    private var pin = ""
    private var polls = 0
    private var tokenNo = 0

    override suspend fun execute(request: HttpRequest): HttpResponse {
        delay(250) // etwas Netzlatenz
        val path = request.url.removePrefix(HOST).substringBefore('?')
        val query = request.url.substringAfter('?', "").split('&').filter { it.contains('=') }
            .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        val form = request.body.orEmpty().split('&').filter { it.contains('=') }
            .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }

        return when {
            path == "/oauth/token" -> oauth(form)
            path == "/oauth/revoke" -> HttpResponse(204)
            path == "/api/session/clients/user/v1/sessions" -> json(JSONArray().put(JSONObject().put("identifier", "MOCKSESSION")))
            path.endsWith("/validate") -> validate()
            path == "/api/session/v1/authentications/MOCKCH" -> poll()
            path == "/api/session/clients/user/v1/sessions/MOCKSESSION" && request.method == "PATCH" -> activate(request)
            pin == "4444" -> HttpResponse(500, body = "{}")
            path == "/api/banking/clients/user/v2/accounts/balances" -> json(accounts())
            path.matches(Regex("/api/banking/v1/accounts/[^/]+/transactions")) -> transactions(path.split('/')[5], query)
            path == "/api/brokerage/clients/user/v3/depots" -> json(JSONObject().put("values", JSONArray().put(JSONObject().put("depotId", "D1"))))
            path == "/api/brokerage/v3/depots/D1/positions" -> json(positions())
            path == "/api/messages/clients/user/v2/documents" -> documents(query)
            path.startsWith("/api/messages/v2/documents/") -> document(path.substringAfterLast('/'))
            else -> HttpResponse(404, body = "{}")
        }
    }

    private fun oauth(form: Map<String, String>): HttpResponse = when (form["grant_type"]) {
        "password" -> {
            pin = form["password"].orEmpty()
            polls = 0
            when (pin) {
                "0000" -> HttpResponse(400, body = """{"error":"invalid_grant","error_description":"Bad credentials"}""")
                "9999" -> HttpResponse(401, body = """{"error":"invalid_client","error_description":"Bad client credentials"}""")
                "8888" -> HttpResponse(400, body = """{"error":"invalid_grant","error_description":"Zugang gesperrt"}""")
                else -> json(JSONObject().put("access_token", "first").put("expires_in", 599))
            }
        }
        "cd_secondary", "refresh_token" -> {
            tokenNo++
            json(JSONObject().put("access_token", "mock$tokenNo").put("refresh_token", "r$tokenNo").put("expires_in", 599).put("scope", "BANKING_RO"))
        }
        else -> HttpResponse(400, body = """{"error":"unsupported_grant_type"}""")
    }

    private fun validate(): HttpResponse {
        val photo = pin == "2222"
        val info = JSONObject()
            .put("id", "MOCKCH")
            .put("typ", if (photo) "P_TAN" else "P_TAN_PUSH")
            .put("availableTypes", JSONArray().put("P_TAN_PUSH").put("P_TAN"))
            .put("link", JSONObject().put("href", "/api/session/v1/authentications/MOCKCH"))
        if (photo) info.put("challenge", PHOTO_TAN_PNG)
        return HttpResponse(201, mapOf("x-once-authentication-info" to info.toString()), "{}")
    }

    private fun poll(): HttpResponse {
        polls++
        val status = when {
            pin == "1111" -> "PENDING"
            pin == "3333" && polls >= 2 -> "REJECTED"
            polls >= 2 -> "AUTHENTICATED"
            else -> "PENDING"
        }
        return json(JSONObject().put("status", status))
    }

    private fun activate(request: HttpRequest): HttpResponse {
        if (pin == "2222" && request.headers["x-once-authentication"] != "123456") return HttpResponse(422, body = "{}")
        return json(JSONObject().put("identifier", "MOCKSESSION").put("sessionTanActive", true).put("activated2FA", true))
    }

    // ------------------------------------------------------------------ Daten aus den Demo-Daten

    private val today: LocalDate get() = java.time.LocalDate.now().let { LocalDate(it.year, it.monthValue, it.dayOfMonth) }
    private val snapshot get() = DemoData.snapshot(today)

    private fun amount(m: Money) = JSONObject().put("value", (m.cents / 100.0).toBigDecimal().setScale(2).toPlainString()).put("unit", m.currency)

    private fun accounts() = JSONObject().put(
        "values",
        JSONArray().apply {
            snapshot.accounts.forEach { a ->
                put(
                    JSONObject()
                        .put("accountId", a.id)
                        .put(
                            "account",
                            JSONObject().put("accountId", a.id).put("accountDisplayId", a.displayId).put("iban", a.iban)
                                .put("accountType", JSONObject().put("key", if (a.type == AccountType.GIRO) "CA" else "DAS").put("text", a.label)),
                        )
                        .put("balance", amount(a.balance)),
                )
            }
        },
    )

    private fun transactions(accountId: String, query: Map<String, String>): HttpResponse {
        if (query["transactionState"] == "NOTBOOKED") {
            val pending = if (accountId == snapshot.accounts.first().id) {
                JSONArray().put(
                    JSONObject().put("bookingStatus", "NOTBOOKED").put("amount", amount(Money(-2350)))
                        .put("creditor", JSONObject().put("holderName", "Bäckerei Korn"))
                        .put("remittanceInfo", "01Kartenzahlung").put("transactionType", JSONObject().put("key", "CARD_TRANSACTION"))
                        .put("valutaDate", today.toString()),
                )
            } else {
                JSONArray()
            }
            return json(JSONObject().put("values", pending))
        }
        val min = query["min-bookingDate"]
        val all = snapshot.transactions.filter { it.accountId == accountId && (min == null || it.bookingDate.toString() >= min) }
        val first = query["paging-first"]?.toIntOrNull() ?: 0
        val count = query["paging-count"]?.toIntOrNull() ?: 20
        val page = all.drop(first).take(count)
        val values = JSONArray()
        page.forEach { t ->
            val party = JSONObject().put("holderName", t.counterparty)
            if (t.counterpartyIban.isNotEmpty()) party.put("iban", t.counterpartyIban)
            val key = t.typeKey.ifEmpty { if (t.kind == TransactionKind.DIRECT_DEBIT) "DIRECT_DEBIT" else "TRANSFER" }
            val json = JSONObject().put("reference", t.reference).put("bookingStatus", "BOOKED").put("bookingDate", t.bookingDate.toString())
                .put("amount", amount(t.amount))
                .put(if (t.amount.isNegative) "creditor" else "remitter", party)
                .put("remittanceInfo", "01" + t.purpose)
                .put("transactionType", JSONObject().put("key", key).put("text", t.typeText))
            if (t.mandateId.isNotEmpty()) json.put("directDebitMandateId", t.mandateId)
            if (t.creditorId.isNotEmpty()) json.put("directDebitCreditorId", t.creditorId)
            values.put(json)
        }
        return json(JSONObject().put("paging", JSONObject().put("index", first).put("matches", all.size)).put("values", values))
    }

    private fun positions() = JSONObject().put(
        "values",
        JSONArray().apply {
            snapshot.positions.forEach { p ->
                put(
                    JSONObject().put("positionId", p.id).put("wkn", p.wkn)
                        .put("quantity", JSONObject().put("value", (p.quantityMilli / 1000.0).toString()).put("unit", "XXX"))
                        .put("currentValue", amount(p.currentValue)).put("purchaseValue", amount(p.purchaseValue))
                        .put("profitLossPrevDayAbs", amount(p.changeToday))
                        .put(
                            "instrument",
                            JSONObject().put("name", p.name).put("isin", p.isin).put("wkn", p.wkn)
                                .put("staticData", JSONObject().put("instrumentType", p.instrumentType.ifEmpty { p.type.name })),
                        ).apply { p.price?.let { put("currentPrice", JSONObject().put("price", amount(it))) } },
                )
            }
        },
    )

    private fun documents(query: Map<String, String>): HttpResponse {
        val all = DemoData.documents(today)
        val first = query["paging-first"]?.toIntOrNull() ?: 0
        val count = query["paging-count"]?.toIntOrNull() ?: 20
        val values = JSONArray()
        all.drop(first).take(count).forEach { d ->
            values.put(
                JSONObject().put("documentId", d.id).put("name", d.name).put("dateCreation", d.created.toString())
                    .put("mimeType", d.mimeType).put("advertisement", d.advertisement)
                    .put("documentMetaData", JSONObject().put("alreadyRead", !d.unread)),
            )
        }
        return json(JSONObject().put("paging", JSONObject().put("index", first).put("matches", all.size)).put("values", values))
    }

    private fun document(id: String): HttpResponse {
        val doc = DemoData.documents(today).firstOrNull { it.id == id } ?: return HttpResponse(404, body = "{}")
        return HttpResponse(200, mapOf("content-type" to doc.mimeType), bytes = DemoDocuments.content(doc))
    }

    private fun json(body: Any) = HttpResponse(200, mapOf("content-type" to "application/json"), body.toString())

    companion object {
        private const val HOST = "https://api.comdirect.de"

        /** Kleine erfundene Mustergrafik (kein echter photoTAN-Code). */
        private const val PHOTO_TAN_PNG =
            "iVBORw0KGgoAAAANSUhEUgAAAGAAAABgCAYAAADimHc4AAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAAJcEhZcwAADsMAAA7DAcdvqGQAAAPTSURBVHhe7ZHBDt1ACAPf//90e854VYtgaA470lyQYzbi9/v9/kzahX10Gu4bUAZRu7CPTsN9A8ogahf20Wm4b0AZRO3CPjoN9w0og6hd2Een4b4BZRC1C/voNNw3oAyidmEfnYb7BpRB1C7so9Nw34AyeOhgflsH82kdzB+UQXrBqA7m0zqYPyiD9IJRHcyndTB/UAbpBaM6mE/rYP6gDNILRnUwn9bB/EEZpBeM6mA+rYP5gzJILxjVwXxaB/MHZZBeMKqD+bQO5g/KIKqDedqFfR9UBlEdzNMu7PugMojqYJ52Yd8HlUFUB/O0C/s+qAyiOpinXdj3QWUQ1cE87cK+DyqDqA7maRf2fVAZRHUwT7uw74PKIKqDeepgnjqYT+u4Bzh8k9RxD3D4JqnjHuDwTVLHPcDhm6SOe4DDN0kd9wCHb5I67gEO3yR1+ISBC9NOw33UwTx1+ISBC9NOw33UwTx1+ISBC9NOw33UwTx1+ISBC9NOw33UwTx1+ISBC9NOw33UwTx1+ISBC9NOw33UwTx1+ISBC9NOw33UwTx1+ISBC9NOw33UwTx1+EQTPqiqg3nqYH5dPiiNLCzqYJ46mF+XD0ojC4s6mKcO5tflg9LIwqIO5qmD+XX5oDSysKiDeepgfl0+KI0sLOpgnjqYX5cPSiMLizqYpw7m1+WD0sjCog7mqYP5/6AMHjqYr/q/4XuqdrkHOLypYpd7gMObKna5Bzi8qWKXe4DDmyp2uQc4vKlil3uAw5sqdrkHOLypYhd7AKeD+W27sG9AGZR0ML9tF/YNKIOSDua37cK+AWVQ0sH8tl3YN6AMSjqY37YL+waUQUkH89t2Yd+AMijpYH7bLuwbUAYlHcxv24V9cbmwihTCLuxLOw33ifygihSGf5B9aafhPpEfVJHC8A+yL+003CfygypSGP5B9qWdhvtEflBFCsM/yL6003CfyA+qSGH4B9mXdhruE/lBFSkM/yD70k7DfSI/qCKF4R9kX9ppuO+gDFbtwr5tHcwflMGqXdi3rYP5gzJYtQv7tnUwf1AGq3Zh37YO5g/KYNUu7NvWwfxBGazahX3bOpg/KINVu7BvWwfzB2Wwahf2betg/qAM0gv+aRf2Ve3CvhfK4KGD+apd2Fe1C/teKIOHDuardmFf1S7se6EMHjqYr9qFfVW7sO+FMnjoYL5qF/ZV7cK+F8rgoYP5ql3YV7UL+14og4cO5qt2YV/VLux7oQweOpiv2oV9Vbuw74UyiDoN96Wd5h7AOM09gHGaewDjNPcAxmnuAYzT3AMYp7kHME7zF1mZNSIW+E4IAAAAAElFTkSuQmCC"
    }
}
