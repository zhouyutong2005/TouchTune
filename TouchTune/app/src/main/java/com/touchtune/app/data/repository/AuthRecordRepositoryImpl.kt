package com.touchtune.app.data.repository

import com.touchtune.app.data.local.dao.AuthRecordDao
import com.touchtune.app.data.local.entity.AuthRecordEntity
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.model.AuthRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 认证记录存储库接口 */
interface AuthRecordRepository {
    suspend fun saveRecord(record: AuthRecord): Result<Unit>
    suspend fun getRecentRecords(userId: Long, limit: Int = 50): List<AuthRecord>
    suspend fun getRecordsByResult(userId: Long, isSuccess: Boolean): List<AuthRecord>
    fun observeRecentRecords(userId: Long): Flow<List<AuthRecord>>
    suspend fun getRecordCount(userId: Long): Int
    suspend fun findRecordById(recordId: Long): AuthRecord?
}

@Singleton
class AuthRecordRepositoryImpl @Inject constructor(
    private val authRecordDao: AuthRecordDao
) : AuthRecordRepository {

    override suspend fun saveRecord(record: AuthRecord): Result<Unit> {
        return try {
            val entity = AuthRecordEntity(
                userId = record.userId,
                timestamp = record.timestamp,
                isSuccess = record.isSuccess,
                confidence = record.confidence,
                waveformJson = record.waveformData?.let { data ->
                    "[${data.joinToString(",")}]"
                },
                mfccJson = record.mfccData?.let { matrix ->
                    serializeMfcc(matrix)
                },
                inferenceTimeMs = record.inferenceTimeMs
            )
            authRecordDao.insert(entity)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(AppError.StorageError.DatabaseError)
        }
    }

    override suspend fun getRecentRecords(userId: Long, limit: Int): List<AuthRecord> =
        authRecordDao.findRecentByUserId(userId, limit).map { it.toDomain() }

    override suspend fun getRecordsByResult(userId: Long, isSuccess: Boolean): List<AuthRecord> =
        authRecordDao.findByResult(userId, isSuccess).map { it.toDomain() }

    override fun observeRecentRecords(userId: Long): Flow<List<AuthRecord>> =
        authRecordDao.observeRecentByUserId(userId).map { list -> list.map { it.toDomain() } }

    override suspend fun getRecordCount(userId: Long): Int =
        authRecordDao.countByUserId(userId)

    override suspend fun findRecordById(recordId: Long): AuthRecord? =
        authRecordDao.findById(recordId)?.toDomain()

    private fun AuthRecordEntity.toDomain() = AuthRecord(
        id = id,
        userId = userId,
        timestamp = timestamp,
        isSuccess = isSuccess,
        confidence = confidence,
        waveformData = waveformJson?.let { parseWaveformJson(it) },
        mfccData = mfccJson?.let { parseMfccJson(it) },
        inferenceTimeMs = inferenceTimeMs
    )

    private fun parseWaveformJson(json: String): FloatArray? {
        return try {
            val trimmed = json.trim().removePrefix("[").removeSuffix("]")
            if (trimmed.isEmpty()) return null
            trimmed.split(",").map { it.trim().toFloat() }.toFloatArray()
        } catch (e: Exception) {
            null
        }
    }

    private fun serializeMfcc(matrix: Array<FloatArray>): String {
        val sb = StringBuilder("[")
        matrix.forEachIndexed { i, frame ->
            if (i > 0) sb.append(",")
            sb.append("[")
            frame.forEachIndexed { j, v ->
                if (j > 0) sb.append(",")
                sb.append(v)
            }
            sb.append("]")
        }
        sb.append("]")
        return sb.toString()
    }

    private fun parseMfccJson(json: String): Array<FloatArray>? {
        return try {
            val trimmed = json.trim().removePrefix("[").removeSuffix("]")
            if (trimmed.isEmpty()) return null
            trimmed.split("],[").map { frameStr ->
                frameStr.trim().removePrefix("[").removeSuffix("]")
                    .split(",").map { it.trim().toFloat() }.toFloatArray()
            }.toTypedArray()
        } catch (e: Exception) {
            null
        }
    }
}
