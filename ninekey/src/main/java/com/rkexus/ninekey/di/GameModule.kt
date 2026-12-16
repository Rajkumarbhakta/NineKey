package com.rkexus.ninekey.di

import com.rkexus.ninekey.bridge.game.BridgeGameActivity
import com.rkexus.ninekey.bridge.game.GameActivityClass
import com.rkexus.ninekey.game.GameActivity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object GameModule {
    /** The bridge starts games in NineKey's game screen. */
    @Provides
    @GameActivityClass
    fun gameActivity(): Class<out BridgeGameActivity> = GameActivity::class.java
}
