package com.rkexus.ninekey.bridge.game

import javax.microedition.io.ConnectionNotFoundException
import javax.microedition.io.Connector
import com.rkexus.ninekey.bridge.readInternet
import com.rkexus.ninekey.bridge.isNetworkConnection
import android.content.ContentValues
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import com.rkexus.ninekey.bridge.GameKey
import com.rkexus.ninekey.bridge.wholeScaleThatFits
import com.rkexus.ninekey.bridge.data.GameMetaDao
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.appcompat.app.AlertDialog
import java.util.concurrent.TimeUnit
import javax.microedition.lcdui.Alert
import javax.microedition.lcdui.Canvas
import javax.microedition.lcdui.NineKeyScreens
import javax.microedition.lcdui.Display
import javax.microedition.lcdui.event.CanvasEvent
import javax.microedition.lcdui.keyboard.KeyMapper
import javax.microedition.lcdui.Displayable
import javax.microedition.media.GameSound
import javax.microedition.shell.GameClock
import javax.microedition.util.ContextHolder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ru.playsoftware.j2meloader.config.Config
import ru.playsoftware.j2meloader.config.ProfileModel
import ru.playsoftware.j2meloader.config.ProfilesManager
import ru.playsoftware.j2meloader.util.Constants

/**
 * [GameSession] over the core's game screen. Uses only the core's public API:
 * - hold/release: the same hide/show events the core sends when the app leaves the screen
 * - live picture changes: the core's static picture settings, read again when the drawing
 *   surface is recreated
 * - NineKey's keypad: key presses posted to the game's screen like the core's keypad does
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
    private val _editingKeypad = MutableStateFlow(false)
    override val editingKeypad: StateFlow<Boolean> = _editingKeypad.asStateFlow()
    private val _keypadUsable = MutableStateFlow(false)
    override val keypadUsable: StateFlow<Boolean> = _keypadUsable.asStateFlow()
    private val _gameScreen = MutableStateFlow<GameScreen?>(null)
    override val gameScreen: StateFlow<GameScreen?> = _gameScreen.asStateFlow()
    override val aiArt: StateFlow<AiArt> = activity.aiArt.asStateFlow()

    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())

    /** The picture settings the game is drawn with right now. */
    private var appliedPicture: Picture? = null

    /** The game's "short buzz on key press" setting. */
    @Volatile private var vibrateOnKey = false

    private val _internetBlocked = MutableStateFlow(false)
    override val internetBlocked: StateFlow<Boolean> = _internetBlocked.asStateFlow()

    init {
        // Internet is off unless the player turned it on; checked at every connection so a change applies at once.
        val gameConfigDir = if (key.isEmpty()) null else File(Config.getConfigsDir(), key)
        Connector.setGate { name ->
            if (isNetworkConnection(name) && (gameConfigDir == null || !readInternet(gameConfigDir))) {
                _internetBlocked.value = true
                throw ConnectionNotFoundException("Internet is off for this game")
            }
        }
        loadProfile()?.let {
            appliedPicture = Picture(it)
            vibrateOnKey = it.vkFeedback
        }
    }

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
        releaseAllKeys()
        if (!held) {
            held = true
            watchSurface()
            notifyGame(CanvasEvent.HIDE_NOTIFY)
        }
        updateClock()
        saveAsync()
    }

    private fun release() {
        if (_paused.value || _editingKeypad.value) return
        held = false
        if (applyPictureIfChanged()) {
            // The surface coming back sends the game its show event.
            recreateSurface()
        } else {
            notifyGame(CanvasEvent.SHOW_NOTIFY)
            repaintWhole()
        }
        updateClock()
    }

    /**
     * A repaint the game asks for while it's hidden is dropped by the core but stays marked as
     * pending, and every later repaint() then waits for it: a game that only calls repaint()
     * (not serviceRepaints()) would stay frozen after Resume. The core's own full repaint (what
     * it does when its surface comes back) clears that; it runs after the show event above.
     */
    private fun repaintWhole() {
        val canvas = activity.current as? Canvas ?: return
        runCatching { repaintInternal.invoke(canvas) }
            .onFailure {
                Log.w(TAG, "Full repaint failed; restarting the surface", it)
                recreateSurface()
            }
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
        // The settings sheet may have changed it while the game was held.
        vibrateOnKey = profile.vkFeedback
        val picture = Picture(profile)
        if (picture == appliedPicture) return false
        appliedPicture = picture
        // Same as the core's MicroLoader.applyConfiguration does at start.
        applyScale(profile)
        Canvas.setFilterBitmap(profile.screenFilter)
        profile.shader?.dir = Config.getEmulatorDir() + Config.SHADERS_DIR
        Canvas.setShaderFilter(profile.shader)
        // The core adds or drops its frame counter when the surface comes back.
        Canvas.setShowFps(profile.showFps)
        return true
    }

    /** The core builds its renderer (filter, shader, scale, frame counter) when the surface is created. */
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

    // --- The game's own screens (lists, forms, text boxes, alerts) ------------------------

    private val _form = MutableStateFlow<GameForm?>(null)
    override val form: StateFlow<GameForm?> = _form.asStateFlow()
    private val _formBackdrop = MutableStateFlow<Bitmap?>(null)
    override val formBackdrop: StateFlow<Bitmap?> = _formBackdrop.asStateFlow()
    private val formReader = GameFormReader()

    /** The screen shown as NineKey's sheet. Main thread. */
    private var formScreen: Displayable? = null

    /** The core's own dialog for the alert shown as a sheet: kept hidden, closed with it. Main thread. */
    private var hiddenAlertDialog: AlertDialog? = null

    /** The game's last drawn screen, for the picture behind the sheet. */
    @Volatile private var lastCanvas: Canvas? = null
    private var backdropJob: Job? = null

    /** Games change their screens' contents as they like; the sheet follows. */
    private val formRefresh = object : Runnable {
        override fun run() {
            refreshForm()
            if (formScreen != null) main.postDelayed(this, FORM_REFRESH_MS)
        }
    }

    /** The game shows [screen] (main thread, after the core has put up its own view or dialog). */
    private fun showForm(screen: Displayable) {
        if (screen === formScreen) return
        closeHiddenAlert()
        main.removeCallbacks(formRefresh)
        formScreen = null
        val form = if (screen is Canvas) null else formReader.read(screen)
        _form.value = form
        coreScreenFocusable(form == null)
        if (form == null) return
        // NineKey's sheet shows the alert instead of the core's dialog.
        if (screen is Alert) {
            hiddenAlertDialog = NineKeyScreens.alertDialog(screen)?.apply {
                // The game hears about the alert closing through the sheet, not twice.
                setOnDismissListener(null)
                hide()
            }
        }
        formScreen = screen
        main.postDelayed(formRefresh, FORM_REFRESH_MS)
    }

    private fun refreshForm() {
        val screen = formScreen ?: return
        val form = formReader.read(screen)
        if (form == null) {
            // It now holds something only the core's screen can show.
            main.removeCallbacks(formRefresh)
            formScreen = null
            closeHiddenAlert()
            coreScreenFocusable(true)
        }
        if (form != _form.value) _form.value = form
    }

    /**
     * While NineKey's sheet shows, the core's own screen under it mustn't take the keyboard (its
     * text box would get what the player types). Back on the game's canvas, keys go to it again.
     */
    private fun coreScreenFocusable(focusable: Boolean) {
        val container = activity.binding?.displayableContainer ?: return
        val blocked = container.descendantFocusability == ViewGroup.FOCUS_BLOCK_DESCENDANTS
        if (focusable == !blocked) return
        // Under NineKey's sheet the core's screen is hidden from TalkBack too, or every control would be read twice.
        container.importantForAccessibility = if (focusable) {
            View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        } else {
            View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        // Covered by the sheet's opaque layer anyway; fully transparent it isn't "visible to the user" for any accessibility service.
        container.alpha = if (focusable) 1f else 0f
        if (focusable) {
            container.descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
            if (activity.current is Canvas) gameSurface()?.requestFocus()
        } else {
            container.findFocus()?.let { focused ->
                activity.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(focused.windowToken, 0)
                focused.clearFocus()
            }
            container.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
    }

    private fun closeHiddenAlert() {
        hiddenAlertDialog?.let { runCatching { it.dismiss() } }
        hiddenAlertDialog = null
    }

    override fun formAction(action: FormAction) {
        val screen = formScreen ?: return
        runCatching { formReader.apply(screen, action) }
        refreshForm()
    }

    /** Keeps the game's last picture to show behind the sheet. Game thread. */
    private fun keepBackdrop(next: Displayable) {
        if (next is Canvas) {
            lastCanvas = next
            backdropJob?.cancel()
            _formBackdrop.value = null
            return
        }
        if (_formBackdrop.value != null || backdropJob?.isActive == true) return
        val canvas = lastCanvas ?: return
        backdropJob = io.launch {
            val picture = runCatching { canvas.screenShot.timeout(BACKDROP_TIMEOUT_MS, TimeUnit.MILLISECONDS).blockingGet() }.getOrNull()
            if (picture != null && isActive) _formBackdrop.value = picture
        }
    }

    // --- Screenshot ----------------------------------------------------------------------

    override suspend fun takeScreenshot(): Boolean {
        val bitmap = capture() ?: return false
        return withContext(Dispatchers.IO) { runCatching { saveToPictures(bitmap) }.getOrDefault(false) }
    }

    /** The game's screen as shown (filter included), or null if the game isn't showing a canvas. */
    private suspend fun capture(): Bitmap? {
        val canvas = activity.current as? Canvas ?: return null
        captureScaleFx()?.let { return it }
        return withContext(Dispatchers.IO) { runCatching { canvas.screenShot.blockingGet() }.getOrNull() }
    }

    /** ScaleFX's last picture, read on the game's GL thread; null when ScaleFX isn't drawing the game. */
    private suspend fun captureScaleFx(): Bitmap? {
        val view = withContext(Dispatchers.Main) { gameSurface() as? GLSurfaceView } ?: return null
        val result = CompletableDeferred<Bitmap?>()
        view.queueEvent { result.complete(runCatching { activity.scaleFx.capture() }.getOrNull()) }
        return withTimeoutOrNull(CAPTURE_TIMEOUT_MS) { result.await() }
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

    // --- NineKey's keypad -------------------------------------------------------------

    /** A key held down right now: its repeat timer and when it went down. */
    private class HeldKey(val repeat: Runnable, val since: Long)

    /** Room kept free under the game in portrait (dp); see [keepRoomBelowGame]. */
    private var roomBelowGameDp = 0f

    /** Room kept free above the picture in portrait (dp), under the menu strip; see [keepRoomAboveGame]. */
    private var roomAboveGameDp = 0f

    /** Room kept free on each side of the picture in portrait (dp); see [keepRoomAroundGame]. */
    private var roomAsideGameDp = 0f

    /** Room a phone skin keeps under the picture (dp), on top of [roomBelowGameDp]. */
    private var skinBelowGameDp = 0f

    override fun keepRoomAroundGame(above: Float, aside: Float, below: Float) {
        main.post {
            if (roomAboveGameDp == above && roomAsideGameDp == aside && skinBelowGameDp == below) return@post
            roomAboveGameDp = above
            roomAsideGameDp = aside
            skinBelowGameDp = below
            loadProfile()?.let(::applyScale)
            activity.roomAboveGameDp = above
            activity.roomAsideGameDp = aside
            activity.skinBelowGameDp = below
        }
    }

    override fun keepRoomBelowGame(dp: Float) {
        main.post {
            if (roomBelowGameDp == dp) return@post
            roomBelowGameDp = dp
            // The scale first: the core reads it again when the margin below resizes its surface.
            loadProfile()?.let(::applyScale)
            activity.roomBelowGameDp = dp
        }
    }

    /**
     * Hands the core [profile]'s scale. While room is kept under the game, a whole-number scale
     * drops to the biggest one at which the picture fits above that room (a fitted picture
     * shrinks by itself).
     */
    private fun applyScale(profile: ProfileModel) {
        var ratio = profile.screenScaleRatio
        val screen = _gameScreen.value
        val frame = activity.binding?.displayableContainer?.parent as? View
        if (profile.screenScaleType == 0 && ratio >= 100 && (roomBelowGameDp > 0f || roomAboveGameDp > 0f || roomAsideGameDp > 0f || skinBelowGameDp > 0f) && screen != null && frame != null) {
            val density = activity.resources.displayMetrics.density
            val portrait = activity.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
            // The picture also keeps clear of the system bars and the camera cut-out, which the frame may not pad for.
            val bars = androidx.core.view.ViewCompat.getRootWindowInsets(frame)?.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.displayCutout(),
            )
            val extraL = ((bars?.left ?: 0) - frame.paddingLeft).coerceAtLeast(0)
            val extraR = ((bars?.right ?: 0) - frame.paddingRight).coerceAtLeast(0)
            val extraT = ((bars?.top ?: 0) - frame.paddingTop).coerceAtLeast(0)
            val extraB = ((bars?.bottom ?: 0) - frame.paddingBottom).coerceAtLeast(0)
            val roomW = (frame.width - frame.paddingLeft - frame.paddingRight - extraL - extraR) - 2 * roomAsideGameDp * density
            val roomH = frame.height - frame.paddingTop - frame.paddingBottom - extraT - extraB -
                ((if (portrait) PORTRAIT_MENU_STRIP_DP else 0) + roomAboveGameDp + roomBelowGameDp + skinBelowGameDp) * density
            if (kotlin.math.min(roomW / screen.width, roomH / screen.height) < 1f) {
                // Not even the game's own size fits above the keypad (a screen as big as the phone's): shrink it to fit.
                Canvas.setScale(profile.screenGravity, 1, 100)
                return
            }
            if (ratio > 100) ratio = wholeScaleThatFits(ratio / 100, roomW, roomH, screen.width, screen.height) * 100
        }
        Canvas.setScale(profile.screenGravity, profile.screenScaleType, ratio)
    }

    /** Keys held down right now. A key stays here until its release has been sent. */
    private val heldKeys = mutableMapOf<GameKey, HeldKey>()

    /** Releases waiting for the key's shortest hold to pass; see [MIN_HOLD_MS]. */
    private val lateReleases = mutableMapOf<GameKey, Runnable>()

    override fun pressKey(key: GameKey) {
        if (held) return
        val canvas = activity.current as? Canvas ?: return
        // Pressed again before the last release went out: send that release first.
        lateReleases[key]?.let { releaseKey(key, now = true) }
        if (heldKeys.containsKey(key)) return
        if (vibrateOnKey) ContextHolder.vibrateKey(KEY_FEEDBACK_MS)
        canvas.postKeyPressed(key.code)
        // Same timing as the core's keypad: first repeat after 400 ms, then faster.
        val repeat = object : Runnable {
            var count = 0
            override fun run() {
                (activity.current as? Canvas)?.postKeyRepeated(key.code)
                main.postDelayed(this, REPEAT_INTERVALS.getOrElse(count++) { REPEAT_FAST_MS })
            }
        }
        heldKeys[key] = HeldKey(repeat, SystemClock.uptimeMillis())
        main.postDelayed(repeat, REPEAT_FIRST_MS)
    }

    override fun releaseKey(key: GameKey) = releaseKey(key, now = false)

    /**
     * Many games read their keys once a frame, so a press and release that both land between
     * two frames are lost: a quick tap did nothing. A release is held back until the key has
     * been down for [MIN_HOLD_MS], unless [now] says to send it straight away.
     */
    private fun releaseKey(key: GameKey, now: Boolean) {
        val heldKey = heldKeys[key] ?: return
        main.removeCallbacks(heldKey.repeat)
        lateReleases.remove(key)?.let(main::removeCallbacks)
        val wait = MIN_HOLD_MS - (SystemClock.uptimeMillis() - heldKey.since)
        if (now || wait <= 0) {
            heldKeys.remove(key)
            (activity.current as? Canvas)?.postKeyReleased(key.code)
            return
        }
        val release = Runnable { releaseKey(key, now = true) }
        lateReleases[key] = release
        main.postDelayed(release, wait)
    }

    private fun releaseAllKeys() {
        heldKeys.keys.toList().forEach { releaseKey(it, now = true) }
    }

    // --- Sound and speed -----------------------------------------------------------------

    private val _muted = MutableStateFlow(GameSound.isMuted())
    override val muted: StateFlow<Boolean> = _muted.asStateFlow()

    override fun setMuted(muted: Boolean) {
        GameSound.setMuted(muted)
        _muted.value = muted
    }

    private val _canFastForward = MutableStateFlow(false)
    override val canFastForward: StateFlow<Boolean> = _canFastForward.asStateFlow()
    private val _fastForward = MutableStateFlow(GameClock.getSpeed() > 1f)
    override val fastForward: StateFlow<Boolean> = _fastForward.asStateFlow()

    init {
        // A game converted with the clock rewrite names NineKey's clock in its code.
        if (key.isNotEmpty()) {
            io.launch { _canFastForward.value = usesGameClock(File(Config.getAppDir() + key, Config.MIDLET_DEX_FILE)) }
        }
    }

    override fun setFastForward(on: Boolean) {
        if (!_canFastForward.value) return
        GameClock.setSpeed(if (on) FAST_SPEED else 1f)
        _fastForward.value = on
    }

    override fun openKeypadEditor() {
        if (_editingKeypad.value) return
        _editingKeypad.value = true
        _paused.value = false
        hold()
    }

    override fun closeKeypadEditor() {
        if (!_editingKeypad.value) return
        _editingKeypad.value = false
        release()
    }

    override suspend fun snapshot(): Bitmap? = capture()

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

    override fun onScreenShown(displayable: Displayable) {
        val drawn = displayable is Canvas
        if (displayable is Canvas && displayable.width > 0 && displayable.height > 0) {
            val screen = GameScreen(displayable.width, displayable.height)
            if (_gameScreen.value != screen) {
                _gameScreen.value = screen
                // A whole-number scale that has to fit room kept around the picture needs the game's size.
                if (roomBelowGameDp > 0f || roomAboveGameDp > 0f || roomAsideGameDp > 0f || skinBelowGameDp > 0f) loadProfile()?.let(::applyScale)
            }
        }
        if (_keypadUsable.value != drawn) {
            if (!drawn) main.post(::releaseAllKeys)
            _keypadUsable.value = drawn
        }
        keepBackdrop(displayable)
        // Runs after the core's own (posted) work for this screen, its alert dialog included.
        main.post { showForm(displayable) }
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
        main.removeCallbacks(formRefresh)
        main.post(::closeHiddenAlert)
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
        private const val CAPTURE_TIMEOUT_MS = 3_000L
        /** How often a game's list or form is read again for changes the game made to it. */
        private const val FORM_REFRESH_MS = 250L
        private const val BACKDROP_TIMEOUT_MS = 1_500L

        /** The core keypad's key feedback and repeat timing. */
        private const val KEY_FEEDBACK_MS = 50
        private const val REPEAT_FIRST_MS = 400L
        private val REPEAT_INTERVALS = longArrayOf(200, 400, 128, 128, 128, 128, 128)
        private const val REPEAT_FAST_MS = 80L

        /** Shortest time a key stays down: one frame of a game running at about 8 frames a second. */
        private const val MIN_HOLD_MS = 120L
        /** Fast-forward: the game's clock runs this many times as fast. */
        private const val FAST_SPEED = 2f

        private const val TAG = "NineKeyGame"

        /** The core's Canvas.repaintInternal(): kept by its ProGuard rules (javax.**). */
        private val repaintInternal by lazy {
            Canvas::class.java.getDeclaredMethod("repaintInternal").apply { isAccessible = true }
        }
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
    val showFps: Boolean,
) {
    constructor(p: ProfileModel) : this(
        p.screenGravity, p.screenScaleType, p.screenScaleRatio, p.screenFilter,
        p.shader?.vertex, p.shader?.fragment, p.shader?.values?.toList(), p.showFps,
    )
}

/** The core's key codes ([Canvas] constants); the core maps them to the game's own codes. */
private val GameKey.code: Int
    get() = when (this) {
        GameKey.Num0 -> Canvas.KEY_NUM0
        GameKey.Num1 -> Canvas.KEY_NUM1
        GameKey.Num2 -> Canvas.KEY_NUM2
        GameKey.Num3 -> Canvas.KEY_NUM3
        GameKey.Num4 -> Canvas.KEY_NUM4
        GameKey.Num5 -> Canvas.KEY_NUM5
        GameKey.Num6 -> Canvas.KEY_NUM6
        GameKey.Num7 -> Canvas.KEY_NUM7
        GameKey.Num8 -> Canvas.KEY_NUM8
        GameKey.Num9 -> Canvas.KEY_NUM9
        GameKey.Star -> Canvas.KEY_STAR
        GameKey.Pound -> Canvas.KEY_POUND
        GameKey.SoftLeft -> Canvas.KEY_SOFT_LEFT
        GameKey.SoftRight -> Canvas.KEY_SOFT_RIGHT
        GameKey.Up -> Canvas.KEY_UP
        GameKey.Down -> Canvas.KEY_DOWN
        GameKey.Left -> Canvas.KEY_LEFT
        GameKey.Right -> Canvas.KEY_RIGHT
        GameKey.Fire -> Canvas.KEY_FIRE
        GameKey.GameA -> KeyMapper.SE_KEY_SPECIAL_GAMING_A
        GameKey.GameB -> KeyMapper.SE_KEY_SPECIAL_GAMING_B
        GameKey.Call -> Canvas.KEY_SEND
        GameKey.End -> Canvas.KEY_END
    }

private fun View.findSurface(): SurfaceView? = when (this) {
    is SurfaceView -> this
    is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { getChildAt(it).findSurface() }
    else -> null
}

private fun String.toFileName(): String =
    replace(Regex("[^A-Za-z0-9 _-]"), "").trim().replace(' ', '_').ifEmpty { "NineKey" }

/** Whether a converted game calls NineKey's clock (it names the class in its code). */
private fun usesGameClock(dex: File): Boolean {
    val needle = "Ljavax/microedition/shell/GameClock;".toByteArray()
    return runCatching {
        val bytes = dex.readBytes()
        val first = needle[0]
        (0..bytes.size - needle.size).any { i ->
            bytes[i] == first && needle.indices.all { bytes[i + it] == needle[it] }
        }
    }.getOrDefault(false)
}
