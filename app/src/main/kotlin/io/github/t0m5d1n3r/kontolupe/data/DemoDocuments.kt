package io.github.t0m5d1n3r.kontolupe.data

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import io.github.t0m5d1n3r.kontolupe.core.model.PostboxDocument
import java.io.ByteArrayOutputStream

/**
 * Inhalt der erfundenen Postbox-Dokumente für den Demo-Modus und die Testbank: eine einfache PDF-Seite
 * (bzw. eine kleine HTML-Seite) mit dem Namen des Dokuments. Enthält keine echten Daten.
 */
object DemoDocuments {
    fun content(doc: PostboxDocument): ByteArray =
        if (doc.isHtml) html(doc) else pdf(doc)

    private fun html(doc: PostboxDocument): ByteArray {
        val name = doc.name.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        return """<!DOCTYPE html><html><head><meta charset="utf-8"><title>$name</title></head>
            |<body style="font-family:sans-serif"><h1>$name</h1><p>${doc.created ?: ""}</p>
            |<p>Kontolupe – Demo (erfundene Daten / made-up data)</p></body></html>""".trimMargin().encodeToByteArray()
    }

    private fun pdf(doc: PostboxDocument): ByteArray {
        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val c = page.canvas
            val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x1f, 0x5f, 0xa8) }
            c.drawRect(0f, 0f, 595f, 70f, accent)
            val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 16f; typeface = Typeface.DEFAULT_BOLD }
            c.drawText("Kontolupe – Demo", 40f, 44f, white)
            val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 18f; typeface = Typeface.DEFAULT_BOLD }
            val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 12f }
            var y = 120f
            for (line in wrap(doc.name, title, 515f)) {
                c.drawText(line, 40f, y, title)
                y += 24f
            }
            c.drawText(doc.created?.toString().orEmpty(), 40f, y + 6f, body)
            c.drawText("Beispieldokument mit erfundenen Daten.", 40f, y + 40f, body)
            c.drawText("Sample document with made-up data.", 40f, y + 58f, body)
            pdf.finishPage(page)
            return ByteArrayOutputStream().also { pdf.writeTo(it) }.toByteArray()
        } finally {
            pdf.close()
        }
    }
}

/** Bricht [text] an Leerzeichen so um, dass jede Zeile höchstens [width] Punkte breit ist. */
internal fun wrap(text: String, paint: Paint, width: Float): List<String> {
    val lines = mutableListOf<String>()
    for (para in text.split('\n')) {
        var line = ""
        for (word in para.split(' ').filter { it.isNotEmpty() }) {
            val next = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(next) <= width) {
                line = next
                continue
            }
            if (line.isNotEmpty()) lines += line
            // überlange Wörter hart trennen
            var rest = word
            while (paint.measureText(rest) > width) {
                val n = paint.breakText(rest, true, width, null).coerceAtLeast(1)
                lines += rest.take(n)
                rest = rest.drop(n)
            }
            line = rest
        }
        lines += line
    }
    return lines
}
