package com.rkexus.ninekey.ui.keypad

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.VerticalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rkexus.ninekey.bridge.KeyGroup
import com.rkexus.ninekey.bridge.KeyPlacement
import com.rkexus.ninekey.bridge.KeypadKey
import com.rkexus.ninekey.bridge.KeypadLayout
import com.rkexus.ninekey.bridge.Scaling
import com.rkexus.ninekey.bridge.filledOrNull
import com.rkexus.ninekey.bridge.portraitPictureBottomDp
import com.rkexus.ninekey.bridge.portraitRoomToKeepDp
import com.rkexus.ninekey.bridge.KeypadOrientation
import com.rkexus.ninekey.bridge.KeysShown
import com.rkexus.ninekey.bridge.game.PORTRAIT_MENU_STRIP_DP
import com.rkexus.ninekey.ui.components.GameArt
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Design 12: edit one game's keypad for portrait and landscape. Keys are dragged on a picture of
 * the whole screen; the panel sets the selected key's size and opacity.
 *
 * @param preview the game's screen right now (in game), or null to show the game's icon instead
 * @param registerBack the game screen routes its Back key here (it doesn't use the back dispatcher)
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KeypadEditor(
    gameKey: String,
    iconPath: String?,
    preview: ImageBitmap?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    registerBack: (((() -> Unit)?) -> Unit)? = null,
    viewModel: KeypadEditorViewModel = hiltViewModel<KeypadEditorViewModel, KeypadEditorViewModel.Factory>(
        key = "keypad:$gameKey",
        creationCallback = { it.create(gameKey) },
    ),
) {
    val landscapeNow = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var startedIn by rememberSaveable { mutableStateOf<KeypadOrientation?>(null) }
    LaunchedEffect(Unit) {
        // Start on the orientation the phone is in.
        if (startedIn == null) {
            startedIn = if (landscapeNow) KeypadOrientation.Landscape else KeypadOrientation.Portrait
            viewModel.orientation = startedIn!!
        }
    }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val requestClose = { if (viewModel.hasChanges) confirmDiscard = true else onClose() }
    val currentRequestClose by rememberUpdatedState(requestClose)
    BackHandler { currentRequestClose() }
    if (registerBack != null) {
        DisposableEffect(Unit) {
            registerBack { currentRequestClose() }
            onDispose { registerBack(null) }
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxSize()) {
        // The playing keypad lives in the safe area; the editor measures the same area.
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val safeW = maxWidth.value
            val safeH = maxHeight.value
            val screen = when (viewModel.orientation) {
                KeypadOrientation.Portrait -> minOf(safeW, safeH) to maxOf(safeW, safeH)
                KeypadOrientation.Landscape -> maxOf(safeW, safeH) to minOf(safeW, safeH)
            }
            val onDone: () -> Unit = {
                scope.launch {
                    viewModel.save()
                    onClose()
                }
            }
            val header: @Composable (withDone: Boolean) -> Unit = { withDone ->
                Row(
                    Modifier.fillMaxWidth().height(64.dp).padding(start = 4.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = requestClose, modifier = Modifier.size(48.dp)) {
                        Icon(NineKeyIcons.Close, contentDescription = "Discard changes")
                    }
                    Text(
                        "Edit keypad",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    if (withDone) DoneButton(viewModel.loaded, onDone)
                }
            }
            // Portrait with only the D-pad or only the number pad: the pad fills the space under the game.
            // In a short window the game's picture gets smaller to leave the pad room, as in the game.
            val kept = if (viewModel.orientation == KeypadOrientation.Portrait) {
                portraitPreviewRoom(viewModel.layout, screen.first, screen.second, preview, viewModel.forehead, viewModel.aside)
            } else {
                0f
            }
            val filled = if (viewModel.orientation == KeypadOrientation.Portrait) {
                viewModel.layout.filledOrNull(screen.first, screen.second, portraitPreviewBottom(screen.first, screen.second, preview, kept, viewModel.forehead, viewModel.aside), stackBoth = viewModel.forehead > 0f)
            } else {
                null
            }
            val controls: @Composable () -> Unit = {
                OrientationTabs(viewModel.orientation, { viewModel.orientation = it; viewModel.selection = null }, Modifier.padding(horizontal = 16.dp))
                KeysShownGroup(viewModel.layout.shown, viewModel::setShown, Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
                SelectionPanel(viewModel, filled != null, screen, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
            }
            val editorScreen: @Composable () -> Unit = {
                if (viewModel.loaded) {
                    EditorScreen(
                        layout = filled ?: viewModel.layout,
                        locked = filled != null,
                        orientation = viewModel.orientation,
                        screenW = screen.first,
                        screenH = screen.second,
                        keptBelowGame = kept,
                        forehead = viewModel.forehead,
                        aside = viewModel.aside,
                        landAbove = viewModel.landAbove,
                        landBelow = viewModel.landBelow,
                        preview = preview,
                        iconPath = iconPath,
                        selected = (viewModel.selection as? KeypadSelection.Key)?.key,
                        // An arranged pad (a skin, or a pad filling the screen) isn't where the saved keys are: no group outline then.
                        selectedGroup = if (filled != null) null else (viewModel.selection as? KeypadSelection.Group)?.group,
                        groupBounds = { g -> viewModel.groupBounds(g, screen.first, screen.second) },
                        onSelect = viewModel::tapKey,
                        onDragStart = viewModel::beginChange,
                        onMove = { k, cx, cy -> viewModel.moveKey(k, cx, cy, screen.first, screen.second) },
                        onGroupDragStart = viewModel::beginGroupDrag,
                        onMoveGroup = { g, dx, dy -> viewModel.dragGroup(g, dx, dy, screen.first, screen.second) },
                    )
                } else {
                    LoadingIndicator()
                }
            }

            if (maxWidth > maxHeight) {
                // Landscape phone (design 12 adapted): settings on the left, the screen in the
                // middle, the tools on the right edge, Done next to the title.
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        header(true)
                        controls()
                        Spacer(Modifier.height(16.dp))
                    }
                    Box(
                        Modifier.weight(1f).fillMaxHeight().padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) { editorScreen() }
                    EditorToolbar(
                        viewModel = viewModel,
                        vertical = true,
                        onDone = onDone,
                        modifier = Modifier.align(Alignment.CenterVertically).padding(end = 12.dp),
                    )
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    header(false)
                    controls()
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                        contentAlignment = Alignment.Center,
                    ) { editorScreen() }
                }
                EditorToolbar(
                    viewModel = viewModel,
                    vertical = false,
                    onDone = onDone,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                )
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Discard keypad changes?") },
            text = { Text("The keypad stays as it was before you started editing.") },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; onClose() }) { Text("Discard") }
            },
        )
    }
}

