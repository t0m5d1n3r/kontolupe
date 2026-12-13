package io.github.t0m5d1n3r.kontolupe.core.bank

/**
 * Plattformneutrale HTTP-Schnittstelle. Android setzt sie mit OkHttp um, das iPhone später mit
 * NSURLSession, die Tests mit einem nachgebauten Server.
 */
fun interface HttpTransport {
    /** Wirft bei Netzwerkfehlern (keine Verbindung, Zeitüberschreitung) eine Ausnahme. */
    suspend fun execute(request: HttpRequest): HttpResponse
}

data class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
    val contentType: String? = null,
    /** Antwort als Bytes liefern (z. B. PDF aus der Postbox) statt als Text. */
    val binary: Boolean = false,
) {
    // Kopfzeilen und Inhalt können Zugangsdaten oder Tokens enthalten: nie ausgeben.
    override fun toString(): String = "HttpRequest($method ${url.substringBefore('?')})"
}

class HttpResponse(
    val status: Int,
    /** Kopfzeilen mit kleingeschriebenen Namen. */
    val headers: Map<String, String> = emptyMap(),
    val body: String = "",
    /** Inhalt als Bytes bei [HttpRequest.binary]; sonst null. */
    val bytes: ByteArray? = null,
) {
    val ok: Boolean get() = status in 200..299
    fun header(name: String): String? = headers[name.lowercase()]
    override fun toString(): String = "HttpResponse($status)"
}

internal fun formEncode(params: Map<String, String>): String =
    params.entries.joinToString("&") { (k, v) -> urlEncode(k) + "=" + urlEncode(v) }

internal fun urlEncode(s: String): String {
    val sb = StringBuilder()
    for (b in s.encodeToByteArray()) {
        val c = b.toInt() and 0xff
        val ch = c.toChar()
        if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '.' || ch == '~') {
            sb.append(ch)
        } else {
            sb.append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 0xf])
        }
    }
    return sb.toString()
}
