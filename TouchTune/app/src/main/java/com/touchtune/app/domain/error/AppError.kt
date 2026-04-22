package com.touchtune.app.domain.error

/** 应用统一错误类型 */
sealed class AppError : Exception() {

    // ── 认证相关 ──────────────────────────────────────────────────────────────
    sealed class AuthError : AppError() {
        object InvalidCredentials : AuthError()
        object UserNotFound : AuthError()
        object UserAlreadyExists : AuthError()
        object MaxUsersReached : AuthError()
        data class ValidationFailed(val field: String, val reason: String) : AuthError()
    }

    // ── 声纹相关 ──────────────────────────────────────────────────────────────
    sealed class VoiceprintError : AppError() {
        object NoVoiceprintRegistered : VoiceprintError()
        object InsufficientSamples : VoiceprintError()
        object LowSignalQuality : VoiceprintError()
        object InferenceFailed : VoiceprintError()
        object InsufficientDuration : VoiceprintError()
    }

    // ── 存储相关 ──────────────────────────────────────────────────────────────
    sealed class StorageError : AppError() {
        object InsufficientSpace : StorageError()
        object DatabaseError : StorageError()
        object FileNotFound : StorageError()
        object MaxFilesReached : StorageError()
    }

    // ── 音频相关 ──────────────────────────────────────────────────────────────
    sealed class AudioError : AppError() {
        object PermissionDenied : AudioError()
        object RecordingFailed : AudioError()
        object PlaybackFailed : AudioError()
        object UnsupportedFormat : AudioError()
        object EmptySignal : AudioError()
    }
}

/** 将 AppError 映射为用户友好的中文提示 */
fun AppError.toUserMessage(): String = when (this) {
    is AppError.AuthError.InvalidCredentials -> "用户名或密码错误"
    is AppError.AuthError.UserNotFound -> "用户不存在"
    is AppError.AuthError.UserAlreadyExists -> "用户名已存在"
    is AppError.AuthError.MaxUsersReached -> "设备已达最大用户数（10个）"
    is AppError.AuthError.ValidationFailed -> "输入格式有误：$reason"
    is AppError.VoiceprintError.NoVoiceprintRegistered -> "尚未注册声纹，请先完成声纹注册"
    is AppError.VoiceprintError.InsufficientSamples -> "采集样本不足，请重新采集"
    is AppError.VoiceprintError.LowSignalQuality -> "环境噪声过大，请在安静环境中重试"
    is AppError.VoiceprintError.InferenceFailed -> "声纹识别暂时不可用，请使用密码登录"
    is AppError.VoiceprintError.InsufficientDuration -> "触控时间过短，请重试"
    is AppError.StorageError.InsufficientSpace -> "存储空间不足，请清理后重试"
    is AppError.StorageError.DatabaseError -> "数据保存失败，请重试"
    is AppError.StorageError.FileNotFound -> "音频文件不可用"
    is AppError.StorageError.MaxFilesReached -> "音频文件已达上限（50个），请删除后再添加"
    is AppError.AudioError.PermissionDenied -> "需要麦克风权限才能使用声纹功能"
    is AppError.AudioError.RecordingFailed -> "录音失败，请重试"
    is AppError.AudioError.PlaybackFailed -> "播放失败，请重试"
    is AppError.AudioError.UnsupportedFormat -> "不支持的文件格式"
    is AppError.AudioError.EmptySignal -> "未检测到有效声学信号"
}
