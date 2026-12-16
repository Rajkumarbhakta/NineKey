package com.rkexus.ninekey.bridge.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface GameMetaDao {
    @Query("SELECT * FROM game_meta")
    fun observeAll(): Flow<List<GameMeta>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(meta: GameMeta)

    @Query("UPDATE game_meta SET favourite = :favourite WHERE gameKey = :key")
    suspend fun updateFavourite(key: String, favourite: Boolean)

    @Query("UPDATE game_meta SET lastPlayedAt = :at WHERE gameKey = :key")
    suspend fun updateLastPlayed(key: String, at: Long)

    @Query("DELETE FROM game_meta WHERE gameKey = :key")
    suspend fun delete(key: String)
}
