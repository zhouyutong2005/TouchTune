package com.touchtune.app.domain.usecase

import com.touchtune.app.data.audio.FeatureExtractor
import com.touchtune.app.data.ml.InferenceEngine
import com.touchtune.app.data.repository.AuthRecordRepository
import com.touchtune.app.data.repository.VoiceprintRepository
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.model.AuthRecord
import com.touchtune.app.domain.model.FeatureMatrix
import com.touchtune.app.domain.model.InferenceResult
import com.touchtune.app.domain.model.VoiceprintTemplate
import javax.inject.Inject

/**
 * 声纹注册 Use Case
 * 接收多次采集的 PCM 数据，提取特征，合并为声纹模板并持久化
 */
class EnrollVoiceprintUseCase @Inject constructor(
    private val featureExtractor: FeatureExtractor,
    private val voiceprintRepository: VoiceprintRepository
) {
    suspend operator fun invoke(
        userId: Long,
        pcmSamples: List<ShortArray>,
        sampleRate: Int = 44100
    ): Result<VoiceprintTemplate> {
        if (pcmSamples.size < 3) {
            return Result.failure(AppError.VoiceprintError.InsufficientSamples)
        }

        // 提取每个样本的特征
        val featureVectors = mutableListOf<FeatureMatrix>()
        for (pcm in pcmSamples) {
            val result = featureExtractor.extractFeatures(pcm, sampleRate)
            if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
            featureVectors.add(result.getOrThrow())
        }

        val template = VoiceprintTemplate(
            userId = userId,
            featureVectors = featureVectors,
            sampleCount = featureVectors.size,
            createdAt = System.currentTimeMillis()
        )

        return voiceprintRepository.saveTemplate(template).map { template }
    }
}

/**
 * 声纹认证 Use Case
 * 接收单次 PCM 数据，提取特征，与已注册模板比对，记录结果
 */
class AuthenticateVoiceprintUseCase @Inject constructor(
    private val featureExtractor: FeatureExtractor,
    private val inferenceEngine: InferenceEngine,
    private val voiceprintRepository: VoiceprintRepository,
    private val authRecordRepository: AuthRecordRepository
) {
    suspend operator fun invoke(
        userId: Long,
        pcmData: ShortArray,
        sampleRate: Int = 44100
    ): Result<InferenceResult> {
        // 1. 获取已注册声纹模板
        val template = voiceprintRepository.getTemplate(userId)
            ?: return Result.failure(AppError.VoiceprintError.NoVoiceprintRegistered)

        // 2. 提取输入特征
        val featureResult = featureExtractor.extractFeatures(pcmData, sampleRate)
        if (featureResult.isFailure) return Result.failure(featureResult.exceptionOrNull()!!)
        val features = featureResult.getOrThrow()

        // 3. TFLite 推理
        val inferResult = inferenceEngine.infer(features, template)
        if (inferResult.isFailure) return inferResult

        val result = inferResult.getOrThrow()

        // 4. 将 PCM 波形降采样为可视化数据（最多 500 个点）并存入认证记录
        val waveformData = downsampleForVisualization(pcmData, targetPoints = 500)

        // 5. 将 MFCC 特征矩阵降采样为可视化数据（最多 50 帧 × 13 维）
        val mfccData = downsampleMfcc(features, maxFrames = 50)

        // 6. 记录认证结果（含波形和 MFCC 数据）
        val record = AuthRecord(
            id = 0,
            userId = userId,
            timestamp = System.currentTimeMillis(),
            isSuccess = result.isMatch,
            confidence = result.confidence,
            waveformData = waveformData,
            mfccData = mfccData,
            inferenceTimeMs = result.inferenceTimeMs
        )
        authRecordRepository.saveRecord(record)

        return Result.success(result)
    }

    private fun downsampleForVisualization(pcm: ShortArray, targetPoints: Int): FloatArray {
        if (pcm.isEmpty()) return FloatArray(0)
        val step = (pcm.size.toFloat() / targetPoints).coerceAtLeast(1f)
        val maxAmplitude = Short.MAX_VALUE.toFloat()
        return FloatArray(minOf(targetPoints, pcm.size)) { i ->
            val srcIdx = (i * step).toInt().coerceIn(0, pcm.size - 1)
            pcm[srcIdx].toFloat() / maxAmplitude
        }
    }

    private fun downsampleMfcc(features: FeatureMatrix, maxFrames: Int): Array<FloatArray> {
        val frames = features.frames
        if (frames.isEmpty()) return emptyArray()
        val step = (frames.size.toFloat() / maxFrames).coerceAtLeast(1f)
        val targetFrames = minOf(maxFrames, frames.size)
        return Array(targetFrames) { i ->
            val srcIdx = (i * step).toInt().coerceIn(0, frames.size - 1)
            frames[srcIdx].take(13).toFloatArray()
        }
    }
}
