package io.github.t0m5d1n3r.kontolupe.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.t0m5d1n3r.kontolupe.Connection
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.bank.LoginStep
import io.github.t0m5d1n3r.kontolupe.core.bank.TanChallenge
import kotlinx.coroutines.delay

/** Dialog während der Anmeldung: Warten auf Push, Ausweich-TAN-Eingabe, Abbrechen. */
@Composable
fun ConnectionDialog(connection: Connection, onCancel: () -> Unit, onSubmitTan: (String) -> Unit) {
    val step = (connection as? Connection.Connecting)?.step ?: return
    // Neue TAN-Abfrage (z. B. nach falscher TAN) beginnt mit leerem Feld
    var tan by remember(step) { mutableStateOf("") }
    val canSend = step is LoginStep.AwaitingTan && tan.length >= 4

    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(stringResource(if (step is LoginStep.AwaitingTan) R.string.conn_title_tan else R.string.conn_title_login)) },
        text = {
            // Scrollbar, damit Grafik, Feld und Hinweise auch auf kleinen Bildschirmen erreichbar sind
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when (step) {
                    is LoginStep.AwaitingPush -> PushWait(step.deadlineMillis)
                    is LoginStep.AwaitingTan -> TanEntry(step.challenge, step.attemptsLeft, tan, { tan = it }) {
                        if (canSend) onSubmitTan(tan)
                    }
                    LoginStep.CheckingCredentials -> Progress(stringResource(R.string.conn_checking))
                    LoginStep.RequestingTan -> Progress(stringResource(R.string.conn_requesting))
                    LoginStep.Finishing -> Progress(stringResource(R.string.conn_finishing))
                }
            }
        },
        confirmButton = {
            if (step is LoginStep.AwaitingTan) {
                TextButton(onClick = { onSubmitTan(tan) }, enabled = canSend) { Text(stringResource(R.string.conn_send_tan)) }
            }
        },
        dismissButton = {
            if (step !is LoginStep.Finishing) TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun Progress(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
        Text(text)
    }
}

@Composable
private fun PushWait(deadlineMillis: Long) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(deadlineMillis) {
        while (now < deadlineMillis) {
            delay(500)
            now = System.currentTimeMillis()
        }
    }
    val total = 150_000f
    val left = ((deadlineMillis - now).coerceAtLeast(0) / 1000)
    Column {
        Text(stringResource(R.string.push_wait_text), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        LinearProgressIndicator(progress = { ((deadlineMillis - now) / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.push_time_left, "${left / 60}:${(left % 60).toString().padStart(2, '0')}"), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.push_cancel_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TanEntry(
    challenge: TanChallenge,
    attemptsLeft: Int,
    tan: String,
    onTanChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val image = remember(challenge.challenge) {
        if (challenge.type != TanChallenge.TYPE_PHOTO) null
        else runCatching {
            val bytes = Base64.decode(challenge.challenge, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    Column {
        when (challenge.type) {
            TanChallenge.TYPE_PHOTO -> Text(stringResource(R.string.tan_photo_text))
            TanChallenge.TYPE_SMS -> Text(challenge.challenge?.let { stringResource(R.string.tan_sms_text_to, it) } ?: stringResource(R.string.tan_sms_text))
            else -> Text(stringResource(R.string.tan_other_text, challenge.type))
        }
        if (image != null) {
            Spacer(Modifier.height(12.dp))
            Image(image, contentDescription = stringResource(R.string.tan_image_desc), modifier = Modifier.size(220.dp).align(Alignment.CenterHorizontally))
        } else if (challenge.type == TanChallenge.TYPE_PHOTO) {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.tan_image_error),
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = tan,
            onValueChange = { v -> onTanChange(v.filter { it.isLetterOrDigit() }.take(12)) },
            label = { Text(stringResource(R.string.label_tan)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            pluralStringResource(R.plurals.tan_attempts_left, attemptsLeft, attemptsLeft),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}
