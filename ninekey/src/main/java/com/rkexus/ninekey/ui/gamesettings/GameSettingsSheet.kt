package com.rkexus.ninekey.ui.gamesettings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.Filter
import com.rkexus.ninekey.bridge.GameSettings
import com.rkexus.ninekey.bridge.AiModelItem
import com.rkexus.ninekey.bridge.AiModelState
import com.rkexus.ninekey.bridge.HdGraphics
import com.rkexus.ninekey.bridge.PhoneSkin
import com.rkexus.ninekey.ui.skin.PhoneSkinSwatch
import com.rkexus.ninekey.ui.firstStartHint
import com.rkexus.ninekey.bridge.Preset
import com.rkexus.ninekey.bridge.Scaling
import com.rkexus.ninekey.bridge.ScreenSize
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import com.rkexus.ninekey.ui.theme.NineKeyOverline
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Design 07: one game's settings in a bottom sheet. Changes save as they are made. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameSettingsSheet(
    key: String,
    title: String,
    onDismiss: () -> Unit,
    viewModel: GameSettingsViewModel = hiltViewModel<GameSettingsViewModel, GameSettingsViewModel.Factory>(
        key = "settings:$key",
        creationCallback = { it.create(key) },
    ),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val aiModels by viewModel.aiModels.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        val s = settings
        if (s == null) {
            Spacer(Modifier.height(400.dp))
        } else {
            GameSettingsContent(
                title = title,
                settings = s,
                aiModels = aiModels,
                onClose = close,
                onPreset = viewModel::applyPreset,
                onScaling = viewModel::setScaling,
                onScreenSize = viewModel::setScreenSize,
                onFilter = viewModel::setFilter,
                onVibration = viewModel::setVibration,
                onShowFrameRate = viewModel::setShowFrameRate,
                onInternet = viewModel::setInternet,
                onHdGraphics = viewModel::setHdGraphics,
                onPhoneSkin = viewModel::setPhoneSkin,
                onReset = viewModel::reset,
            )
        }
    }
}

private enum class Page { Main, Filter, Scaling, Size, Hd, Skin }

