package com.touchtune.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.touchtune.app.data.audio.AudioImporter
import com.touchtune.app.data.audio.RecordingState
import com.touchtune.app.domain.model.AudioFile
import com.touchtune.app.domain.model.AudioSource
import com.touchtune.app.ui.components.PrimaryButton
import com.touchtune.app.ui.components.SecondaryButton
import com.touchtune.app.ui.components.TouchTuneTopBar
import com.touchtune.app.ui.theme.ErrorRed
import com.touchtune.app.ui.viewmodel.AudioViewModel
import com.touchtune.app.ui.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

/**
 * 音频管理界面（对接 AudioViewModel，支持录制/导入/删除）
 */
@Composable
fun AudioManagerScreen(
    onNavigateBack: () -> Unit = {},
    onNavigateToPresets: () -> Unit = {},
    audioViewModel: AudioViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val audioState by audioViewModel.uiState.collectAsState()
    val authState by authViewModel.uiState.collectAsState()
    val recordingState by audioViewModel.recordingState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val userId = authState.currentUser?.id ?: 0L

    // 加载音频列表
    LaunchedEffect(userId) {
        if (userId > 0) audioViewModel.loadAudioFiles(userId)
    }

    // 错误/成功提示
    LaunchedEffect(audioState.errorMessage) {
        audioState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            audioViewModel.clearMessages()
        }
    }
    LaunchedEffect(audioState.successMessage) {
        audioState.successMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            audioViewModel.clearMessages()
        }
    }

    // 文件选择器（导入音频）
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { audioViewModel.importAudioFile(it, userId) }
    }

    // 麦克风权限请求（录制用）
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            audioViewModel.startRecording(userId)
        } else {
            scope.launch { snackbarHostState.showSnackbar("需要麦克风权限才能录制音频") }
        }
    }

    val isRecording = recordingState == RecordingState.RECORDING

    Scaffold(
        topBar = {
            TouchTuneTopBar(
                title = "音频管理",
                showBackButton = true,
                onBackClick = {
                    if (isRecording) audioViewModel.cancelRecording()
                    onNavigateBack()
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            BottomAppBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 录制按钮（录制中变为停止按钮）
                    if (isRecording) {
                        PrimaryButton(
                            text = "停止录制",
                            onClick = { audioViewModel.stopRecording(userId) },
                            leadingIcon = Icons.Default.Stop,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        PrimaryButton(
                            text = "录制",
                            onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    audioViewModel.startRecording(userId)
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            leadingIcon = Icons.Default.Mic,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 导入按钮
                    SecondaryButton(
                        text = "导入",
                        onClick = {
                            filePickerLauncher.launch(AudioImporter.SUPPORTED_MIME_TYPES)
                        },
                        leadingIcon = Icons.Default.FolderOpen,
                        modifier = Modifier.weight(1f),
                        enabled = !isRecording
                    )

                    // 预设按钮
                    SecondaryButton(
                        text = "预设",
                        onClick = onNavigateToPresets,
                        leadingIcon = Icons.Default.LibraryMusic,
                        modifier = Modifier.weight(1f),
                        enabled = !isRecording
                    )
                }
            }
        }
    ) { innerPadding ->
        val audioFiles = audioState.audioFiles

        // 录制中提示横幅
        if (isRecording) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MicOff,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "正在录制中...",
                        style = MaterialTheme.typography.labelLarge,
                        color = ErrorRed
                    )
                }
            }
        }

        if (audioFiles.isEmpty() && !isRecording) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.AudioFile,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "暂无音频文件",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Text(
                        text = "点击下方按钮录制或导入音频",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "${audioFiles.size} 个文件",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                items(audioFiles, key = { it.id }) { audio ->
                    AudioFileListItem(
                        audio = audio,
                        onDelete = { audioViewModel.deleteAudio(audio.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioFileListItem(
    audio: AudioFile,
    onDelete: () -> Unit
) {
    val sourceLabel = when (audio.source) {
        AudioSource.RECORDED -> "录制"
        AudioSource.IMPORTED -> "导入"
        AudioSource.PRESET -> "预设"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = audio.fileName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDuration(audio.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(text = sourceLabel, style = MaterialTheme.typography.labelSmall)
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return "$min:${sec.toString().padStart(2, '0')}"
}
