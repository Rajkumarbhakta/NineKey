package com.rkexus.ninekey.ui.keypad

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rkexus.ninekey.bridge.KeyGroup
import com.rkexus.ninekey.bridge.KeyPlacement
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

    /** A whole part of the keypad (the number pad) moved and sized as one. */
    data class Group(val group: KeyGroup) : KeypadSelection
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
            is KeypadSelection.Group -> change { l ->
                l.copy(keys = l.keys.map { if (it.key.group == selection.group) it.copy(opacity = opacity) else it })
            }
        }
    }

    /** A tap on a key (or on empty space with null): selects it, but a tap inside the selected group keeps the group. */
    fun tapKey(key: KeypadKey?) {
        val current = selection
        selection = when {
            key == null -> null
            current is KeypadSelection.Group && current.group == key.group -> current
            else -> KeypadSelection.Key(key)
        }
    }

    private fun groupKeys(group: KeyGroup) = layout.keysInUse.filter { it.key.group == group }

    /** The group's average size (1 = 100 %). */
    fun groupScale(group: KeyGroup): Float = groupKeys(group).map { it.scale }.average().toFloat()

    private class Box(val left: Float, val top: Float, val right: Float, val bottom: Float)

    private fun boundsOf(keys: List<KeyPlacement>, width: Float, height: Float): Box? {
        if (keys.isEmpty()) return null
        val boxes = keys.map {
            val (cx, cy) = it.centerIn(width, height)
            Box(cx - it.widthDp / 2, cy - it.heightDp / 2, cx + it.widthDp / 2, cy + it.heightDp / 2)
        }
        return Box(boxes.minOf { it.left }, boxes.minOf { it.top }, boxes.maxOf { it.right }, boxes.maxOf { it.bottom })
    }

    /** The group's outline in dp from the screen's top-left corner, for the selection marks. */
    fun groupBounds(group: KeyGroup, width: Float, height: Float): List<Float>? =
        boundsOf(groupKeys(group), width, height)?.let { listOf(it.left, it.top, it.right, it.bottom) }

    private var groupDragBase: List<KeyPlacement> = emptyList()

    /** Call when a drag of the whole group starts; the drag then moves it from where it is now. */
    fun beginGroupDrag(group: KeyGroup) {
        beginChange()
        groupDragBase = groupKeys(group)
    }

    /** Moves the group [dx], [dy] dp from where the drag started, staying on screen. */
    fun dragGroup(group: KeyGroup, dx: Float, dy: Float, width: Float, height: Float) {
        val base = groupDragBase.ifEmpty { return }
        val box = boundsOf(base, width, height) ?: return
        var mx = dx
        var my = dy
        if (snapToGrid) {
            mx = snap(box.left + dx) - box.left
            my = snap(box.top + dy) - box.top
        }
        mx = mx.coerceIn(-box.left, width - box.right)
        my = my.coerceIn(-box.top, height - box.bottom)
        // One anchor for the whole group: keys split between top and bottom (or left and right) would
        // drift apart, and squash together, on a screen of another size.
        val right = (box.left + box.right) / 2 + mx > width / 2
        val bottom = (box.top + box.bottom) / 2 + my > height / 2
        change { l ->
            l.copy(keys = l.keys.map { key ->
                val start = base.firstOrNull { it.key == key.key } ?: return@map key
                val (cx, cy) = start.centerIn(width, height)
                start.movedTo(cx + mx, cy + my, width, height, right, bottom)
            })
        }
    }

    /** Sizes the whole group so its keys average [scale], keeping their arrangement and its centre. */
    fun setGroupScale(group: KeyGroup, scale: Float, width: Float, height: Float) {
        val keys = groupKeys(group)
        val box = boundsOf(keys, width, height) ?: return
        val average = keys.map { it.scale }.average().toFloat()
        // The biggest and smallest keys still have to stay within the limits.
        val factor = (scale / average).coerceIn(
            KeyPlacement.MIN_SCALE / keys.minOf { it.scale },
            KeyPlacement.MAX_SCALE / keys.maxOf { it.scale },
        )
        val centreX = (box.left + box.right) / 2
        val centreY = (box.top + box.bottom) / 2
        // Where the group's outline ends up, to keep it on screen.
        val halfW = (box.right - box.left) / 2 * factor
        val halfH = (box.bottom - box.top) / 2 * factor
        val shiftX = (halfW - centreX).coerceAtLeast(0f) - (centreX + halfW - width).coerceAtLeast(0f)
        val shiftY = (halfH - centreY).coerceAtLeast(0f) - (centreY + halfH - height).coerceAtLeast(0f)
        val right = centreX + shiftX > width / 2
        val bottom = centreY + shiftY > height / 2
        change { l ->
            l.copy(keys = l.keys.map { key ->
                if (key.key.group != group) return@map key
                val (cx, cy) = key.centerIn(width, height)
                key.copy(scale = key.scale * factor).movedTo(
                    centreX + (cx - centreX) * factor + shiftX,
                    centreY + (cy - centreY) * factor + shiftY,
                    width,
                    height,
                    right,
                    bottom,
                )
            })
        }
    }

    /** Both, D-pad only or number pad only. A selected key that leaves the screen is unselected. */
    fun setShown(shown: KeysShown) {
        if (shown == layout.shown) return
        beginChange()
        change { it.copy(shown = shown) }
        val key = (selection as? KeypadSelection.Key)?.key
        if (key != null && !shown.includes(key.group)) selection = null
        val group = (selection as? KeypadSelection.Group)?.group
        if (group != null && !shown.includes(group)) selection = null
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
