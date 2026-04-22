package com.touchtune.app.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.touchtune.app.data.audio.AudioImporter
import com.touchtune.app.data.audio.AudioRecorder
import com.touchtune.app.data.audio.RecordingState
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.error.toUserMessage
import com.touchtune.app.domain.model.AudioFile
import com.touchtune.app.domain.usecase.ManageAudioUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AudioUiState(
    val audioFiles: List<AudioFile> = emptyList(),
    val isLoading: Boolean = false,
    val isRecording: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class AudioViewModel @Inject constructor(
    private val manageAudioUseCase: ManageAudioUseCase,
    private val audioRecorder: AudioRecorder,
    private val audioImporter: AudioImporter
) : ViewModel() {

    private val _uiState = MutableStateFlow(AudioUiState())
    val uiState: StateFlow<AudioUiState> = _uiState.asStateFlow()

    // 观察录音状态
    val recordingState: StateFlow<RecordingState> = audioRecorder.state

    fun loadAudioFiles(userId: Long) {
        viewModelScope.launch {
            manageAudioUseCase.observeAudioFiles(userId).collect { files ->
                _uiState.update { it.copy(audioFiles = files) }
            }
        }
    }

    // ── 录制功能 ──────────────────────────────────────────────────────────────

    fun startRecording(userId: Long) {
        audioRecorder.startRecording(userId).fold(
            onSuccess = {
                _uiState.update { it.copy(isRecording = true, errorMessage = null) }
            },
            onFailure = { error ->
                val msg = (error as? AppError)?.toUserMessage() ?: "录音启动失败"
                _uiState.update { it.copy(errorMessage = msg) }
            }
        )
    }

    fun stopRecording(userId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRecording = false) }
            audioRecorder.stopRecording().fold(
                onSuccess = { result ->
                    manageAudioUseCase.saveRecordedAudio(
                        userId = userId,
                        file = result.file,
                        durationMs = result.durationMs
                    ).fold(
                        onSuccess = {
                            _uiState.update { it.copy(successMessage = "录音已保存") }
                        },
                        onFailure = { error ->
                            val msg = (error as? AppError)?.toUserMessage() ?: "保存失败"
                            _uiState.update { it.copy(errorMessage = msg) }
                        }
                    )
                },
                onFailure = { error ->
                    val msg = (error as? AppError)?.toUserMessage() ?: "录音停止失败"
                    _uiState.update { it.copy(errorMessage = msg) }
                }
            )
        }
    }

    fun cancelRecording() {
        audioRecorder.cancelRecording()
        _uiState.update { it.copy(isRecording = false) }
    }

    // ── 导入功能 ──────────────────────────────────────────────────────────────

    fun importAudioFile(uri: Uri, userId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            audioImporter.importFromUri(uri, userId).fold(
                onSuccess = { info ->
                    manageAudioUseCase.importAudioFile(
                        userId = userId,
                        file = info.file,
                        format = info.format,
                        durationMs = info.durationMs
                    ).fold(
                        onSuccess = {
                            _uiState.update { it.copy(isLoading = false, successMessage = "导入成功：${info.fileName}") }
                        },
                        onFailure = { error ->
                            val msg = (error as? AppError)?.toUserMessage() ?: "导入失败"
                            _uiState.update { it.copy(isLoading = false, errorMessage = msg) }
                        }
                    )
                },
                onFailure = { error ->
                    val msg = (error as? AppError)?.toUserMessage() ?: "导入失败"
                    _uiState.update { it.copy(isLoading = false, errorMessage = msg) }
                }
            )
        }
    }

    // ── 预设功能 ──────────────────────────────────────────────────────────────

    fun addPreset(
        userId: Long,
        file: java.io.File,
        fileName: String,
        format: com.touchtune.app.domain.model.AudioFormat,
        durationMs: Long
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            manageAudioUseCase.addPresetAudio(
                userId = userId,
                file = file,
                fileName = fileName,
                format = format,
                durationMs = durationMs
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(isLoading = false, successMessage = "已添加：$fileName") }
                },
                onFailure = { error ->
                    val msg = (error as? AppError)?.toUserMessage() ?: "添加失败"
                    _uiState.update { it.copy(isLoading = false, errorMessage = msg) }
                }
            )
        }
    }

    // ── 删除功能 ──────────────────────────────────────────────────────────────

    fun deleteAudio(audioId: Long) {        viewModelScope.launch {
            manageAudioUseCase.deleteAudio(audioId).fold(
                onSuccess = {
                    _uiState.update { it.copy(successMessage = "已删除") }
                },
                onFailure = { error ->
                    val msg = (error as? AppError)?.toUserMessage() ?: "删除失败"
                    _uiState.update { it.copy(errorMessage = msg) }
                }
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        if (audioRecorder.state.value == RecordingState.RECORDING) {
            audioRecorder.cancelRecording()
        }
    }
}
