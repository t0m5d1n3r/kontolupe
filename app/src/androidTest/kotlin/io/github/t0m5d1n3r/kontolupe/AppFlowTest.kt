package io.github.t0m5d1n3r.kontolupe

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import io.github.t0m5d1n3r.kontolupe.data.AppLanguage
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
 * Die Tests suchen deutsche Texte; die App-Sprache wird deshalb vor jedem Test auf Deutsch gestellt.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun start() {
        unlockDevice()
        Vault(context).wipe()
        launch(language = "de")
    }

    private fun launch(language: String) {
        scenario?.close()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { AppLanguage.store(context, language) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    /** Ressourcen in einer bestimmten Sprache, um die erwarteten Texte nicht doppelt zu pflegen. */
    private fun localized(tag: String): android.content.Context = context.createConfigurationContext(
        android.content.res.Configuration(context.resources.configuration).apply { setLocales(android.os.LocaleList.forLanguageTags(tag)) },
    )

    @After
    fun stop() {
        scenario?.close()
    }

    @Test
    fun demoShowsOverviewAndAllTabs() {
        click("Erst einmal mit Beispieldaten ansehen")
        waitFor("28.500,50", substring = true)
        tab("Umsätze")
        // Die Liste baut nur Sichtbares auf: hinscrollen statt nur suchen
        scrollTransactionsTo("Hausverwaltung Schmidt")
        tab("Depot")
        compose.onNodeWithTag("depot-list").performScrollToNode(hasText("iShares Core MSCI World UCITS ETF"))
        tab("Mehr")
        click("Demo beenden")
        compose.onNodeWithText("Willkommen bei Kontolupe").assertExists()
    }

    @Test
    fun demoTransactionsSearchFilterDetailAndCategoryRule() {
        click("Erst einmal mit Beispieldaten ansehen")
        waitFor("28.500,50", substring = true)
        tab("Umsätze")
        waitFor("Umsätze · Eingänge", substring = true)
        // Zeitraum über die Auswahlliste, danach „Filter aufheben“
        compose.onNodeWithTag("tx-period").performClick()
        click("Letzte 30 Tage")
        waitFor("Filter aufheben")
        click("Filter aufheben")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Filter aufheben")).fetchSemanticsNodes().isEmpty() }
        // Suche: nur noch Netflix
        compose.onNodeWithTag("tx-search").performTextInput("netflix")
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Hausverwaltung Schmidt", substring = true)).fetchSemanticsNodes().isEmpty() }
        val netflix = hasText("Netflix International", substring = true) and hasClickAction()
        compose.waitUntil(10_000) { compose.onAllNodes(netflix).fetchSemanticsNodes().isNotEmpty() }
        // Details und „Kategorie ändern“ (legt eine eigene Regel an)
        compose.onAllNodes(netflix)[0].performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("tx-detail").assertExists()
        compose.onNodeWithText("Mandatsreferenz").assertExists()
        compose.onNodeWithTag("tx-change-category").performClick()
        waitFor("Der Suchbegriff passt auf", substring = true)
        compose.onNodeWithTag("tx-assign-category").performTextReplacement("Testkategorie")
        compose.onNodeWithTag("tx-assign-save").performSemanticsAction(SemanticsActions.OnClick)
        // Die Liste zeigt die neue Kategorie; die Export-Auswahl lässt sich öffnen und abbrechen
        waitFor("Testkategorie", substring = true)
        compose.onNodeWithTag("tx-export").performClick()
        waitFor("Umsätze exportieren")
        click("Abbrechen")
        compose.onNodeWithTag("tx-search").performTextReplacement("")
        scrollTransactionsTo("Hausverwaltung Schmidt")
    }

    @Test
    fun backKeyWalksHistoryBeforeLeavingApp() {
        click("Erst einmal mit Beispieldaten ansehen")
        waitFor("28.500,50", substring = true)
        // Übersicht ist der Start: kein Pfeil
        check(compose.onAllNodesWithTag("nav-back").fetchSemanticsNodes().isEmpty())
        tab("Umsätze")
        tab("Depot")
        compose.onNodeWithTag("depot-list").assertExists()
        // Handy-Taste: zurück zu den Umsätzen statt raus aus der App
        device.pressBack()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("depot-list").fetchSemanticsNodes().isEmpty() }
        scrollTransactionsTo("Hausverwaltung Schmidt")
        // Pfeil oben: zurück zur Übersicht, danach kein Pfeil mehr
        compose.onNodeWithTag("nav-back").performClick()
        waitFor("28.500,50", substring = true)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("nav-back").fetchSemanticsNodes().isEmpty() }
        // Erst jetzt verlässt „Zurück“ die App
        device.pressBack()
        val left = (1..20).any {
            Thread.sleep(250)
            scenario?.state?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) == false
        }
        check(left) { "App hätte nach Zurück auf der Übersicht verlassen werden sollen" }
    }

    @Test
    fun demoPlanningShowsBudgetsRadarAndJumpsToTransactions() {
        click("Erst einmal mit Beispieldaten ansehen")
        waitFor("28.500,50", substring = true)
        tab("Planung")
        waitFor("Ausgaben nach Kategorie")
        tab("Budgets")
        waitFor("Lebensmittel & Drogerie")
        compose.onNodeWithText("Budget hinzufügen").assertExists()
        tab("Radar")
        waitFor("Preiserhöhung", substring = true)
        // Sprung zu den Buchungen des ersten Hinweises, mit Filter-Chip zum Zurücksetzen
        val show = compose.onAllNodes(hasText("Buchungen anzeigen") and hasClickAction())
        scrollIfPossible(show[0])
        show[0].performSemanticsAction(SemanticsActions.OnClick)
        val chip = hasContentDescription("Alle Umsätze anzeigen", substring = true)
        compose.waitUntil(10_000) { compose.onAllNodes(chip).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(chip).performClick()
        scrollTransactionsTo("Hausverwaltung Schmidt")
        tab("Planung")
        tab("Ziele")
        waitFor("Urlaub")
    }

    @Test
    fun demoOverviewShowsRadarHints() {
        click("Erst einmal mit Beispieldaten ansehen")
        waitFor("28.500,50", substring = true)
        // Die Beispieldaten enthalten eine Preiserhöhung; der Hinweis steht schon auf der Übersicht
        waitFor("Preiserhöhung", substring = true)
        val show = compose.onAllNodes(hasText("Buchungen anzeigen") and hasClickAction())
        scrollIfPossible(show[0])
        show[0].performSemanticsAction(SemanticsActions.OnClick)
        val chip = hasContentDescription("Alle Umsätze anzeigen", substring = true)
        compose.waitUntil(10_000) { compose.onAllNodes(chip).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun moreShowsHelpAboutAndAppearance() {
        click("Erst einmal mit Beispieldaten ansehen")
        waitFor("28.500,50", substring = true)
        tab("Mehr")
        compose.onNodeWithTag("open-help").performScrollTo().performClick()
        // Die erste Antwort ist aufgeklappt, die übrigen klappen beim Antippen auf
        waitFor("Die App liest nur", substring = true)
        click("Was ist der TAN-Sperrschutz?")
        waitFor("Kontolupe zählt mit", substring = true)
        compose.onNodeWithTag("nav-back").performClick()
        compose.onNodeWithTag("open-about").performScrollTo().performClick()
        waitFor("Haftungsausschluss")
        compose.onNodeWithText("keiner Verbindung zur comdirect bank AG", substring = true).assertExists()
        click("Apache License 2.0")
        waitFor("TERMS AND CONDITIONS", substring = true)
        click("Schließen")
        compose.onNodeWithTag("nav-back").performClick()
        // Dunkles Design wählen (baut die Activity neu auf), danach zurück auf „Wie das System“
        try {
            compose.onNodeWithTag("theme-dark").performScrollTo().performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithTag("theme-dark").fetchSemanticsNodes().any { it.config.getOrNull(SemanticsProperties.Selected) == true }
            }
        } finally {
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("theme-system").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("theme-system").performScrollTo().performClick()
        }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("theme-system").fetchSemanticsNodes().any { it.config.getOrNull(SemanticsProperties.Selected) == true }
        }
    }

    @Test
    fun largeFontKeepsAmountsReadable() {
        // Größte Schrift der Android-Einstellungen (200 %); danach wieder normal
        device.executeShellCommand("settings put system font_scale 2.0")
        try {
            launch(language = "de")
            click("Erst einmal mit Beispieldaten ansehen")
            waitFor("28.500,50", substring = true)
            assertAmountsFit()
            tab("Umsätze")
            waitFor("Umsätze · Eingänge", substring = true)
            assertAmountsFit()
            tab("Planung")
            waitFor("Ausgaben nach Kategorie")
            assertAmountsFit()
            tab("Depot")
            waitFor("iShares", substring = true)
            assertAmountsFit()
        } finally {
            device.executeShellCommand("settings put system font_scale 1.0")
        }
    }

    /** Alle sichtbaren Beträge stehen vollständig in einer Zeile und innerhalb des Bildschirms. */
    private fun assertAmountsFit() {
        compose.waitForIdle()
        val width = context.resources.displayMetrics.widthPixels
        val amount = Regex("""^[+\-−]?[\s\u00A0\u202F]?[\d.]+,\d{2}[\s\u00A0\u202F]€$""")
        val nodes = compose.onAllNodes(hasText("€", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
            .filter { n -> n.config.getOrNull(SemanticsProperties.Text)?.joinToString("")?.trim()?.let(amount::matches) == true }
        check(nodes.isNotEmpty()) { "keine Beträge gefunden" }
        nodes.forEach { n ->
            val text = n.config[SemanticsProperties.Text].joinToString("")
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            check(n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts) != false)
            layouts.firstOrNull()?.let { l ->
                check(!l.hasVisualOverflow && l.lineCount == 1) { "Betrag abgeschnitten oder umbrochen: $text" }
            }
            check(n.boundsInRoot.right <= width + 1) { "Betrag ragt über den Bildschirmrand: $text" }
        }
    }

    @Test
    fun demoDepotShowsIncomeCostsAndAllocation() {
        click("Erst einmal mit Beispieldaten ansehen")
        waitFor("28.500,50", substring = true)
        tab("Depot")
        waitFor("Gewinn/Verlust gesamt")
        tab("Erträge")
        waitFor("Dividenden- und Zinskalender")
        // nur die Liste, nicht die waagerecht scrollbare Reiterleiste
        compose.onNodeWithTag("depot-list").performScrollToNode(hasText("Vorabpauschale", substring = true))
        tab("Kosten")
        waitFor("Bank- und Depotkosten", substring = true)
        tab("Aufteilung")
        waitFor("Nach Region")
        compose.onNodeWithTag("depot-list").performScrollToNode(hasText("Welt (gemischt)"))
    }

    @Test
    fun demoTaxOverviewAndPostbox() {
        click("Erst einmal mit Beispieldaten ansehen")
        waitFor("28.500,50", substring = true)
        tab("Mehr")
        compose.onNodeWithTag("open-tax").performSemanticsAction(SemanticsActions.OnClick)
        waitFor("Steuer-Übersicht", substring = true)
        val list = compose.onNodeWithTag("tax-list")
        list.performScrollToNode(hasText("Beleg-Checkliste", substring = true))
        waitFor("erledigt", substring = true)
        // Steuerbereich (nicht Kategorie): Kita-Beiträge kommen in den Beispieldaten jeden Monat der letzten 14 Monate,
        // also in jedem vorausgewählten Steuerjahr
        list.performScrollToNode(hasText("Kinderbetreuung"))
        list.performScrollToNode(hasText("Steuer-Paket erstellen (ZIP)"))
        compose.onNodeWithText("CSV (Excel)").assertExists()
        // zurück zu „Mehr“, dann Postbox
        compose.onNodeWithContentDescription("Zurück").performClick()
        compose.onNodeWithTag("open-postbox").performSemanticsAction(SemanticsActions.OnClick)
        // Die Beispiel-Postbox hat immer die Dividendengutschrift vom Dezember des Vorjahres
        waitFor("Dividendengutschrift", substring = true)
        // Werbung ist standardmäßig ausgeblendet
        compose.onNodeWithText("Werbung ausblenden").assertExists()
        check(compose.onAllNodes(hasText("Werbung: Neue Konditionen")).fetchSemanticsNodes().isEmpty())
        val doc = compose.onAllNodes(hasText("Dividendengutschrift", substring = true) and hasClickAction())[0]
        doc.performSemanticsAction(SemanticsActions.OnClick)
        waitFor("Teilen")
        compose.onNodeWithText("Öffnen").assertExists()
        click("Zurück")
        waitFor("Werbung ausblenden")
    }

    @Test
    fun wizardOnlyContinuesWithPlausibleInput() {
        click("Einrichten")
        // Jeder Schritt hat eine eigene Illustration mit Beschreibung für Bildschirmleser
        compose.onNodeWithContentDescription("Freigabe-Nachricht", substring = true).assertExists()
        click("Ja, ist eingerichtet")
        compose.onNodeWithContentDescription("Online-Banking im Browser", substring = true).assertExists()
        click("Weiter")
        compose.onNodeWithContentDescription("Client-ID und Client-Secret", substring = true).assertExists()
        compose.onNodeWithText("Weiter").assertIsNotEnabled()
        input("Client-ID", "User 12 3") // Leerzeichen werden entfernt
        input("Client-Secret", "geheim123")
        compose.onNodeWithText("User123", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Weiter").assertIsEnabled()
        click("Weiter")
        input("Zugangsnummer", "12 ab")
        compose.onNodeWithText("Weiter").assertIsNotEnabled() // nur Ziffern übrig, zu kurz
        input("Zugangsnummer", "34 5678") // wie aus der Zwischenablage
        compose.onNodeWithText("12345678", useUnmergedTree = true).assertExists()
        input("PIN", "5555")
        compose.onNodeWithText("Weiter").assertIsEnabled()
    }

    @Test
    fun loginWithPushLoadsDataAndUnlockShowsCache() {
        setUp(pin = "5555")
        waitFor("Mit comdirect verbunden", 30_000)
        compose.onNodeWithText("Girokonto").assertExists()

        tab("Mehr")
        click("App sperren")
        // Der Sperrbildschirm fragt von selbst nach dem Entsperren
        enterDevicePin("Kontolupe entsperren")
        waitFor("Nicht verbunden")
        compose.onNodeWithText("28.500,50", substring = true).assertExists()
    }

    @Test
    fun wrongPinTwiceBlocksFurtherAttempts() {
        setUp(pin = "0000")
        waitFor("Zugangsnummer oder PIN stimmen nicht", substring = true)
        click("OK")
        click("Verbinden und aktualisieren", button = true)
        waitFor("Zugangsnummer oder PIN stimmen nicht", substring = true)
        click("OK")
        waitFor("versucht die App keine weitere Anmeldung", substring = true)
        compose.onNode(hasText("Verbinden und aktualisieren") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun photoTanFallbackAcceptsCorrectTan() {
        setUp(pin = "2222")
        waitFor("TAN eingeben", 15_000)
        compose.onNodeWithContentDescription("photoTAN-Grafik").assertExists()
        compose.onNodeWithText("Noch 2 Versuche", substring = true).assertExists()
        input("TAN", "123456")
        click("TAN senden")
        waitFor("Mit comdirect verbunden", 30_000)
    }

    @Test
    fun languagePickerSwitchesWizardToEnglish() {
        val en = localized("en")
        click("Sprache: Deutsch")
        click("English")
        waitFor(en.getString(R.string.welcome_title))
        click(en.getString(R.string.welcome_setup))
        waitFor(en.getString(R.string.wizard_phototan_title))
        compose.onNodeWithText(en.getString(R.string.wizard_phototan_yes)).assertExists()
    }

    @Test
    fun unsupportedLanguageFallsBackToEnglish() {
        launch(language = "ja")
        val en = localized("en")
        waitFor(en.getString(R.string.welcome_title))
        compose.onNodeWithText(en.getString(R.string.welcome_setup)).assertExists()
    }

    @Test
    fun startsInSimplifiedChinese() {
        launch(language = "zh-Hans")
        val zh = localized("zh-Hans")
        waitFor(zh.getString(R.string.welcome_title))
        click(zh.getString(R.string.welcome_setup))
        waitFor(zh.getString(R.string.wizard_phototan_title))
        click(zh.getString(R.string.wizard_phototan_yes))
        waitFor(zh.getString(R.string.wizard_access_title))
    }

    // ------------------------------------------------------------------ Hilfen

    /** Klickt erst nach dem Hinscrollen – auf kleinen Bildschirmen liegt vieles außerhalb des Sichtbaren. */
    private fun click(text: String, button: Boolean = false) {
        val node = if (button) compose.onNode(hasText(text) and hasClickAction()) else compose.onNodeWithText(text)
        scrollIfPossible(node)
        // Knöpfe werden erst nach Prüfung der Eingaben aktiv
        compose.waitUntil(5_000) {
            runCatching { node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Disabled) == null }.getOrDefault(false)
        }
        // Über die Klick-Aktion statt Fingertipp: unabhängig davon, ob die Tastatur das Layout gerade verschiebt
        node.performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    /** Scrollt hin, falls das Element in einem scrollbaren Bereich liegt. */
    /**
     * Umsatzliste bis zu einer Buchung scrollen. Kategorien und Filter rechnet die App im Hintergrund;
     * bis dahin zeigt sie einen Ladehinweis. Deshalb erst auf Buchungszeilen warten und das Scrollen
     * wiederholen, falls die Liste nach einer Filteränderung noch den vorigen Stand zeigt.
     */
    private fun scrollTransactionsTo(text: String) {
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("tx-loading").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithTag("tx-row").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitUntil(15_000) {
            try {
                compose.onNodeWithTag("tx-list").performScrollToNode(hasText(text, substring = true))
                true
            } catch (_: AssertionError) {
                false
            }
        }
    }

    private fun scrollIfPossible(node: androidx.compose.ui.test.SemanticsNodeInteraction) {
        try {
            node.performScrollTo()
        } catch (_: AssertionError) {
            // kein scrollbarer Vorfahr: Element ist ohnehin sichtbar
        }
    }

    private fun input(label: String, value: String) {
        val node = compose.onNodeWithText(label)
        scrollIfPossible(node)
        node.performTextInput(value)
    }

    private fun tab(label: String) {
        // Der Reiter ist der letzte Treffer (die Übersicht enthält dieselben Wörter)
        val nodes = compose.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes()
        compose.onAllNodes(hasText(label) and hasClickAction())[nodes.size - 1].performClick()
    }

    private fun setUp(pin: String) {
        click("Einrichten")
        click("Ja, ist eingerichtet")
        click("Weiter")
        input("Client-ID", "User_mock123")
        input("Client-Secret", "geheim123")
        click("Weiter")
        input("Zugangsnummer", "12345678")
        input("PIN", pin)
        click("Weiter")
        click("Sichern und verbinden", button = true)
        enterDevicePin("Zugangsdaten sichern")
    }

    /** Weckt das Gerät und entsperrt den Sperrbildschirm (frischer CI-Emulator steht nach dem PIN-Setzen gesperrt da). */
    private fun unlockDevice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val keyguard = context.getSystemService(android.app.KeyguardManager::class.java)
        device.wakeUp()
        // Systemhinweise des Emulators (z. B. „System UI reagiert nicht“) würden Zurück-Taste und PIN-Abfrage verdecken
        device.executeShellCommand("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")
        repeat(3) {
            if (!keyguard.isKeyguardLocked) return
            device.executeShellCommand("wm dismiss-keyguard")
            Thread.sleep(1_000)
            if (keyguard.isDeviceLocked) {
                device.executeShellCommand("input text $DEVICE_PIN")
                device.executeShellCommand("input keyevent 66")
            }
            Thread.sleep(1_500)
        }
        check(!keyguard.isKeyguardLocked) { "Sperrbildschirm ließ sich nicht entsperren" }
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
            // UiDevice wartet, bis der Befehl fertig ist (sofortiges close() kann ihn abbrechen)
            UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                .executeShellCommand("locksettings set-pin $DEVICE_PIN")
        }
    }
}
