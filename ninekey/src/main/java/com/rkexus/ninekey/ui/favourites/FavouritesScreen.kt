package com.rkexus.ninekey.ui.favourites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.LibraryView
import com.rkexus.ninekey.ui.components.GameListItem
import com.rkexus.ninekey.ui.components.GameTile
import com.rkexus.ninekey.ui.components.LibraryViewButton
import com.rkexus.ninekey.ui.components.NineKeyLargeTopAppBar
import com.rkexus.ninekey.ui.components.NineKeySnackbarHost
import com.rkexus.ninekey.ui.icons.NineKeyIcons

@Composable
fun FavouritesScreen(
    onBrowseLibrary: () -> Unit,
    onOpenGame: (com.rkexus.ninekey.bridge.Game) -> Unit,
    viewModel: FavouritesViewModel = hiltViewModel(),
) {
    val favourites by viewModel.favourites.collectAsStateWithLifecycle()
    val view by viewModel.view.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NineKeyLargeTopAppBar(
                "Favourites",
                scrollBehavior,
                actions = { if (!favourites.isNullOrEmpty()) LibraryViewButton(view, viewModel::setView) },
            )
        },
        snackbarHost = { NineKeySnackbarHost() },
    ) { innerPadding ->
        val games = favourites
        when {
            games == null -> Box(Modifier.fillMaxSize())
            games.isEmpty() -> NoFavourites(innerPadding, onBrowseLibrary)
            else -> {
                val layoutDirection = LocalLayoutDirection.current
                val list = view == LibraryView.List
                LazyVerticalGrid(
                    columns = if (list) GridCells.Fixed(1) else GridCells.Adaptive(minSize = 150.dp),
                    contentPadding = PaddingValues(
                        start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                        top = innerPadding.calculateTopPadding(),
                        end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                        bottom = innerPadding.calculateBottomPadding() + 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = if (list) Arrangement.Top else Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                ) {
                    if (list) {
                        itemsIndexed(games, key = { _, game -> game.key }) { index, game ->
                            GameListItem(game, index, games.size, onClick = { onOpenGame(game) })
                        }
                    } else {
                        items(games, key = { it.key }) { game ->
                            GameTile(game, onClick = { onOpenGame(game) })
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NoFavourites(contentPadding: PaddingValues, onBrowseLibrary: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .consumeWindowInsets(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 32.dp).padding(top = 84.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Expressive accent: the 9-sided cookie shape from the design.
            Surface(
                shape = MaterialShapes.Cookie9Sided.toShape(),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(120.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(NineKeyIcons.Heart, contentDescription = null, modifier = Modifier.size(36.dp))
                }
            }
            Text(
                "No favourites yet",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                "Tap the heart on a game\u2019s page to keep it here, one tap from playing.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            FilledTonalButton(
                onClick = onBrowseLibrary,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Icon(NineKeyIcons.Library, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.size(8.dp))
                Text("Browse library", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
