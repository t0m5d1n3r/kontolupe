package io.github.t0m5d1n3r.kontolupe.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.t0m5d1n3r.kontolupe.AppViewModel
import io.github.t0m5d1n3r.kontolupe.BuildEnvironment
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.Screen
import io.github.t0m5d1n3r.kontolupe.UiState
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.ui.screens.AboutScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.DepotScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.HelpScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.MoreScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.OverviewScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.PlanningScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.PlanningSection
import io.github.t0m5d1n3r.kontolupe.ui.screens.PostboxScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.StatusCard
import io.github.t0m5d1n3r.kontolupe.ui.screens.TaxScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.TransactionsScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.TxFilter
import io.github.t0m5d1n3r.kontolupe.ui.setup.LockedScreen
import io.github.t0m5d1n3r.kontolupe.ui.setup.SetupWizard
import io.github.t0m5d1n3r.kontolupe.ui.setup.WelcomeScreen

/** Unterseiten aus „Mehr“. */
enum class MorePage(@StringRes val label: Int) {
    TAX(R.string.more_tax),
    POSTBOX(R.string.more_postbox),
    HELP(R.string.more_help),
    ABOUT(R.string.more_about),
}

enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    OVERVIEW(R.string.tab_overview, R.drawable.ic_nav_overview),
    TRANSACTIONS(R.string.tab_transactions, R.drawable.ic_nav_transactions),
    PLANNING(R.string.tab_planning, R.drawable.ic_nav_planning),
    DEPOT(R.string.tab_depot, R.drawable.ic_nav_depot),
    MORE(R.string.tab_more, R.drawable.ic_nav_more),
}

private val EMPTY = Snapshot(emptyList(), emptyList(), emptyList())

