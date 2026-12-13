package io.github.t0m5d1n3r.kontolupe.core.bank

import io.github.t0m5d1n3r.kontolupe.core.model.Account
import io.github.t0m5d1n3r.kontolupe.core.model.AccountType
import io.github.t0m5d1n3r.kontolupe.core.model.InstrumentType
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.Position
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.model.Transaction
import io.github.t0m5d1n3r.kontolupe.core.model.TransactionKind
import io.github.t0m5d1n3r.kontolupe.core.model.parseScaled
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.serialization.json.JsonElement

/** Lädt Konten, Umsätze und Depot und macht daraus einen [Snapshot]. */
class SnapshotFetcher(private val client: ComdirectClient, private val clock: () -> Long) {

    /**
     * Umsätze der letzten [monthsBack] Monate, mindestens aber ab 1. Januar des Vorjahres,
     * damit die Steuer-Übersicht das Vorjahr vollständig hat.
     */
    suspend fun fetch(today: LocalDate, monthsBack: Int = 14): Snapshot {
        val from = minOf(today.minus(DatePeriod(months = monthsBack)), LocalDate(today.year - 1, 1, 1))
        val accounts = client.get("/banking/clients/user/v2/accounts/balances", what = BankOperation.ACCOUNTS).values.mapNotNull(::mapAccount)

        val transactions = buildList {
            for (a in accounts) {
                addAll(fetchPending(a.id))
                addAll(fetchBooked(a.id, from))
            }
        }.sortedWith(compareByDescending<Transaction> { it.pending }.thenByDescending { it.bookingDate })

        val positions = buildList {
            val depots = client.get("/brokerage/clients/user/v3/depots", what = BankOperation.DEPOTS).values
            for (d in depots) {
                val id = d["depotId"].string ?: continue
                val r = client.get("/brokerage/v3/depots/${urlEncode(id)}/positions", mapOf("with-attr" to "instrument"), BankOperation.POSITIONS)
                addAll(r.values.mapNotNull(::mapPosition))
            }
        }

        return Snapshot(accounts, positions, transactions, fetchedAtMillis = clock())
    }

    private suspend fun fetchBooked(accountId: String, from: LocalDate): List<Transaction> {
        val path = "/banking/v1/accounts/${urlEncode(accountId)}/transactions"
        val out = mutableListOf<Transaction>()
        var first = 0
        // Der Datumsfilter ist nicht für jeden Kontotyp dokumentiert: lehnt die Bank ihn ab, ohne ihn weiter.
        var withDate = true
        repeat(MAX_PAGES) {
            val query = buildMap {
                put("transactionState", "BOOKED")
                if (withDate) put("min-bookingDate", from.toString())
                put("paging-first", first.toString())
                put("paging-count", PAGE_SIZE.toString())
            }
            val r = try {
                client.get(path, query, BankOperation.TRANSACTIONS)
            } catch (e: BankException.Server) {
                if (first == 0 && withDate && e.status in 400..499) {
                    withDate = false
                    client.get(path, query - "min-bookingDate", BankOperation.TRANSACTIONS)
                } else {
                    throw e
                }
            }
            val page = r.values
            out += page.mapNotNull { mapTransaction(it, accountId, pending = false) }
            first += page.size
            val matches = r["paging"]["matches"].string?.toIntOrNull()
            val oldest = page.mapNotNull { date(it["bookingDate"].string) }.minOrNull()
            if (page.size < PAGE_SIZE || (matches != null && first >= matches) || (oldest != null && oldest < from)) {
                return out.filter { it.bookingDate >= from }
            }
        }
        return out.filter { it.bookingDate >= from }
    }

    /** Vormerkungen sind nett, aber nicht wichtig: Fehler hier brechen den Abruf nicht ab. */
    private suspend fun fetchPending(accountId: String): List<Transaction> = try {
        client.get("/banking/v1/accounts/${urlEncode(accountId)}/transactions", mapOf("transactionState" to "NOTBOOKED"), BankOperation.PENDING_TRANSACTIONS)
            .values.mapNotNull { mapTransaction(it, accountId, pending = true) }
    } catch (_: BankException.Server) {
        emptyList()
    }

