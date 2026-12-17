package com.rkexus.ninekey.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.Game
import com.rkexus.ninekey.bridge.LibraryView
import com.rkexus.ninekey.ui.components.GameArt
import com.rkexus.ninekey.ui.launch.LaunchSource
import com.rkexus.ninekey.ui.launch.LocalGameLauncher
import com.rkexus.ninekey.ui.launch.rememberLaunchSource
import com.rkexus.ninekey.ui.components.GameListItem
import com.rkexus.ninekey.ui.components.LibraryViewButton
import com.rkexus.ninekey.ui.components.GameTile
import com.rkexus.ninekey.ui.components.LocalAppActions
import com.rkexus.ninekey.ui.components.relativeTime
import com.rkexus.ninekey.ui.components.NineKeyLargeTopAppBar
import com.rkexus.ninekey.ui.components.NineKeySnackbarHost
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import com.rkexus.ninekey.ui.theme.NineKeyOverline

@Composable
fun LibraryRouteScreen(
    onOpenSearch: () -> Unit,
    onOpenGame: (Game) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val launcher = LocalGameLauncher.current
    LibraryScreen(
        state = state,
        onSortChange = viewModel::setSort,
        onViewChange = viewModel::setView,
        onOpenSearch = onOpenSearch,
        onPlay = launcher::play,
        onOpenGame = onOpenGame,
    )
}

/** Library tab: large top app bar (title, grid/list, sort), Import FAB, and the games or the empty state. */
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onSortChange: (SortOrder) -> Unit,
    onViewChange: (LibraryView) -> Unit,
    onOpenSearch: () -> Unit,
    onPlay: (Game, LaunchSource?) -> Unit,
    onOpenGame: (Game) -> Unit,
) {
    val import = LocalAppActions.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NineKeyLargeTopAppBar(
                title = "Library",
                scrollBehavior = scrollBehavior,
                actions = {
                    if (state is LibraryUiState.Content) {
                        LibraryViewButton(state.view, onViewChange)
                        SortButton(state.sort, onSortChange)
                    }
                },
            )
        },
        floatingActionButton = {
            if (state is LibraryUiState.Content) {
                ExtendedFloatingActionButton(
                    onClick = import.importFiles,
                    // The extended FAB hides its text from TalkBack; the icon carries the label.
                    icon = { Icon(NineKeyIcons.Plus, contentDescription = "Import games") },
                    text = { Text("Import", style = MaterialTheme.typography.labelLarge) },
                    shape = MaterialTheme.shapes.large,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.height(64.dp),
                )
            }
        },
        snackbarHost = { NineKeySnackbarHost() },
    ) { innerPadding ->
        when (state) {
            LibraryUiState.Loading -> Box(Modifier.fillMaxSize())
            LibraryUiState.Empty -> EmptyLibrary(innerPadding)
            is LibraryUiState.Content -> LibraryContent(
                state = state,
                contentPadding = innerPadding,
                onOpenSearch = onOpenSearch,
                onPlay = onPlay,
                onOpenGame = onOpenGame,
            )
        }
    }
}

@Composable
private fun LibraryContent(
    state: LibraryUiState.Content,
    contentPadding: PaddingValues,
    onOpenSearch: () -> Unit,
    onPlay: (Game, LaunchSource?) -> Unit,
    onOpenGame: (Game) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val list = state.view == LibraryView.List
    // In the list the rows touch (one card), so the headers above it carry the 16dp gaps.
    val headerGap = if (list) 16.dp else 0.dp
    LazyVerticalGrid(
        columns = if (list) GridCells.Fixed(1) else GridCells.Adaptive(minSize = 150.dp),
        // Scaffold padding (app bar, system bars) + 16dp margins + room to scroll past the FAB.
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
            top = contentPadding.calculateTopPadding(),
            end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = if (list) Arrangement.Top else Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize().consumeWindowInsets(contentPadding),
    ) {
        fullWidth(headerGap) { SearchPill(count = state.games.size, onClick = onOpenSearch) }
        state.continuePlaying?.let { game ->
            fullWidth(headerGap) { ContinuePlayingCard(game, onOpen = { onOpenGame(game) }, onPlay = { from -> onPlay(game, from) }) }
        }
        fullWidth(headerGap) {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("All games", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    state.sort.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (list) {
            itemsIndexed(state.games, key = { _, game -> game.key }) { index, game ->
                GameListItem(game, index, state.games.size, onClick = { onOpenGame(game) })
            }
        } else {
            items(state.games, key = { it.key }) { game ->
                GameTile(game = game, onClick = { onOpenGame(game) })
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.fullWidth(
    bottomGap: Dp = 0.dp,
    content: @Composable () -> Unit,
) = item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.padding(bottom = bottomGap)) { content() } }

@Composable
private fun SortButton(current: SortOrder, onChange: (SortOrder) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(NineKeyIcons.Sort, contentDescription = "Sort games")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SortOrder.entries.forEach { order ->
                DropdownMenuItem(
                    text = { Text(order.label) },
                    onClick = { onChange(order); open = false },
                    trailingIcon = if (order == current) {
                        { Icon(NineKeyIcons.Check, contentDescription = "Selected") }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/** Design: 56dp pill, surfaceContainerHigh, "Search N games". Opens the Search screen. */
@Composable
private fun SearchPill(count: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(NineKeyIcons.Search, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.size(12.dp))
            Text(
                if (count == 1) "Search 1 game" else "Search $count games",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Icon(NineKeyIcons.Filter, contentDescription = null, modifier = Modifier.size(22.dp))
        }
    }
}

/** Hero card: the last game played, with a big Backlight play button. */
@Composable
private fun ContinuePlayingCard(game: Game, onOpen: () -> Unit, onPlay: (from: LaunchSource?) -> Unit) {
    // Resume expands this cover into the Starting screen.
    val cover = rememberLaunchSource(corner = 24.dp, iconFraction = 0.6f)
    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            GameArt(game.iconPath, MaterialTheme.shapes.largeIncreased, Modifier.size(96.dp).then(cover.modifier), iconFraction = 0.6f)
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("CONTINUE PLAYING", style = NineKeyOverline, color = MaterialTheme.colorScheme.primary)
                Text(game.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                game.lastPlayedAt?.let {
                    Text(
                        "Played " + relativeTime(it).replaceFirstChar { c -> c.lowercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            Surface(
                onClick = { onPlay(cover.source()) },
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(NineKeyIcons.Play, contentDescription = "Resume ${game.title}", modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}
