# TouchTune 技术设计文档

## 概述

TouchTune 是一款基于触控声学识别技术的个性化交互 Android 应用。用户通过触控动作产生的声学特征完成身份注册与认证，认证成功后可播放专属音频内容。

### 核心设计目标

- **端侧推理**：所有声纹识别推理在设备本地完成，无需网络连接，保护用户隐私
- **低延迟**：从触控结束到认证结果返回不超过 2 秒，特征提取不超过 500ms
- **多用户隔离**：支持最多 10 个用户，数据完全隔离
- **高准确率**：在安静环境下声纹认证准确率不低于 85%

### 技术栈

| 层次 | 技术选型 |
|------|---------|
| UI 框架 | Jetpack Compose |
| 开发语言 | Kotlin |
| 音频采集 | AudioRecord（44100Hz 采样率） |
| 触摸事件 | MotionEvent |
| 信号处理 | TarsosDSP + 自实现 MFCC（39 维） |
| 深度学习推理 | TensorFlow Lite（轻量级 CNN） |
| 本地存储 | Room（结构化数据）+ DataStore（偏好设置） |
| 音频播放 | ExoPlayer |

---

## 架构

### 分层架构

系统采用 MVVM + Clean Architecture 分层架构，共分为四层：

```mermaid
graph TB
    subgraph UI层["UI 层（Jetpack Compose）"]
        A1[注册/登录界面]
        A2[声纹注册界面]
        A3[声纹认证界面]
        A4[音频管理界面]
        A5[播放界面]
        A6[数据看板界面]
    end

    subgraph VM层["ViewModel 层"]
        B1[AuthViewModel]
        B2[EnrollViewModel]
        B3[AuthenticateViewModel]
        B4[AudioViewModel]
        B5[PlayerViewModel]
        B6[DashboardViewModel]
    end

    subgraph Domain层["领域层（Use Cases）"]
        C1[RegisterUserUseCase]
        C2[LoginUserUseCase]
        C3[EnrollVoiceprintUseCase]
        C4[AuthenticateVoiceprintUseCase]
        C5[ManageAudioUseCase]
        C6[PlayAudioUseCase]
        C7[GetDashboardDataUseCase]
    end

    subgraph Data层["数据层（Repository + 基础设施）"]
        D1[UserRepository]
        D2[VoiceprintRepository]
        D3[AudioRepository]
        D4[AuthRecordRepository]
        D5[TouchCollector]
        D6[FeatureExtractor]
        D7[InferenceEngine]
        D8[PreferenceStore]
    end

    UI层 --> VM层
    VM层 --> Domain层
    Domain层 --> Data层
```

### 模块依赖关系

```mermaid
graph LR
    subgraph 核心模块
        TC[TouchCollector] --> FE[FeatureExtractor]
        FE --> IE[InferenceEngine]
    end

    subgraph 存储模块
        UR[UserRepository] --> RoomDB[(Room DB)]
        VR[VoiceprintRepository] --> RoomDB
        AR[AudioRepository] --> RoomDB
        AR --> FileSystem[(本地文件系统)]
        PS[PreferenceStore] --> DataStore[(DataStore)]
    end

    subgraph 业务模块
        IE --> AuthUC[AuthenticateVoiceprintUseCase]
        FE --> EnrollUC[EnrollVoiceprintUseCase]
        UR --> AuthUC
        VR --> AuthUC
        VR --> EnrollUC
    end
```

### 导航流程

```mermaid
flowchart TD
    Start([应用启动]) --> CheckSession{检查会话状态}
    CheckSession -->|已登录| Main[主界面]
    CheckSession -->|未登录| Login[登录界面]
    Login -->|注册新用户| Register[注册界面]
    Register -->|注册成功| Enroll[声纹注册界面]
    Login -->|触控认证| TouchAuth[触控认证界面]
    Login -->|密码登录成功| Main
    TouchAuth -->|认证成功| Main
    Enroll -->|注册完成| Main
    Main -->|音频管理| AudioMgr[音频管理界面]
    Main -->|触控播放| TouchPlay[触控播放界面]
    Main -->|数据看板| Dashboard[数据看板界面]
    Main -->|重新注册声纹| Enroll
    TouchPlay -->|播放中| Player[播放界面]
    Player -->|播放完成/停止| Main
    Dashboard -->|查看记录详情| RecordDetail[认证记录详情]
    RecordDetail --> Dashboard
```

