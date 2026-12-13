package io.github.t0m5d1n3r.kontolupe.core.bank

import io.github.t0m5d1n3r.kontolupe.core.model.PostboxDocument
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonElement

/**
 * Postbox der comdirect: Dokumentliste und Inhalt einzelner Dokumente, in der bestehenden Sitzung
 * (wie `fetchDocumentList` / `fetchDocument` in der Finance Console). Fordert nie eine TAN an.
 */
class PostboxFetcher(private val client: ComdirectClient) {

    /** Alle Dokumente, neueste zuerst. Lehnt die Bank große Seiten ab, wird mit kleineren weitergemacht. */
    suspend fun list(): List<PostboxDocument> {
        val out = mutableListOf<PostboxDocument>()
        val sizes = PAGE_SIZES.toMutableList()
        var first = 0
        var pages = 0
        while (pages < MAX_PAGES) {
            val count = sizes.first()
            val r = try {
                client.get(PATH, mapOf("paging-first" to first.toString(), "paging-count" to count.toString()), BankOperation.DOCUMENTS)
            } catch (e: BankException.Server) {
                // wie pagedFetch in der Finance Console: kleinere Seiten probieren, sonst aufgeben
                if (first == 0 && e.status in 400..499 && sizes.size > 1) {
                    sizes.removeAt(0)
                    continue
                }
                throw e
            }
            pages++
            val page = r.values
            out += page.mapNotNull(::mapDocument)
            first += page.size
            val matches = r["paging"]["matches"].string?.toIntOrNull()
            if (page.size < count || (matches != null && first >= matches)) break
        }
        return out.distinctBy { it.id }.sortedWith(compareByDescending<PostboxDocument> { it.created?.toString().orEmpty() })
    }

    /** Inhalt eines Dokuments (PDF oder HTML). */
    suspend fun content(doc: PostboxDocument): ByteArray =
        client.getBytes(
            "/messages/v2/documents/${urlEncode(doc.id)}",
            accept = if (doc.isHtml) "text/html" else "application/pdf",
            what = BankOperation.DOCUMENT,
        )

    companion object {
        private const val PATH = "/messages/clients/user/v2/documents"
        private val PAGE_SIZES = listOf(500, 100, 20)
        private const val MAX_PAGES = 20

        internal fun mapDocument(j: JsonElement): PostboxDocument? {
            val id = j["documentId"].string ?: return null
            val dateRaw = j["dateCreation"].string ?: j["dateCreation"]["date"].string
            return PostboxDocument(
                id = id,
                name = j["name"].string?.trim().orEmpty(),
                created = dateRaw?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                mimeType = j["mimeType"].string ?: "application/pdf",
                advertisement = j["advertisement"].string == "true",
                unread = j["documentMetaData"]["alreadyRead"].string == "false",
            )
        }
    }
}
