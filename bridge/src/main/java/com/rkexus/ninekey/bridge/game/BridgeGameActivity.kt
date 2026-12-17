package com.rkexus.ninekey.bridge.game

import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.util.Log
import com.rkexus.ninekey.bridge.GameFailure
import com.rkexus.ninekey.bridge.GameFailure.Companion.putInto
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Qualifier
import javax.microedition.lcdui.Displayable
import javax.microedition.shell.MicroActivity
import javax.microedition.shell.NineKeyMicroActivity
import kotlin.system.exitProcess
import ru.playsoftware.j2meloader.util.Constants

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
        super.onCreate(savedInstanceState)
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
