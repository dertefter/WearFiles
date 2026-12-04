package com.dertefter.wearfiles.di

import com.dertefter.wearable.data.repository.MusicPlayer
import com.dertefter.wearfiles.player.Media3MusicPlayerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlayerModule {

    @Binds
    @Singleton
    abstract fun bindMusicPlayer(
        impl: Media3MusicPlayerImpl
    ): MusicPlayer
}
