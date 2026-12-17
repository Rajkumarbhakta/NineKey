package com.rkexus.ninekey.ui.launch

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import com.rkexus.ninekey.bridge.Game
import com.rkexus.ninekey.ui.components.GameArt
import com.rkexus.ninekey.ui.components.rememberGameArtwork
import com.rkexus.ninekey.ui.game.StartingArtCorner
import com.rkexus.ninekey.ui.game.StartingArtIconFraction
import com.rkexus.ninekey.ui.game.StartingScreen
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** The cover a game is started from: where it is on screen and how it's drawn. */
@Immutable
data class LaunchSource(val bounds: Rect, val corner: Dp, val iconFraction: Float)

/** Remembers where a cover is, for [LaunchSource]; put [modifier] on the cover. */
@Stable
class LaunchSourceTracker(private val corner: Dp, private val iconFraction: Float) {
    private var bounds: Rect? = null
    val modifier: Modifier = Modifier.onGloballyPositioned { bounds = it.boundsInRoot() }
    fun source(): LaunchSource? = bounds?.let { LaunchSource(it, corner, iconFraction) }
}

@Composable
fun rememberLaunchSource(corner: Dp, iconFraction: Float) = remember(corner, iconFraction) { LaunchSourceTracker(corner, iconFraction) }

@Immutable
data class GameLaunch(val game: Game, val from: LaunchSource?)

/**
 * Starts games with the plan's launch motion: the cover expands into the Starting screen
 * (design 09) while the game's process loads. The game screen then shows the same Starting
 * screen until the game draws, so the hand-over can't be seen.
 */
@Stable
class GameLauncher(private val start: (Game) -> Unit) {
    var current by mutableStateOf<GameLaunch?>(null)
        private set

    /** [from] null (a home-screen shortcut): the Starting screen fades in instead. */
    fun play(game: Game, from: LaunchSource? = null) {
        if (current != null) return // a second tap while it starts
        current = GameLaunch(game, from)
        start(game)
    }

    /** The game screen covers the app now (or the game didn't start): back to normal. */
    fun finish() {
        current = null
    }
}

val LocalGameLauncher = staticCompositionLocalOf<GameLauncher> { error("No GameLauncher provided") }

/**
 * The launch motion, drawn over the whole app. A container opens from the cover to the full
 * screen while its colour goes from the cover's tile colour to the background; the art travels
 * to its place on the Starting screen; title, indicator and text fade in last.
 */
@Composable
fun GameLaunchOverlay(launch: GameLaunch, onTimeout: () -> Unit) {
    val from = launch.from
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    // 0 = the cover, 1 = the Starting screen. Without a cover the screen just fades in.
    val progress = remember(launch) { Animatable(if (from == null) 1f else 0f) }
    val fade = remember(launch) { Animatable(if (from == null) 0f else 1f) }
    var target by remember(launch) { mutableStateOf<Rect?>(null) }
    LaunchedEffect(launch) {
        if (from == null) {
            fade.animateTo(1f, motion.defaultEffectsSpec())
        } else {
            snapshotFlow { target }.filterNotNull().first()
            progress.animateTo(1f, motion.slowSpatialSpec())
        }
        // The game normally covers the app within a few seconds; if it never does, give the
        // app back rather than leave this on screen.
        delay(LAUNCH_TIMEOUT_MS)
        onTimeout()
    }
    // The game is on its way: Back would only change the screen underneath.
    BackHandler {}

    val art = rememberGameArtwork(launch.game.iconPath)
    val tile = art?.tint?.takeIf { it != Color.Unspecified } ?: scheme.secondaryContainer
    val night = scheme.background
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }) {
        // The container: from the cover's rectangle to the whole screen.
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value.coerceIn(0f, 1f)
            val screen = Rect(Offset.Zero, size)
            val rect = from?.let { lerp(it.bounds, screen, p) } ?: screen
            val corner = from?.let { lerp(it.corner.toPx(), 0f, p) } ?: 0f
            val colour = if (from == null) night else lerp(tile, night, (p / COLOUR_PART).coerceIn(0f, 1f))
            drawRoundRect(colour, rect.topLeft, rect.size, CornerRadius(corner))
        }
        StartingScreen(
            title = launch.game.title,
            iconPath = launch.game.iconPath,
            showTip = false,
            background = Color.Transparent,
            artPlaceholder = Modifier.onGloballyPositioned { target = it.boundsInRoot() },
            contentAlpha = { ((progress.value - CONTENT_FROM) / (1f - CONTENT_FROM)).coerceIn(0f, 1f) },
        )
        // The art, travelling from the cover to its place. Springs may overshoot a little.
        target?.let { to ->
            val p = progress.value
            val start = from?.bounds ?: to
            val corner = with(density) { lerp((from?.corner ?: StartingArtCorner).toPx(), StartingArtCorner.toPx(), p).coerceAtLeast(0f).toDp() }
            GameArt(
                launch.game.iconPath,
                RoundedCornerShape(corner),
                Modifier.layout { measurable, _ ->
                    val r = lerp(start, to, p)
                    val placeable = measurable.measure(
                        Constraints.fixed(r.width.roundToInt().coerceAtLeast(0), r.height.roundToInt().coerceAtLeast(0)),
                    )
                    layout(0, 0) { placeable.place(r.left.roundToInt(), r.top.roundToInt()) }
                },
                iconFraction = lerp(from?.iconFraction ?: StartingArtIconFraction, StartingArtIconFraction, p.coerceIn(0f, 1f)),
            )
        }
    }
}

/** The colour has turned to the background by this point of the motion... */
private const val COLOUR_PART = 0.6f

/** ...and the title, indicator and text start fading in here. */
private const val CONTENT_FROM = 0.55f

private const val LAUNCH_TIMEOUT_MS = 15_000L