---

## 组件与接口

### 3.1 TouchCollector（触控采集器）

**职责**：监听 MotionEvent，同步触发 AudioRecord 录音，输出原始 PCM 音频数据。

```kotlin
interface TouchCollector {
    /**
     * 开始监听触控事件并同步录音
     * @param onTouchStart 触控开始回调，返回触控坐标
     * @param onTouchEnd 触控结束回调，返回采集到的 PCM 数据和时长（ms）
     * @param onError 错误回调
     */
    fun startListening(
        onTouchStart: (x: Float, y: Float) -> Unit,
        onTouchEnd: (pcmData: ShortArray, durationMs: Long) -> Unit,
        onError: (error: TouchCollectError) -> Unit
    )

    /** 停止监听 */
    fun stopListening()

    /** 当前是否正在采集 */
    val isCollecting: StateFlow<Boolean>
}

sealed class TouchCollectError {
    object AudioPermissionDenied : TouchCollectError()
    object RecordingFailed : TouchCollectError()
    data class InsufficientDuration(val actualMs: Long) : TouchCollectError()
}
```

**实现要点**：
- 在 `ACTION_DOWN` 事件时立即调用 `AudioRecord.startRecording()`
- 在 `ACTION_UP` 事件后延迟 100ms 调用 `AudioRecord.stop()`，捕获完整声学衰减
- 使用 `AudioRecord` 配置：`SAMPLE_RATE=44100`，`CHANNEL_IN_MONO`，`ENCODING_PCM_16BIT`
- 在独立协程（IO Dispatcher）中执行录音，避免阻塞主线程

### 3.2 FeatureExtractor（特征提取器）

**职责**：对 PCM 音频数据执行信号处理流水线，输出 39 维 MFCC 特征矩阵。

```kotlin
interface FeatureExtractor {
    /**
     * 提取 MFCC 特征
     * @param pcmData 原始 PCM 数据（16-bit）
     * @param sampleRate 采样率（Hz）
     * @return 特征提取结果，包含 39 维特征矩阵（帧数 × 39）
     */
    suspend fun extractFeatures(
        pcmData: ShortArray,
        sampleRate: Int = 44100
    ): Result<FeatureMatrix>
}

data class FeatureMatrix(
    val frames: Array<FloatArray>,  // shape: [帧数, 39]
    val frameCount: Int,
    val featureDim: Int = 39
)

sealed class FeatureExtractionError : Exception() {
    object EmptySignal : FeatureExtractionError()
    object InsufficientDuration : FeatureExtractionError()
    data class ProcessingFailed(override val message: String) : FeatureExtractionError()
}
```

**信号处理流水线**：

```mermaid
flowchart LR
    PCM[PCM 原始数据] --> PreEmphasis[预加重\n系数 0.97]
    PreEmphasis --> Framing[分帧\n帧长 25ms\n帧移 10ms]
    Framing --> Hamming[汉明窗]
    Hamming --> FFT[FFT\n512点]
    FFT --> MelFilter[Mel 滤波器组\n26个滤波器]
    MelFilter --> LogEnergy[对数能量]
    LogEnergy --> DCT[DCT\n取前13维]
    DCT --> Delta1[一阶差分\nΔ13维]
    DCT --> Delta2[二阶差分\nΔΔ13维]
    DCT --> MFCC13[基础MFCC\n13维]
    MFCC13 --> Concat[拼接]
    Delta1 --> Concat
    Delta2 --> Concat
    Concat --> Output[39维特征矩阵]
```

### 3.3 InferenceEngine（推理引擎）

**职责**：加载 TFLite 模型，执行声纹匹配推理，返回置信度分数。

