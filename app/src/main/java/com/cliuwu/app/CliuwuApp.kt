package com.cliuwu.app

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.navArgument
import com.cliuwu.app.ui.screens.AddonsScreen
import com.cliuwu.app.ui.screens.DetailScreen
import com.cliuwu.app.ui.screens.DiscoverScreen
import com.cliuwu.app.ui.screens.HomeScreen
import com.cliuwu.app.ui.screens.LibraryScreen
import com.cliuwu.app.ui.PlaybackViewModel
import com.cliuwu.app.ui.screens.PlayerScreen
import com.cliuwu.app.ui.screens.SettingsScreen
import com.cliuwu.app.ui.NavigationLayout
import com.cliuwu.app.ui.navigationLayout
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
fun CliuwuApp(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showNavigation = topLevelDestinations.any { it.route == currentRoute }
    val configuration = LocalConfiguration.current
    val isTelevision = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK ==
        Configuration.UI_MODE_TYPE_TELEVISION
    val density = LocalDensity.current
    val screenWidthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp().value.toInt() }
    val layout = navigationLayout(isTelevision = isTelevision, screenWidthDp = screenWidthDp)
    val showBottomBar = showNavigation && layout == NavigationLayout.BOTTOM_BAR
    val showRail = showNavigation && layout == NavigationLayout.RAIL
    val playbackViewModel: PlaybackViewModel = viewModel()

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
    val openDetail: (type: String, id: String) -> Unit = { type, id ->
        navController.navigate("detail/${Uri.encode(type)}/${Uri.encode(id)}")
    }
    val openVideo: (type: String, id: String, videoId: String) -> Unit = { type, id, videoId ->
        navController.navigate(
            "detail/${Uri.encode(type)}/${Uri.encode(id)}?videoId=${Uri.encode(videoId)}",
        )
    }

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
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (showRail) {
                CliuwuNavigationRail(
                    navController = navController,
                    currentRoute = currentRoute,
                )
            }
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (showRail) Modifier.navigationBarsPadding() else Modifier),
            ) {
            composable("home") {
                HomeScreen(
                    catalog = container.catalogRepository,
                    addonRepository = container.addonRepository,
                    library = container.libraryRepository,
                    onOpenDetail = openDetail,
                    onOpenVideo = openVideo,
                    onOpenAddons = { navigateTopLevel("addons") },
                    onProfileClick = {
                navController.navigate("settings") { launchSingleTop = true }
            },
                )
            }
            composable("discover") {
                DiscoverScreen(
                    catalog = container.catalogRepository,
                    addonRepository = container.addonRepository,
                    onOpenDetail = openDetail,
                    onOpenAddons = { navigateTopLevel("addons") },
                )
            }
            composable("library") {
                LibraryScreen(
                    library = container.libraryRepository,
                    onOpenDetail = openDetail,
                    onOpenVideo = openVideo,
                )
            }
            composable("addons") {
                AddonsScreen(
                    repository = container.addonRepository,
                    updater = container.appUpdater,
                )
            }
            composable("settings") {
                SettingsScreen(
                    preferences = container.preferences,
                    updater = container.appUpdater,
                    accountClient = container.stremioAccountClient,
                    syncRepository = container.stremioSyncRepository,
                    syncTarget = container.stremioSyncTarget,
                    libraryRepository = container.libraryRepository,
                    onBack = { navController.popBackStack() },
                    onOpenAddons = { navigateTopLevel("addons") },
                )
            }
            composable(
                route = "detail/{type}/{mediaId}?videoId={videoId}",
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("mediaId") { type = NavType.StringType },
                    navArgument("videoId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                val type = entry.arguments?.getString("type").orEmpty()
                val mediaId = entry.arguments?.getString("mediaId").orEmpty()
                val requestedVideoId = entry.arguments?.getString("videoId")
                DetailScreen(
                    type = type,
                    mediaId = mediaId,
                    requestedVideoId = requestedVideoId,
                    catalog = container.catalogRepository,
                    preferences = container.preferences,
                    library = container.libraryRepository,
                    onBack = { navController.popBackStack() },
                    onPlay = { selection ->
                        playbackViewModel.selection = selection
                        navController.navigate("player")
                    },
                    onOpenAddons = {
                        navController.navigate("addons") { launchSingleTop = true }
                    },
                )
            }
            composable("player") {
                PlayerScreen(
                    selection = playbackViewModel.selection,
                    catalog = container.catalogRepository,
                    preferences = container.preferences,
                    resumeStore = container.resumeStore,
                    library = container.libraryRepository,
                    onBack = { navController.popBackStack() },
                )
            }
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

@Composable
private fun CliuwuNavigationRail(
    navController: NavHostController,
    currentRoute: String?,
) {
    NavigationRail(
        containerColor = Surface,
        contentColor = Muted,
    ) {
        topLevelDestinations.forEach { destination ->
            val selected = destination.route == currentRoute
            NavigationRailItem(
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
                colors = NavigationRailItemDefaults.colors(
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
