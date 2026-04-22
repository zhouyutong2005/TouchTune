package com.touchtune.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.touchtune.app.ui.theme.ErrorRed
import com.touchtune.app.ui.theme.GradientEnd
import com.touchtune.app.ui.theme.GradientStart
import com.touchtune.app.ui.theme.SuccessGreen
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// ─────────────────────────────────────────────────────────────────────────────
// 波形图
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 声学信号波形图
 * @param waveformData 波形数据（FloatArray，值域 -1.0 ~ 1.0）
 * @param isSuccess 认证是否成功（影响颜色）
 * @param modifier Modifier
 */
@Composable
fun WaveformChart(
    waveformData: FloatArray?,
    isSuccess: Boolean = true,
    modifier: Modifier = Modifier
) {
    val lineColor = if (isSuccess) SuccessGreen else ErrorRed
    val fillColor = if (isSuccess) SuccessGreen.copy(alpha = 0.15f) else ErrorRed.copy(alpha = 0.15f)

    // 如果没有真实数据，生成模拟波形用于展示
    val displayData = remember(waveformData) {
        waveformData ?: generateDemoWaveform()
    }

    Column(modifier = modifier) {
        Text(
            text = "声学信号波形",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                drawWaveform(displayData, lineColor, fillColor)
            }
        }
    }
}

