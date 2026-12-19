package com.rkexus.ninekey.ui.details

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.Game
import com.rkexus.ninekey.bridge.GameDetails
import com.rkexus.ninekey.bridge.NineKeyBridge
import com.rkexus.ninekey.bridge.Preset
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface GameDetailsUiState {
    data object Loading : GameDetailsUiState
    /** The game left the library (removed here or elsewhere). */
    data object Gone : GameDetailsUiState
    data class Content(val game: Game, val details: GameDetails?) : GameDetailsUiState
}

@HiltViewModel(assistedFactory = GameDetailsViewModel.Factory::class)
class GameDetailsViewModel @AssistedInject constructor(
    @Assisted private val key: String,
    private val bridge: NineKeyBridge,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(key: String): GameDetailsViewModel
    }

    private val details = MutableStateFlow<GameDetails?>(null)

    val uiState: StateFlow<GameDetailsUiState> = combine(bridge.games, details) { games, facts ->
        val game = games.firstOrNull { it.key == key }
        if (game == null) GameDetailsUiState.Gone else GameDetailsUiState.Content(game, facts)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameDetailsUiState.Loading)

    /** The game's current preset, for the Preset stat; null while loading. */
    val preset: StateFlow<Preset?> = bridge.settings(key).map { it?.preset }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Whether the game may use the internet (its Game settings switch), for the Internet row. */
    val internet: StateFlow<Boolean> = bridge.settings(key).map { it?.internet ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _messages = MutableStateFlow<String?>(null)
    /** One-off messages for the snackbar; call [messageShown] after showing. */
    val messages: StateFlow<String?> = _messages.asStateFlow()

    init {
        // Re-read the facts when the settings change: the first launch creates the settings
        // file, which is where the screen size comes from.
        viewModelScope.launch { bridge.settings(key).collect { details.value = bridge.details(key) } }
    }

    fun toggleFavourite(game: Game) {
        viewModelScope.launch { bridge.setFavourite(game, !game.isFavourite) }
    }

    fun remove(game: Game, keepSaves: Boolean) {
        viewModelScope.launch { bridge.remove(game, keepSaves) }
    }

    fun addToHomeScreen(game: Game, launchIntent: Intent) {
        viewModelScope.launch {
            if (!bridge.addToHomeScreen(game, launchIntent)) {
                _messages.value = "Your home screen app can’t add shortcuts"
            }
        }
    }

    fun messageShown() {
        _messages.value = null
    }
}
