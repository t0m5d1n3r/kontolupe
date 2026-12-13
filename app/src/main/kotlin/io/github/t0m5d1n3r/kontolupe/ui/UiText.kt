package io.github.t0m5d1n3r.kontolupe.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.bank.BankException
import io.github.t0m5d1n3r.kontolupe.core.bank.BankOperation
import io.github.t0m5d1n3r.kontolupe.core.bank.BlockReason
import io.github.t0m5d1n3r.kontolupe.core.bank.GuardNotice
import io.github.t0m5d1n3r.kontolupe.data.Vault

/**
 * Text für die Anzeige, der erst in der Oberfläche in der eingestellten Sprache aufgelöst wird.
 * So bleibt der Zustand im ViewModel sprachneutral (Sprachwechsel zur Laufzeit).
 */
sealed interface UiText {
    /** Text aus den Ressourcen; Argumente dürfen selbst [UiText] sein. */
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText

    /** Fertiger Text, z. B. eine Meldung des Systems, die schon übersetzt ist. */
    data class Raw(val text: String) : UiText
}

fun uiText(@StringRes id: Int, vararg args: Any): UiText = UiText.Res(id, args.toList())

@Composable
fun UiText.resolve(): String = when (this) {
    is UiText.Raw -> text
    is UiText.Res -> stringResource(id, *args.map { if (it is UiText) it.resolve() else it }.toTypedArray())
}

/** Meldung für Laien; Originalangaben der Bank (Status, Verfahren) bleiben unverändert. */
fun BankException.toUiText(): UiText = when (this) {
    is BankException.InvalidClient -> uiText(R.string.error_invalid_client)
    is BankException.InvalidLogin -> uiText(R.string.error_invalid_login)
    is BankException.AccountLocked -> uiText(R.string.error_account_locked)
    is BankException.GuardBlocked -> reason.toUiText()
    is BankException.PushTimeout -> uiText(R.string.error_push_timeout)
    is BankException.PushRejected -> uiText(R.string.error_push_rejected, bankStatus)
    is BankException.WrongTan -> uiText(R.string.error_wrong_tan)
    is BankException.Cancelled -> uiText(R.string.error_cancelled)
    is BankException.NotLoggedIn -> uiText(R.string.error_not_logged_in)
    is BankException.SessionExpired -> uiText(R.string.error_session_expired)
    is BankException.Network -> uiText(R.string.error_network)
    is BankException.Server -> uiText(R.string.error_server, operation.toUiText(), status)
    is BankException.Protocol -> uiText(R.string.error_protocol, detail)
}

fun GuardNotice.toUiText(): UiText = when (this) {
    is GuardNotice.ManyOpenChallenges -> uiText(R.string.guard_many_open, count, bankLimit)
    GuardNotice.LastLoginRejected -> uiText(R.string.guard_last_login_rejected)
    is BlockReason.OpenChallenges -> uiText(R.string.guard_block_open, count)
    is BlockReason.WrongLogins -> uiText(R.string.guard_block_logins, count)
    is BlockReason.WrongTans -> uiText(R.string.guard_block_tans, count)
}

fun Vault.CredentialsLost.toUiText(): UiText = when (reason) {
    Vault.CredentialsLost.Reason.NONE_SAVED -> uiText(R.string.error_credentials_none)
    Vault.CredentialsLost.Reason.KEY_MISSING -> uiText(R.string.error_credentials_key_missing)
    Vault.CredentialsLost.Reason.KEY_INVALIDATED -> uiText(R.string.error_credentials_invalidated)
}

private fun BankOperation.toUiText(): UiText = uiText(
    when (this) {
        BankOperation.LOGIN -> R.string.op_login
        BankOperation.SESSION -> R.string.op_session
        BankOperation.REQUEST_TAN -> R.string.op_request_tan
        BankOperation.ACTIVATE_TAN -> R.string.op_activate_tan
        BankOperation.BANKING_ACCESS -> R.string.op_banking_access
        BankOperation.ACCOUNTS -> R.string.op_accounts
        BankOperation.DEPOTS -> R.string.op_depots
        BankOperation.POSITIONS -> R.string.op_positions
        BankOperation.TRANSACTIONS -> R.string.op_transactions
        BankOperation.PENDING_TRANSACTIONS -> R.string.op_pending_transactions
        BankOperation.DOCUMENTS -> R.string.op_documents
        BankOperation.DOCUMENT -> R.string.op_document
        BankOperation.OTHER -> R.string.op_other
    },
)
