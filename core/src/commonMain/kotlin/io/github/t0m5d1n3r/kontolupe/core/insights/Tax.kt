package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction

/*
 * Steuer-Übersicht und Beleg-Checkliste, 1:1 aus der Finance Console übernommen
 * (app/public/insights.mjs: TAX_GROUPS, TAX_PROFILE, TAX_CHECKLIST, taxSummary, checklistStatus, suggestProfile).
 * Texte (Bereich, Formular, Hinweis) stehen hier auf Deutsch als Schlüssel; die App zeigt sie übersetzt an.
 * Beträge und Grenzen in den Hinweisen: Rechtsstand 2025/2026, ohne Gewähr.
 */

/** Suchtext für die Steuer- und Depot-Auswertungen: Gegenpartei, Zweck und Umsatzart (wie `hay` in insights.mjs). */
internal fun taxHay(t: Transaction): String = "${t.counterparty} ${t.purpose} ${t.typeText}".lowercase()

enum class TaxDirection { ANY, IN, OUT }

/** Steuerlicher Bereich. [id] ist stabil (Ressourcen-Schlüssel in der App, Gruppen der Checkliste). */
class TaxGroup(
    val id: String,
    val label: String,
    val anlage: String,
    val hint: String,
    val dir: TaxDirection,
    internal val test: (t: Transaction, cat: String, hay: String) -> Boolean,
)

private fun re(s: String) = jsRegex(s)

object TaxGroups {
    private val STEUERN = re("""finanzamt|bundeskasse""")
    private val LOHNERSATZ = re("""elterngeld|krankengeld|kurzarbeitergeld|arbeitslosengeld|mutterschaftsgeld|insolvenzgeld|verletztengeld|übergangsgeld|uebergangsgeld""")
    private val RENTE = re("""rentenzahlung|deutsche rentenversicherung|drv bund|betriebsrente|versorgungsbezug|\brente\b|altersrente|witwenrente|pension\b""")
    private val MIETE = re("""\bmiete\b|mieteinnahme|kaltmiete|warmmiete|\bpacht\b|nebenkostenvorauszahlung""")
    private val KRYPTO = re("""bitpanda|coinbase|kraken|binance|bison|bitvavo|bitstamp|crypto\.com|nuri|bsdex""")
    private val KIRCHE = re("""kirchensteuer|kirchgeld""")
    private val VORSORGE = re("""riester|rürup|ruerup|basisrente|direktversicherung|pensionskasse|deutsche rentenversicherung|drv bund|freiwillige.{0,20}rente""")
    private val KRANKEN = re("""krankenkasse|krankenversicherung|krankenvers\b|pflegeversicherung|pflegepflichtvers|\baok\b|barmer|techniker krankenkasse|\bdak\b|\bikk\b|\bbkk\b|knappschaft|debeka|signal iduna|hallesche|\bhuk.{0,10}kranken|allianz private kranken|central kranken|dkv\b""")
    private val SPENDEN = re("""spende|zuwendung|förderverein|foerderverein|parteibeitrag""")
    private val UNTERHALT = re("""unterhalt(?!ung)""")
    private val KINDESUNTERHALT = re("""kindesunterhalt|unterhaltsvorschuss""")
    private val SCHULGELD = re("""schulgeld|privatschule|ersatzschule|waldorfschule|montessori|internat\b""")
    private val KINDER = re("""kita\b|kindergarten|kindertages|\bhort\b|tagesmutter|tagespflege|babysitter|ganztagsbetreuung|\bogs\b|kinderbetreuung|elternbeitrag""")
    private val NEBENKOSTEN = re("""nebenkostenabrechnung|betriebskostenabrechnung|heizkostenabrechnung|nebenkosten.{0,20}(nachzahlung|abrechnung|guthaben|erstattung)|(nachzahlung|guthaben).{0,20}nebenkosten|hausgeld|wohngeldabrechnung|jahresabrechnung.{0,20}(weg|wohnungseigentum)""")
    private val UMZUG = re("""umzug|spedition|möbeltransport|moebeltransport""")
    private val HANDWERKER = re("""handwerk|elektro(?!nik|markt|ger|n\b|auto|fahr|roller|smog)|elektriker|sanitär|sanitaer|heizungsbau|installateur|malerbetrieb|maler |dachdecker|fliesen|tischlerei|schreinerei|zimmerei|schlüsseldienst|schluesseldienst|schornsteinfeger|rohrreinigung|glaserei|haustechnik|gartenbau|galabau|bedachung""")
    private val HAUSHALT = re("""gebäudereinigung|gebaeudereinigung|reinigungsservice|putzhilfe|hausmeister|gartenpflege|winterdienst|haushaltshilfe|pflegedienst|helpling|treppenhausreinigung|minijob-zentrale|minijobzentrale|tierbetreuung|hundesitter|gassi""")
    private val FAHRT = re("""deutschlandticket|d-ticket|jobticket|monatskarte|bahncard|zeitkarte""")
    private val BERATUNG = re("""steuerberat|lohnsteuerhilfe|steuerbüro|steuerbuero""")
    private val WERBUNG = re("""gewerkschaft|ver\.?di\b|ig metall|berufsverband|fortbildung|weiterbildung|seminar|fachliteratur|fachbuch|arbeitsmittel|bewerbung|kammerbeitrag|\bihk\b|handwerkskammer|ärztekammer|aerztekammer|rechtsanwaltskammer""")

