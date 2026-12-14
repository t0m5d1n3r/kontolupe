package io.github.t0m5d1n3r.kontolupe.ui.setup

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.fragment.app.FragmentActivity
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.bank.ApiCredentials
import io.github.t0m5d1n3r.kontolupe.data.UnlockResult
import io.github.t0m5d1n3r.kontolupe.data.canUnlock
import io.github.t0m5d1n3r.kontolupe.data.requestUnlock
import io.github.t0m5d1n3r.kontolupe.ui.LanguageButton
import io.github.t0m5d1n3r.kontolupe.ui.UiText
import io.github.t0m5d1n3r.kontolupe.ui.currentLanguageName
import io.github.t0m5d1n3r.kontolupe.ui.uiText
import kotlinx.coroutines.launch

/** Gerüst für alle Seiten außerhalb der Hauptansicht. */
@Composable
fun SetupPage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        content = content,
    )
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun Para(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun Hint(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Text(text, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

/** Eigene Illustration zum Schritt (passt sich hell/dunkel an); die Beschreibung lesen Bildschirmleser vor. */
@Composable
private fun Illustration(@DrawableRes image: Int, @StringRes description: Int) {
    Image(
        painterResource(image),
        contentDescription = stringResource(description),
        modifier = Modifier.fillMaxWidth().height(128.dp).padding(bottom = 16.dp),
    )
}

@Composable
private fun Logo() {
    Image(
        painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = null,
        modifier = Modifier.size(120.dp).padding(bottom = 8.dp),
    )
}

// ---------------------------------------------------------------------- Willkommen

@Composable
fun WelcomeScreen(onSetup: () -> Unit, onDemo: () -> Unit) {
    SetupPage {
        Logo()
        Heading(stringResource(R.string.welcome_title))
        Para(stringResource(R.string.welcome_intro))
        Bullet(stringResource(R.string.welcome_bullet_free))
        Bullet(stringResource(R.string.welcome_bullet_readonly))
        Bullet(stringResource(R.string.welcome_bullet_local))
        Bullet(stringResource(R.string.welcome_bullet_phototan))
        Spacer(Modifier.height(24.dp))
        Button(onClick = onSetup, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.welcome_setup)) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onDemo, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.welcome_demo)) }
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        val languageLabel = stringResource(R.string.more_language) + ": " + currentLanguageName()
        LanguageButton { onClick -> TextButton(onClick = onClick) { Text(languageLabel) } }
    }
}

@Composable
private fun Bullet(text: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Text("•", Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodyLarge)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

// ---------------------------------------------------------------------- Sperrbildschirm

@Composable
fun LockedScreen(onUnlocked: () -> Unit, onError: (UiText) -> Unit) {
    val activity = LocalActivity.current as FragmentActivity
    val scope = rememberCoroutineScope()
    val promptTitle = stringResource(R.string.unlock_prompt_title)
    val promptSubtitle = stringResource(R.string.unlock_prompt_subtitle)
    val unlock: () -> Unit = {
        scope.launch {
            when (val r = activity.requestUnlock(promptTitle, promptSubtitle)) {
                UnlockResult.Success -> onUnlocked()
                is UnlockResult.Failed -> r.message?.let { onError(UiText.Raw(it)) }
            }
        }
    }
    // Beim Öffnen einmal von selbst fragen; nach Abbruch bleibt der Knopf.
    var autoPrompted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!autoPrompted) {
            autoPrompted = true
            unlock()
        }
    }
    SetupPage {
        Spacer(Modifier.height(48.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Logo()
            Heading(stringResource(R.string.locked_title))
            Text(
                stringResource(R.string.locked_text),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = unlock) { Text(stringResource(R.string.locked_unlock)) }
        }
    }
}

// ---------------------------------------------------------------------- Einrichtung

private const val STEPS = 5

/**
 * Einrichtungsassistent. Die Eingaben liegen nur im Arbeitsspeicher (nicht im gespeicherten
 * Zustand der Activity), bis sie verschlüsselt abgelegt werden.
 */
