package com.rkexus.ninekey.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.Game
import com.rkexus.ninekey.bridge.LibraryView
import com.rkexus.ninekey.bridge.NineKeyBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SortOrder(val label: String) { RecentlyPlayed("Recently played"), Name("Name") }

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data object Empty : LibraryUiState
    data class Content(
        val continuePlaying: Game?,
        val games: List<Game>,
        val sort: SortOrder,
        val view: LibraryView,
    ) : LibraryUiState
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val bridge: NineKeyBridge,
) : ViewModel() {

    private val sort = MutableStateFlow(SortOrder.RecentlyPlayed)

    private val view = bridge.appSettings.map { it.libraryView }.distinctUntilChanged()

    val uiState: StateFlow<LibraryUiState> = combine(bridge.games, sort, view) { games, order, view ->
        if (games.isEmpty()) {
            LibraryUiState.Empty
        } else {
            LibraryUiState.Content(
                continuePlaying = games.filter { it.lastPlayedAt != null }.maxByOrNull { it.lastPlayedAt!! },
                games = games.sortedWith(order.comparator),
                sort = order,
                view = view,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState.Loading)

    fun setSort(order: SortOrder) {
        sort.value = order
    }

    /** Remembered with the app settings; Favourites follows it too. */
    fun setView(view: LibraryView) {
        viewModelScope.launch { bridge.changeAppSettings(libraryView = view) }
    }

    fun play(game: Game) {
        viewModelScope.launch { bridge.launch(game) }
    }
}

private val byTitle = compareBy<Game, String>(String.CASE_INSENSITIVE_ORDER) { it.title }

val SortOrder.comparator: Comparator<Game>
    get() = when (this) {
        SortOrder.RecentlyPlayed -> compareByDescending<Game> { it.lastPlayedAt ?: Long.MIN_VALUE }.then(byTitle)
        SortOrder.Name -> byTitle
    }
