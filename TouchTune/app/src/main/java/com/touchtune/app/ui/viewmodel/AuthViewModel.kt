package com.touchtune.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.touchtune.app.data.local.PreferenceStore
import com.touchtune.app.data.repository.UserRepository
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.error.toUserMessage
import com.touchtune.app.domain.model.User
import com.touchtune.app.domain.usecase.GetCurrentUserUseCase
import com.touchtune.app.domain.usecase.LoginUserUseCase
import com.touchtune.app.domain.usecase.LogoutUseCase
import com.touchtune.app.domain.usecase.RegisterUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val isLoading: Boolean = false,
    val currentUser: User? = null,
    val allUsers: List<User> = emptyList(),       // 设备上所有用户
    val errorMessage: String? = null,
    val isLoggedIn: Boolean = false,
    val loginSuccess: Boolean = false,
    val registerSuccess: Boolean = false,
    val showUserSwitcher: Boolean = false          // 是否显示用户切换面板
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val registerUserUseCase: RegisterUserUseCase,
    private val loginUserUseCase: LoginUserUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val userRepository: UserRepository,
    private val preferenceStore: PreferenceStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val isLoggedIn = getCurrentUserUseCase.isLoggedIn

    init {
        // 启动时检查登录状态并加载用户列表
        viewModelScope.launch {
            val user = getCurrentUserUseCase.getCurrentUser()
            val allUsers = userRepository.getAllUsers()
            _uiState.update { it.copy(
                currentUser = user,
                isLoggedIn = user != null,
                allUsers = allUsers
            )}
        }
    }

    fun register(username: String, password: String, confirmPassword: String) {
        if (password != confirmPassword) {
            _uiState.update { it.copy(errorMessage = "两次输入的密码不一致") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            registerUserUseCase(username, password).fold(
                onSuccess = { user ->
                    val allUsers = userRepository.getAllUsers()
                    _uiState.update { it.copy(
                        isLoading = false,
                        currentUser = user,
                        allUsers = allUsers,
                        registerSuccess = true
                    )}
                },
                onFailure = { error ->
                    val message = (error as? AppError)?.toUserMessage() ?: "注册失败，请重试"
                    _uiState.update { it.copy(isLoading = false, errorMessage = message) }
                }
            )
        }
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            loginUserUseCase(username, password).fold(
                onSuccess = { user ->
                    val allUsers = userRepository.getAllUsers()
                    _uiState.update { it.copy(
                        isLoading = false,
                        currentUser = user,
                        allUsers = allUsers,
                        loginSuccess = true
                    )}
                },
                onFailure = { error ->
                    val message = (error as? AppError)?.toUserMessage() ?: "登录失败，请重试"
                    _uiState.update { it.copy(isLoading = false, errorMessage = message) }
                }
            )
        }
    }

    /** 切换到指定用户（直接切换，无需密码） */
    fun switchToUser(user: User) {
        viewModelScope.launch {
            preferenceStore.setCurrentUser(user.id)
            userRepository.updateLastLogin(user.id)
            _uiState.update { it.copy(
                currentUser = user,
                isLoggedIn = true,
                showUserSwitcher = false,
                loginSuccess = true
            )}
        }
    }

    /** 显示/隐藏用户切换面板 */
    fun toggleUserSwitcher() {
        _uiState.update { it.copy(showUserSwitcher = !it.showUserSwitcher) }
    }

    fun dismissUserSwitcher() {
        _uiState.update { it.copy(showUserSwitcher = false) }
    }

    fun logout() {
        viewModelScope.launch {
            logoutUseCase()
            _uiState.update { AuthUiState(allUsers = _uiState.value.allUsers) }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun resetLoginSuccess() {
        _uiState.update { it.copy(loginSuccess = false) }
    }

    fun resetRegisterSuccess() {
        _uiState.update { it.copy(registerSuccess = false) }
    }
}
