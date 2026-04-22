# TouchTune

> 基于触控声学识别技术的个性化交互 Android 应用

用户通过触摸屏幕产生的声学信号完成身份注册与认证，认证成功后播放专属音频内容。所有数据仅存储在设备本地，保障用户隐私。

---

## 功能特性

| 功能 | 说明 |
|------|------|
| 声纹注册 | 引导用户完成 3 次触控采集，提取 MFCC 特征建立声纹模板 |
| 触控认证 | 全屏触控采集，实时声纹识别，2 秒内返回结果 |
| 音频管理 | 支持录制、导入（MP3/AAC/WAV/FLAC）、预设三种来源 |
| 个性化播放 | 认证成功后播放用户专属音频，支持进度控制 |
| 数据看板 | 展示声学波形图、MFCC 热力图、置信度趋势、认证记录 |
| 多用户支持 | 同一设备最多 10 个用户，一键切换 |

---

## 技术架构

```
UI 层（Jetpack Compose + Material 3）
    ↓
ViewModel 层（Hilt 注入）
    ↓
领域层（Use Cases）
    ↓
数据层（Room + DataStore + AudioRecord + TFLite）
```

### 核心技术栈

**UI**
- Jetpack Compose + Material 3
- Compose Navigation
- Compose Canvas（自绘波形图、MFCC 热力图）

**数据存储**
- Room — 用户、声纹模板、音频文件、认证记录
- DataStore — 登录会话、隐私政策状态

**音频处理**
- AudioRecord — 44100Hz PCM 采集
- 自实现 MFCC — Cooley-Tukey FFT + Mel 滤波器组 + DCT，输出 39 维特征
- ExoPlayer（Media3）— 音频播放

**机器学习**
- TensorFlow Lite — 端侧声纹推理（当前使用余弦相似度降级方案）

**依赖注入**
- Hilt + KSP

**测试**
- Kotest 属性测试（18 个正确性属性，每个 100 次迭代）
- MockK + JUnit 5

---

## 项目结构

```
TouchTune/
├── app/src/main/java/com/touchtune/app/
│   ├── data/
│   │   ├── audio/          # TouchCollector、MfccFeatureExtractor、AudioRecorder
│   │   ├── local/          # Room Entity、DAO、AppDatabase、DataStore
│   │   ├── ml/             # TFLiteInferenceEngine
│   │   └── repository/     # UserRepository、VoiceprintRepository 等
│   ├── di/                 # Hilt 模块
│   ├── domain/
│   │   ├── error/          # AppError 统一错误类型
│   │   ├── model/          # 领域模型
│   │   └── usecase/        # 业务逻辑
│   ├── navigation/         # AppNavigation、Screen 路由
│   └── ui/
│       ├── components/     # 公共组件、图表组件
│       ├── permission/     # 麦克风权限处理
│       ├── screens/        # 10 个界面
│       ├── theme/          # Material 3 主题
│       └── viewmodel/      # 7 个 ViewModel
└── app/src/test/           # 属性测试
```

---

## 界面导航

```
启动页 → 登录 → 注册 → 声纹注册 → 主界面
                ↓                      ↓
           触控认证              音频管理 / 播放 / 数据看板
```

---

## 环境要求

| 项目 | 要求 |
|------|------|
| Android 版本 | Android 9（API 28）及以上 |
| 开发环境 | Android Studio Ladybug 或更新版本 |
| JDK | 11 |
| Gradle | 8.13 |
| AGP | 8.7.3 |

---

## 快速开始

1. 克隆项目

```bash
git clone https://github.com/your-org/touchtune.git
cd touchtune/TouchTune
```

2. 用 Android Studio 打开 `TouchTune/` 目录

3. 等待 Gradle 同步完成

4. 连接 Android 设备或启动模拟器（API 28+）

5. 点击 Run 运行

---

## 运行测试

```bash
# 运行全部属性测试
./gradlew :app:test

# 运行指定测试文件
./gradlew :app:test --tests "com.touchtune.app.property.AuthPropertyTest"
```

测试报告位于：`app/build/reports/tests/test/index.html`

---

## 数据库说明

应用使用 Room 管理 4 张表：

| 表名 | 说明 |
|------|------|
| `users` | 用户账号（用户名 + SHA-256 密码哈希） |
| `voiceprint_templates` | 声纹模板（MFCC 特征向量 JSON） |
| `audio_files` | 音频文件元数据 |
| `auth_records` | 认证记录（含波形数据和 MFCC 数据） |

当前数据库版本：**v2**（v1→v2 迁移：`auth_records` 表新增 `mfcc_json` 列）

---

## 隐私说明

- 所有声学数据**仅存储在设备本地**，不上传任何服务器
- 麦克风仅在用户主动触摸屏幕时录音，不后台采集
- 用户可随时删除账号，相关数据将被永久清除
- 遵守《网络安全法》和《个人信息保护法》

---

## 待完成

- [ ] TFLite 声纹模型训练（需采集真实数据后训练 CNN 模型）
- [ ] iOS 平台支持
- [ ] 双指、长按等多手势触发不同音频
- [ ] 音频分享与社区功能

---

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
