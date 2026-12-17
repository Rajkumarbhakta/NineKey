package com.rkexus.ninekey.bridge.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

/**
 * The fingerprint (SHA-256) of the JAR each game was installed from, so importing the same
 * file again is recognised. Filled on import, and for older games on the next import.
 */
@Entity(tableName = "game_file")
internal data class GameFile(
    @PrimaryKey val gameKey: String,
    val sha256: String,
)

@Dao
internal interface GameFileDao {
    @Query("SELECT * FROM game_file")
    suspend fun all(): List<GameFile>

    @Upsert
    suspend fun save(file: GameFile)

    @Query("DELETE FROM game_file WHERE gameKey = :key")
    suspend fun delete(key: String)
}
