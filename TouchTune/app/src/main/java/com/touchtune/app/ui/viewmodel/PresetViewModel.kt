package com.touchtune.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.touchtune.app.data.audio.PresetAudioGenerator
import com.touchtune.app.data.audio.PresetAudioItem
import com.touchtune.app.domain.model.AudioFormat
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class PresetUiState(
    val presets: List<PresetAudioItem> = emptyList(),
    val isLoading: Boolean = false,
    val addingPresetId: String? = null,  // 正在添加中的预设 ID
    val errorMessage: String? = null
)

@HiltViewModel
class PresetViewModel @Inject constructor(
    private val presetAudioGenerator: PresetAudioGenerator
) : ViewModel() {

    private val _uiState = MutableStateFlow(PresetUiState())
    val uiState: StateFlow<PresetUiState> = _uiState.asStateFlow()

    /** 加载预设列表（在 IO 线程生成文件） */
    fun loadPresets() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            withContext(Dispatchers.IO) {
                // 触发预设文件生成（如不存在）
                presetAudioGenerator.getOrGeneratePresets()
            }
            _uiState.update { it.copy(
                isLoading = false,
                presets = PresetAudioGenerator.PRESETS
            )}
        }
    }

    /**
     * 将预设音频添加到用户音频库
     * @param preset 预设元数据
     * @param userId 当前用户 ID
     * @param audioViewModel 用于调用 addPresetAudio
     */
    fun addPresetToLibrary(
        preset: PresetAudioItem,
        userId: Long,
        audioViewModel: AudioViewModel
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(addingPresetId = preset.id) }

            val file = withContext(Dispatchers.IO) {
                presetAudioGenerator.getPresetFile(preset.id)
            }

            if (file == null || !file.exists()) {
                _uiState.update { it.copy(
                    addingPresetId = null,
                    errorMessage = "预设文件生成失败，请重试"
                )}
                return@launch
            }

            // 通过 AudioViewModel 保存到用户音频库
            audioViewModel.addPreset(
                userId = userId,
                file = file,
                fileName = preset.name,
                format = AudioFormat.WAV,
                durationMs = preset.durationMs
            )

            _uiState.update { it.copy(addingPresetId = null) }
        }
    }
}
