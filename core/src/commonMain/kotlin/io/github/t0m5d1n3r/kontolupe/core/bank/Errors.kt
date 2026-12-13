package io.github.t0m5d1n3r.kontolupe.core.bank

/** Zugangsdaten für die comdirect REST API. Werden nie ausgegeben oder protokolliert. */
data class ApiCredentials(
    val clientId: String,
    val clientSecret: String,
    val zugangsnummer: String,
    val pin: String,
) {
    override fun toString(): String = "ApiCredentials(***)"
}

/** Schritt oder Abruf, bei dem die Bank einen Fehler gemeldet hat (für die Anzeige in der App). */
enum class BankOperation { LOGIN, SESSION, REQUEST_TAN, ACTIVATE_TAN, BANKING_ACCESS, ACCOUNTS, DEPOTS, POSITIONS, TRANSACTIONS, PENDING_TRANSACTIONS, DOCUMENTS, DOCUMENT, OTHER }

/**
 * Fehler der Bankverbindung. Der Kern liefert nur Typ und Parameter; den Text für Laien
 * formuliert die App in der eingestellten Sprache. [message] ist ein technischer Text (Englisch).
 */
sealed class BankException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** Client-ID oder Client-Secret falsch. */
    class InvalidClient : BankException("invalid client credentials")

    /** Zugangsnummer oder PIN falsch. */
    class InvalidLogin(val failuresInARow: Int) : BankException("login rejected ($failuresInARow in a row)")

    /** Die Bank meldet einen gesperrten Zugang. */
    class AccountLocked : BankException("account locked")

    /** Der Sperrschutz der App verhindert eine weitere TAN-Anforderung. */
    class GuardBlocked(val reason: BlockReason) : BankException("blocked by guard: $reason")

    class PushTimeout : BankException("push approval timed out")

    /** [bankStatus] ist der Originalstatus der Bank (z. B. REJECTED) und wird unverändert angezeigt. */
    class PushRejected(val bankStatus: String) : BankException("push approval rejected: $bankStatus")
    class WrongTan : BankException("wrong TAN")
    class Cancelled : BankException("cancelled")
    class NotLoggedIn : BankException("not logged in")
    class SessionExpired : BankException("session expired")
    class Network(cause: Throwable? = null) : BankException("network error", cause)
    class Server(val status: Int, val operation: BankOperation) : BankException("HTTP $status during $operation")

    /** [detail] ist ein kurzer technischer Hinweis (Englisch). */
    class Protocol(val detail: String) : BankException("unexpected response: $detail")
}