```kotlin
interface InferenceEngine {
    /**
     * 执行声纹匹配推理
     * @param inputFeatures 输入特征矩阵（39维）
     * @param enrolledTemplate 已注册的声纹模板
     * @return 推理结果，包含置信度分数（0.0~1.0）和匹配用户ID
     */
    suspend fun infer(
        inputFeatures: FeatureMatrix,
        enrolledTemplate: VoiceprintTemplate
    ): Result<InferenceResult>

    /** 预热模型（应用启动时调用） */
    suspend fun warmUp()
}

data class InferenceResult(
    val confidence: Float,      // 置信度分数 0.0~1.0
    val isMatch: Boolean,       // 是否匹配（confidence >= threshold）
    val inferenceTimeMs: Long   // 推理耗时（ms）
)
```

**TFLite 模型规格**：
- 输入：`[1, MAX_FRAMES, 39]` 的浮点张量（不足 MAX_FRAMES 时补零）
- 输出：`[1, 1]` 的置信度分数
- 模型文件路径：`assets/voiceprint_model.tflite`
- 推理时间目标：< 100ms

### 3.4 UserRepository（用户存储库）

```kotlin
interface UserRepository {
    suspend fun registerUser(username: String, passwordHash: String): Result<User>
    suspend fun getUserByUsername(username: String): User?
    suspend fun getUserById(id: Long): User?
    suspend fun validateCredentials(username: String, passwordHash: String): Result<User>
    suspend fun getAllUsers(): List<User>
    suspend fun getUserCount(): Int
}
```

### 3.5 VoiceprintRepository（声纹存储库）

```kotlin
interface VoiceprintRepository {
    suspend fun saveTemplate(userId: Long, template: VoiceprintTemplate): Result<Unit>
    suspend fun getTemplate(userId: Long): VoiceprintTemplate?
    suspend fun deleteTemplate(userId: Long): Result<Unit>
    suspend fun hasTemplate(userId: Long): Boolean
}
```

### 3.6 AudioRepository（音频存储库）

```kotlin
interface AudioRepository {
    suspend fun saveAudio(userId: Long, file: File, metadata: AudioMetadata): Result<AudioFile>
    suspend fun getAudioFiles(userId: Long): List<AudioFile>
    suspend fun deleteAudio(audioId: Long): Result<Unit>
    suspend fun getAudioCount(userId: Long): Int
    suspend fun getAudioById(audioId: Long): AudioFile?
}
```

### 3.7 PreferenceStore（偏好存储）

```kotlin
interface PreferenceStore {
    val currentUserId: Flow<Long?>
    suspend fun setCurrentUser(userId: Long)
    suspend fun clearCurrentUser()
    val isLoggedIn: Flow<Boolean>
}
```

### 3.8 AuthRecordRepository（认证记录存储库）

```kotlin
interface AuthRecordRepository {
    suspend fun saveRecord(record: AuthRecord): Result<Unit>
    suspend fun getRecentRecords(userId: Long, limit: Int = 50): List<AuthRecord>
    suspend fun getRecordsByResult(userId: Long, success: Boolean): List<AuthRecord>
    suspend fun getRecordCount(userId: Long): Int
}
```

---

## 数据模型

### 4.1 Room 数据库表结构

#### users 表

```kotlin
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "username")
    val username: String,           // 用户名（唯一，3-20字符）
    @ColumnInfo(name = "password_hash")
    val passwordHash: String,       // 密码哈希（SHA-256）
    @ColumnInfo(name = "created_at")
    val createdAt: Long,            // 创建时间戳（ms）
    @ColumnInfo(name = "last_login_at")
    val lastLoginAt: Long? = null   // 最后登录时间戳（ms）
)
```

#### voiceprint_templates 表

```kotlin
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
    val featureVectorsJson: String,  // 序列化的特征向量列表（JSON）
    @ColumnInfo(name = "sample_count")
    val sampleCount: Int,            // 有效采集次数（3-5）
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
```

#### audio_files 表

```kotlin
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
    val filePath: String,            // 本地文件绝对路径
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "format")
    val format: String,              // MP3 / AAC / WAV / FLAC
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long,
    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,
    @ColumnInfo(name = "source")
    val source: String,              // RECORDED / IMPORTED / PRESET
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
```

#### auth_records 表

