package io.github.t0m5d1n3r.kontolupe.ui.screens

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.BuildConfig
import io.github.t0m5d1n3r.kontolupe.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Projektseite (Quellcode, Fragen, Fehler). Kein Link auf Seiten der Bank. */
internal const val PROJECT_URL = "github.com/t0m5d1n3r/kontolupe"

private val FAQ = listOf(
    R.string.faq_q1 to R.string.faq_a1,
    R.string.faq_q2 to R.string.faq_a2,
    R.string.faq_q3 to R.string.faq_a3,
    R.string.faq_q4 to R.string.faq_a4,
    R.string.faq_q5 to R.string.faq_a5,
    R.string.faq_q6 to R.string.faq_a6,
    R.string.faq_q7 to R.string.faq_a7,
    R.string.faq_q8 to R.string.faq_a8,
)

/** Häufige Fragen, offline lesbar; Antworten klappen beim Antippen auf. */
@Composable
fun HelpScreen(modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp).testTag("help-list")) {
        Hint(stringResource(R.string.more_help_text))
        FAQ.forEachIndexed { i, (q, a) -> FaqCard(i, q, a) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FaqCard(index: Int, @StringRes question: Int, @StringRes answer: Int) {
    var open by rememberSaveable(index) { mutableStateOf(index == 0) }
    val stateText = stringResource(if (open) R.string.state_expanded else R.string.state_collapsed)
    AppCard(Modifier.fillMaxWidth().padding(vertical = 4.dp).animateContentSize()) {
        Column(
            Modifier
                .clickable(role = Role.Button) { open = !open }
                .semantics { stateDescription = stateText }
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    stringResource(question),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(if (open) "−" else "+", Modifier.padding(start = 8.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
            }
            if (open) {
                Text(
                    stringResource(answer, PROJECT_URL),
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** Bibliotheken der App, alle unter Apache 2.0 (Stand der Abhängigkeiten in gradle/libs.versions.toml). */
private val LIBRARIES = listOf(
    "AndroidX (Activity, Biometric, Core, Fragment, Lifecycle)",
    "Jetpack Compose, Material 3",
    "Kotlin Standard Library",
    "kotlinx.coroutines, kotlinx-datetime, kotlinx.serialization",
    "OkHttp, Okio",
)

/** Über die App: Version, Haftungsausschluss, Datenschutz und Lizenzen. */
@Composable
fun AboutScreen(modifier: Modifier = Modifier) {
    var license by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp).testTag("about-list")) {
        Text(stringResource(R.string.more_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)

        SectionTitle(stringResource(R.string.about_disclaimer_title))
        Text(stringResource(R.string.about_disclaimer), style = MaterialTheme.typography.bodyMedium)

        SectionTitle(stringResource(R.string.about_privacy_title))
        Text(stringResource(R.string.about_privacy), style = MaterialTheme.typography.bodyMedium)

        SectionTitle(stringResource(R.string.about_licenses_title))
        Text(stringResource(R.string.about_licenses_text, PROJECT_URL), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = { license = R.raw.license_mit }, Modifier.padding(top = 4.dp)) {
            Text("Kontolupe · MIT")
        }
        LIBRARIES.forEach { name ->
            Text("• $name · Apache 2.0", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedButton(onClick = { license = R.raw.license_apache2 }, Modifier.padding(top = 8.dp)) {
            Text("Apache License 2.0")
        }
        Spacer(Modifier.height(16.dp))
    }
    license?.let { LicenseDialog(it) { license = null } }
}

@Composable
private fun LicenseDialog(@RawRes raw: Int, onDismiss: () -> Unit) {
    val res = LocalResources.current
    val text by produceState("", raw) {
        value = withContext(Dispatchers.IO) { res.openRawResource(raw).bufferedReader().use { it.readText() } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about_show_license)) },
        text = {
            Text(
                text,
                Modifier.verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
