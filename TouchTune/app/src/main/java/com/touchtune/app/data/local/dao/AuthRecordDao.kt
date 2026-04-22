package com.touchtune.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.touchtune.app.data.local.entity.AuthRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AuthRecordDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(record: AuthRecordEntity): Long

    /** 查询最近 N 条认证记录（按时间倒序） */
    @Query("SELECT * FROM auth_records WHERE user_id = :userId ORDER BY timestamp DESC LIMIT :limit")
    suspend fun findRecentByUserId(userId: Long, limit: Int = 50): List<AuthRecordEntity>

    /** 按认证结果筛选 */
    @Query("SELECT * FROM auth_records WHERE user_id = :userId AND is_success = :isSuccess ORDER BY timestamp DESC LIMIT 50")
    suspend fun findByResult(userId: Long, isSuccess: Boolean): List<AuthRecordEntity>

    /** 实时观察最近 50 条记录 */
    @Query("SELECT * FROM auth_records WHERE user_id = :userId ORDER BY timestamp DESC LIMIT 50")
    fun observeRecentByUserId(userId: Long): Flow<List<AuthRecordEntity>>

    @Query("SELECT COUNT(*) FROM auth_records WHERE user_id = :userId")
    suspend fun countByUserId(userId: Long): Int

    @Query("SELECT * FROM auth_records WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): AuthRecordEntity?
}
