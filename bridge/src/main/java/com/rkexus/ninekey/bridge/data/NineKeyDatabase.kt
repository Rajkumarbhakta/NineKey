package com.rkexus.ninekey.bridge.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [GameMeta::class], version = 1, exportSchema = false)
internal abstract class NineKeyDatabase : RoomDatabase() {
    abstract fun gameMetaDao(): GameMetaDao
}
