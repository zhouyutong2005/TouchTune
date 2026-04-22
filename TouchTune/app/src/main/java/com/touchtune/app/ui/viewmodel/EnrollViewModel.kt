package com.touchtune.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.touchtune.app.data.audio.TouchCollector
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.error.toUserMessage
import com.touchtune.app.domain.usecase.EnrollVoiceprintUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EnrollUiState(
    val collectedSamples: List<ShortArray> = emptyList(),
    val requiredSamples: Int = 3,
    val isCollecting: Boolean = false,
    val isProcessing: Boolean = false,
    val isComplete: Boolean = false,
    val errorMessage: String? = null
) {
    val collectedCount get() = collectedSamples.size
    val canComplete get() = collectedCount >= requiredSamples
}

@HiltViewModel
class EnrollViewModel @Inject constructor(
    private val enrollVoiceprintUseCase: EnrollVoiceprintUseCase,
    val touchCollector: TouchCollector   // 暴露给 UI 层注册 MotionEvent
) : ViewModel() {

    private val _uiState = MutableStateFlow(EnrollUiState())
    val uiState: StateFlow<EnrollUiState> = _uiState.asStateFlow()

    /** 启动 TouchCollector 监听，绑定采集回调 */
    fun startTouchListening() {
        touchCollector.startListening(
            onTouchStart = { _, _ ->
                _uiState.update { it.copy(isCollecting = true, errorMessage = null) }
            },
            onTouchEnd = { pcmData, _ ->
                _uiState.update { state ->
                    state.copy(
                        isCollecting = false,
                        collectedSamples = state.collectedSamples + pcmData
                    )
                }
            },
            onError = { error ->
                val msg = when (error) {
                    is AppError.VoiceprintError.InsufficientDuration ->
                        "触控时间过短，请按住圆圈稍长一些"
                    is AppError.AudioError.PermissionDenied ->
                        "需要麦克风权限才能采集声纹"
                    else -> error.toUserMessage()
                }
                _uiState.update { it.copy(isCollecting = false, errorMessage = msg) }
            }
        )
    }

    /** 停止 TouchCollector 监听（离开界面时调用） */
    fun stopTouchListening() {
        touchCollector.stopListening()
        _uiState.update { it.copy(isCollecting = false) }
    }

    /** 手动添加样本（测试用） */
    fun addSample(pcmData: ShortArray) {
        _uiState.update { state ->
            state.copy(
                collectedSamples = state.collectedSamples + pcmData,
                errorMessage = null
            )
        }
    }

    fun setCollecting(collecting: Boolean) {
        _uiState.update { it.copy(isCollecting = collecting) }
    }

    /** 完成注册：提取特征并持久化声纹模板 */
    fun completeEnrollment(userId: Long) {
        val samples = _uiState.value.collectedSamples
        if (samples.size < 3) return

        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, errorMessage = null) }
            enrollVoiceprintUseCase(userId, samples).fold(
                onSuccess = {
                    _uiState.update { it.copy(isProcessing = false, isComplete = true) }
                },
                onFailure = { error ->
                    val message = (error as? AppError)?.toUserMessage() ?: "声纹注册失败，请重试"
                    _uiState.update { it.copy(isProcessing = false, errorMessage = message) }
                }
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun reset() {
        touchCollector.stopListening()
        _uiState.value = EnrollUiState()
    }
}