/** Design 12: Portrait | Landscape as a connected button group. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OrientationTabs(selected: KeypadOrientation, onSelect: (KeypadOrientation) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        KeypadOrientation.entries.forEachIndexed { i, o ->
            ToggleButton(
                checked = o == selected,
                onCheckedChange = { onSelect(o) },
                shapes = if (i == 0) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedTrailingButtonShapes(),
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier.weight(1f).height(40.dp).semantics { role = Role.Tab },
            ) {
                Icon(
                    if (o == KeypadOrientation.Portrait) NineKeyIcons.Phone else NineKeyIcons.Screen,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    o.name,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp),
                )
            }
        }
    }
}

/** Both | D-pad | Number pad: which parts of the keypad are on screen in this orientation. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KeysShownGroup(selected: KeysShown, onSelect: (KeysShown) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        KeysShown.entries.forEachIndexed { i, choice ->
            ToggleButton(
                checked = choice == selected,
                onCheckedChange = { onSelect(choice) },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    KeysShown.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                // Small side padding so "Number pad" fits in the Paused sheet too.
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).height(40.dp).semantics { role = Role.RadioButton },
            ) {
                Text(
                    choice.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp),
                )
            }
        }
    }
}

/** Design 12: "Key 5 selected" with Size and Opacity sliders; a hint when nothing is selected. */
@Composable
private fun SelectionPanel(viewModel: KeypadEditorViewModel, locked: Boolean, screen: Pair<Float, Float>, modifier: Modifier = Modifier) {
    val selection = viewModel.selection
    val placement = (selection as? KeypadSelection.Key)?.let { viewModel.layout.placement(it.key) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        // Tall enough for a selected key (title with Hide/Show, two sliders), so the screen below doesn't jump.
        modifier = modifier.fillMaxWidth().heightIn(min = 180.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                placement != null -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${placement.key.displayName} selected" + if (placement.hidden) " · hidden" else "",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f),
                        )
                        if (!locked && placement.key.group == KeyGroup.NumberPad) {
                            // All twelve number keys moved and sized together.
                            TextButton(onClick = { viewModel.selection = KeypadSelection.Group(KeyGroup.NumberPad) }) {
                                Text("Whole pad")
                            }
                        }
                        TextButton(onClick = { viewModel.setHidden(placement.key, !placement.hidden) }) {
                            Text(if (placement.hidden) "Show key" else "Hide key")
                        }
                    }
                    if (locked) {
                        Text(
                            "Fills the screen. Choose Both to size and place keys yourself.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        PercentSlider("Size", placement.scale, KeyPlacement.MIN_SCALE..KeyPlacement.MAX_SCALE, viewModel::beginChange) {
                            viewModel.setScale(placement.key, it)
                        }
                    }
                    PercentSlider("Opacity", placement.opacity, KeyPlacement.MIN_OPACITY..1f, viewModel::beginChange) {
                        viewModel.setOpacity(selection, it)
                    }
                }
                selection is KeypadSelection.Group && !locked -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Number pad selected",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.selection = null }) { Text("Single keys") }
                    }
                    PercentSlider("Size", viewModel.groupScale(selection.group), KeyPlacement.MIN_SCALE..KeyPlacement.MAX_SCALE, viewModel::beginChange) {
                        viewModel.setGroupScale(selection.group, it, screen.first, screen.second)
                    }
                    PercentSlider("Opacity", viewModel.layout.keysInUse.filter { it.key.group == selection.group }.map { it.opacity }.average().toFloat(), KeyPlacement.MIN_OPACITY..1f, viewModel::beginChange) {
                        viewModel.setOpacity(selection, it)
                    }
                    Text(
                        "Drag any number key to move the whole pad.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                selection == KeypadSelection.AllKeys -> {
                    Text("All keys", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                    val opacity = viewModel.layout.keys.map { it.opacity }.average().toFloat()
                    PercentSlider("Opacity", opacity, KeyPlacement.MIN_OPACITY..1f, viewModel::beginChange) {
                        viewModel.setOpacity(KeypadSelection.AllKeys, it)
                    }
                }
                else -> {
                    Text("Tap a key to change it", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                    Text(
                        if (locked) {
                            "This pad fills the screen under the game. Choose Both to place keys yourself; your positions are kept."
                        } else {
                            "Drag keys to move them. Each key has its own size and opacity. Select a number key, then Whole pad, to move or size the number pad as one."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** A labelled slider in 5 % steps; [onStart] runs once per drag so Undo goes back to before it. */
@Composable
private fun PercentSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onStart: () -> Unit,
    onChange: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(56.dp))
        Slider(
            value = value,
            onValueChange = {
                if (!dragging) {
                    dragging = true
                    onStart()
                }
                onChange((it * 20).roundToInt() / 20f)
            },
            onValueChangeFinished = { dragging = false },
            valueRange = range,
            steps = ((range.endInclusive - range.start) * 20).roundToInt() - 1,
            colors = SliderDefaults.colors(
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceBright,
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTickColor = MaterialTheme.colorScheme.primary,
                inactiveTickColor = MaterialTheme.colorScheme.surfaceBright,
            ),
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
        )
        Text(
            "${(value * 100).roundToInt()}%",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(44.dp),
        )
    }
}

/**
 * The whole screen of the chosen orientation, scaled to fit: the game where it will be (faded)
 * and the keys, which can be tapped to select and dragged to move.
 */
@Composable
private fun EditorScreen(
    layout: KeypadLayout,
    /** The keys follow the screen (a pad filling it), so they can't be moved. */
    locked: Boolean,
    orientation: KeypadOrientation,
    screenW: Float,
    screenH: Float,
    /** Room kept free under the game (portrait, short windows); the picture leaves it. */
    keptBelowGame: Float,
    forehead: Float,
    aside: Float,
    landAbove: Float,
    landBelow: Float,
    preview: ImageBitmap?,
    iconPath: String?,
    selected: KeypadKey?,
    /** A whole group (the number pad) is selected: dragging any of its keys moves them all. */
    selectedGroup: KeyGroup?,
    groupBounds: (KeyGroup) -> List<Float>?,
    onSelect: (KeypadKey?) -> Unit,
    onDragStart: () -> Unit,
    onMove: (KeypadKey, Float, Float) -> Unit,
    onGroupDragStart: (KeyGroup) -> Unit,
    onMoveGroup: (KeyGroup, Float, Float) -> Unit,
) {
    val groupSelected by rememberUpdatedState(selectedGroup)
    BoxWithConstraints(
        Modifier
            .aspectRatio(screenW / screenH)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .pointerInput(Unit) { detectTapGestures { onSelect(null) } },
    ) {
        // dp on this picture per dp on the real screen
        val k = maxWidth.value / screenW
        GamePreview(orientation, screenW, screenH, keptBelowGame, forehead, aside, landAbove, landBelow, k, preview, iconPath)
        val density = LocalDensity.current
        layout.keysInUse.forEach { placement -> key(placement.key) {
            val (left, top) = placement.topLeftIn(screenW, screenH)
            val isSelected = placement.key == selected
            val current by rememberUpdatedState(placement)
            Box(
                Modifier
                    .offset((left * k).dp, (top * k).dp)
                    .clearAndSetSemantics {
                        contentDescription = placement.key.displayName + if (placement.hidden) ", hidden" else ""
                        this.selected = isSelected
                        // TalkBack: double tap selects; actions move the key one 8dp step.
                        onClick(label = "Select") { onSelect(placement.key); true }
                        fun nudge(dx: Float, dy: Float): Boolean {
                            onSelect(current.key)
                            onDragStart()
                            val (l, t) = current.topLeftIn(screenW, screenH)
                            onMove(current.key, l + current.widthDp / 2 + dx, t + current.heightDp / 2 + dy)
                            return true
                        }
                        customActions = if (locked) emptyList() else listOf(
                            CustomAccessibilityAction("Move left") { nudge(-NUDGE_DP, 0f) },
                            CustomAccessibilityAction("Move right") { nudge(NUDGE_DP, 0f) },
                            CustomAccessibilityAction("Move up") { nudge(0f, -NUDGE_DP) },
                            CustomAccessibilityAction("Move down") { nudge(0f, NUDGE_DP) },
                        )
                    }
                    .pointerInput(placement.key) { detectTapGestures { onSelect(placement.key) } }
                    .pointerInput(placement.key, k, locked) {
                        if (locked) return@pointerInput
                        var cx = 0f
                        var cy = 0f
                        var gx = 0f
                        var gy = 0f
                        // Dragging a key of the selected group moves the whole group.
                        fun inGroup() = groupSelected != null && current.key.group == groupSelected
                        detectDragGestures(
                            onDragStart = {
                                if (inGroup()) {
                                    gx = 0f
                                    gy = 0f
                                    onGroupDragStart(current.key.group)
                                } else {
                                    onSelect(current.key)
                                    onDragStart()
                                    val (l, t) = current.topLeftIn(screenW, screenH)
                                    cx = l + current.widthDp / 2
                                    cy = t + current.heightDp / 2
                                }
                            },
                        ) { change, amount ->
                            change.consume()
                            with(density) {
                                val dx = amount.x.toDp().value / k
                                val dy = amount.y.toDp().value / k
                                if (inGroup()) {
                                    gx += dx
                                    gy += dy
                                    onMoveGroup(current.key.group, gx, gy)
                                } else {
                                    cx += dx
                                    cy += dy
                                    onMove(current.key, cx, cy)
                                }
                            }
                        }
                    },
            ) {
                // A hidden key stays here, faint, so it can be selected and shown again.
                KeyFace(placement.key, placement.scale * k, emptySet(), Modifier.alpha(if (placement.hidden) 0.2f else LocalKeypadStyle.current.opacity(placement.opacity)), placement.widthStretch, diagonals = layout.shown == KeysShown.DPadOnly)
                if (isSelected) {
                    SelectionMarks(placement.widthDp * k, placement.heightDp * k)
                } else if (placement.hidden) {
                    SelectionMarks(placement.widthDp * k, placement.heightDp * k, MaterialTheme.colorScheme.outline, dots = false)
                }
            }
        } }
        // The whole group selected: one outline round all its keys (it takes no touches).
        selectedGroup?.let(groupBounds)?.let { (l, t, r, b) ->
            Box(Modifier.offset((l * k).dp, (t * k).dp)) { SelectionMarks((r - l) * k, (b - t) * k) }
        }
    }
}

/** Design 12: dashed Backlight outline 4dp outside the key, with dots on two corners. */
@Composable
private fun SelectionMarks(width: Float, height: Float, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary, dots: Boolean = true) {
    Canvas(Modifier.size(width.dp, height.dp)) {
        val gap = 4.dp.toPx()
        val r = 14.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(-gap, -gap),
            size = androidx.compose.ui.geometry.Size(size.width + 2 * gap, size.height + 2 * gap),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r),
            style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
        )
        if (!dots) return@Canvas
        val dot = 5.dp.toPx()
        drawCircle(color, dot, Offset(-gap - 1.dp.toPx(), -gap - 1.dp.toPx()))
        drawCircle(color, dot, Offset(size.width + gap + 1.dp.toPx(), size.height + gap + 1.dp.toPx()))
    }
}

