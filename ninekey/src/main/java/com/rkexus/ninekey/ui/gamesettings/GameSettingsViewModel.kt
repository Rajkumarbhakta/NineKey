package com.rkexus.ninekey.ui.gamesettings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.AiModelItem
import com.rkexus.ninekey.bridge.Filter
import com.rkexus.ninekey.bridge.GameSettings
import com.rkexus.ninekey.bridge.HdGraphics
import com.rkexus.ninekey.bridge.PhoneSkin
import com.rkexus.ninekey.bridge.NineKeyBridge
import com.rkexus.ninekey.bridge.Preset
import com.rkexus.ninekey.bridge.Scaling
import com.rkexus.ninekey.bridge.ScreenSize
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Changes are saved as soon as they are made; Done only closes the sheet. */
@HiltViewModel(assistedFactory = GameSettingsViewModel.Factory::class)
class GameSettingsViewModel @AssistedInject constructor(
    @Assisted private val key: String,
    private val bridge: NineKeyBridge,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(key: String): GameSettingsViewModel
    }

    /** Null while loading, or if the game is gone. */
    val settings: StateFlow<GameSettings?> = bridge.settings(key)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Downloadable AI models; one can be picked in HD graphics once it is on the phone (Settings > Storage). */
    val aiModels: StateFlow<List<AiModelItem>> = bridge.aiModels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), bridge.aiModels.value)

    fun applyPreset(preset: Preset) {
        viewModelScope.launch { bridge.applyPreset(key, preset) }
    }

    fun setScaling(scaling: Scaling) {
        viewModelScope.launch { bridge.changeSettings(key, scaling = scaling) }
    }

    fun setFilter(filter: Filter) {
        viewModelScope.launch { bridge.changeSettings(key, filter = filter) }
    }

    fun setVibration(on: Boolean) {
        viewModelScope.launch { bridge.changeSettings(key, vibration = on) }
    }

    fun setShowFrameRate(on: Boolean) {
        viewModelScope.launch { bridge.changeSettings(key, showFrameRate = on) }
    }

    fun setHdGraphics(hd: HdGraphics) {
        viewModelScope.launch { bridge.changeSettings(key, hdGraphics = hd) }
    }

    fun setPhoneSkin(skin: PhoneSkin) {
        viewModelScope.launch { bridge.changeSettings(key, phoneSkin = skin) }
    }

    fun setScreenSize(size: ScreenSize) {
        viewModelScope.launch { bridge.changeSettings(key, screenSize = size) }
    }

    fun setInternet(on: Boolean) {
        viewModelScope.launch { bridge.changeSettings(key, internet = on) }
    }

    /** Back to App settings' default preset. Vibration is not part of a preset and stays as it is. */
    fun reset() {
        viewModelScope.launch { bridge.resetSettings(key) }
    }
}
