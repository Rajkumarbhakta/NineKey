package com.rkexus.ninekey.ui.problem

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.NineKeyBridge
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = GameProblemViewModel.Factory::class)
class GameProblemViewModel @AssistedInject constructor(
    @Assisted private val key: String,
    private val bridge: NineKeyBridge,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(key: String): GameProblemViewModel
    }

    /** Whether compatibility mode is already on for this game; null while loading or if the game is gone. */
    val compatibilityMode: StateFlow<Boolean?> = bridge.settings(key)
        .map { it?.compatibilityMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Starts the game again with safe settings; [onResult] gets false if the game is gone. */
    fun tryCompatibilityMode(onResult: (started: Boolean) -> Unit) {
        viewModelScope.launch { onResult(bridge.startInCompatibilityMode(key)) }
    }
}
