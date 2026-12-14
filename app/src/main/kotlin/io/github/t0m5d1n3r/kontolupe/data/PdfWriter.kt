package io.github.t0m5d1n3r.kontolupe.data

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/** Einfacher Schreiber für A4-Seiten mit Seitenumbruch (PdfDocument, Canvas). [total]: Seitenzahl für die Fußzeile. */
internal class PdfWriter(private val total: Int?, private val pageLabel: (Int, Int) -> String) {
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
