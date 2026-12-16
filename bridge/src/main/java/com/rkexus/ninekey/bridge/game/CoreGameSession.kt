package com.rkexus.ninekey.bridge.game

import android.content.ContentValues
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import com.rkexus.ninekey.bridge.data.GameMetaDao
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.microedition.lcdui.Canvas
import javax.microedition.lcdui.Display
import javax.microedition.lcdui.event.CanvasEvent
import javax.microedition.lcdui.keyboard.VirtualKeyboard
import javax.microedition.util.ContextHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import ru.playsoftware.j2meloader.config.Config
import ru.playsoftware.j2meloader.config.ProfileModel
import ru.playsoftware.j2meloader.config.ProfilesManager
import ru.playsoftware.j2meloader.util.Constants

/**
 * [GameSession] over the core's game screen. Uses only the core's public API:
 * - hold/release: the same hide/show events the core sends when the app leaves the screen
 * - live picture changes: the core's static picture settings, read again when the drawing
 *   surface is recreated
 * - keypad editing: the core's own layout edit modes
 */
internal class CoreGameSession(
    private val activity: BridgeGameActivity,
    private val metaDao: GameMetaDao,
) : GameSession, BridgeGameActivity.Hooks {

    override val key: String = activity.intent.getStringExtra(EXTRA_GAME_KEY)
        ?: activity.intent.data?.path?.let { File(it).name }.orEmpty()
    override val title: String = activity.intent.getStringExtra(Constants.KEY_MIDLET_NAME).orEmpty()
    override val iconPath: String? = activity.intent.getStringExtra(EXTRA_ICON_PATH)

    private val _started = MutableStateFlow(false)
    override val started: StateFlow<Boolean> = _started.asStateFlow()
    private val _paused = MutableStateFlow(false)
    override val paused: StateFlow<Boolean> = _paused.asStateFlow()
    private val _keypadEdit = MutableStateFlow<KeypadEditMode?>(null)
    override val keypadEdit: StateFlow<KeypadEditMode?> = _keypadEdit.asStateFlow()

    override val hasKeypad: Boolean get() = ContextHolder.getVk() != null

    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())

    /** The picture settings the game is drawn with right now. */
    private var appliedPicture: Picture? = loadProfile()?.let(::Picture)

    // --- Hold / release ------------------------------------------------------------------

    /** True while NineKey holds the game (pause menu or keypad editing). */
    @Volatile private var held = false

    override fun pause() {
        if (_paused.value) return
        _paused.value = true
        hold()
    }

    override fun resume() {
        if (!_paused.value) return
        _paused.value = false
        release()
    }

    private fun hold() {
        if (!held) {
            held = true
            watchSurface()
            notifyGame(CanvasEvent.HIDE_NOTIFY)
        }
        updateClock()
        saveAsync()
    }

    private fun release() {
        if (_paused.value || _keypadEdit.value != null) return
        held = false
        if (applyPictureIfChanged()) {
            // The surface coming back sends the game its show event.
            recreateSurface()
        } else {
            notifyGame(CanvasEvent.SHOW_NOTIFY)
        }
        updateClock()
    }

    /** Hide/show events are how the core tells a game it left or came back to the screen. */
    private fun notifyGame(type: Int) {
        val canvas = activity.current as? Canvas ?: return
        Display.postEvent(CanvasEvent.getInstance(canvas, type))
    }

    /**
     * When the app comes back to the screen while the game is held, the core's surface callback
     * shows the game again; this callback runs after it and hides it again.
     */
    private val surfaceWatcher = object : SurfaceHolder.Callback {
        override fun surfaceCreated(holder: SurfaceHolder) {
            if (held) notifyGame(CanvasEvent.HIDE_NOTIFY)
        }

        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
        override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
    }
    private var watchedSurface: SurfaceView? = null

    private fun watchSurface() {
        val surface = gameSurface() ?: return
        if (surface === watchedSurface) return
        watchedSurface?.holder?.removeCallback(surfaceWatcher)
        surface.holder.addCallback(surfaceWatcher)
        watchedSurface = surface
    }

    private fun gameSurface(): SurfaceView? = activity.binding?.displayableContainer?.findSurface()

    // --- Live picture settings -----------------------------------------------------------

    private fun loadProfile(): ProfileModel? =
        if (key.isEmpty()) null else ProfilesManager.loadConfig(File(Config.getConfigsDir(), key))

    /** Hands changed picture settings to the core. Returns true if anything changed. */
    private fun applyPictureIfChanged(): Boolean {
        val profile = loadProfile() ?: return false
        val picture = Picture(profile)
        if (picture == appliedPicture) return false
        appliedPicture = picture
        // Same as the core's MicroLoader.applyConfiguration does at start.
        Canvas.setScale(profile.screenGravity, profile.screenScaleType, profile.screenScaleRatio)
        Canvas.setFilterBitmap(profile.screenFilter)
        profile.shader?.dir = Config.getEmulatorDir() + Config.SHADERS_DIR
        Canvas.setShaderFilter(profile.shader)
        return true
    }

    /** The core builds its renderer (filter, shader, scale) when the surface is created. */
    private fun recreateSurface() {
        val surface = gameSurface() ?: return
        surface.visibility = View.INVISIBLE
        // Wait for a layout pass so the surface is really destroyed before it comes back.
        surface.postDelayed({
            surface.visibility = View.VISIBLE
            // Hiding it dropped its focus; the core reads keys from the focused game view.
            surface.requestFocus()
        }, SURFACE_RESTART_MS)
    }

    // --- Screenshot ----------------------------------------------------------------------

    override suspend fun takeScreenshot(): Boolean = withContext(Dispatchers.IO) {
        val canvas = activity.current as? Canvas ?: return@withContext false
        val bitmap = runCatching { canvas.screenShot.blockingGet() }.getOrNull() ?: return@withContext false
        runCatching { saveToPictures(bitmap) }.getOrDefault(false)
    }

    private fun saveToPictures(bitmap: Bitmap): Boolean {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val name = "${title.toFileName()}_$stamp.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = activity.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$PICTURES_FOLDER")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            val written = resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
            if (!written) {
                resolver.delete(uri, null, null)
                return false
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            return true
        }
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), PICTURES_FOLDER)
        if (!dir.isDirectory && !dir.mkdirs()) return false
        val file = File(dir, name)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        MediaScannerConnection.scanFile(activity, arrayOf(file.path), arrayOf("image/png"), null)
        return true
    }

    // --- Keypad editing ------------------------------------------------------------------

    override fun editKeypad(mode: KeypadEditMode) {
        val vk = ContextHolder.getVk() ?: return
        vk.setLayoutEditMode(
            if (mode == KeypadEditMode.Move) VirtualKeyboard.LAYOUT_KEYS else VirtualKeyboard.LAYOUT_SCALES,
        )
        _keypadEdit.value = mode
        _paused.value = false
        hold()
    }

    override fun finishKeypadEdit() {
        if (_keypadEdit.value == null) return
        ContextHolder.getVk()?.let { vk ->
            vk.setLayoutEditMode(VirtualKeyboard.LAYOUT_EOF)
            // What the core's "save layout" confirmation does.
            vk.onLayoutChanged(VirtualKeyboard.TYPE_CUSTOM)
        }
        _keypadEdit.value = null
        release()
    }

    // --- Exit ----------------------------------------------------------------------------

    override fun exit() {
        // finish() → the core's onDestroy stops the game properly (it may save first).
        activity.finish()
    }

    // --- Play time -----------------------------------------------------------------------

    private val clockLock = Any()
    private var activityResumed = false
    /** elapsedRealtime when the clock last started, or 0 while stopped. */
    private var runningSince = 0L
    private var playedMs = 0L
    private var savedMs = 0L

    override fun playedMs(): Long = synchronized(clockLock) {
        playedMs + if (runningSince != 0L) SystemClock.elapsedRealtime() - runningSince else 0L
    }

    /** The clock runs while the game is on screen, has started and isn't held. */
    private fun updateClock() = synchronized(clockLock) {
        val now = SystemClock.elapsedRealtime()
        if (runningSince != 0L) {
            playedMs += now - runningSince
            runningSince = 0L
        }
        if (activityResumed && _started.value && !held) runningSince = now
    }

    private fun takeUnsaved(): Long = synchronized(clockLock) {
        val total = playedMs()
        (total - savedMs).also { savedMs = total }
    }

    private fun saveAsync() {
        val delta = takeUnsaved()
        if (delta > 0 && key.isNotEmpty()) io.launch { metaDao.addPlayTime(key, delta) }
    }

    /** Blocking: the process may end right after (exit, or the game quitting itself). */
    private fun saveNow() {
        val delta = takeUnsaved()
        if (delta > 0 && key.isNotEmpty()) runBlocking(Dispatchers.IO) { metaDao.addPlayTime(key, delta) }
    }

    private val checkpoint = object : Runnable {
        override fun run() {
            saveAsync()
            main.postDelayed(this, CHECKPOINT_MS)
        }
    }

    // --- Activity hooks ------------------------------------------------------------------

    override fun onScreenShown() {
        if (_started.value) return
        _started.value = true
        updateClock()
    }

    override fun onActivityResumed() {
        activityResumed = true
        updateClock()
        main.removeCallbacks(checkpoint)
        main.postDelayed(checkpoint, CHECKPOINT_MS)
    }

    override fun onActivityPaused() {
        activityResumed = false
        main.removeCallbacks(checkpoint)
        updateClock()
        saveAsync()
    }

    override fun onFinishing() {
        main.removeCallbacks(checkpoint)
        activityResumed = false
        updateClock()
        saveNow()
    }

    companion object {
        /** Intent extras the bridge adds when it starts a game. */
        const val EXTRA_GAME_KEY = "com.rkexus.ninekey.extra.GAME_KEY"
        const val EXTRA_ICON_PATH = "com.rkexus.ninekey.extra.ICON_PATH"

        const val PICTURES_FOLDER = "NineKey"
        private const val CHECKPOINT_MS = 30_000L
        private const val SURFACE_RESTART_MS = 100L
    }
}

/** The picture part of the core's settings, to tell whether anything changed. */
private data class Picture(
    val gravity: Int,
    val scaleType: Int,
    val scaleRatio: Int,
    val filter: Boolean,
    val shaderVertex: String?,
    val shaderFragment: String?,
    val shaderValues: List<Float>?,
) {
    constructor(p: ProfileModel) : this(
        p.screenGravity, p.screenScaleType, p.screenScaleRatio, p.screenFilter,
        p.shader?.vertex, p.shader?.fragment, p.shader?.values?.toList(),
    )
}

private fun View.findSurface(): SurfaceView? = when (this) {
    is SurfaceView -> this
    is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { getChildAt(it).findSurface() }
    else -> null
}

private fun String.toFileName(): String =
    replace(Regex("[^A-Za-z0-9 _-]"), "").trim().replace(' ', '_').ifEmpty { "NineKey" }
