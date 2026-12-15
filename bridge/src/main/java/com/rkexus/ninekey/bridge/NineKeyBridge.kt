package com.rkexus.ninekey.bridge

import android.net.Uri
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.Flow

/**
 * The single entry point from the NineKey UI into the emulator core.
 *
 * Import and launch still use the core's own screens (installer dialog, first-launch
 * settings); NineKey replaces those in later steps.
 */
interface NineKeyBridge {
    /** Installed games with NineKey's data; emits whenever either changes. */
    val games: Flow<List<Game>>

    /**
     * Binds the bridge to the activity that hosts the UI. Call in onCreate.
     * The core's installer dialog and game launch need an activity.
     */
    fun attach(activity: FragmentActivity)

    /** Imports JAR/JAD files the user picked (one or many). */
    fun importGames(uris: List<Uri>)

    /** Imports every JAR/JAD/KJX file directly inside a folder the user picked. Returns how many were found. */
    fun importFolder(treeUri: Uri): Int

    suspend fun setFavourite(game: Game, favourite: Boolean)

    /** Starts the game. The first launch of a game opens the core's settings screen. */
    suspend fun launch(game: Game)
}
