package com.touchtune.app.domain.model

// ─────────────────────────────────────────────────────────────────────────────
// 领域模型
// ─────────────────────────────────────────────────────────────────────────────

/** 用户 */
data class User(
    val id: Long,
    val username: String,
    val createdAt: Long,
    val hasVoiceprint: Boolean = false
)

/** MFCC 特征矩阵（帧数 × 39维） */
data class FeatureMatrix(
    val frames: List<FloatArray>,   // shape: [帧数, 39]
    val frameCount: Int,
    val featureDim: Int = 39
)

/** 声纹模板（3-5 个采集样本的特征矩阵） */
data class VoiceprintTemplate(
    val userId: Long,
    val featureVectors: List<FeatureMatrix>,
    val sampleCount: Int,
    val createdAt: Long
)

/** 音频格式 */
enum class AudioFormat { MP3, AAC, WAV, FLAC, UNKNOWN }

/** 音频来源 */
enum class AudioSource { RECORDED, IMPORTED, PRESET }

/** 音频文件 */
data class AudioFile(
    val id: Long,
    val userId: Long,
    val filePath: String,
    val fileName: String,
    val format: AudioFormat,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val source: AudioSource,
    val createdAt: Long
)

/** 认证记录 */
data class AuthRecord(
    val id: Long,
    val userId: Long,
    val timestamp: Long,
    val isSuccess: Boolean,
    val confidence: Float,
    val waveformData: FloatArray? = null,
    val mfccData: Array<FloatArray>? = null,   // MFCC 特征矩阵（帧数 × 13维）
    val inferenceTimeMs: Long
)

/** TFLite 推理结果 */
data class InferenceResult(
    val confidence: Float,
    val isMatch: Boolean,
    val inferenceTimeMs: Long
)
