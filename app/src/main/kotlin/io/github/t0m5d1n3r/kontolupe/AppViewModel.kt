package io.github.t0m5d1n3r.kontolupe

import android.app.Application
import android.content.res.Resources
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.viewModelScope
import io.github.t0m5d1n3r.kontolupe.core.bank.ApiCredentials
import io.github.t0m5d1n3r.kontolupe.core.bank.BankException
import io.github.t0m5d1n3r.kontolupe.core.bank.ComdirectClient
import io.github.t0m5d1n3r.kontolupe.core.bank.GuardNotice
import io.github.t0m5d1n3r.kontolupe.core.bank.GuardState
import io.github.t0m5d1n3r.kontolupe.core.bank.LoginStep
import io.github.t0m5d1n3r.kontolupe.core.bank.PostboxFetcher
import io.github.t0m5d1n3r.kontolupe.core.bank.SnapshotFetcher
import io.github.t0m5d1n3r.kontolupe.core.bank.TanGuard
import io.github.t0m5d1n3r.kontolupe.core.demo.DemoData
import io.github.t0m5d1n3r.kontolupe.core.insights.Categorizer
import io.github.t0m5d1n3r.kontolupe.core.insights.Goal
import io.github.t0m5d1n3r.kontolupe.core.insights.PlanningSettings
import io.github.t0m5d1n3r.kontolupe.core.insights.TaxReport
import io.github.t0m5d1n3r.kontolupe.core.insights.TxIndex
import io.github.t0m5d1n3r.kontolupe.core.insights.docFileName
import io.github.t0m5d1n3r.kontolupe.core.insights.positionsCsv
import io.github.t0m5d1n3r.kontolupe.core.insights.taxDocuments
import io.github.t0m5d1n3r.kontolupe.core.insights.transactionsCsv
import io.github.t0m5d1n3r.kontolupe.core.model.Money
import io.github.t0m5d1n3r.kontolupe.core.model.PostboxDocument
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.core.storage.PlanningCodec
import io.github.t0m5d1n3r.kontolupe.core.storage.SnapshotCodec
import io.github.t0m5d1n3r.kontolupe.data.DemoDocuments
import io.github.t0m5d1n3r.kontolupe.data.ExportFormat
import io.github.t0m5d1n3r.kontolupe.data.PrefsGuardStore
import io.github.t0m5d1n3r.kontolupe.data.SharedFiles
import io.github.t0m5d1n3r.kontolupe.data.TaxPack
import io.github.t0m5d1n3r.kontolupe.data.TransactionsPdf
import io.github.t0m5d1n3r.kontolupe.data.Vault
import io.github.t0m5d1n3r.kontolupe.ui.UiText
import io.github.t0m5d1n3r.kontolupe.ui.toUiText
import io.github.t0m5d1n3r.kontolupe.ui.uiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import java.io.File

enum class Screen { WELCOME, SETUP, LOCKED, MAIN }

sealed interface Connection {
    /** Nicht verbunden; angezeigt wird der Zwischenspeicher. */
    data object Offline : Connection
    data class Connecting(val step: LoginStep) : Connection
    data object Loading : Connection
    data object Online : Connection
}

