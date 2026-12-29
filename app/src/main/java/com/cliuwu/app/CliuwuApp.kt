package com.cliuwu.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cliuwu.app.ui.screens.AddonsScreen
import com.cliuwu.app.ui.screens.DetailScreen
import com.cliuwu.app.ui.screens.DiscoverScreen
import com.cliuwu.app.ui.screens.HomeScreen
import com.cliuwu.app.ui.screens.LibraryScreen
import com.cliuwu.app.ui.screens.PlayerScreen
import com.cliuwu.app.ui.theme.Ink
import com.cliuwu.app.ui.theme.Muted
import com.cliuwu.app.ui.theme.Surface
import com.cliuwu.app.ui.theme.Tungsten

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val topLevelDestinations = listOf(
    TopLevelDestination("home", "Trang chủ", Icons.Rounded.Home),
    TopLevelDestination("discover", "Khám phá", Icons.Rounded.Search),
    TopLevelDestination("library", "Thư viện", Icons.Rounded.VideoLibrary),
    TopLevelDestination("addons", "Addon", Icons.Rounded.Extension),
)

@Composable
fun CliuwuApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = topLevelDestinations.any { it.route == currentRoute }

    Scaffold(
        containerColor = Ink,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                CliuwuBottomBar(
                    navController = navController,
                    currentRoute = currentRoute,
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable("home") {
                HomeScreen(
                    onOpenDetail = { mediaId -> navController.navigate("detail/$mediaId") },
                    onPlay = { mediaId, episode ->
                        navController.navigate("player/$mediaId/$episode")
                    },
                )
            }
            composable("discover") {
                DiscoverScreen(
                    onOpenDetail = { mediaId -> navController.navigate("detail/$mediaId") },
                )
            }
            composable("library") {
                LibraryScreen(
                    onOpenDetail = { mediaId -> navController.navigate("detail/$mediaId") },
                    onPlay = { mediaId, episode ->
                        navController.navigate("player/$mediaId/$episode")
                    },
                )
            }
            composable("addons") {
                AddonsScreen()
            }
            composable(
                route = "detail/{mediaId}",
                arguments = listOf(navArgument("mediaId") { type = NavType.StringType }),
            ) { entry ->
                val mediaId = entry.arguments?.getString("mediaId").orEmpty()
                DetailScreen(
                    mediaId = mediaId,
                    onBack = { navController.popBackStack() },
                    onPlay = { id, episode ->
                        navController.navigate("player/$id/$episode")
                    },
                )
            }
            composable(
                route = "player/{mediaId}/{episode}",
                arguments = listOf(
                    navArgument("mediaId") { type = NavType.StringType },
                    navArgument("episode") { type = NavType.IntType },
                ),
            ) { entry ->
                val mediaId = entry.arguments?.getString("mediaId").orEmpty()
                val episode = entry.arguments?.getInt("episode") ?: 1
                PlayerScreen(
                    mediaId = mediaId,
                    episodeNumber = episode,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}

@Composable
private fun CliuwuBottomBar(
    navController: NavHostController,
    currentRoute: String?,
) {
    NavigationBar(
        containerColor = Surface,
        tonalElevation = 0.dp,
    ) {
        topLevelDestinations.forEach { destination ->
            val selected = destination.route == currentRoute
            NavigationBarItem(
                selected = selected,
                onClick = {
                    if (!selected) {
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = destination.label,
                    )
                },
                label = {
                    Text(
                        text = destination.label,
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Ink,
                    selectedTextColor = Tungsten,
                    indicatorColor = Tungsten,
                    unselectedIconColor = Muted,
                    unselectedTextColor = Muted,
                ),
            )
        }
    }
}
