package com.rkexus.ninekey.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.Game
import com.rkexus.ninekey.bridge.NineKeyBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val favouritesOnly: Boolean = false,
    val results: List<Game> = emptyList(),
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val bridge: NineKeyBridge,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val favouritesOnly = MutableStateFlow(false)

    val queryText: StateFlow<String> = query.asStateFlow()

    val uiState: StateFlow<SearchUiState> =
        combine(bridge.games, query, favouritesOnly) { games, q, favOnly ->
            val needle = q.trim()
            SearchUiState(
                query = q,
                favouritesOnly = favOnly,
                results = games
                    .filter { !favOnly || it.isFavourite }
                    .filter { needle.isEmpty() || it.title.contains(needle, true) || it.vendor.contains(needle, true) }
                    .sortedBy { it.title.lowercase() },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun setQuery(text: String) {
        query.value = text
    }

    fun setFavouritesOnly(value: Boolean) {
        favouritesOnly.value = value
    }

    fun play(game: Game) {
        viewModelScope.launch { bridge.launch(game) }
    }
}
