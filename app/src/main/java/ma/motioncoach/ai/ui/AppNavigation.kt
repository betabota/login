package ma.motioncoach.ai.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ma.motioncoach.ai.MotionCoachApp
import ma.motioncoach.ai.R
import ma.motioncoach.ai.analysis.ExerciseType
import ma.motioncoach.ai.data.MotionRepository
import ma.motioncoach.ai.ui.screens.ExerciseDetailScreen
import ma.motioncoach.ai.ui.screens.HistoryScreen
import ma.motioncoach.ai.ui.screens.HomeScreen
import ma.motioncoach.ai.ui.screens.LibraryScreen
import ma.motioncoach.ai.ui.screens.ProfileScreen
import ma.motioncoach.ai.ui.screens.SummaryScreen
import ma.motioncoach.ai.ui.session.SessionScreen
import ma.motioncoach.ai.ui.session.SessionViewModel

private data class TopDest(val route: String, val label: Int, val icon: ImageVector)

private val topDestinations = listOf(
    TopDest("home", R.string.nav_home, Icons.Filled.Home),
    TopDest("library", R.string.nav_library, Icons.Filled.FitnessCenter),
    TopDest("history", R.string.nav_history, Icons.Filled.History),
    TopDest("profile", R.string.nav_profile, Icons.Filled.Person),
)

@Composable
private fun repository(): MotionRepository = (LocalContext.current.applicationContext as MotionCoachApp).repository

@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    val repo = repository()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = topDestinations.any { it.route == route }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBar) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                topDestinations.forEach { d ->
                    NavigationBarItem(
                        selected = route == d.route,
                        onClick = {
                            nav.navigate(d.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(d.icon, null) },
                        label = { Text(stringResource(d.label)) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(if (route?.startsWith("session") == true) androidx.compose.foundation.layout.PaddingValues() else padding)) {
            NavHost(nav, startDestination = "home") {
                composable("home") {
                    HomeScreen(
                        vm = viewModel(factory = viewModelFactory { initializer { HomeViewModel(repo) } }),
                        onQuickStart = { nav.navigate("session/${ExerciseType.SQUAT.name}") },
                        onOpenProfile = { nav.navigate("profile") },
                        onOpenSession = { nav.navigate("summary/$it") },
                    )
                }
                composable("library") { LibraryScreen(onOpen = { nav.navigate("exercise/${it.name}") }) }
                composable("history") {
                    HistoryScreen(
                        vm = viewModel(factory = viewModelFactory { initializer { HistoryViewModel(repo) } }),
                        onOpenSession = { nav.navigate("summary/$it") },
                    )
                }
                composable("profile") {
                    ProfileScreen(vm = viewModel(factory = viewModelFactory { initializer { ProfileViewModel(repo) } }))
                }
                composable("exercise/{type}", arguments = listOf(navArgument("type") { type = NavType.StringType })) { entry ->
                    val type = ExerciseType.valueOf(entry.arguments?.getString("type") ?: ExerciseType.SQUAT.name)
                    ExerciseDetailScreen(type, onBack = { nav.popBackStack() }, onStart = { nav.navigate("session/${type.name}") })
                }
                composable("session/{type}", arguments = listOf(navArgument("type") { type = NavType.StringType })) { entry ->
                    val type = ExerciseType.valueOf(entry.arguments?.getString("type") ?: ExerciseType.SQUAT.name)
                    val vm: SessionViewModel = viewModel(factory = viewModelFactory { initializer { SessionViewModel(repo, type) } })
                    SessionScreen(vm) { id ->
                        if (id == null) {
                            nav.popBackStack()
                        } else {
                            nav.navigate("summary/$id") { popUpTo("session/{type}") { inclusive = true } }
                        }
                    }
                }
                composable("summary/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    val id = entry.arguments?.getLong("id") ?: 0L
                    SummaryScreen(
                        vm = viewModel(factory = viewModelFactory { initializer { SummaryViewModel(repo, id) } }),
                        onDone = { nav.popBackStack() },
                    )
                }
            }
        }
    }
}
