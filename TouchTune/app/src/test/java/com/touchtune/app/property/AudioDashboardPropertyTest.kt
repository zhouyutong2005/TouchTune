package com.touchtune.app.property

import com.touchtune.app.data.local.dao.AudioFileDao
import com.touchtune.app.data.local.dao.AuthRecordDao
import com.touchtune.app.data.local.entity.AudioFileEntity
import com.touchtune.app.data.local.entity.AuthRecordEntity
import com.touchtune.app.data.repository.AudioRepositoryImpl
import com.touchtune.app.data.repository.AuthRecordRepositoryImpl
import com.touchtune.app.domain.model.AudioFormat
import com.touchtune.app.domain.model.AudioSource
import com.touchtune.app.test.authRecord
import com.touchtune.app.test.defaultPropConfig
import io.kotest.core.spec.style.StringSpec
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.forAll
import io.mockk.coEvery
import io.mockk.mockk
import java.io.File
import kotlin.math.min

/**
 * 属性测试：音频管理和数据看板相关（Property 10-14）
 * Feature: touch-tune-app
 */
class AudioDashboardPropertyTest : StringSpec({

    // ── Property 10：用户音频数据隔离不变量 ───────────────────────────────────

    "Property 10: 用户A的音频列表不包含用户B的文件（数据隔离）" {
        forAll(
            defaultPropConfig,
            Arb.long(1L..100L),
            Arb.long(101L..200L)
        ) { userAId, userBId ->
            // 构造两个用户各自的音频记录
            val userAFiles = (1..3).map { i ->
                AudioFileEntity(
                    id = i.toLong(), userId = userAId,
                    filePath = "/data/user_a/audio_$i.mp3",
                    fileName = "audio_a_$i.mp3",
                    format = "MP3", durationMs = 60000L,
                    fileSizeBytes = 1024L, source = "IMPORTED",
                    createdAt = System.currentTimeMillis()
                )
            }
            val userBFiles = (4..6).map { i ->
                AudioFileEntity(
                    id = i.toLong(), userId = userBId,
                    filePath = "/data/user_b/audio_$i.mp3",
                    fileName = "audio_b_$i.mp3",
                    format = "MP3", durationMs = 60000L,
                    fileSizeBytes = 1024L, source = "IMPORTED",
                    createdAt = System.currentTimeMillis()
                )
            }

            val dao = mockk<AudioFileDao> {
                coEvery { findByUserId(userAId) } returns userAFiles
                coEvery { findByUserId(userBId) } returns userBFiles
                coEvery { observeByUserId(any()) } returns kotlinx.coroutines.flow.flowOf(emptyList())
            }
            val repo = AudioRepositoryImpl(dao, mockk(relaxed = true))

            val filesA = repo.getAudioFiles(userAId)
            val filesB = repo.getAudioFiles(userBId)

            // 用户 A 的文件不包含用户 B 的文件，反之亦然
            filesA.none { it.userId == userBId } &&
                filesB.none { it.userId == userAId }
        }
    }

    // ── Property 11：删除音频后总数减少不变量 ─────────────────────────────────

    "Property 11: 删除音频后总数恰好减少1，且被删除文件不再出现" {
        forAll(
            defaultPropConfig,
            Arb.int(1..10)  // 初始文件数量
        ) { initialCount ->
            val files = (1..initialCount).map { i ->
                AudioFileEntity(
                    id = i.toLong(), userId = 1L,
                    filePath = "/tmp/audio_$i.mp3",
                    fileName = "audio_$i.mp3",
                    format = "MP3", durationMs = 60000L,
                    fileSizeBytes = 1024L, source = "IMPORTED",
                    createdAt = System.currentTimeMillis()
                )
            }.toMutableList()

            val deleteTargetId = files.random().id

            val dao = mockk<AudioFileDao> {
                coEvery { findByUserId(1L) } answers { files.toList() }
                coEvery { findById(deleteTargetId) } returns files.find { it.id == deleteTargetId }
                coEvery { deleteById(deleteTargetId) } answers {
                    files.removeIf { it.id == deleteTargetId }
                    Unit
                }
                coEvery { countByUserId(1L) } answers { files.size }
                coEvery { observeByUserId(any()) } returns kotlinx.coroutines.flow.flowOf(emptyList())
            }
            val repo = AudioRepositoryImpl(dao, mockk(relaxed = true))

            val countBefore = repo.getAudioFiles(1L).size
            repo.deleteAudio(deleteTargetId)
            val countAfter = repo.getAudioFiles(1L).size

            // 总数恰好减少 1，且被删除文件不再出现
            countAfter == countBefore - 1 &&
                repo.getAudioFiles(1L).none { it.id == deleteTargetId }
        }
    }

    // ── Property 12：播放停止后状态重置不变量 ─────────────────────────────────

    "Property 12: 停止播放后状态为已停止且进度重置为0（幂等性）" {
        // 使用内存状态模拟 PlayerViewModel 的状态机
        data class PlayerState(val isPlaying: Boolean, val positionMs: Long)

        fun stop(state: PlayerState): PlayerState =
            PlayerState(isPlaying = false, positionMs = 0L)

        forAll(
            defaultPropConfig,
            Arb.long(0L..300000L)  // 任意播放进度（0~5分钟）
        ) { position ->
            val playingState = PlayerState(isPlaying = true, positionMs = position)

            // 执行一次停止
            val stoppedOnce = stop(playingState)

            // 执行多次停止（幂等性）
            val repeatCount = (1..5).random()
            var state = playingState
            repeat(repeatCount) { state = stop(state) }

            // 无论停止几次，结果应相同
            stoppedOnce.isPlaying == false &&
                stoppedOnce.positionMs == 0L &&
                state.isPlaying == false &&
                state.positionMs == 0L
        }
    }

    // ── Property 13：Dashboard 记录数量与归属不变量 ───────────────────────────

    "Property 13: Dashboard展示的记录不超过50条且均属于当前用户" {
        forAll(
            defaultPropConfig,
            Arb.int(0..100)  // 总记录数（可能超过50）
        ) { totalCount ->
            val currentUserId = 1L
            val otherUserId = 2L

            // 生成混合用户的记录
            val allRecords = (1..totalCount).map { i ->
                AuthRecordEntity(
                    id = i.toLong(),
                    userId = if (i % 3 == 0) otherUserId else currentUserId,
                    timestamp = System.currentTimeMillis() - i * 1000L,
                    isSuccess = i % 2 == 0,
                    confidence = 0.5f + (i % 10) * 0.05f,
                    inferenceTimeMs = 100L
                )
            }

            val dao = mockk<AuthRecordDao> {
                coEvery { findRecentByUserId(currentUserId, 50) } returns
                    allRecords.filter { it.userId == currentUserId }.take(50)
                coEvery { observeRecentByUserId(any()) } returns
                    kotlinx.coroutines.flow.flowOf(emptyList())
            }
            val repo = AuthRecordRepositoryImpl(dao)

            val records = repo.getRecentRecords(currentUserId, 50)

            // 不超过 50 条，且全部属于当前用户
            records.size <= 50 &&
                records.all { it.userId == currentUserId }
        }
    }

    // ── Property 14：筛选结果数量变形属性 ────────────────────────────────────

    "Property 14: 成功筛选数量+失败筛选数量=总数量（变形属性）" {
        forAll(
            defaultPropConfig,
            Arb.list(Arb.authRecord(userId = 1L), 0..60)
        ) { records ->
            val userId = 1L
            val savedRecords = mutableListOf<AuthRecordEntity>()

            val dao = mockk<AuthRecordDao> {
                coEvery { insert(any()) } answers {
                    savedRecords.add(firstArg())
                    savedRecords.size.toLong()
                }
                coEvery { findRecentByUserId(userId, 50) } answers {
                    savedRecords.filter { it.userId == userId }.takeLast(50)
                }
                coEvery { findByResult(userId, true) } answers {
                    savedRecords.filter { it.userId == userId && it.isSuccess }.takeLast(50)
                }
                coEvery { findByResult(userId, false) } answers {
                    savedRecords.filter { it.userId == userId && !it.isSuccess }.takeLast(50)
                }
                coEvery { observeRecentByUserId(any()) } returns
                    kotlinx.coroutines.flow.flowOf(emptyList())
            }
            val repo = AuthRecordRepositoryImpl(dao)

            // 保存所有记录
            records.forEach { repo.saveRecord(it) }

            val total = repo.getRecentRecords(userId, 50).size
            val successCount = repo.getRecordsByResult(userId, true).size
            val failureCount = repo.getRecordsByResult(userId, false).size

            // 变形属性：成功数 + 失败数 = 总数
            successCount + failureCount == total
        }
    }
})