@Composable
fun GameSettingsContent(
    title: String,
    settings: GameSettings,
    aiModels: List<AiModelItem>,
    onClose: () -> Unit,
    onPreset: (Preset) -> Unit,
    onScaling: (Scaling) -> Unit,
    onScreenSize: (ScreenSize) -> Unit,
    onFilter: (Filter) -> Unit,
    onVibration: (Boolean) -> Unit,
    onShowFrameRate: (Boolean) -> Unit,
    onInternet: (Boolean) -> Unit,
    onHdGraphics: (HdGraphics) -> Unit,
    onPhoneSkin: (PhoneSkin) -> Unit,
    onReset: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(Page.Main) }
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val forward = targetState != Page.Main
            (slideInHorizontally { if (forward) it / 4 else -it / 4 } + fadeIn()) togetherWith
                (slideOutHorizontally { if (forward) -it / 4 else it / 4 } + fadeOut())
        },
        label = "settings page",
    ) { current ->
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (current) {
                Page.Main -> MainPage(
                    title, settings, aiModels, onClose, onPreset,
                    onOpenFilter = { page = Page.Filter },
                    onOpenScaling = { page = Page.Scaling },
                    onOpenSize = { page = Page.Size },
                    onVibration = onVibration,
                    onShowFrameRate = onShowFrameRate,
                    onInternet = onInternet,
                    onOpenHd = { page = Page.Hd },
                    onOpenSkin = { page = Page.Skin },
                    onReset = onReset,
                )
                Page.Filter -> ChoicePage(
                    title = "Screen filter",
                    options = listOf(
                        Choice("None", "Crisp, square pixels") to Filter.None,
                        Choice("Smoothing", "Soft, slightly blurry edges") to Filter.Smoothing,
                        Choice(
                            "xBR",
                            if (settings.xbrAvailable) "Rounds off jagged edges and keeps the picture sharp"
                            else "Needs the OpenGL graphics mode, which this game doesn’t use",
                            enabled = settings.xbrAvailable,
                        ) to Filter.Xbr,
                        Choice(
                            "ScaleFX",
                            if (settings.xbrAvailable) "Smooth edges made only of the game’s own colours"
                            else "Needs the OpenGL graphics mode, which this game doesn’t use",
                            enabled = settings.xbrAvailable,
                        ) to Filter.ScaleFx,
                        Choice(
                            "LCD",
                            if (settings.xbrAvailable) "A thin grid between the pixels, like a small handset display"
                            else "Needs the OpenGL graphics mode, which this game doesn’t use",
                            enabled = settings.xbrAvailable,
                        ) to Filter.Lcd,
                        Choice(
                            "CRT",
                            if (settings.xbrAvailable) "Bright scanlines with dark gaps, like a tube screen"
                            else "Needs the OpenGL graphics mode, which this game doesn’t use",
                            enabled = settings.xbrAvailable,
                        ) to Filter.Crt,
                    ),
                    selected = settings.filter,
                    onBack = { page = Page.Main },
                    onSelect = { onFilter(it); page = Page.Main },
                )
                Page.Scaling -> ChoicePage(
                    title = "Scaling",
                    options = listOf(
                        Choice("Fit to screen", "As big as fits, keeping the shape") to Scaling.Fit,
                        Choice(
                            "Whole-number scale (${settings.wholeScale}×)",
                            "Every pixel the same size; may leave thin borders",
                        ) to Scaling.WholeNumber,
                        Choice("Stretch to fill", "Fills the screen; the picture may look squashed") to Scaling.Stretch,
                        Choice("Original size", "The game’s own pixels, no scaling") to Scaling.OriginalSize,
                    ),
                    selected = settings.scaling,
                    onBack = { page = Page.Main },
                    onSelect = { onScaling(it); page = Page.Main },
                )
                Page.Size -> ChoicePage(
                    title = "Screen size",
                    options = settings.screenSizes.map { size ->
                        Choice(
                            size.label,
                            when {
                                size.landscape -> "Wide: the game turns to landscape"
                                size.width == 240 && size.height == 320 -> "The usual size for old games"
                                size.width == size.height -> "Square"
                                else -> "Tall"
                            },
                        ) to size
                    },
                    selected = settings.screenSize,
                    onBack = { page = Page.Main },
                    onSelect = { onScreenSize(it); page = Page.Main },
                    footnote = "Pick the size the game was made for. The picture is fitted to your screen again. Changes apply the next time the game starts.",
                )
                Page.Hd -> ChoicePage(
                    title = "HD graphics",
                    options = listOf(
                        Choice("Off", "The game’s own art") to HdGraphics.Off,
                        Choice("Pixel-art HD", "Smoother edges, keeping the game’s own colours") to HdGraphics.PixelArt,
                        Choice("AI HD", "Smooth, redrawn art. The first start takes a little longer") to HdGraphics.Ai,
                    ) + aiModels.map { item ->
                        val ready = item.state is AiModelState.Ready
                        Choice(
                            item.model.name,
                            if (ready) {
                                "${item.model.description}. ${item.model.speed.firstStartHint()}"
                            } else {
                                "${item.model.description}. Download it first in Settings › Storage"
                            },
                            enabled = ready,
                        ) to (HdGraphics.AiModelChoice(item.model.id) as HdGraphics)
                    },
                    selected = settings.hdGraphics,
                    onBack = { page = Page.Main },
                    onSelect = { onHdGraphics(it); page = Page.Main },
                    footnote = "Changes apply the next time the game starts. More AI models can be downloaded in Settings › Storage.",
                )
                Page.Skin -> ChoicePage(
                    title = "Phone skin",
                    options = PhoneSkin.entries.map { skin ->
                        Choice(
                            skin.label,
                            if (skin.isOn) "${skin.label.lowercase().let { if (it.first() in "aeiou") "An" else "A" }} ${skin.label.lowercase()} handset around the game" else "Just the game and the NineKey keypad",
                            trailing = { PhoneSkinSwatch(skin) },
                        ) to skin
                    },
                    selected = settings.phoneSkin,
                    onBack = { page = Page.Main },
                    onSelect = { onPhoneSkin(it); page = Page.Main },
                    footnote = "It needs a picture that isn’t stretched, and changes at once.",
                )
            }
        }
    }
}

