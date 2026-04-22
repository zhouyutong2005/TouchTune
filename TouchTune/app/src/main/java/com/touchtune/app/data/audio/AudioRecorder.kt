package com.touchtune.app.data.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.util.StorageUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** 录音状态 */
enum class RecordingState { IDLE, RECORDING, STOPPED }

/** 录音结果 */
data class RecordingResult(
    val file: File,
    val durationMs: Long
)

/**
 * 音频录制器
 * 使用 MediaRecorder 录制 AAC 格式音频，保存到应用内部存储
 */
@Singleton
class AudioRecorder @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var mediaRecorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs = 0L

    private val _state = MutableStateFlow(RecordingState.IDLE)
    val state: StateFlow<RecordingState> = _state

    /**
     * 开始录音
     * @param userId 当前用户 ID，用于生成文件路径
     * @return 成功返回 Result.success(Unit)，失败返回对应错误
     */
    fun startRecording(userId: Long): Result<Unit> {
        if (_state.value == RecordingState.RECORDING) {
            return Result.failure(AppError.AudioError.RecordingFailed)
        }
        if (!StorageUtils.hasEnoughSpace(context)) {
            return Result.failure(AppError.StorageError.InsufficientSpace)
        }

        return try {
            val file = StorageUtils.generateAudioFilePath(context, userId, "aac")
            outputFile = file

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            mediaRecorder = recorder
            startTimeMs = System.currentTimeMillis()
            _state.value = RecordingState.RECORDING
            Result.success(Unit)
        } catch (e: SecurityException) {
            Result.failure(AppError.AudioError.PermissionDenied)
        } catch (e: Exception) {
            cleanup()
            Result.failure(AppError.AudioError.RecordingFailed)
        }
    }

    /**
     * 停止录音
     * @return 成功返回录音文件和时长，失败返回对应错误
     */
    fun stopRecording(): Result<RecordingResult> {
        if (_state.value != RecordingState.RECORDING) {
            return Result.failure(AppError.AudioError.RecordingFailed)
        }

        return try {
            val durationMs = System.currentTimeMillis() - startTimeMs
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            _state.value = RecordingState.STOPPED

            val file = outputFile ?: return Result.failure(AppError.AudioError.RecordingFailed)
            Result.success(RecordingResult(file = file, durationMs = durationMs))
        } catch (e: Exception) {
            cleanup()
            Result.failure(AppError.AudioError.RecordingFailed)
        } finally {
            _state.value = RecordingState.IDLE
        }
    }

    /** 取消录音（不保存文件） */
    fun cancelRecording() {
        cleanup()
        outputFile?.delete()
        outputFile = null
        _state.value = RecordingState.IDLE
    }

    private fun cleanup() {
        try {
            mediaRecorder?.release()
        } catch (_: Exception) {}
        mediaRecorder = null
    }
}
