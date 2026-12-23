package es.chalkin.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import es.chalkin.app.data.remote.UnseenAchievementDto
import es.chalkin.app.ui.achievements.AchievementUnlockDialog
import es.chalkin.app.ui.achievements.AchievementsScreen
import es.chalkin.app.ui.admin.AdminScreen
import es.chalkin.app.ui.auth.LoginScreen
import es.chalkin.app.ui.competitions.CompetitionDetailScreen
import es.chalkin.app.ui.competitions.CompetitionsScreen
import es.chalkin.app.ui.components.ChalkinBottomBar
import es.chalkin.app.ui.components.ChalkinHeader
import es.chalkin.app.ui.feed.FeedScreen
import es.chalkin.app.ui.friends.FriendsScreen
import es.chalkin.app.ui.gyms.GymEditScreen
import es.chalkin.app.ui.gyms.GymsScreen
import es.chalkin.app.ui.home.HomeScreen
import es.chalkin.app.ui.me.MeScreen
import es.chalkin.app.ui.profile.ProfileEditScreen
import es.chalkin.app.ui.profile.UserProfileScreen
import es.chalkin.app.ui.profile.UserSessionsScreen
import es.chalkin.app.ui.sense.SenseScreen
import es.chalkin.app.ui.session.RemoteSessionScreen
import es.chalkin.app.ui.session.SessionScreen
import es.chalkin.app.ui.sessions.SessionsScreen
import es.chalkin.app.ui.stats.StatsScreen
import es.chalkin.app.ui.wrapped.WrappedScreen
import es.chalkin.app.ui.workouts.WorkoutEditScreen
import es.chalkin.app.ui.workouts.WorkoutTimerScreen
import es.chalkin.app.ui.workouts.WorkoutsScreen
import es.chalkin.app.ui.theme.ChalkinBackground
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.update.UpdateViewModel

@Composable
fun ChalkinApp(
    deepLinkSessionId: Int? = null,
    onDeepLinkConsumed: () -> Unit = {},
    viewModel: AppViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    if (!state.loggedIn) {
        LoginScreen(onLoggedIn = viewModel::onLoggedIn)
    } else {
        MainNavigation(
            username = state.username,
            profilePicture = state.profilePicture,
            unseenUnlocks = state.unseenUnlocks,
            onDismissUnseenUnlocks = viewModel::dismissUnseenAchievements,
            onRefreshHeader = viewModel::refreshHeader,
            onLogout = viewModel::logout,
            deepLinkSessionId = deepLinkSessionId,
            onDeepLinkConsumed = onDeepLinkConsumed,
        )
    }
}

