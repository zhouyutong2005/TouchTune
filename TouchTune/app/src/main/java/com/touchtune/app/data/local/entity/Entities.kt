package com.touchtune.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

// ─────────────────────────────────────────────────────────────────────────────
// users 表
// ─────────────────────────────────────────────────────────────────────────────

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "username")
    val username: String,
    @ColumnInfo(name = "password_hash")
    val passwordHash: String,           // SHA-256 哈希
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "last_login_at")
    val lastLoginAt: Long? = null
)

// ─────────────────────────────────────────────────────────────────────────────
// voiceprint_templates 表
// ─────────────────────────────────────────────────────────────────────────────

@Entity(
    tableName = "voiceprint_templates",
    foreignKeys = [ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["user_id"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class VoiceprintTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "user_id", index = true)
    val userId: Long,
    @ColumnInfo(name = "feature_vectors_json")
    val featureVectorsJson: String,     // JSON 序列化的特征向量列表
    @ColumnInfo(name = "sample_count")
    val sampleCount: Int,               // 有效采集次数（3-5）
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

// ─────────────────────────────────────────────────────────────────────────────
// audio_files 表
// ─────────────────────────────────────────────────────────────────────────────

@Entity(
    tableName = "audio_files",
    foreignKeys = [ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["user_id"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class AudioFileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "user_id", index = true)
    val userId: Long,
    @ColumnInfo(name = "file_path")
    val filePath: String,
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "format")
    val format: String,                 // MP3 / AAC / WAV / FLAC
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long,
    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,
    @ColumnInfo(name = "source")
    val source: String,                 // RECORDED / IMPORTED / PRESET
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)

// ─────────────────────────────────────────────────────────────────────────────
// auth_records 表
// ─────────────────────────────────────────────────────────────────────────────

@Entity(
    tableName = "auth_records",
    foreignKeys = [ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["user_id"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class AuthRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "user_id", index = true)
    val userId: Long,
    @ColumnInfo(name = "timestamp")
    val timestamp: Long,
    @ColumnInfo(name = "is_success")
    val isSuccess: Boolean,
    @ColumnInfo(name = "confidence")
    val confidence: Float,
    @ColumnInfo(name = "waveform_json")
    val waveformJson: String? = null,   // 波形数据（可选）
    @ColumnInfo(name = "mfcc_json")
    val mfccJson: String? = null,       // MFCC 特征矩阵 JSON（新增）
    @ColumnInfo(name = "inference_time_ms")
    val inferenceTimeMs: Long
)
