package com.rkexus.ninekey.ui.favourites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.Game
import com.rkexus.ninekey.bridge.NineKeyBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FavouritesViewModel @Inject constructor(
    private val bridge: NineKeyBridge,
) : ViewModel() {

    /** null while loading. */
    val favourites: StateFlow<List<Game>?> = bridge.games
        .map { games -> games.filter { it.isFavourite }.sortedBy { it.title.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun play(game: Game) {
        viewModelScope.launch { bridge.launch(game) }
    }

    fun toggleFavourite(game: Game) {
        viewModelScope.launch { bridge.setFavourite(game, !game.isFavourite) }
    }
}
