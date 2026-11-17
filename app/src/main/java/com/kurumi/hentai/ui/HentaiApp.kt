package com.kurumi.hentai.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kurumi.hentai.ui.navigation.Routes
import com.kurumi.hentai.ui.player.PlayerActivity
import com.kurumi.hentai.ui.detail.DetailScreen
import com.kurumi.hentai.ui.favorites.FavoritesScreen
import com.kurumi.hentai.ui.history.HistoryScreen
import com.kurumi.hentai.ui.home.HomeScreen
import com.kurumi.hentai.ui.navigation.HentaiBottomBar
import com.kurumi.hentai.ui.navigation.topLevelDestinations
import com.kurumi.hentai.ui.search.SearchScreen
import com.kurumi.hentai.ui.settings.SettingsScreen

@Composable
fun HentaiApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = topLevelDestinations.any { it.route == currentRoute }
    val context = LocalContext.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                HentaiBottomBar(currentRoute = currentRoute) { route ->
                    navController.navigateTopLevel(route)
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
            enterTransition = {
                fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 16 }
            },
            exitTransition = { fadeOut(tween(140)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = {
                fadeOut(tween(160)) + slideOutHorizontally(tween(240)) { -it / 16 }
            },
        ) {
            composable(Routes.HOME) {
                HomeScreen(onVideoClick = { videoId -> navController.navigate(Routes.detail(videoId)) })
            }

            composable(Routes.SEARCH) {
                SearchScreen(onVideoClick = { videoId -> navController.navigate(Routes.detail(videoId)) })
            }

            composable(Routes.FAVORITES) {
                FavoritesScreen(onVideoClick = { videoId -> navController.navigate(Routes.detail(videoId)) })
            }

            composable(Routes.HISTORY) {
                HistoryScreen(onVideoClick = { videoId -> navController.navigate(Routes.detail(videoId)) })
            }

            composable(Routes.SETTINGS) {
                SettingsScreen()
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument(Routes.VIDEO_ID_ARG) { type = NavType.StringType }),
            ) { entry ->
                val videoId = entry.arguments?.getString(Routes.VIDEO_ID_ARG).orEmpty()
                DetailScreen(
                    videoId = videoId,
                    onBack = { navController.popBackStack() },
                    onPlay = { video, resumePositionMs ->
                        context.startActivity(PlayerActivity.intent(context, video, resumePositionMs))
                    },
                    onVideoClick = { id -> navController.navigate(Routes.detail(id)) },
                )
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