```kotlin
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
    val timestamp: Long,             // 认证时间戳（ms）
    @ColumnInfo(name = "is_success")
    val isSuccess: Boolean,          // 认证结果
    @ColumnInfo(name = "confidence")
    val confidence: Float,           // 置信度分数（0.0~1.0）
    @ColumnInfo(name = "waveform_json")
    val waveformJson: String? = null, // 波形数据（JSON，可选）
    @ColumnInfo(name = "inference_time_ms")
    val inferenceTimeMs: Long        // 推理耗时（ms）
)
```

### 4.2 领域模型

```kotlin
// 用户领域模型
data class User(
    val id: Long,
    val username: String,
    val createdAt: Long,
    val hasVoiceprint: Boolean = false
)

// 声纹模板领域模型
data class VoiceprintTemplate(
    val userId: Long,
    val featureVectors: List<FeatureMatrix>,  // 3-5 个采集样本的特征矩阵
    val sampleCount: Int,
    val createdAt: Long
)

// 音频文件领域模型
data class AudioFile(
    val id: Long,
    val userId: Long,
    val filePath: String,
    val fileName: String,
    val format: AudioFormat,
    val durationMs: Long,
    val source: AudioSource
)

enum class AudioFormat { MP3, AAC, WAV, FLAC }
enum class AudioSource { RECORDED, IMPORTED, PRESET }

// 认证记录领域模型
data class AuthRecord(
    val id: Long,
    val userId: Long,
    val timestamp: Long,
    val isSuccess: Boolean,
    val confidence: Float,
    val waveformData: FloatArray? = null,
    val inferenceTimeMs: Long
)
```

### 4.3 数据库版本与迁移策略

- 初始版本：Version 1
- 迁移策略：使用 Room 的 `Migration` 类处理版本升级，保留用户数据
- 备份策略：通过 Android Auto Backup 自动备份 Room 数据库（排除音频文件）

---

## 错误处理

### 5.1 错误分类

| 错误类型 | 处理策略 | 用户提示 |
|---------|---------|---------|
| 音频权限未授权 | 引导用户授权，不可继续 | "需要麦克风权限才能使用声纹功能" |
| 采集时长不足 | 提示重新采集，不计入有效次数 | "触控时间过短，请重试" |
| 信噪比过低 | 提示重新采集 | "环境噪声过大，请在安静环境中重试" |
| 特征提取失败 | 记录日志，提示重试 | "信号处理失败，请重试" |
| TFLite 推理失败 | 降级为密码登录 | "声纹识别暂时不可用，请使用密码登录" |
| 存储空间不足 | 拒绝写入，提示清理 | "存储空间不足，请清理后重试" |
| 数据库操作失败 | 事务回滚，记录日志 | "数据保存失败，请重试" |
| 音频文件不可访问 | 停止播放，提示用户 | "音频文件不可用" |
| 用户数量达上限 | 拒绝注册，提示管理 | "设备已达最大用户数（10个）" |

### 5.2 全局错误处理架构

```kotlin
// 统一错误类型
sealed class AppError : Exception() {
    // 认证相关
    sealed class AuthError : AppError() {
        object InvalidCredentials : AuthError()
        object UserNotFound : AuthError()
        object UserAlreadyExists : AuthError()
        object MaxUsersReached : AuthError()
        data class ValidationFailed(val field: String, val reason: String) : AuthError()
    }
    // 声纹相关
    sealed class VoiceprintError : AppError() {
        object NoVoiceprintRegistered : VoiceprintError()
        object InsufficientSamples : VoiceprintError()
        object LowSignalQuality : VoiceprintError()
        object InferenceFailed : VoiceprintError()
    }
    // 存储相关
    sealed class StorageError : AppError() {
        object InsufficientSpace : StorageError()
        object DatabaseError : StorageError()
        object FileNotFound : StorageError()
        object MaxFilesReached : StorageError()
    }
    // 音频相关
    sealed class AudioError : AppError() {
        object PermissionDenied : AudioError()
        object RecordingFailed : AudioError()
        object PlaybackFailed : AudioError()
        object UnsupportedFormat : AudioError()
    }
}
```

### 5.3 ViewModel 层错误传递