@Composable
fun KontolupeRoot(vm: AppViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()

    when (state.screen) {
        Screen.WELCOME -> {
            val demoGoal = stringResource(R.string.demo_goal_name)
            WelcomeScreen(onSetup = vm::startSetup, onDemo = { vm.startDemo(demoGoal) })
        }
        Screen.SETUP -> SetupWizard(
            isChange = state.setupIsChange,
            deviceSecure = vm::isDeviceSecure,
            prepareSave = vm::prepareSave,
            onSave = vm::saveCredentialsAndConnect,
            onCancel = vm::leaveSetup,
            onError = vm::showError,
        )
        Screen.LOCKED -> LockedScreen(onUnlocked = vm::onUnlocked, onError = vm::showError)
        Screen.MAIN -> MainScreen(state, vm)
    }

    ConnectionDialog(state.connection, onCancel = vm::cancelConnect, onSubmitTan = vm::submitTan)

    state.error?.let { message ->
        AlertDialog(
            onDismissRequest = vm::dismissError,
            title = { Text(stringResource(R.string.dialog_notice_title)) },
            text = { Text(message.resolve()) },
            confirmButton = { TextButton(onClick = vm::dismissError) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(state: UiState, vm: AppViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.OVERVIEW) }
    // Auswahl aus der Planung (Radar, Kategorie); gilt, bis der Nutzer selbst den Reiter wechselt
    var txFilter by remember { mutableStateOf<TxFilter?>(null) }
    var page by rememberSaveable { mutableStateOf<MorePage?>(null) }
    var planningSection by rememberSaveable { mutableStateOf(PlanningSection.CATEGORIES) }
    val subPage = page.takeIf { tab == Tab.MORE }
    // Verlauf für „Zurück“ (Handy-Taste und Pfeil oben): zuletzt besuchte Reiter/Unterseiten als "TAB" bzw. "TAB:PAGE"
    val history = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) {
        mutableStateListOf<String>()
    }
    fun key(t: Tab, p: MorePage?) = if (t == Tab.MORE && p != null) "${t.name}:${p.name}" else t.name
    fun go(t: Tab, p: MorePage? = null, filter: TxFilter? = null) {
        val from = key(tab, subPage)
        if (from != key(t, p)) {
            history.add(from)
            if (history.size > 30) history.removeAt(0)
        }
        tab = t; page = p; txFilter = filter
    }
    val canGoBack = history.isNotEmpty() || tab != Tab.OVERVIEW || subPage != null
    fun back() {
        val prev = history.removeLastOrNull()
        if (prev == null) {
            tab = Tab.OVERVIEW; page = null
        } else {
            val parts = prev.split(':')
            tab = Tab.valueOf(parts[0])
            page = parts.getOrNull(1)?.let { MorePage.valueOf(it) }
        }
        txFilter = null
    }
    // Erst wenn kein Verlauf mehr da ist und die Übersicht offen ist, verlässt „Zurück“ die App
    BackHandler(enabled = canGoBack) { back() }
    val snapshot = state.snapshot ?: EMPTY
    val today = remember { vm.today() }
    val resources = LocalResources.current
    val allLabel = stringResource(R.string.period_all)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(subPage?.label ?: if (tab == Tab.OVERVIEW) R.string.app_name else tab.label)) },
                navigationIcon = {
                    if (canGoBack) {
                        IconButton(onClick = { back() }, modifier = Modifier.testTag("nav-back")) {
                            Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.action_back))
                        }
                    }
                },
                actions = {
                    if (state.demo) {
                        AssistChip(onClick = { go(Tab.MORE) }, label = { Text(stringResource(R.string.chip_demo)) }, modifier = Modifier.padding(end = 12.dp))
                    } else if (BuildEnvironment.TEST_BANK) {
                        AssistChip(onClick = {}, label = { Text(stringResource(R.string.chip_test_bank)) }, modifier = Modifier.padding(end = 12.dp))
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = t == tab,
                        onClick = { go(t) },
                        icon = { Icon(painterResource(t.icon), contentDescription = null) },
                        label = { Text(stringResource(t.label)) },
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (tab) {
            Tab.OVERVIEW -> OverviewScreen(
                snapshot, today, state.planning,
                onShowAllTransactions = { go(Tab.TRANSACTIONS) },
                onShowTransactions = { go(Tab.TRANSACTIONS, filter = it) },
                onShowRadar = { planningSection = PlanningSection.RADAR; go(Tab.PLANNING) },
                modifier = modifier,
                header = { StatusCard(state, onConnect = vm::connect, onRefresh = vm::refresh) },
            )
            Tab.TRANSACTIONS -> TransactionsScreen(
                snapshot, state.planning, today,
                onChange = vm::updatePlanning,
                onExport = { entries, format, description -> vm.transactionsFile(entries, format, description, resources) },
                modifier = modifier,
                filter = txFilter,
                onClearFilter = { txFilter = null },
            )
            Tab.PLANNING -> PlanningScreen(
                snapshot, state.planning, today,
                onChange = vm::updatePlanning,
                onShowTransactions = { go(Tab.TRANSACTIONS, filter = it) },
                section = planningSection,
                onSection = { planningSection = it },
                modifier = modifier,
            )
            Tab.DEPOT -> DepotScreen(snapshot, state.planning, today, onChange = vm::updatePlanning, modifier = modifier)
            Tab.MORE -> when (subPage) {
                MorePage.TAX -> TaxScreen(state, vm, today, modifier)
                MorePage.POSTBOX -> PostboxScreen(state, vm, modifier)
                MorePage.HELP -> HelpScreen(modifier)
                MorePage.ABOUT -> AboutScreen(modifier)
                null -> MoreScreen(
                    state,
                    onDisconnect = vm::disconnect,
                    onLock = vm::lock,
                    onResetGuard = vm::resetGuardAfterExternalLogin,
                    onChangeCredentials = vm::changeCredentials,
                    onWipe = vm::wipeAll,
                    onEndDemo = vm::endDemo,
                    onOpenTax = { go(Tab.MORE, MorePage.TAX) },
                    onOpenPostbox = { go(Tab.MORE, MorePage.POSTBOX) },
                    onExportTransactions = { format -> vm.transactionsFile(null, format, allLabel, resources) },
                    onExportPositions = vm::positionsFile,
                    onOpenHelp = { go(Tab.MORE, MorePage.HELP) },
                    onOpenAbout = { go(Tab.MORE, MorePage.ABOUT) },
                    modifier = modifier,
                )
            }
        }
    }
}
