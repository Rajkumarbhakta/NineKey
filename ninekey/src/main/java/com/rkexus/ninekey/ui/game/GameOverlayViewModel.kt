package com.rkexus.ninekey.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.Filter
import com.rkexus.ninekey.bridge.GameSettings
import com.rkexus.ninekey.bridge.KeypadLayout
import com.rkexus.ninekey.bridge.KeypadOrientation
import com.rkexus.ninekey.bridge.KeysShown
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

/** The overlay's data: the Smooth switch (screen filter, saved like any settings change) and the keypad layouts. */
@HiltViewModel(assistedFactory = GameOverlayViewModel.Factory::class)
class GameOverlayViewModel @AssistedInject constructor(
    @Assisted private val key: String,
    private val bridge: NineKeyBridge,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(key: String): GameOverlayViewModel
    }

    val settings: StateFlow<GameSettings?> = bridge.settings(key)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The game's keypad (its own, or the shared one) for each orientation. */
    val portraitKeypad: StateFlow<KeypadLayout?> = keypad(KeypadOrientation.Portrait)
    val landscapeKeypad: StateFlow<KeypadLayout?> = keypad(KeypadOrientation.Landscape)

    private fun keypad(orientation: KeypadOrientation) = bridge.keypad(key, orientation)
        .map { it.layout }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * The Paused sheet's quick switch: shows both parts of the keypad, or only the D-pad or the
     * number pad, for [orientation]. Like any keypad edit, this saves the game's own layout.
     */
    fun setKeysShown(orientation: KeypadOrientation, shown: KeysShown) {
        val layout = (if (orientation == KeypadOrientation.Landscape) landscapeKeypad else portraitKeypad).value ?: return
        if (layout.shown == shown) return
        viewModelScope.launch { bridge.saveKeypad(key, orientation, layout.copy(shown = shown)) }
    }

    /** Smooth on = xBR (basic smoothing where xBR can't run); off = crisp pixels. Applied on Resume. */
    fun setSmooth(on: Boolean) {
        val xbr = settings.value?.xbrAvailable ?: false
        val filter = when {
            !on -> Filter.None
            xbr -> Filter.Xbr
            else -> Filter.Smoothing
        }
        viewModelScope.launch { bridge.changeSettings(key, filter = filter) }
    }
}
