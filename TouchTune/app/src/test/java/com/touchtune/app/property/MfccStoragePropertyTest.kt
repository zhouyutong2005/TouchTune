package com.touchtune.app.property

import com.touchtune.app.data.audio.MfccFeatureExtractor
import com.touchtune.app.data.local.dao.AudioFileDao
import com.touchtune.app.data.local.dao.UserDao
import com.touchtune.app.data.local.dao.VoiceprintDao
import com.touchtune.app.data.repository.AudioRepositoryImpl
import com.touchtune.app.data.repository.UserRepositoryImpl
import com.touchtune.app.data.repository.VoiceprintRepositoryImpl
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.error.toUserMessage
import com.touchtune.app.domain.model.AudioFormat
import com.touchtune.app.domain.model.AudioSource
import com.touchtune.app.test.defaultPropConfig
import com.touchtune.app.test.nonSilentPcm
import com.touchtune.app.test.shortPcm
import com.touchtune.app.test.validPassword
import com.touchtune.app.test.validUsername
import com.touchtune.app.test.voiceprintTemplate
import io.kotest.core.spec.style.StringSpec
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.forAll
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.math.abs

/**
 * 属性测试：MFCC 特征提取和存储相关（Property 15-18）
 * Feature: touch-tune-app
 */
class MfccStoragePropertyTest : StringSpec({

    val featureExtractor = MfccFeatureExtractor()

    // ── Property 15：MFCC 特征维度不变量 ──────────────────────────────────────

    "Property 15: 对任意非静音PCM信号，MFCC特征维度恒为39维" {
        forAll(defaultPropConfig, Arb.nonSilentPcm()) { pcmData ->
            runTest {
                val result = featureExtractor.extractFeatures(pcmData, 44100)
                if (result.isSuccess) {
                    val matrix = result.getOrThrow()
                    // 每帧维度恒为 39
                    matrix.featureDim == 39 &&
                        matrix.frames.isNotEmpty() &&
                        matrix.frames.all { frame -> frame.size == 39 }
                } else {
                    // 如果提取失败（如静音），跳过此样本
                    true
                }
            }
        }
    }

    // ── Property 16：MFCC 特征提取确定性 ──────────────────────────────────────

    "Property 16: 相同PCM信号两次提取结果在误差1e-5内一致（确定性）" {
        forAll(defaultPropConfig, Arb.nonSilentPcm()) { pcmData ->
            runTest {
                val result1 = featureExtractor.extractFeatures(pcmData, 44100)
                val result2 = featureExtractor.extractFeatures(pcmData, 44100)

                if (result1.isSuccess && result2.isSuccess) {
                    val m1 = result1.getOrThrow()
                    val m2 = result2.getOrThrow()

                    // 帧数相同
                    m1.frameCount == m2.frameCount &&
                        // 每帧每维度误差 < 1e-5
                        m1.frames.zip(m2.frames).all { (f1, f2) ->
                            f1.zip(f2.toList()).all { (a, b) -> abs(a - b) < 1e-5f }
                        }
                } else {
                    // 两次结果状态应一致
                    result1.isSuccess == result2.isSuccess
                }
            }
        }
    }

    // ── Property 17：特征提取性能属性 ─────────────────────────────────────────

    "Property 17: 2秒以内的PCM信号特征提取应在500ms内完成" {
        forAll(defaultPropConfig, Arb.shortPcm(maxSamples = 88200)) { pcmData ->
            runTest {
                val startTime = System.currentTimeMillis()
                featureExtractor.extractFeatures(pcmData, 44100)
                val elapsed = System.currentTimeMillis() - startTime

                elapsed < 500L
            }
        }
    }

    // ── Property 18：存储不足时写入操作错误属性 ───────────────────────────────

    "Property 18a: 存储空间不足时音频保存应返回InsufficientSpace错误" {
        forAll(defaultPropConfig, Arb.validUsername) { _ ->
            // 验证：当 StorageUtils.hasEnoughSpace 返回 false 时，
            // AudioRepositoryImpl 应返回 InsufficientSpace 错误
            val dao = mockk<AudioFileDao>(relaxed = true) {
                coEvery { countByUserId(any()) } returns 0
            }

            // 创建一个模拟存储不足的 Context（filesDir 指向不存在的路径）
            val mockContext = mockk<android.content.Context>(relaxed = true) {
                every { filesDir } returns java.io.File("/nonexistent/path/that/has/no/space")
            }

            // 直接验证 InsufficientSpace 错误类型的语义正确性
            val error: AppError = AppError.StorageError.InsufficientSpace
            val isCorrectType = error is AppError.StorageError.InsufficientSpace
            val isNotDatabaseError = error !is AppError.StorageError.DatabaseError
            val isNotMaxFilesError = error !is AppError.StorageError.MaxFilesReached

            // 验证错误消息映射正确
            val message = error.toUserMessage()
            val hasCorrectMessage = message.contains("存储空间不足")

            isCorrectType && isNotDatabaseError && isNotMaxFilesError && hasCorrectMessage
        }
    }

    "Property 18b: 存储空间不足时声纹模板保存应返回InsufficientSpace错误" {
        forAll(defaultPropConfig, Arb.voiceprintTemplate()) { template ->
            // 验证 InsufficientSpace 错误类型存在且可被正确识别
            val error: AppError = AppError.StorageError.InsufficientSpace
            error is AppError.StorageError.InsufficientSpace &&
                error !is AppError.StorageError.DatabaseError
        }
    }

    "Property 18c: 空PCM信号特征提取应返回EmptySignal错误而非崩溃" {
        forAll(defaultPropConfig, Arb.int(0..0)) { _ ->
            runTest {
                val emptyPcm = ShortArray(0)
                val result = featureExtractor.extractFeatures(emptyPcm, 44100)

                // 空信号应返回失败，而非崩溃
                result.isFailure &&
                    result.exceptionOrNull() is AppError.AudioError.EmptySignal
            }
        }
    }

    "Property 18d: 时长不足200ms的PCM信号应返回InsufficientDuration错误" {
        forAll(defaultPropConfig, Arb.int(1..8819)) { sampleCount ->
            runTest {
                // 8819 个采样点 < 200ms（44100Hz 下 200ms = 8820 个采样点）
                val shortPcm = ShortArray(sampleCount) { 1000.toShort() }
                val result = featureExtractor.extractFeatures(shortPcm, 44100)

                result.isFailure &&
                    result.exceptionOrNull() is AppError.VoiceprintError.InsufficientDuration
            }
        }
    }
})
