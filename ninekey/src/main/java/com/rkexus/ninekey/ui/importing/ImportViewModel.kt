package com.rkexus.ninekey.ui.importing

import androidx.lifecycle.ViewModel
import com.rkexus.ninekey.bridge.ImportRun
import com.rkexus.ninekey.bridge.NineKeyBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** The current import as the bridge runs it (it carries on when the screen is hidden). */
@HiltViewModel
class ImportViewModel @Inject constructor(private val bridge: NineKeyBridge) : ViewModel() {
    val run: StateFlow<ImportRun?> = bridge.importRun

    fun stop() = bridge.stopImport()

    fun clear() = bridge.clearImport()
}
