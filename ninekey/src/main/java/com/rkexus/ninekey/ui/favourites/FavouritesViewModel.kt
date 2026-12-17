package com.rkexus.ninekey.ui.favourites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.Game
import com.rkexus.ninekey.bridge.LibraryView
import com.rkexus.ninekey.bridge.NineKeyBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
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

    /** Grid or list: the same choice as the Library. */
    val view: StateFlow<LibraryView> = bridge.appSettings
        .map { it.libraryView }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryView.Grid)

    fun setView(view: LibraryView) {
        viewModelScope.launch { bridge.changeAppSettings(libraryView = view) }
    }
}
