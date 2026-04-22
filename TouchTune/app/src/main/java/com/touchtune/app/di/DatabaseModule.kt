package com.touchtune.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.google.gson.Gson
import com.touchtune.app.data.local.AppDatabase
import com.touchtune.app.data.local.PreferenceStore
import com.touchtune.app.data.local.PreferenceStoreImpl
import com.touchtune.app.data.local.dao.AudioFileDao
import com.touchtune.app.data.local.dao.AuthRecordDao
import com.touchtune.app.data.local.dao.UserDao
import com.touchtune.app.data.local.dao.VoiceprintDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "touchtune_prefs")

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "touchtune.db"
        )
        .addMigrations(AppDatabase.MIGRATION_1_2)
        .build()

    @Provides
    fun provideUserDao(db: AppDatabase): UserDao = db.userDao()

    @Provides
    fun provideVoiceprintDao(db: AppDatabase): VoiceprintDao = db.voiceprintDao()

    @Provides
    fun provideAudioFileDao(db: AppDatabase): AudioFileDao = db.audioFileDao()

    @Provides
    fun provideAuthRecordDao(db: AppDatabase): AuthRecordDao = db.authRecordDao()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.dataStore

    @Provides
    @Singleton
    fun providePreferenceStore(impl: PreferenceStoreImpl): PreferenceStore = impl

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()
}
