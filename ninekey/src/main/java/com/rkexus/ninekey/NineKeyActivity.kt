package com.rkexus.ninekey

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.lifecycle.lifecycleScope
import com.rkexus.ninekey.bridge.NineKeyBridge
import com.rkexus.ninekey.ui.NineKeyApp
import com.rkexus.ninekey.ui.components.ImportActions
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
        bridge.attach(this)
        val importActions = ImportActions(
            importFiles = { pickFiles.launch(GAME_MIME_TYPES) },
            importFolder = { pickFolder.launch(null) },
        )
        setContent {
            NineKeyTheme {
                NineKeyApp(importActions, snackbar)
            }
        }
    }

    private companion object {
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