@Composable
fun SetupWizard(
    isChange: Boolean,
    deviceSecure: () -> Boolean,
    prepareSave: () -> Boolean,
    onSave: (ApiCredentials) -> Unit,
    onCancel: () -> Unit,
    onError: (UiText) -> Unit,
) {
    var step by rememberSaveable { mutableIntStateOf(if (isChange) 2 else 0) }
    // Bewusst remember statt rememberTextFieldState: Letzteres legt den Text im gespeicherten Zustand ab.
    val clientIdState = remember { TextFieldState() }
    val clientSecretState = remember { TextFieldState() }
    val zugangsnummerState = remember { TextFieldState() }
    val pinState = remember { TextFieldState() }
    val clientId = clientIdState.text.toString()
    val clientSecret = clientSecretState.text.toString()
    val zugangsnummer = zugangsnummerState.text.toString()
    val pin = pinState.text.toString()
    var showPushHelp by rememberSaveable { mutableStateOf(false) }
    val activity = LocalActivity.current as FragmentActivity
    val scope = rememberCoroutineScope()
    val firstStep = if (isChange) 2 else 0

    BackHandler { if (step > firstStep) step-- else onCancel() }

    SetupPage {
        LinearProgressIndicator(progress = { (step + 1f) / STEPS }, modifier = Modifier.fillMaxWidth())
        Text(
            stringResource(R.string.wizard_step, step + 1, STEPS),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
        )

        when (step) {
            0 -> {
                Illustration(R.drawable.illu_push, R.string.illu_push_desc)
                Heading(stringResource(R.string.wizard_phototan_title))
                Para(stringResource(R.string.wizard_phototan_text1))
                Para(stringResource(R.string.wizard_phototan_text2))
                if (showPushHelp) Hint(stringResource(R.string.wizard_phototan_help))
                NavRow(
                    back = stringResource(R.string.action_back) to onCancel,
                    next = stringResource(R.string.wizard_phototan_yes) to { step = 1 },
                )
                if (!showPushHelp) TextButton(onClick = { showPushHelp = true }) { Text(stringResource(R.string.wizard_phototan_no)) }
            }
            1 -> {
                Illustration(R.drawable.illu_dev_access, R.string.illu_access_desc)
                Heading(stringResource(R.string.wizard_access_title))
                Para(stringResource(R.string.wizard_access_intro))
                Numbered(1, stringResource(R.string.wizard_access_step1))
                Numbered(2, stringResource(R.string.wizard_access_step2))
                Numbered(3, stringResource(R.string.wizard_access_step3))
                Numbered(4, stringResource(R.string.wizard_access_step4))
                Hint(stringResource(R.string.wizard_access_tip))
                NavRow(back = stringResource(R.string.action_back) to { step = 0 }, next = stringResource(R.string.action_next) to { step = 2 })
            }
            2 -> {
                Illustration(R.drawable.illu_credentials, R.string.illu_credentials_desc)
                Heading(stringResource(R.string.wizard_client_title))
                Para(stringResource(R.string.wizard_client_text))
                PlainField(stringResource(R.string.label_client_id), clientIdState, NoWhitespace, KeyboardType.Ascii)
                SecretField(stringResource(R.string.label_client_secret), clientSecretState, NoWhitespace)
                val ok = clientId.length >= 6 && clientSecret.length >= 6
                NavRow(
                    back = stringResource(R.string.action_back) to { if (isChange) onCancel() else step = 1 },
                    next = stringResource(R.string.action_next) to { step = 3 },
                    nextEnabled = ok,
                )
            }
            3 -> {
                Illustration(R.drawable.illu_login, R.string.illu_login_desc)
                Heading(stringResource(R.string.wizard_login_title))
                Para(stringResource(R.string.wizard_login_text))
                PlainField(stringResource(R.string.label_zugangsnummer), zugangsnummerState, DigitsOnly, KeyboardType.Number)
                SecretField(stringResource(R.string.label_pin), pinState, null)
                Hint(stringResource(R.string.wizard_login_hint))
                NavRow(
                    back = stringResource(R.string.action_back) to { step = 2 },
                    next = stringResource(R.string.action_next) to { step = 4 },
                    nextEnabled = zugangsnummer.length in 6..12 && pin.length >= 4,
                )
            }
            else -> {
                Illustration(R.drawable.illu_secure, R.string.illu_secure_desc)
                Heading(stringResource(R.string.wizard_save_title))
                if (!deviceSecure()) Hint(stringResource(R.string.wizard_save_no_lock))
                Para(stringResource(R.string.wizard_save_text1))
                Para(stringResource(R.string.wizard_save_text2))
                val promptTitle = stringResource(R.string.save_prompt_title)
                val promptSubtitle = stringResource(R.string.unlock_prompt_subtitle)
                NavRow(
                    back = stringResource(R.string.action_back) to { step = 3 },
                    next = stringResource(R.string.wizard_save_button) to {
                        if (!deviceSecure()) {
                            onError(uiText(R.string.error_no_screen_lock))
                        } else if (!activity.canUnlock()) {
                            onError(uiText(R.string.error_unlock_unavailable))
                        } else if (prepareSave()) {
                            scope.launch {
                                when (val r = activity.requestUnlock(promptTitle, promptSubtitle)) {
                                    UnlockResult.Success -> onSave(ApiCredentials(clientId, clientSecret, zugangsnummer, pin))
                                    is UnlockResult.Failed -> r.message?.let { onError(UiText.Raw(it)) }
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun Numbered(n: Int, text: String) {
    Row(Modifier.padding(vertical = 6.dp)) {
        Text("$n.", Modifier.padding(end = 10.dp), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Entfernt Leerzeichen und Zeilenumbrüche, die beim Kopieren oft mitkommen. */
private val NoWhitespace = InputTransformation {
    val text = asCharSequence()
    if (text.any(Char::isWhitespace)) replace(0, length, text.filterNot(Char::isWhitespace))
}

private val DigitsOnly = InputTransformation {
    // Eingefügtes wie „1234 5678“ nicht verwerfen, sondern auf die Ziffern reduzieren
    val text = asCharSequence()
    if (!text.all(Char::isDigit)) replace(0, length, text.filter(Char::isDigit))
}

// Keine Vorschläge und kein Lernen der Tastatur für Zugangsdaten
private fun keyboard(type: KeyboardType) = KeyboardOptions(keyboardType = type, autoCorrectEnabled = false, imeAction = ImeAction.Next)

@Composable
private fun PlainField(label: String, state: TextFieldState, transformation: InputTransformation?, type: KeyboardType) {
    OutlinedTextField(
        state = state,
        label = { Text(label) },
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = transformation,
        keyboardOptions = keyboard(type),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    )
}

/** Verdeckte Eingabe; Android blendet dabei auch Tastatur-Vorschläge und das Kopieren aus. */
@Composable
private fun SecretField(label: String, state: TextFieldState, transformation: InputTransformation?) {
    OutlinedSecureTextField(
        state = state,
        label = { Text(label) },
        inputTransformation = transformation,
        keyboardOptions = keyboard(KeyboardType.Password),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    )
}

@Composable
private fun NavRow(back: Pair<String, () -> Unit>, next: Pair<String, () -> Unit>, nextEnabled: Boolean = true) {
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = back.second) { Text(back.first) }
        Button(onClick = next.second, enabled = nextEnabled) { Text(next.first) }
    }
}
