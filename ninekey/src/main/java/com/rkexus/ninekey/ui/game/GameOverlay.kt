package com.rkexus.ninekey.ui.game

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.key
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.rkexus.ninekey.bridge.game.FormAction
import com.rkexus.ninekey.bridge.game.GameForm
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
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
import com.rkexus.ninekey.bridge.KeypadOrientation
import com.rkexus.ninekey.bridge.Scaling
import com.rkexus.ninekey.bridge.portraitPictureBottomDp
import com.rkexus.ninekey.bridge.portraitRoomToKeepDp
import com.rkexus.ninekey.bridge.KeysShown
import com.rkexus.ninekey.bridge.game.AiArt
import com.rkexus.ninekey.bridge.game.GameSession
import com.rkexus.ninekey.bridge.game.PORTRAIT_MENU_STRIP_DP
import com.rkexus.ninekey.ui.components.GameArt
import com.rkexus.ninekey.ui.gamesettings.GameSettingsSheet
import com.rkexus.ninekey.bridge.PhoneSkin
import com.rkexus.ninekey.bridge.SKIN_ASIDE_DP
import com.rkexus.ninekey.bridge.SKIN_FOREHEAD_DP
import com.rkexus.ninekey.bridge.SKIN_FRAME_PAD_DP
import com.rkexus.ninekey.bridge.SKIN_LAND_ABOVE_DP
import com.rkexus.ninekey.bridge.SKIN_LAND_BELOW_DP
import com.rkexus.ninekey.bridge.portraitPictureWidthDp
import com.rkexus.ninekey.ui.keypad.Keypad
import com.rkexus.ninekey.ui.keypad.LocalKeypadStyle
import com.rkexus.ninekey.ui.skin.PhoneSkinBody
import com.rkexus.ninekey.ui.skin.SkinArt
import com.rkexus.ninekey.ui.skin.art
import androidx.compose.runtime.CompositionLocalProvider
import com.rkexus.ninekey.ui.keypad.KeypadEditor
import com.rkexus.ninekey.ui.keypad.KeysShownGroup
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MENU_TIP_MS = 3_000L
private const val MENU_BUTTON_HEIGHT_DP = 36
/** Where the phone skin's handset and the picture's window are, in dp from the keypad area's corner. */
private data class SkinFrame(
    val art: SkinArt,
    val bodyTop: Dp,
    val pictureLeft: Dp,
    val pictureRight: Dp,
    val pictureTop: Dp,
    val pictureBottom: Dp,
)

/** Keys sit this far in from the screen's sides and bottom while a phone skin is on, so they are inside the handset. */
private const val SKIN_KEYS_INSET_DP = 14
private const val SKIN_KEYS_BOTTOM_DP = 14
/** A game's sheet leaves at least this much of the screen to its picture. */
private const val SHEET_MAX_FRACTION = 0.8f
private const val BACKDROP_ALPHA = 0.4f

/**
 * Everything NineKey draws over a running game (designs 09–11, 13). Draws nothing over most of
 * the screen while playing, so touches reach the game and its keypad.
 */
