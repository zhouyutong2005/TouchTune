package com.touchtune.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.touchtune.app.ui.components.PrimaryButton
import com.touchtune.app.ui.components.StepIndicator
import com.touchtune.app.ui.components.TouchTuneTopBar
import com.touchtune.app.ui.permission.MicrophonePermissionHandler
import com.touchtune.app.ui.theme.GradientEnd
import com.touchtune.app.ui.theme.GradientStart
import com.touchtune.app.ui.theme.SuccessGreen
import com.touchtune.app.ui.viewmodel.AuthViewModel
import com.touchtune.app.ui.viewmodel.EnrollViewModel

private const val REQUIRED_SAMPLES = 3

/**
 * 声纹注册界面（接入真实 TouchCollector）
 */
@Composable
fun VoiceprintEnrollScreen(
    onEnrollComplete: () -> Unit = {},
    enrollViewModel: EnrollViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val enrollState by enrollViewModel.uiState.collectAsState()
    val authState by authViewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // 注册完成后跳转
    LaunchedEffect(enrollState.isComplete) {
        if (enrollState.isComplete) {
            enrollViewModel.reset()
            onEnrollComplete()
        }
    }

    // 错误提示
    LaunchedEffect(enrollState.errorMessage) {
        enrollState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            enrollViewModel.clearError()
        }
    }

    // 绑定 TouchCollector 回调（进入界面时注册，离开时注销）
    DisposableEffect(Unit) {
        enrollViewModel.startTouchListening()
        onDispose {
            enrollViewModel.stopTouchListening()
        }
    }

    Scaffold(
        topBar = { TouchTuneTopBar(title = "声纹注册", showBackButton = false) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        MicrophonePermissionHandler(
            onPermissionDenied = { /* 权限被拒绝，采集按钮保持禁用 */ }
        ) {
            EnrollBody(
                innerPadding = innerPadding,
                collectedCount = enrollState.collectedCount,
                isEnrollComplete = enrollState.canComplete,
                isCollecting = enrollState.isCollecting,
                isProcessing = enrollState.isProcessing,
                touchCollector = enrollViewModel.touchCollector,
                onComplete = {
                    val userId = authState.currentUser?.id ?: return@EnrollBody
                    enrollViewModel.completeEnrollment(userId)
                }
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun EnrollBody(
    innerPadding: PaddingValues,
    collectedCount: Int,
    isEnrollComplete: Boolean,
    isCollecting: Boolean,
    isProcessing: Boolean,
    touchCollector: com.touchtune.app.data.audio.TouchCollector,
    onComplete: () -> Unit
) {
    val buttonScale by animateFloatAsState(
        targetValue = if (isCollecting) 0.88f else 1f,
        animationSpec = tween(150),
        label = "buttonScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        StepIndicator(
            totalSteps = REQUIRED_SAMPLES,
            currentStep = (collectedCount + 1).coerceAtMost(REQUIRED_SAMPLES)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (isEnrollComplete) "声纹采集完成！" else "声纹注册",
            style = MaterialTheme.typography.headlineMedium,
            color = if (isEnrollComplete) SuccessGreen else MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isEnrollComplete)
                "已成功采集 $REQUIRED_SAMPLES 次声纹样本"
            else
                "请在安静环境中完成 $REQUIRED_SAMPLES 次触控采集",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.weight(1f))

        // 大圆形触控采集按钮
        // 通过 pointerInteropFilter 将 MotionEvent 传给 TouchCollector
        Box(
            modifier = Modifier
                .size(200.dp)
                .scale(buttonScale)
                .clip(CircleShape)
                .background(
                    if (isEnrollComplete) {
                        Brush.radialGradient(
                            colors = listOf(SuccessGreen, SuccessGreen.copy(alpha = 0.7f))
                        )
                    } else if (isCollecting) {
                        Brush.radialGradient(
                            colors = listOf(
                                GradientStart.copy(alpha = 0.7f),
                                GradientEnd.copy(alpha = 0.7f)
                            )
                        )
                    } else {
                        Brush.radialGradient(colors = listOf(GradientStart, GradientEnd))
                    }
                )
                .pointerInteropFilter { motionEvent ->
                    // 只在未完成且未处理中时响应触控
                    if (!isEnrollComplete && !isProcessing) {
                        touchCollector.onTouchEvent(motionEvent)
                    } else {
                        false
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "采集声纹",
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when {
                        isEnrollComplete -> "✓"
                        isCollecting -> "采集中..."
                        else -> "按住采集"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = when {
                isEnrollComplete -> "所有样本采集完成，可以完成注册"
                isCollecting -> "正在采集声学信号，请保持按住..."
                collectedCount == 0 -> "第 1/$REQUIRED_SAMPLES 次采集，请按住圆圈"
                else -> "第 ${collectedCount + 1}/$REQUIRED_SAMPLES 次采集，请再次按住圆圈"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (isCollecting) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.weight(1f))

        PrimaryButton(
            text = "完成注册",
            onClick = onComplete,
            enabled = isEnrollComplete,
            isLoading = isProcessing
        )

        Spacer(modifier = Modifier.height(32.dp))
    }
}
