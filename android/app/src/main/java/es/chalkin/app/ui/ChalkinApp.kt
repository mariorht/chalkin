package es.chalkin.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import es.chalkin.app.R
import es.chalkin.app.ui.auth.LoginScreen
import es.chalkin.app.ui.feed.FeedScreen
import es.chalkin.app.ui.gyms.GymsScreen
import es.chalkin.app.ui.home.HomeScreen
import es.chalkin.app.ui.me.MeScreen
import es.chalkin.app.ui.sense.SenseScreen
import es.chalkin.app.ui.session.SessionScreen
import es.chalkin.app.ui.stats.StatsScreen
import es.chalkin.app.ui.theme.ChalkinBackground

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val topDestinations = listOf(
    TopDestination("home", R.string.nav_home, Icons.Default.Home),
    TopDestination("me", R.string.nav_me, Icons.Default.Person),
    TopDestination("feed", R.string.nav_feed, Icons.Default.Article),
    TopDestination("stats", R.string.nav_stats, Icons.Default.BarChart),
    TopDestination("gyms", R.string.nav_gyms, Icons.Default.Place),
)

@Composable
fun ChalkinApp(viewModel: AppViewModel = hiltViewModel()) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    if (!state.loggedIn) {
        LoginScreen(onLoggedIn = viewModel::onLoggedIn)
    } else {
        MainNavigation(onLogout = viewModel::logout)
    }
}

@Composable
private fun MainNavigation(onLogout: () -> Unit) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val showBottomBar = route in topDestinations.map { it.route }

    Scaffold(
        containerColor = ChalkinBackground,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    topDestinations.forEach { destination ->
                        val selected = route == destination.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(destination.icon, contentDescription = null)
                            },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("home") {
                HomeScreen(onOpenSession = { id -> navController.navigate("session/$id") })
            }
            composable("me") {
                MeScreen(
                    onOpenSense = { navController.navigate("sense") },
                    onLogout = onLogout,
                )
            }
            composable("feed") { FeedScreen() }
            composable("stats") { StatsScreen() }
            composable("gyms") { GymsScreen() }
            composable(
                route = "session/{localId}",
                arguments = listOf(navArgument("localId") { type = NavType.LongType }),
            ) {
                SessionScreen(onBack = { navController.popBackStack() })
            }
            composable("sense") {
                SenseScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