private fun DrawScope.drawWaveform(
    data: FloatArray,
    lineColor: Color,
    fillColor: Color
) {
    if (data.isEmpty()) return

    val width = size.width
    val height = size.height
    val midY = height / 2f
    val step = width / data.size.toFloat()

    // 绘制填充区域
    val fillPath = Path().apply {
        moveTo(0f, midY)
        data.forEachIndexed { i, value ->
            val x = i * step
            val y = midY - value * midY * 0.85f
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        lineTo(width, midY)
        close()
    }
    drawPath(fillPath, fillColor)

    // 绘制波形线
    val linePath = Path().apply {
        data.forEachIndexed { i, value ->
            val x = i * step
            val y = midY - value * midY * 0.85f
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
    drawPath(
        linePath,
        color = lineColor,
        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
    )

    // 绘制中心基线
    drawLine(
        color = lineColor.copy(alpha = 0.3f),
        start = Offset(0f, midY),
        end = Offset(width, midY),
        strokeWidth = 0.5.dp.toPx()
    )
}

private fun generateDemoWaveform(size: Int = 200): FloatArray {
    return FloatArray(size) { i ->
        val t = i.toFloat() / size
        val base = kotlin.math.sin(t * 20 * Math.PI.toFloat()) * 0.6f
        val noise = (Math.random() * 0.3 - 0.15).toFloat()
        val envelope = kotlin.math.sin(t * Math.PI.toFloat())
        (base + noise) * envelope
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// MFCC 热力图
// ─────────────────────────────────────────────────────────────────────────────

/**
 * MFCC 特征热力图
 * @param mfccData MFCC 特征矩阵（帧数 × 13维，只显示基础13维）
 * @param modifier Modifier
 */
@Composable
fun MfccHeatmap(
    mfccData: Array<FloatArray>?,
    modifier: Modifier = Modifier
) {
    // 如果没有真实数据，生成模拟 MFCC 用于展示
    val displayData = remember(mfccData) {
        mfccData ?: generateDemoMfcc()
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MFCC 特征热力图",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // 图例
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "低",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HeatmapLegend()
                Text(
                    text = "高",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .padding(4.dp)
            ) {
                drawMfccHeatmap(displayData)
            }
        }

        // Y 轴标签（MFCC 系数编号）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "C1",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            Text(
                text = "C7",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            Text(
                text = "C13",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

private fun DrawScope.drawMfccHeatmap(data: Array<FloatArray>) {
    if (data.isEmpty()) return

    val numFrames = data.size
    val numCoeffs = min(data[0].size, 13)  // 只显示前 13 维
    val cellWidth = size.width / numFrames
    val cellHeight = size.height / numCoeffs

    // 计算全局最大最小值用于归一化
    var globalMin = Float.MAX_VALUE
    var globalMax = Float.MIN_VALUE
    data.forEach { frame ->
        frame.take(numCoeffs).forEach { v ->
            if (v < globalMin) globalMin = v
            if (v > globalMax) globalMax = v
        }
    }
    val range = (globalMax - globalMin).coerceAtLeast(1e-6f)

    data.forEachIndexed { frameIdx, frame ->
        frame.take(numCoeffs).forEachIndexed { coeffIdx, value ->
            val normalized = ((value - globalMin) / range).coerceIn(0f, 1f)
            val color = heatmapColor(normalized)

            drawRect(
                color = color,
                topLeft = Offset(
                    x = frameIdx * cellWidth,
                    y = coeffIdx * cellHeight
                ),
                size = Size(
                    width = cellWidth + 0.5f,  // 轻微重叠避免缝隙
                    height = cellHeight + 0.5f
                )
            )
        }
    }
}

/** 热力图颜色映射：蓝（低）→ 青 → 绿 → 黄 → 红（高） */
private fun heatmapColor(value: Float): Color {
    return when {
        value < 0.25f -> {
            val t = value / 0.25f
            Color(0f, t * 0.5f, 1f - t * 0.5f, 1f)
        }
        value < 0.5f -> {
            val t = (value - 0.25f) / 0.25f
            Color(0f, 0.5f + t * 0.5f, 0.5f - t * 0.5f, 1f)
        }
        value < 0.75f -> {
            val t = (value - 0.5f) / 0.25f
            Color(t, 1f, 0f, 1f)
        }
        else -> {
            val t = (value - 0.75f) / 0.25f
            Color(1f, 1f - t, 0f, 1f)
        }
    }
}

@Composable
private fun HeatmapLegend() {
    Canvas(
        modifier = Modifier
            .width(60.dp)
            .height(10.dp)
            .clip(RoundedCornerShape(2.dp))
    ) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0f, 0f, 1f),   // 蓝
                    Color(0f, 1f, 0.5f), // 青绿
                    Color(0f, 1f, 0f),   // 绿
                    Color(1f, 1f, 0f),   // 黄
                    Color(1f, 0f, 0f)    // 红
                )
            )
        )
    }
}

private fun generateDemoMfcc(frames: Int = 50, coeffs: Int = 13): Array<FloatArray> {
    return Array(frames) { f ->
        FloatArray(coeffs) { c ->
            val base = kotlin.math.sin(f.toFloat() / frames * Math.PI.toFloat() * 3 + c * 0.5f)
            val noise = (Math.random() * 0.3 - 0.15).toFloat()
            (base + noise).coerceIn(-1f, 1f)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 置信度趋势图
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 认证置信度趋势折线图
 * @param records 认证记录列表（按时间顺序）
 * @param modifier Modifier
 */
@Composable
fun ConfidenceTrendChart(
    confidenceValues: List<Pair<Boolean, Float>>,  // (isSuccess, confidence)
    modifier: Modifier = Modifier
) {
    if (confidenceValues.isEmpty()) return

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "置信度趋势",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // 图例
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = SuccessGreen, label = "成功")
                LegendDot(color = ErrorRed, label = "失败")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                drawConfidenceTrend(confidenceValues)
            }
        }

        // X 轴标签
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "最早",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            Text(
                text = "最近",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

private fun DrawScope.drawConfidenceTrend(data: List<Pair<Boolean, Float>>) {
    if (data.isEmpty()) return

    val width = size.width
    val height = size.height
    val step = width / (data.size - 1).coerceAtLeast(1).toFloat()

    // 绘制 75% 阈值线
    val thresholdY = height * (1f - 0.75f)
    drawLine(
        color = Color.White.copy(alpha = 0.2f),
        start = Offset(0f, thresholdY),
        end = Offset(width, thresholdY),
        strokeWidth = 1.dp.toPx(),
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
            floatArrayOf(8f, 4f)
        )
    )

    // 绘制折线
    data.forEachIndexed { i, (isSuccess, confidence) ->
        val x = i * step
        val y = height * (1f - confidence)
        val color = if (isSuccess) SuccessGreen else ErrorRed

        // 绘制点
        drawCircle(color = color, radius = 4.dp.toPx(), center = Offset(x, y))

        // 绘制连线
        if (i > 0) {
            val prevX = (i - 1) * step
            val prevY = height * (1f - data[i - 1].second)
            drawLine(
                color = color.copy(alpha = 0.6f),
                start = Offset(prevX, prevY),
                end = Offset(x, y),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(modifier = Modifier.size(8.dp)) {
            drawCircle(color = color)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