/**
 * Where the game sits while playing (below the Menu strip in portrait, centred in landscape), faded to 35 %
 * like the design: its current screen in game, else its icon on a tile.
 */
@Composable
private fun GamePreview(orientation: KeypadOrientation, screenW: Float, screenH: Float, kept: Float, forehead: Float, aside: Float, landAbove: Float, landBelow: Float, k: Float, preview: ImageBitmap?, iconPath: String?) {
    val ratio = preview?.let { it.width.toFloat() / it.height } ?: if (orientation == KeypadOrientation.Portrait) 3f / 4f else 4f / 3f
    val w: Float
    val h: Float
    val portrait = orientation == KeypadOrientation.Portrait
    // Portrait: under the menu strip and forehead. Landscape: the whole height, less the handset's top and chin.
    val strip = if (portrait) PORTRAIT_MENU_STRIP_DP + forehead else landAbove
    val gameH = screenH - strip - kept - (if (portrait) 0f else landBelow)
    val roomW = screenW - 2 * aside
    if (roomW / gameH < ratio) {
        w = roomW
        h = roomW / ratio
    } else {
        h = gameH
        w = gameH * ratio
    }
    val left = (screenW - w) / 2
    val top = if (portrait) strip else if (landAbove > 0f) strip else (screenH - h) / 2
    val modifier = Modifier
        .offset((left * k).dp, (top * k).dp)
        .size((w * k).dp, (h * k).dp)
        .alpha(0.35f)
    if (preview != null) {
        androidx.compose.foundation.Image(
            preview,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            filterQuality = FilterQuality.None,
            modifier = modifier,
        )
    } else {
        GameArt(iconPath, RoundedCornerShape(16.dp), modifier, iconFraction = 0.4f)
    }
}

