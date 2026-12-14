package io.github.t0m5d1n3r.kontolupe.ui

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.insights.Categories
import io.github.t0m5d1n3r.kontolupe.core.insights.Interval

/**
 * Die Kategorien heißen im Kern wie in der Finance Console (deutsche Schlüssel, die auch in Budgets
 * und Regeln gespeichert werden). Angezeigt werden die eingebauten in der Sprache der App,
 * eigene Kategorien so, wie der Nutzer sie eingegeben hat.
 */
private val CATEGORY_NAMES: Map<String, Int> = mapOf(
    "Gehalt & Einkommen" to R.string.cat_salary,
    "Kindergeld & Sozialleistungen" to R.string.cat_benefits,
    "Zinsen & Dividenden" to R.string.cat_interest,
    "Steuererstattung" to R.string.cat_tax_refund,
    "Erstattungen & Rückzahlungen" to R.string.cat_refunds,
    "Mieteinnahmen" to R.string.cat_rental_income,
    "Verkäufe (privat)" to R.string.cat_private_sales,
    Categories.UMBUCHUNG to R.string.cat_own_transfer,
    "Wertpapiere & Sparen" to R.string.cat_investing,
    "Steuern & Abgaben" to R.string.cat_taxes,
    "Wohnen" to R.string.cat_housing,
    "Energie & Wasser" to R.string.cat_utilities,
    "Telefon & Internet" to R.string.cat_phone,
    "Versicherungen" to R.string.cat_insurance,
    "Gesundheit" to R.string.cat_health,
    "Lebensmittel & Drogerie" to R.string.cat_groceries,
    "Restaurant & Café" to R.string.cat_restaurants,
    "Mobilität & Auto" to R.string.cat_mobility,
    "Online-Handel" to R.string.cat_online,
    "Kleidung & Schuhe" to R.string.cat_clothing,
    "Elektronik & Technik" to R.string.cat_electronics,
    "Haushalt, Möbel & Baumarkt" to R.string.cat_household,
    "Abos & Medien" to R.string.cat_subscriptions,
    "Freizeit, Sport & Reisen" to R.string.cat_leisure,
    "Bildung & Kinder" to R.string.cat_education,
    "Haustier" to R.string.cat_pets,
    "Spenden" to R.string.cat_donations,
    "Kredit & Finanzierung" to R.string.cat_loans,
    "Bankgebühren" to R.string.cat_bank_fees,
    "Bargeld" to R.string.cat_cash,
    "PayPal (Händler unbekannt)" to R.string.cat_paypal,
    "Körperpflege & Friseur" to R.string.cat_personal_care,
    "Beratung, Recht & Steuerberatung" to R.string.cat_advice,
    "Behörden & Gebühren" to R.string.cat_authorities,
    "Vereine & Mitgliedsbeiträge" to R.string.cat_clubs,
    "Handwerker & Dienstleistungen" to R.string.cat_tradespeople,
    "Einkäufe (Geschäfte, sonstige)" to R.string.cat_shopping_other,
    "Einnahmen aus Rechnungen / Selbständigkeit" to R.string.cat_invoices_income,
    "Geschenke & Privat" to R.string.cat_gifts,
    Categories.TO_PERSONS to R.string.cat_to_persons,
    Categories.FROM_PERSONS to R.string.cat_from_persons,
    Categories.FROM_COMPANIES to R.string.cat_from_companies,
    Categories.BILLS to R.string.cat_bills,
    Categories.OTHER_IN to R.string.cat_other_in,
    Categories.OTHER_OUT to R.string.cat_other_out,
    Categories.KIND_CARD to R.string.kind_card,
    Categories.KIND_DEBIT to R.string.kind_debit,
    Categories.KIND_STANDING to R.string.kind_standing,
    Categories.KIND_TRANSFER to R.string.kind_transfer,
)

/** Anzeigename einer Kategorie, z. B. „Sonstige Ausgaben · Kartenzahlung“ → „Other expenses · Card payment“. */
@Composable
fun categoryLabel(cat: String): String = LocalResources.current.categoryLabel(cat)

/** Wie [categoryLabel], außerhalb der Oberfläche (Export, Vorberechnung im Hintergrund). */
fun Resources.categoryLabel(cat: String): String {
    val parts = cat.split(Categories.KIND_SEPARATOR)
    val base = CATEGORY_NAMES[parts[0]]
    if (parts.size == 2 && base != null) {
        val kind = CATEGORY_NAMES[parts[1]]
        if (kind != null) return getString(base) + Categories.KIND_SEPARATOR + getString(kind)
    }
    return CATEGORY_NAMES[cat]?.let { getString(it) } ?: cat
}

@StringRes
fun Interval.label(): Int = when (this) {
    Interval.WEEKLY -> R.string.interval_weekly
    Interval.MONTHLY -> R.string.interval_monthly
    Interval.QUARTERLY -> R.string.interval_quarterly
    Interval.HALF_YEARLY -> R.string.interval_half_yearly
    Interval.YEARLY -> R.string.interval_yearly
}
