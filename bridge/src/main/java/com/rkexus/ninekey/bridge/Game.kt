package com.rkexus.ninekey.bridge

/** A game in the library, as the NineKey UI sees it. Core types never leave the bridge. */
data class Game(
    /** Stable id for this game (the core's install folder name). */
    val key: String,
    val title: String,
    val vendor: String,
    val version: String,
    /** Absolute path to the game's icon PNG, or null if it has none. */
    val iconPath: String?,
    val isFavourite: Boolean = false,
    /** Epoch millis of the last launch from NineKey, or null. */
    val lastPlayedAt: Long? = null,
    /** Total time played in NineKey, in milliseconds. */
    val playTimeMs: Long = 0,
)