/**
 * Design 12: Undo · Snap to grid · Opacity for all keys · Reset layout, then Done. On a landscape
 * phone the toolbar stands on the right edge and Done moves next to the title.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EditorToolbar(viewModel: KeypadEditorViewModel, vertical: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
        toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        toolbarContentColor = MaterialTheme.colorScheme.onSurface,
    )
    val tools: @Composable () -> Unit = {
        ToolButton(NineKeyIcons.Undo, "Undo", enabled = viewModel.canUndo, onClick = viewModel::undo)
        ToolToggle(NineKeyIcons.Grid, "Snap to grid", checked = viewModel.snapToGrid) { viewModel.snapToGrid = it }
        ToolToggle(NineKeyIcons.Opacity, "Opacity for all keys", checked = viewModel.selection == KeypadSelection.AllKeys) {
            viewModel.selection = if (it) KeypadSelection.AllKeys else null
        }
        ToolButton(NineKeyIcons.Trash, "Reset layout", enabled = viewModel.loaded, onClick = viewModel::resetLayout)
    }
    if (vertical) {
        VerticalFloatingToolbar(
            expanded = true,
            modifier = modifier,
            colors = colors,
            contentPadding = PaddingValues(8.dp),
        ) { tools() }
    } else {
        HorizontalFloatingToolbar(
            expanded = true,
            modifier = modifier,
            colors = colors,
            contentPadding = PaddingValues(8.dp),
            trailingContent = {
                Spacer(Modifier.width(12.dp))
                DoneButton(viewModel.loaded, onDone)
            },
        ) { tools() }
    }
}

/** Design 12: the filled Done button with a tick. */
@Composable
private fun DoneButton(enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.height(48.dp)) {
        Icon(NineKeyIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Done", style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(icon, contentDescription = label)
    }
}

