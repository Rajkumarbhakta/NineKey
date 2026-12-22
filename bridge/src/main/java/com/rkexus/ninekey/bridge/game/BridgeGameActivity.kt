package com.rkexus.ninekey.bridge.game

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.rkexus.ninekey.bridge.GameFailure
import com.rkexus.ninekey.bridge.GameFailure.Companion.putInto
import com.rkexus.ninekey.bridge.HdGraphics
import com.rkexus.ninekey.bridge.SCALEFX_SCALE
import com.rkexus.ninekey.bridge.aiModelFile
import com.rkexus.ninekey.bridge.readHdGraphics
import com.rkexus.ninekey.bridge.scaleFxUpscale
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Qualifier
import javax.microedition.lcdui.Canvas
import javax.microedition.lcdui.Displayable
import javax.microedition.lcdui.Image
import javax.microedition.midlet.MIDlet
import javax.microedition.shell.MicroActivity
import javax.microedition.shell.NineKeyMicroActivity
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import kotlinx.coroutines.flow.MutableStateFlow
import ru.playsoftware.j2meloader.config.Config
import ru.playsoftware.j2meloader.util.Constants
import ru.woesss.j2me.jar.Descriptor
import ru.playsoftware.j2meloader.R as CoreR

/**
 * The core's game screen ([MicroActivity], unchanged) with NineKey's hooks. The app subclasses
 * it to draw the in-game overlay and drives the game only through the [GameSession] that
 * `NineKeyBridge.openSession` returns.
 *
 * The core's own menu and exit dialog are replaced: its Back/Menu keys, the virtual keypad's
 * menu key and the long-press exit all call [onMenuRequested] instead.
 *
 * When the game can't be loaded, or the game process would crash, the core's error dialog and
 * the system crash are replaced too: the app is brought back with a [GameFailure] to explain.
 */
abstract class BridgeGameActivity : NineKeyMicroActivity() {

    internal var hooks: Hooks? = null

    /** Draws ScaleFX for a game that uses it; any other game is drawn by the core as before. */
    internal val scaleFx: ScaleFxRenderer by lazy { ScaleFxRenderer(applicationContext.assets) }

