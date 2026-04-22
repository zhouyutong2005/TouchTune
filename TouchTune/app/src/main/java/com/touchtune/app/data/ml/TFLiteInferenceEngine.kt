package com.touchtune.app.data.ml

import android.content.Context
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.model.FeatureMatrix
import com.touchtune.app.domain.model.InferenceResult
import com.touchtune.app.domain.model.VoiceprintTemplate
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import javax.inject.Inject
import javax.inject.Singleton

/** 推理引擎接口 */
interface InferenceEngine {
    suspend fun infer(
        inputFeatures: FeatureMatrix,
        enrolledTemplate: VoiceprintTemplate
    ): Result<InferenceResult>
    suspend fun warmUp()
    fun isAvailable(): Boolean
}

/**
 * TensorFlow Lite 声纹推理引擎
 * 输入：[1, MAX_FRAMES, 39] 浮点张量
 * 输出：[1, 1] 置信度分数（0.0~1.0）
 */
@Singleton
class TFLiteInferenceEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : InferenceEngine {

    companion object {
        private const val MODEL_FILE = "voiceprint_model.tflite"
        private const val MAX_FRAMES = 100
        private const val FEATURE_DIM = 39
        private const val MATCH_THRESHOLD = 0.75f
    }

    private var interpreter: Interpreter? = null
    private var isModelLoaded = false

    override fun isAvailable(): Boolean = isModelLoaded

    override suspend fun warmUp() = withContext(Dispatchers.IO) {
        try {
            val model = loadModelFile()
            interpreter = Interpreter(model, Interpreter.Options().apply {
                numThreads = 2
            })
            isModelLoaded = true
        } catch (e: Exception) {
            // 模型文件不存在时（开发阶段），静默失败
            isModelLoaded = false
        }
    }

    override suspend fun infer(
        inputFeatures: FeatureMatrix,
        enrolledTemplate: VoiceprintTemplate
    ): Result<InferenceResult> = withContext(Dispatchers.Default) {
        if (!isModelLoaded || interpreter == null) {
            // 模型未加载时，使用余弦相似度作为降级方案
            return@withContext inferWithCosineSimilarity(inputFeatures, enrolledTemplate)
        }

        try {
            val startTime = System.currentTimeMillis()
            val inputBuffer = prepareInputBuffer(inputFeatures)
            val outputBuffer = Array(1) { FloatArray(1) }

            interpreter!!.run(inputBuffer, outputBuffer)

            val confidence = outputBuffer[0][0]
            val inferenceTime = System.currentTimeMillis() - startTime

            Result.success(
                InferenceResult(
                    confidence = confidence,
                    isMatch = confidence >= MATCH_THRESHOLD,
                    inferenceTimeMs = inferenceTime
                )
            )
        } catch (e: Exception) {
            Result.failure(AppError.VoiceprintError.InferenceFailed)
        }
    }

    /**
     * 降级方案：余弦相似度匹配
     * 当 TFLite 模型不可用时，直接比较特征向量的余弦相似度
     */
    private fun inferWithCosineSimilarity(
        inputFeatures: FeatureMatrix,
        enrolledTemplate: VoiceprintTemplate
    ): Result<InferenceResult> {
        val startTime = System.currentTimeMillis()

        // 计算输入特征的均值向量
        val inputMean = computeMeanVector(inputFeatures)

        // 计算模板中所有样本的均值向量，再取平均
        val templateMeans = enrolledTemplate.featureVectors.map { computeMeanVector(it) }
        val templateMean = FloatArray(FEATURE_DIM) { d ->
            templateMeans.map { it[d] }.average().toFloat()
        }

        val similarity = cosineSimilarity(inputMean, templateMean)
        // 将相似度从 [-1, 1] 映射到 [0, 1]
        val confidence = ((similarity + 1f) / 2f).coerceIn(0f, 1f)

        return Result.success(
            InferenceResult(
                confidence = confidence,
                isMatch = confidence >= MATCH_THRESHOLD,
                inferenceTimeMs = System.currentTimeMillis() - startTime
            )
        )
    }

    private fun computeMeanVector(matrix: FeatureMatrix): FloatArray {
        if (matrix.frames.isEmpty()) return FloatArray(FEATURE_DIM)
        return FloatArray(FEATURE_DIM) { d ->
            matrix.frames.map { it.getOrElse(d) { 0f } }.average().toFloat()
        }
    }

    private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = Math.sqrt(normA) * Math.sqrt(normB)
        return if (denom == 0.0) 0f else (dot / denom).toFloat()
    }

    private fun prepareInputBuffer(features: FeatureMatrix): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(1 * MAX_FRAMES * FEATURE_DIM * 4)
            .order(ByteOrder.nativeOrder())

        val frames = features.frames
        for (f in 0 until MAX_FRAMES) {
            for (d in 0 until FEATURE_DIM) {
                val value = if (f < frames.size) frames[f].getOrElse(d) { 0f } else 0f
                buffer.putFloat(value)
            }
        }
        buffer.rewind()
        return buffer
    }

    private fun loadModelFile(): MappedByteBuffer {
        val assetFileDescriptor = context.assets.openFd(MODEL_FILE)
        val inputStream = FileInputStream(assetFileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        return fileChannel.map(
            FileChannel.MapMode.READ_ONLY,
            assetFileDescriptor.startOffset,
            assetFileDescriptor.declaredLength
        )
    }
}