@Composable
fun GameOverlay(
    session: GameSession,
    showMenuTip: Boolean,
    onMenuTipShown: () -> Unit,
    registerEditorBack: ((() -> Unit)?) -> Unit,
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
    val editingKeypad by session.editingKeypad.collectAsStateWithLifecycle()
    val keypadUsable by session.keypadUsable.collectAsStateWithLifecycle()
    val aiArt by session.aiArt.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val safe = WindowInsets.safeDrawing
    val orientation = if (landscape) KeypadOrientation.Landscape else KeypadOrientation.Portrait
    val keypad by (if (landscape) viewModel.landscapeKeypad else viewModel.portraitKeypad)
        .collectAsStateWithLifecycle()
    val gameScreen by session.gameScreen.collectAsStateWithLifecycle()
    val muted by session.muted.collectAsStateWithLifecycle()
    val canFastForward by session.canFastForward.collectAsStateWithLifecycle()
    val fastForward by session.fastForward.collectAsStateWithLifecycle()
    val density = LocalDensity.current.density

    // A phone skin (portrait only; a stretched picture would hide it): a handset drawn around
    // the picture, with the keys in its colours. Its forehead is room kept above the picture.
    val skin = settings?.phoneSkin ?: PhoneSkin.Off
    val skinOn = skin.isOn && settings?.scaling != Scaling.Stretch
    val skinArt = if (skinOn) skin.art() else null
    // Portrait: room above (earpiece) and on each side. Landscape: the handset wraps the picture closely.
    val forehead = when {
        !skinOn -> 0f
        landscape -> SKIN_LAND_ABOVE_DP.toFloat()
        else -> SKIN_FOREHEAD_DP.toFloat()
    }
    val aside = if (skinOn && !landscape) SKIN_ASIDE_DP.toFloat() else 0f
    val skinBelow = if (skinOn && landscape) SKIN_LAND_BELOW_DP.toFloat() else 0f
    LaunchedEffect(forehead, aside, skinBelow) { session.keepRoomAroundGame(forehead, aside, skinBelow) }
    val baseStyle = LocalKeypadStyle.current
    var skinFrame by remember { mutableStateOf<SkinFrame?>(null) }

    CompositionLocalProvider(LocalKeypadStyle provides baseStyle.copy(skin = skinArt)) {
    Box(Modifier.fillMaxSize()) {
        // The keypad's area. The keyboard (only up for the game's text boxes) doesn't count, so
        // the room kept under the game doesn't change while a text box is open.
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(safe.exclude(WindowInsets.ime))) {
            // Everything above the picture: the menu strip and the skin's forehead.
            val strip = PORTRAIT_MENU_STRIP_DP.toFloat() + forehead
            // Where the picture starts in the area: under the strip and forehead, or just the forehead in landscape.
            val pictureTop = if (landscape) forehead else strip
            // The width the picture has: the skin's body and frame take [aside] on each side.
            val pictureAreaW = maxWidth.value - 2 * aside
            val scaling = settings?.scaling ?: Scaling.Fit
            // Portrait with only the D-pad or only the number pad in a short window (a pop-up):
            // the game's picture gets smaller so the pad has room under it. Null until known.
            val room = when {
                landscape -> 0f
                else -> {
                    val layout = keypad
                    val screen = gameScreen
                    if (layout == null || screen == null || settings == null) null
                    else layout.portraitRoomToKeepDp(
                        pictureAreaW, maxHeight.value, strip, screen.width, screen.height, scaling, settings?.wholeScale ?: 0, density,
                        fitToRoom = skinOn,
                        stackBoth = skinOn,
                    )
                }
            }
            LaunchedEffect(room) { room?.let(session::keepRoomBelowGame) }
            val frame = if (skinArt != null && started && !editingKeypad) {
                gameScreen?.let { screen ->
                    val wholeScale = settings?.wholeScale ?: 0
                    // Room under the picture: what the pad needs (portrait) or the handset's chin (landscape).
                    val kept = if (landscape) skinBelow else room ?: 0f
                    val bottom = portraitPictureBottomDp(
                        pictureAreaW, maxHeight.value, pictureTop, screen.width, screen.height, scaling, wholeScale, density, kept, fitToRoom = true,
                    )
                    val width = portraitPictureWidthDp(
                        pictureAreaW, maxHeight.value, pictureTop, screen.width, screen.height, scaling, wholeScale, density, kept, fitToRoom = true,
                    )
                    val left = aside + (pictureAreaW - width) / 2
                    SkinFrame(
                        art = skinArt,
                        bodyTop = if (landscape) 6.dp else PORTRAIT_MENU_STRIP_DP.dp,
                        pictureLeft = left.dp,
                        pictureRight = (left + width).dp,
                        pictureTop = pictureTop.dp,
                        pictureBottom = bottom.dp,
                    )
                }
            } else null
            // The game's own screens (sheets) draw the same handset round the dimmed picture.
            SideEffect { if (skinFrame != frame) skinFrame = frame }
            if (keypadUsable) frame?.let { PhoneSkinBody(it.art, it.bodyTop, it.pictureLeft, it.pictureRight, it.pictureTop, it.pictureBottom) }
            if (started && keypadUsable && !editingKeypad) {
                keypad?.let {
                    Keypad(
                        layout = it,
                        onPress = session::pressKey,
                        onRelease = session::releaseKey,
                        // Portrait with only the D-pad or only the number pad: that pad fills the space under the game.
                        fillBelowGame = if (landscape) null else { areaW, areaH ->
                            gameScreen?.let { screen ->
                                if (skinArt != null) {
                                    // The skin's keys sit inset in the body: measure the picture on the whole area,
                                    // and leave the frame's edge under it.
                                    portraitPictureBottomDp(
                                        pictureAreaW, maxHeight.value, strip, screen.width, screen.height,
                                        scaling, settings?.wholeScale ?: 0, density, keptDp = room ?: 0f, fitToRoom = true,
                                    ) + SKIN_FRAME_PAD_DP
                                } else {
                                    portraitPictureBottomDp(
                                        areaW, areaH, strip, screen.width, screen.height,
                                        scaling, settings?.wholeScale ?: 0, density, keptDp = room ?: 0f,
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (skinArt != null) Modifier.padding(start = SKIN_KEYS_INSET_DP.dp, end = SKIN_KEYS_INSET_DP.dp, bottom = SKIN_KEYS_BOTTOM_DP.dp) else Modifier),
                    )
                }
            }
        }

        if (started) {
            // The game's own lists, forms, text boxes and alerts, as a NineKey sheet.
            val form by session.form.collectAsStateWithLifecycle()
            val backdrop by session.formBackdrop.collectAsStateWithLifecycle()
            GameFormLayer(
                form = form,
                backdrop = backdrop,
                skin = skinFrame,
                gameTitle = session.title,
                pictureTop = if (landscape) forehead.dp else (PORTRAIT_MENU_STRIP_DP + forehead).dp,
                onAction = session::formAction,
            )
        }

        val screenshot: () -> Unit = {
            scope.launch {
                val saved = session.takeScreenshot()
                snackbar.showSnackbar(if (saved) "Screenshot saved to Pictures/NineKey" else "Couldn’t save the screenshot")
            }
        }

        if (started && !paused && !editingKeypad) {
            val making = aiArt as? AiArt.Making
            if (landscape) {
                // Design 13: the round pause button in the corner, beside the game.
                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(safe.only(WindowInsetsSides.Top + WindowInsetsSides.End))
                        .padding(top = 12.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (making != null) AiArtChip(making.percent, making.minutesLeft)
                    if (fastForward) FastChip(onClick = { session.setFastForward(false) })
                    MenuButton(compact = true, onClick = session::pause)
                }
            } else {
                // Design 10: in the strip the bridge keeps above the game, so nothing covers it.
                TopStrip(
                    title = session.title,
                    aiArt = making,
                    fastForward = fastForward,
                    onNormalSpeed = { session.setFastForward(false) },
                    onScreenshot = screenshot,
                    onMenu = session::pause,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
                )
            }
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
                fast = if (canFastForward) fastForward else null,
                muted = muted,
                keysShown = keypad?.shown,
                onResume = session::resume,
                onSmooth = viewModel::setSmooth,
                onFast = session::setFastForward,
                onMuted = session::setMuted,
                onKeysShown = { viewModel.setKeysShown(orientation, it) },
                onScreenshot = screenshot,
                onEditKeypad = session::openKeypadEditor,
                onGameSettings = { showSettings = true },
                onExit = session::exit,
                modifier = Modifier.widthIn(max = 480.dp).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            )
        }

        if (editingKeypad) {
            // The game's screen as it was, for the editor's preview (the game is held meanwhile).
            var preview by remember { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(Unit) { preview = session.snapshot()?.asImageBitmap() }
            KeypadEditor(
                gameKey = session.key,
                iconPath = session.iconPath,
                preview = preview,
                onClose = session::closeKeypadEditor,
                registerBack = registerEditorBack,
            )
        }

        // Always opens on the Starting screen, the one the app was showing while this process
        // loaded, and fades it out once the game runs: no cut even when the game is quick.
        val starting = remember { MutableTransitionState(true) }
        starting.targetState = !started
        AnimatedVisibility(visibleState = starting, enter = fadeIn(), exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec())) {
            StartingScreen(title = session.title, iconPath = session.iconPath, showTip = showMenuTip)
        }

        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        )
    }
    }

    // AI HD was chosen but this phone's GPU can't run it: say so once the game shows.
    var aiErrorShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(started, aiArt) {
        if (started && aiArt == AiArt.Unavailable && !aiErrorShown) {
            aiErrorShown = true
            snackbar.showSnackbar(
                "AI HD can’t run on this phone’s graphics chip, so this game uses Pixel-art HD",
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
        }
    }

    // The game tried to go online with its internet switch off: say so once.
    val internetBlocked by session.internetBlocked.collectAsStateWithLifecycle()
    var internetNoticeShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(internetBlocked) {
        if (internetBlocked && !internetNoticeShown) {
            internetNoticeShown = true
            val result = snackbar.showSnackbar(
                "This game tried to go online. Internet is off for it.",
                actionLabel = "Settings",
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) showSettings = true
        }
    }

    if (showSettings) {
        GameSettingsSheet(key = session.key, title = session.title, onDismiss = { showSettings = false })
    }
}

/**
 * The strip above a portrait game: the game's name, a quick screenshot button and the Menu pill
 * (design 10, with the buttons' space above and below cut to keep the game clear of the keypad).
 */
@Composable
private fun TopStrip(
    title: String,
    aiArt: AiArt.Making?,
    fastForward: Boolean,
    onNormalSpeed: () -> Unit,
    onScreenshot: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(PORTRAIT_MENU_STRIP_DP.dp)
            .padding(start = 16.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (aiArt != null) AiArtChip(aiArt.percent, aiArt.minutesLeft)
        if (fastForward) FastChip(onClick = onNormalSpeed)
        Surface(
            onClick = onScreenshot,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .size(MENU_BUTTON_HEIGHT_DP.dp)
                .semantics { contentDescription = "Take a screenshot" },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(NineKeyIcons.Camera, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        MenuButton(compact = false, onClick = onMenu)
    }
}

/** Fast-forward is on: the game runs at twice its speed. Tapping goes back to normal speed. */
@Composable
private fun FastChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier
            .height(MENU_BUTTON_HEIGHT_DP.dp)
            .semantics { contentDescription = "Fast-forward on. Tap for normal speed" },
    ) {
        Row(
            Modifier.padding(start = 8.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(NineKeyIcons.FastForward, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("2×", style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        }
    }
}

/**
 * AI HD at work: the game's art is being redrawn ([percent] of what it has loaded so far). Shown
 * on a game's first start with AI HD; the art sharpens as it's ready.
 */
@Composable
private fun AiArtChip(percent: Int, minutesLeft: Int?, modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier
            .height(MENU_BUTTON_HEIGHT_DP.dp)
            .semantics {
                contentDescription = "Making AI art, $percent percent" +
                    (minutesLeft?.let { ", about $it minutes left" } ?: "")
            },
    ) {
        Row(
            Modifier.padding(start = 8.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CircularWavyProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.24f),
            )
            Text(if (minutesLeft == null) "AI art $percent%" else "$percent% · $minutesLeft min", style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp), maxLines = 1)
        }
    }
}

/**
 * Covers the core's old-style screen: the game's last picture, dimmed, above NineKey's sheet for
 * the game's [form]. Tapping the picture closes an alert that only has OK.
 */
@Composable
private fun GameFormLayer(
    form: GameForm?,
    backdrop: Bitmap?,
    skin: SkinFrame?,
    gameTitle: String,
    pictureTop: Dp,
    onAction: (FormAction) -> Unit,
) {
    // The last screen stays drawn while the sheet leaves.
    var shown by remember { mutableStateOf(form) }
    if (form != null) shown = form
    AnimatedVisibility(visible = form != null, enter = fadeIn(), exit = fadeOut()) {
        val current = shown ?: return@AnimatedVisibility
        val safe = WindowInsets.safeDrawing
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { current.dismissCommand?.let { onAction(FormAction.RunCommand(it)) } },
                ),
        ) {
            val sheetMax = maxHeight * SHEET_MAX_FRACTION
            if (skin != null) {
                // The phone skin stays: the handset with the dimmed picture in its window, as
                // laid out under the game (same insets as the keypad's area).
                Box(Modifier.fillMaxSize().windowInsetsPadding(safe.exclude(WindowInsets.ime))) {
                    PhoneSkinBody(skin.art, skin.bodyTop, skin.pictureLeft, skin.pictureRight, skin.pictureTop, skin.pictureBottom)
                    backdrop?.let {
                        val picture = remember(it) { it.asImageBitmap() }
                        Image(
                            bitmap = picture,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            alpha = BACKDROP_ALPHA,
                            modifier = Modifier
                                .offset(skin.pictureLeft, skin.pictureTop)
                                .size(skin.pictureRight - skin.pictureLeft, skin.pictureBottom - skin.pictureTop),
                        )
                    }
                }
            }
            Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(top = pictureTop),
                ) {
                    backdrop?.takeIf { skin == null }?.let {
                        val picture = remember(it) { it.asImageBitmap() }
                        Image(
                            bitmap = picture,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            alpha = BACKDROP_ALPHA,
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                        )
                    }
                }
                key(current.id) {
                    GameFormSheet(
                        form = current,
                        gameTitle = gameTitle,
                        onAction = onAction,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .heightIn(max = sheetMax)
                            .animateEnterExit(
                                enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it },
                                exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it },
                            ),
                    )
                }
            }
        }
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
            .height(MENU_BUTTON_HEIGHT_DP.dp)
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
    fast: Boolean?,
    muted: Boolean,
    keysShown: KeysShown?,
    onResume: () -> Unit,
    onSmooth: (Boolean) -> Unit,
    onFast: (Boolean) -> Unit,
    onMuted: (Boolean) -> Unit,
    onKeysShown: (KeysShown) -> Unit,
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
                if (fast != null) {
                    QuickToggle(
                        icon = NineKeyIcons.FastForward,
                        label = "Fast",
                        note = "2×",
                        checked = fast,
                        enabled = true,
                        onCheckedChange = onFast,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    // Imported before fast-forward came in: the game's clock isn't NineKey's.
                    QuickAction(
                        NineKeyIcons.FastForward, "Fast", note = "Re-import", onClick = null,
                        description = "Fast-forward. Import the game again to use it",
                        modifier = Modifier.weight(1f),
                    )
                }
                QuickToggle(
                    icon = NineKeyIcons.Mute,
                    label = "Mute",
                    checked = muted,
                    enabled = true,
                    onCheckedChange = onMuted,
                    modifier = Modifier.weight(1f),
                )
                QuickAction(NineKeyIcons.Camera, "Screenshot", onClick = onScreenshot, modifier = Modifier.weight(1f))
            }

            if (keysShown != null) {
                // Which parts of the keypad show in the orientation being played.
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Keypad",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    KeysShownGroup(keysShown, onKeysShown)
                }
            }

            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    MenuRow(NineKeyIcons.Keypad, "Edit keypad", onClick = onEditKeypad)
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
    note: String? = null,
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
        QuickContent(icon, label, note)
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
    description: String? = null,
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
                .semantics { contentDescription = description ?: "$label, ${note ?: "unavailable"}" },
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

