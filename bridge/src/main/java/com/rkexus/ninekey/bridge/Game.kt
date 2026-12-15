package com.rkexus.ninekey.bridge

/** A game in the library, as the NineKey UI sees it. Core types never leave the bridge. */
data class Game(
    val id: Int,
    val title: String,
    val vendor: String,
    val version: String,
    /** Absolute path to the game's icon PNG, or null if it has none. */
    val iconPath: String?,
    internal val corePath: String,
)
