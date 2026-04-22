package com.touchtune.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.touchtune.app.domain.model.AuthRecord
import com.touchtune.app.domain.usecase.GetDashboardDataUseCase
import com.touchtune.app.domain.usecase.RecordFilter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val allRecords: List<AuthRecord> = emptyList(),
    val filteredRecords: List<AuthRecord> = emptyList(),
    val currentFilter: RecordFilter = RecordFilter.ALL,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    // 图表数据
    val latestWaveform: FloatArray? = null,       // 最近一次认证的波形数据
    val latestMfcc: Array<FloatArray>? = null,    // 最近一次认证的 MFCC 特征
    val confidenceTrend: List<Pair<Boolean, Float>> = emptyList()  // 置信度趋势
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val getDashboardDataUseCase: GetDashboardDataUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    fun loadData(userId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            getDashboardDataUseCase.observeAuthRecords(userId).collect { records ->
                val filtered = applyFilter(records, _uiState.value.currentFilter)

                // 提取最近一次认证的波形和 MFCC 数据
                val latestRecord = records.firstOrNull()
                val waveform = latestRecord?.waveformData
                val mfcc = latestRecord?.mfccData  // 直接使用存储的真实 MFCC 数据

                // 置信度趋势（最近 20 条，按时间正序）
                val trend = records.take(20).reversed()
                    .map { Pair(it.isSuccess, it.confidence) }

                _uiState.update {
                    it.copy(
                        allRecords = records,
                        filteredRecords = filtered,
                        isLoading = false,
                        latestWaveform = waveform,
                        latestMfcc = mfcc,
                        confidenceTrend = trend
                    )
                }
            }
        }
    }

    fun setFilter(filter: RecordFilter) {
        val filtered = applyFilter(_uiState.value.allRecords, filter)
        _uiState.update { it.copy(currentFilter = filter, filteredRecords = filtered) }
    }

    private fun applyFilter(records: List<AuthRecord>, filter: RecordFilter) = when (filter) {
        RecordFilter.ALL -> records
        RecordFilter.SUCCESS -> records.filter { it.isSuccess }
        RecordFilter.FAILURE -> records.filter { !it.isSuccess }
    }
}
