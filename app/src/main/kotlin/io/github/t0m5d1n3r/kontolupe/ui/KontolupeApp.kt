package io.github.t0m5d1n3r.kontolupe.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.t0m5d1n3r.kontolupe.AppViewModel
import io.github.t0m5d1n3r.kontolupe.BuildEnvironment
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.Screen
import io.github.t0m5d1n3r.kontolupe.UiState
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.ui.screens.DepotScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.MoreScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.OverviewScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.PlaceholderScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.StatusCard
import io.github.t0m5d1n3r.kontolupe.ui.screens.TransactionsScreen
import io.github.t0m5d1n3r.kontolupe.ui.setup.LockedScreen
import io.github.t0m5d1n3r.kontolupe.ui.setup.SetupWizard
import io.github.t0m5d1n3r.kontolupe.ui.setup.WelcomeScreen

enum class Tab(val label: String, @DrawableRes val icon: Int) {
    OVERVIEW("Übersicht", R.drawable.ic_nav_overview),
    TRANSACTIONS("Umsätze", R.drawable.ic_nav_transactions),
    PLANNING("Planung", R.drawable.ic_nav_planning),
    DEPOT("Depot", R.drawable.ic_nav_depot),
    MORE("Mehr", R.drawable.ic_nav_more),
}

private val EMPTY = Snapshot(emptyList(), emptyList(), emptyList())

@Composable
fun KontolupeRoot(vm: AppViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()

    when (state.screen) {
        Screen.WELCOME -> WelcomeScreen(onSetup = vm::startSetup, onDemo = vm::startDemo)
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
            title = { Text("Hinweis") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = vm::dismissError) { Text("OK") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(state: UiState, vm: AppViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.OVERVIEW) }
    val snapshot = state.snapshot ?: EMPTY
    val today = remember { vm.today() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (tab == Tab.OVERVIEW) "Kontolupe" else tab.label) },
                actions = {
                    if (state.demo) {
                        AssistChip(onClick = { tab = Tab.MORE }, label = { Text("Demo") }, modifier = Modifier.padding(end = 12.dp))
                    } else if (BuildEnvironment.TEST_BANK) {
                        AssistChip(onClick = {}, label = { Text("Testbank") }, modifier = Modifier.padding(end = 12.dp))
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = t == tab,
                        onClick = { tab = t },
                        icon = { Icon(painterResource(t.icon), contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (tab) {
            Tab.OVERVIEW -> OverviewScreen(
                snapshot, today,
                onShowAllTransactions = { tab = Tab.TRANSACTIONS },
                modifier = modifier,
                header = { StatusCard(state, onConnect = vm::connect, onRefresh = vm::refresh) },
            )
            Tab.TRANSACTIONS -> TransactionsScreen(snapshot.transactions, modifier)
            Tab.PLANNING -> PlaceholderScreen("Budgets, Prognose und Ziele folgen in Etappe 2.", modifier)
            Tab.DEPOT -> DepotScreen(snapshot.positions, modifier)
            Tab.MORE -> MoreScreen(
                state,
                onDisconnect = vm::disconnect,
                onLock = vm::lock,
                onResetGuard = vm::resetGuardAfterExternalLogin,
                onChangeCredentials = vm::changeCredentials,
                onWipe = vm::wipeAll,
                onEndDemo = vm::endDemo,
                modifier = modifier,
            )
        }
    }
}
