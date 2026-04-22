package com.touchtune.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.touchtune.app.data.audio.TouchCollector
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.error.toUserMessage
import com.touchtune.app.domain.model.InferenceResult
import com.touchtune.app.domain.usecase.AuthenticateVoiceprintUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 触控认证的阶段状态 */
enum class AuthPhase {
    IDLE,           // 等待触控
    COLLECTING,     // 正在采集声学信号
    PROCESSING,     // 特征提取 + 推理中
    SUCCESS,        // 认证成功
    FAILED          // 认证失败
}

data class AuthenticateUiState(
    val phase: AuthPhase = AuthPhase.IDLE,
    val confidence: Float = 0f,
    val inferenceTimeMs: Long = 0L,
    val errorMessage: String? = null
) {
    val isAuthenticating get() = phase == AuthPhase.COLLECTING || phase == AuthPhase.PROCESSING
}

@HiltViewModel
class AuthenticateViewModel @Inject constructor(
    private val authenticateVoiceprintUseCase: AuthenticateVoiceprintUseCase,
    val touchCollector: TouchCollector   // 暴露给 UI 层注册 MotionEvent
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthenticateUiState())
    val uiState: StateFlow<AuthenticateUiState> = _uiState.asStateFlow()

    /** 启动触控监听，绑定 TouchCollector 回调 */
    fun startListening(userId: Long) {
        _uiState.update { it.copy(phase = AuthPhase.IDLE, errorMessage = null) }

        touchCollector.startListening(
            onTouchStart = { _, _ ->
                _uiState.update { it.copy(phase = AuthPhase.COLLECTING) }
            },
            onTouchEnd = { pcmData, _ ->
                _uiState.update { it.copy(phase = AuthPhase.PROCESSING) }
                runAuthentication(userId, pcmData)
            },
            onError = { error ->
                val msg = when (error) {
                    is AppError.VoiceprintError.InsufficientDuration ->
                        "触控时间过短，请按住屏幕稍长一些"
                    is AppError.AudioError.PermissionDenied ->
                        "需要麦克风权限才能进行声纹认证"
                    is AppError.AudioError.RecordingFailed ->
                        "录音失败，请重试"
                    else -> error.toUserMessage()
                }
                _uiState.update { it.copy(phase = AuthPhase.IDLE, errorMessage = msg) }
            }
        )
    }

    /** 停止监听（离开界面时调用） */
    fun stopListening() {
        touchCollector.stopListening()
        _uiState.update { it.copy(phase = AuthPhase.IDLE) }
    }

    /** 重置状态，允许重试 */
    fun reset() {
        _uiState.update { AuthenticateUiState() }
    }

    private fun runAuthentication(userId: Long, pcmData: ShortArray) {
        viewModelScope.launch {
            authenticateVoiceprintUseCase(userId, pcmData).fold(
                onSuccess = { result: InferenceResult ->
                    if (result.isMatch) {
                        _uiState.update {
                            it.copy(
                                phase = AuthPhase.SUCCESS,
                                confidence = result.confidence,
                                inferenceTimeMs = result.inferenceTimeMs
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                phase = AuthPhase.FAILED,
                                confidence = result.confidence,
                                errorMessage = "声纹不匹配（置信度 ${(result.confidence * 100).toInt()}%），请重试"
                            )
                        }
                    }
                },
                onFailure = { error ->
                    val msg = (error as? AppError)?.toUserMessage() ?: "认证失败，请重试"
                    _uiState.update { it.copy(phase = AuthPhase.FAILED, errorMessage = msg) }
                }
            )
        }
    }

    // AppError 扩展：直接使用顶层扩展函数
    private fun AppError.toUserMessage(): String =
        (this as AppError).toUserMessage()
}
