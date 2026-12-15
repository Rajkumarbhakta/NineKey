package com.rkexus.ninekey

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.CoreBridge
import com.rkexus.ninekey.bridge.NineKeyBridge
import com.rkexus.ninekey.ui.theme.NineKeyTheme

/**
 * Week-1 spike screen: import a game and launch it, using only [NineKeyBridge].
 * AppCompatActivity (not ComponentActivity) because the core's installer is a DialogFragment.
 */
class LibraryActivity : AppCompatActivity() {

    private lateinit var bridge: NineKeyBridge

    private val pickGame = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) bridge.importGame(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        bridge = CoreBridge(this).also { it.start() }
        val gamesFlow = bridge.games

        setContent {
            NineKeyTheme {
                val games by gamesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                LibraryScreen(
                    games = games,
                    onImport = { pickGame.launch(GAME_MIME_TYPES) },
                    onPlay = bridge::launch,
                )
            }
        }
    }

    private companion object {
        // Some file managers report JARs as octet-stream, so allow any file and let the core validate it.
        val GAME_MIME_TYPES = arrayOf(
            "application/java-archive",
            "application/x-java-archive",
            "text/vnd.sun.j2me.app-descriptor",
            "application/octet-stream",
            "*/*",
        )
    }
}
