package com.touchtune.app.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.touchtune.app.data.repository.AudioRepository
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.error.toUserMessage
import com.touchtune.app.domain.model.AudioFile
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlayerUiState(
    val currentAudio: AudioFile? = null,
    val playlist: List<AudioFile> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
) {
    /** 播放进度 0.0 ~ 1.0 */
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    val positionText: String get() = formatMs(positionMs)
    val durationText: String get() = formatMs(durationMs)

    private fun formatMs(ms: Long): String {
        val totalSec = ms / 1000
        val min = totalSec / 60
        val sec = totalSec % 60
        return "$min:${sec.toString().padStart(2, '0')}"
    }
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioRepository: AudioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private var progressJob: Job? = null

    // ── 初始化播放器 ──────────────────────────────────────────────────────────

    private fun ensurePlayer(): ExoPlayer {
        return exoPlayer ?: ExoPlayer.Builder(context).build().also { player ->
            exoPlayer = player
            player.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _uiState.update { it.copy(isPlaying = isPlaying) }
                    if (isPlaying) startProgressTracking() else stopProgressTracking()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_READY -> {
                            _uiState.update { it.copy(durationMs = player.duration.coerceAtLeast(0)) }
                        }
                        Player.STATE_ENDED -> {
                            // 播放完成：重置进度，恢复停止状态
                            _uiState.update { it.copy(isPlaying = false, positionMs = 0L) }
                            player.seekTo(0)
                            player.pause()
                        }
                        else -> {}
                    }
                }
            })
        }
    }

    // ── 加载播放列表 ──────────────────────────────────────────────────────────

    fun loadPlaylist(userId: Long) {
        viewModelScope.launch {
            audioRepository.observeAudioFiles(userId).collect { files ->
                _uiState.update { state ->
                    state.copy(
                        playlist = files,
                        currentAudio = files.getOrNull(state.currentIndex)
                    )
                }
            }
        }
    }

    // ── 播放控制 ──────────────────────────────────────────────────────────────

    fun playAudio(audio: AudioFile) {
        val index = _uiState.value.playlist.indexOf(audio)
        playAtIndex(if (index >= 0) index else 0, audio)
    }

    fun togglePlayPause() {
        val player = ensurePlayer()
        val state = _uiState.value

        if (state.currentAudio == null) return

        if (player.mediaItemCount == 0) {
            // 首次播放，加载当前音频
            loadMediaItem(state.currentAudio)
        }

        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun skipToNext() {
        val state = _uiState.value
        val nextIndex = (state.currentIndex + 1) % state.playlist.size.coerceAtLeast(1)
        val nextAudio = state.playlist.getOrNull(nextIndex) ?: return
        playAtIndex(nextIndex, nextAudio)
    }

    fun skipToPrevious() {
        val state = _uiState.value
        // 如果播放超过 3 秒，重新从头播放当前曲目
        if (state.positionMs > 3000) {
            exoPlayer?.seekTo(0)
            return
        }
        val prevIndex = if (state.currentIndex > 0) state.currentIndex - 1
                        else state.playlist.size - 1
        val prevAudio = state.playlist.getOrNull(prevIndex) ?: return
        playAtIndex(prevIndex, prevAudio)
    }

    fun stop() {
        exoPlayer?.pause()
        exoPlayer?.seekTo(0)
        _uiState.update { it.copy(isPlaying = false, positionMs = 0L) }
    }

    fun seekTo(progress: Float) {
        val duration = _uiState.value.durationMs
        if (duration > 0) {
            val positionMs = (progress * duration).toLong()
            exoPlayer?.seekTo(positionMs)
            _uiState.update { it.copy(positionMs = positionMs) }
        }
    }

    // ── 内部工具 ──────────────────────────────────────────────────────────────

    private fun playAtIndex(index: Int, audio: AudioFile) {
        _uiState.update { it.copy(currentIndex = index, currentAudio = audio, positionMs = 0L) }
        loadMediaItem(audio)
        ensurePlayer().play()
    }

    private fun loadMediaItem(audio: AudioFile) {
        val player = ensurePlayer()
        try {
            val mediaItem = MediaItem.fromUri(audio.filePath)
            player.setMediaItem(mediaItem)
            player.prepare()
        } catch (e: Exception) {
            val msg = AppError.AudioError.PlaybackFailed.toUserMessage()
            _uiState.update { it.copy(errorMessage = msg) }
        }
    }

    private fun startProgressTracking() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                val player = exoPlayer ?: break
                val pos = player.currentPosition.coerceAtLeast(0)
                _uiState.update { it.copy(positionMs = pos) }
                delay(500) // 每 500ms 更新一次，符合需求 6.3
            }
        }
    }

    private fun stopProgressTracking() {
        progressJob?.cancel()
        progressJob = null
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        stopProgressTracking()
        exoPlayer?.release()
        exoPlayer = null
    }
}
