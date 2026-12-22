package me.lucky.silence.ui

import android.content.Context
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import me.lucky.silence.Preferences
import me.lucky.silence.ui.common.Animation
import me.lucky.silence.ui.common.Route
import me.lucky.silence.ui.theme.SilenceThemeTokens

@Composable
fun App(
    ctx: Context,
    navController: NavHostController,
    onRouteChanged: (String) -> Unit = {},
    isCheckingUpdates: Boolean = false,
    manualUpdateStatus: String? = null,
    onCheckUpdatesManual: () -> Unit = {},
) {
    val prefs = remember(ctx) { Preferences(ctx) }
    val colors = SilenceThemeTokens.colors
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Route.MODULES

    LaunchedEffect(currentRoute) {
        onRouteChanged(currentRoute)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.chassisBg,
    ) {
        NavHost(
            navController = navController,
            startDestination = Route.MODULES,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = Animation.slideInEffect,
                    initialOffset = Animation.offsetFunc,
                ) + fadeIn(animationSpec = Animation.fadeInEffect)
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = Animation.slideOutEffect,
                    targetOffset = Animation.offsetFunc,
                ) + fadeOut(animationSpec = Animation.fadeOutEffect)
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = Animation.slideInEffect,
                    initialOffset = Animation.offsetFunc,
                ) + fadeIn(animationSpec = Animation.fadeInEffect)
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = Animation.slideOutEffect,
                    targetOffset = Animation.offsetFunc,
                ) + fadeOut(animationSpec = Animation.fadeOutEffect)
            },
        ) {
            composable(Route.MODULES) {
                MainScreen(
                    ctx = ctx,
                    prefs = prefs,
                    onNavigateToLists = { navController.navigate(Route.LISTS) },
                    onNavigateToHistory = { navController.navigate(Route.HISTORY) },
                    onNavigateToSchedule = { navController.navigate(Route.SCHEDULE) },
                    onNavigateToContacted = { navController.navigate(Route.CONTACTED) },
                    onNavigateToGroups = { navController.navigate(Route.GROUPS) },
                    onNavigateToRepeated = { navController.navigate(Route.REPEATED) },
                    onNavigateToMessages = { navController.navigate(Route.MESSAGES) },
                    onNavigateToSim = { navController.navigate(Route.SIM) },
                    onNavigateToExtra = { navController.navigate(Route.EXTRA) },
                    onNavigateToSettings = { navController.navigate(Route.SETTINGS) },
                    onNavigateToRegex = { navController.navigate(Route.REGEX) },
                )
            }
            composable(Route.LISTS) { ListsScreen(ctx, prefs) { navController.popBackStack() } }
            composable(Route.HISTORY) { HistoryScreen(ctx, prefs) { navController.popBackStack() } }
            composable(Route.SCHEDULE) { ScheduleScreen(ctx, prefs) { navController.popBackStack() } }
            composable(Route.CONTACTED) { ContactedScreen(prefs) { navController.popBackStack() } }
            composable(Route.GROUPS) { GroupsScreen(prefs) { navController.popBackStack() } }
            composable(Route.REPEATED) { RepeatedScreen(prefs) { navController.popBackStack() } }
            composable(Route.MESSAGES) { MessagesScreen(ctx, prefs) { navController.popBackStack() } }
            composable(Route.SIM) { SimScreen(prefs) { navController.popBackStack() } }
            composable(Route.EXTRA) { ExtraScreen(prefs) { navController.popBackStack() } }
            composable(Route.SETTINGS) {
                SettingsScreen(
                    ctx = ctx,
                    prefs = prefs,
                    isCheckingUpdates = isCheckingUpdates,
                    manualUpdateStatus = manualUpdateStatus,
                    onCheckUpdatesManual = onCheckUpdatesManual,
                    onBackPressed = { navController.popBackStack() },
                )
            }
            composable(Route.REGEX) { RegexScreen(prefs) { navController.popBackStack() } }
        }
    }
}
