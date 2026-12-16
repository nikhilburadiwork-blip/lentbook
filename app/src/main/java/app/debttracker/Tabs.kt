package app.debttracker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight

enum class Tab(val label: String, val title: String, val icon: Int) {
    HOME("Home", "LentBook", R.drawable.ic_home),
    EXPENSES("Expenses", "Expenses", R.drawable.ic_receipt),
    INSIGHTS("Insights", "Insights", R.drawable.ic_chart),
    SETTINGS("Settings", "Settings", R.drawable.ic_settings),
}

/** The main screens, with the bar at the bottom that switches between them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabScreen(model: AppModel, homeList: LazyListState) {
    if (model.tab != Tab.HOME) BackHandler { model.tab = Tab.HOME }
    Scaffold(
        topBar = { TopAppBar(title = { Text(model.tab.title, fontWeight = FontWeight.SemiBold) }) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = model.tab == tab,
                        onClick = { model.tab = tab },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
        snackbarHost = { Messages(model) },
    ) { inner: PaddingValues ->
        when (model.tab) {
            Tab.HOME -> HomeScreen(model, homeList, inner)
            Tab.EXPENSES -> ExpensesScreen(model, inner)
            Tab.INSIGHTS -> InsightsScreen(model, inner)
            Tab.SETTINGS -> SettingsScreen(model, inner)
        }
    }
}
