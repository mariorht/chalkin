package es.chalkin.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import es.chalkin.app.ui.auth.LoginScreen
import es.chalkin.app.ui.competitions.CompetitionsScreen
import es.chalkin.app.ui.components.ChalkinBottomBar
import es.chalkin.app.ui.components.ChalkinHeader
import es.chalkin.app.ui.feed.FeedScreen
import es.chalkin.app.ui.gyms.GymsScreen
import es.chalkin.app.ui.home.HomeScreen
import es.chalkin.app.ui.me.MeScreen
import es.chalkin.app.ui.profile.ProfileEditScreen
import es.chalkin.app.ui.sense.SenseScreen
import es.chalkin.app.ui.session.SessionScreen
import es.chalkin.app.ui.sessions.SessionsScreen
import es.chalkin.app.ui.stats.StatsScreen
import es.chalkin.app.ui.wrapped.WrappedScreen
import es.chalkin.app.ui.theme.ChalkinBackground

@Composable
fun ChalkinApp(viewModel: AppViewModel = hiltViewModel()) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    if (!state.loggedIn) {
        LoginScreen(onLoggedIn = viewModel::onLoggedIn)
    } else {
        MainNavigation(
            username = state.username,
            onLogout = viewModel::logout,
        )
    }
}

@Composable
private fun MainNavigation(
    username: String?,
    onLogout: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val fullScreen = route == "wrapped"

    fun goTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = ChalkinBackground,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (!fullScreen) {
                ChalkinHeader(
                    username = username,
                    onProfile = { navController.navigate("profile-edit") },
                    onLogout = onLogout,
                )
            }
        },
        bottomBar = {
            if (!fullScreen) {
                ChalkinBottomBar(
                    currentRoute = route,
                    onNavigate = ::goTop,
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("home") {
                HomeScreen(
                    onOpenSession = { id -> navController.navigate("session/$id") },
                    onOpenFeed = { goTop("feed") },
                    onOpenCompetitions = { navController.navigate("competitions") },
                    onOpenWrapped = { navController.navigate("wrapped") },
                )
            }
            composable("me") {
                MeScreen(
                    onOpenSense = { navController.navigate("sense") },
                    onOpenSessions = { navController.navigate("sessions") },
                    onEditProfile = { navController.navigate("profile-edit") },
                )
            }
            composable("feed") { FeedScreen() }
            composable("profile-edit") {
                ProfileEditScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onLoggedOut = onLogout,
                )
            }
            composable("sessions") {
                SessionsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSession = { id -> navController.navigate("session/$id") },
                    onNewSession = { goTop("gyms") },
                )
            }
            composable("stats") { StatsScreen() }
            composable("gyms") {
                GymsScreen(
                    onOpenSession = { id -> navController.navigate("session/$id") },
                )
            }
            composable(
                route = "session/{localId}",
                arguments = listOf(navArgument("localId") { type = NavType.LongType }),
            ) {
                SessionScreen(onBack = { navController.popBackStack() })
            }
            composable("sense") {
                SenseScreen(onBack = { navController.popBackStack() })
            }
            composable("competitions") {
                CompetitionsScreen(onBack = { navController.popBackStack() })
            }
            composable("wrapped") {
                WrappedScreen(onClose = { navController.popBackStack() })
            }
        }
    }
}
