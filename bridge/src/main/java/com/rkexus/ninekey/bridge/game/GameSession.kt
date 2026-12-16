package com.rkexus.ninekey.bridge.game

import kotlinx.coroutines.flow.StateFlow

/** The running game, as the in-game overlay sees it. Lives in the game process. */
interface GameSession {
    val key: String
    val title: String
    /** Absolute path to the game's icon PNG, or null. */
    val iconPath: String?

    /** True once the game has shown its first screen (the Starting screen can go). */
    val started: StateFlow<Boolean>

    /** True while the pause menu holds the game. */
    val paused: StateFlow<Boolean>

    /** The keypad edit mode while the keypad is being edited, else null. */
    val keypadEdit: StateFlow<KeypadEditMode?>

    /** Whether the game has an on-screen keypad to edit. */
    val hasKeypad: Boolean

    /** Time played in this session: only while the game is on screen and not paused. */
    fun playedMs(): Long

    /** Holds the game: it is told it is hidden, as when the user leaves the app. Time stops. */
    fun pause()

    /**
     * Lets the game run again. Picture settings changed meanwhile (scaling, filter) are applied
     * now, by restarting the game's drawing surface.
     */
    fun resume()

    /** Saves the game screen to Pictures/NineKey. Returns false if it couldn't. */
    suspend fun takeScreenshot(): Boolean

    /** Starts (or switches) keypad editing; the game stays held while editing. */
    fun editKeypad(mode: KeypadEditMode)

    /** Saves the edited keypad layout and lets the game run again. */
    fun finishKeypadEdit()

    /** Closes the game the way the core does (the game may save on the way out). */
    fun exit()
}

enum class KeypadEditMode {
    /** Drag keys to new places. */
    Move,

    /** Change the size of key groups. */
    Resize,
}
