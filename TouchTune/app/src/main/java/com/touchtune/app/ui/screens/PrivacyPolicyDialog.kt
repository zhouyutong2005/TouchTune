package com.touchtune.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 首次启动隐私政策说明对话框
 * 符合《个人信息保护法》要求，明确告知用户声学数据的采集范围和使用目的
 */
@Composable
fun PrivacyPolicyDialog(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* 不允许点击外部关闭，必须明确选择 */ },
        icon = {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "隐私政策与数据说明",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "感谢您使用 TouchTune。在使用前，请了解我们如何处理您的数据：",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(12.dp))

                PrivacySection(
                    title = "📱 采集内容",
                    content = "触控声学信号（您触摸屏幕时产生的声音）、MFCC 声学特征向量、认证时间戳和结果。"
                )

                PrivacySection(
                    title = "🎯 使用目的",
                    content = "仅用于声纹注册和身份认证，以及数据看板的可视化展示。"
                )

                PrivacySection(
                    title = "🔒 存储方式",
                    content = "所有数据仅存储在您的设备本地，不会上传至任何服务器或第三方平台。"
                )

                PrivacySection(
                    title = "🎤 麦克风权限",
                    content = "应用需要麦克风权限来采集触控声学信号。录音仅在您主动触摸屏幕时进行，不会在后台持续录音。"
                )

                PrivacySection(
                    title = "🗑️ 数据删除",
                    content = "您可以随时在设置中删除账号，所有相关数据将被永久清除。"
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "本应用遵守《网络安全法》和《个人信息保护法》的相关规定。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onAccept) {
                Text(
                    text = "同意并继续",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline) {
                Text(
                    text = "不同意，退出",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    )
}

@Composable
private fun PrivacySection(title: String, content: String) {
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = content,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
