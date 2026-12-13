package io.github.t0m5d1n3r.kontolupe.core.insights

/**
 * Regulärer Ausdruck mit dem Verhalten von JavaScript, damit die Muster aus der Finance Console
 * (shared.mjs, insights.mjs) unverändert übernommen werden können.
 *
 * Unterschied, der zählt: `\b` gilt in JavaScript (ohne u-Flag) nur zwischen ASCII-Wortzeichen
 * `[A-Za-z0-9_]` und anderen Zeichen; ein „ü“ ist dort kein Wortzeichen. Kotlin/Java zählen
 * Umlaute als Wortzeichen. `\b` wird deshalb durch die ASCII-Grenze ersetzt.
 */
internal fun jsRegex(pattern: String, ignoreCase: Boolean = false): Regex {
    val sb = StringBuilder()
    var i = 0
    var inClass = false
    while (i < pattern.length) {
        val c = pattern[i]
        if (c == '\\' && i + 1 < pattern.length) {
            val n = pattern[i + 1]
            if (n == 'b' && !inClass) sb.append(ASCII_BOUNDARY) else sb.append(c).append(n)
            i += 2
            continue
        }
        if (c == '[') inClass = true else if (c == ']') inClass = false
        sb.append(c)
        i++
    }
    return if (ignoreCase) Regex(sb.toString(), RegexOption.IGNORE_CASE) else Regex(sb.toString())
}

private const val W = "[A-Za-z0-9_]"
private const val ASCII_BOUNDARY = "(?:(?<=$W)(?!$W)|(?<!$W)(?=$W))"
