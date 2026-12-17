package com.rkexus.ninekey.bridge.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** NineKey's own per-game data. The core's database is never written by NineKey. */
@Entity(tableName = "game_meta")
internal data class GameMeta(
    /** The core's install folder name for the game (stable across app restarts). */
    @PrimaryKey val gameKey: String,
    val favourite: Boolean = false,
    /** Epoch millis of the last launch, or null if never launched from NineKey. */
    val lastPlayedAt: Long? = null,
    /** Total time played, measured in the game process while the game is on screen and not paused. */
    val playTimeMs: Long = 0,
    /** The [com.rkexus.ninekey.bridge.Preset] name the user picked, or null if never picked. */
    val preset: String? = null,
    /** The picture (preset, scaling, filter) was changed by hand; otherwise it follows App settings. */
    @ColumnInfo(defaultValue = "0") val lookTuned: Boolean = false,
    /** Key vibration was changed by hand; otherwise it follows App settings. */
    @ColumnInfo(defaultValue = "0") val vibrationTuned: Boolean = false,
    /** Started with the safe settings of compatibility mode, after it couldn't start. */
    @ColumnInfo(defaultValue = "0") val compatibilityMode: Boolean = false,
)
