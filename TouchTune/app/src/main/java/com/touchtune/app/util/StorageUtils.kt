package com.touchtune.app.util

import android.content.Context
import android.os.Environment
import android.os.StatFs
import java.io.File

/**
 * 存储空间工具类
 */
object StorageUtils {

    /** 最低可用空间阈值：50MB */
    private const val MIN_FREE_SPACE_BYTES = 50L * 1024 * 1024

    /**
     * 检查设备是否有足够的存储空间
     * @return true 表示空间充足，false 表示空间不足
     */
    fun hasEnoughSpace(context: Context): Boolean {
        return getFreeSpaceBytes(context) >= MIN_FREE_SPACE_BYTES
    }

    /**
     * 获取应用内部存储的可用空间（字节）
     */
    fun getFreeSpaceBytes(context: Context): Long {
        return try {
            val path = context.filesDir
            val stat = StatFs(path.absolutePath)
            stat.availableBlocksLong * stat.blockSizeLong
        } catch (e: Exception) {
            Long.MAX_VALUE // 无法获取时假设空间充足
        }
    }

    /**
     * 获取可读的可用空间描述（如 "128 MB"）
     */
    fun getFreeSpaceReadable(context: Context): String {
        val bytes = getFreeSpaceBytes(context)
        return when {
            bytes >= 1024 * 1024 * 1024 -> "%.1f GB".format(bytes / (1024.0 * 1024 * 1024))
            bytes >= 1024 * 1024 -> "%.0f MB".format(bytes / (1024.0 * 1024))
            bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
            else -> "$bytes B"
        }
    }

    /**
     * 为音频文件生成唯一的本地存储路径
     * @param context 上下文
     * @param userId 用户 ID
     * @param extension 文件扩展名（如 "wav"）
     */
    fun generateAudioFilePath(context: Context, userId: Long, extension: String): File {
        val dir = File(context.filesDir, "audio/user_$userId").also { it.mkdirs() }
        val fileName = "audio_${System.currentTimeMillis()}.$extension"
        return File(dir, fileName)
    }
}
