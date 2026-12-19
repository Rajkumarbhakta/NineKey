package com.rkexus.ninekey

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.rkexus.ninekey.bridge.AppSettings
import com.rkexus.ninekey.bridge.GameFailure
import com.rkexus.ninekey.bridge.NineKeyBridge
import com.rkexus.ninekey.ui.NineKeyApp
import com.rkexus.ninekey.ui.components.AppActions
import com.rkexus.ninekey.ui.launch.GameLaunchOverlay
import com.rkexus.ninekey.ui.launch.GameLauncher
import com.rkexus.ninekey.ui.launch.LocalGameLauncher
import com.rkexus.ninekey.ui.splash.SplashScreen
import com.rkexus.ninekey.ui.theme.NineKeyTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The single NineKey activity. A FragmentActivity (AppCompat) because the core's game list
 * lives in an activity-scoped ViewModel the bridge reaches through it. Also opened by other
 * apps: sharing a JAR/JAD file, or "Open with" in a file manager, imports it.
 */
@AndroidEntryPoint
class NineKeyActivity : AppCompatActivity() {

    @Inject lateinit var bridge: NineKeyBridge

    private val snackbar = SnackbarHostState()

    /** Starts games with the cover-to-Starting-screen motion. */
    private val launcher: GameLauncher = GameLauncher { game ->
        lifecycleScope.launch {
            runCatching { bridge.launch(game) }.onFailure { launcher.finish() }
        }
    }

    /** A game that couldn't start or stopped, waiting for the app to show it. */
    private val gameFailure = MutableStateFlow<GameFailure?>(null)

    private val pickFiles = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        bridge.importGames(uris)
    }

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null && bridge.importFolder(tree) == 0) {
            lifecycleScope.launch { snackbar.showSnackbar("No JAR or JAD files in that folder") }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // NineKey is always dark: light status and navigation bar icons, whatever the system theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // The bottom navigation bar draws behind the gesture/3-button bar itself; no system scrim.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        bridge.attach(this)
        val appActions = AppActions(
            importFiles = { pickFiles.launch(GAME_MIME_TYPES) },
            importFolder = { pickFolder.launch(null) },
            gameShortcutIntent = ::shortcutIntent,
        )
        setContent {
            val settings by bridge.appSettings.collectAsStateWithLifecycle(null)
            val failure by gameFailure.collectAsStateWithLifecycle()
            // Splash (design 01) only when the app starts from scratch, and only until the
            // theme and the game list have loaded, so it never slows NineKey down.
            var splash by remember { mutableStateOf(!splashShown) }
            if (splash) LaunchedEffect(Unit) {
                withTimeoutOrNull(SPLASH_MAX_MS) {
                    bridge.appSettings.first()
                    bridge.games.first()
                }
                splashShown = true
                splash = false
            }
            NineKeyTheme(settings ?: AppSettings()) {
                CompositionLocalProvider(LocalGameLauncher provides launcher) {
                    Box {
                        NineKeyApp(appActions, snackbar, failure, onGameFailureShown = { gameFailure.value = null })
                        launcher.current?.let { GameLaunchOverlay(it, onTimeout = launcher::finish) }
                        AnimatedVisibility(splash, enter = EnterTransition.None, exit = fadeOut(tween(SPLASH_FADE_MS))) {
                            SplashScreen()
                        }
                    }
                }
            }
        }
        if (savedInstanceState == null) {
            handleGameFailure(intent)
            handleShortcut(intent)
            handleIncomingFiles(intent)
        }
    }

    override fun onStop() {
        super.onStop()
        // The game screen covers the app now: coming back shows the app as it was.
        launcher.finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleGameFailure(intent)
        handleShortcut(intent)
        handleIncomingFiles(intent)
    }

    /** Files shared to NineKey or opened with it: straight into the import (design 02). */
    private fun handleIncomingFiles(intent: Intent) {
        val uris = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return
        }
        intent.action = null // don't import again on recreation
        if (uris.isEmpty()) {
            lifecycleScope.launch { snackbar.showSnackbar("Nothing to import") }
        } else {
            bridge.importGames(uris)
        }
    }

    /** The game process sends the app back here when a game couldn't start or stopped (design 18). */
    private fun handleGameFailure(intent: Intent) {
        val failure = GameFailure.from(intent) ?: return
        intent.action = null // don't show it again on recreation
        // A game that fails before its screen draws never hides the app's Starting screen.
        launcher.finish()
        gameFailure.value = failure
    }

    /** Home-screen shortcut: start the game straight away; the library stays underneath. */
    private fun handleShortcut(intent: Intent) {
        if (intent.action != ACTION_PLAY_GAME) return
        val key = intent.getStringExtra(EXTRA_GAME_KEY) ?: return
        intent.action = null // don't start it again on recreation
        lifecycleScope.launch {
            // With the Starting screen when the game list is ready; straight away otherwise.
            val game = withTimeoutOrNull(SPLASH_MAX_MS) { bridge.games.first() }?.firstOrNull { it.key == key }
            when {
                game != null -> launcher.play(game)
                !bridge.launch(key) -> snackbar.showSnackbar("That game isn\u2019t in your library any more")
            }
        }
    }

    private fun shortcutIntent(key: String) = Intent(this, NineKeyActivity::class.java)
        .setAction(ACTION_PLAY_GAME)
        .putExtra(EXTRA_GAME_KEY, key)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    private companion object {
        /** Once per process: coming back to a running app shows no splash. */
        var splashShown = false
        const val SPLASH_MAX_MS = 3_000L
        const val SPLASH_FADE_MS = 300

        const val ACTION_PLAY_GAME = "com.rkexus.ninekey.action.PLAY_GAME"
        const val EXTRA_GAME_KEY = "com.rkexus.ninekey.extra.GAME_KEY"

        // Some file managers report JARs as octet-stream, so allow any file; the core validates it.
        val GAME_MIME_TYPES = arrayOf(
            "application/java-archive",
            "application/x-java-archive",
            "text/vnd.sun.j2me.app-descriptor",
            "application/octet-stream",
            "*/*",
        )
    }
}
