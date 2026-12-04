package app.yoinks.android.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.yoinks.android.MainActivity
import app.yoinks.android.R
import app.yoinks.android.ui.AppViewModel
import app.yoinks.android.ui.components.BottomNavigationBar
import app.yoinks.android.ui.components.NavItem
import app.yoinks.android.ui.components.ambientBackground
import app.yoinks.android.ui.screens.downloads.DownloadsScreen
import app.yoinks.android.ui.screens.home.HomeScreen
import app.yoinks.android.ui.screens.settings.LicensesScreen
import app.yoinks.android.ui.screens.settings.SettingsScreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniDownNavHost(requestedTab: String?, onTabHandled: () -> Unit) {
    val nav = rememberNavController()
    val appViewModel: AppViewModel = hiltViewModel()
    val active by appViewModel.activeDownloads.collectAsStateWithLifecycle()
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination

    fun navigateTop(route: Any) {
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(requestedTab) {
        when (requestedTab) {
            MainActivity.TAB_HOME -> navigateTop(HomeRoute)
            MainActivity.TAB_DOWNLOADS -> navigateTop(DownloadsRoute)
        }
        if (requestedTab != null) onTabHandled()
    }

    val items = listOf(
        NavItem(HomeRoute, stringResource(R.string.nav_home), Icons.Outlined.Home, Icons.Filled.Home),
        NavItem(DownloadsRoute, stringResource(R.string.nav_downloads), Icons.Outlined.Download, Icons.Filled.Download, badge = active),
        NavItem(SettingsRoute, stringResource(R.string.nav_settings), Icons.Outlined.Settings, Icons.Filled.Settings),
    )
    val selected = items.firstOrNull { destination?.hasRoute(it.key::class) == true }?.key
    // Hide the floating bar on sub-screens and while typing, so it never covers the field.
    val showBar = selected != null && !WindowInsets.isImeVisible

    // The bar floats over the content; screens add its height as bottom padding
    // so their last item can scroll clear of it.
    var barHeightPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val bottomPadding = if (showBar) with(density) { barHeightPx.toDp() } else 0.dp
    val contentPadding = PaddingValues(bottom = bottomPadding)

    Box(Modifier.fillMaxSize().ambientBackground()) {
        NavHost(
            navController = nav,
            startDestination = HomeRoute,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            enterTransition = { fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.98f) },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.98f) },
            popExitTransition = { fadeOut(tween(160)) },
        ) {
            composable<HomeRoute> {
                HomeScreen(onOpenDownloads = { navigateTop(DownloadsRoute) }, contentPadding = contentPadding)
            }
            composable<DownloadsRoute> {
                DownloadsScreen(onOpenHome = { navigateTop(HomeRoute) }, contentPadding = contentPadding)
            }
            composable<SettingsRoute> {
                SettingsScreen(onOpenLicenses = { nav.navigate(LicensesRoute) }, contentPadding = contentPadding)
            }
            composable<LicensesRoute>(
                enterTransition = { slideInHorizontally { it / 3 } + fadeIn() },
                popExitTransition = { slideOutHorizontally { it / 3 } + fadeOut() },
            ) { LicensesScreen(onBack = { nav.popBackStack() }) }
        }

        AnimatedVisibility(
            visible = showBar,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            BottomNavigationBar(
                items = items,
                selectedKey = selected,
                onSelect = { navigateTop(it.key) },
                modifier = Modifier.onSizeChanged { barHeightPx = it.height },
            )
        }
    }
}
