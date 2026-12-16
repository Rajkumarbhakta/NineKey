package com.rkexus.ninekey

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.lifecycle.lifecycleScope
import com.rkexus.ninekey.bridge.NineKeyBridge
import com.rkexus.ninekey.ui.NineKeyApp
import com.rkexus.ninekey.ui.components.AppActions
import com.rkexus.ninekey.ui.theme.NineKeyTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The single NineKey activity. AppCompatActivity (not ComponentActivity) because the
 * core's installer is still a DialogFragment shown through the bridge.
 */
@AndroidEntryPoint
class NineKeyActivity : AppCompatActivity() {

    @Inject lateinit var bridge: NineKeyBridge

    private val snackbar = SnackbarHostState()

    private val pickFiles = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        bridge.importGames(uris)
    }

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null && bridge.importFolder(tree) == 0) {
            lifecycleScope.launch { snackbar.showSnackbar("No JAR or JAD files in that folder") }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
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
            NineKeyTheme {
                NineKeyApp(appActions, snackbar)
            }
        }
        if (savedInstanceState == null) handleShortcut(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcut(intent)
    }

    /** Home-screen shortcut: start the game straight away; the library stays underneath. */
    private fun handleShortcut(intent: Intent) {
        if (intent.action != ACTION_PLAY_GAME) return
        val key = intent.getStringExtra(EXTRA_GAME_KEY) ?: return
        intent.action = null // don't start it again on recreation
        lifecycleScope.launch {
            if (!bridge.launch(key)) snackbar.showSnackbar("That game isn\u2019t in your library any more")
        }
    }

    private fun shortcutIntent(key: String) = Intent(this, NineKeyActivity::class.java)
        .setAction(ACTION_PLAY_GAME)
        .putExtra(EXTRA_GAME_KEY, key)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    private companion object {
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
