# ─────────────────────────────────────────────────────────────────────────────
# TouchTune ProGuard 规则
# ─────────────────────────────────────────────────────────────────────────────

# ── Kotlin ────────────────────────────────────────────────────────────────────
-keep class kotlin.** { *; }
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.**
-keepclassmembers class **$WhenMappings {
    <fields>;
}
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}

# ── Jetpack Compose ───────────────────────────────────────────────────────────
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# ── Room 数据库 ───────────────────────────────────────────────────────────────
# 保留所有 Entity 类（Room 通过反射访问字段）
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Database class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
# 保留 Room 生成的实现类
-keep class **_Impl { *; }
-keep class **_Impl$* { *; }
-dontwarn androidx.room.**

# ── Hilt 依赖注入 ─────────────────────────────────────────────────────────────
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep @dagger.hilt.android.lifecycle.HiltViewModel class * { *; }
-keep @dagger.hilt.InstallIn class * { *; }
-keep @javax.inject.Singleton class * { *; }
# 保留 Hilt 生成的组件类
-keep class **_HiltModules { *; }
-keep class **_HiltModules$* { *; }
-keep class *_ComponentTreeDeps { *; }
-keep class Hilt_* { *; }
-dontwarn dagger.**
-dontwarn javax.inject.**

# ── TensorFlow Lite ───────────────────────────────────────────────────────────
-keep class org.tensorflow.lite.** { *; }
-keep class org.tensorflow.lite.gpu.** { *; }
-dontwarn org.tensorflow.**
# 保留 TFLite 模型文件不被压缩（已在 build.gradle.kts 中配置 noCompress）

# ── Gson JSON 序列化 ──────────────────────────────────────────────────────────
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
# 保留所有被 Gson 序列化/反序列化的数据类
-keepclassmembers class com.touchtune.app.domain.model.** { *; }
-keepclassmembers class com.touchtune.app.data.local.entity.** { *; }
-dontwarn com.google.gson.**

# ── DataStore ─────────────────────────────────────────────────────────────────
-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**

# ── ExoPlayer / Media3 ────────────────────────────────────────────────────────
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keep class com.google.android.exoplayer2.** { *; }
-dontwarn com.google.android.exoplayer2.**

# ── Coroutines ────────────────────────────────────────────────────────────────
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# ── ViewModel ─────────────────────────────────────────────────────────────────
-keep class * extends androidx.lifecycle.ViewModel { *; }
-keep class androidx.lifecycle.** { *; }

# ── 应用自身的领域模型（防止被混淆导致 Gson 反序列化失败） ─────────────────────
-keep class com.touchtune.app.domain.model.** { *; }
-keep class com.touchtune.app.domain.error.** { *; }
-keep class com.touchtune.app.data.audio.PresetAudioItem { *; }

# ── 通用规则 ──────────────────────────────────────────────────────────────────
# 保留行号信息，便于崩溃日志定位
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# 保留注解
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes Exceptions
-keepattributes InnerClasses
-keepattributes EnclosingMethod

# 保留 Parcelable 实现
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# 保留枚举类
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# 保留 sealed class 子类
-keep class com.touchtune.app.** extends com.touchtune.app.domain.error.AppError { *; }
