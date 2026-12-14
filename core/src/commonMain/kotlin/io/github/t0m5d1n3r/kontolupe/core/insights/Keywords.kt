package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Transaction

/*
 * Suchbegriff für eine neue Regel vorschlagen und Regeln ergänzen, 1:1 aus der Finance Console
 * (app/public/shared.mjs: suggestKeyword, cleanKw, rawKeyword; app.js: addRules in „Zuordnen“).
 */

private val SPACES2 = Regex("""\s{2,}""")
private val LEGAL_FORMS_TAIL = jsRegex(
    """\b(gmbh|ag|se|kg|ohg|ug|e\.?v\.?|mbh|co\.?|& co\.?|ltd|inc|s\.a\.r\.l\.|sarl|s\.c\.a\.|sca|b\.?v\.?|n\.?v\.?|ab|europe|deutschland|germany|international)(?=$|[\s.,])""",
)
private val LONG_NUMBERS = jsRegex("""\b\d{3,}\b""")
private val SINGLE_CHARS = Regex("""(^|\s)\S(?=\s|$)""")
private val TRAILING_PUNCT = Regex("""[.,;:\-–/]+(?=\s|$)""")

private val WALLETS = Regex("paypal|klarna|google pay|apple pay", RegexOption.IGNORE_CASE)
private val PURCHASE_AT = Regex("""(?:einkauf bei|ihr einkauf bei|zahlung an|purchase at)\s+([^,.;]+)""", RegexOption.IGNORE_CASE)
private val SHORT_LEGAL = jsRegex("""\b(gmbh|ag|ab|ltd|inc|sarl|bv)\b""")
private val PP_REF = jsRegex("""\bPP\.\d+\.PP\b""", ignoreCase = true)
private val DIGIT_RUNS = Regex("""[\d/.:-]{4,}""")
private val NOT_LETTERS = Regex("""[^\p{L}&+ ]+""")
private val LEGAL_FORMS = jsRegex(
    """\b(gmbh|ag|se|kg|ohg|ug|e\.?v\.?|mbh|co\.?|& co\.?|ltd|inc|s\.a\.r\.l\.|sarl|s\.c\.a\.|sca|bv|nv|europe|deutschland|germany)\b""",
)
private val DOTS_COMMAS = Regex("[.,]+")
private val CARD_NAMES = Regex("^(visa|mastercard|debitkarte|girocard|kartenzahlung)")
private val CARD_MERCHANT = jsRegex("""([^/]{3,})//([^/]*)/[A-Z]{2}\b""")
private val CARD_WORDS = jsRegex(
    """\b(kartenzahlung|kartenverfügung|kartenverfuegung|visa|debit|debitkarte|girocard|mastercard|maestro|ec|kauf|umsatz|karte|nr\.?|kartennr\.?|sagt danke|vielen dank|danke|lastschrift|zahlung|bezahlung|transaktion|terminal|fil\.?|filiale)\b""",
)
private val DATES_NUMBERS = jsRegex("""\d{4}-\d{2}-\d{2}t?[\d:.]*|\d{1,2}\.\d{1,2}\.\d{2,4}|\b\d+\b""")
private val NOT_WORDS = Regex("""[^\p{L}\p{N}&+. -]+""")

private fun cleanKw(s: String): String = s.lowercase()
    .replace(LEGAL_FORMS_TAIL, " ")
    .replace(LONG_NUMBERS, " ").replace(SINGLE_CHARS, " ")
    .replace(TRAILING_PUNCT, " ").replace(SPACES2, " ").trim().take(40).trim()

/** Suchbegriff aus einem Umsatz für eine neue Regel (Gegenpartei, sonst Anfang des Verwendungszwecks). */
fun suggestKeyword(t: Transaction): String {
    val k = rawKeyword(t)
    val c = cleanKw(k)
    return if (c.length >= 3) c else k
}

private fun rawKeyword(t: Transaction): String {
    val pz = t.purpose
    // PayPal/Klarna & Co.: Händler steht im Verwendungszweck
    if (WALLETS.containsMatchIn(t.counterparty)) {
        val m = PURCHASE_AT.find(pz)
        if (m != null) return m.groupValues[1].lowercase().replace(SHORT_LEGAL, "").replace(SPACES2, " ").trim().take(40)
        val w = pz.replace(PP_REF, " ").replace(DIGIT_RUNS, " ").replace(NOT_LETTERS, " ").replace(SPACES2, " ").trim().lowercase()
        if (w.length >= 3) return w.split(' ').take(2).joinToString(" ").take(40)
    }
    val n = t.counterparty.lowercase().replace(Categorizer.PROCESSORS, " ")
        .replace(LEGAL_FORMS, " ")
        .replace(DOTS_COMMAS, " ").replace(SPACES2, " ").trim()
    if (n.length >= 3 && !CARD_NAMES.containsMatchIn(n)) return n.take(40)
    // Kartenzahlung ohne Gegenpartei: Händler aus dem Verwendungszweck („REWE MARKT//BERLIN/DE 2026-11-02T…“)
    val m = CARD_MERCHANT.find(pz)
    val raw = (m?.groupValues?.get(1) ?: pz).lowercase().replace(Categorizer.PROCESSORS, " ")
        .replace(CARD_WORDS, " ")
        .replace(DATES_NUMBERS, " ")
    val p = raw.replace(NOT_WORDS, " ").replace(SPACES2, " ").trim()
    return p.split(' ').take(3).joinToString(" ").take(40)
}

/** Richtung einer Regel aus einem Umsatz: Ausgabe oder Eingang (wie in der Finance Console). */
fun ruleDirection(t: Transaction): RuleDirection = if (t.amount.isNegative) RuleDirection.OUT else RuleDirection.IN

/** Suchbegriff aus einer Eingabe: klein geschrieben, ohne Kommas (die trennen Suchbegriffe). */
fun cleanRuleWord(input: String): String = input.lowercase().replace(',', ' ').replace(SPACES2, " ").trim()

/**
 * Ordnet [word] der Kategorie [cat] zu: Gibt es schon eine eigene Regel dieser Kategorie für dieselbe Richtung
 * (oder für beide Richtungen), kommt der Begriff dort hinzu; sonst steht die neue Regel ganz vorn (hat Vorrang).
 */
fun addRuleWord(rules: List<CategoryRule>, cat: String, dir: RuleDirection, word: String): List<CategoryRule> {
    val w = cleanRuleWord(word)
    if (w.isEmpty() || cat.isBlank()) return rules
    val i = rules.indexOfFirst { it.cat == cat && (it.dir == RuleDirection.ALL || it.dir == dir) }
    if (i < 0) return listOf(CategoryRule(cat, dir, w)) + rules
    val r = rules[i]
    if (r.words.lowercase().split(',').map { it.trim() }.contains(w)) return rules
    val words = r.words.replace(Regex("""[,\s]*$"""), "") + ", " + w
    return rules.mapIndexed { k, x -> if (k == i) x.copy(words = words) else x }
}
