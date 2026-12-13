package io.github.t0m5d1n3r.kontolupe.core.storage

import io.github.t0m5d1n3r.kontolupe.core.model.Account
import io.github.t0m5d1n3r.kontolupe.core.model.AccountType
import io.github.t0m5d1n3r.kontolupe.core.model.InstrumentType
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Position
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.core.model.TransactionKind
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Wandelt einen [Snapshot] in Text und zurück, für den Zwischenspeicher auf dem Gerät.
 * Verschlüsselt wird der Text von der jeweiligen Plattform. Unbekannte Versionen ergeben null.
 */
object SnapshotCodec {
    private const val VERSION = 1L

    fun encode(s: Snapshot): String = buildJsonObject {
        put("v", VERSION)
        s.fetchedAtMillis?.let { put("fetchedAt", it) }
        put("accounts", buildJsonArray {
            s.accounts.forEach { a ->
                add(buildJsonObject {
                    put("id", a.id); put("displayId", a.displayId); put("iban", a.iban)
                    put("type", a.type.name); put("label", a.label); money("balance", a.balance)
                })
            }
        })
        put("positions", buildJsonArray {
            s.positions.forEach { p ->
                add(buildJsonObject {
                    put("id", p.id); put("name", p.name); put("isin", p.isin); put("wkn", p.wkn)
                    put("type", p.type.name); put("qty", p.quantityMilli)
                    money("current", p.currentValue); money("purchase", p.purchaseValue); money("today", p.changeToday)
                    // seit Etappe 3; fehlen in älteren Zwischenspeichern
                    optional("instrType", p.instrumentType)
                    p.price?.let { money("price", it) }
                })
            }
        })
        put("transactions", buildJsonArray {
            s.transactions.forEach { t ->
                add(buildJsonObject {
                    put("ref", t.reference); put("acc", t.accountId); put("date", t.bookingDate.toString())
                    money("amount", t.amount); put("cp", t.counterparty); put("purpose", t.purpose)
                    put("kind", t.kind.name); put("pending", t.pending)
                    // seit Etappe 2; fehlen in älteren Zwischenspeichern und gelten dann als leer
                    optional("iban", t.counterpartyIban); optional("typeText", t.typeText); optional("typeKey", t.typeKey)
                    optional("mandate", t.mandateId); optional("creditorId", t.creditorId)
                })
            }
        })
    }.toString()

    fun decode(text: String): Snapshot? = try {
        val j = Json.parseToJsonElement(text).jsonObject
        if (j["v"]?.jsonPrimitive?.longOrNull != VERSION) {
            null
        } else {
            Snapshot(
                accounts = j.list("accounts").map { a ->
                    Account(a.s("id"), a.s("displayId"), a.s("iban"), enumOr(a.s("type"), AccountType.OTHER), a.s("label"), a.m("balance"))
                },
                positions = j.list("positions").map { p ->
                    Position(
                        p.s("id"), p.s("name"), p.s("isin"), p.s("wkn"), enumOr(p.s("type"), InstrumentType.OTHER),
                        p.getValue("qty").jsonPrimitive.long, p.m("current"), p.m("purchase"), p.m("today"),
                        instrumentType = p.s("instrType"),
                        price = if (p.containsKey("price")) p.m("price") else null,
                    )
                },
                transactions = j.list("transactions").map { t ->
                    Transaction(
                        t.s("ref"), t.s("acc"), LocalDate.parse(t.s("date")), t.m("amount"), t.s("cp"), t.s("purpose"),
                        enumOr(t.s("kind"), TransactionKind.TRANSFER), t["pending"]?.jsonPrimitive?.content == "true",
                        counterpartyIban = t.s("iban"), typeText = t.s("typeText"), typeKey = t.s("typeKey"),
                        mandateId = t.s("mandate"), creditorId = t.s("creditorId"),
                    )
                },
                fetchedAtMillis = j["fetchedAt"]?.jsonPrimitive?.longOrNull,
            )
        }
    } catch (_: Exception) {
        null
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.money(key: String, m: Money) {
        put(key, buildJsonObject { put("c", m.cents); put("u", m.currency) })
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.optional(key: String, value: String) {
        if (value.isNotEmpty()) put(key, value)
    }

    private fun JsonObject.list(key: String): List<JsonObject> = getValue(key).jsonArray.map { it.jsonObject }
    private fun JsonObject.s(key: String): String = (get(key) as? JsonPrimitive)?.content.orEmpty()
    private fun JsonObject.m(key: String): Money {
        val o: JsonElement = getValue(key)
        return Money(o.jsonObject.getValue("c").jsonPrimitive.long, o.jsonObject.getValue("u").jsonPrimitive.content)
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback
}
