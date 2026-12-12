package io.github.t0m5d1n3r.kontolupe.core.bank

/** Dauerhafter Speicher für die Zähler des Sperrschutzes (überlebt App-Neustarts). */
interface GuardStore {
    fun load(): GuardState
    fun save(state: GuardState)
}

data class GuardState(
    /** TAN-Anforderungen ohne erfolgreiche Freigabe seit der letzten erfolgreichen Anmeldung. */
    val openChallenges: Int = 0,
    /** Falsch eingegebene TANs (photoTAN-Grafik oder mobileTAN) in Folge. */
    val wrongTans: Int = 0,
    /** Abgelehnte Anmeldungen (Zugangsnummer oder PIN falsch) in Folge. */
    val wrongLogins: Int = 0,
)

class MemoryGuardStore(private var state: GuardState = GuardState()) : GuardStore {
    override fun load() = state
    override fun save(state: GuardState) { this.state = state }
}

/**
 * Schützt vor der Sperre des Online-Bankings. comdirect sperrt nach fünf TAN-Anforderungen ohne
 * gültige Freigabe, nach drei falschen TANs und nach drei falschen PINs. Die App bleibt mit Abstand
 * darunter und wiederholt nie selbst.
 */
class TanGuard(private val store: GuardStore) {
    val state: GuardState get() = store.load()

    /** Ab hier zeigt die App eine deutliche Warnung. */
    val warning: String?
        get() {
            val s = state
            return when {
                blockReason != null -> blockReason
                s.openChallenges >= WARN_OPEN -> "Es gibt bereits ${s.openChallenges} TAN-Anforderungen ohne Freigabe. " +
                    "Nach $BANK_LIMIT_OPEN sperrt die Bank den Zugang. Bitte die nächste Anfrage unbedingt in der photoTAN-App bestätigen."
                s.wrongLogins >= 1 -> "Die letzte Anmeldung wurde abgelehnt (Zugangsnummer oder PIN). Nach 3 Fehlversuchen sperrt die Bank den Zugang."
                else -> null
            }
        }

    /** Grund, warum die App gerade keine Anmeldung zulässt, sonst null. */
    val blockReason: String?
        get() {
            val s = state
            return when {
                s.openChallenges >= BLOCK_OPEN -> "Zum Schutz vor einer Sperre fordert die App keine weitere TAN an: " +
                    "${s.openChallenges} Anfragen wurden nicht freigegeben. Bitte melden Sie sich einmal auf der comdirect-Website " +
                    "oder in der comdirect-App an. Danach können Sie den Zähler in Kontolupe unter „Mehr“ zurücksetzen."
                s.wrongLogins >= BLOCK_LOGINS -> "Zum Schutz vor einer Sperre versucht die App keine weitere Anmeldung: " +
                    "Zugangsnummer oder PIN wurden ${s.wrongLogins}-mal abgelehnt. Bitte prüfen und unter „Mehr“ neu eingeben."
                s.wrongTans >= BLOCK_WRONG_TANS -> "Zum Schutz vor einer Sperre nimmt die App keine weitere TAN an: " +
                    "${s.wrongTans} TANs waren falsch. Bitte melden Sie sich einmal auf der comdirect-Website oder in der " +
                    "comdirect-App an und setzen Sie danach den Zähler unter „Mehr“ zurück."
                else -> null
            }
        }

    /** Weitere TAN-Eingaben im Ausweichweg erlaubt? */
    val tanAttemptsLeft: Int get() = (BLOCK_WRONG_TANS - state.wrongTans).coerceAtLeast(0)

    fun checkLoginAllowed() {
        blockReason?.let { throw BankException.GuardBlocked(it) }
    }

    /** Vor jeder TAN-Anforderung aufrufen: Der Zähler steigt, bevor die Bank die Anfrage sieht. */
    fun beforeChallenge() {
        checkLoginAllowed()
        update { it.copy(openChallenges = it.openChallenges + 1) }
    }

    fun onLoginRejected(): Int {
        update { it.copy(wrongLogins = it.wrongLogins + 1) }
        return state.wrongLogins
    }

    fun onLoginAccepted() = update { it.copy(wrongLogins = 0) }

    fun onWrongTan() = update { it.copy(wrongTans = it.wrongTans + 1) }

    /** Freigabe erfolgreich: Die Bank setzt ihre Zähler zurück, die App auch. */
    fun onChallengeApproved() = update { GuardState() }

    /** Der Nutzer bestätigt, dass er sich anderswo erfolgreich angemeldet hat (setzt die Bank-Zähler zurück). */
    fun resetAfterExternalLogin() = update { GuardState() }

    /** Neue Zugangsdaten eingegeben: abgelehnte Anmeldungen zählen nicht mehr. */
    fun resetLoginFailures() = update { it.copy(wrongLogins = 0) }

    private fun update(f: (GuardState) -> GuardState) = store.save(f(store.load()))

    companion object {
        const val BANK_LIMIT_OPEN = 5
        const val WARN_OPEN = 2
        const val BLOCK_OPEN = 3
        const val BLOCK_LOGINS = 2
        const val BLOCK_WRONG_TANS = 2
    }
}
