package com.touchtune.app.test

import com.touchtune.app.domain.model.AuthRecord
import com.touchtune.app.domain.model.FeatureMatrix
import com.touchtune.app.domain.model.VoiceprintTemplate
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.float
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.string
import io.kotest.property.arbitrary.filter
import io.kotest.property.arbitrary.map

// ─────────────────────────────────────────────────────────────────────────────
// 自定义 Arb 生成器
// ─────────────────────────────────────────────────────────────────────────────

/** 生成有效用户名（3-20 字符，仅字母数字下划线） */
val Arb.Companion.validUsername: Arb<String>
    get() = Arb.string(3..20).filter { s ->
        s.matches(Regex("^[a-zA-Z0-9_]{3,20}$"))
    }

/** 生成无效用户名（长度 < 3 或 > 20） */
val Arb.Companion.shortUsername: Arb<String>
    get() = Arb.string(0..2)

val Arb.Companion.longUsername: Arb<String>
    get() = Arb.string(21..50)

/** 生成有效密码（长度 >= 6） */
val Arb.Companion.validPassword: Arb<String>
    get() = Arb.string(6..30)

/** 生成无效密码（长度 < 6） */
val Arb.Companion.shortPassword: Arb<String>
    get() = Arb.string(0..5)

/** 生成随机 FeatureMatrix（指定帧数和维度） */
fun Arb.Companion.featureMatrix(
    frameCount: IntRange = 10..50,
    featureDim: Int = 39
): Arb<FeatureMatrix> = arbitrary {
    val frames = (1..it.random.nextInt(frameCount.first, frameCount.last + 1)).map {
        FloatArray(featureDim) { _ -> it.random.nextFloat() * 2f - 1f }
    }
    FeatureMatrix(frames = frames, frameCount = frames.size, featureDim = featureDim)
}

/** 生成随机声纹模板（3-5 个特征矩阵） */
fun Arb.Companion.voiceprintTemplate(
    userId: Long = 1L,
    sampleCount: IntRange = 3..5,
    featureDim: Int = 39
): Arb<VoiceprintTemplate> = arbitrary {
    val count = it.random.nextInt(sampleCount.first, sampleCount.last + 1)
    val vectors = (1..count).map { _ ->
        val frames = (1..20).map { _ ->
            FloatArray(featureDim) { _ -> it.random.nextFloat() * 2f - 1f }
        }
        FeatureMatrix(frames = frames, frameCount = frames.size, featureDim = featureDim)
    }
    VoiceprintTemplate(
        userId = userId,
        featureVectors = vectors,
        sampleCount = count,
        createdAt = System.currentTimeMillis()
    )
}

/** 生成随机认证记录 */
fun Arb.Companion.authRecord(userId: Long = 1L): Arb<AuthRecord> = arbitrary {
    AuthRecord(
        id = it.random.nextLong(1, Long.MAX_VALUE),
        userId = userId,
        timestamp = System.currentTimeMillis() - it.random.nextLong(0, 7 * 24 * 3600 * 1000),
        isSuccess = it.random.nextBoolean(),
        confidence = it.random.nextFloat(),
        inferenceTimeMs = it.random.nextLong(10, 500)
    )
}

/** 生成非静音 PCM 数据（至少 200ms，RMS 能量高于静音阈值） */
fun Arb.Companion.nonSilentPcm(
    minSamples: Int = 8820,   // 200ms @ 44100Hz
    maxSamples: Int = 44100   // 1s @ 44100Hz
): Arb<ShortArray> = arbitrary {
    val size = it.random.nextInt(minSamples, maxSamples + 1)
    ShortArray(size) {
        // 生成振幅在 500~5000 之间的随机信号，确保不是静音
        val amplitude = it.random.nextInt(500, 5000)
        (it.random.nextInt(-amplitude, amplitude)).toShort()
    }
}

/** 生成 2 秒以内的 PCM 数据 */
fun Arb.Companion.shortPcm(
    maxSamples: Int = 88200   // 2s @ 44100Hz
): Arb<ShortArray> = Arb.nonSilentPcm(maxSamples = maxSamples)

/** 默认属性测试配置：100 次迭代 */
val defaultPropConfig = io.kotest.property.PropTestConfig(
    iterations = 100
)