    /** Reihenfolge zählt: die erste passende Gruppe gewinnt (spezielle vor allgemeinen). */
    val ALL: List<TaxGroup> = listOf(
        TaxGroup("steuern", "Zahlungen an/vom Finanzamt", "Hauptvordruck", "Vorauszahlungen, Nachzahlungen, Erstattungen", TaxDirection.ANY) { _, c, h ->
            c == "Steuern & Abgaben" || c == "Steuererstattung" || STEUERN.containsMatchIn(h)
        },
        TaxGroup("lohnersatz", "Lohnersatzleistungen (Progressionsvorbehalt)", "Anlage N", "Elterngeld, Krankengeld, Arbeitslosen-, Kurzarbeiter-, Mutterschaftsgeld sind steuerfrei, erhöhen aber den Steuersatz – müssen angegeben werden", TaxDirection.IN) { _, _, h ->
            LOHNERSATZ.containsMatchIn(h)
        },
        TaxGroup("rente", "Renten & Pensionen", "Anlage R", "Maßgeblich ist die Rentenbezugsmitteilung (in ELSTER abrufbar)", TaxDirection.IN) { _, _, h -> RENTE.containsMatchIn(h) },
        TaxGroup("miete", "Mieteinnahmen", "Anlage V", "Dazu gehören auch die Kosten: Grundsteuer, Reparaturen, Darlehenszinsen, Verwaltung, AfA", TaxDirection.IN) { _, _, h -> MIETE.containsMatchIn(h) },
        TaxGroup("kapital", "Kapitalerträge (Zinsen, Dividenden)", "Anlage KAP", "Maßgeblich ist die Jahressteuerbescheinigung der Bank", TaxDirection.IN) { _, c, _ -> c == "Zinsen & Dividenden" },
        TaxGroup("krypto", "Krypto-Börsen", "Anlage SO", "Verkäufe/Tausch innerhalb eines Jahres nach Kauf sind steuerpflichtig (Freigrenze 1.000 € für alle privaten Veräußerungsgeschäfte) – Transaktionshistorie der Börse exportieren", TaxDirection.ANY) { _, _, h ->
            KRYPTO.containsMatchIn(h)
        },
        TaxGroup("kirche", "Kirchensteuer (direkt gezahlt)", "Sonderausgaben", "Nur selbst gezahlte (z. B. Nachzahlung); über den Lohn einbehaltene steht auf der Lohnsteuerbescheinigung", TaxDirection.OUT) { _, _, h -> KIRCHE.containsMatchIn(h) },
        TaxGroup("vorsorge", "Altersvorsorge (Riester, Rürup, freiwillige Rente)", "Anlage AV / Vorsorgeaufwand", "Riester: Anlage AV mit Anbieterbescheinigung; Rürup/Basisrente und freiwillige gesetzliche Rentenbeiträge: Vorsorgeaufwand. Private Rentenversicherung ist meist nicht absetzbar", TaxDirection.OUT) { _, _, h ->
            VORSORGE.containsMatchIn(h)
        },
        TaxGroup("kranken", "Kranken- & Pflegeversicherung", "Anlage Vorsorgeaufwand", "Basisabsicherung voll absetzbar. Bei Arbeitnehmern meist schon über Arbeitgeber gemeldet – wichtig sind selbst gezahlte Beiträge (privat, freiwillig, Kinder, Wahltarife) und Erstattungen/Bonuszahlungen", TaxDirection.ANY) { _, _, h ->
            KRANKEN.containsMatchIn(h)
        },
        TaxGroup("spenden", "Spenden & Mitgliedsbeiträge", "Sonderausgaben", "Bis 300 € je Spende genügt der Kontoauszug, darüber Zuwendungsbestätigung. Parteispenden: Steuerermäßigung nach § 34g", TaxDirection.OUT) { _, c, h ->
            c == "Spenden" || SPENDEN.containsMatchIn(h)
        },
        TaxGroup("unterhalt", "Unterhaltszahlungen", "Anlage U / Anlage Unterhalt", "Unterhalt an Ex-Partner: bis 13.805 € als Sonderausgabe (Realsplitting, Zustimmung nötig). Unterhalt an bedürftige Angehörige: außergewöhnliche Belastung. Kindesunterhalt ist nicht absetzbar", TaxDirection.OUT) { _, _, h ->
            UNTERHALT.containsMatchIn(h) && !KINDESUNTERHALT.containsMatchIn(h)
        },
        TaxGroup("schulgeld", "Schulgeld (Privatschule)", "Anlage Kind", "30 % absetzbar, max. 5.000 € je Kind – ohne Kosten für Verpflegung/Betreuung", TaxDirection.OUT) { _, _, h -> SCHULGELD.containsMatchIn(h) },
        TaxGroup("kinder", "Kinderbetreuung", "Anlage Kind", "Ab 2025: 80 % der Kosten, max. 4.800 € je Kind (bis 14 Jahre); nur unbare Zahlung, ohne Essensgeld", TaxDirection.OUT) { _, _, h -> KINDER.containsMatchIn(h) },
        TaxGroup("nebenkosten", "Nebenkosten-/Hausgeldabrechnung", "Haushaltsnahe Aufwendungen", "Oft vergessen: Hausmeister, Treppenhausreinigung, Gartenpflege, Schornsteinfeger, Wartungen in der Abrechnung zählen nach § 35a – Anteile vom Vermieter/Verwalter ausweisen lassen", TaxDirection.ANY) { _, _, h ->
            NEBENKOSTEN.containsMatchIn(h)
        },
        TaxGroup("umzug", "Umzug", "Anlage N / Haushaltsnahe Aufwendungen", "Beruflich veranlasst: Werbungskosten (inkl. Umzugspauschale). Privat: Umzugsunternehmen als haushaltsnahe Dienstleistung (20 % des Arbeitslohns)", TaxDirection.OUT) { _, _, h ->
            UMZUG.containsMatchIn(h)
        },
        TaxGroup("handwerker", "Handwerkerleistungen (§ 35a Abs. 3 EStG)", "Haushaltsnahe Aufwendungen", "20 % der Arbeitskosten, max. 1.200 € Steuerermäßigung; Rechnung mit ausgewiesenem Arbeitslohn + Überweisung nötig. Bei energetischer Sanierung des Eigenheims alternativ § 35c prüfen", TaxDirection.OUT) { _, c, h ->
            c == "Handwerker" || HANDWERKER.containsMatchIn(h)
        },
        TaxGroup("haushalt", "Haushaltsnahe Dienstleistungen (§ 35a Abs. 2)", "Haushaltsnahe Aufwendungen", "20 % des Arbeitslohns, max. 4.000 € Steuerermäßigung; Minijob im Haushalt max. 510 €", TaxDirection.OUT) { _, _, h ->
            HAUSHALT.containsMatchIn(h)
        },
        TaxGroup("fahrt", "Fahrtkosten Arbeit (ÖPNV/Bahn)", "Anlage N", "Entfernungspauschale (ab 2026: 0,38 € je Entfernungs-km ab dem 1. km). Tatsächliche ÖPNV-Kosten nur, wenn sie höher sind", TaxDirection.OUT) { _, _, h ->
            FAHRT.containsMatchIn(h)
        },
        TaxGroup("beratung", "Steuerberatung", "Anlage N (anteilig)", "Anteil für Arbeitnehmer-Einkünfte sind Werbungskosten", TaxDirection.OUT) { _, _, h -> BERATUNG.containsMatchIn(h) },
        TaxGroup("werbung", "Mögliche Werbungskosten", "Anlage N", "Arbeitsmittel (bis 952 € brutto sofort absetzbar), Fortbildung, Fachliteratur, Gewerkschaft, Berufsverband, Bewerbungen – lohnt sich erst über 1.230 € Arbeitnehmer-Pauschbetrag", TaxDirection.OUT) { _, _, h ->
            WERBUNG.containsMatchIn(h)
        },
        TaxGroup("versicherung", "Weitere Versicherungen", "Anlage Vorsorgeaufwand", "Haftpflicht-, Unfall-, BU- und Risikolebensversicherung (Höchstbetrag meist schon durch KV ausgeschöpft); Hausrat/Kasko nicht absetzbar", TaxDirection.OUT) { _, c, _ ->
            c == "Versicherungen"
        },
        TaxGroup("gesundheit", "Krankheitskosten", "Außergewöhnliche Belastungen", "Zahnersatz, Brille, Zuzahlungen, Therapien – nur oberhalb der zumutbaren Belastung (1–7 % der Einkünfte)", TaxDirection.OUT) { _, c, _ ->
            c == "Gesundheit"
        },
    )

