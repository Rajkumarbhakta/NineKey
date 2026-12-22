package com.rkexus.ninekey.bridge

import android.content.Intent
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import com.rkexus.ninekey.bridge.game.BridgeGameActivity
import com.rkexus.ninekey.bridge.game.GameSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The single entry point from the NineKey UI into the emulator core.
 *
 * Import and play use NineKey's own screens; the core's installer and game runtime do the work.
 */
interface NineKeyBridge {
    /** Installed games with NineKey's data; emits whenever either changes. */
    val games: Flow<List<Game>>

    /**
     * Binds the bridge to the activity that hosts the UI. Call in onCreate.
     * The core's installer dialog and game launch need an activity.
     */
    fun attach(activity: FragmentActivity)

    /** The current or last import (designs 02, 03); null when there is none to show. */
    val importRun: StateFlow<ImportRun?>

    /**
     * Imports files the user picked or shared, in the background. Joins a running import.
     * Same file again is skipped; another file of an installed game updates it.
     */
    fun importGames(uris: List<Uri>)

    /** Imports every JAR/JAD/KJX file directly inside a folder the user picked. Returns how many were found. */
    fun importFolder(treeUri: Uri): Int

    /** Stops the running import after the file being installed now. */
    fun stopImport()

    /** Forgets a finished import once its result was seen. */
    fun clearImport()

    /** The current or last backup export/import; null when there is none to show. */
    val backup: StateFlow<BackupTask?>

    /** Writes the whole library (games, saves, settings, NineKey's data) as a backup zip to [target]. */
    fun exportBackup(target: Uri)

    /** Reads a NineKey or J2ME Loader backup; [backup] becomes Ready (to confirm) or Failed. */
    fun openBackup(source: Uri)

    /** Imports the backup [openBackup] read: its games replace the same games here, others stay. */
    fun importBackup()

    /** Forgets a finished backup task, or a read backup the user didn't import. */
    fun clearBackup()

    /** Where games, saves and settings are kept now, and the room on each storage. */
    suspend fun storageInfo(): StorageInfo

    /** The current or last move of the games folder; null when there is none to show. */
    val storageMove: StateFlow<StorageMove?>

    /**
     * Moves games, saves and settings to [to] (the phone or the SD card). A game left open is
     * closed first. Refused (Failed, Busy) while an import or backup runs.
     */
    fun moveStorage(to: StoragePlace)

    /** Forgets a finished move once its result was seen. */
    fun clearStorageMove()

    /** The downloadable AI HD models (Settings > Storage) and whether each is on this phone. */
    val aiModels: StateFlow<List<AiModelItem>>

    /** Asks NineKey's bucket for the current model list; [aiModels] updates when it arrives. */
    fun refreshAiModels()

    /** Starts downloading a model; it carries on if the user leaves the screen. */
    fun downloadAiModel(id: String)

    fun cancelAiModel(id: String)

    /** Deletes a model and the art it made; games set to it use AI HD. */
    fun deleteAiModel(id: String)

    suspend fun setFavourite(game: Game, favourite: Boolean)

    /**
     * Starts the game in the app's [BridgeGameActivity] (game process). A game with no settings
     * yet gets the Auto preset first.
     */
    suspend fun launch(game: Game)

    /** Starts the game with this key, if it is installed (used by home-screen shortcuts). */
    suspend fun launch(key: String): Boolean

    /** File, profile and screen facts for one game; null if it is no longer installed. */
    suspend fun details(key: String): GameDetails?

    /** The game's settings; emits again whenever they change. Null if it is no longer installed. */
    fun settings(key: String): Flow<GameSettings?>

    /**
     * Applies a preset (not [Preset.Custom]) to the game's picture settings. The game then keeps
     * its own picture settings instead of following App settings' default preset.
     */
    suspend fun applyPreset(key: String, preset: Preset)

    /** The game's picture goes back to App settings' default preset, and follows it from now on. */
    suspend fun resetSettings(key: String)

    /**
     * After a game couldn't start: starts it again with safe settings (software drawing, the
     * standard 240×320 screen, no parallel drawing). The game keeps them, shown as Custom;
     * picking a preset or Reset leaves compatibility mode. False if the game is gone.
     */
    suspend fun startInCompatibilityMode(key: String): Boolean

    /** App-wide settings; emits again when they change (in every process). */
    val appSettings: Flow<AppSettings>

    /** Changes app-wide settings; null leaves a setting as it is. */
    suspend fun changeAppSettings(
        theme: AppTheme? = null,
        dynamicColor: Boolean? = null,
        defaultPreset: Preset? = null,
        haptics: Boolean? = null,
        libraryView: LibraryView? = null,
        highContrastKeypad: Boolean? = null,
        keypadTextSize: KeypadTextSize? = null,
    )

    /**
     * Changes single settings; null leaves a setting as it is. Changing scaling or the filter by
     * hand makes the preset [Preset.Custom] unless the result still matches the current preset.
     */
    suspend fun changeSettings(
        key: String,
        scaling: Scaling? = null,
        filter: Filter? = null,
        vibration: Boolean? = null,
        showFrameRate: Boolean? = null,
        hdGraphics: HdGraphics? = null,
        internet: Boolean? = null,
        phoneSkin: PhoneSkin? = null,
        /**
         * The screen the game draws on. The picture settings are fitted to it again (a preset stays
         * a preset), and a landscape size turns the game to landscape. Applies when the game next starts.
         */
        screenSize: ScreenSize? = null,
    )

    /**
     * Removes the game from NineKey: its installed files, settings and NineKey data, and its
     * saved progress unless [keepSaves]. The file the user imported from is never touched.
     */
    suspend fun remove(game: Game, keepSaves: Boolean)

    /**
     * Asks the launcher to pin a shortcut for the game. [launchIntent] is what the shortcut
     * opens (the app decides which activity). Returns false if the launcher can't pin.
     */
    suspend fun addToHomeScreen(game: Game, launchIntent: Intent): Boolean

    /**
     * NineKey's keypad for a game ([key]) or the shared one all games start with (null key).
     * A game without its own layout gets the shared one; emits again when either changes.
     */
    fun keypad(key: String?, orientation: KeypadOrientation): Flow<GameKeypad>

    /** Saves the game's own layout ([key]), or the shared one (null key). */
    suspend fun saveKeypad(key: String?, orientation: KeypadOrientation, layout: KeypadLayout)

    /** A game goes back to the shared layout; the shared one (null key) back to NineKey's built-in one. */
    suspend fun resetKeypad(key: String?, orientation: KeypadOrientation)

    /** In the game process: the running game, for the in-game overlay. Call once, in onCreate. */
    fun openSession(activity: BridgeGameActivity): GameSession
}
