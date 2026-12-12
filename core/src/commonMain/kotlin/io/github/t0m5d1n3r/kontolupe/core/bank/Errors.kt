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

/** Fehler mit einem Text, den man Laien zeigen kann. */
sealed class BankException(val userMessage: String, cause: Throwable? = null) : Exception(userMessage, cause) {
    /** Client-ID oder Client-Secret falsch. */
    class InvalidClient : BankException(
        "Die Zugangsdaten für den Entwicklerzugang (Client-ID oder Client-Secret) stimmen nicht. Bitte erneut kopieren.",
    )

    /** Zugangsnummer oder PIN falsch. */
    class InvalidLogin(val failuresInARow: Int) : BankException(
        "Zugangsnummer oder PIN stimmen nicht. Achtung: Nach 3 Fehlversuchen sperrt die Bank den Zugang.",
    )

    /** Die Bank meldet einen gesperrten Zugang. */
    class AccountLocked : BankException(
        "Ihr Zugang ist bei der Bank gesperrt. Entsperren können Sie ihn auf der comdirect-Website oder telefonisch bei der comdirect.",
    )

    /** Der Sperrschutz der App verhindert eine weitere TAN-Anforderung. */
    class GuardBlocked(reason: String) : BankException(reason)

    class PushTimeout : BankException("Keine Bestätigung in der photoTAN-App erhalten. Sie können es erneut versuchen.")
    class PushRejected(status: String) : BankException(
        "Die Anmeldung wurde in der photoTAN-App abgelehnt oder ist abgelaufen. Sie können es erneut versuchen. (Meldung der Bank: $status)",
    )
    class WrongTan : BankException("Die TAN war nicht richtig.")
    class Cancelled : BankException("Abgebrochen.")
    class NotLoggedIn : BankException("Nicht mit comdirect verbunden.")
    class SessionExpired : BankException("Die Verbindung zur comdirect ist abgelaufen. Bitte neu verbinden.")
    class Network(cause: Throwable? = null) : BankException("Keine Verbindung zur comdirect. Bitte Internetverbindung prüfen.", cause)
    class Server(val status: Int, what: String) : BankException("$what: Die comdirect meldet einen Fehler (HTTP $status).")
    class Protocol(what: String) : BankException("Unerwartete Antwort der comdirect: $what")
}
