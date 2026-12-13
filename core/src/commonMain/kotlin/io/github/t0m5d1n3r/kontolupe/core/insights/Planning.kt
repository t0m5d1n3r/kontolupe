package io.github.t0m5d1n3r.kontolupe.core.insights

import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.model.sum
import kotlinx.datetime.LocalDate

/**
 * Einstellungen, die der Nutzer selbst pflegt (Planung, Steuern, Depot). Liegen verschlüsselt auf dem Gerät.
 *
 * [rules] sind eigene Kategorie-Regeln. Anders als in der Finance Console (dort ersetzt die gespeicherte
 * Liste die Standardregeln) werden sie hier **vor** die Standardregeln gestellt.
 */
data class PlanningSettings(
    /** Monatsbudget je Kategorie (Kategoriename wie in [Categories]). */
    val budgets: Map<String, Money> = emptyMap(),
    val goals: List<Goal> = emptyList(),
    val rules: List<CategoryRule> = emptyList(),
    /** Freistellungsauftrag, Basiszins, Profil und Stand der Beleg-Checkliste. */
    val tax: TaxSettings = TaxSettings(),
    /** Region/Branche je Position und Zielverteilung im Depot. */
    val depot: DepotSettings = DepotSettings(),
) {
    val effectiveRules: List<CategoryRule> get() = rules + Categories.DEFAULT_RULES
}

/** Alle Auswertungen der Planung zu einem Datenstand. */
class PlanningReport(val snapshot: Snapshot, val settings: PlanningSettings, val today: LocalDate) {
    /** Zahlungen zwischen eigenen Konten sind Umbuchungen. */
    val categorizer = Categorizer(settings.effectiveRules, snapshot.accounts.map { it.iban })

    private val transactions = snapshot.transactions

    /** Monate mit Umsätzen, neueste zuerst. */
    val months: List<LocalDate> = transactions.map { it.bookingDate.monthStart() }.distinct().sortedDescending()

    fun month(month: LocalDate): TransactionSummary =
        summarize(transactions.filter { it.bookingDate.monthStart() == month }, categorizer)

    val budgets: List<BudgetRow> = budgetStatus(transactions, categorizer, settings.budgets, today)

    val recurringOut: List<RecurringPayment> = recurring(transactions)

    val radar: List<RadarAlert> = radar(transactions, today, categorizer)

    /** Grundlage ist der Saldo aller Konten (wie „Alle Konten“ in der Finance Console). */
    val forecast: Forecast = forecast(snapshot.accounts.map { it.balance }.sum(), transactions, today, categorizer)

    val goals: List<Pair<Goal, GoalStatus>> = run {
        val balances = snapshot.accounts.associate { it.id to it.balance }
        settings.goals.map { it to goalStatus(it, balances, today) }
    }

    /** Kategorien für Auswahllisten: eigene zuerst, dann die eingebauten. */
    val knownCategories: List<String> = (settings.rules.map { it.cat } + Categories.BUILT_IN).distinct()
}
