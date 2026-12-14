package io.github.t0m5d1n3r.kontolupe.data

import android.content.res.Resources
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.insights.TxIndex
import io.github.t0m5d1n3r.kontolupe.core.insights.totals
import io.github.t0m5d1n3r.kontolupe.core.model.Account
import io.github.t0m5d1n3r.kontolupe.ui.Fmt
import io.github.t0m5d1n3r.kontolupe.ui.categoryLabel
import kotlinx.datetime.LocalDate

/** Exportformate für Umsätze. */
enum class ExportFormat(val mime: String, val extension: String) {
    CSV("text/csv", "csv"),
    PDF("application/pdf", "pdf"),
}

/**
 * Umsatzliste als PDF zum Ausdrucken oder Weitergeben (in der Sprache der App), nur mit Android-Bordmitteln.
 * [description] beschreibt die Auswahl (z. B. „Letzte 90 Tage · Girokonto“).
 */
class TransactionsPdf(private val res: Resources) {
    private val fmt = Fmt(res.configuration.locales[0])

    fun fileName(today: LocalDate, format: ExportFormat) = "Umsaetze_$today.${format.extension}"

    fun build(entries: List<TxIndex.Entry>, accounts: List<Account>, description: String, today: LocalDate): ByteArray {
        val label = { n: Int, total: Int -> res.getString(R.string.pdf_page, n.toString(), total.toString()) }
        val count = PdfWriter(null, label).run { content(this, entries, accounts, description, today); discard() }
        return PdfWriter(count, label).run { content(this, entries, accounts, description, today); finish() }
    }

    private fun content(w: PdfWriter, entries: List<TxIndex.Entry>, accounts: List<Account>, description: String, today: LocalDate) {
        val s = totals(entries.map { it.tx })
        w.title(res.getString(R.string.tab_transactions))
        w.small(listOf(description, res.getString(R.string.export_created, fmt.date(today))).filter { it.isNotBlank() }.joinToString(" · "))
        w.text(res.getString(R.string.tx_summary, s.count.toString(), fmt.money(s.income), fmt.money(s.expenses)))
        w.text(res.getString(R.string.overview_balance) + ": " + fmt.money(s.balance, signed = true))
        w.gap()
        val names = accounts.associate { it.id to it.label }
        val pending = res.getString(R.string.transaction_pending)
        val labels = HashMap<String, String>()
        var account: String? = null
        // nach Konto gruppiert, wenn mehrere Konten dabei sind
        val byAccount = entries.groupBy { it.tx.accountId }
        for ((id, list) in byAccount) {
            if (byAccount.size > 1 && id != account) {
                account = id
                w.heading(names[id] ?: id)
            }
            for (e in list) {
                val t = e.tx
                val cat = labels.getOrPut(e.category) { res.categoryLabel(e.category) }
                val text = listOf(t.counterparty, t.purpose).filter { it.isNotBlank() }.joinToString(" – ") + " · " + cat
                w.row(if (t.pending) pending else fmt.date(t.bookingDate), fmt.money(t.amount, signed = true), text)
            }
            w.gap()
        }
        w.small(res.getString(R.string.export_pdf_note))
    }
}