    fun byId(id: String): TaxGroup? = ALL.firstOrNull { it.id == id }
}

/** Zahlungen eines Jahres in einem steuerlichen Bereich. */
data class TaxGroupResult(val group: TaxGroup, val items: List<Transaction>, val sum: Money) {
    val id: String get() = group.id
}

/** Ordnet die gebuchten Zahlungen von [year] den steuerlichen Bereichen zu (erste passende Gruppe gewinnt). */
fun taxSummary(txs: List<Transaction>, year: Int, categorizer: Categorizer): List<TaxGroupResult> {
    val items = TaxGroups.ALL.map { mutableListOf<Transaction>() }
    for (t in txs) {
        if (t.pending || t.bookingDate.year != year) continue
        val a = t.amount.cents
        val c = categorizer.categorize(t)
        val h = taxHay(t)
        val i = TaxGroups.ALL.indexOfFirst { g ->
            (g.dir == TaxDirection.ANY || (if (g.dir == TaxDirection.IN) a > 0 else a < 0)) && g.test(t, c, h)
        }
        if (i >= 0) items[i] += t
    }
    return TaxGroups.ALL.mapIndexed { i, g -> TaxGroupResult(g, items[i], Money(items[i].sumOf { it.amount.cents })) }
}

// ---------------- Beleg-Checkliste ----------------

