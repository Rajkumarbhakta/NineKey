package com.rkexus.ninekey.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.GameFailure
import com.rkexus.ninekey.bridge.ImportRun
import com.rkexus.ninekey.navigation.GameProblemRoute
import com.rkexus.ninekey.navigation.ImportRoute
import com.rkexus.ninekey.navigation.LicenceTextRoute
import com.rkexus.ninekey.navigation.AiModelsRoute
import com.rkexus.ninekey.navigation.LicencesRoute
import com.rkexus.ninekey.ui.importing.ImportScreen
import com.rkexus.ninekey.ui.importing.ImportViewModel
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
import com.rkexus.ninekey.ui.problem.GameProblemScreen
import com.rkexus.ninekey.ui.search.SearchScreen
import com.rkexus.ninekey.ui.settings.LicenceTextScreen
import com.rkexus.ninekey.ui.settings.AiModelsScreen
import com.rkexus.ninekey.ui.settings.LicencesScreen
import com.rkexus.ninekey.ui.settings.SettingsScreen

private data class Tab(val route: NavKey, val label: String, val icon: ImageVector, val selectedIcon: ImageVector = icon)

private val Tabs = listOf(
    Tab(LibraryRoute, "Library", NineKeyIcons.Library),
    Tab(FavouritesRoute, "Favourites", NineKeyIcons.Heart, NineKeyIcons.HeartFilled),
    Tab(SettingsRoute, "Settings", NineKeyIcons.Settings),
)

/** App frame: bottom navigation on the three tabs; sub-screens (Search, Game details) cover it. */
@Composable
fun NineKeyApp(
    appActions: AppActions,
    snackbarHostState: SnackbarHostState,
    gameFailure: GameFailure? = null,
    onGameFailureShown: () -> Unit = {},
) {
    val navState = rememberNavigationState(LibraryRoute, TopLevelRoutes)
    val navigator = remember(navState) { Navigator(navState) }
    // A game that couldn't start or stopped: on top of the screen it was started from.
    LaunchedEffect(gameFailure) {
        val failure = gameFailure ?: return@LaunchedEffect
        navigator.navigate(
            GameProblemRoute(
                key = failure.key,
                title = failure.title,
                started = failure.started,
                problem = failure.problem.name,
                summary = failure.summary,
                details = failure.details,
            ),
        )
        onGameFailureShown()
    }
    val showBar = navState.currentKey in TopLevelRoutes
    val importViewModel: ImportViewModel = hiltViewModel()
    val importRun by importViewModel.run.collectAsStateWithLifecycle()
    ImportFollower(importRun, navState.currentKey == ImportRoute, snackbarHostState, navigator, importViewModel::clear)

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
                if (showBar) Column {
                    val run = importRun
                    if (run != null && !run.finished) {
                        ImportProgressBar(run, onClick = { navigator.navigate(ImportRoute) })
                    }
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
                        entry<SettingsRoute> {
                            SettingsScreen(
                                onOpenLicences = { navigator.navigate(LicencesRoute) },
                                onOpenAiModels = { navigator.navigate(AiModelsRoute) },
                            )
                        }
                        entry<AiModelsRoute> { AiModelsScreen(onBack = navigator::goBack) }
                        entry<LicencesRoute> {
                            LicencesScreen(
                                onBack = navigator::goBack,
                                onOpenText = { title, asset -> navigator.navigate(LicenceTextRoute(title, asset)) },
                            )
                        }
                        entry<LicenceTextRoute> { LicenceTextScreen(it.title, it.asset, onBack = navigator::goBack) }
                        entry<GameProblemRoute> { GameProblemScreen(it, onBack = navigator::goBack) }
                        entry<ImportRoute> {
                            ImportScreen(
                                onHide = navigator::goBack,
                                onGoToLibrary = {
                                    navigator.goBack()
                                    navigator.navigate(LibraryRoute)
                                },
                            )
                        }
                    },
                ),
                onBack = navigator::goBack,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            )
        }
    }
}

/**
 * Follows the import the bridge runs: opens the Importing screen when a new one starts, and
 * when one finishes while that screen is hidden, offers its result in a snackbar.
 */
@Composable
private fun ImportFollower(
    run: ImportRun?,
    onImportScreen: Boolean,
    snackbar: SnackbarHostState,
    navigator: Navigator,
    clear: () -> Unit,
) {
    var openedRun by rememberSaveable { mutableStateOf<Long?>(null) }
    var reportedRun by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(run?.id) {
        val r = run ?: return@LaunchedEffect
        // A new import always opens its screen, even one that finished at once.
        if (r.id != openedRun && r.id != reportedRun) {
            openedRun = r.id
            if (!onImportScreen) navigator.navigate(ImportRoute)
        }
    }
    val finishedHidden = run != null && run.finished && !onImportScreen
    LaunchedEffect(run?.id, finishedHidden) {
        val r = run ?: return@LaunchedEffect
        if (!finishedHidden || r.id == reportedRun) return@LaunchedEffect
        reportedRun = r.id
        val games = r.addedCount + r.updatedCount
        val message = when {
            r.stopped -> if (games > 0) "Import stopped \u00b7 ${countText(games)} added" else "Import stopped"
            r.addedCount > 0 -> "${countText(r.addedCount)} added"
            r.updatedCount > 0 -> "${countText(r.updatedCount)} updated"
            else -> "No games added"
        }
        val result = snackbar.showSnackbar(message, actionLabel = "See result", duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) navigator.navigate(ImportRoute) else clear()
    }
}

private fun countText(n: Int) = if (n == 1) "1 game" else "$n games"

/** After Hide: "Importing 3 of 6" with a small progress line, above the navigation bar. Tap to open. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImportProgressBar(run: ImportRun, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Importing ${run.doneCount} of ${run.files.size}",
                style = MaterialTheme.typography.labelMedium,
            )
            LinearWavyProgressIndicator(
                progress = { if (run.files.isEmpty()) 0f else run.doneCount.toFloat() / run.files.size },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
