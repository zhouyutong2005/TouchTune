package com.touchtune.app.data.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.view.MotionEvent
import com.touchtune.app.domain.error.AppError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** 触控采集器接口 */
interface TouchCollector {
    val isCollecting: StateFlow<Boolean>
    fun startListening(
        onTouchStart: (x: Float, y: Float) -> Unit,
        onTouchEnd: (pcmData: ShortArray, durationMs: Long) -> Unit,
        onError: (error: AppError) -> Unit
    )
    fun stopListening()
    fun onTouchEvent(event: MotionEvent): Boolean
}

/**
 * 触控声学采集器实现
 *
 * 正确的 PCM 采集流程：
 * 1. ACTION_DOWN → 启动 AudioRecord，开启后台协程持续读取 PCM 数据到缓冲区
 * 2. ACTION_UP → 延迟 100ms（捕获声学衰减），停止读取协程，返回已缓存的完整 PCM 数据
 */
@Singleton
class TouchCollectorImpl @Inject constructor() : TouchCollector {

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val STOP_DELAY_MS = 100L
        private const val MIN_DURATION_MS = 200L
        private const val READ_BUFFER_SIZE = 4096  // 每次读取的采样点数
    }

    private val _isCollecting = MutableStateFlow(false)
    override val isCollecting: StateFlow<Boolean> = _isCollecting

    private var audioRecord: AudioRecord? = null
    private var readingJob: Job? = null          // 持续读取 PCM 的协程
    private val pcmBuffer = mutableListOf<Short>() // 录音过程中持续累积的 PCM 数据
    private var touchStartTime = 0L

    private val scope = CoroutineScope(Dispatchers.IO)

    private var onTouchStartCallback: ((Float, Float) -> Unit)? = null
    private var onTouchEndCallback: ((ShortArray, Long) -> Unit)? = null
    private var onErrorCallback: ((AppError) -> Unit)? = null

    override fun startListening(
        onTouchStart: (x: Float, y: Float) -> Unit,
        onTouchEnd: (pcmData: ShortArray, durationMs: Long) -> Unit,
        onError: (error: AppError) -> Unit
    ) {
        onTouchStartCallback = onTouchStart
        onTouchEndCallback = onTouchEnd
        onErrorCallback = onError
    }

    override fun stopListening() {
        onTouchStartCallback = null
        onTouchEndCallback = null
        onErrorCallback = null
        stopRecordingInternal()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                touchStartTime = System.currentTimeMillis()
                onTouchStartCallback?.invoke(event.x, event.y)
                startRecordingInternal()
                true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val duration = System.currentTimeMillis() - touchStartTime
                scope.launch {
                    // 延迟 100ms，捕获手指离开后的完整声学衰减信号
                    delay(STOP_DELAY_MS)
                    val pcmData = stopAndCollectData()
                    if (pcmData != null && pcmData.isNotEmpty()) {
                        if (duration < MIN_DURATION_MS) {
                            onErrorCallback?.invoke(AppError.VoiceprintError.InsufficientDuration)
                        } else {
                            onTouchEndCallback?.invoke(pcmData, duration)
                        }
                    } else {
                        onErrorCallback?.invoke(AppError.AudioError.RecordingFailed)
                    }
                }
                true
            }
            else -> false
        }
    }

    // ── 内部录音控制 ──────────────────────────────────────────────────────────

    private fun startRecordingInternal() {
        // 防止重复启动
        if (_isCollecting.value) return

        val minBufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        if (minBufferSize == AudioRecord.ERROR_BAD_VALUE ||
            minBufferSize == AudioRecord.ERROR) {
            onErrorCallback?.invoke(AppError.AudioError.RecordingFailed)
            return
        }

        // 使用 4 倍最小缓冲区，减少丢帧
        val bufferSize = maxOf(minBufferSize * 4, READ_BUFFER_SIZE * 4)

        try {
            val record = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize
            )

            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                onErrorCallback?.invoke(AppError.AudioError.RecordingFailed)
                return
            }

            audioRecord = record
            pcmBuffer.clear()
            record.startRecording()
            _isCollecting.value = true

            // 启动后台协程，持续从 AudioRecord 读取 PCM 数据到缓冲区
            readingJob = scope.launch {
                val readBuffer = ShortArray(READ_BUFFER_SIZE)
                while (isActive && _isCollecting.value) {
                    val read = record.read(readBuffer, 0, READ_BUFFER_SIZE)
                    if (read > 0) {
                        synchronized(pcmBuffer) {
                            for (i in 0 until read) {
                                pcmBuffer.add(readBuffer[i])
                            }
                        }
                    } else if (read == AudioRecord.ERROR_INVALID_OPERATION ||
                               read == AudioRecord.ERROR_BAD_VALUE) {
                        break
                    }
                    // 不加 delay，保持最高采样率读取
                }
            }
        } catch (e: SecurityException) {
            onErrorCallback?.invoke(AppError.AudioError.PermissionDenied)
        } catch (e: Exception) {
            onErrorCallback?.invoke(AppError.AudioError.RecordingFailed)
        }
    }

    /**
     * 停止录音并返回已采集的完整 PCM 数据
     */
    private suspend fun stopAndCollectData(): ShortArray? {
        // 停止读取协程
        readingJob?.cancel()
        readingJob = null

        val record = audioRecord ?: return null

        return try {
            record.stop()

            // 读取 AudioRecord 内部缓冲区中剩余的数据
            val readBuffer = ShortArray(READ_BUFFER_SIZE)
            var remaining = record.read(readBuffer, 0, READ_BUFFER_SIZE)
            while (remaining > 0) {
                synchronized(pcmBuffer) {
                    for (i in 0 until remaining) {
                        pcmBuffer.add(readBuffer[i])
                    }
                }
                remaining = record.read(readBuffer, 0, READ_BUFFER_SIZE)
            }

            val result = synchronized(pcmBuffer) {
                if (pcmBuffer.isNotEmpty()) pcmBuffer.toShortArray() else null
            }
            result
        } catch (e: Exception) {
            null
        } finally {
            stopRecordingInternal()
        }
    }

    private fun stopRecordingInternal() {
        readingJob?.cancel()
        readingJob = null
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {}
        audioRecord = null
        _isCollecting.value = false
        synchronized(pcmBuffer) { pcmBuffer.clear() }
    }
}
