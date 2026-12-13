package br.dev.erick.giro.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import br.dev.erick.giro.ui.screen.BikeEditScreen
import br.dev.erick.giro.ui.screen.GarageScreen

private data class TopLevel(val route: String, val label: String, val icon: ImageVector)

private val topLevels = listOf(
    TopLevel(Routes.HOME, "Início", Icons.Outlined.Home),
    TopLevel(Routes.RIDES, "Rolês", Icons.Outlined.Route),
    TopLevel(Routes.GARAGE, "Garagem", Icons.Outlined.TwoWheeler),
    TopLevel(Routes.STATS, "Estatísticas", Icons.Outlined.BarChart),
)

@Composable
fun GiroNavHost(nav: NavHostController = rememberNavController()) {
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination
    val showBar = topLevels.any { top -> current?.hierarchy?.any { it.route == top.route } == true }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    topLevels.forEach { top ->
                        NavigationBarItem(
                            selected = current?.hierarchy?.any { it.route == top.route } == true,
                            onClick = {
                                nav.navigate(top.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(top.icon, contentDescription = null) },
                            label = { Text(top.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            nav,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Routes.HOME) { Placeholder("Início") }
            composable(Routes.RIDES) { Placeholder("Rolês") }
            composable(Routes.STATS) { Placeholder("Estatísticas") }
            composable(Routes.GARAGE) {
                GarageScreen(
                    onOpenBike = { nav.navigate(Routes.bikeEdit(it)) },
                    onAddBike = { nav.navigate(Routes.bikeEdit(0)) },
                )
            }
            composable(Routes.BIKE_EDIT) { BikeEditScreen(onDone = { nav.popBackStack() }) }
        }
    }
}

@Composable
private fun Placeholder(label: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(label) }
}
