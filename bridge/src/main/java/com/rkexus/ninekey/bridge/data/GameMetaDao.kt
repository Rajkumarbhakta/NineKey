package com.rkexus.ninekey.bridge.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface GameMetaDao {
    @Query("SELECT * FROM game_meta")
    fun observeAll(): Flow<List<GameMeta>>

    @Query("SELECT * FROM game_meta")
    suspend fun all(): List<GameMeta>

    /** Writes the whole row (backup import). */
    @Upsert
    suspend fun save(meta: GameMeta)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(meta: GameMeta)

    @Query("UPDATE game_meta SET favourite = :favourite WHERE gameKey = :key")
    suspend fun updateFavourite(key: String, favourite: Boolean)

    @Query("UPDATE game_meta SET lastPlayedAt = :at WHERE gameKey = :key")
    suspend fun updateLastPlayed(key: String, at: Long)

    @Query("SELECT * FROM game_meta WHERE gameKey = :key")
    fun observe(key: String): Flow<GameMeta?>

    @Query("SELECT * FROM game_meta WHERE gameKey = :key")
    suspend fun get(key: String): GameMeta?

    @Query("UPDATE game_meta SET preset = :preset WHERE gameKey = :key")
    suspend fun updatePreset(key: String, preset: String?)

    @Query("UPDATE game_meta SET lookTuned = :tuned WHERE gameKey = :key")
    suspend fun setLookTuned(key: String, tuned: Boolean)

    @Query("UPDATE game_meta SET vibrationTuned = :tuned WHERE gameKey = :key")
    suspend fun setVibrationTuned(key: String, tuned: Boolean)

    @Query("UPDATE game_meta SET compatibilityMode = :on WHERE gameKey = :key")
    suspend fun setCompatibilityMode(key: String, on: Boolean)

    /** Adds play time measured in the game process. */
    @Query("UPDATE game_meta SET playTimeMs = playTimeMs + :ms WHERE gameKey = :key")
    suspend fun addPlayTime(key: String, ms: Long)

    /**
     * Changes nothing, but tells observers (in every process) that the game's settings changed,
     * so screens showing them read the core's config again.
     */
    @Query("UPDATE game_meta SET preset = preset WHERE gameKey = :key")
    suspend fun touch(key: String)

    @Query("DELETE FROM game_meta WHERE gameKey = :key")
    suspend fun delete(key: String)
}
