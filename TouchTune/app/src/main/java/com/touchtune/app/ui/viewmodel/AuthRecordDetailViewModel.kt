package com.touchtune.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.touchtune.app.data.repository.AuthRecordRepository
import com.touchtune.app.domain.model.AuthRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthRecordDetailUiState(
    val record: AuthRecord? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class AuthRecordDetailViewModel @Inject constructor(
    private val authRecordRepository: AuthRecordRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthRecordDetailUiState())
    val uiState: StateFlow<AuthRecordDetailUiState> = _uiState.asStateFlow()

    fun loadRecord(recordId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            // 从最近 50 条记录中查找（避免额外的 DAO 方法）
            // 实际项目可以在 DAO 中添加 findById 方法
            try {
                // 通过观察所有记录找到目标记录
                // 这里用一个简单的方式：从 repository 获取所有记录后过滤
                val record = findRecordById(recordId)
                _uiState.update { it.copy(record = record, isLoading = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "加载失败") }
            }
        }
    }

    private suspend fun findRecordById(recordId: Long): AuthRecord? {
        // 遍历所有用户的记录查找（简化实现）
        // 实际项目应在 DAO 中添加 findById 查询
        return authRecordRepository.findRecordById(recordId)
    }
}
