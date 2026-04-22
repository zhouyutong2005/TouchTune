package com.touchtune.app.domain.usecase

import com.touchtune.app.data.repository.AudioRepository
import com.touchtune.app.domain.model.AudioFile
import com.touchtune.app.domain.model.AudioFormat
import com.touchtune.app.domain.model.AudioSource
import kotlinx.coroutines.flow.Flow
import java.io.File
import javax.inject.Inject

/** 音频管理 Use Case */
class ManageAudioUseCase @Inject constructor(
    private val audioRepository: AudioRepository
) {
    fun observeAudioFiles(userId: Long): Flow<List<AudioFile>> =
        audioRepository.observeAudioFiles(userId)

    suspend fun importAudioFile(
        userId: Long,
        file: File,
        format: AudioFormat,
        durationMs: Long
    ): Result<AudioFile> = audioRepository.saveAudio(
        userId = userId,
        file = file,
        fileName = file.name,
        format = format,
        durationMs = durationMs,
        source = AudioSource.IMPORTED
    )

    suspend fun saveRecordedAudio(
        userId: Long,
        file: File,
        durationMs: Long
    ): Result<AudioFile> = audioRepository.saveAudio(
        userId = userId,
        file = file,
        fileName = file.name,
        format = AudioFormat.WAV,
        durationMs = durationMs,
        source = AudioSource.RECORDED
    )

    suspend fun addPresetAudio(
        userId: Long,
        file: File,
        fileName: String,
        format: AudioFormat,
        durationMs: Long
    ): Result<AudioFile> = audioRepository.saveAudio(
        userId = userId,
        file = file,
        fileName = fileName,
        format = format,
        durationMs = durationMs,
        source = AudioSource.PRESET
    )

    suspend fun deleteAudio(audioId: Long): Result<Unit> =
        audioRepository.deleteAudio(audioId)

    suspend fun getAudioCount(userId: Long): Int =
        audioRepository.getAudioCount(userId)
}

/** 获取看板数据 Use Case */
class GetDashboardDataUseCase @Inject constructor(
    private val authRecordRepository: com.touchtune.app.data.repository.AuthRecordRepository,
    private val voiceprintRepository: com.touchtune.app.data.repository.VoiceprintRepository
) {
    fun observeAuthRecords(userId: Long) =
        authRecordRepository.observeRecentRecords(userId)

    suspend fun getRecordsByFilter(userId: Long, filter: RecordFilter) =
        when (filter) {
            RecordFilter.ALL -> authRecordRepository.getRecentRecords(userId)
            RecordFilter.SUCCESS -> authRecordRepository.getRecordsByResult(userId, true)
            RecordFilter.FAILURE -> authRecordRepository.getRecordsByResult(userId, false)
        }

    suspend fun hasVoiceprint(userId: Long) =
        voiceprintRepository.hasTemplate(userId)
}

enum class RecordFilter { ALL, SUCCESS, FAILURE }
