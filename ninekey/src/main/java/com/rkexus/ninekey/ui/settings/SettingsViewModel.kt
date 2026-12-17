package com.rkexus.ninekey.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.AppSettings
import com.rkexus.ninekey.bridge.AppTheme
import com.rkexus.ninekey.bridge.KeypadTextSize
import com.rkexus.ninekey.bridge.NineKeyBridge
import com.rkexus.ninekey.bridge.Preset
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** App settings: every change is saved straight away. */
@HiltViewModel
class SettingsViewModel @Inject constructor(private val bridge: NineKeyBridge) : ViewModel() {

    /** Null while loading. */
    val settings: StateFlow<AppSettings?> = bridge.appSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setTheme(theme: AppTheme) = change { bridge.changeAppSettings(theme = theme) }

    fun setDynamicColor(on: Boolean) = change { bridge.changeAppSettings(dynamicColor = on) }

    fun setDefaultPreset(preset: Preset) = change { bridge.changeAppSettings(defaultPreset = preset) }

    fun setHaptics(on: Boolean) = change { bridge.changeAppSettings(haptics = on) }

    fun setHighContrastKeypad(on: Boolean) = change { bridge.changeAppSettings(highContrastKeypad = on) }

    fun setKeypadTextSize(size: KeypadTextSize) = change { bridge.changeAppSettings(keypadTextSize = size) }

    private fun change(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
