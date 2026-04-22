package com.touchtune.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.touchtune.app.domain.model.AuthRecord
import com.touchtune.app.domain.usecase.RecordFilter
import com.touchtune.app.ui.components.ConfidenceTrendChart
import com.touchtune.app.ui.components.MfccHeatmap
import com.touchtune.app.ui.components.TouchTuneTopBar
import com.touchtune.app.ui.components.WaveformChart
import com.touchtune.app.ui.theme.ErrorRed
import com.touchtune.app.ui.theme.SuccessGreen
import com.touchtune.app.ui.viewmodel.AuthViewModel
import com.touchtune.app.ui.viewmodel.DashboardViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val tabTitles = listOf("全部", "成功", "失败")
private val tabFilters = listOf(RecordFilter.ALL, RecordFilter.SUCCESS, RecordFilter.FAILURE)

/**
 * 数据看板界面（对接 DashboardViewModel）
 */
@Composable
fun DashboardScreen(
    onNavigateBack: () -> Unit = {},
    onNavigateToDetail: (Long) -> Unit = {},
    dashboardViewModel: DashboardViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val dashboardState by dashboardViewModel.uiState.collectAsState()
    val authState by authViewModel.uiState.collectAsState()

    // 加载当前用户的认证记录
    LaunchedEffect(authState.currentUser?.id) {
        authState.currentUser?.id?.let { userId ->
            dashboardViewModel.loadData(userId)
        }
    }

    val selectedTabIndex = tabFilters.indexOf(dashboardState.currentFilter).coerceAtLeast(0)

    Scaffold(
        topBar = {
            TouchTuneTopBar(
                title = "数据看板",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 筛选 Tab
            TabRow(selectedTabIndex = selectedTabIndex) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { dashboardViewModel.setFilter(tabFilters[index]) },
                        text = {
                            Text(text = title, style = MaterialTheme.typography.labelLarge)
                        }
                    )
                }
            }

            when {
                dashboardState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                dashboardState.filteredRecords.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "暂无认证记录",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // ── 图表区域 ──────────────────────────────────────────
                        item {
                            Text(
                                text = "声学特征可视化",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        // 波形图（最近一次认证）
                        item {
                            WaveformChart(
                                waveformData = dashboardState.latestWaveform,
                                isSuccess = dashboardState.allRecords.firstOrNull()?.isSuccess ?: true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        item { Spacer(modifier = Modifier.height(8.dp)) }

                        // MFCC 热力图
                        item {
                            MfccHeatmap(
                                mfccData = dashboardState.latestMfcc,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // 置信度趋势图（有多条记录时显示）
                        if (dashboardState.confidenceTrend.size >= 2) {
                            item { Spacer(modifier = Modifier.height(8.dp)) }
                            item {
                                ConfidenceTrendChart(
                                    confidenceValues = dashboardState.confidenceTrend,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // ── 认证记录列表 ──────────────────────────────────────
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "认证记录",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${dashboardState.filteredRecords.size} 条",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        items(dashboardState.filteredRecords, key = { it.id }) { record ->
                            AuthRecordListItem(
                                record = record,
                                onDetailClick = {
                                    onNavigateToDetail(record.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthRecordListItem(
    record: AuthRecord,
    onDetailClick: () -> Unit
) {
    val timestampText = remember(record.timestamp) {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            .format(Date(record.timestamp))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (record.isSuccess) Icons.Default.CheckCircle else Icons.Default.Cancel,
                contentDescription = if (record.isSuccess) "认证成功" else "认证失败",
                modifier = Modifier.size(28.dp),
                tint = if (record.isSuccess) SuccessGreen else ErrorRed
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = timestampText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "置信度：${(record.confidence * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (record.isSuccess) SuccessGreen.copy(alpha = 0.8f) else ErrorRed.copy(alpha = 0.8f)
                )
            }
            IconButton(onClick = onDetailClick) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "查看详情",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
