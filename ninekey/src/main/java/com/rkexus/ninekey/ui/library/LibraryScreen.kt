package com.rkexus.ninekey.ui.library

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.Game
import com.rkexus.ninekey.ui.components.GameArt
import com.rkexus.ninekey.ui.components.GameTile
import com.rkexus.ninekey.ui.components.LocalImportActions
import com.rkexus.ninekey.ui.components.LocalSnackbarHostState
import com.rkexus.ninekey.ui.components.ScreenTitle
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import com.rkexus.ninekey.ui.theme.NineKeyOverline
import kotlinx.coroutines.launch

@Composable
fun LibraryRouteScreen(onOpenSearch: () -> Unit, viewModel: LibraryViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    when (val s = state) {
        LibraryUiState.Loading -> Box(Modifier.fillMaxSize())
        LibraryUiState.Empty -> EmptyLibrary()
        is LibraryUiState.Content -> LibraryContent(
            state = s,
            onSortChange = viewModel::setSort,
            onOpenSearch = onOpenSearch,
            onPlay = viewModel::play,
            onToggleFavourite = { game ->
                viewModel.toggleFavourite(game)
                scope.launch {
                    snackbar.showSnackbar(
                        if (game.isFavourite) "Removed from favourites" else "Added to favourites",
                    )
                }
            },
        )
    }
}

@Composable
fun LibraryContent(
    state: LibraryUiState.Content,
    onSortChange: (SortOrder) -> Unit,
    onOpenSearch: () -> Unit,
    onPlay: (Game) -> Unit,
    onToggleFavourite: (Game) -> Unit,
) {
    val import = LocalImportActions.current
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            fullWidth {
                Row(
                    Modifier.fillMaxWidth().padding(top = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScreenTitle("Library", Modifier.weight(1f))
                    SortButton(state.sort, onSortChange)
                }
            }
            fullWidth { SearchPill(count = state.games.size, onClick = onOpenSearch) }
            state.continuePlaying?.let { game ->
                fullWidth { ContinuePlayingCard(game, onPlay = { onPlay(game) }) }
            }
            fullWidth {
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
            items(state.games, key = { it.key }) { game ->
                GameTile(
                    game = game,
                    onClick = { onPlay(game) },
                    onLongClick = { onToggleFavourite(game) },
                )
            }
        }
        ExtendedFloatingActionButton(
            onClick = import.importFiles,
            icon = { Icon(NineKeyIcons.Plus, contentDescription = null) },
            text = { Text("Import", style = MaterialTheme.typography.labelLarge) },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .height(64.dp),
        )
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.fullWidth(content: @Composable () -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }) { content() }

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
private fun ContinuePlayingCard(game: Game, onPlay: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            GameArt(game.iconPath, MaterialTheme.shapes.largeIncreased, Modifier.size(96.dp), iconFraction = 0.6f)
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("CONTINUE PLAYING", style = NineKeyOverline, color = MaterialTheme.colorScheme.primary)
                Text(game.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                game.lastPlayedAt?.let {
                    Text(
                        "Played " + DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            Surface(
                onClick = onPlay,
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
