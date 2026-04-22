package com.touchtune.app.di

import com.touchtune.app.data.repository.AudioRepository
import com.touchtune.app.data.repository.AudioRepositoryImpl
import com.touchtune.app.data.repository.AuthRecordRepository
import com.touchtune.app.data.repository.AuthRecordRepositoryImpl
import com.touchtune.app.data.repository.UserRepository
import com.touchtune.app.data.repository.UserRepositoryImpl
import com.touchtune.app.data.repository.VoiceprintRepository
import com.touchtune.app.data.repository.VoiceprintRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindUserRepository(impl: UserRepositoryImpl): UserRepository

    @Binds
    @Singleton
    abstract fun bindVoiceprintRepository(impl: VoiceprintRepositoryImpl): VoiceprintRepository

    @Binds
    @Singleton
    abstract fun bindAudioRepository(impl: AudioRepositoryImpl): AudioRepository

    @Binds
    @Singleton
    abstract fun bindAuthRecordRepository(impl: AuthRecordRepositoryImpl): AuthRecordRepository
}
