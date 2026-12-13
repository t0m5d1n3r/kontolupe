package io.github.t0m5d1n3r.kontolupe.core.storage

import io.github.t0m5d1n3r.kontolupe.core.insights.CategoryRule
import io.github.t0m5d1n3r.kontolupe.core.insights.Goal
import io.github.t0m5d1n3r.kontolupe.core.insights.PlanningSettings
import io.github.t0m5d1n3r.kontolupe.core.insights.RuleDirection
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Wandelt die [PlanningSettings] (Budgets, Sparziele, eigene Regeln) in Text und zurück.
 * Verschlüsselt wird der Text von der jeweiligen Plattform, wie beim [SnapshotCodec].
 * Unbekannte Versionen oder kaputter Text ergeben null; einzelne unlesbare Einträge werden übersprungen.
 */
object PlanningCodec {
    private const val VERSION = 1L

    /** Grenzen gegen versehentlich riesige Eingaben (wie sanitizeRules in der Finance Console). */
    const val MAX_RULES = 300
    const val MAX_CATEGORY_LENGTH = 60
    const val MAX_WORDS_LENGTH = 8000
    const val MAX_GOAL_NAME_LENGTH = 60

    fun encode(s: PlanningSettings): String = buildJsonObject {
        put("v", VERSION)
        put("budgets", buildJsonObject { s.budgets.forEach { (cat, m) -> put(cat, m.cents) } })
        put("goals", buildJsonArray {
            s.goals.forEach { g ->
                add(buildJsonObject {
                    put("name", g.name); put("target", g.target.cents); put("saved", g.saved.cents)
                    g.accountId?.let { put("account", it) }
                    g.deadline?.let { put("deadline", it.toString()) }
                })
            }
        })
        put("rules", buildJsonArray {
            s.rules.forEach { r -> add(buildJsonObject { put("cat", r.cat); put("dir", r.dir.name); put("words", r.words) }) }
        })
    }.toString()

    fun decode(text: String): PlanningSettings? = try {
        val j = Json.parseToJsonElement(text).jsonObject
        if (j["v"]?.jsonPrimitive?.longOrNull != VERSION) {
            null
        } else {
            PlanningSettings(
                budgets = (j["budgets"] as? JsonObject).orEmpty().mapNotNull { (cat, v) ->
                    (v as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 }?.let { cat to Money(it) }
                }.toMap(),
                goals = j.list("goals").mapNotNull { g ->
                    val name = g.s("name").take(MAX_GOAL_NAME_LENGTH)
                    val target = g.l("target") ?: return@mapNotNull null
                    if (name.isBlank()) return@mapNotNull null
                    Goal(
                        name = name,
                        target = Money(target),
                        saved = Money(g.l("saved") ?: 0),
                        accountId = g.s("account").ifEmpty { null },
                        deadline = g.s("deadline").takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                    )
                },
                rules = j.list("rules").mapNotNull { r ->
                    sanitizeRule(CategoryRule(r.s("cat"), RuleDirection.entries.firstOrNull { it.name == r.s("dir") } ?: RuleDirection.ALL, r.s("words")))
                }.take(MAX_RULES),
            )
        }
    } catch (_: Exception) {
        null
    }

    /** Kürzt zu lange Angaben; Regeln ohne Kategorie oder Suchbegriffe ergeben null. */
    fun sanitizeRule(r: CategoryRule): CategoryRule? {
        val cat = r.cat.trim().take(MAX_CATEGORY_LENGTH)
        val words = r.words.take(MAX_WORDS_LENGTH)
        return if (cat.isEmpty() || words.isBlank()) null else CategoryRule(cat, r.dir, words)
    }

    private fun JsonObject.list(key: String): List<JsonObject> =
        (get(key)?.let { runCatching { it.jsonArray }.getOrNull() } ?: emptyList()).mapNotNull { it as? JsonObject }

    private fun JsonObject.s(key: String): String = (get(key) as? JsonPrimitive)?.content.orEmpty()
    private fun JsonObject.l(key: String): Long? = (get(key) as? JsonPrimitive)?.longOrNull
}
