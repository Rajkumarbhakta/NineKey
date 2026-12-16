package com.rkexus.ninekey.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.rkexus.ninekey.navigation.FavouritesRoute
import com.rkexus.ninekey.navigation.LibraryRoute
import com.rkexus.ninekey.navigation.Navigator
import com.rkexus.ninekey.navigation.SearchRoute
import com.rkexus.ninekey.navigation.SettingsRoute
import com.rkexus.ninekey.navigation.TopLevelRoutes
import com.rkexus.ninekey.navigation.rememberNavigationState
import com.rkexus.ninekey.ui.components.AppActions
import com.rkexus.ninekey.ui.components.LocalAppActions
import com.rkexus.ninekey.navigation.GameDetailsRoute
import com.rkexus.ninekey.navigation.KeypadEditorRoute
import com.rkexus.ninekey.ui.keypad.KeypadEditor
import com.rkexus.ninekey.ui.details.GameDetailsScreen
import com.rkexus.ninekey.ui.components.LocalSnackbarHostState
import com.rkexus.ninekey.ui.favourites.FavouritesScreen
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import com.rkexus.ninekey.ui.library.LibraryRouteScreen
import com.rkexus.ninekey.ui.search.SearchScreen
import com.rkexus.ninekey.ui.settings.SettingsScreen

private data class Tab(val route: NavKey, val label: String, val icon: ImageVector, val selectedIcon: ImageVector = icon)

private val Tabs = listOf(
    Tab(LibraryRoute, "Library", NineKeyIcons.Library),
    Tab(FavouritesRoute, "Favourites", NineKeyIcons.Heart, NineKeyIcons.HeartFilled),
    Tab(SettingsRoute, "Settings", NineKeyIcons.Settings),
)

/** App frame: bottom navigation on the three tabs; sub-screens (Search, Game details) cover it. */
@Composable
fun NineKeyApp(appActions: AppActions, snackbarHostState: androidx.compose.material3.SnackbarHostState) {
    val navState = rememberNavigationState(LibraryRoute, TopLevelRoutes)
    val navigator = remember(navState) { Navigator(navState) }
    val showBar = navState.currentKey in TopLevelRoutes

    CompositionLocalProvider(
        LocalAppActions provides appActions,
        LocalSnackbarHostState provides snackbarHostState,
    ) {
        // App frame: only the bottom navigation. Each screen has its own Scaffold (top app bar,
        // FAB, snackbar), so this one passes on no window insets except what the bar covers.
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBar) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        Tabs.forEach { tab ->
                            val selected = navState.topLevelRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigator.navigate(tab.route) },
                                icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                                label = {
                                    Text(
                                        tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            NavDisplay(
                entries = navState.toDecoratedEntries(
                    entryProvider {
                        entry<LibraryRoute> {
                            LibraryRouteScreen(
                                onOpenSearch = { navigator.navigate(SearchRoute) },
                                onOpenGame = { navigator.navigate(GameDetailsRoute(it.key)) },
                            )
                        }
                        entry<SearchRoute> {
                            SearchScreen(
                                onBack = navigator::goBack,
                                onOpenGame = { navigator.navigate(GameDetailsRoute(it.key)) },
                            )
                        }
                        entry<FavouritesRoute> {
                            FavouritesScreen(
                                onBrowseLibrary = { navigator.navigate(LibraryRoute) },
                                onOpenGame = { navigator.navigate(GameDetailsRoute(it.key)) },
                            )
                        }
                        entry<GameDetailsRoute> {
                            GameDetailsScreen(
                                key = it.key,
                                onBack = navigator::goBack,
                                onEditKeypad = { game -> navigator.navigate(KeypadEditorRoute(game.key, game.iconPath)) },
                            )
                        }
                        entry<KeypadEditorRoute> {
                            KeypadEditor(gameKey = it.key, iconPath = it.iconPath, preview = null, onClose = navigator::goBack)
                        }
                        entry<SettingsRoute> { SettingsScreen() }
                    },
                ),
                onBack = navigator::goBack,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            )
        }
    }
}
