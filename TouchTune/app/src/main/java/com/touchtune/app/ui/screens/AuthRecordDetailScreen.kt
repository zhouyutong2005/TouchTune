package com.touchtune.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.touchtune.app.domain.model.AuthRecord
import com.touchtune.app.ui.components.MfccHeatmap
import com.touchtune.app.ui.components.TouchTuneTopBar
import com.touchtune.app.ui.components.WaveformChart
import com.touchtune.app.ui.theme.ErrorRed
import com.touchtune.app.ui.theme.SuccessGreen
import com.touchtune.app.ui.viewmodel.AuthRecordDetailViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 认证记录详情界面
 */
@Composable
fun AuthRecordDetailScreen(
    recordId: Long,
    onNavigateBack: () -> Unit = {},
    viewModel: AuthRecordDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // 加载指定记录
    androidx.compose.runtime.LaunchedEffect(recordId) {
        viewModel.loadRecord(recordId)
    }

    Scaffold(
        topBar = {
            TouchTuneTopBar(
                title = "认证详情",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
            }

            uiState.record == null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "记录不存在",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }

            else -> {
                AuthRecordDetailContent(
                    record = uiState.record!!,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun AuthRecordDetailContent(
    record: AuthRecord,
    modifier: Modifier = Modifier
) {
    val timestampText = remember(record.timestamp) {
        SimpleDateFormat("yyyy年MM月dd日 HH:mm:ss", Locale.getDefault())
            .format(Date(record.timestamp))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── 认证结果卡片 ──────────────────────────────────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (record.isSuccess)
                    SuccessGreen.copy(alpha = 0.1f)
                else
                    ErrorRed.copy(alpha = 0.1f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 结果图标
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            if (record.isSuccess) SuccessGreen.copy(alpha = 0.2f)
                            else ErrorRed.copy(alpha = 0.2f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (record.isSuccess) Icons.Default.CheckCircle
                                      else Icons.Default.Cancel,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = if (record.isSuccess) SuccessGreen else ErrorRed
                    )
                }

                Column {
                    Text(
                        text = if (record.isSuccess) "认证成功" else "认证失败",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (record.isSuccess) SuccessGreen else ErrorRed
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = timestampText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // ── 指标卡片 ──────────────────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                icon = Icons.Default.Speed,
                label = "置信度",
                value = "${(record.confidence * 100).toInt()}%",
                valueColor = if (record.isSuccess) SuccessGreen else ErrorRed,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.Timer,
                label = "推理耗时",
                value = "${record.inferenceTimeMs}ms",
                valueColor = if (record.inferenceTimeMs < 2000)
                    SuccessGreen else ErrorRed,
                modifier = Modifier.weight(1f)
            )
        }

        // ── 波形图 ────────────────────────────────────────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                WaveformChart(
                    waveformData = record.waveformData,
                    isSuccess = record.isSuccess,
                    modifier = Modifier.fillMaxWidth()
                )
                if (record.waveformData == null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "* 演示波形（此记录无真实波形数据）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }

        // ── MFCC 热力图 ───────────────────────────────────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                MfccHeatmap(
                    mfccData = record.mfccData,
                    modifier = Modifier.fillMaxWidth()
                )
                if (record.mfccData == null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "* 演示特征图（此记录无真实 MFCC 数据）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }

        // ── 技术信息 ──────────────────────────────────────────────────────────
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "技术信息",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                InfoRow(label = "记录 ID", value = "#${record.id}")
                InfoRow(label = "用户 ID", value = "#${record.userId}")
                InfoRow(
                    label = "置信度阈值",
                    value = "75%（当前：${(record.confidence * 100).toInt()}%）"
                )
                InfoRow(
                    label = "推理方式",
                    value = if (record.inferenceTimeMs < 100) "TFLite 模型" else "余弦相似度"
                )
                InfoRow(
                    label = "波形数据",
                    value = if (record.waveformData != null)
                        "${record.waveformData!!.size} 个采样点" else "无"
                )
                InfoRow(
                    label = "MFCC 数据",
                    value = if (record.mfccData != null)
                        "${record.mfccData!!.size} 帧 × 13 维" else "无"
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun MetricCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = valueColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
