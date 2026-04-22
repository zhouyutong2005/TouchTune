package com.touchtune.app.data.audio

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.sin

/**
 * 预设音频元数据
 */
data class PresetAudioItem(
    val id: String,
    val name: String,
    val description: String,
    val durationMs: Long,
    val fileName: String
)

/**
 * 预设音频库
 * 程序化生成简单的正弦波音调，保存为 WAV 格式
 */
@Singleton
class PresetAudioGenerator @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val SAMPLE_RATE = 44100
        private const val BITS_PER_SAMPLE = 16
        private const val CHANNELS = 1

        /** 预设音频列表 */
        val PRESETS = listOf(
            PresetAudioItem(
                id = "preset_calm",
                name = "宁静音调",
                description = "432Hz 纯音，舒缓放松",
                durationMs = 5000,
                fileName = "preset_calm.wav"
            ),
            PresetAudioItem(
                id = "preset_focus",
                name = "专注音调",
                description = "528Hz 纯音，提升专注力",
                durationMs = 5000,
                fileName = "preset_focus.wav"
            ),
            PresetAudioItem(
                id = "preset_energy",
                name = "活力音调",
                description = "639Hz 纯音，充满活力",
                durationMs = 5000,
                fileName = "preset_energy.wav"
            ),
            PresetAudioItem(
                id = "preset_chime",
                name = "清脆铃声",
                description = "880Hz 衰减音，清脆悦耳",
                durationMs = 3000,
                fileName = "preset_chime.wav"
            ),
            PresetAudioItem(
                id = "preset_deep",
                name = "低沉共鸣",
                description = "174Hz 低频音，深沉共鸣",
                durationMs = 5000,
                fileName = "preset_deep.wav"
            )
        )
    }

    private val presetDir: File
        get() = File(context.filesDir, "presets").also { it.mkdirs() }

    /**
     * 获取所有预设音频文件（如不存在则生成）
     * @return 预设音频文件列表，每项包含元数据和文件
     */
    fun getOrGeneratePresets(): List<Pair<PresetAudioItem, File>> {
        return PRESETS.map { preset ->
            val file = File(presetDir, preset.fileName)
            if (!file.exists() || file.length() == 0L) {
                generatePreset(preset, file)
            }
            Pair(preset, file)
        }
    }

    /**
     * 获取单个预设文件
     */
    fun getPresetFile(presetId: String): File? {
        val preset = PRESETS.find { it.id == presetId } ?: return null
        val file = File(presetDir, preset.fileName)
        if (!file.exists()) generatePreset(preset, file)
        return file
    }

    /**
     * 生成预设音频文件
     */
    private fun generatePreset(preset: PresetAudioItem, outputFile: File) {
        val durationSec = preset.durationMs / 1000.0
        val totalSamples = (SAMPLE_RATE * durationSec).toInt()

        val frequency = when (preset.id) {
            "preset_calm" -> 432.0
            "preset_focus" -> 528.0
            "preset_energy" -> 639.0
            "preset_chime" -> 880.0
            "preset_deep" -> 174.0
            else -> 440.0
        }

        val samples = generateTone(
            frequency = frequency,
            totalSamples = totalSamples,
            withFadeIn = true,
            withFadeOut = true,
            withDecay = preset.id == "preset_chime"
        )

        writeWavFile(outputFile, samples)
    }

    /**
     * 生成正弦波音调样本
     * @param frequency 频率（Hz）
     * @param totalSamples 总采样点数
     * @param withFadeIn 是否添加淡入（前 10%）
     * @param withFadeOut 是否添加淡出（后 20%）
     * @param withDecay 是否添加指数衰减（铃声效果）
     */
    private fun generateTone(
        frequency: Double,
        totalSamples: Int,
        withFadeIn: Boolean = true,
        withFadeOut: Boolean = true,
        withDecay: Boolean = false
    ): ShortArray {
        val samples = ShortArray(totalSamples)
        val amplitude = 0.7  // 70% 最大振幅，避免削波

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var value = amplitude * sin(2.0 * PI * frequency * t)

            // 指数衰减（铃声效果）
            if (withDecay) {
                val decayRate = 3.0  // 衰减速率
                value *= Math.exp(-decayRate * t)
            }

            // 淡入（前 10%）
            if (withFadeIn) {
                val fadeInSamples = totalSamples / 10
                if (i < fadeInSamples) {
                    value *= i.toDouble() / fadeInSamples
                }
            }

            // 淡出（后 20%）
            if (withFadeOut) {
                val fadeOutStart = (totalSamples * 0.8).toInt()
                if (i > fadeOutStart) {
                    val fadeProgress = (i - fadeOutStart).toDouble() / (totalSamples - fadeOutStart)
                    value *= 1.0 - fadeProgress
                }
            }

            samples[i] = (value * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    /**
     * 将 PCM 样本写入 WAV 文件
     */
    private fun writeWavFile(file: File, samples: ShortArray) {
        val dataSize = samples.size * 2  // 16-bit = 2 bytes per sample
        val fileSize = 44 + dataSize     // WAV header = 44 bytes

        FileOutputStream(file).use { fos ->
            val buffer = ByteBuffer.allocate(fileSize).order(ByteOrder.LITTLE_ENDIAN)

            // WAV 文件头
            buffer.put("RIFF".toByteArray())
            buffer.putInt(fileSize - 8)          // 文件大小 - 8
            buffer.put("WAVE".toByteArray())
            buffer.put("fmt ".toByteArray())
            buffer.putInt(16)                     // fmt chunk 大小
            buffer.putShort(1)                    // PCM 格式
            buffer.putShort(CHANNELS.toShort())   // 声道数
            buffer.putInt(SAMPLE_RATE)            // 采样率
            buffer.putInt(SAMPLE_RATE * CHANNELS * BITS_PER_SAMPLE / 8)  // 字节率
            buffer.putShort((CHANNELS * BITS_PER_SAMPLE / 8).toShort())  // 块对齐
            buffer.putShort(BITS_PER_SAMPLE.toShort())  // 位深
            buffer.put("data".toByteArray())
            buffer.putInt(dataSize)

            // PCM 数据
            for (sample in samples) {
                buffer.putShort(sample)
            }

            fos.write(buffer.array())
        }
    }
}
