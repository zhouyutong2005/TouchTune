package com.touchtune.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Divider
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.touchtune.app.domain.model.User
import com.touchtune.app.ui.components.TouchTuneTopBar
import com.touchtune.app.ui.theme.SuccessGreen
import com.touchtune.app.ui.viewmodel.AuthViewModel

/**
 * 主界面（含多用户切换）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onNavigateToAudioManager: () -> Unit = {},
    onNavigateToPlayer: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {},
    onNavigateToEnroll: () -> Unit = {},
    onNavigateToRegister: () -> Unit = {},
    onLogout: () -> Unit = {},
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val username = uiState.currentUser?.username ?: "用户"
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // 切换用户后如果 loginSuccess 被设置，触发界面刷新（已在主界面，无需跳转）
    LaunchedEffect(uiState.loginSuccess) {
        if (uiState.loginSuccess) viewModel.resetLoginSuccess()
    }

    Scaffold(
        topBar = {
            TouchTuneTopBar(
                title = "TouchTune",
                showBackButton = false,
                actions = {
                    // 用户切换按钮
                    IconButton(onClick = { viewModel.toggleUserSwitcher() }) {
                        Icon(
                            imageVector = Icons.Default.SwitchAccount,
                            contentDescription = "切换用户"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.Start
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // 欢迎语 + 用户头像
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 用户头像（首字母）
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = username.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column {
                    Text(
                        text = "你好，$username 👋",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "今天想听什么？",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // 功能入口卡片
            Text(
                text = "功能",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            FeatureCard(
                icon = Icons.Default.LibraryMusic,
                title = "音频管理",
                subtitle = "管理你的专属音频库",
                onClick = onNavigateToAudioManager
            )
            Spacer(modifier = Modifier.height(12.dp))

            FeatureCard(
                icon = Icons.Default.TouchApp,
                title = "触控播放",
                subtitle = "触控声纹认证后播放音乐",
                onClick = onNavigateToPlayer
            )
            Spacer(modifier = Modifier.height(12.dp))

            FeatureCard(
                icon = Icons.Default.BarChart,
                title = "数据看板",
                subtitle = "查看认证记录与声学特征",
                onClick = onNavigateToDashboard
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 账号管理
            Text(
                text = "账号",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            FeatureCard(
                icon = Icons.Default.Fingerprint,
                title = "重新注册声纹",
                subtitle = "更新你的触控声学特征",
                onClick = onNavigateToEnroll
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 注销按钮
            TextButton(
                onClick = {
                    viewModel.logout()
                    onLogout()
                },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(
                    imageVector = Icons.Default.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "  注销登录",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // 用户切换底部弹出面板
    if (uiState.showUserSwitcher) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismissUserSwitcher() },
            sheetState = sheetState
        ) {
            UserSwitcherSheet(
                currentUser = uiState.currentUser,
                allUsers = uiState.allUsers,
                onSwitchUser = { user -> viewModel.switchToUser(user) },
                onAddUser = {
                    viewModel.dismissUserSwitcher()
                    onNavigateToRegister()
                },
                onDismiss = { viewModel.dismissUserSwitcher() }
            )
        }
    }
}

/**
 * 用户切换底部面板内容
 */
@Composable
private fun UserSwitcherSheet(
    currentUser: User?,
    allUsers: List<User>,
    onSwitchUser: (User) -> Unit,
    onAddUser: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
    ) {
        Text(
            text = "切换用户",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Divider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(8.dp))

        // 用户列表
        allUsers.forEach { user ->
            val isCurrent = user.id == currentUser?.id
            UserListItem(
                user = user,
                isCurrent = isCurrent,
                onClick = {
                    if (!isCurrent) onSwitchUser(user)
                    else onDismiss()
                }
            )
        }

        // 添加新用户（未达上限时显示）
        if (allUsers.size < 10) {
            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onAddUser() }
                    .padding(vertical = 12.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "添加新用户",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "已达最大用户数（10个）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun UserListItem(
    user: User,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 用户头像（首字母）
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    if (isCurrent) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = user.username.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 用户名
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = user.username,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (isCurrent) {
                Text(
                    text = "当前用户",
                    style = MaterialTheme.typography.labelSmall,
                    color = SuccessGreen
                )
            }
        }

        // 当前用户勾选标记
        if (isCurrent) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "当前用户",
                tint = SuccessGreen,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * 功能入口卡片
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
