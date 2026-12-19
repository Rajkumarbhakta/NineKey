package com.rkexus.ninekey.ui.keypad

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.KeypadKey
import com.rkexus.ninekey.bridge.KeypadLayout
import com.rkexus.ninekey.bridge.KeypadOrientation
import com.rkexus.ninekey.bridge.KeysShown
import com.rkexus.ninekey.bridge.SKIN_ASIDE_DP
import com.rkexus.ninekey.bridge.SKIN_FOREHEAD_DP
import com.rkexus.ninekey.bridge.SKIN_LAND_ABOVE_DP
import com.rkexus.ninekey.bridge.SKIN_LAND_BELOW_DP
import com.rkexus.ninekey.bridge.Scaling
import com.rkexus.ninekey.bridge.NineKeyBridge
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the panel above the keypad edits. */
sealed interface KeypadSelection {
    data class Key(val key: KeypadKey) : KeypadSelection
    data object AllKeys : KeypadSelection
}

/**
 * The keypad editor (design 12) for one game. Edits both orientations in memory; Done saves the
 * game's own layouts, or drops them when the user reset back to the shared layout.
 */
@HiltViewModel(assistedFactory = KeypadEditorViewModel.Factory::class)
class KeypadEditorViewModel @AssistedInject constructor(
    @Assisted private val gameKey: String,
    private val bridge: NineKeyBridge,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(gameKey: String): KeypadEditorViewModel
    }

    private data class Edit(val layout: KeypadLayout, val usesShared: Boolean)

    var loaded by mutableStateOf(false)
        private set
    var orientation by mutableStateOf(KeypadOrientation.Portrait)
    var selection by mutableStateOf<KeypadSelection?>(null)
    var snapToGrid by mutableStateOf(true)

    private val edits = mutableStateMapOf<KeypadOrientation, Edit>()
    private val atStart = mutableMapOf<KeypadOrientation, Edit>()
    private val shared = mutableMapOf<KeypadOrientation, KeypadLayout>()
    private val history = mutableStateListOf<Pair<KeypadOrientation, Edit>>()

    val layout: KeypadLayout
        get() = edits[orientation]?.layout ?: KeypadLayout.default(orientation)

    val canUndo: Boolean get() = history.isNotEmpty()

    /** Room a phone skin keeps above the picture in portrait (dp), so the preview puts the game where it really sits. */
    var forehead by mutableStateOf(0f)
        private set

    /** Room a phone skin keeps above and below the picture in landscape (dp). */
    var landAbove by mutableStateOf(0f)
        private set
    var landBelow by mutableStateOf(0f)
        private set

    /** Room a phone skin keeps on each side of the picture in portrait (dp). */
    var aside by mutableStateOf(0f)
        private set

    val hasChanges: Boolean get() = edits.any { (o, e) -> e != atStart[o] }

    init {
        viewModelScope.launch {
            bridge.settings(gameKey).first()?.let {
                val skinOn = it.phoneSkin.isOn && it.scaling != Scaling.Stretch
                forehead = if (skinOn) SKIN_FOREHEAD_DP.toFloat() else 0f
                aside = if (skinOn) SKIN_ASIDE_DP.toFloat() else 0f
                landAbove = if (skinOn) SKIN_LAND_ABOVE_DP.toFloat() else 0f
                landBelow = if (skinOn) SKIN_LAND_BELOW_DP.toFloat() else 0f
            }
        }
        viewModelScope.launch {
            for (o in KeypadOrientation.entries) {
                val game = bridge.keypad(gameKey, o).first()
                shared[o] = bridge.keypad(null, o).first().layout
                val edit = Edit(game.layout, usesShared = !game.ownLayout)
                atStart[o] = edit
                edits[o] = edit
            }
            loaded = true
        }
    }

    /** Call before a change (drag start, first slider move) so Undo can return to this point. */
    fun beginChange() {
        edits[orientation]?.let { history += orientation to it }
    }

    private fun change(transform: (KeypadLayout) -> KeypadLayout) {
        val edit = edits[orientation] ?: return
        edits[orientation] = Edit(transform(edit.layout), usesShared = false)
    }

    /** Moves a key so its centre is at ([cx], [cy]) in a [width] × [height] dp screen. */
    fun moveKey(key: KeypadKey, cx: Float, cy: Float, width: Float, height: Float) {
        val placement = layout.placement(key) ?: return
        var x = cx
        var y = cy
        if (snapToGrid) {
            // The key's top-left corner lands on the 8dp grid.
            x = snap(cx - placement.widthDp / 2) + placement.widthDp / 2
            y = snap(cy - placement.heightDp / 2) + placement.heightDp / 2
        }
        x = x.coerceIn(placement.widthDp / 2, (width - placement.widthDp / 2).coerceAtLeast(placement.widthDp / 2))
        y = y.coerceIn(placement.heightDp / 2, (height - placement.heightDp / 2).coerceAtLeast(placement.heightDp / 2))
        change { it.replace(placement.movedTo(x, y, width, height)) }
    }

    fun setScale(key: KeypadKey, scale: Float) {
        val placement = layout.placement(key) ?: return
        change { it.replace(placement.copy(scale = scale)) }
    }

    fun setOpacity(selection: KeypadSelection, opacity: Float) {
        when (selection) {
            is KeypadSelection.Key -> {
                val placement = layout.placement(selection.key) ?: return
                change { it.replace(placement.copy(opacity = opacity)) }
            }
            KeypadSelection.AllKeys -> change { l -> l.copy(keys = l.keys.map { it.copy(opacity = opacity) }) }
        }
    }

    /** Both, D-pad only or number pad only. A selected key that leaves the screen is unselected. */
    fun setShown(shown: KeysShown) {
        if (shown == layout.shown) return
        beginChange()
        change { it.copy(shown = shown) }
        val key = (selection as? KeypadSelection.Key)?.key
        if (key != null && !shown.includes(key.group)) selection = null
    }

    /** Hides the key while playing, or brings it back. */
    fun setHidden(key: KeypadKey, hidden: Boolean) {
        val placement = layout.placement(key) ?: return
        beginChange()
        change { it.replace(placement.copy(hidden = hidden)) }
    }

    /** Back to the layout all games share. */
    fun resetLayout() {
        val layout = shared[orientation] ?: return
        beginChange()
        edits[orientation] = Edit(layout, usesShared = true)
    }

    fun undo() {
        val (o, edit) = history.removeLastOrNull() ?: return
        orientation = o
        edits[o] = edit
    }

    /** Saves what changed. The game's own layout is dropped where the user reset to the shared one. */
    suspend fun save() {
        for ((o, edit) in edits) {
            if (edit == atStart[o]) continue
            if (edit.usesShared) bridge.resetKeypad(gameKey, o) else bridge.saveKeypad(gameKey, o, edit.layout)
        }
        atStart.putAll(edits)
    }

    private fun snap(v: Float) = (v / GRID_DP).roundToInt() * GRID_DP

    private companion object {
        const val GRID_DP = 8f
    }
}

/** "Key 5", "Left soft", "D-pad" … as the panel names the selected piece. */
val KeypadKey.displayName: String
    get() = when (this) {
        KeypadKey.SoftLeft, KeypadKey.SoftRight, KeypadKey.DPad -> label
        KeypadKey.Call, KeypadKey.End -> "$label key"
        else -> "Key $label"
    }