data class UiState(
    val screen: Screen = Screen.WELCOME,
    val demo: Boolean = false,
    val snapshot: Snapshot? = null,
    val connection: Connection = Connection.Offline,
    /** Fehlermeldung zum Anzeigen (einmalig). */
    val error: UiText? = null,
    val guard: GuardState = GuardState(),
    val guardWarning: GuardNotice? = null,
    val guardBlocked: Boolean = false,
    /** Einrichtung über „Zugangsdaten ändern“ statt beim ersten Start. */
    val setupIsChange: Boolean = false,
    /** Budgets, Sparziele und eigene Kategorie-Regeln. */
    val planning: PlanningSettings = PlanningSettings(),
    /** Postbox-Dokumente (nur im Arbeitsspeicher; null = noch nicht geladen). */
    val documents: List<PostboxDocument>? = null,
    val documentsLoading: Boolean = false,
    /** Läuft gerade das Abrufen eines Dokuments oder das Erstellen des Steuer-Pakets? */
    val busy: Boolean = false,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val vault = Vault(app)
    private val guard = TanGuard(PrefsGuardStore(app))
    private val client = ComdirectClient(BuildEnvironment.transport(), guard, clock = System::currentTimeMillis)
    private val fetcher = SnapshotFetcher(client, System::currentTimeMillis)
    private val postbox = PostboxFetcher(client)

    private val _state = MutableStateFlow(UiState(screen = if (vault.hasCredentials()) Screen.LOCKED else Screen.WELCOME))
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** Nur im Arbeitsspeicher, solange die App entsperrt ist. */
    private var credentials: ApiCredentials? = null
    private var connectJob: Job? = null
    private var keepAliveJob: Job? = null
    private var lockJob: Job? = null
    private var pendingTan: CompletableDeferred<String>? = null
    private val settingsMutex = Mutex()

    private val processObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            lockJob?.cancel()
        }

        override fun onStop(owner: LifecycleOwner) {
            // Nach 5 Minuten im Hintergrund: abmelden und sperren (Vorgabe der comdirect-Spezifikation).
            lockJob = viewModelScope.launch {
                delay(BACKGROUND_LOCK_MS)
                lock()
            }
        }
    }

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(processObserver)
        refreshGuard()
        // Reste vom letzten Lauf (geteilte Dokumente, Pakete) entfernen
        SharedFiles.clear(app)
    }

    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(processObserver)
    }

    fun today(): LocalDate = java.time.LocalDate.now().let { LocalDate(it.year, it.monthValue, it.dayOfMonth) }

    // ------------------------------------------------------------------ Start, Demo, Einrichtung

    /** [goalName]: Name des Beispiel-Sparziels in der Sprache der Oberfläche. */
    fun startDemo(goalName: String) = _state.update {
        it.copy(
            screen = Screen.MAIN, demo = true, snapshot = DemoData.snapshot(today()), connection = Connection.Offline,
            planning = demoPlanning(goalName),
        )
    }

    fun endDemo() {
        SharedFiles.clear(getApplication())
        _state.update {
            it.copy(
                screen = if (vault.hasCredentials()) Screen.LOCKED else Screen.WELCOME, demo = false, snapshot = null, planning = PlanningSettings(),
                documents = null, busy = false,
            )
        }
    }

    /** Beispiel-Budgets und -Sparziel für den Demo-Modus; werden nicht gespeichert. */
    private fun demoPlanning(goalName: String): PlanningSettings {
        val today = today()
        return PlanningSettings(
            budgets = linkedMapOf("Lebensmittel & Drogerie" to Money.euros(300), "Abos & Medien" to Money.euros(20)),
            goals = listOf(Goal(goalName, Money.euros(10000), accountId = DemoData.TAGESGELD, deadline = LocalDate(today.year + 1, 6, 30))),
        )
    }

    // ------------------------------------------------------------------ Planung

    /** Ändert Budgets, Sparziele oder Regeln; außerhalb des Demo-Modus wird verschlüsselt gespeichert. */
    fun updatePlanning(change: (PlanningSettings) -> PlanningSettings) {
        _state.update { it.copy(planning = change(it.planning)) }
        if (_state.value.demo) return
        viewModelScope.launch {
            try {
                // nacheinander und immer den neuesten Stand schreiben; nach Sperren oder Demo-Start nichts überschreiben
                settingsMutex.withLock {
                    val latest = _state.value.takeIf { !it.demo && it.screen == Screen.MAIN }?.planning ?: return@withLock
                    withContext(Dispatchers.IO) { vault.saveSettings(PlanningCodec.encode(latest)) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(friendly(e))
            }
        }
    }

    private fun loadPlanning(): PlanningSettings = vault.loadSettings()?.let(PlanningCodec::decode) ?: PlanningSettings()

    fun startSetup() = _state.update { it.copy(screen = Screen.SETUP, setupIsChange = false, demo = false, snapshot = null) }

    fun changeCredentials() = _state.update { it.copy(screen = Screen.SETUP, setupIsChange = true) }

    fun leaveSetup() = _state.update {
        when {
            it.setupIsChange && credentials != null -> it.copy(screen = Screen.MAIN)
            vault.hasCredentials() -> it.copy(screen = Screen.LOCKED)
            else -> it.copy(screen = Screen.WELCOME)
        }
    }

    fun isDeviceSecure() = vault.isDeviceSecure()

    /** Vor der Entsperr-Abfrage beim Speichern aufrufen. */
    fun prepareSave(): Boolean = try {
        vault.prepareCredentialsKey()
        true
    } catch (e: Exception) {
        // Technische Einzelheiten nur ins Log; die Meldung erklärt, was zu tun ist
        Log.w("Kontolupe", "Schlüsselspeicher nicht verfügbar", e)
        showError(uiText(R.string.error_keystore))
        false
    }

    /** Nach erfolgreicher Entsperr-Abfrage: speichern und gleich verbinden. */
    fun saveCredentialsAndConnect(c: ApiCredentials) {
        try {
            vault.saveCredentials(c)
        } catch (e: Exception) {
            showError(friendly(e))
            return
        }
        credentials = c
        guard.resetLoginFailures()
        refreshGuard()
        val cached = if (_state.value.snapshot == null) loadCache() else _state.value.snapshot
        _state.update { it.copy(screen = Screen.MAIN, demo = false, snapshot = cached, setupIsChange = false, planning = loadPlanning()) }
        connect()
    }

    // ------------------------------------------------------------------ Sperren und Entsperren

    /** Nach erfolgreicher Entsperr-Abfrage. Zeigt sofort den Zwischenspeicher, ohne Push. */
    fun onUnlocked() {
        try {
            credentials = vault.loadCredentials()
        } catch (e: Vault.CredentialsLost) {
            _state.update { it.copy(screen = Screen.WELCOME, error = e.toUiText()) }
            return
        } catch (e: Exception) {
            showError(friendly(e))
            return
        }
        _state.update { it.copy(screen = Screen.MAIN, demo = false, snapshot = loadCache(), connection = Connection.Offline, planning = loadPlanning()) }
    }

    fun lock() {
        connectJob?.cancel()
        viewModelScope.launch { withContext(NonCancellable) { client.logout() } }
        keepAliveJob?.cancel()
        credentials = null
        if (_state.value.demo) return
        documentJob?.cancel()
        SharedFiles.clear(getApplication())
        _state.update {
            it.copy(
                screen = if (vault.hasCredentials()) Screen.LOCKED else Screen.WELCOME,
                snapshot = null,
                connection = Connection.Offline,
                planning = PlanningSettings(),
                documents = null,
                documentsLoading = false,
                busy = false,
            )
        }
    }

    // ------------------------------------------------------------------ Verbinden und Laden

    /** Startet genau eine Anmeldung mit Push-Freigabe. Nur auf Fingertipp des Nutzers aufrufen. */
    fun connect() {
        val c = credentials ?: return showError(uiText(R.string.error_unlock_first))
        if (connectJob?.isActive == true) return
        connectJob = viewModelScope.launch {
            try {
                client.login(
                    c,
                    onStep = { step -> _state.update { it.copy(connection = Connection.Connecting(step)) }; refreshGuard() },
                    tanInput = { _, _ ->
                        val d = CompletableDeferred<String>()
                        pendingTan = d
                        try { d.await() } finally { pendingTan = null }
                    },
                )
                refreshGuard()
                startKeepAlive()
                load()
            } catch (e: CancellationException) {
                _state.update { it.copy(connection = Connection.Offline) }
                refreshGuard()
                throw e
            } catch (e: Exception) {
                fail(e)
            }
        }
    }

    fun submitTan(tan: String) {
        pendingTan?.complete(tan)
    }

    /** Bricht die Anmeldung ab. Eine bereits angeforderte TAN zählt trotzdem für den Sperrschutz. */
    fun cancelConnect() {
        connectJob?.cancel()
    }

    /** Neu laden ohne neue Freigabe, solange die Verbindung besteht; sonst neu verbinden. */
    fun refresh() {
        if (!client.isLoggedIn) return connect()
        if (connectJob?.isActive == true) return
        connectJob = viewModelScope.launch {
            try {
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e)
            }
        }
    }

    private suspend fun load() {
        _state.update { it.copy(connection = Connection.Loading) }
        val snapshot = fetcher.fetch(today())
        withContext(Dispatchers.IO) { vault.saveCache(SnapshotCodec.encode(snapshot)) }
        _state.update { it.copy(snapshot = snapshot, connection = Connection.Online) }
    }

    private fun startKeepAlive() {
        keepAliveJob?.cancel()
        keepAliveJob = viewModelScope.launch {
            while (isActive && client.isLoggedIn) {
                delay(60_000)
                try {
                    client.keepAlive()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    _state.update { it.copy(connection = Connection.Offline) }
                    return@launch
                }
            }
            _state.update { if (it.connection == Connection.Online) it.copy(connection = Connection.Offline) else it }
        }
    }

    fun disconnect() {
        keepAliveJob?.cancel()
        connectJob?.cancel()
        viewModelScope.launch { client.logout() }
        _state.update { it.copy(connection = Connection.Offline) }
    }

    // ------------------------------------------------------------------ Postbox und Steuer-Paket

    /** Postbox ist nur mit bestehender Sitzung (bzw. im Demo-Modus) abrufbar; es wird nie eine TAN angefordert. */
    val postboxAvailable: Boolean get() = _state.value.demo || client.isLoggedIn

    private var documentJob: Job? = null

    /** Lädt die Dokumentliste über die bestehende Sitzung. Ohne Verbindung passiert nichts. */
    fun loadDocuments() {
        val s = _state.value
        if (s.documentsLoading) return
        if (s.demo) {
            _state.update { it.copy(documents = DemoData.documents(today())) }
            return
        }
        if (!client.isLoggedIn) return
        _state.update { it.copy(documentsLoading = true) }
        documentJob = viewModelScope.launch {
            try {
                val docs = postbox.list()
                _state.update { it.copy(documents = docs) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e)
            } finally {
                _state.update { it.copy(documentsLoading = false) }
            }
        }
    }

    private suspend fun documentBytes(doc: PostboxDocument): ByteArray =
        if (_state.value.demo) withContext(Dispatchers.Default) { DemoDocuments.content(doc) } else postbox.content(doc)

    /** Ruft ein Dokument ab und legt es zum Anzeigen/Teilen in den Cache. null bei Fehlern (Meldung wird angezeigt). */
    suspend fun documentFile(doc: PostboxDocument): File? = busy {
        val bytes = documentBytes(doc)
        withContext(Dispatchers.IO) { SharedFiles.write(getApplication(), docFileName(doc), bytes) }
    }

    /** Zahlungen des Steuerjahres als CSV (wie in der Finance Console). */
    suspend fun taxCsvFile(year: Int, res: Resources): File? = busy {
        val snapshot = _state.value.snapshot ?: return@busy null
        val settings = _state.value.planning
        val csv = withContext(Dispatchers.Default) { TaxReport(snapshot, settings, year).csv() }
        withContext(Dispatchers.IO) { SharedFiles.write(getApplication(), TaxPack(res).csvName(year), csv.encodeToByteArray()) }
    }

    /**
     * Umsätze als CSV (Excel) oder PDF zum Teilen. [entries]: die angezeigte Auswahl, null = alle geladenen Umsätze.
     * [description] beschreibt die Auswahl im PDF.
     */
    suspend fun transactionsFile(entries: List<TxIndex.Entry>?, format: ExportFormat, description: String, res: Resources): File? = busy {
        val snapshot = _state.value.snapshot ?: return@busy null
        val settings = _state.value.planning
        val today = today()
        val bytes = withContext(Dispatchers.Default) {
            val list = entries ?: TxIndex(snapshot.transactions, Categorizer(settings.effectiveRules, snapshot.accounts.map { it.iban })).entries
            when (format) {
                ExportFormat.CSV -> {
                    val cats = list.associate { it.tx to it.category }
                    transactionsCsv(list.map { it.tx }, snapshot.accounts) { cats[it].orEmpty() }.encodeToByteArray()
                }
                ExportFormat.PDF -> TransactionsPdf(res).build(list, snapshot.accounts, description, today)
            }
        }
        withContext(Dispatchers.IO) { SharedFiles.write(getApplication(), TransactionsPdf(res).fileName(today, format), bytes) }
    }

    /** Depotbestand als CSV (Excel). */
    suspend fun positionsFile(): File? = busy {
        val snapshot = _state.value.snapshot ?: return@busy null
        val csv = withContext(Dispatchers.Default) { positionsCsv(snapshot.positions) }
        withContext(Dispatchers.IO) { SharedFiles.write(getApplication(), "Depotbestand_${today()}.csv", csv.encodeToByteArray()) }
    }

    /**
     * Steuer-Paket als ZIP. Postbox-Dokumente nur, wenn gewünscht und eine Sitzung besteht; ein Dokument,
     * das eine TAN verlangen würde, wird übersprungen (zählt als „nicht abrufbar“) – es wird keine TAN angefordert.
     * [onProgress] meldet (erledigt, gesamt) beim Abrufen der Dokumente.
     */
    suspend fun taxPackFile(year: Int, withDocs: Boolean, res: Resources, onProgress: (Int, Int) -> Unit): Pair<File, Int>? = busy {
        val snapshot = _state.value.snapshot ?: return@busy null
        val settings = _state.value.planning
        val today = today()
        val report = withContext(Dispatchers.Default) { TaxReport(snapshot, settings, year) }
        val docs = mutableListOf<Pair<PostboxDocument, ByteArray>>()
        var failed = 0
        if (withDocs && postboxAvailable) {
            val all = _state.value.documents ?: if (_state.value.demo) DemoData.documents(today) else postbox.list().also { d -> _state.update { it.copy(documents = d) } }
            val wanted = taxDocuments(all, year).take(MAX_PACK_DOCS)
            wanted.forEachIndexed { i, doc ->
                onProgress(i, wanted.size)
                try {
                    docs += doc to documentBytes(doc)
                } catch (e: BankException.Server) {
                    failed++
                } catch (e: BankException.Network) {
                    failed++
                }
            }
            onProgress(wanted.size, wanted.size)
        }
        val zip = withContext(Dispatchers.Default) { TaxPack(res).zip(report, today, docs, failed) }
        val file = withContext(Dispatchers.IO) { SharedFiles.write(getApplication(), TaxPack(res).zipName(year), zip) }
        file to docs.size
    }

    /** Führt [block] mit Hinweis „beschäftigt“ aus; Fehler werden angezeigt und ergeben null. */
    private suspend fun <T> busy(block: suspend () -> T?): T? {
        _state.update { it.copy(busy = true) }
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(e)
            null
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    // ------------------------------------------------------------------ Sperrschutz, Löschen

    fun resetGuardAfterExternalLogin() {
        guard.resetAfterExternalLogin()
        refreshGuard()
    }

    fun wipeAll() {
        disconnect()
        credentials = null
        vault.wipe()
        SharedFiles.clear(getApplication())
        refreshGuard()
        _state.update { UiState(screen = Screen.WELCOME, guard = it.guard) }
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    fun showError(message: UiText) = _state.update { it.copy(error = message) }

    // ------------------------------------------------------------------ intern

    private fun fail(e: Exception) {
        if (e is BankException.SessionExpired || e is BankException.NotLoggedIn) keepAliveJob?.cancel()
        refreshGuard()
        _state.update { it.copy(connection = if (client.isLoggedIn) Connection.Online else Connection.Offline, error = friendly(e)) }
    }

    private fun friendly(e: Exception): UiText = when (e) {
        is BankException -> e.toUiText()
        is Vault.NeedsUnlock -> uiText(R.string.error_needs_unlock)
        is Vault.CredentialsLost -> e.toUiText()
        else -> uiText(R.string.error_unexpected, e::class.simpleName.orEmpty())
    }

    private fun refreshGuard() = _state.update {
        it.copy(guard = guard.state, guardWarning = guard.warning, guardBlocked = guard.blockReason != null)
    }

    private fun loadCache(): Snapshot? = vault.loadCache()?.let(SnapshotCodec::decode)

    companion object {
        private const val BACKGROUND_LOCK_MS = 5 * 60_000L

        /** Höchstens so viele Postbox-Dokumente kommen ins Steuer-Paket (wie die Obergrenze der Web-App). */
        private const val MAX_PACK_DOCS = 100
    }
}