```kotlin
// ViewModel 使用 UiState 封装错误
data class UiState<T>(
    val data: T? = null,
    val isLoading: Boolean = false,
    val error: AppError? = null
)

// 在 ViewModel 中统一处理
viewModelScope.launch {
    _uiState.update { it.copy(isLoading = true) }
    useCase().fold(
        onSuccess = { data -> _uiState.update { UiState(data = data) } },
        onFailure = { error -> _uiState.update { UiState(error = error as? AppError) } }
    )
}
```

---

## 正确性属性

*属性（Property）是在系统所有有效执行中都应成立的特征或行为——本质上是对系统应该做什么的形式化陈述。属性是人类可读规范与机器可验证正确性保证之间的桥梁。*

本节基于需求文档中的验收标准，通过属性测试（Property-Based Testing）对核心业务逻辑进行形式化验证。使用 **Kotest** 属性测试框架，每个属性测试运行最少 **100 次迭代**。

---

### Property 1：用户名长度验证

*对任意* 字符串，若其长度小于 3 或大于 20，则 UserRepository 的注册操作 SHALL 返回验证失败；若长度在 [3, 20] 范围内且不含特殊字符，则验证 SHALL 通过。

**Validates: Requirements 1.2**

---

### Property 2：密码长度验证

*对任意* 字符串，若其长度小于 6，则 UserRepository 的密码验证 SHALL 返回验证失败；若长度大于等于 6，则验证 SHALL 通过。

**Validates: Requirements 1.3**

---

### Property 3：注册成功后用户总数不变量

*对任意* 有效用户名和密码，注册成功后 UserRepository 中的用户总数 SHALL 恰好比注册前增加 1。

**Validates: Requirements 1.5**

---

### Property 4：登录响应时间性能属性

*对任意* 已注册用户的有效凭据，从提交登录请求到收到登录结果的时间 SHALL 不超过 2000ms。

**Validates: Requirements 2.1**

---

### Property 5：注销幂等性

*对任意* 已登录用户，执行多次注销操作后，PreferenceStore 中的会话状态 SHALL 与执行一次注销后的状态完全相同，不产生额外的状态变化或错误。

**Validates: Requirements 2.3**

---

### Property 6：声纹模板特征向量数量不变量

*对任意* 3 至 5 次有效触控采集，VoiceprintEnroller 生成的声纹模板中存储的特征向量数量 SHALL 恰好等于有效采集次数。

**Validates: Requirements 3.5**

---

### Property 7：声纹模板序列化往返一致性

*对任意* 有效声纹模板，将其序列化为 JSON 存入 Room 数据库后再读取并反序列化，所得特征向量与原始向量在数值误差 1e-6 范围内 SHALL 完全一致。

**Validates: Requirements 3（正确性属性：往返属性）**

---

### Property 8：认证响应时间性能属性

*对任意* 有效触控声学输入，从采集结束到 VoiceprintAuthenticator 返回认证结果的端到端时间 SHALL 不超过 2000ms（包含特征提取和 TFLite 推理时间）。

**Validates: Requirements 4.3**

---

### Property 9：认证记录持久化不变量

*对任意* 认证操作（无论成功或失败），VoiceprintAuthenticator 执行后，AuthRecordRepository 中 SHALL 存在一条包含正确时间戳、认证结果和置信度分数的记录。

**Validates: Requirements 4.7**

---

### Property 10：用户音频数据隔离不变量

*对任意* 两个不同用户 A 和 B，用户 A 的音频文件列表中 SHALL 不包含任何属于用户 B 的音频文件，反之亦然。

**Validates: Requirements 5.5**

---

### Property 11：删除音频后总数减少不变量

*对任意* 用户的音频文件列表（至少包含 1 个文件），删除其中任意一个文件后，该用户的音频文件总数 SHALL 恰好减少 1，且被删除的文件 SHALL 不再出现在文件列表中。

**Validates: Requirements 5.6**

---

### Property 12：播放停止后状态重置不变量

*对任意* 播放状态（包括任意播放进度），执行停止操作后，Player 的播放状态 SHALL 为"已停止"，播放进度 SHALL 重置为 0；对已停止状态多次执行停止操作，系统状态 SHALL 与执行一次停止后相同，不产生异常。