@Composable
private fun MainPage(
    title: String,
    settings: GameSettings,
    aiModels: List<AiModelItem>,
    onClose: () -> Unit,
    onPreset: (Preset) -> Unit,
    onOpenFilter: () -> Unit,
    onOpenScaling: () -> Unit,
    onOpenSize: () -> Unit,
    onVibration: (Boolean) -> Unit,
    onShowFrameRate: (Boolean) -> Unit,
    onInternet: (Boolean) -> Unit,
    onOpenHd: () -> Unit,
    onOpenSkin: () -> Unit,
    onReset: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$title settings",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onClose) { Icon(NineKeyIcons.Close, contentDescription = "Close") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        LivePreview(settings, Modifier.width(105.dp).height(140.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Live preview".uppercase(), style = NineKeyOverline, color = MaterialTheme.colorScheme.primary)
            Text(
                presetDescription(settings),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    PresetGroup(settings.preset, onPreset)
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(vertical = 4.dp)) {
            SettingRow(NineKeyIcons.Grid, "Screen filter", filterLabel(settings), onClick = onOpenFilter)
            SettingRow(NineKeyIcons.Screen, "Scaling", scalingLabel(settings), onClick = onOpenScaling)
            SettingRow(NineKeyIcons.Resize, "Screen size", settings.screenSize.label, onClick = onOpenSize)
            SettingRow(NineKeyIcons.Sparkle, "HD graphics", hdLabel(settings.hdGraphics, aiModels), onClick = onOpenHd)
            SettingRow(NineKeyIcons.Phone, "Phone skin", settings.phoneSkin.label, onClick = onOpenSkin)
            SettingRow(NineKeyIcons.Music, "Music", "Coming soon", onClick = null)
            SwitchRow(NineKeyIcons.Vibration, "Vibration", "Short buzz on key press", settings.vibration, onVibration)
            SwitchRow(NineKeyIcons.Gauge, "Show frame rate", "Frames per second, top left", settings.showFrameRate, onShowFrameRate)
            SwitchRow(
                NineKeyIcons.Globe, "Internet access",
                if (settings.internet) "On: this game can go online" else "Off: this game can’t go online",
                settings.internet, onInternet,
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onReset, modifier = Modifier.height(56.dp)) {
            Icon(NineKeyIcons.Undo, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("Reset", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = onClose, shape = CircleShape, modifier = Modifier.width(150.dp).height(56.dp)) {
            Text("Done", style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun presetDescription(s: GameSettings): String = when (s.preset) {
    Preset.Auto -> if (s.autoPicks == Preset.Sharp) {
        "Auto picks Sharp for this game on this phone: crisp pixels at ${s.wholeScale}×."
    } else {
        "Auto picks Smooth for this game on this phone: it fills the screen with soft, clean edges."
    }
    Preset.Sharp -> "Sharp shows crisp pixels at ${s.wholeScale}×. There may be thin borders."
    Preset.Smooth -> if (s.filter == Filter.Xbr) {
        "Smooth uses the xBR filter at ${scaleLabel(s.fitScale)} for soft, clean edges."
    } else {
        "Smooth fills the screen and softens the edges of the pixels."
    }
    Preset.Original -> "Original fills the screen with the game’s own pixels, no smoothing."
    Preset.Custom -> if (s.compatibilityMode) {
        "Compatibility mode: safe settings for a game that couldn’t start. Pick a preset, or Reset, to turn it off."
    } else {
        "Your own mix of settings. Pick a preset, or Reset to go back to your default preset."
    }
}

private fun filterLabel(s: GameSettings): String = when (s.filter) {
    Filter.None -> "None"
    Filter.Smoothing -> "Smoothing"
    Filter.Xbr -> "xBR ${scaleLabel(s.shownScale())}"
    Filter.ScaleFx -> "ScaleFX"
    Filter.Lcd -> "LCD"
    Filter.Crt -> "CRT"
}

/** How big each game pixel is on screen with the current scaling. */
private fun GameSettings.shownScale(): Float = when (scaling) {
    Scaling.WholeNumber -> wholeScale.toFloat()
    Scaling.OriginalSize -> 1f
    Scaling.Fit, Scaling.Stretch -> fitScale
}

/** 3.0 → "3×", 4.5 → "4.5×". */
private fun scaleLabel(scale: Float): String {
    val tenths = (scale * 10).roundToInt()
    return if (tenths % 10 == 0) "${tenths / 10}×" else "${tenths / 10}.${tenths % 10}×"
}

private fun hdLabel(hd: HdGraphics, aiModels: List<AiModelItem>): String = when (hd) {
    HdGraphics.Off -> "Off"
    HdGraphics.PixelArt -> "Pixel-art HD"
    HdGraphics.Ai -> "AI HD"
    // A deleted model: games use AI HD until it is downloaded again.
    is HdGraphics.AiModelChoice -> aiModels.firstOrNull { it.model.id == hd.id }
        ?.takeIf { it.state is AiModelState.Ready }?.model?.name ?: "AI HD (model not downloaded)"
}

private fun scalingLabel(s: GameSettings): String = when (s.scaling) {
    Scaling.Fit -> "Fit to screen"
    Scaling.WholeNumber -> "Whole-number scale (${s.wholeScale}×)"
    Scaling.Stretch -> "Stretch to fill"
    Scaling.OriginalSize -> "Original size"
}

/**
 * The sample art drawn the way the game will be: its size on the phone's screen relative to a
 * fitted picture, and sharp or smoothed pixels.
 */
@Composable
private fun LivePreview(settings: GameSettings, modifier: Modifier = Modifier) {
    val art = remember { previewArt() }
    // xBR (4×) and ScaleFX (3×) are worked out once on a background thread; the preview then scales that.
    val xbrArt by produceState<ImageBitmap?>(null, art) {
        value = withContext(Dispatchers.Default) { xbrUpscale(art, XBR_PREVIEW_SCALE) }
    }
    val scaleFxArt by produceState<ImageBitmap?>(null, art) {
        value = withContext(Dispatchers.Default) { scaleFxUpscale(art) }
    }
    val fraction = when (settings.scaling) {
        Scaling.Fit, Scaling.Stretch -> 1f
        Scaling.WholeNumber -> (settings.wholeScale / settings.fitScale).coerceAtMost(1f)
        Scaling.OriginalSize -> (1f / settings.fitScale).coerceAtMost(1f)
    }
    val scale by animateFloatAsState(fraction, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "preview scale")
    val xbr = xbrArt
    val scaleFx = scaleFxArt
    val (image, quality) = when {
        settings.filter == Filter.Xbr && xbr != null -> xbr to FilterQuality.Low
        settings.filter == Filter.ScaleFx && scaleFx != null -> scaleFx to FilterQuality.Low
        settings.filter == Filter.None || settings.filter == Filter.Lcd || settings.filter == Filter.Crt -> art to FilterQuality.None
        else -> art to FilterQuality.Low
    }
    Box(modifier.clip(RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(PreviewBackground)
            drawArt(image, scale, quality)
            if (settings.filter == Filter.Lcd || settings.filter == Filter.Crt) {
                drawScreenLook(settings.filter, art, scale)
            }
        }
    }
}

private fun DrawScope.drawArt(art: ImageBitmap, fraction: Float, quality: FilterQuality) {
    val w = (size.width * fraction).roundToInt()
    val h = (size.height * fraction).roundToInt()
    drawImage(
        art,
        dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), 0),
        dstSize = IntSize(w, h),
        filterQuality = quality,
    )
}

/** The LCD grid or CRT scanlines over the preview picture, one cell per game pixel. */
private fun DrawScope.drawScreenLook(filter: Filter, art: ImageBitmap, fraction: Float) {
    val w = size.width * fraction
    val h = size.height * fraction
    val left = (size.width - w) / 2
    val cellW = w / art.width
    val cellH = h / art.height
    val line = Color.Black.copy(alpha = 0.35f)
    if (cellH < 2f) return
    val thickness = (cellH * 0.3f).coerceIn(1f, 3f)
    for (row in 0..art.height) {
        val y = row * cellH
        if (filter == Filter.Crt) {
            // Dark gap between the rows, brighter in the middle of each row.
            drawRect(line, Offset(left, y - cellH * 0.25f), Size(w, cellH * 0.5f))
        } else {
            drawRect(line, Offset(left, y - thickness / 2), Size(w, thickness))
        }
    }
    if (filter == Filter.Lcd) {
        for (column in 0..art.width) {
            drawRect(line, Offset(left + column * cellW - thickness / 2, 0f), Size(thickness, h))
        }
    }
}

private val PreviewBackground = Color(0xFF05100B)

/** Design 07: a connected button group; the chosen preset grows and gets a tick. */
@Composable
private fun PresetGroup(selected: Preset, onSelect: (Preset) -> Unit) {
    val presets = listOf(Preset.Auto, Preset.Sharp, Preset.Smooth, Preset.Original)
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        presets.forEachIndexed { i, preset ->
            val checked = preset == selected
            val weight by animateFloatAsState(if (checked) 1.3f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "weight")
            ToggleButton(
                checked = checked,
                onCheckedChange = { onSelect(preset) },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    presets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.weight(weight).height(48.dp).semantics { role = Role.RadioButton },
            ) {
                if (checked) {
                    Icon(NineKeyIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    preset.name,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    // Large font sizes: shrink to fit rather than cut "Original" off.
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize),
                )
            }
        }
    }
}

/** A row in the settings card; [onClick] null shows it greyed out (not built yet). */
@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier.alpha(DISABLED_ALPHA))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClick != null) {
            Icon(NineKeyIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = on,
            onCheckedChange = null,
            // The default tick colour matches the dark thumb; the design draws it in Backlight.
            colors = SwitchDefaults.colors(checkedIconColor = MaterialTheme.colorScheme.primary),
            thumbContent = if (on) {
                { Icon(NineKeyIcons.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
            } else {
                null
            },
        )
    }
}

private data class Choice(
    val title: String,
    val subtitle: String,
    val enabled: Boolean = true,
    /** A small picture at the end of the row. */
    val trailing: (@Composable () -> Unit)? = null,
)

private const val XBR_PREVIEW_SCALE = 4

@Composable
private fun <T> ChoicePage(
    title: String,
    options: List<Pair<Choice, T>>,
    selected: T,
    onBack: () -> Unit,
    onSelect: (T) -> Unit,
    footnote: String? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(NineKeyIcons.Back, contentDescription = "Back to settings") }
        Spacer(Modifier.width(4.dp))
        Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp))
    }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(vertical = 4.dp).selectableGroup()) {
            options.forEach { (choice, value) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .selectable(
                            selected = value == selected,
                            enabled = choice.enabled,
                            role = Role.RadioButton,
                            onClick = { onSelect(value) },
                        )
                        .alpha(if (choice.enabled) 1f else DISABLED_ALPHA)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    RadioButton(selected = value == selected, onClick = null)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(choice.title, style = MaterialTheme.typography.bodyLarge)
                        Text(choice.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    choice.trailing?.invoke()
                }
            }
        }
    }
    footnote?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

private const val DISABLED_ALPHA = 0.38f
