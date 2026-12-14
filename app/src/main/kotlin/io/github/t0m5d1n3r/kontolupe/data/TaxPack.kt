package io.github.t0m5d1n3r.kontolupe.data

import android.content.res.Resources
import android.graphics.Color
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.insights.CheckState
import io.github.t0m5d1n3r.kontolupe.core.insights.TaxReport
import io.github.t0m5d1n3r.kontolupe.core.insights.docFileName
import io.github.t0m5d1n3r.kontolupe.core.insights.taxPackFolder
import io.github.t0m5d1n3r.kontolupe.core.model.PostboxDocument
import io.github.t0m5d1n3r.kontolupe.ui.Fmt
import io.github.t0m5d1n3r.kontolupe.ui.webText
import kotlinx.datetime.LocalDate
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Steuer-Paket wie in der Finance Console (`buildTaxPack`): PDF-Übersicht, dieselben Zahlungen als CSV,
 * LIESMICH.txt und die steuerrelevanten Postbox-Dokumente – als ZIP, nur mit Android-Bordmitteln
 * (PdfDocument, java.util.zip). Die PDF wird in der Sprache der App erstellt, die CSV bleibt wie in der
 * Web-App deutsch (Semikolon, Dezimalkomma) für Excel und Steuerprogramme.
 */
class TaxPack(private val res: Resources) {
    private val fmt = Fmt(res.configuration.locales[0])

    fun csvName(year: Int) = "Zahlungen_$year.csv"
    fun zipName(year: Int) = "Steuer-Paket_$year.zip"

    fun zip(report: TaxReport, today: LocalDate, docs: List<Pair<PostboxDocument, ByteArray>>, failed: Int): ByteArray {
        val y = report.year
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            put("Steuer-Uebersicht_$y.pdf", pdf(report, today))
            put(csvName(y), report.csv().encodeToByteArray())
            val used = HashSet<String>()
            for ((doc, bytes) in docs) {
                var name = "postbox/${taxPackFolder(doc)}/${docFileName(doc)}"
                var n = 2
                while (!used.add(name)) name = "postbox/${taxPackFolder(doc)}/${n++}_${docFileName(doc)}"
                put(name, bytes)
            }
            put("LIESMICH.txt", readme(report, today, docs.size, failed).encodeToByteArray())
        }
        return out.toByteArray()
    }

    private fun readme(report: TaxReport, today: LocalDate, docs: Int, failed: Int): String {
        val y = report.year
        val lines = mutableListOf(
            res.getString(R.string.pack_created, y.toString(), fmt.date(today)),
            "",
            "- " + res.getString(R.string.pack_readme_pdf, y.toString()),
            "- " + res.getString(R.string.pack_readme_csv, y.toString()),
        )
        if (docs > 0) lines += "- " + res.getString(R.string.pack_readme_postbox, docs.toString())
        if (failed > 0) lines += "- " + res.getString(R.string.tax_pack_failed, failed.toString())
        lines += ""
        lines += res.getString(R.string.pack_readme_checklist)
        lines += res.getString(R.string.pack_readme_jstb)
        lines += res.getString(R.string.tax_disclaimer)
        lines += res.getString(R.string.tax_no_advice)
        return lines.joinToString("\r\n") + "\r\n"
    }

    // ------------------------------------------------------------------ PDF

    fun pdf(report: TaxReport, today: LocalDate): ByteArray {
        val label = { n: Int, total: Int -> res.getString(R.string.pdf_page, n.toString(), total.toString()) }
        // erster Durchgang nur für die Seitenzahl („Seite n von m“)
        val count = PdfWriter(null, label).run { content(this, report, today); discard() }
        return PdfWriter(count, label).run { content(this, report, today); finish() }
    }

    private fun content(w: PdfWriter, report: TaxReport, today: LocalDate) {
        val y = report.year.toString()
        w.title(res.getString(R.string.tax_title, y))
        w.small(res.getString(R.string.tax_accounts_hint, report.snapshot.accounts.size.toString()) + " · " + fmt.date(today))
        if (report.incomplete) {
            w.small(res.getString(R.string.tax_incomplete, y, report.loadedFrom?.let(fmt::date) ?: "–"), Color.rgb(0xb2, 0x5b, 0x00))
        }
        w.small(res.getString(R.string.tax_disclaimer))
        w.gap()

        // Beleg-Checkliste
        val cl = report.checklist
        w.heading(res.getString(R.string.tax_checklist_title, y) + " – " + res.getString(R.string.tax_checklist_progress, cl.done.toString(), cl.total.toString()))
        var sec = ""
        for (e in cl.items.filter { it.relevant }) {
            if (e.item.sec != sec) {
                sec = e.item.sec
                w.bold(res.webText(sec))
            }
            val mark = when (e.state) {
                CheckState.DONE -> "[x]"
                CheckState.NA -> "[–]"
                null -> "[  ]"
            }
            val hint = listOfNotNull(
                res.webText(e.item.hint).takeIf { e.item.hint.isNotEmpty() },
                if (e.hits > 0) res.getString(R.string.tax_hits, e.hits.toString(), y, fmt.money(e.sum)) else null,
            ).joinToString(" · ")
            w.text("$mark ${res.webText(e.item.label)}", indent = 8f)
            if (hint.isNotEmpty()) w.small(hint, indent = 26f)
        }
        w.small(res.getString(R.string.tax_checklist_note))
        w.gap()

        // Kapitalerträge und Freistellungsauftrag
        w.heading(res.getString(R.string.tax_capital_title))
        val f = report.fsa
        w.text(res.getString(R.string.capital_income, y, fmt.money(f.income)))
        w.text(res.getString(R.string.fsa_title, y) + ": " + fmt.money(f.fsa))
        w.text(if (f.exceeded) res.getString(R.string.fsa_exhausted) else res.getString(R.string.fsa_free, fmt.money(f.rest)))
        w.gap()

        // Bereiche mit Zahlungen
        for (g in report.groups.filter { it.items.isNotEmpty() }) {
            w.heading(res.webText(g.group.label) + " – " + res.webText(g.group.anlage))
            w.small(res.getString(R.string.tax_group_summary, g.items.size.toString(), fmt.money(g.sum)) + " · " + res.webText(g.group.hint))
            for (t in g.items.sortedBy { it.bookingDate }) {
                w.row(fmt.date(t.bookingDate), fmt.money(t.amount), listOf(t.counterparty, t.purpose).filter { it.isNotBlank() }.joinToString(" – "))
            }
            w.gap()
        }
        w.small(res.getString(R.string.tax_no_advice))
    }
}
