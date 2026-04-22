package com.touchtune.app.data.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.touchtune.app.domain.error.AppError
import com.touchtune.app.domain.model.AudioFormat
import com.touchtune.app.util.StorageUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class ImportedAudioInfo(
    val file: File,
    val fileName: String,
    val format: AudioFormat,
    val durationMs: Long,
    val fileSizeBytes: Long
)

/**
 * 音频文件导入器
 * 从系统文件选择器获取 Uri，复制到应用内部存储，并提取元数据
 */
@Singleton
class AudioImporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        // 支持的 MIME 类型
        val SUPPORTED_MIME_TYPES = arrayOf(
            "audio/mpeg",       // MP3
            "audio/aac",        // AAC
            "audio/wav",        // WAV
            "audio/x-wav",      // WAV (alternate)
            "audio/flac",       // FLAC
            "audio/x-flac"      // FLAC (alternate)
        )
    }

    /**
     * 从 Uri 导入音频文件
     * @param uri 系统文件选择器返回的 Uri
     * @param userId 当前用户 ID
     */
    fun importFromUri(uri: Uri, userId: Long): Result<ImportedAudioInfo> {
        if (!StorageUtils.hasEnoughSpace(context)) {
            return Result.failure(AppError.StorageError.InsufficientSpace)
        }

        return try {
            // 1. 获取文件名和大小
            val (fileName, fileSize) = getFileInfo(uri)

            // 2. 判断格式
            val format = detectFormat(fileName, uri)
                ?: return Result.failure(AppError.AudioError.UnsupportedFormat)

            // 3. 复制文件到内部存储
            val destFile = StorageUtils.generateAudioFilePath(context, userId, format.name.lowercase())
            copyUriToFile(uri, destFile)

            // 4. 提取时长
            val durationMs = extractDuration(destFile)

            Result.success(
                ImportedAudioInfo(
                    file = destFile,
                    fileName = fileName,
                    format = format,
                    durationMs = durationMs,
                    fileSizeBytes = fileSize
                )
            )
        } catch (e: Exception) {
            Result.failure(AppError.AudioError.UnsupportedFormat)
        }
    }

    private fun getFileInfo(uri: Uri): Pair<String, Long> {
        var fileName = "audio_${System.currentTimeMillis()}"
        var fileSize = 0L

        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
                if (sizeIndex >= 0) fileSize = cursor.getLong(sizeIndex)
            }
        }
        return Pair(fileName, fileSize)
    }

    private fun detectFormat(fileName: String, uri: Uri): AudioFormat? {
        // 先从 MIME 类型判断
        val mimeType = context.contentResolver.getType(uri)
        val formatFromMime = when (mimeType) {
            "audio/mpeg" -> AudioFormat.MP3
            "audio/aac" -> AudioFormat.AAC
            "audio/wav", "audio/x-wav" -> AudioFormat.WAV
            "audio/flac", "audio/x-flac" -> AudioFormat.FLAC
            else -> null
        }
        if (formatFromMime != null) return formatFromMime

        // 再从文件扩展名判断
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "mp3" -> AudioFormat.MP3
            "aac", "m4a" -> AudioFormat.AAC
            "wav" -> AudioFormat.WAV
            "flac" -> AudioFormat.FLAC
            else -> null
        }
    }

    private fun copyUriToFile(uri: Uri, destFile: File) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("无法读取文件")
    }

    private fun extractDuration(file: File): Long {
        return try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(file.absolutePath)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            retriever.release()
            durationStr?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            0L
        }
    }
}
