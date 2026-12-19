package com.rkexus.ninekey.bridge.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

@Database(
    entities = [GameMeta::class, KeypadLayoutRow::class, GameFile::class, AppSettingsRow::class],
    version = 8,
    exportSchema = false,
)
internal abstract class NineKeyDatabase : RoomDatabase() {
    abstract fun appSettingsDao(): AppSettingsDao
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

/**
 * v5: App settings, and which games' settings were changed by hand. A game whose stored preset
 * is not Auto was picked by hand; other hand changes are found when the game next starts.
 */
internal val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE game_meta ADD COLUMN `lookTuned` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE game_meta ADD COLUMN `vibrationTuned` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("UPDATE game_meta SET lookTuned = 1 WHERE preset IS NOT NULL AND preset != 'Auto'")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `app_settings` (`id` INTEGER NOT NULL, `theme` TEXT NOT NULL, " +
                "`dynamicColor` INTEGER NOT NULL, `defaultPreset` TEXT NOT NULL, `haptics` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
    }
}

internal val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE game_meta ADD COLUMN `compatibilityMode` INTEGER NOT NULL DEFAULT 0")
    }
}

/** v7: grid or list view for the Library and Favourites (app settings). */
internal val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE app_settings ADD COLUMN `libraryView` TEXT NOT NULL DEFAULT 'Grid'")
    }
}

/** v8: high-contrast keypad and keypad text size (app settings). */
internal val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE app_settings ADD COLUMN `highContrastKeypad` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE app_settings ADD COLUMN `keypadTextSize` TEXT NOT NULL DEFAULT 'Default'")
    }
}
