package com.rkexus.ninekey.ui.game

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.Filter
import com.rkexus.ninekey.bridge.game.GameSession
import com.rkexus.ninekey.bridge.game.KeypadEditMode
import com.rkexus.ninekey.ui.components.GameArt
import com.rkexus.ninekey.ui.gamesettings.GameSettingsSheet
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MENU_TIP_MS = 3_000L

/**
 * Everything NineKey draws over a running game (designs 09–11, 13). Draws nothing over most of
 * the screen while playing, so touches reach the game and its keypad.
 */
@Composable
fun GameOverlay(
    session: GameSession,
    showMenuTip: Boolean,
    onMenuTipShown: () -> Unit,
    viewModel: GameOverlayViewModel = hiltViewModel<GameOverlayViewModel, GameOverlayViewModel.Factory>(
        key = "overlay:${session.key}",
        creationCallback = { it.create(session.key) },
    ),
) {
    val gameStarted by session.started.collectAsStateWithLifecycle()
    // Games usually show their first screen within a second; on the first launch the Starting
    // screen stays a little longer so its one-time tip can be read.
    var tipRead by rememberSaveable { mutableStateOf(!showMenuTip) }
    LaunchedEffect(Unit) {
        if (!tipRead) {
            delay(MENU_TIP_MS)
            tipRead = true
            onMenuTipShown()
        }
    }
    val started = gameStarted && tipRead
    val paused by session.paused.collectAsStateWithLifecycle()
    val keypadEdit by session.keypadEdit.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val safe = WindowInsets.safeDrawing

    Box(Modifier.fillMaxSize()) {
        if (started && !paused && keypadEdit == null) {
            MenuButton(
                compact = landscape,
                onClick = session::pause,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(safe.only(WindowInsetsSides.Top + WindowInsetsSides.End))
                    .padding(top = 12.dp, end = 12.dp),
            )
        }

        keypadEdit?.let { mode ->
            KeypadEditBar(
                mode = mode,
                onMode = session::editKeypad,
                onDone = session::finishKeypadEdit,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(top = 12.dp),
            )
        }

        AnimatedVisibility(visible = paused, enter = fadeIn(), exit = fadeOut()) {
            // Dims the held game; tapping it resumes.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "Resume",
                        onClick = session::resume,
                    ),
            )
        }

        AnimatedVisibility(
            visible = paused,
            enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it } + fadeIn(),
            exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(safe.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
        ) {
            // Read once per opening: the clock is stopped while paused.
            val playedMs = remember { session.playedMs() }
            PausedSheet(
                title = session.title,
                iconPath = session.iconPath,
                playedMs = playedMs,
                smooth = settings?.let { it.filter != Filter.None },
                hasKeypad = session.hasKeypad,
                onResume = session::resume,
                onSmooth = viewModel::setSmooth,
                onScreenshot = {
                    scope.launch {
                        val saved = session.takeScreenshot()
                        snackbar.showSnackbar(if (saved) "Screenshot saved to Pictures/NineKey" else "Couldn’t save the screenshot")
                    }
                },
                onEditKeypad = { session.editKeypad(KeypadEditMode.Move) },
                onGameSettings = { showSettings = true },
                onExit = session::exit,
                modifier = Modifier.widthIn(max = 480.dp).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            )
        }

        AnimatedVisibility(visible = !started, enter = fadeIn(), exit = fadeOut()) {
            StartingScreen(title = session.title, iconPath = session.iconPath, showTip = showMenuTip)
        }

        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        )
    }

    if (showSettings) {
        GameSettingsSheet(key = session.key, title = session.title, onDismiss = { showSettings = false })
    }
}

/** Design 10: "⏸ Menu" pill; landscape (design 13) uses the round pause button. */
@Composable
private fun MenuButton(compact: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .height(36.dp)
            .semantics { contentDescription = "Menu: pause the game" },
    ) {
        Row(
            Modifier.padding(horizontal = if (compact) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(NineKeyIcons.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
            if (!compact) Text("Menu", style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp))
        }
    }
}

