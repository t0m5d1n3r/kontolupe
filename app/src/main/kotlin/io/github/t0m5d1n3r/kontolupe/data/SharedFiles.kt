package io.github.t0m5d1n3r.kontolupe.data

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Dateien zum Anzeigen und Teilen (Postbox-Dokumente, CSV, Steuer-Paket).
 *
 * Sie liegen nur im Cache-Ordner der App (`cache/shared`), sind dort für andere Apps nicht lesbar und werden
 * nur über den FileProvider mit einer zeitlich begrenzten Leseberechtigung weitergegeben. Beim Sperren,
 * Beenden des Demo-Modus, Löschen und beim nächsten Start räumt die App den Ordner wieder auf.
 */
object SharedFiles {
    private const val DIR = "shared"

    private fun dir(context: Context): File = File(context.cacheDir, DIR).apply { mkdirs() }

    /** Schreibt [bytes] unter einem sicheren Dateinamen (ohne Pfadanteile) und gibt die Datei zurück. */
    fun write(context: Context, name: String, bytes: ByteArray): File {
        val safe = name.replace(Regex("""[/\\:*?"<>|\u0000-\u001f]"""), "-").trim().trimStart('.').ifEmpty { "Dokument" }.take(120)
        return File(dir(context), safe).apply { writeBytes(bytes) }
    }

    fun clear(context: Context) {
        File(context.cacheDir, DIR).deleteRecursively()
    }

    fun uri(context: Context, file: File): Uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)

    /** Öffnet die Datei in einer passenden App. Gibt false zurück, wenn keine App sie anzeigen kann. */
    fun open(context: Context, file: File, mime: String): Boolean {
        val uri = uri(context, file)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    /** Teilen-Menü des Systems (z. B. Mail, Drive, Dateien speichern). */
    fun share(context: Context, file: File, mime: String, title: String) {
        val uri = uri(context, file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, file.name)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(file.name, uri)
        context.startActivity(Intent.createChooser(send, title))
    }
}
