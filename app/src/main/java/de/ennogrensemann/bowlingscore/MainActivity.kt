package de.ennogrensemann.bowlingscore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.ennogrensemann.bowlingscore.ui.matchdetail.MatchDetailScreen
import de.ennogrensemann.bowlingscore.ui.matchdetail.MatchDetailViewModel
import de.ennogrensemann.bowlingscore.ui.matches.MatchListScreen
import de.ennogrensemann.bowlingscore.ui.matches.MatchListViewModel
import de.ennogrensemann.bowlingscore.ui.roster.RosterScreen
import de.ennogrensemann.bowlingscore.ui.roster.RosterViewModel
import de.ennogrensemann.bowlingscore.ui.stats.StatsScreen
import de.ennogrensemann.bowlingscore.ui.stats.StatsViewModel
import de.ennogrensemann.bowlingscore.ui.theme.BowlingScoreTheme

import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.ennogrensemann.bowlingscore.data.preferences.TeamSettings
import de.ennogrensemann.bowlingscore.data.preferences.ThemeMode

private sealed class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    data object Matches : BottomTab("matches", "Spiele", Icons.Default.SportsScore)
    data object Stats : BottomTab("stats", "Statistik", Icons.Default.BarChart)
    data object Roster : BottomTab("roster", "Einstellungen", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as BowlingScoreApp
        setContent {
            val settings by app.settingsDataStore.settings.collectAsStateWithLifecycle(
                initialValue = TeamSettings()
            )
            val isDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(isDark) {
                this@MainActivity.enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }
            BowlingScoreTheme(
                darkTheme = isDark,
                dynamicColor = settings.useDynamicColor
            ) {
                BowlingScoreRoot(app = app)
            }
        }
    }
}

@Composable
private fun BowlingScoreRoot(app: BowlingScoreApp) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val tabs = listOf(BottomTab.Matches, BottomTab.Stats, BottomTab.Roster)
    val showBottomBar = tabs.any { it.route == currentDestination?.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomTab.Matches.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(BottomTab.Matches.route) {
                val vm: MatchListViewModel = viewModel(
                    factory = MatchListViewModel.Factory(app.repository, app.settingsDataStore)
                )
                MatchListScreen(
                    viewModel = vm,
                    onMatchClick = { matchId -> navController.navigate("match/$matchId") }
                )
            }
            composable(BottomTab.Stats.route) {
                val vm: StatsViewModel = viewModel(
                    factory = StatsViewModel.Factory(app.repository)
                )
                StatsScreen(viewModel = vm)
            }
            composable(BottomTab.Roster.route) {
                val vm: RosterViewModel = viewModel(
                    factory = RosterViewModel.Factory(app.repository, app.settingsDataStore)
                )
                RosterScreen(viewModel = vm)
            }
            composable(
                route = "match/{matchId}",
                arguments = listOf(navArgument("matchId") { type = NavType.LongType })
            ) { backStack ->
                val matchId = backStack.arguments?.getLong("matchId") ?: return@composable
                val vm: MatchDetailViewModel = viewModel(
                    factory = MatchDetailViewModel.Factory(matchId, app.repository, app.settingsDataStore)
                )
                MatchDetailScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