/** Design 11. */
@Composable
private fun PausedSheet(
    title: String,
    iconPath: String?,
    playedMs: Long,
    smooth: Boolean?,
    hasKeypad: Boolean,
    onResume: () -> Unit,
    onSmooth: (Boolean) -> Unit,
    onScreenshot: () -> Unit,
    onEditKeypad: () -> Unit,
    onGameSettings: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.semantics { contentDescription = "Paused" },
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GameArt(iconPath, RoundedCornerShape(14.dp), Modifier.size(48.dp), iconFraction = 0.6f)
                Column(Modifier.weight(1f)) {
                    Text("Paused", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "$title · ${sessionTime(playedMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Button(
                onClick = onResume,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().height(72.dp),
            ) {
                Icon(NineKeyIcons.Play, contentDescription = null, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Text("Resume", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickToggle(
                    icon = NineKeyIcons.Grid,
                    label = "Smooth",
                    checked = smooth == true,
                    enabled = smooth != null,
                    onCheckedChange = onSmooth,
                    modifier = Modifier.weight(1f),
                )
                QuickAction(NineKeyIcons.FastForward, "Fast", note = "Soon", onClick = null, modifier = Modifier.weight(1f))
                QuickAction(NineKeyIcons.Mute, "Mute", note = "Soon", onClick = null, modifier = Modifier.weight(1f))
                QuickAction(NineKeyIcons.Camera, "Screenshot", onClick = onScreenshot, modifier = Modifier.weight(1f))
            }

            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    MenuRow(NineKeyIcons.Keypad, "Edit keypad", enabled = hasKeypad, onClick = onEditKeypad)
                    MenuRow(NineKeyIcons.Filter, "Game settings", onClick = onGameSettings)
                    MenuRow(
                        NineKeyIcons.Exit,
                        "Exit game",
                        subtitle = "Progress the game saved itself is kept",
                        color = MaterialTheme.colorScheme.error,
                        onClick = onExit,
                    )
                }
            }
        }
    }
}

private fun sessionTime(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        minutes < 1 -> "under a minute this session"
        minutes < 60 -> "$minutes min this session"
        else -> "${minutes / 60} h ${minutes % 60} min this session"
    }
}

/** Quick switch: the checked one turns Backlight and rounds its corners (16 → 24dp). */
@Composable
private fun QuickToggle(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    ToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        shapes = ToggleButtonShapes(
            shape = RoundedCornerShape(16.dp),
            pressedShape = RoundedCornerShape(12.dp),
            checkedShape = RoundedCornerShape(24.dp),
        ),
        colors = ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        contentPadding = PaddingValues(4.dp),
        modifier = modifier.height(72.dp),
    ) {
        QuickContent(icon, label, note = null)
    }
}

/** Quick action button; [onClick] null shows it greyed out with its [note] (e.g. "Soon"). */
@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    val color = MaterialTheme.colorScheme.surfaceContainerHighest
    val content: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) { QuickContent(icon, label, note) }
    }
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = color, modifier = modifier.height(72.dp), content = content)
    } else {
        Surface(
            shape = shape,
            color = color,
            modifier = modifier
                .height(72.dp)
                .semantics { contentDescription = "$label, ${note ?: "unavailable"}" },
        ) {
            Box(Modifier.alpha(0.45f), contentAlignment = Alignment.Center) { QuickContent(icon, label, note) }
        }
    }
}

@Composable
private fun QuickContent(icon: ImageVector, label: String, note: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
        if (note != null) {
            Text(note, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp))
        }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (color == MaterialTheme.colorScheme.onSurface) MaterialTheme.colorScheme.onSurfaceVariant else color,
            modifier = Modifier.size(22.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = color)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(
            NineKeyIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Keypad editing (the core's own edit modes until NineKey's keypad editor, design 12, exists):
 * Move / Resize as a connected button group, and Done.
 */
@Composable
private fun KeypadEditBar(
    mode: KeypadEditMode,
    onMode: (KeypadEditMode) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (mode == KeypadEditMode.Move) "Drag keys to move them" else "Drag to resize the keys",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                    KeypadEditMode.entries.forEachIndexed { i, m ->
                        ToggleButton(
                            checked = m == mode,
                            onCheckedChange = { onMode(m) },
                            shapes = if (i == 0) {
                                ButtonGroupDefaults.connectedLeadingButtonShapes()
                            } else {
                                ButtonGroupDefaults.connectedTrailingButtonShapes()
                            },
                            colors = ToggleButtonDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                // Pale, so the chosen mode stands apart from Done (Backlight).
                                checkedContainerColor = MaterialTheme.colorScheme.secondary,
                                checkedContentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier.height(48.dp).semantics { role = Role.RadioButton },
                        ) {
                            Icon(
                                if (m == KeypadEditMode.Move) NineKeyIcons.Move else NineKeyIcons.Resize,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(m.name, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = onDone,
                    colors = ButtonDefaults.buttonColors(),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(NineKeyIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Done", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/** Design 09: shown until the game draws its first screen. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StartingScreen(title: String, iconPath: String?, showTip: Boolean) {
    // A Surface sets the content colour and keeps touches from reaching the game underneath.
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                GameArt(iconPath, RoundedCornerShape(36.dp), Modifier.size(120.dp), iconFraction = 0.5f)
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                LoadingIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
                Text(
                    "Starting the game",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showTip) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = 480.dp)
                        .padding(start = 24.dp, end = 24.dp, bottom = 40.dp),
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(NineKeyIcons.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Text(
                            "Tip: tap Menu at the top right to pause, take screenshots or edit the keypad.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
