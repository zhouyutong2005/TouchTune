package com.touchtune.app.domain.usecase

import com.touchtune.app.data.local.PreferenceStore
import com.touchtune.app.data.repository.UserRepository
import com.touchtune.app.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

/** 注册用户 */
class RegisterUserUseCase @Inject constructor(
    private val userRepository: UserRepository
) {
    suspend operator fun invoke(username: String, password: String): Result<User> =
        userRepository.registerUser(username, password)
}

/** 密码登录 */
class LoginUserUseCase @Inject constructor(
    private val userRepository: UserRepository,
    private val preferenceStore: PreferenceStore
) {
    suspend operator fun invoke(username: String, password: String): Result<User> {
        val result = userRepository.validateCredentials(username, password)
        if (result.isSuccess) {
            val user = result.getOrThrow()
            preferenceStore.setCurrentUser(user.id)
            userRepository.updateLastLogin(user.id)
        }
        return result
    }
}

/** 注销 */
class LogoutUseCase @Inject constructor(
    private val preferenceStore: PreferenceStore
) {
    suspend operator fun invoke() {
        preferenceStore.clearCurrentUser()
    }
}

/** 获取当前登录用户 ID 流 */
class GetCurrentUserUseCase @Inject constructor(
    private val userRepository: UserRepository,
    private val preferenceStore: PreferenceStore
) {
    val currentUserId: Flow<Long?> = preferenceStore.currentUserId
    val isLoggedIn: Flow<Boolean> = preferenceStore.isLoggedIn

    suspend fun getCurrentUser(): User? {
        val userId = preferenceStore.currentUserId.firstOrNull() ?: return null
        return userRepository.getUserById(userId)
    }
}
