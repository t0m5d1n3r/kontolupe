package io.github.t0m5d1n3r.kontolupe

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.t0m5d1n3r.kontolupe.data.AppLanguage
import io.github.t0m5d1n3r.kontolupe.data.Vault
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Bildschirmfotos für F-Droid/GitHub aus dem Demo-Modus (erfundene Daten), je Sprache:
 * Übersicht, Umsätze, Planung, Depot, Steuern, Postbox.
 *
 * Läuft nur, wenn das Instrumentierungs-Argument `storeScreenshots=true` gesetzt ist
 * (CI: tools/store-screenshots.sh), damit die normalen Oberflächentests unverändert bleiben.
 * Die Bilder landen in Android/data/<Paket>/files/store-screenshots/<de-DE|en-US>/ und
 * werden von dort per `adb pull` abgeholt. Die Demo-Daten sind relativ zum heutigen Datum,
 * der Test prüft deshalb keine Datumswerte.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class StoreScreenshots {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val device get() = UiDevice.getInstance(instrumentation)
    private val context get() = instrumentation.targetContext
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun start() {
        assumeTrue(
            "nur mit -e storeScreenshots true",
            InstrumentationRegistry.getArguments().getString("storeScreenshots") == "true",
        )
        unlockDevice()
        cleanStatusBar(enter = true)
        Vault(context).wipe()
    }

    @After
    fun stop() {
        scenario?.close()
        if (InstrumentationRegistry.getArguments().getString("storeScreenshots") == "true") cleanStatusBar(enter = false)
    }

    @Test
    fun german() = capture(language = "de", folder = "de-DE")

    @Test
    fun english() = capture(language = "en", folder = "en-US")

    private fun capture(language: String, folder: String) {
        Vault(context).wipe()
        instrumentation.runOnMainSync { AppLanguage.store(context, language) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        val res = localized(language)
        val dir = File(context.getExternalFilesDir(null), "store-screenshots/$folder").apply {
            deleteRecursively()
            mkdirs()
        }

        // Willkommen → Demo
        waitForText(res.getString(R.string.welcome_demo))
        compose.onNode(hasText(res.getString(R.string.welcome_demo)) and hasClickAction())
            .performSemanticsAction(SemanticsActions.OnClick)
        // Gesamtvermögen der Beispieldaten (28.500,50 bzw. 28,500.50) – nur der sprachneutrale Teil
        waitForText("500", substring = true)
        shoot(dir, "1_overview")

        tab(res.getString(R.string.tab_transactions))
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("tx-loading").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithTag("tx-row").fetchSemanticsNodes().isNotEmpty()
        }
        shoot(dir, "2_transactions")

        tab(res.getString(R.string.tab_planning))
        waitForTag("planning-list")
        shoot(dir, "3_planning")

        tab(res.getString(R.string.tab_depot))
        waitForTag("depot-list")
        shoot(dir, "4_depot")

        tab(res.getString(R.string.tab_more))
        compose.onNodeWithTag("open-tax").performSemanticsAction(SemanticsActions.OnClick)
        waitForTag("tax-list")
        // Die Steuer-Auswertung läuft im Hintergrund: warten, bis der Ladehinweis weg ist
        val loading = hasText(res.getString(R.string.planning_loading)) and hasAnyAncestor(hasTestTag("tax-list"))
        compose.waitUntil(20_000) { compose.onAllNodes(loading).fetchSemanticsNodes().isEmpty() }
        shoot(dir, "5_tax")

        compose.onNodeWithTag("nav-back").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("open-postbox").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("open-postbox").performSemanticsAction(SemanticsActions.OnClick)
        waitForTag("postbox-list")
        // Suchfeld, Filter und Knopf sind ebenfalls anklickbar; danach kommen die Dokumente
        val clickable = hasAnyAncestor(hasTestTag("postbox-list")) and hasClickAction()
        compose.waitUntil(15_000) { compose.onAllNodes(clickable).fetchSemanticsNodes().size > 5 }
        shoot(dir, "6_postbox")
    }

    private fun shoot(dir: File, name: String) {
        compose.waitForIdle()
        // Ladeanimationen und Scroll-Effekte auslaufen lassen
        Thread.sleep(1_500)
        compose.waitForIdle()
        val bitmap: Bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot()) { "kein Bildschirmfoto: $name" }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun localized(tag: String): android.content.Context = context.createConfigurationContext(
        android.content.res.Configuration(context.resources.configuration).apply { setLocales(android.os.LocaleList.forLanguageTags(tag)) },
    )

    private fun tab(label: String) {
        // Der Reiter ist der letzte Treffer (die Übersicht enthält dieselben Wörter)
        val matcher = hasText(label) and hasClickAction()
        val nodes = compose.onAllNodes(matcher).fetchSemanticsNodes()
        compose.onAllNodes(matcher)[nodes.size - 1].performClick()
        compose.waitForIdle()
    }

    private fun waitForTag(tag: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        compose.waitUntil(15_000) { compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Statusleiste im Demo-Modus von Android: feste Uhrzeit, voller Akku, keine Benachrichtigungen. */
    private fun cleanStatusBar(enter: Boolean) {
        val demo = "am broadcast -a com.android.systemui.demo -e command"
        if (enter) {
            device.executeShellCommand("settings put global sysui_demo_allowed 1")
            device.executeShellCommand("$demo enter")
            device.executeShellCommand("$demo clock -e hhmm 0930")
            device.executeShellCommand("$demo battery -e level 100 -e plugged false")
            device.executeShellCommand("$demo network -e wifi show -e level 4 -e mobile hide")
            device.executeShellCommand("$demo notifications -e visible false")
        } else {
            device.executeShellCommand("$demo exit")
        }
    }

    /** Wie in AppFlowTest: frischer CI-Emulator steht nach dem PIN-Setzen gesperrt da. */
    private fun unlockDevice() {
        val keyguard = context.getSystemService(android.app.KeyguardManager::class.java)
        device.wakeUp()
        repeat(3) {
            if (!keyguard.isKeyguardLocked) return
            device.executeShellCommand("wm dismiss-keyguard")
            Thread.sleep(1_000)
            if (keyguard.isDeviceLocked) {
                device.executeShellCommand("input text ${AppFlowTest.DEVICE_PIN}")
                device.executeShellCommand("input keyevent 66")
            }
            Thread.sleep(1_500)
        }
        check(!keyguard.isKeyguardLocked) { "Sperrbildschirm ließ sich nicht entsperren" }
    }
}
