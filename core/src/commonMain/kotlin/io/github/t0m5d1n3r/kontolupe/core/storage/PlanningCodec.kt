package io.github.t0m5d1n3r.kontolupe.core.storage

import io.github.t0m5d1n3r.kontolupe.core.insights.CategoryRule
import io.github.t0m5d1n3r.kontolupe.core.insights.CheckState
import io.github.t0m5d1n3r.kontolupe.core.insights.DepotSettings
import io.github.t0m5d1n3r.kontolupe.core.insights.Goal
import io.github.t0m5d1n3r.kontolupe.core.insights.PlanningSettings
import io.github.t0m5d1n3r.kontolupe.core.insights.PositionMeta
import io.github.t0m5d1n3r.kontolupe.core.insights.RuleDirection
import io.github.t0m5d1n3r.kontolupe.core.insights.TaxChecklist
import io.github.t0m5d1n3r.kontolupe.core.insights.TaxSettings
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Wandelt die [PlanningSettings] (Budgets, Sparziele, eigene Regeln, Steuern, Depot) in Text und zurück.
 * Verschlüsselt wird der Text von der jeweiligen Plattform, wie beim [SnapshotCodec].
 * Unbekannte Versionen oder kaputter Text ergeben null; einzelne unlesbare Einträge werden übersprungen.
 * „tax“ und „depot“ kamen mit Etappe 3 hinzu; ältere Stände ohne sie bleiben lesbar.
 */
object PlanningCodec {
    private const val VERSION = 1L

    /** Grenzen gegen versehentlich riesige Eingaben (wie sanitizeRules in der Finance Console). */
    const val MAX_RULES = 300
    const val MAX_CATEGORY_LENGTH = 60
    const val MAX_WORDS_LENGTH = 8000
    const val MAX_GOAL_NAME_LENGTH = 60
    const val MAX_SECTOR_LENGTH = 40
    const val MAX_META = 500

    private val PROFILE_KEYS = setOf("job", "kids", "owner", "rent", "pension", "crypto", "abroad", "self")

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
        put("tax", buildJsonObject {
            put("fsa", s.tax.fsa.cents)
            put("basiszins", buildJsonObject { s.tax.basiszins.forEach { (y, v) -> put(y.toString(), v) } })
            put("profile", buildJsonObject { s.tax.profile.forEach { (k, v) -> put(k, v) } })
            put("check", buildJsonObject {
                s.tax.check.forEach { (y, m) -> put(y.toString(), buildJsonObject { m.forEach { (id, st) -> put(id, st.name) } }) }
            })
        })
        put("depot", buildJsonObject {
            put("meta", buildJsonObject {
                s.depot.meta.forEach { (key, m) -> put(key, buildJsonObject { put("region", m.region); put("sector", m.sector) }) }
            })
            put("targets", buildJsonObject { s.depot.targets.forEach { (r, v) -> put(r, v) } })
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
                tax = decodeTax(j["tax"] as? JsonObject),
                depot = decodeDepot(j["depot"] as? JsonObject),
            )
        }
    } catch (_: Exception) {
        null
    }

    private fun decodeTax(t: JsonObject?): TaxSettings {
        if (t == null) return TaxSettings()
        val ids = TaxChecklist.ITEMS.map { it.id }.toSet()
        return TaxSettings(
            fsa = t.l("fsa")?.takeIf { it in 0..MAX_FSA_CENTS }?.let { Money(it) } ?: TaxSettings().fsa,
            basiszins = t.obj("basiszins").mapNotNull { (y, v) ->
                val year = y.toIntOrNull() ?: return@mapNotNull null
                val pct = (v as? JsonPrimitive)?.doubleOrNull?.takeIf { it in 0.0..10.0 } ?: return@mapNotNull null
                year to pct
            }.toMap(),
            profile = t.obj("profile").mapNotNull { (k, v) ->
                val b = (v as? JsonPrimitive)?.booleanOrNull ?: return@mapNotNull null
                if (k in PROFILE_KEYS) k to b else null
            }.toMap(),
            check = t.obj("check").mapNotNull { (y, v) ->
                val year = y.toIntOrNull() ?: return@mapNotNull null
                val states = (v as? JsonObject).orEmpty().mapNotNull { (id, st) ->
                    val state = CheckState.entries.firstOrNull { it.name == (st as? JsonPrimitive)?.content } ?: return@mapNotNull null
                    if (id in ids) id to state else null
                }.toMap()
                if (states.isEmpty()) null else year to states
            }.toMap(),
        )
    }

    private fun decodeDepot(d: JsonObject?): DepotSettings {
        if (d == null) return DepotSettings()
        return DepotSettings(
            meta = d.obj("meta").entries.take(MAX_META).mapNotNull { (key, v) ->
                val o = v as? JsonObject ?: return@mapNotNull null
                val m = PositionMeta(o.s("region").take(MAX_SECTOR_LENGTH), o.s("sector").trim().take(MAX_SECTOR_LENGTH))
                if (key.isBlank() || (m.region.isEmpty() && m.sector.isEmpty())) null else key to m
            }.toMap(),
            targets = d.obj("targets").mapNotNull { (r, v) ->
                val pct = (v as? JsonPrimitive)?.doubleOrNull?.takeIf { it > 0 && it <= 100 } ?: return@mapNotNull null
                r.take(MAX_SECTOR_LENGTH) to pct
            }.toMap(),
        )
    }

    /** Kürzt zu lange Angaben; Regeln ohne Kategorie oder Suchbegriffe ergeben null. */
    fun sanitizeRule(r: CategoryRule): CategoryRule? {
        val cat = r.cat.trim().take(MAX_CATEGORY_LENGTH)
        val words = r.words.take(MAX_WORDS_LENGTH)
        return if (cat.isEmpty() || words.isBlank()) null else CategoryRule(cat, r.dir, words)
    }

    /** Obergrenze für den Freistellungsauftrag (Zusammenveranlagung 2.000 €), mit Luft. */
    const val MAX_FSA_CENTS = 1_000_000L

    private fun JsonObject.list(key: String): List<JsonObject> =
        (get(key)?.let { runCatching { it.jsonArray }.getOrNull() } ?: emptyList()).mapNotNull { it as? JsonObject }

    private fun JsonObject.obj(key: String): JsonObject = (get(key) as? JsonObject) ?: JsonObject(emptyMap())
    private fun JsonObject.s(key: String): String = (get(key) as? JsonPrimitive)?.content.orEmpty()
    private fun JsonObject.l(key: String): Long? = (get(key) as? JsonPrimitive)?.longOrNull
}
