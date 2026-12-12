package io.github.t0m5d1n3r.kontolupe

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import io.github.t0m5d1n3r.kontolupe.data.Vault
import org.junit.After
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Oberflächentests gegen die nachgebaute comdirect (Variante „mock“).
 * Die PIN der Testbank wählt das Verhalten, siehe MockBankTransport.
 * Das Gerät bekommt die Displaysperre-PIN [DEVICE_PIN], damit Keystore und Entsperren echt laufen.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun start() {
        Vault(InstrumentationRegistry.getInstrumentation().targetContext).wipe()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun stop() {
        scenario?.close()
    }

    @Test
    fun demoShowsOverviewAndAllTabs() {
        compose.onNodeWithText("Erst einmal mit Beispieldaten ansehen").performClick()
        waitFor("28.500,50", substring = true)
        tab("Umsätze")
        compose.onNodeWithText("Hausverwaltung Schmidt", useUnmergedTree = true, substring = true).assertExists()
        tab("Depot")
        compose.onNodeWithText("iShares Core MSCI World UCITS ETF").assertExists()
        tab("Mehr")
        compose.onNodeWithText("Demo beenden").performClick()
        compose.onNodeWithText("Willkommen bei Kontolupe").assertExists()
    }

    @Test
    fun wizardOnlyContinuesWithPlausibleInput() {
        compose.onNodeWithText("Einrichten").performClick()
        compose.onNodeWithText("Ja, ist eingerichtet").performClick()
        compose.onNodeWithText("Weiter").performClick()
        compose.onNodeWithText("Weiter").assertIsNotEnabled()
        compose.onNodeWithText("Client-ID").performTextInput("User 12 3") // Leerzeichen werden entfernt
        compose.onNodeWithText("Client-Secret").performTextInput("geheim123")
        compose.onNodeWithText("User123", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Weiter").assertIsEnabled().performClick()
        compose.onNodeWithText("Zugangsnummer").performTextInput("12 ab")
        compose.onNodeWithText("Weiter").assertIsNotEnabled() // nur Ziffern übrig, zu kurz
        compose.onNodeWithText("Zugangsnummer").performTextInput("34 5678") // wie aus der Zwischenablage
        compose.onNodeWithText("12345678", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("PIN").performTextInput("5555")
        compose.onNodeWithText("Weiter").assertIsEnabled()
    }

    @Test
    fun loginWithPushLoadsDataAndUnlockShowsCache() {
        setUp(pin = "5555")
        waitFor("Mit comdirect verbunden", 30_000)
        compose.onNodeWithText("Girokonto").assertExists()

        tab("Mehr")
        compose.onNodeWithText("App sperren").performScrollTo().performClick()
        // Der Sperrbildschirm fragt von selbst nach dem Entsperren
        enterDevicePin("Kontolupe entsperren")
        waitFor("Nicht verbunden")
        compose.onNodeWithText("28.500,50", substring = true).assertExists()
    }

    @Test
    fun wrongPinTwiceBlocksFurtherAttempts() {
        setUp(pin = "0000")
        waitFor("Zugangsnummer oder PIN stimmen nicht", substring = true)
        compose.onNodeWithText("OK").performClick()
        compose.onNode(hasText("Verbinden und aktualisieren") and hasClickAction()).performClick()
        waitFor("Zugangsnummer oder PIN stimmen nicht", substring = true)
        compose.onNodeWithText("OK").performClick()
        waitFor("versucht die App keine weitere Anmeldung", substring = true)
        compose.onNode(hasText("Verbinden und aktualisieren") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun photoTanFallbackAcceptsCorrectTan() {
        setUp(pin = "2222")
        waitFor("TAN eingeben", 15_000)
        compose.onNodeWithContentDescription("photoTAN-Grafik").assertExists()
        compose.onNodeWithText("Noch 2 Versuche", substring = true).assertExists()
        compose.onNodeWithText("TAN").performTextInput("123456")
        compose.onNodeWithText("TAN senden").performClick()
        waitFor("Mit comdirect verbunden", 30_000)
    }

    // ------------------------------------------------------------------ Hilfen

    private fun tab(label: String) {
        // Der Reiter ist der letzte Treffer (die Übersicht enthält dieselben Wörter)
        val nodes = compose.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes()
        compose.onAllNodes(hasText(label) and hasClickAction())[nodes.size - 1].performClick()
    }

    private fun setUp(pin: String) {
        compose.onNodeWithText("Einrichten").performClick()
        compose.onNodeWithText("Ja, ist eingerichtet").performClick()
        compose.onNodeWithText("Weiter").performClick()
        compose.onNodeWithText("Client-ID").performTextInput("User_mock123")
        compose.onNodeWithText("Client-Secret").performTextInput("geheim123")
        compose.onNodeWithText("Weiter").performClick()
        compose.onNodeWithText("Zugangsnummer").performTextInput("12345678")
        compose.onNodeWithText("PIN").performTextInput(pin)
        compose.onNodeWithText("Weiter").performClick()
        compose.onNode(hasText("Sichern und verbinden") and hasClickAction()).performClick()
        enterDevicePin("Zugangsdaten sichern")
    }

    /** Bedient die System-Abfrage (Geräte-PIN), die außerhalb der App-Oberfläche liegt. */
    private fun enterDevicePin(title: String) {
        // Über die Compose-Regel warten, damit Effekte der App (z. B. die automatische Abfrage) weiterlaufen
        compose.waitUntil(15_000) { device.hasObject(By.text(title)) }
        Thread.sleep(500)
        device.executeShellCommand("input text $DEVICE_PIN")
        device.executeShellCommand("input keyevent 66")
    }

    private fun waitFor(text: String, timeout: Long = 10_000, substring: Boolean = false) {
        compose.waitUntil(timeout) {
            compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    companion object {
        const val DEVICE_PIN = "1234"

        @JvmStatic
        @BeforeClass
        fun deviceLock() {
            // Ohne Displaysperre gibt es keinen geschützten Schlüssel. Ist die PIN schon gesetzt, schlägt das harmlos fehl.
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .executeShellCommand("locksettings set-pin $DEVICE_PIN").close()
        }
    }
}
