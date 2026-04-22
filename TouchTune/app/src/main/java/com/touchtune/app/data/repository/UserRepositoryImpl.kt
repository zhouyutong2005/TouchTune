package com.touchtune.app.data.repository

import com.touchtune.app.data.local.dao.UserDao
import com.touchtune.app.data.local.entity.UserEntity
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.model.User
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/** 用户存储库接口 */
interface UserRepository {
    suspend fun registerUser(username: String, password: String): Result<User>
    suspend fun validateCredentials(username: String, password: String): Result<User>
    suspend fun getUserByUsername(username: String): User?
    suspend fun getUserById(id: Long): User?
    suspend fun getAllUsers(): List<User>
    suspend fun getUserCount(): Int
    suspend fun updateLastLogin(userId: Long)
}

@Singleton
class UserRepositoryImpl @Inject constructor(
    private val userDao: UserDao
) : UserRepository {

    companion object {
        private const val MAX_USERS = 10
        private val USERNAME_REGEX = Regex("^[a-zA-Z0-9\u4e00-\u9fa5_]{3,20}$")
    }

    override suspend fun registerUser(username: String, password: String): Result<User> {
        // 用户名格式验证
        if (!USERNAME_REGEX.matches(username)) {
            return Result.failure(
                AppError.AuthError.ValidationFailed("username", "用户名需为 3-20 个字符，仅支持字母、数字、中文和下划线")
            )
        }
        // 密码长度验证
        if (password.length < 6) {
            return Result.failure(
                AppError.AuthError.ValidationFailed("password", "密码至少需要 6 个字符")
            )
        }
        // 用户数量上限
        if (userDao.count() >= MAX_USERS) {
            return Result.failure(AppError.AuthError.MaxUsersReached)
        }
        // 用户名唯一性
        if (userDao.findByUsername(username) != null) {
            return Result.failure(AppError.AuthError.UserAlreadyExists)
        }

        return try {
            val entity = UserEntity(
                username = username,
                passwordHash = hashPassword(password),
                createdAt = System.currentTimeMillis()
            )
            val id = userDao.insert(entity)
            Result.success(entity.copy(id = id).toDomain())
        } catch (e: Exception) {
            Result.failure(AppError.StorageError.DatabaseError)
        }
    }

    override suspend fun validateCredentials(username: String, password: String): Result<User> {
        val entity = userDao.findByCredentials(username, hashPassword(password))
            ?: return Result.failure(AppError.AuthError.InvalidCredentials)
        return Result.success(entity.toDomain())
    }

    override suspend fun getUserByUsername(username: String): User? =
        userDao.findByUsername(username)?.toDomain()

    override suspend fun getUserById(id: Long): User? =
        userDao.findById(id)?.toDomain()

    override suspend fun getAllUsers(): List<User> =
        userDao.findAll().map { it.toDomain() }

    override suspend fun getUserCount(): Int = userDao.count()

    override suspend fun updateLastLogin(userId: Long) {
        userDao.updateLastLogin(userId, System.currentTimeMillis())
    }

    // ── 工具方法 ──────────────────────────────────────────────────────────────

    private fun hashPassword(password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(password.toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    private fun UserEntity.toDomain() = User(
        id = id,
        username = username,
        createdAt = createdAt
    )
}