    companion object {
        private const val PAGE_SIZE = 500
        private const val MAX_PAGES = 20

        private fun money(j: JsonElement?): Money? = Money.parse(j["value"].string, j["unit"].string ?: "EUR")

        private fun date(s: String?): LocalDate? = s?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        internal fun mapAccount(j: JsonElement): Account? {
            val acc = j["account"]
            val id = j["accountId"].string ?: acc["accountId"].string ?: return null
            val typeKey = acc["accountType"]["key"].string.orEmpty()
            val label = acc["accountType"]["text"].string ?: "Konto"
            val type = when {
                typeKey == "CA" || label.contains("Giro", ignoreCase = true) -> AccountType.GIRO
                label.contains("Tagesgeld", ignoreCase = true) -> AccountType.TAGESGELD
                else -> AccountType.OTHER
            }
            return Account(
                id = id,
                displayId = acc["accountDisplayId"].string.orEmpty(),
                iban = acc["iban"].string.orEmpty(),
                type = type,
                label = label,
                balance = money(j["balance"]) ?: money(j["balanceEUR"]) ?: Money.ZERO,
            )
        }

        internal fun mapTransaction(j: JsonElement, accountId: String, pending: Boolean): Transaction? {
            val amount = money(j["amount"]) ?: return null
            val day = date(j["bookingDate"].string) ?: date(j["valutaDate"].string) ?: return null
            val typeKey = j["transactionType"]["key"].string.orEmpty()
            val purpose = purpose(j["remittanceInfo"].string)
            return Transaction(
                reference = j["reference"].string ?: "$accountId-$day-${amount.cents}-${purpose.hashCode()}",
                accountId = accountId,
                bookingDate = day,
                amount = amount,
                counterparty = counterparty(j, amount.isNegative),
                purpose = purpose,
                kind = when {
                    typeKey.contains("DIRECT_DEBIT") -> TransactionKind.DIRECT_DEBIT
                    typeKey.contains("CARD") -> TransactionKind.CARD
                    typeKey.contains("FEE") || typeKey.contains("CHARGE") -> TransactionKind.FEE
                    else -> TransactionKind.TRANSFER
                },
                pending = pending,
                counterpartyIban = party(j, amount.isNegative)["iban"].string.orEmpty(),
                typeText = j["transactionType"]["text"].string.orEmpty(),
                typeKey = typeKey,
                mandateId = j["directDebitMandateId"].string.orEmpty(),
                creditorId = j["directDebitCreditorId"].string.orEmpty(),
            )
        }

        /** Empfänger bei Ausgaben, Auftraggeber bei Eingängen (wie in der Finance Console). */
        private fun counterparty(j: JsonElement, outgoing: Boolean): String =
            party(j, outgoing)["holderName"].string?.trim().orEmpty()

        /** Erste vorhandene Gegenpartei in der Reihenfolge der Finance Console (`counterparty` in shared.mjs). */
        private fun party(j: JsonElement, outgoing: Boolean): JsonElement? {
            val debtor = j["deptor"] ?: j["debtor"]
            val candidates = if (outgoing) listOf(j["creditor"], j["remitter"], debtor) else listOf(j["remitter"], debtor, j["creditor"])
            return candidates.firstOrNull { it is kotlinx.serialization.json.JsonObject }
        }

        /** Verwendungszweck ohne die comdirect-Zeilenpräfixe "01", "02" … */
        internal fun purpose(raw: String?): String {
            var s = raw.orEmpty()
            if (s.startsWith("01")) s = s.drop(2).replace(Regex("""\s{2,}\d{2}(?=\S)"""), " ")
            return s.replace(Regex("""\s{2,}"""), " ").trim()
        }

        internal fun mapPosition(j: JsonElement): Position? {
            val inst = j["instrument"]
            val current = money(j["currentValue"]) ?: return null
            val purchase = money(j["purchaseValue"]) ?: current
            val rawType = inst["staticData"]["instrumentType"].string.orEmpty().trim()
        val typeText = rawType.uppercase()
            return Position(
                id = j["positionId"].string ?: j["wkn"].string ?: return null,
                name = inst["name"].string ?: inst["shortName"].string ?: j["wkn"].string.orEmpty(),
                isin = inst["isin"].string.orEmpty(),
                wkn = inst["wkn"].string ?: j["wkn"].string.orEmpty(),
                type = when {
                    "ETF" in typeText || "ETC" in typeText -> InstrumentType.ETF
                    "SHARE" in typeText || "AKTIE" in typeText -> InstrumentType.SHARE
                    "FUND" in typeText || "FONDS" in typeText -> InstrumentType.FUND
                    "BOND" in typeText || "ANLEIHE" in typeText -> InstrumentType.BOND
                    else -> InstrumentType.OTHER
                },
                quantityMilli = parseScaled(j["quantity"]["value"].string, 3) ?: 0,
                currentValue = current,
                purchaseValue = purchase,
                changeToday = money(j["profitLossPrevDayAbs"]) ?: Money.ZERO,
                instrumentType = rawType,
                price = money(j["currentPrice"]["price"]),
            )
        }
    }
}
