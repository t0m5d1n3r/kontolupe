package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.PostboxDocument
import kotlinx.datetime.LocalDate

/*
 * Postbox-Hilfen, 1:1 aus der Finance Console (app/public/shared.mjs: docType, docFileName;
 * app/automation.mjs: Auswahl der steuerrelevanten Dokumente für das Steuer-Paket).
 */

private val DOC_TAIL = jsRegex("""\s+(nr\.?|no\.?|per|vom|zum|zur|für|fuer|ab|bis|kw|isin|wkn)\b.*$""", ignoreCase = true)
private val DOC_DATE = jsRegex("""\b\d{1,2}\.\d{1,2}\.\d{2,4}\b""")
private val DOC_ISIN = jsRegex("""\b[A-Z]{2}[A-Z0-9]{9}\d\b""")
private val DOC_DIGITS = Regex("""[\d/]+""")
private val DOC_END = Regex("""[\s,.:;–-]+$""")
private val DOC_SPACES = Regex("""\s{2,}""")
private val DOC_KIND = jsRegex(
    """^(\S*(?:abrechnung|gutschrift|mitteilung|auszug|bescheinigung|report|bericht|anzeige|ausschüttung|ausschuettung|belastung|bestätigung|bestaetigung))(\s+(?:kauf|verkauf|ausgabe|rücknahme|ruecknahme))?\b""",
    ignoreCase = true,
)

/** Dokumentart aus dem Namen ableiten, z. B. „Finanzreport Nr. 11 per 01.11.2026“ → „Finanzreport“. */
fun docType(d: PostboxDocument): String {
    val n = d.name.trim()
    var t = n.replace(DOC_TAIL, "")
        .replace(DOC_DATE, " ")
        .replace(DOC_ISIN, " ")
        .replace(DOC_DIGITS, " ")
        .replace(DOC_END, "").replace(DOC_SPACES, " ").trim()
    // Wertpapier-Belege nicht nach Wertpapiername aufsplitten: „Wertpapierabrechnung Kauf iShares …“ → „Wertpapierabrechnung Kauf“
    DOC_KIND.find(t)?.let { t = it.value }
    return t.ifEmpty { n.ifEmpty { "Dokument" } }
}

private val UNSAFE_FILE_CHARS = Regex("""[\\/:*?"<>|\u0000-\u001f]+""")
private val WHITESPACE = Regex("""\s+""")

/** Sicherer Dateiname für ein Postbox-Dokument, z. B. „2026-11-02_Finanzreport Nr. 11.pdf“. */
fun docFileName(d: PostboxDocument, ext: String = if (d.isHtml) "html" else "pdf"): String {
    val date = d.created?.toString() ?: "ohne-datum"
    val name = d.name.ifEmpty { "Dokument" }.replace(UNSAFE_FILE_CHARS, "-").replace(WHITESPACE, " ").trim().take(90).ifEmpty { "Dokument" }
    return "${date}_$name.$ext"
}

private val FOLDER_UNSAFE = Regex("""[^\wäöüÄÖÜß -]+""")

/** Unterordner im Steuer-Paket: Dokumentart ohne Sonderzeichen, höchstens 40 Zeichen (wie in der Finance Console). */
fun taxPackFolder(d: PostboxDocument): String = docType(d).replace(FOLDER_UNSAFE, "").take(40)

private val TAX_DOC_IN_YEAR = jsRegex("""steuer|abrechnung|gutschrift|ausschüttung|ausschuettung|dividende|ertrag|vorabpauschale|kosten|zinsen|fälligkeit|faelligkeit|verlust""", ignoreCase = true)
private val TAX_DOC_NEXT_YEAR = jsRegex("""steuer|jahres|ex.?post|kosteninformation|erträgnis|ertraegnis|verlust|vorabpauschale|depotauszug|finanzreport""", ignoreCase = true)
private val YEAR_IN_NAME = jsRegex("""\b20\d\d\b""")

/**
 * Steuerrelevante Postbox-Dokumente für [year]: Abrechnungen, Gutschriften usw. aus dem Jahr selbst und
 * Jahresbescheinigungen aus dem ersten Halbjahr danach; keine Werbung, keine Dokumente, die ausdrücklich ein anderes Jahr nennen.
 */
fun taxDocuments(docs: List<PostboxDocument>, year: Int): List<PostboxDocument> {
    val from = LocalDate(year, 1, 1)
    val to = LocalDate(year + 1, 6, 30)
    val y = year.toString()
    return docs.filter { d ->
        val created = d.created ?: return@filter false
        if (created < from || created > to || d.advertisement) return@filter false
        val years = YEAR_IN_NAME.findAll(d.name).map { it.value }.toList()
        if (years.isNotEmpty() && y !in years) return@filter false
        if (created.year == year) TAX_DOC_IN_YEAR.containsMatchIn(d.name) else TAX_DOC_NEXT_YEAR.containsMatchIn(d.name)
    }
}
