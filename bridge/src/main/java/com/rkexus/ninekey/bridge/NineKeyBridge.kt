package com.rkexus.ninekey.bridge

import android.net.Uri
import kotlinx.coroutines.flow.Flow

/**
 * The single entry point from the NineKey UI into the emulator core.
 *
 * Week-1 spike: a stub that wraps the core's existing install and launch code
 * (see [CoreBridge]). Later it will grow the real import, settings and overlay APIs.
 */
interface NineKeyBridge {
    /** Installed games; emits again whenever the library changes. */
    val games: Flow<List<Game>>

    /** Prepares the core's working folder and game database. Call once before anything else. */
    fun start()

    /** Imports a JAR/JAD the user picked. Spike: shows the core's own installer dialog. */
    fun importGame(uri: Uri)

    /** Starts the game. The first launch of a game opens the core's settings screen. */
    fun launch(game: Game)
}