    /** The game has shown its first screen: a failure from now on means it stopped while playing. */
    @Volatile private var started = false
    private val failed = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before the core starts loading: any uncaught error in this process is the game's.
        // (The core swaps in its own quiet handler once the game is being closed on purpose.)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            Log.e(TAG, "Game failed on thread ${thread.name}", error)
            val sent = runCatching {
                report(FailureReport.fromError(this, gameKey(), gameTitle(), started, error))
            }.getOrDefault(false)
            if (!sent) previous?.uncaughtException(thread, error)
        }
        Canvas.setFrameRenderer(scaleFx)
        applyHdSprites()
        super.onCreate(savedInstanceState)
        fillMissingAppProperties()
        applyBarColours()
        keepCoreOverlayOnGame()
        applyMenuStrip()
        // The core's toolbar (its game-commands overflow menu) is replaced by NineKey's own menu: TalkBack skips it.
        binding?.toolbar?.let {
            it.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            // Never drawn anyway; fully transparent it also leaves the accessibility tree for tools that list unimportant views.
            it.alpha = 0f
        }
    }

    /**
     * Design 10: in portrait the game sits below a strip that holds the game's name and
     * NineKey's buttons, so they never cover the game. Landscape (design 13) keeps the whole height for the game.
     */
    private fun applyMenuStrip() {
        val container = binding?.displayableContainer ?: return
        val portrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        val density = resources.displayMetrics.density
        val strip = (((if (portrait) PORTRAIT_MENU_STRIP_DP else 0) + roomAboveGameDp) * density).roundToInt()
        val below = (((if (portrait) roomBelowGameDp else 0f) + skinBelowGameDp) * density).roundToInt()
        val aside = (roomAsideGameDp * density).roundToInt()
        val params = container.layoutParams as ViewGroup.MarginLayoutParams
        if (params.topMargin != strip || params.bottomMargin != below || params.leftMargin != aside || params.rightMargin != aside) {
            params.topMargin = strip
            params.bottomMargin = below
            params.leftMargin = aside
            params.rightMargin = aside
            container.layoutParams = params
        }
    }

    /**
     * Room kept free under the game in portrait (dp), so a D-pad or number pad that fills the
     * space under the game fits in a short window; a fitted picture gets smaller to leave it.
     */
    internal var roomBelowGameDp: Float = 0f
        set(value) {
            if (field == value) return
            field = value
            applyMenuStrip()
        }

    /** Room a phone skin keeps under the picture (dp), in either orientation. */
    internal var skinBelowGameDp: Float = 0f
        set(value) {
            if (field == value) return
            field = value
            applyMenuStrip()
        }

    /** Room kept free on each side of the picture (dp): a phone skin's body and frame. */
    internal var roomAsideGameDp: Float = 0f
        set(value) {
            if (field == value) return
            field = value
            applyMenuStrip()
        }

    /** Room kept free above the picture in portrait (dp), under the menu strip: a phone skin's forehead. */
    internal var roomAboveGameDp: Float = 0f
        set(value) {
            if (field == value) return
            field = value
            applyMenuStrip()
        }

    /**
     * The core draws its own extras (the frame-rate counter) on an overlay placed where it
     * thinks the game starts, just under the status bar. Keep it on the game's actual top edge,
     * below the Menu strip, after every layout (the core resets it whenever insets change).
     */
    private fun keepCoreOverlayOnGame() {
        val binding = binding ?: return
        binding.root.viewTreeObserver.addOnGlobalLayoutListener {
            binding.overlayView.setLocation(0, binding.displayableContainer.top)
        }
    }

    /**
     * Some games read values that only their JAD file had (see [APP_PROPERTY_DEFAULTS]); a copy
     * installed from the JAR alone lacks them and the game stops. Give the game a safe value for
     * each one missing, after the core has read the game's own (which always win). The game
     * files aren't changed.
     */
    private fun fillMissingAppProperties() {
        val key = gameKey().ifEmpty { return }
        val attrs = runCatching {
            Descriptor(File(Config.getAppDir() + key, Config.MIDLET_MANIFEST_FILE), false).attrs
        }.getOrNull() ?: return
        val missing = APP_PROPERTY_DEFAULTS.filterKeys { it !in attrs }
        if (missing.isEmpty()) return
        MIDlet.initProps(HashMap(attrs).apply { putAll(missing) })
        Log.i(TAG, "Game values added: ${missing.keys}")
    }

    /** AI HD's progress for the overlay (set on the core's "NineKeyHd" thread). */
    internal val aiArt = MutableStateFlow<AiArt>(AiArt.Idle)

    /**
     * HD graphics (game settings): the game is drawn at 3× inside the core, its art upscaled
     * once as it loads, with ScaleFX (Pixel-art HD) or an AI model (AI HD, AI HD Quality). Read once here, so a
     * change applies on the next start. AI HD falls back to ScaleFX when the GPU can't run it.
     */
    private fun applyHdSprites() {
        val key = gameKey()
        val hd = if (key.isEmpty()) HdGraphics.Off else readHdGraphics(File(Config.getConfigsDir(), key))
        if (hd == HdGraphics.Off) {
            Image.setHd(1, null)
            Image.setHdPixels(null)
            Image.setHdDraws(null)
            return
        }
        // A downloaded model that isn't on the phone any more (deleted): AI HD.
        val modelId = (hd as? HdGraphics.AiModelChoice)?.id
        val modelFile = modelId?.let { aiModelFile(applicationContext, it) }?.takeIf { it.isFile }
        val ai = when (hd) {
            HdGraphics.Ai -> AiUpscaler(applicationContext)
            is HdGraphics.AiModelChoice ->
                if (modelFile != null) AiUpscaler(applicationContext, modelId, modelFile) else AiUpscaler(applicationContext)
            else -> null
        }
        val count = AtomicInteger()
        val totalMs = AtomicLong()
        var aiMade = 0
        var aiMadeMs = 0L

        /** ScaleFX: Pixel-art HD, small pieces, and wherever the AI can't run. */
        fun pixelArt(src: Bitmap): Bitmap {
            val start = SystemClock.elapsedRealtime()
            val out = scaleFxUpscale(src, alphaAware = true)
            val ms = SystemClock.elapsedRealtime() - start
            val n = count.incrementAndGet()
            val total = totalMs.addAndGet(ms)
            if (n <= 5 || n % 250 == 0 || ms > 100) {
                Log.i(TAG, "HD artwork #$n ${src.width}×${src.height} in $ms ms (total $total ms)")
            }
            return out
        }

        /**
         * The AI's copy, or null when it can't run here. Only on the core's "NineKeyHd" thread.
         * [tileable]: false for pieces joined into one picture.
         */
        fun aiArtwork(src: Bitmap, tileable: Boolean = true): Bitmap? {
            val upscaler = ai ?: return null
            val aiStart = SystemClock.elapsedRealtime()
            val result = upscaler.upscale(src, tileable)
            if (result == null) {
                if (upscaler.unavailable && aiArt.value !is AiArt.Unavailable) aiArt.value = AiArt.Unavailable
                return null
            }
            // This picture still counts as pending until it is returned.
            val waiting = (Image.getHdPending() - 1).coerceAtLeast(0)
            if (result.madeNow) {
                aiMade++
                aiMadeMs += SystemClock.elapsedRealtime() - aiStart
            }
            aiArt.value = when {
                waiting == 0 -> AiArt.Idle
                result.madeNow || aiArt.value is AiArt.Making ->
                    AiArt.Making(100 * aiMade / (aiMade + waiting), minutesLeft(aiMade, aiMadeMs, waiting))
                else -> aiArt.value
            }
            return result.bitmap
        }

        /** After a picture made on the HD thread without the AI: the chip goes once none is left. */
        fun madeWithoutAi() {
            if (ai != null && aiArt.value is AiArt.Making && Image.getHdPending() <= 1) aiArt.value = AiArt.Idle
        }

        Image.setHd(SCALEFX_SCALE) { src, scale ->
            if (scale != SCALEFX_SCALE) return@setHd null
            // Letters, icons and tiny sprites keep crisp edges with ScaleFX, even with AI HD.
            val small = src.width <= SMALL_ART_MAX && src.height <= SMALL_ART_MAX
            (if (small) null else aiArtwork(src)) ?: pixelArt(src).also { madeWithoutAi() }
        }
        // One picture drawn in pieces: joined, so the AI draws no seams between them.
        val joiner = ai?.let { upscaler ->
            PieceJoiner(
                upscale = { picture -> aiArtwork(picture, tileable = false) },
                keep = upscaler::keep,
                afterHdWork = ::madeWithoutAi,
                scale = SCALEFX_SCALE,
            )
        }
        Image.setHdDraws(joiner)
        // Pixels the game draws itself: the same copies, made as they first show.
        Image.setHdPixels(
            HdPixelCache(
                fast = ::pixelArt,
                saved = ai?.let { upscaler -> { src: Bitmap -> upscaler.saved(src) } },
                better = if (ai != null) { src: Bitmap -> aiArtwork(src) } else null,
                afterHdWork = ::madeWithoutAi,
                joiner = joiner,
            ),
        )
        // ScaleFX's first run is slow (its code isn't compiled yet): not on the game's thread.
        Image.runOnHdThread { scaleFxUpscale(Bitmap.createBitmap(WARM_UP_SIZE, WARM_UP_SIZE, Bitmap.Config.ARGB_8888)) }
        Log.i(TAG, "HD sprites on (3×, $hd${if (modelId != null && modelFile == null) ", model missing: AI HD" else ""})")
    }

    /**
     * Behind the status bar: NineKey's background instead of the core's grey (the core's
     * edge-to-edge style and the strip it keeps under the bar both use it). Again after a
     * rotation, which brings the grey back.
     */
    private fun applyBarColours() {
        enableEdgeToEdge(SystemBarStyle.dark(STATUS_STRIP_COLOR), SystemBarStyle.dark(Color.BLACK))
        findViewById<View>(CoreR.id.statusbar_view)?.setBackgroundColor(STATUS_STRIP_COLOR)
    }

    /**
     * In portrait the status bar (clock, battery) stays on screen; in landscape the game keeps
     * the whole screen. The core hides it whenever a game screen shows or the window gets focus,
     * so this runs after each of those.
     */
    private fun applyStatusBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT) {
            controller.show(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyStatusBar()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        window.decorView.post {
            applyBarColours()
            applyStatusBar()
            applyMenuStrip()
        }
    }

    /** The core couldn't load the game; it would show its own error dialog here. */
    final override fun onLoadFailed(message: String) {
        Log.e(TAG, "Game couldn't load: $message")
        if (!report(FailureReport.fromMessage(this, gameKey(), gameTitle(), message))) {
            // Not started by NineKey (no game key): close the game as the core's dialog would.
            finish()
        }
    }

    /**
     * Brings the app back with [failure] and ends the game process. False if there's nothing to
     * report to (the game wasn't started by NineKey) or a failure was already sent.
     */
    private fun report(failure: GameFailure): Boolean {
        if (failure.key.isEmpty() || !failed.compareAndSet(false, true)) return false
        runCatching { hooks?.onFinishing() } // keeps the time played so far
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        // Back to the app's screen under the game, which then shows the failure.
        startActivity(
            failure.putInto(intent)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        Process.killProcess(Process.myPid())
        exitProcess(10)
    }

    private fun gameKey() = intent?.getStringExtra(CoreGameSession.EXTRA_GAME_KEY).orEmpty()

    private fun gameTitle() = intent?.getStringExtra(Constants.KEY_MIDLET_NAME).orEmpty()

    /** Back, Menu, the keypad's menu key or a long press: show NineKey's pause menu. Main thread. */
    protected abstract fun onMenuRequested()

    final override fun openOptionsMenu() {
        runOnUiThread { onMenuRequested() }
    }

    final override fun showExitConfirmation() {
        runOnUiThread { onMenuRequested() }
    }

    override fun setCurrent(displayable: Displayable?) {
        super.setCurrent(displayable)
        // Called on the game's thread when the game shows its first (or next) screen.
        if (displayable != null) {
            started = true
            hooks?.onScreenShown(displayable)
        }
        // After the core's own (posted) system bar change for the new screen.
        window.decorView.post(::applyStatusBar)
    }

    override fun onResume() {
        super.onResume()
        hooks?.onActivityResumed()
    }

    override fun onPause() {
        hooks?.onActivityPaused()
        super.onPause()
    }

    /** Also called by the core on the game's thread when the game quits itself, just before the process ends. */
    override fun finish() {
        hooks?.onFinishing()
        super.finish()
    }

    internal interface Hooks {
        fun onScreenShown(displayable: Displayable)
        fun onActivityResumed()
        fun onActivityPaused()
        fun onFinishing()
    }
}

/** The app's [BridgeGameActivity] subclass; the bridge starts games in it. Provided by the app module. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class GameActivityClass

private const val TAG = "NineKeyGame"

/**
 * Values games read from their JAD that a JAR-only copy lacks, with a safe stand-in.
 * URL-OPERATOR: Gameloft games stop on start-up without it (Sonic Runners Adventure);
 * "0" means no operator link, so the game also hides its "more games" link.
 */
private val APP_PROPERTY_DEFAULTS = mapOf("URL-OPERATOR" to "0")

/**
 * Height of the strip above a portrait game that holds the game's name, the screenshot button
 * and the Menu button (design 10, with less space around the buttons).
 */
const val PORTRAIT_MENU_STRIP_DP = 48

/** NineKey's Night (#0B1611), as in the app. */
private const val STATUS_STRIP_COLOR = 0xFF0B1611.toInt()

/**
 * About how many minutes the [waiting] pictures still take, from the [made] pictures the model
 * made in [madeMs] on this phone. Null until enough are made to tell, and when it is under a minute.
 */
private fun minutesLeft(made: Int, madeMs: Long, waiting: Int): Int? {
    if (made < ETA_MIN_PICTURES || madeMs < ETA_MIN_MS) return null
    val minutes = ((madeMs.toDouble() / made) * waiting / 60_000.0).let { kotlin.math.ceil(it).toInt() }
    return minutes.takeIf { it >= 1 }
}

/** A picture this size (pixels a side) gets ScaleFX's code compiled before the game needs it. */
private const val WARM_UP_SIZE = 32

/** Art this small or smaller (both sides, in game pixels) uses ScaleFX even with AI HD. */
private const val SMALL_ART_MAX = 16

private const val ETA_MIN_PICTURES = 10
private const val ETA_MIN_MS = 8_000L
