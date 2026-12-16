package com.rkexus.ninekey.bridge.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

@Database(entities = [GameMeta::class], version = 2, exportSchema = false)
internal abstract class NineKeyDatabase : RoomDatabase() {
    abstract fun gameMetaDao(): GameMetaDao
}

/** v2: the preset the user picked for each game. */
internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE game_meta ADD COLUMN preset TEXT")
    }
}
