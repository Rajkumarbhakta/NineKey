package com.rkexus.ninekey.bridge.game

import android.graphics.Bitmap
import com.rkexus.ninekey.bridge.GameKey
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

    /** True while NineKey's keypad editor is open; the game is held meanwhile. */
    val editingKeypad: StateFlow<Boolean>

    /**
     * True while the game shows a screen it draws itself, where NineKey's keypad works. Menus
     * some games build from standard lists and forms are the core's own screens, without it.
     */
    val keypadUsable: StateFlow<Boolean>

    /** True once the game has tried to go online while its internet switch is off (so the player can be told once). */
    val internetBlocked: StateFlow<Boolean>

    /** The size in pixels of the screen the game draws on (null until it shows one). */
    val gameScreen: StateFlow<GameScreen?>

    /** AI HD's work on this start; always [AiArt.Idle] for other HD graphics settings. */
    val aiArt: StateFlow<AiArt>

    /**
     * The list, form, text box or alert the game shows instead of drawing itself, for NineKey to
     * show as its own sheet; null while the game draws its screen (or shows a form NineKey can't).
     */
    val form: StateFlow<GameForm?>

    /** The game's last drawn picture, kept behind [form] while it shows; null if there's none. */
    val formBackdrop: StateFlow<Bitmap?>

    /** The player's input on [form]: passed to the game as if made on its own screen. */
    fun formAction(action: FormAction)

    /** True while the game's sound is off (the pause menu's Mute). Sound comes back when the game next starts. */
    val muted: StateFlow<Boolean>

    /** Turns all the game's sound off or back on, without the game knowing. */
    fun setMuted(muted: Boolean)

    /**
     * Whether the game can be fast-forwarded: its clock goes through NineKey's, which is the case
     * for games imported since fast-forward came in (older ones need importing again). False
     * until known.
     */
    val canFastForward: StateFlow<Boolean>

    /** True while the game runs at twice its speed. Normal speed again when the game next starts. */
    val fastForward: StateFlow<Boolean>

    /** Runs the game at twice its speed, or at normal speed. Does nothing if not [canFastForward]. */
    fun setFastForward(on: Boolean)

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

    /** The game's screen as it looks now (for the keypad editor's preview), or null. */
    suspend fun snapshot(): Bitmap?

    /**
     * Keeps [dp] free at the bottom of the screen in portrait (0 for none): the game's picture,
     * when fitted, gets smaller to leave it, for a pad that fills the space under the game.
     */
    fun keepRoomBelowGame(dp: Float)

    /**
     * Keeps [above] dp free above the game's picture (under the menu strip in portrait), [aside]
     * dp on each side of it and [below] dp under it (0 for none): the room a phone skin's handset
     * needs. The picture moves, and a fitted one gets smaller, to leave it.
     */
    fun keepRoomAroundGame(above: Float, aside: Float, below: Float = 0f)

    /** Presses a key in the game (from NineKey's keypad); held keys repeat like the core's keypad. */
    fun pressKey(key: GameKey)

    fun releaseKey(key: GameKey)

    /** Holds the game while the keypad editor is open. */
    fun openKeypadEditor()

    /** Lets the game run again after the keypad editor closes. */
    fun closeKeypadEditor()

    /** Closes the game the way the core does (the game may save on the way out). */
    fun exit()
}

/** What AI HD is doing while the game runs. */
sealed interface AiArt {
    /** Nothing to show: not AI HD, or all the art loaded so far is ready. */
    data object Idle : AiArt

    /**
     * Redrawing the game's art: [percent] of what the game has loaded so far, and about how
     * many [minutesLeft] that takes on this phone (null until enough pictures are made to tell).
     */
    data class Making(val percent: Int, val minutesLeft: Int? = null) : AiArt

    /** This phone's GPU can't run the AI model: the game uses Pixel-art HD instead. */
    data object Unavailable : AiArt
}

/** The game's own screen size, as the game sees it. */
data class GameScreen(val width: Int, val height: Int)

