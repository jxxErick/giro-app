package br.dev.erick.giro.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import br.dev.erick.giro.ui.component.BackupSection
import br.dev.erick.giro.ui.screen.BikeDetailScreen
import br.dev.erick.giro.ui.screen.BikeEditScreen
import br.dev.erick.giro.ui.screen.DragMetricsScreen
import br.dev.erick.giro.ui.screen.DragRunScreen
import br.dev.erick.giro.ui.screen.DragScreen
import br.dev.erick.giro.ui.screen.GarageScreen
import br.dev.erick.giro.ui.screen.HomeScreen
import br.dev.erick.giro.ui.screen.LiveScreen
import br.dev.erick.giro.ui.screen.OnboardingScreen
import br.dev.erick.giro.ui.screen.RecordHistoryScreen
import br.dev.erick.giro.ui.screen.RideDetailScreen
import br.dev.erick.giro.ui.screen.RideShareScreen
import br.dev.erick.giro.ui.screen.RidesScreen
import br.dev.erick.giro.ui.screen.SettingsScreen
import br.dev.erick.giro.ui.screen.StatsScreen
import kotlinx.coroutines.flow.MutableStateFlow

private data class TopLevel(val route: String, val label: String, val icon: ImageVector)

private val topLevels = listOf(
    TopLevel(Routes.HOME, "Início", Icons.Outlined.Home),
    TopLevel(Routes.RIDES, "Rolês", Icons.Outlined.Route),
    TopLevel(Routes.GARAGE, "Garagem", Icons.Outlined.TwoWheeler),
    TopLevel(Routes.STATS, "Estatísticas", Icons.Outlined.BarChart),
)

@Composable
fun GiroNavHost(
    startDestination: String,
    pendingRoute: MutableStateFlow<String?>,
    nav: NavHostController = rememberNavController(),
) {
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination
    val showBar = topLevels.any { top -> current?.hierarchy?.any { it.route == top.route } == true }

    LaunchedEffect(nav) {
        pendingRoute.collect { route ->
            if (route != null) {
                nav.navigate(route) { launchSingleTop = true }
                pendingRoute.value = null
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    topLevels.forEach { top ->
                        NavigationBarItem(
                            selected = current?.hierarchy?.any { it.route == top.route } == true,
                            onClick = { nav.navigateTop(top.route) },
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
            startDestination = startDestination,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onFinished = { needsBike ->
                    nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    if (needsBike) nav.navigate(Routes.bikeEdit(0))
                })
            }
            composable(Routes.HOME) {
                HomeScreen(
                    onOpenLive = { nav.navigate(Routes.LIVE) { launchSingleTop = true } },
                    onOpenDrag = { nav.navigate(Routes.DRAG) { launchSingleTop = true } },
                    onOpenRide = { nav.navigate(Routes.ride(it)) },
                    onOpenRides = { nav.navigateTop(Routes.RIDES) },
                    onAddBike = { nav.navigate(Routes.bikeEdit(0)) },
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                )
            }
            composable(Routes.LIVE) {
                LiveScreen(
                    onBack = { nav.popBackStack(Routes.HOME, inclusive = false) || nav.navigateUp() },
                    onFinished = { rideId ->
                        nav.popBackStack(Routes.HOME, inclusive = false)
                        if (rideId != null) nav.navigate(Routes.ride(rideId))
                    },
                )
            }
            composable(Routes.RIDES) { RidesScreen(onOpenRide = { nav.navigate(Routes.ride(it)) }) }
            composable(Routes.RIDE) { RideDetailScreen(onBack = { nav.popBackStack() }, onShare = { nav.navigate(Routes.rideShare(it)) }) }
            composable(Routes.RIDE_SHARE) { RideShareScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.DRAG) {
                DragScreen(
                    onBack = { nav.popBackStack() },
                    onOpenAttempt = { nav.navigate(Routes.dragRun(it)) },
                    onEditMetrics = { nav.navigate(Routes.DRAG_METRICS) },
                    onOpenLive = { nav.navigate(Routes.LIVE) { popUpTo(Routes.HOME) } },
                )
            }
            composable(Routes.DRAG_RUN) { DragRunScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.STATS) { StatsScreen() }
            composable(Routes.SETTINGS) {
                SettingsScreen(onBack = { nav.popBackStack() }, onOpenDragMetrics = { nav.navigate(Routes.DRAG_METRICS) }, backup = { BackupSection() })
            }
            composable(Routes.DRAG_METRICS) { DragMetricsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.GARAGE) {
                GarageScreen(
                    onOpenBike = { nav.navigate(Routes.bike(it)) },
                    onAddBike = { nav.navigate(Routes.bikeEdit(0)) },
                )
            }
            composable(Routes.BIKE) {
                BikeDetailScreen(
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate(Routes.bikeEdit(it)) },
                    onOpenRecord = { bikeId, key -> nav.navigate(Routes.record(bikeId, key)) },
                    onOpenRide = { nav.navigate(Routes.ride(it)) },
                )
            }
            composable(Routes.RECORD) {
                RecordHistoryScreen(
                    onBack = { nav.popBackStack() },
                    onOpenRide = { nav.navigate(Routes.ride(it)) },
                    onOpenAttempt = { nav.navigate(Routes.dragRun(it)) },
                )
            }
            composable(Routes.BIKE_EDIT) { BikeEditScreen(onDone = { nav.popBackStack() }) }
        }
    }
}

private fun NavHostController.navigateTop(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
