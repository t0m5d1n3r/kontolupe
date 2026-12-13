package io.github.t0m5d1n3r.kontolupe.data

import android.content.res.Resources
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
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

/** Einfacher Schreiber für A4-Seiten mit Seitenumbruch (PdfDocument, Canvas). [total]: Seitenzahl für die Fußzeile. */
private class PdfWriter(private val total: Int?, private val pageLabel: (Int, Int) -> String) {
    private val pageW = 595f
    private val pageH = 842f
    private val margin = 40f
    private val width = pageW - 2 * margin
    private val pdf = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var pageNo = 0
    private var y = 0f

    private val titlePaint = paint(18f, bold = true, color = Color.rgb(0x1f, 0x5f, 0xa8))
    private val headPaint = paint(12.5f, bold = true, color = Color.rgb(0x1f, 0x5f, 0xa8))
    private val boldPaint = paint(10f, bold = true)
    private val textPaint = paint(10f)
    private val cellPaint = paint(9f)
    private val smallPaint = paint(8.5f, color = Color.DKGRAY)

    private fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun ensure(h: Float) {
        if (page == null || y + h > pageH - margin - 16f) newPage()
    }

    private fun closePage() {
        val p = page ?: return
        if (total != null) {
            val text = pageLabel(pageNo, total)
            p.canvas.drawText(text, pageW - margin - smallPaint.measureText(text), pageH - margin / 2, smallPaint)
        }
        pdf.finishPage(p)
        page = null
    }

    private fun newPage() {
        closePage()
        pageNo++
        page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW.toInt(), pageH.toInt(), pageNo).create())
        y = margin
    }

    private fun draw(text: String, p: Paint, indent: Float = 0f) {
        val lineH = p.textSize * 1.35f
        for (line in wrap(text, p, width - indent)) {
            ensure(lineH)
            y += lineH
            page!!.canvas.drawText(line, margin + indent, y - p.textSize * 0.3f, p)
        }
    }

    fun title(text: String) = draw(text, titlePaint)

    fun heading(text: String) {
        ensure(48f)
        y += 6f
        draw(text, headPaint)
    }

    fun bold(text: String) {
        y += 3f
        draw(text, boldPaint)
    }

    fun text(text: String, indent: Float = 0f) = draw(text, textPaint, indent)

    fun small(text: String, color: Int = Color.DKGRAY, indent: Float = 0f) {
        smallPaint.color = color
        draw(text, smallPaint, indent)
        smallPaint.color = Color.DKGRAY
    }

    fun gap() {
        y += 8f
    }

    /** Tabellenzeile: Datum links, Betrag rechtsbündig, Text daneben umbrochen. */
    fun row(date: String, amount: String, text: String) {
        val dateW = 72f
        val amountW = 78f
        val textX = dateW + amountW + 12f
        val lineH = smallPaint.textSize * 1.4f
        val textLines = wrap(text, smallPaint, width - textX).ifEmpty { listOf("") }
        ensure(lineH)
        val base = y + lineH - smallPaint.textSize * 0.3f
        page!!.canvas.drawText(date, margin, base, cellPaint)
        page!!.canvas.drawText(amount, margin + dateW + amountW - cellPaint.measureText(amount), base, cellPaint)
        textLines.forEachIndexed { i, line ->
            if (i > 0) ensure(lineH)
            y += lineH
            page!!.canvas.drawText(line, margin + textX, y - smallPaint.textSize * 0.3f, smallPaint)
        }
    }

    /** Verwirft das Dokument und gibt die Seitenzahl zurück (erster Durchgang). */
    fun discard(): Int {
        closePage()
        pdf.close()
        return pageNo.coerceAtLeast(1)
    }

    fun finish(): ByteArray {
        if (pageNo == 0) newPage()
        closePage()
        return try {
            ByteArrayOutputStream().also { pdf.writeTo(it) }.toByteArray()
        } finally {
            pdf.close()
        }
    }
}

