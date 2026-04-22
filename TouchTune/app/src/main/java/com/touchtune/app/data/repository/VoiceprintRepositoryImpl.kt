package com.touchtune.app.data.repository

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.touchtune.app.data.local.dao.VoiceprintDao
import com.touchtune.app.data.local.entity.VoiceprintTemplateEntity
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.model.FeatureMatrix
import com.touchtune.app.domain.model.VoiceprintTemplate
import com.touchtune.app.util.StorageUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** 声纹存储库接口 */
interface VoiceprintRepository {
    suspend fun saveTemplate(template: VoiceprintTemplate): Result<Unit>
    suspend fun getTemplate(userId: Long): VoiceprintTemplate?
    suspend fun deleteTemplate(userId: Long): Result<Unit>
    suspend fun hasTemplate(userId: Long): Boolean
}

@Singleton
class VoiceprintRepositoryImpl @Inject constructor(
    private val voiceprintDao: VoiceprintDao,
    private val gson: Gson,
    @ApplicationContext private val context: Context
) : VoiceprintRepository {

    override suspend fun saveTemplate(template: VoiceprintTemplate): Result<Unit> {
        // 存储空间检查
        if (!StorageUtils.hasEnoughSpace(context)) {
            return Result.failure(AppError.StorageError.InsufficientSpace)
        }
        return try {
            val json = serializeFeatureVectors(template.featureVectors)
            val entity = VoiceprintTemplateEntity(
                userId = template.userId,
                featureVectorsJson = json,
                sampleCount = template.sampleCount,
                createdAt = template.createdAt,
                updatedAt = System.currentTimeMillis()
            )
            voiceprintDao.insertOrReplace(entity)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(AppError.StorageError.DatabaseError)
        }
    }

    override suspend fun getTemplate(userId: Long): VoiceprintTemplate? {
        val entity = voiceprintDao.findByUserId(userId) ?: return null
        return try {
            val featureVectors = deserializeFeatureVectors(entity.featureVectorsJson)
            VoiceprintTemplate(
                userId = entity.userId,
                featureVectors = featureVectors,
                sampleCount = entity.sampleCount,
                createdAt = entity.createdAt
            )
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun deleteTemplate(userId: Long): Result<Unit> {
        return try {
            voiceprintDao.deleteByUserId(userId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(AppError.StorageError.DatabaseError)
        }
    }

    override suspend fun hasTemplate(userId: Long): Boolean =
        voiceprintDao.countByUserId(userId) > 0

    // ── 序列化工具 ────────────────────────────────────────────────────────────

    /** 将 FeatureMatrix 列表序列化为 JSON（每帧存为 List<Float>） */
    private fun serializeFeatureVectors(vectors: List<FeatureMatrix>): String {
        val serializable = vectors.map { matrix ->
            matrix.frames.map { frame -> frame.toList() }
        }
        return gson.toJson(serializable)
    }

    /** 从 JSON 反序列化为 FeatureMatrix 列表 */
    private fun deserializeFeatureVectors(json: String): List<FeatureMatrix> {
        val type = object : TypeToken<List<List<List<Float>>>>() {}.type
        val raw: List<List<List<Float>>> = gson.fromJson(json, type)
        return raw.map { matrixData ->
            val frames = matrixData.map { frameData -> frameData.toFloatArray() }
            FeatureMatrix(
                frames = frames,
                frameCount = frames.size,
                featureDim = frames.firstOrNull()?.size ?: 39
            )
        }
    }
}
