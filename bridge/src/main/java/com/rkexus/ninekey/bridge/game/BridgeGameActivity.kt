package com.rkexus.ninekey.bridge.game

import javax.inject.Qualifier
import javax.microedition.lcdui.Displayable
import javax.microedition.shell.MicroActivity

/**
 * The core's game screen ([MicroActivity], unchanged) with NineKey's hooks. The app subclasses
 * it to draw the in-game overlay and drives the game only through the [GameSession] that
 * `NineKeyBridge.openSession` returns.
 *
 * The core's own menu and exit dialog are replaced: its Back/Menu keys, the virtual keypad's
 * menu key and the long-press exit all call [onMenuRequested] instead.
 */
abstract class BridgeGameActivity : MicroActivity() {

    internal var hooks: Hooks? = null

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
        if (displayable != null) hooks?.onScreenShown(displayable)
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
