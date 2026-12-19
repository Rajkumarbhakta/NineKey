package com.rkexus.ninekey.ui.settings

import androidx.lifecycle.ViewModel
import com.rkexus.ninekey.bridge.AiModelItem
import com.rkexus.ninekey.bridge.NineKeyBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** The AI models screen: the list, and starting, stopping and deleting downloads. */
@HiltViewModel
class AiModelsViewModel @Inject constructor(private val bridge: NineKeyBridge) : ViewModel() {

    val models: StateFlow<List<AiModelItem>> = bridge.aiModels

    init {
        // The list can have grown since the last time; the screen shows what it has meanwhile.
        bridge.refreshAiModels()
    }

    /** A download carries on if the user leaves the screen. */
    fun download(id: String) = bridge.downloadAiModel(id)

    fun cancel(id: String) = bridge.cancelAiModel(id)

    fun delete(id: String) = bridge.deleteAiModel(id)
}