/** Lebenssituation, nach der die Checkliste Punkte ein- oder ausblendet (Schlüssel wie in der Finance Console). */
object TaxProfile {
    val KEYS: List<Pair<String, String>> = listOf(
        "job" to "Arbeitnehmer", "kids" to "Kinder", "owner" to "Wohneigentum (selbst bewohnt)", "rent" to "Vermietung",
        "pension" to "Rente/Pension", "crypto" to "Krypto", "abroad" to "Konten/Depots im Ausland", "self" to "Selbständig/Nebentätigkeit",
    )
}

/** Punkt der Checkliste. [whenKey]: nur relevant, wenn das Profil zutrifft; [groups]: Hinweise aus den Bankdaten. */
data class TaxChecklistItem(
    val sec: String,
    val id: String,
    val label: String,
    val hint: String = "",
    val whenKey: String? = null,
    val groups: List<String> = emptyList(),
)

object TaxChecklist {
    val ITEMS: List<TaxChecklistItem> = listOf(
        TaxChecklistItem("Grundlagen", "vast", "Belegabruf in ELSTER (vorausgefüllte Steuererklärung)", "Lohnsteuer-, Renten-, Kranken- und Riesterdaten, die dem Finanzamt schon vorliegen"),
        TaxChecklistItem("Grundlagen", "bescheid", "Steuerbescheid des Vorjahres", "Verlustvorträge, Vorauszahlungen, Hinweise des Finanzamts", groups = listOf("steuern")),
        TaxChecklistItem("Arbeit", "lstb", "Lohnsteuerbescheinigung", "vom Arbeitgeber, auch in ELSTER abrufbar", "job"),
        TaxChecklistItem("Arbeit", "fahrten", "Arbeitstage und Entfernung zur Arbeit", "Entfernungspauschale; ggf. Jobticket/Deutschlandticket", "job", listOf("fahrt")),
        TaxChecklistItem("Arbeit", "homeoffice", "Homeoffice-Tage", "6 € pro Tag, max. 210 Tage = 1.260 €", "job"),
        TaxChecklistItem("Arbeit", "arbeitsmittel", "Arbeitsmittel, Fachliteratur, Fortbildung, Beiträge", "Rechnungen; Gewerkschaft/Berufsverband", "job", listOf("werbung")),
        TaxChecklistItem("Arbeit", "reisen", "Dienstreisen, doppelte Haushaltsführung", "nur soweit nicht vom Arbeitgeber erstattet", "job"),
        TaxChecklistItem("Arbeit", "umzug", "Beruflicher Umzug", "Rechnungen; Umzugskostenpauschale", "job", listOf("umzug")),
        TaxChecklistItem("Arbeit", "lohnersatz", "Bescheide über Lohnersatzleistungen", "Elterngeld, Krankengeld, ALG, Kurzarbeitergeld", groups = listOf("lohnersatz")),
        TaxChecklistItem("Arbeit", "selbst", "Einnahmen-Überschuss-Rechnung", "Anlage EÜR/S/G, Umsatzsteuer prüfen", "self"),
        TaxChecklistItem("Vorsorge & Versicherungen", "kv", "Beitragsbescheinigung Kranken-/Pflegeversicherung", "auch Erstattungen und Bonuszahlungen", groups = listOf("kranken")),
        TaxChecklistItem("Vorsorge & Versicherungen", "riester", "Riester-/Rürup-Bescheinigung", "Anlage AV, Anbieterbescheinigung", groups = listOf("vorsorge")),
        TaxChecklistItem("Vorsorge & Versicherungen", "vers", "Jahresbeiträge weiterer Versicherungen", "Haftpflicht, Unfall, BU, Risikoleben", groups = listOf("versicherung")),
        TaxChecklistItem("Sonderausgaben", "spenden", "Zuwendungsbestätigungen", "über 300 € je Spende; darunter genügt der Kontoauszug", groups = listOf("spenden")),
        TaxChecklistItem("Sonderausgaben", "kirche", "Selbst gezahlte Kirchensteuer", groups = listOf("kirche")),
        TaxChecklistItem("Sonderausgaben", "unterhalt", "Unterhalt an Ex-Partner/Angehörige", "Anlage U mit Zustimmung bzw. Anlage Unterhalt", groups = listOf("unterhalt")),
        TaxChecklistItem("Sonderausgaben", "beratung", "Rechnung Steuerberatung", groups = listOf("beratung")),
        TaxChecklistItem("Kinder", "kindergeld", "Steuer-ID der Kinder, Kindergeld", "Anlage Kind", "kids"),
        TaxChecklistItem("Kinder", "kita", "Kita/Hort/Tagesmutter: Gebührenbescheide", "80 %, max. 4.800 € je Kind", "kids", listOf("kinder")),
        TaxChecklistItem("Kinder", "schulgeld", "Schulgeld Privatschule", "30 %, max. 5.000 €", "kids", listOf("schulgeld")),
        TaxChecklistItem("Kinder", "ausbildung", "Volljährige Kinder: Ausbildungs-/Studienbescheinigung", "Ausbildungsfreibetrag 1.200 € bei auswärtiger Unterbringung", "kids"),
        TaxChecklistItem("Wohnen & Haushalt", "nk", "Nebenkosten-/Hausgeldabrechnung mit § 35a-Anteilen", "Hausmeister, Treppenhaus, Garten, Schornsteinfeger", groups = listOf("nebenkosten")),
        TaxChecklistItem("Wohnen & Haushalt", "handwerker", "Handwerkerrechnungen mit Arbeitslohn", "nur unbar bezahlte", groups = listOf("handwerker")),
        TaxChecklistItem("Wohnen & Haushalt", "haushalt", "Haushaltsnahe Dienstleistungen", "Reinigung, Garten, Pflege, Tierbetreuung, Minijob-Zentrale", groups = listOf("haushalt")),
        TaxChecklistItem("Wohnen & Haushalt", "sanierung", "Energetische Sanierung (§ 35c)", "Bescheinigung des Fachunternehmens; nicht zusammen mit § 35a für dieselbe Maßnahme", "owner"),
        TaxChecklistItem("Gesundheit & Belastungen", "krankheit", "Krankheitskosten mit Belegen", "Zahnersatz, Brille, Zuzahlungen, Fahrten zur Behandlung", groups = listOf("gesundheit")),
        TaxChecklistItem("Gesundheit & Belastungen", "behinderung", "Behinderten- oder Pflege-Pauschbetrag", "Bescheid/Ausweis bzw. Nachweis der Pflege"),
        TaxChecklistItem("Kapital & Vermögen", "jstb", "Jahressteuerbescheinigung comdirect", "Postbox, meist Feb./März – im Steuer-Paket enthalten", groups = listOf("kapital")),
        TaxChecklistItem("Kapital & Vermögen", "banken", "Steuerbescheinigungen anderer Banken/Broker", "auch Tagesgeld, Bausparen"),
        TaxChecklistItem("Kapital & Vermögen", "verlust", "Verlustbescheinigung (bis 15.12. beantragen)", "nur nötig, wenn Verluste mit Gewinnen bei einer anderen Bank verrechnet werden sollen"),
        TaxChecklistItem("Kapital & Vermögen", "ausland", "Ausländische Erträge und Quellensteuer", "Auslandsbroker/-konten melden keine Steuer ab", "abroad"),
        TaxChecklistItem("Kapital & Vermögen", "krypto", "Krypto-Transaktionshistorie", "Anlage SO, Haltedauer 1 Jahr", "crypto", listOf("krypto")),
        TaxChecklistItem("Weitere Einkünfte", "rente", "Rentenbezugsmitteilung", "Anlage R", "pension", listOf("rente")),
        TaxChecklistItem("Weitere Einkünfte", "vermietung", "Vermietung: Einnahmen und Kosten", "Anlage V: Mieten, Grundsteuer, Zinsen, Reparaturen, AfA", "rent", listOf("miete")),
    )