**Validates: Requirements 6.4, 6.5**

---

### Property 13：Dashboard 记录数量与归属不变量

*对任意* 数量（包括超过 50 条）的认证记录，Dashboard 展示的记录数量 SHALL 不超过 50 条，且所有展示的记录 SHALL 均属于当前登录用户，不包含其他用户的记录。

**Validates: Requirements 7.1, 7.4**

---

### Property 14：筛选结果数量变形属性

*对任意* 认证记录集合，按"成功"筛选后的记录数量加上按"失败"筛选后的记录数量 SHALL 等于未筛选时的总记录数量。

**Validates: Requirements 7.5**

---

### Property 15：MFCC 特征维度不变量

*对任意* 非静音 PCM 输入信号，FeatureExtractor 输出的特征向量维度 SHALL 恒为 39（13 维基础 MFCC + 13 维一阶差分 + 13 维二阶差分）。

**Validates: Requirements 3.3, 8.4**

---

### Property 16：MFCC 特征提取确定性

*对任意* 有效 PCM 音频信号，使用相同参数对同一信号重复执行特征提取，两次所得特征向量在数值误差 1e-5 范围内 SHALL 完全一致（确定性算法）。

**Validates: Requirements 8（正确性属性：往返属性）**

---

### Property 17：特征提取性能属性

*对任意* 长度不超过 2 秒的 PCM 采集信号，FeatureExtractor SHALL 在 500ms 内完成特征提取并返回结果。

**Validates: Requirements 8.6**

---

### Property 18：存储不足时写入操作错误属性

*对任意* 写入操作（音频文件保存、声纹模板保存、用户注册），当设备存储空间不足（剩余低于 50MB）时，操作 SHALL 返回存储不足错误，且 SHALL 不产生部分写入的损坏数据。

**Validates: Requirements 9.6**

---

## 测试策略

### 7.1 测试层次与工具

| 测试类型 | 工具 | 覆盖范围 | 运行环境 |
|---------|------|---------|---------|
| 单元测试 | JUnit 5 + MockK | ViewModel、UseCase、Repository 实现 | JVM |
| 属性测试 | Kotest Property Testing | 核心算法、数据验证、状态机（18 个属性） | JVM |
| 集成测试 | Room In-Memory DB + Robolectric | Repository 层数据库操作 | JVM |
| UI 测试 | Compose Testing | 关键用户流程、导航 | Android Emulator |
| 端到端测试 | Espresso | 完整认证流程 | Android Device |

### 7.2 属性测试实现规范

**依赖配置**（`build.gradle.kts`）：

```kotlin
testImplementation("io.kotest:kotest-runner-junit5:5.8.0")
testImplementation("io.kotest:kotest-property:5.8.0")
testImplementation("io.mockk:mockk:1.13.8")
```

**属性测试基础配置**：

```kotlin
// 所有属性测试使用统一配置，最少 100 次迭代
val defaultPropConfig = PropTestConfig(
    iterations = 100,
    seed = null  // 随机种子，失败时记录以便复现
)
```

**属性测试示例（Property 15：MFCC 特征维度不变量）**：

```kotlin
// Feature: touch-tune-app, Property 15: MFCC特征维度恒为39维
class FeatureDimensionPropertyTest : StringSpec({
    val featureExtractor = MfccFeatureExtractor()

    "对任意非静音PCM信号，MFCC特征维度应恒为39维" {
        forAll(
            defaultPropConfig,
            // 生成随机非静音 PCM 数据（至少 200ms，即 8820 个采样点）
            Arb.shortArray(8820..44100).filter { pcm ->
                // 过滤掉静音信号（RMS 能量高于阈值）
                val rms = sqrt(pcm.map { it.toDouble().pow(2) }.average())
                rms > SILENCE_THRESHOLD
            }
        ) { pcmData ->
            val result = featureExtractor.extractFeatures(pcmData, 44100)
            result.isSuccess &&
                result.getOrNull()!!.featureDim == 39 &&
                result.getOrNull()!!.frames.all { frame -> frame.size == 39 }
        }
    }
})
```

**属性测试示例（Property 7：声纹模板序列化往返一致性）**：