@Composable
private fun MainNavigation(
    username: String?,
    profilePicture: String?,
    unseenUnlocks: List<UnseenAchievementDto>,
    onDismissUnseenUnlocks: () -> Unit,
    onRefreshHeader: () -> Unit,
    onLogout: () -> Unit,
    deepLinkSessionId: Int? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val updateViewModel: UpdateViewModel = hiltViewModel()
    val update by updateViewModel.ui.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val fullScreen = route == "wrapped" || route?.startsWith("workout-run/") == true
    var homeRefreshKey by remember { mutableIntStateOf(0) }
    var newSessionKey by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        onRefreshHeader()
        onPauseOrDispose {}
    }

    LaunchedEffect(deepLinkSessionId) {
        val id = deepLinkSessionId ?: return@LaunchedEffect
        navController.navigate("remote-session/$id") {
            // App Links can arrive while another remote session is open.
            // Pop the previous one so the new session id is applied.
            popUpTo("remote-session/{sessionId}") { inclusive = true }
        }
        onDeepLinkConsumed()
    }

    fun goTop(target: String) {
        if (target == "home" && route == "home") {
            homeRefreshKey += 1
            return
        }
        navController.navigate(target) {
            // Do not restore the saved back stack: tapping a tab must always
            // land on that tab's root (e.g. Home must not reopen a session).
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = false
            }
            launchSingleTop = true
        }
    }


    Scaffold(
        containerColor = ChalkinBackground,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (!fullScreen) {
                ChalkinHeader(
                    username = username,
                    profilePicture = profilePicture,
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
                    refreshKey = homeRefreshKey,
                    newSessionKey = newSessionKey,
                    onOpenSession = { id -> navController.navigate("session/$id") },
                    onOpenFeed = { goTop("feed") },
                    onOpenFriends = { navController.navigate("friends") },
                    onOpenCompetitions = { navController.navigate("competitions") },
                    onOpenWrapped = { year ->
                        navController.navigate(
                            if (year != null) "wrapped?year=$year" else "wrapped"
                        )
                    },
                    onOpenSense = { navController.navigate("sense") },
                    onOpenWorkouts = { navController.navigate("workouts") },
                )
            }
            composable("me") {
                MeScreen(
                    onOpenSense = { navController.navigate("sense") },
                    onOpenSessions = { navController.navigate("sessions") },
                    onEditProfile = { navController.navigate("profile-edit") },
                    onOpenAdmin = { navController.navigate("admin") },
                    onOpenSession = { id -> navController.navigate("session/$id") },
                    onOpenAchievements = { key ->
                        val target = if (key != null) "achievements/-1?key=$key" else "achievements/-1"
                        navController.navigate(target)
                    },
                )
            }
            composable("feed") {
                FeedScreen(
                    onOpenRemoteSession = { id -> navController.navigate("remote-session/$id") },
                    onOpenLocalSession = { id -> navController.navigate("session/$id") },
                    onOpenUser = { id -> navController.navigate("user/$id") },
                    onOpenFriends = { navController.navigate("friends") },
                )
            }
            composable(
                route = "remote-session/{sessionId}",
                arguments = listOf(navArgument("sessionId") { type = NavType.IntType }),
            ) {
                RemoteSessionScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = "user/{userId}",
                arguments = listOf(navArgument("userId") { type = NavType.IntType }),
            ) {
                UserProfileScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSession = { id -> navController.navigate("remote-session/$id") },
                    onOpenSessions = { id -> navController.navigate("user-sessions/$id") },
                    onOpenAchievements = { id, key ->
                        val target = if (key != null) "achievements/$id?key=$key" else "achievements/$id"
                        navController.navigate(target)
                    },
                )
            }
            composable(
                route = "achievements/{userId}?key={key}",
                arguments = listOf(
                    navArgument("userId") { type = NavType.IntType },
                    navArgument("key") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) {
                AchievementsScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = "user-sessions/{userId}",
                arguments = listOf(navArgument("userId") { type = NavType.IntType }),
            ) {
                UserSessionsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSession = { id -> navController.navigate("remote-session/$id") },
                )
            }
            composable("friends") {
                FriendsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenUser = { id -> navController.navigate("user/$id") },
                )
            }
            composable("admin") {
                AdminScreen(onBack = { navController.popBackStack() })
            }
            composable("profile-edit") {
                ProfileEditScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onLoggedOut = onLogout,
                    onOpenAdmin = { navController.navigate("admin") },
                )
            }
            composable("sessions") {
                SessionsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSession = { id -> navController.navigate("session/$id") },
                    onNewSession = {
                        goTop("home")
                        newSessionKey += 1
                    },
                )
            }
            composable("stats") { StatsScreen() }
            composable("gyms") {
                GymsScreen(
                    onOpenSession = { id -> navController.navigate("session/$id") },
                    onNewGym = { navController.navigate("gym-edit/-1") },
                    onEditGym = { id -> navController.navigate("gym-edit/$id") },
                )
            }
            composable(
                route = "session/{localId}",
                arguments = listOf(navArgument("localId") { type = NavType.LongType }),
            ) { entry ->
                val sessionLocalId = entry.arguments?.getLong("localId") ?: 0L
                SessionScreen(
                    onBack = { navController.popBackStack() },
                    onStartWorkout = { workoutId ->
                        navController.navigate(
                            "workout-run/$workoutId/$sessionLocalId/false"
                        )
                    },
                )
            }
            composable(
                route = "gym-edit/{gymId}",
                arguments = listOf(navArgument("gymId") { type = NavType.IntType }),
            ) {
                GymEditScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }
            composable("workouts") {
                WorkoutsScreen(
                    onBack = { navController.popBackStack() },
                    onNewWorkout = { navController.navigate("workout-edit/-1") },
                    onEditWorkout = { id -> navController.navigate("workout-edit/$id") },
                    onOpenTimer = { workoutId, sessionLocalId, standalone ->
                        navController.navigate(
                            "workout-run/$workoutId/$sessionLocalId/$standalone"
                        )
                    },
                )
            }
            composable(
                route = "workout-edit/{workoutId}",
                arguments = listOf(navArgument("workoutId") { type = NavType.IntType }),
            ) {
                WorkoutEditScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onOpenWorkout = { id ->
                        navController.popBackStack()
                        navController.navigate("workout-edit/$id")
                    },
                )
            }
            composable(
                route = "workout-run/{workoutId}/{sessionLocalId}/{standalone}",
                arguments = listOf(
                    navArgument("workoutId") { type = NavType.IntType },
                    navArgument("sessionLocalId") { type = NavType.LongType },
                    navArgument("standalone") { type = NavType.BoolType },
                ),
            ) {
                WorkoutTimerScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSession = { localId ->
                        navController.popBackStack()
                        navController.navigate("session/$localId") {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable("sense") {
                SenseScreen(onBack = { navController.popBackStack() })
            }
            composable("competitions") {
                CompetitionsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCompetition = { id -> navController.navigate("competition/$id") },
                )
            }
            composable(
                route = "competition/{competitionId}",
                arguments = listOf(navArgument("competitionId") { type = NavType.IntType }),
            ) {
                CompetitionDetailScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = "wrapped?year={year}",
                arguments = listOf(
                    navArgument("year") {
                        type = NavType.IntType
                        defaultValue = -1
                    },
                ),
            ) {
                WrappedScreen(onClose = { navController.popBackStack() })
            }
        }
    }

    if (!fullScreen && !update.showDialog && unseenUnlocks.isNotEmpty() && route?.startsWith("achievements/") != true) {
        AchievementUnlockDialog(
            unlocks = unseenUnlocks,
            onDismiss = onDismissUnseenUnlocks,
            onOpenAchievements = {
                onDismissUnseenUnlocks()
                navController.navigate("achievements/-1") {
                    launchSingleTop = true
                }
            },
        )
    }

    val release = update.available
    if (update.showDialog && release != null) {
        AlertDialog(
            onDismissRequest = updateViewModel::dismiss,
            title = { Text("Nueva versión disponible") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        "Chalkin ${release.versionName} ya está disponible. " +
                            "Tienes la versión ${es.chalkin.app.BuildConfig.VERSION_NAME}.",
                    )
                    if (release.notes.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            release.notes.take(800),
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinMuted,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(release.downloadUrl))
                        )
                        updateViewModel.dismiss()
                    },
                ) { Text("Descargar") }
            },
            dismissButton = {
                TextButton(onClick = updateViewModel::dismiss) { Text("Más tarde") }
            },
        )
    }
}
