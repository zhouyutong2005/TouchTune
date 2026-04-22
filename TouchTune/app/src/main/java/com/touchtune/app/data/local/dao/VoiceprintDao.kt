package com.touchtune.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.touchtune.app.data.local.entity.VoiceprintTemplateEntity

@Dao
interface VoiceprintDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(template: VoiceprintTemplateEntity): Long

    @Query("SELECT * FROM voiceprint_templates WHERE user_id = :userId LIMIT 1")
    suspend fun findByUserId(userId: Long): VoiceprintTemplateEntity?

    @Query("DELETE FROM voiceprint_templates WHERE user_id = :userId")
    suspend fun deleteByUserId(userId: Long)

    @Query("SELECT COUNT(*) FROM voiceprint_templates WHERE user_id = :userId")
    suspend fun countByUserId(userId: Long): Int
}
