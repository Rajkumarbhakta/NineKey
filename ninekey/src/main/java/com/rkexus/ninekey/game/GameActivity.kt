package com.rkexus.ninekey.game

import android.content.Context
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.addCallback
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.rkexus.ninekey.bridge.AppSettings
import com.rkexus.ninekey.bridge.NineKeyBridge
import com.rkexus.ninekey.bridge.game.BridgeGameActivity
import com.rkexus.ninekey.bridge.game.GameSession
import com.rkexus.ninekey.ui.game.GameOverlay
import com.rkexus.ninekey.ui.theme.NineKeyTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The game screen (game process): the core draws the game and its keypad; NineKey's overlay
 * (Starting screen, Menu button, Paused sheet, keypad edit bar) is a Compose layer on top.
 * The overlay passes touches through wherever it draws nothing.
 */
@AndroidEntryPoint
class GameActivity : BridgeGameActivity() {

    @Inject lateinit var bridge: NineKeyBridge

    private var session: GameSession? = null

    /** The keypad editor's Back handling while it is open (the core sends Back here, not to the dispatcher). */
    private var editorBack: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The core finishes in onCreate when the game can't be loaded.
        if (isFinishing) return
        val session = bridge.openSession(this).also { session = it }
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val showTip = !prefs.getBoolean(KEY_MENU_TIP_SEEN, false)

        val overlay = ComposeView(this).apply {
            // Keys belong to the game view: the overlay is used by touch only. A focused
            // overlay would also send Back to the system and close the game.
            isFocusable = false
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val settings by bridge.appSettings.collectAsStateWithLifecycle(AppSettings())
                NineKeyTheme(settings) {
                    GameOverlay(
                        session = session,
                        showMenuTip = showTip,
                        onMenuTipShown = { prefs.edit().putBoolean(KEY_MENU_TIP_SEEN, true).apply() },
                        registerEditorBack = { editorBack = it },
                    )
                }
            }
        }
        addContentView(overlay, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // While the game shows a list, form, text box or alert, NineKey's sheet for it takes the
        // keyboard (the game's text goes to its fields); the rest of the time keys go to the game.
        lifecycleScope.launch {
            session.form.map { it != null }.distinctUntilChanged().collect { sheet ->
                overlay.isFocusable = sheet
                overlay.isFocusableInTouchMode = sheet
                overlay.descendantFocusability = if (sheet) ViewGroup.FOCUS_AFTER_DESCENDANTS else ViewGroup.FOCUS_BLOCK_DESCENDANTS
                if (!sheet) overlay.clearFocus()
            }
        }

        // The core handles Back as a key; if it ever reaches the back dispatcher, open the menu
        // instead of letting the default close the game.
        onBackPressedDispatcher.addCallback(this) { onMenuRequested() }
    }

    /** Back / Menu key: leave the keypad editor (asking first if changed), close the menu, or open it. */
    override fun onMenuRequested() {
        val session = session ?: return
        when {
            session.editingKeypad.value -> editorBack?.invoke() ?: session.closeKeypadEditor()
            session.paused.value -> session.resume()
            else -> session.pause()
        }
    }

    private companion object {
        const val PREFS = "ninekey_game"
        const val KEY_MENU_TIP_SEEN = "menu_tip_seen"
    }
}
