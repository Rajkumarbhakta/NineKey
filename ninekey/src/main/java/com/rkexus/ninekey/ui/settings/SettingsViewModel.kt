package com.rkexus.ninekey.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.Telemetry
import com.rkexus.ninekey.bridge.AiModelItem
import com.rkexus.ninekey.bridge.AppSettings
import android.net.Uri
import com.rkexus.ninekey.bridge.AppTheme
import com.rkexus.ninekey.bridge.BackupTask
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
class SettingsViewModel @Inject constructor(
    private val bridge: NineKeyBridge,
    private val telemetry: Telemetry,
) : ViewModel() {

    /** Null while loading. */
    val settings: StateFlow<AppSettings?> = bridge.appSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Backup export/import (Storage); runs on in the background if the user leaves. */
    val backup: StateFlow<BackupTask?> = bridge.backup

    fun exportBackup(target: Uri) = bridge.exportBackup(target)

    fun openBackup(source: Uri) = bridge.openBackup(source)

    fun importBackup() = bridge.importBackup()

    fun clearBackup() = bridge.clearBackup()

    /** The downloadable AI models (Storage); a download carries on if the user leaves. */
    val aiModels: StateFlow<List<AiModelItem>> = bridge.aiModels

    init {
        bridge.refreshAiModels()
    }

    fun downloadAiModel(id: String) = bridge.downloadAiModel(id)

    fun cancelAiModel(id: String) = bridge.cancelAiModel(id)

    fun deleteAiModel(id: String) = bridge.deleteAiModel(id)

    /** Crash reports and usage statistics (About). */
    val shareUsage: StateFlow<Boolean> = telemetry.enabled

    fun setShareUsage(on: Boolean) = telemetry.setEnabled(on)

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
