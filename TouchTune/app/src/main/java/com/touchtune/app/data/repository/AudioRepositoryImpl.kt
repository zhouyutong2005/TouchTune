package com.touchtune.app.data.repository

import android.content.Context
import com.touchtune.app.data.local.dao.AudioFileDao
import com.touchtune.app.data.local.entity.AudioFileEntity
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.model.AudioFile
import com.touchtune.app.domain.model.AudioFormat
import com.touchtune.app.domain.model.AudioSource
import com.touchtune.app.util.StorageUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** 音频存储库接口 */
interface AudioRepository {
    suspend fun saveAudio(
        userId: Long,
        file: File,
        fileName: String,
        format: AudioFormat,
        durationMs: Long,
        source: AudioSource
    ): Result<AudioFile>

    fun observeAudioFiles(userId: Long): Flow<List<AudioFile>>
    suspend fun getAudioFiles(userId: Long): List<AudioFile>
    suspend fun getAudioById(audioId: Long): AudioFile?
    suspend fun deleteAudio(audioId: Long): Result<Unit>
    suspend fun getAudioCount(userId: Long): Int
}

@Singleton
class AudioRepositoryImpl @Inject constructor(
    private val audioFileDao: AudioFileDao,
    @ApplicationContext private val context: Context
) : AudioRepository {

    companion object {
        private const val MAX_AUDIO_FILES = 50
    }

    override suspend fun saveAudio(
        userId: Long,
        file: File,
        fileName: String,
        format: AudioFormat,
        durationMs: Long,
        source: AudioSource
    ): Result<AudioFile> {
        // 存储空间检查（< 50MB 时拒绝写入）
        if (!StorageUtils.hasEnoughSpace(context)) {
            return Result.failure(AppError.StorageError.InsufficientSpace)
        }
        if (audioFileDao.countByUserId(userId) >= MAX_AUDIO_FILES) {
            return Result.failure(AppError.StorageError.MaxFilesReached)
        }
        return try {
            val entity = AudioFileEntity(
                userId = userId,
                filePath = file.absolutePath,
                fileName = fileName,
                format = format.name,
                durationMs = durationMs,
                fileSizeBytes = file.length(),
                source = source.name,
                createdAt = System.currentTimeMillis()
            )
            val id = audioFileDao.insert(entity)
            Result.success(entity.copy(id = id).toDomain())
        } catch (e: Exception) {
            Result.failure(AppError.StorageError.DatabaseError)
        }
    }

    override fun observeAudioFiles(userId: Long): Flow<List<AudioFile>> =
        audioFileDao.observeByUserId(userId).map { list -> list.map { it.toDomain() } }

    override suspend fun getAudioFiles(userId: Long): List<AudioFile> =
        audioFileDao.findByUserId(userId).map { it.toDomain() }

    override suspend fun getAudioById(audioId: Long): AudioFile? =
        audioFileDao.findById(audioId)?.toDomain()

    override suspend fun deleteAudio(audioId: Long): Result<Unit> {
        return try {
            val entity = audioFileDao.findById(audioId)
            if (entity != null) {
                // 同时删除本地文件
                val file = File(entity.filePath)
                if (file.exists()) file.delete()
                audioFileDao.deleteById(audioId)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(AppError.StorageError.DatabaseError)
        }
    }

    override suspend fun getAudioCount(userId: Long): Int =
        audioFileDao.countByUserId(userId)

    private fun AudioFileEntity.toDomain() = AudioFile(
        id = id,
        userId = userId,
        filePath = filePath,
        fileName = fileName,
        format = runCatching { AudioFormat.valueOf(format) }.getOrDefault(AudioFormat.UNKNOWN),
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes,
        source = runCatching { AudioSource.valueOf(source) }.getOrDefault(AudioSource.IMPORTED),
        createdAt = createdAt
    )
}
