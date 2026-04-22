package com.touchtune.app.ui.permission

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.touchtune.app.ui.components.PrimaryButton
import com.touchtune.app.ui.components.SecondaryButton

/** 检查是否已拥有麦克风权限 */
fun Context.hasMicrophonePermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

/**
 * 麦克风权限请求 Composable
 *
 * 使用方式：
 * ```
 * MicrophonePermissionHandler(
 *     onPermissionGranted = { /* 权限已授予，继续功能 */ },
 *     onPermissionDenied = { /* 权限被拒绝，降级处理 */ }
 * ) {
 *     // 权限已授予时展示的内容
 *     YourContent()
 * }
 * ```
 */
@Composable
fun MicrophonePermissionHandler(
    onPermissionGranted: () -> Unit = {},
    onPermissionDenied: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var permissionState by remember {
        mutableStateOf(
            if (context.hasMicrophonePermission()) PermissionState.GRANTED
            else PermissionState.NOT_REQUESTED
        )
    }
    var showRationaleDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        permissionState = if (isGranted) {
            onPermissionGranted()
            PermissionState.GRANTED
        } else {
            PermissionState.DENIED
        }
    }

    // 首次进入时自动请求权限
    LaunchedEffect(Unit) {
        if (permissionState == PermissionState.NOT_REQUESTED) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    when (permissionState) {
        PermissionState.GRANTED -> {
            content()
        }

        PermissionState.DENIED -> {
            // 权限被拒绝时展示说明界面
            PermissionDeniedContent(
                onRetry = {
                    showRationaleDialog = true
                },
                onSkip = onPermissionDenied
            )
        }

        PermissionState.NOT_REQUESTED -> {
            // 等待权限请求结果，展示加载占位
            PermissionRequestingContent()
        }
    }

    // 权限说明对话框
    if (showRationaleDialog) {
        MicrophoneRationaleDialog(
            onConfirm = {
                showRationaleDialog = false
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = {
                showRationaleDialog = false
                onPermissionDenied()
            }
        )
    }
}

@Composable
private fun PermissionRequestingContent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "正在请求麦克风权限...",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PermissionDeniedContent(
    onRetry: () -> Unit,
    onSkip: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.MicOff,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "需要麦克风权限",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "TouchTune 需要麦克风权限来采集触控声学信号，用于声纹注册和身份认证。\n\n您的声学数据仅存储在本地，不会上传至任何服务器。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        PrimaryButton(
            text = "重新授权",
            onClick = onRetry
        )
        Spacer(modifier = Modifier.height(12.dp))
        SecondaryButton(
            text = "暂时跳过",
            onClick = onSkip
        )
    }
}

@Composable
private fun MicrophoneRationaleDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(text = "需要麦克风权限")
        },
        text = {
            Text(
                text = "声纹注册和认证功能需要使用麦克风采集触控声学信号。\n\n所有声学数据仅在本地处理和存储，保障您的隐私安全。",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("授予权限")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

enum class PermissionState {
    NOT_REQUESTED,
    GRANTED,
    DENIED
}
