package com.touchtune.app.property

import com.google.gson.Gson
import com.touchtune.app.data.audio.MfccFeatureExtractor
import com.touchtune.app.data.local.dao.VoiceprintDao
import com.touchtune.app.data.local.entity.VoiceprintTemplateEntity
import com.touchtune.app.data.repository.VoiceprintRepositoryImpl
import com.touchtune.app.domain.model.FeatureMatrix
import com.touchtune.app.domain.model.VoiceprintTemplate
import com.touchtune.app.test.authRecord
import com.touchtune.app.test.defaultPropConfig
import com.touchtune.app.test.nonSilentPcm
import com.touchtune.app.test.voiceprintTemplate
import io.kotest.core.spec.style.StringSpec
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.forAll
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlin.math.abs

/**
 * 属性测试：声纹相关（Property 6-9）
 * Feature: touch-tune-app
 */
class VoiceprintPropertyTest : StringSpec({

    val gson = Gson()

    // ── Property 6：声纹模板特征向量数量不变量 ────────────────────────────────

    "Property 6: 声纹模板中特征向量数量等于有效采集次数（3-5次）" {
        forAll(
            defaultPropConfig,
            Arb.voiceprintTemplate(sampleCount = 3..5)
        ) { template ->
            // 模板中的特征向量数量应等于 sampleCount
            template.featureVectors.size == template.sampleCount &&
                template.sampleCount in 3..5
        }
    }

    // ── Property 7：声纹模板序列化往返一致性 ──────────────────────────────────

    "Property 7: 声纹模板序列化后存入Room再读取，特征向量在误差1e-6内一致" {
        forAll(
            defaultPropConfig,
            Arb.voiceprintTemplate(sampleCount = 3..5, featureDim = 39)
        ) { template ->
            val entitySlot = slot<VoiceprintTemplateEntity>()
            val dao = mockk<VoiceprintDao> {
                coEvery { insertOrReplace(capture(entitySlot)) } returns 1L
                coEvery { findByUserId(any()) } answers {
                    entitySlot.captured
                }
            }
            val repo = VoiceprintRepositoryImpl(dao, gson, mockk(relaxed = true))

            // 保存
            repo.saveTemplate(template)

            // 读取
            val loaded = repo.getTemplate(template.userId)

            if (loaded == null) return@forAll false

            // 验证特征向量在误差 1e-6 内一致
            template.featureVectors.size == loaded.featureVectors.size &&
                template.featureVectors.zip(loaded.featureVectors).all { (orig, restored) ->
                    orig.frames.size == restored.frames.size &&
                        orig.frames.zip(restored.frames).all { (f1, f2) ->
                            f1.size == f2.size &&
                                f1.zip(f2.toList()).all { (a, b) -> abs(a - b) < 1e-6f }
                        }
                }
        }
    }

    // ── Property 8：认证响应时间性能属性 ──────────────────────────────────────

    "Property 8: 特征提取的端到端时间应在500ms内（性能验证）" {
        forAll(defaultPropConfig, Arb.nonSilentPcm()) { pcmData ->
            runTest {
                val extractor = MfccFeatureExtractor()
                val startTime = System.currentTimeMillis()
                extractor.extractFeatures(pcmData, 44100)
                val elapsed = System.currentTimeMillis() - startTime
                // 特征提取应在 500ms 内完成（认证端到端 2000ms 的主要耗时）
                elapsed < 500L
            }
        }
    }

    // ── Property 9：认证记录持久化不变量 ──────────────────────────────────────

    "Property 9: 任意认证操作后AuthRecordRepository中存在对应记录" {
        forAll(
            defaultPropConfig,
            Arb.authRecord(userId = 1L)
        ) { record ->
            val savedRecords = mutableListOf<com.touchtune.app.data.local.entity.AuthRecordEntity>()
            val dao = mockk<com.touchtune.app.data.local.dao.AuthRecordDao> {
                coEvery { insert(any()) } answers {
                    savedRecords.add(firstArg())
                    savedRecords.size.toLong()
                }
                coEvery { findRecentByUserId(any(), any()) } answers {
                    savedRecords.filter { it.userId == firstArg<Long>() }
                }
            }
            val repo = com.touchtune.app.data.repository.AuthRecordRepositoryImpl(dao)

            // 保存记录
            repo.saveRecord(record)

            // 验证记录存在且字段正确
            val saved = repo.getRecentRecords(record.userId, 50)
            saved.isNotEmpty() &&
                saved.any { r ->
                    r.userId == record.userId &&
                        r.isSuccess == record.isSuccess &&
                        abs(r.confidence - record.confidence) < 1e-6f
                }
        }
    }
})