```kotlin
// Feature: touch-tune-app, Property 7: 声纹模板序列化往返一致性
class VoiceprintSerializationPropertyTest : StringSpec({
    val repository = VoiceprintRepositoryImpl(inMemoryDb)
    val serializer = VoiceprintTemplateSerializer()

    "声纹模板序列化后存入Room再读取，特征向量应在误差1e-6内一致" {
        forAll(
            defaultPropConfig,
            // 生成随机声纹模板（3-5 个特征矩阵，每个 39 维）
            Arb.voiceprintTemplate(sampleCount = 3..5, featureDim = 39)
        ) { template ->
            // 序列化存储
            repository.saveTemplate(template.userId, template)
            // 读取反序列化
            val loaded = repository.getTemplate(template.userId)
            loaded != null &&
                template.featureVectors.zip(loaded.featureVectors).all { (orig, loaded) ->
                    orig.frames.zip(loaded.frames).all { (f1, f2) ->
                        f1.zip(f2.toList()).all { (a, b) -> abs(a - b) < 1e-6f }
                    }
                }
        }
    }
})
```

**属性测试示例（Property 14：筛选结果数量变形属性）**：

```kotlin
// Feature: touch-tune-app, Property 14: 筛选结果数量变形属性
class DashboardFilterPropertyTest : StringSpec({
    val repository = AuthRecordRepositoryImpl(inMemoryDb)

    "按成功筛选数量加按失败筛选数量应等于总数量" {
        forAll(
            defaultPropConfig,
            // 生成随机认证记录列表（0~60 条）
            Arb.list(Arb.authRecord(), 0..60)
        ) { records ->
            val userId = 1L
            records.forEach { repository.saveRecord(it.copy(userId = userId)) }

            val total = repository.getRecentRecords(userId, limit = 50).size
            val successCount = repository.getRecordsByResult(userId, success = true).size
            val failureCount = repository.getRecordsByResult(userId, success = false).size

            // 变形属性：成功数 + 失败数 = 总数（在 50 条限制内）
            successCount + failureCount == total
        }
    }
})
```

### 7.3 单元测试规范

**测试覆盖重点**：

```kotlin
// 示例：用户名验证单元测试
class UsernameValidatorTest {
    private val validator = UsernameValidator()

    @Test
    fun `用户名长度小于3时验证失败`() {
        assertThat(validator.validate("ab")).isInstanceOf(ValidationResult.Failure::class.java)
    }

    @Test
    fun `用户名长度大于20时验证失败`() {
        assertThat(validator.validate("a".repeat(21))).isInstanceOf(ValidationResult.Failure::class.java)
    }

    @Test
    fun `用户名包含特殊字符时验证失败`() {
        assertThat(validator.validate("user@name")).isInstanceOf(ValidationResult.Failure::class.java)
    }

    @Test
    fun `有效用户名验证通过`() {
        assertThat(validator.validate("validUser123")).isInstanceOf(ValidationResult.Success::class.java)
    }
}
```

### 7.4 集成测试规范

**Room 数据库集成测试**：

```kotlin
@RunWith(AndroidJUnit4::class)
class UserRepositoryIntegrationTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: UserRepository

    @Before
    fun setup() {
        // 使用内存数据库，测试结束后自动清理
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = UserRepositoryImpl(db.userDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `注册用户后可通过用户名查询`() = runTest {
        val result = repository.registerUser("testUser", "hashedPassword")
        assertThat(result.isSuccess).isTrue()
        val user = repository.getUserByUsername("testUser")
        assertThat(user).isNotNull()
        assertThat(user!!.username).isEqualTo("testUser")
    }
}
```

### 7.5 性能测试基准

| 操作 | 目标时间 | 测试方法 |
|------|---------|---------|
| 特征提取（2秒信号） | < 500ms | 属性测试 Property 17 |
| 认证端到端 | < 2000ms | 属性测试 Property 8 |
| 停止播放响应 | < 200ms | 属性测试 Property 12 |
| 登录响应 | < 2000ms | 属性测试 Property 4 |
| TFLite 推理 | < 100ms | 单元测试 + 基准测试 |
