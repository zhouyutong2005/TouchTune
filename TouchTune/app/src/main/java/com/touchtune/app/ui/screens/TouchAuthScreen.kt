package com.touchtune.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.touchtune.app.ui.components.SecondaryButton
import com.touchtune.app.ui.permission.MicrophonePermissionHandler
import com.touchtune.app.ui.theme.DarkBackground
import com.touchtune.app.ui.theme.GradientStart
import com.touchtune.app.ui.theme.SuccessGreen
import com.touchtune.app.ui.viewmodel.AuthPhase
import com.touchtune.app.ui.viewmodel.AuthenticateViewModel
import com.touchtune.app.ui.viewmodel.AuthViewModel

/**
 * 触控认证界面（接入真实 TouchCollector + AuthenticateViewModel）
 */
@Composable
fun TouchAuthScreen(
    onAuthSuccess: () -> Unit = {},
    onSwitchToPassword: () -> Unit = {},
    authenticateViewModel: AuthenticateViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    MicrophonePermissionHandler(
        onPermissionDenied = { onSwitchToPassword() }
    ) {
        TouchAuthContent(
            onAuthSuccess = onAuthSuccess,
            onSwitchToPassword = onSwitchToPassword,
            authenticateViewModel = authenticateViewModel,
            authViewModel = authViewModel
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TouchAuthContent(
    onAuthSuccess: () -> Unit,
    onSwitchToPassword: () -> Unit,
    authenticateViewModel: AuthenticateViewModel,
    authViewModel: AuthViewModel
) {
    val authState by authenticateViewModel.uiState.collectAsState()
    val currentUser by authViewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // 进入界面时启动监听，离开时停止
    DisposableEffect(currentUser.currentUser?.id) {
        currentUser.currentUser?.id?.let { userId ->
            authenticateViewModel.startListening(userId)
        }
        onDispose {
            authenticateViewModel.stopListening()
        }
    }

    // 认证成功后跳转
    LaunchedEffect(authState.phase) {
        when (authState.phase) {
            AuthPhase.SUCCESS -> {
                // 短暂显示成功状态后跳转
                kotlinx.coroutines.delay(800)
                onAuthSuccess()
            }
            AuthPhase.FAILED -> {
                // 失败后 2 秒自动重置，允许重试
                kotlinx.coroutines.delay(2000)
                authenticateViewModel.reset()
                currentUser.currentUser?.id?.let { userId ->
                    authenticateViewModel.startListening(userId)
                }
            }
            else -> {}
        }
    }

    // 错误提示
    LaunchedEffect(authState.errorMessage) {
        authState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // 波纹动画
    val infiniteTransition = rememberInfiniteTransition(label = "ripple")
    val rippleScale1 by infiniteTransition.animateFloat(
        initialValue = 0.6f, targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "ripple1"
    )
    val rippleScale2 by infiniteTransition.animateFloat(
        initialValue = 0.6f, targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, 600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "ripple2"
    )
    val rippleAlpha1 by infiniteTransition.animateFloat(
        initialValue = 0.5f, targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "rippleAlpha1"
    )
    val rippleAlpha2 by infiniteTransition.animateFloat(
        initialValue = 0.5f, targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, 600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "rippleAlpha2"
    )

    // 根据认证阶段决定波纹颜色
    val rippleColor = when (authState.phase) {
        AuthPhase.SUCCESS -> SuccessGreen
        AuthPhase.FAILED -> MaterialTheme.colorScheme.error
        else -> GradientStart
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            // 通过 pointerInteropFilter 将 MotionEvent 传给 TouchCollector
            .pointerInteropFilter { motionEvent ->
                if (!authState.isAuthenticating) {
                    authenticateViewModel.touchCollector.onTouchEvent(motionEvent)
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 波纹动画层
        Box(
            modifier = Modifier
                .size(200.dp)
                .drawBehind {
                    drawCircle(
                        color = rippleColor.copy(alpha = rippleAlpha1),
                        radius = size.minDimension / 2 * rippleScale1
                    )
                    drawCircle(
                        color = rippleColor.copy(alpha = rippleAlpha2),
                        radius = size.minDimension / 2 * rippleScale2
                    )
                }
        )

        // 中央内容：根据阶段切换显示
        Column(horizontalAlignment = Alignment.CenterHorizontally) {

            // 采集中 / 处理中
            AnimatedVisibility(
                visible = authState.isAuthenticating,
                enter = fadeIn(), exit = fadeOut()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(48.dp),
                        color = GradientStart,
                        strokeWidth = 3.dp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = when (authState.phase) {
                            AuthPhase.COLLECTING -> "正在采集声学信号..."
                            AuthPhase.PROCESSING -> "正在识别声纹..."
                            else -> ""
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                }
            }

            // 认证成功
            AnimatedVisibility(
                visible = authState.phase == AuthPhase.SUCCESS,
                enter = fadeIn(), exit = fadeOut()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "✓",
                        style = MaterialTheme.typography.displayMedium,
                        color = SuccessGreen
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "认证成功",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SuccessGreen
                    )
                    Text(
                        text = "置信度 ${(authState.confidence * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SuccessGreen.copy(alpha = 0.8f)
                    )
                }
            }

            // 认证失败
            AnimatedVisibility(
                visible = authState.phase == AuthPhase.FAILED,
                enter = fadeIn(), exit = fadeOut()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "✗",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "认证失败",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "2秒后自动重试...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                    )
                }
            }

            // 等待触控
            AnimatedVisibility(
                visible = authState.phase == AuthPhase.IDLE,
                enter = fadeIn(), exit = fadeOut()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "请触摸屏幕\n进行认证",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "按住屏幕直到松开完成采集",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // 底部切换按钮
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 48.dp)
        ) {
            SecondaryButton(
                text = "切换密码登录",
                onClick = onSwitchToPassword,
                enabled = !authState.isAuthenticating
            )
        }

        // Snackbar
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
