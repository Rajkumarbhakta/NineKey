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
import com.rkexus.ninekey.bridge.StorageInfo
import com.rkexus.ninekey.bridge.StorageMove
import com.rkexus.ninekey.bridge.StoragePlace
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private val _storage = MutableStateFlow<StorageInfo?>(null)

    /** Games folder (Storage): where games are kept and the room on each place; null while reading. */
    val storage: StateFlow<StorageInfo?> = _storage.asStateFlow()

    /** A move of the games folder; runs on in the background if the user leaves. */
    val storageMove: StateFlow<StorageMove?> = bridge.storageMove

    /** Reads [storage] again (an SD card may have come or gone, or a move finished). */
    fun refreshStorage() = change { _storage.value = bridge.storageInfo() }

    fun moveStorage(to: StoragePlace) = bridge.moveStorage(to)

    fun clearStorageMove() {
        bridge.clearStorageMove()
        refreshStorage()
    }

    /** The downloadable AI models, for the "n of m on this phone" line. */
    val aiModels: StateFlow<List<AiModelItem>> = bridge.aiModels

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
