package com.rkexus.ninekey.bridge.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

@Database(entities = [GameMeta::class, KeypadLayoutRow::class, GameFile::class], version = 4, exportSchema = false)
internal abstract class NineKeyDatabase : RoomDatabase() {
    abstract fun gameMetaDao(): GameMetaDao
    abstract fun keypadLayoutDao(): KeypadLayoutDao
    abstract fun gameFileDao(): GameFileDao
}

/** v2: the preset the user picked for each game. */
internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE game_meta ADD COLUMN preset TEXT")
    }
}

/** v3: NineKey's keypad layouts (shared and per game, per orientation). */
internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `keypad_layout` (`scope` TEXT NOT NULL, `orientation` TEXT NOT NULL, " +
                "`json` TEXT NOT NULL, PRIMARY KEY(`scope`, `orientation`))",
        )
    }
}

/** v4: fingerprints of the files games were installed from (duplicate detection on import). */
internal val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `game_file` (`gameKey` TEXT NOT NULL, `sha256` TEXT NOT NULL, PRIMARY KEY(`gameKey`))",
        )
    }
}
