package io.github.t0m5d1n3r.kontolupe.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.t0m5d1n3r.kontolupe.R
import io.github.t0m5d1n3r.kontolupe.core.model.Snapshot
import io.github.t0m5d1n3r.kontolupe.ui.screens.OverviewScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.PlaceholderScreen
import io.github.t0m5d1n3r.kontolupe.ui.screens.TransactionsScreen
import kotlinx.datetime.LocalDate

enum class Tab(val label: String, @DrawableRes val icon: Int) {
    OVERVIEW("Übersicht", R.drawable.ic_nav_overview),
    TRANSACTIONS("Umsätze", R.drawable.ic_nav_transactions),
    PLANNING("Planung", R.drawable.ic_nav_planning),
    DEPOT("Depot", R.drawable.ic_nav_depot),
    MORE("Mehr", R.drawable.ic_nav_more),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KontolupeApp(snapshot: Snapshot, today: LocalDate, demo: Boolean) {
    var tab by rememberSaveable { mutableStateOf(Tab.OVERVIEW) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (tab == Tab.OVERVIEW) "Kontolupe" else tab.label) },
                actions = {
                    if (demo) AssistChip(onClick = {}, label = { Text("Demo") }, modifier = Modifier.padding(end = 12.dp))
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
            Tab.OVERVIEW -> OverviewScreen(snapshot, today, onShowAllTransactions = { tab = Tab.TRANSACTIONS }, modifier = modifier)
            Tab.TRANSACTIONS -> TransactionsScreen(snapshot.transactions, modifier)
            Tab.PLANNING -> PlaceholderScreen("Budgets, Prognose und Ziele folgen in Etappe 2.", modifier)
            Tab.DEPOT -> PlaceholderScreen("Depot-Analysen und Dividenden folgen in Etappe 3.", modifier)
            Tab.MORE -> PlaceholderScreen("Einstellungen, Hilfe und Datenschutz folgen in Etappe 1.", modifier)
        }
    }
}
