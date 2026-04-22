package com.touchtune.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.touchtune.app.data.local.entity.AudioFileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioFileDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(audio: AudioFileEntity): Long

    @Query("SELECT * FROM audio_files WHERE user_id = :userId ORDER BY created_at DESC")
    fun observeByUserId(userId: Long): Flow<List<AudioFileEntity>>

    @Query("SELECT * FROM audio_files WHERE user_id = :userId ORDER BY created_at DESC")
    suspend fun findByUserId(userId: Long): List<AudioFileEntity>

    @Query("SELECT * FROM audio_files WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): AudioFileEntity?

    @Query("DELETE FROM audio_files WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM audio_files WHERE user_id = :userId")
    suspend fun countByUserId(userId: Long): Int
}
