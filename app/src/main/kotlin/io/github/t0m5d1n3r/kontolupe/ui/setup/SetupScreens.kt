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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.bank.ApiCredentials
import io.github.t0m5d1n3r.kontolupe.data.UnlockResult
import io.github.t0m5d1n3r.kontolupe.data.canUnlock
import io.github.t0m5d1n3r.kontolupe.data.requestUnlock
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
        Heading("Willkommen bei Kontolupe")
        Para("Kontolupe zeigt Ihre comdirect-Konten, Umsätze und Ihr Depot übersichtlich auf dem Handy.")
        Bullet("Kostenlos, ohne Werbung, quelloffen")
        Bullet("Liest nur: kein Handel, keine Überweisungen")
        Bullet("Ihre Daten bleiben auf diesem Handy und gehen nur an die comdirect")
        Bullet("Freigabe ganz normal mit der photoTAN-App")
        Spacer(Modifier.height(24.dp))
        Button(onClick = onSetup, modifier = Modifier.fillMaxWidth()) { Text("Einrichten") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onDemo, modifier = Modifier.fillMaxWidth()) { Text("Erst einmal mit Beispieldaten ansehen") }
        Spacer(Modifier.height(16.dp))
        Text(
            "Kontolupe ist kein Angebot der comdirect bank AG.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
fun LockedScreen(onUnlocked: () -> Unit, onError: (String) -> Unit) {
    val activity = LocalActivity.current as FragmentActivity
    val scope = rememberCoroutineScope()
    val unlock: () -> Unit = {
        scope.launch {
            when (val r = activity.requestUnlock("Kontolupe entsperren", "Mit Fingerabdruck, Gesicht oder Geräte-PIN")) {
                UnlockResult.Success -> onUnlocked()
                is UnlockResult.Failed -> r.message?.let(onError)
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
            Heading("Kontolupe ist gesperrt")
            Text(
                "Ihre Daten sind verschlüsselt. Zum Öffnen bitte entsperren.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = unlock) { Text("Entsperren") }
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
    onError: (String) -> Unit,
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
            "Schritt ${step + 1} von $STEPS",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
        )

        when (step) {
            0 -> {
                Heading("photoTAN-App bereit?")
                Para("Kontolupe fragt die Freigabe genauso an wie die comdirect-Website: als Nachricht in der photoTAN-App, die Sie dort bestätigen.")
                Para("Ist die comdirect photoTAN-App auf diesem oder einem anderen Handy eingerichtet und die Freigabe per Push aktiv?")
                if (showPushHelp) {
                    Hint(
                        "So geht's: Installieren Sie die photoTAN-App der comdirect aus Google Play und folgen Sie dort der Aktivierung. " +
                            "In den Einstellungen der photoTAN-App lässt sich die Freigabe per Push einschalten. " +
                            "Danach geht es hier weiter.",
                    )
                }
                NavRow(
                    back = "Zurück" to onCancel,
                    next = "Ja, ist eingerichtet" to { step = 1 },
                )
                if (!showPushHelp) TextButton(onClick = { showPushHelp = true }) { Text("Nein, wie geht das?") }
            }
            1 -> {
                Heading("Zugang für Apps freischalten")
                Para("Damit Kontolupe mit Ihrer Bank sprechen darf, braucht es einmalig einen „Entwicklerzugang“. Der ist kostenlos und gehört nur Ihnen.")
                Numbered(1, "Melden Sie sich im Browser im comdirect Online-Banking an (am Handy oder am Computer).")
                Numbered(2, "Öffnen Sie den Bereich „Verwaltung“ und dort „Entwicklerzugang“.")
                Numbered(3, "Schalten Sie den Zugang frei, falls noch nicht geschehen. Bestätigen Sie dabei wie gewohnt mit der photoTAN-App.")
                Numbered(4, "Dort stehen dann Ihre „Client-ID“ und Ihr „Client-Secret“. Die brauchen Sie im nächsten Schritt.")
                Hint("Tipp: Am einfachsten öffnen Sie das Online-Banking im Browser dieses Handys, kopieren die beiden Werte und fügen sie im nächsten Schritt ein. Behandeln Sie beides wie ein Passwort und verschicken Sie es nicht per E-Mail oder Messenger.")
                NavRow(back = "Zurück" to { step = 0 }, next = "Weiter" to { step = 2 })
            }
            2 -> {
                Heading("Client-ID und Client-Secret")
                Para("Bitte genau so eingeben, wie sie im Online-Banking unter „Entwicklerzugang“ stehen.")
                PlainField("Client-ID", clientIdState, NoWhitespace, KeyboardType.Ascii)
                SecretField("Client-Secret", clientSecretState, NoWhitespace)
                val ok = clientId.length >= 6 && clientSecret.length >= 6
                NavRow(
                    back = "Zurück" to { if (isChange) onCancel() else step = 1 },
                    next = "Weiter" to { step = 3 },
                    nextEnabled = ok,
                )
            }
            3 -> {
                Heading("Zugangsnummer und PIN")
                Para("Dieselben Daten wie bei der Anmeldung auf der comdirect-Website.")
                PlainField("Zugangsnummer", zugangsnummerState, DigitsOnly, KeyboardType.Number)
                SecretField("PIN", pinState, null)
                Hint("Beides wird nur verschlüsselt auf diesem Handy gespeichert. Achtung: Nach 3 falschen Eingaben sperrt die Bank den Zugang. Kontolupe versucht es deshalb nie von selbst erneut.")
                NavRow(
                    back = "Zurück" to { step = 2 },
                    next = "Weiter" to { step = 4 },
                    nextEnabled = zugangsnummer.length in 6..12 && pin.length >= 4,
                )
            }
            else -> {
                Heading("Sichern und verbinden")
                if (!deviceSecure()) {
                    Hint("Auf diesem Handy ist keine Displaysperre eingerichtet. Bitte richten Sie in den Android-Einstellungen eine PIN, ein Muster oder einen Fingerabdruck ein. Ohne Displaysperre kann Kontolupe Ihre Zugangsdaten nicht sicher speichern.")
                }
                Para("Ihre Zugangsdaten werden jetzt mit einem Schlüssel verschlüsselt, den nur Ihr Fingerabdruck, Ihr Gesicht oder Ihre Geräte-PIN freigibt.")
                Para("Danach fragt Kontolupe die erste Freigabe an. Halten Sie die photoTAN-App bereit und bestätigen Sie die Nachricht dort.")
                NavRow(
                    back = "Zurück" to { step = 3 },
                    next = "Sichern und verbinden" to {
                        if (!deviceSecure()) {
                            onError("Bitte zuerst eine Displaysperre einrichten.")
                        } else if (!activity.canUnlock()) {
                            onError("Entsperren per Fingerabdruck, Gesicht oder Geräte-PIN ist auf diesem Handy gerade nicht möglich.")
                        } else if (prepareSave()) {
                            scope.launch {
                                when (val r = activity.requestUnlock("Zugangsdaten sichern", "Mit Fingerabdruck, Gesicht oder Geräte-PIN")) {
                                    UnlockResult.Success -> onSave(ApiCredentials(clientId, clientSecret, zugangsnummer, pin))
                                    is UnlockResult.Failed -> r.message?.let(onError)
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
