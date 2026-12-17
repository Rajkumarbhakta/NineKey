package com.rkexus.ninekey.bridge.di

import android.content.Context
import androidx.room.Room
import com.rkexus.ninekey.bridge.CoreBridge
import com.rkexus.ninekey.bridge.NineKeyBridge
import com.rkexus.ninekey.bridge.data.AppSettingsDao
import com.rkexus.ninekey.bridge.data.GameFileDao
import com.rkexus.ninekey.bridge.data.GameMetaDao
import com.rkexus.ninekey.bridge.data.KeypadLayoutDao
import com.rkexus.ninekey.bridge.data.MIGRATION_1_2
import com.rkexus.ninekey.bridge.data.MIGRATION_2_3
import com.rkexus.ninekey.bridge.data.MIGRATION_3_4
import com.rkexus.ninekey.bridge.data.MIGRATION_4_5
import com.rkexus.ninekey.bridge.data.MIGRATION_5_6
import com.rkexus.ninekey.bridge.data.MIGRATION_6_7
import com.rkexus.ninekey.bridge.data.MIGRATION_7_8
import com.rkexus.ninekey.bridge.data.NineKeyDatabase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class BridgeModule {

    @Binds
    abstract fun bindBridge(impl: CoreBridge): NineKeyBridge

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): NineKeyDatabase =
            Room.databaseBuilder(context, NineKeyDatabase::class.java, "ninekey.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                // The game process writes play time; the library process must see it.
                .enableMultiInstanceInvalidation()
                .build()

        @Provides
        fun provideGameMetaDao(db: NineKeyDatabase): GameMetaDao = db.gameMetaDao()

        @Provides
        fun provideKeypadLayoutDao(db: NineKeyDatabase): KeypadLayoutDao = db.keypadLayoutDao()

        @Provides
        fun provideAppSettingsDao(db: NineKeyDatabase): AppSettingsDao = db.appSettingsDao()

        @Provides
        fun provideGameFileDao(db: NineKeyDatabase): GameFileDao = db.gameFileDao()
    }
}