    /** Abschnitte in der Reihenfolge der Liste. */
    val SECTIONS: List<String> = ITEMS.map { it.sec }.distinct()
}

/** Bearbeitungsstand eines Checklisten-Punkts; ohne Eintrag ist er offen. */
enum class CheckState { DONE, NA }

data class ChecklistEntry(
    val item: TaxChecklistItem,
    /** Zahlungen aus den Bankdaten in den zugehörigen Bereichen. */
    val hits: Int,
    val sum: Money,
    val relevant: Boolean,
    val state: CheckState?,
)

data class ChecklistStatus(val items: List<ChecklistEntry>, val total: Int, val done: Int, val open: Int)

fun checklistStatus(groups: List<TaxGroupResult>, profile: Map<String, Boolean>, check: Map<String, CheckState>): ChecklistStatus {
    val byId = groups.associateBy { it.id }
    val items = TaxChecklist.ITEMS.map { it ->
        val hits = it.groups.sumOf { id -> byId[id]?.items?.size ?: 0 }
        val sum = it.groups.sumOf { id -> byId[id]?.sum?.cents ?: 0L }
        val relevant = if (it.whenKey != null) profile[it.whenKey] == true || hits > 0 else true
        ChecklistEntry(it, hits, Money(sum), relevant, check[it.id])
    }
    val rel = items.filter { it.relevant && it.state != CheckState.NA }
    val done = rel.count { it.state == CheckState.DONE }
    return ChecklistStatus(items, rel.size, done, rel.size - done)
}

/** Profil aus den Bankdaten vorschlagen (nur als Startwert). */
fun suggestProfile(groups: List<TaxGroupResult>): Map<String, Boolean> {
    fun n(id: String) = groups.firstOrNull { it.id == id }?.items?.size ?: 0
    return linkedMapOf(
        "job" to true,
        "kids" to (n("kinder") + n("schulgeld") > 0),
        "rent" to (n("miete") > 0),
        "pension" to (n("rente") > 0),
        "crypto" to (n("krypto") > 0),
    )
}