@Composable
private fun ToolToggle(icon: ImageVector, label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    IconToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.size(48.dp),
        colors = androidx.compose.material3.IconButtonDefaults.iconToggleButtonColors(
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        Icon(icon, contentDescription = label)
    }
}

/** One TalkBack "Move" step, the same as the snap grid. */
private const val NUDGE_DP = 8f

/**
 * Where the game's picture ends in the portrait editor (dp from the top of the area): the same
 * place [GamePreview] draws it, fitted under the menu strip.
 */
private fun portraitPreviewBottom(screenW: Float, screenH: Float, preview: ImageBitmap?, kept: Float, forehead: Float, aside: Float): Float {
    val ratio = preview?.let { it.width.toFloat() / it.height } ?: (3f / 4f)
    // The picture's shape only matters here, so a 1000-pixel-wide screen of that shape stands in.
    return portraitPictureBottomDp(
        screenW - 2 * aside, screenH, PORTRAIT_MENU_STRIP_DP + forehead, 1000, (1000 / ratio).roundToInt(), Scaling.Fit, 0, 1f, kept,
    )
}

/** The room the portrait editor keeps under the game, worked out like the game does ([portraitRoomToKeepDp]). */
private fun portraitPreviewRoom(layout: KeypadLayout, screenW: Float, screenH: Float, preview: ImageBitmap?, forehead: Float, aside: Float): Float {
    val ratio = preview?.let { it.width.toFloat() / it.height } ?: (3f / 4f)
    return layout.portraitRoomToKeepDp(
        screenW - 2 * aside, screenH, PORTRAIT_MENU_STRIP_DP + forehead, 1000, (1000 / ratio).roundToInt(), Scaling.Fit, 0, 1f,
        stackBoth = forehead > 0f,
    )
}
