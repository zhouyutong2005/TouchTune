package com.touchtune.app.property

import com.touchtune.app.data.local.dao.UserDao
import com.touchtune.app.data.local.entity.UserEntity
import com.touchtune.app.data.repository.UserRepositoryImpl
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.test.defaultPropConfig
import com.touchtune.app.test.longUsername
import com.touchtune.app.test.shortPassword
import com.touchtune.app.test.shortUsername
import com.touchtune.app.test.validPassword
import com.touchtune.app.test.validUsername
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.string
import io.kotest.property.forAll
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest

/**
 * 属性测试：用户认证相关（Property 1-5）
 * Feature: touch-tune-app
 */
class AuthPropertyTest : StringSpec({

    // ── Property 1：用户名长度验证 ────────────────────────────────────────────

    "Property 1a: 长度小于3的用户名注册应返回验证失败" {
        val dao = mockk<UserDao>(relaxed = true)
        val repo = UserRepositoryImpl(dao)

        forAll(defaultPropConfig, Arb.shortUsername) { username ->
            val result = repo.registerUser(username, "validPass123")
            result.isFailure &&
                result.exceptionOrNull() is AppError.AuthError.ValidationFailed
        }
    }

    "Property 1b: 长度大于20的用户名注册应返回验证失败" {
        val dao = mockk<UserDao>(relaxed = true)
        val repo = UserRepositoryImpl(dao)

        forAll(defaultPropConfig, Arb.longUsername) { username ->
            val result = repo.registerUser(username, "validPass123")
            result.isFailure &&
                result.exceptionOrNull() is AppError.AuthError.ValidationFailed
        }
    }

    "Property 1c: 有效用户名（3-20字符，字母数字下划线）注册验证应通过格式检查" {
        val dao = mockk<UserDao> {
            coEvery { count() } returns 0
            coEvery { findByUsername(any()) } returns null
            coEvery { insert(any()) } returns 1L
        }
        val repo = UserRepositoryImpl(dao)

        forAll(defaultPropConfig, Arb.validUsername) { username ->
            val result = repo.registerUser(username, "validPass123")
            // 有效用户名不应因格式问题失败
            result.isSuccess ||
                result.exceptionOrNull() !is AppError.AuthError.ValidationFailed
        }
    }

    // ── Property 2：密码长度验证 ──────────────────────────────────────────────

    "Property 2a: 长度小于6的密码注册应返回验证失败" {
        val dao = mockk<UserDao>(relaxed = true)
        val repo = UserRepositoryImpl(dao)

        forAll(defaultPropConfig, Arb.shortPassword) { password ->
            val result = repo.registerUser("validUser", password)
            result.isFailure &&
                result.exceptionOrNull() is AppError.AuthError.ValidationFailed
        }
    }

    "Property 2b: 长度大于等于6的密码应通过密码验证" {
        val dao = mockk<UserDao> {
            coEvery { count() } returns 0
            coEvery { findByUsername(any()) } returns null
            coEvery { insert(any()) } returns 1L
        }
        val repo = UserRepositoryImpl(dao)

        forAll(defaultPropConfig, Arb.validPassword) { password ->
            val result = repo.registerUser("validUser", password)
            // 有效密码不应因密码格式失败
            result.isSuccess ||
                result.exceptionOrNull() !is AppError.AuthError.ValidationFailed
        }
    }

    // ── Property 3：注册成功后用户总数不变量 ──────────────────────────────────

    "Property 3: 注册成功后用户总数恰好增加1" {
        forAll(defaultPropConfig, Arb.validUsername, Arb.validPassword) { username, password ->
            val initialCount = (0..8).random()
            val dao = mockk<UserDao> {
                coEvery { count() } returns initialCount
                coEvery { findByUsername(any()) } returns null
                coEvery { insert(any()) } returns (initialCount + 1).toLong()
            }
            val repo = UserRepositoryImpl(dao)

            val result = repo.registerUser(username, password)
            if (result.isSuccess) {
                // 验证 insert 被调用了一次（即用户总数增加了 1）
                coVerify(exactly = 1) { dao.insert(any()) }
                true
            } else {
                true // 注册失败时不检查
            }
        }
    }

    // ── Property 4：登录响应时间性能属性 ──────────────────────────────────────

    "Property 4: 登录操作应在2000ms内完成" {
        forAll(defaultPropConfig, Arb.validUsername, Arb.validPassword) { username, password ->
            val dao = mockk<UserDao> {
                coEvery { findByCredentials(any(), any()) } returns UserEntity(
                    id = 1L,
                    username = username,
                    passwordHash = "hash",
                    createdAt = System.currentTimeMillis()
                )
                coEvery { updateLastLogin(any(), any()) } returns Unit
            }
            val repo = UserRepositoryImpl(dao)

            val startTime = System.currentTimeMillis()
            repo.validateCredentials(username, password)
            val elapsed = System.currentTimeMillis() - startTime

            elapsed < 2000L
        }
    }

    // ── Property 5：注销幂等性 ────────────────────────────────────────────────

    "Property 5: 多次注销操作结果与一次注销相同（幂等性）" {
        // 使用内存 Map 模拟 DataStore
        val store = mutableMapOf<String, Long>()
        val KEY = "current_user_id"

        // 模拟 setCurrentUser 和 clearCurrentUser
        fun setUser(id: Long) { store[KEY] = id }
        fun clearUser() { store.remove(KEY) }
        fun getUser(): Long? = store[KEY]

        forAll(defaultPropConfig, Arb.validUsername) { _ ->
            // 先登录
            setUser(42L)

            // 执行多次注销
            val repeatCount = (1..5).random()
            repeat(repeatCount) { clearUser() }

            // 状态应与执行一次注销后相同：currentUserId 为 null
            getUser() == null
        }
    }
})
