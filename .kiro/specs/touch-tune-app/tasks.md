# 实施计划：TouchTune UI 原型

## 概述

本阶段目标是搭建 TouchTune Android 应用的完整 UI 原型框架，包含项目基础配置、导航结构、公共组件库以及全部 9 个界面的 Jetpack Compose 实现。所有界面使用静态假数据，不接入真实业务逻辑、数据库或传感器采集。技术栈：Kotlin + Jetpack Compose + Material 3。

---

## 任务列表

- [x] 1. 搭建 Android 项目基础结构
  - [x] 1.1 配置 `build.gradle.kts`（项目级与模块级）
    - 设置 `compileSdk = 35`，`minSdk = 29`，`targetSdk = 35`
    - 添加 Jetpack Compose BOM（`2024.09.00` 或更新版本）
    - 添加依赖：`compose-ui`、`compose-material3`、`compose-navigation`、`activity-compose`、`core-ktx`、`lifecycle-runtime-ktx`
    - 启用 `buildFeatures { compose = true }` 及 Kotlin Compose 编译器插件
    - _需求：9.1（Android 10+ 兼容）_

  - [x] 1.2 定义 Material 3 主题、颜色与字体资源
    - 在 `ui/theme/Color.kt` 中定义深蓝紫色系主色调（Primary `#5C6BC0`、Secondary `#7E57C2`、Background `#0D0D1A` 深色 / `#F5F5FF` 浅色等）
    - 在 `ui/theme/Theme.kt` 中创建 `TouchTuneTheme`，支持深色/浅色模式切换（`darkColorScheme` / `lightColorScheme`）
    - 在 `ui/theme/Type.kt` 中配置字体排版（标题、正文、标签三级字体规格）
    - _需求：9.2（界面布局一致性）_

  - [x] 1.3 创建应用入口与 `MainActivity`
    - 创建 `MainActivity`，在 `setContent` 中挂载 `TouchTuneTheme` 和根导航容器
    - 配置 `AndroidManifest.xml`：设置启动 Activity、应用图标占位符、屏幕方向（竖屏锁定）
    - _需求：9.1_

- [x] 2. 搭建导航框架
  - [x] 2.1 定义导航路由与 `NavHost`
    - 创建 `navigation/AppNavigation.kt`，使用 `NavHostController` 定义全部路由常量（`Screen` 密封类或枚举）：`Splash`、`Login`、`Register`、`VoiceprintEnroll`、`TouchAuth`、`Main`、`AudioManager`、`Player`、`Dashboard`
    - 在 `NavHost` 中注册全部 9 个 `composable` 路由，传入对应界面 Composable
    - _需求：9.3（核心路径 3 步以内）_

  - [x] 2.2 实现路由跳转占位逻辑
    - 为每个界面的按钮/操作绑定 `navController.navigate(...)` 调用，实现完整导航流程（参照设计文档导航流程图）
    - 处理返回栈：注册/登录成功后清除返回栈，防止返回到登录页
    - _需求：9.3_

- [x] 3. 构建公共 UI 组件库
  - [x] 3.1 实现通用顶部导航栏组件 `TouchTuneTopBar`
    - 封装 `TopAppBar`（Material 3），支持参数：标题文字、是否显示返回按钮、右侧操作图标（可选）
    - 统一应用于所有需要 TopAppBar 的界面
    - _需求：9.2_

  - [x] 3.2 实现通用输入框组件 `TouchTuneTextField`
    - 封装 `OutlinedTextField`（Material 3），支持参数：标签、占位符、是否密码模式、错误提示文字
    - 用于登录、注册界面的表单输入
    - _需求：1.2、1.3_

  - [x] 3.3 实现通用主按钮与次级按钮组件
    - `PrimaryButton`：填充样式，使用主色调，支持加载状态（显示 `CircularProgressIndicator`）
    - `SecondaryButton`：描边样式，用于次级操作（如"返回登录"、"切换密码登录"）
    - _需求：9.2_

  - [x] 3.4 实现步骤指示器组件 `StepIndicator`
    - 横向排列的圆点步骤指示器，支持参数：总步骤数、当前步骤索引
    - 当前步骤高亮显示主色调，已完成步骤显示次色调，未完成步骤显示灰色
    - 用于声纹注册界面
    - _需求：3.1_

  - [x] 3.5 实现占位图表组件 `PlaceholderChart`
    - 通用占位区域，显示虚线边框 + 居中图标 + 说明文字（如"波形图"、"MFCC 特征图"）
    - 用于数据看板界面的图表占位
    - _需求：7.2、7.3_

- [x] 4. 实现启动/欢迎界面（`SplashScreen`）
  - [x] 4.1 创建 `SplashScreen.kt` Composable
    - 使用 `Box` 全屏居中布局，深色背景
    - 展示应用 Logo 占位图（`Icon` 或 `Image`，使用 Material 图标 `MusicNote` 作为临时 Logo）
    - 展示应用名称"TouchTune"（`MaterialTheme.typography.displayMedium`）
    - 展示副标题"触控声学身份认证"（`MaterialTheme.typography.bodyLarge`，次色调）
    - 底部放置"进入应用"按钮（`PrimaryButton`），点击跳转至登录界面
    - _需求：1.1_

- [x] 5. 实现登录界面（`LoginScreen`）
  - [x] 5.1 创建 `LoginScreen.kt` Composable
    - 使用 `Scaffold` + `TouchTuneTopBar`（标题"登录"，无返回按钮）
    - 表单区域：用户名输入框（`TouchTuneTextField`）、密码输入框（密码模式）
    - 主操作按钮"登录"（`PrimaryButton`），点击跳转至主界面（假数据直接通过）
    - 次级操作区：文字按钮"没有账号？立即注册"跳转注册界面
    - 次级操作区：`SecondaryButton`"触控声纹认证"跳转触控认证界面
    - _需求：2.1、2.2_

- [x] 6. 实现注册界面（`RegisterScreen`）
  - [x] 6.1 创建 `RegisterScreen.kt` Composable
    - 使用 `Scaffold` + `TouchTuneTopBar`（标题"注册账号"，显示返回按钮）
    - 表单区域：用户名输入框、密码输入框、确认密码输入框（均使用 `TouchTuneTextField`）
    - 主操作按钮"注册"（`PrimaryButton`），点击跳转至声纹注册界面
    - 底部文字按钮"已有账号？返回登录"，点击返回登录界面
    - _需求：1.1、1.2、1.3_

- [x] 7. 实现声纹注册界面（`VoiceprintEnrollScreen`）
  - [x] 7.1 创建 `VoiceprintEnrollScreen.kt` Composable
    - 使用 `Scaffold` + `TouchTuneTopBar`（标题"声纹注册"，无返回按钮）
    - 顶部展示 `StepIndicator`（总步骤 3，当前步骤由假数据 `remember` 状态控制，初始为第 1 步）
    - 中央展示大圆形触控采集按钮（直径约 200dp，主色调渐变背景，内含麦克风图标），使用 `Canvas` 或 `Box` + `clip(CircleShape)` 实现
    - 圆形按钮下方展示进度提示文字，如"第 1/3 次采集，请按住圆圈"
    - 底部展示"完成注册"按钮（`PrimaryButton`，初始禁用，假数据模拟 3 次采集后启用），点击跳转主界面
    - 点击圆形按钮时，用 `remember` 状态模拟采集进度（步骤 +1，文字更新）
    - _需求：3.1、3.2_

- [x] 8. 实现触控认证界面（`TouchAuthScreen`）
  - [x] 8.1 创建 `TouchAuthScreen.kt` Composable
    - 全屏深色背景（无 `TopAppBar`，沉浸式体验）
    - 全屏 `Box` 作为触控区域，中央展示提示文字"请触摸屏幕进行认证"（大号字体，白色）
    - 触控区域下方展示动态波纹动画占位（使用 `InfiniteTransition` + `Canvas` 绘制同心圆扩散效果）
    - 底部固定展示 `SecondaryButton`"切换密码登录"，点击返回登录界面
    - 点击触控区域时，用 `remember` 状态模拟认证中状态（显示 `CircularProgressIndicator`），延迟 1.5 秒后跳转主界面
    - _需求：4.1、4.5_

- [x] 9. 实现主界面（`MainScreen`）
  - [x] 9.1 创建 `MainScreen.kt` Composable
    - 使用 `Scaffold` + `TouchTuneTopBar`（标题"TouchTune"，右侧显示设置图标按钮）
    - 顶部欢迎语："你好，Alice 👋"（假数据用户名），使用 `MaterialTheme.typography.headlineMedium`
    - 三个功能入口卡片（`ElevatedCard`，Material 3），纵向排列，各占满宽度：
      - 卡片 1：图标 `LibraryMusic` + 标题"音频管理" + 副标题"管理你的专属音频库"，点击跳转音频管理界面
      - 卡片 2：图标 `TouchApp` + 标题"触控播放" + 副标题"触控声纹认证后播放音乐"，点击跳转播放界面
      - 卡片 3：图标 `BarChart` + 标题"数据看板" + 副标题"查看认证记录与声学特征"，点击跳转数据看板界面
    - 底部文字按钮"注销"，点击返回登录界面（清除返回栈）
    - _需求：9.3_

- [x] 10. 实现音频管理界面（`AudioManagerScreen`）
  - [x] 10.1 创建假数据与列表 UI
    - 在文件顶部定义假数据列表 `fakeAudioList`（5 条 `AudioItem`，包含文件名、时长、来源标签）
    - 使用 `Scaffold` + `TouchTuneTopBar`（标题"音频管理"，显示返回按钮）
    - 使用 `LazyColumn` 展示假数据列表，每个列表项使用 `ListItem`（Material 3）：左侧音乐图标、主文字文件名、副文字时长与来源、右侧删除图标按钮
    - 点击删除图标时，从假数据列表中移除对应项（用 `remember { mutableStateListOf(...) }` 管理状态）
    - _需求：5.1、5.6_

  - [x] 10.2 实现三种添加方式底部按钮区域
    - 列表下方（或使用 `BottomAppBar`）放置三个操作按钮：
      - `PrimaryButton`"录制音频"（图标 `Mic`）
      - `SecondaryButton`"导入文件"（图标 `FolderOpen`）
      - `SecondaryButton`"选择预设"（图标 `LibraryMusic`）
    - 三个按钮点击时弹出 `Snackbar` 提示"功能开发中"（原型阶段占位）
    - _需求：5.1、5.2、5.3_

- [x] 11. 实现播放界面（`PlayerScreen`）
  - [x] 11.1 创建 `PlayerScreen.kt` Composable
    - 使用 `Scaffold` + `TouchTuneTopBar`（标题"正在播放"，显示返回按钮）
    - 专辑封面占位图：居中大圆形（直径 220dp），使用渐变色 `Brush` 填充（主色调渐变），内含音乐图标
    - 歌曲名称（假数据"触控之声 Vol.1"）和艺术家（假数据"TouchTune"），居中展示
    - 静态播放进度条：使用 `LinearProgressIndicator`（Material 3），进度固定为 0.35f（假数据）
    - 进度条两端展示当前时间（假数据"1:23"）和总时长（假数据"3:45"）
    - 播放控制按钮行：上一曲（`SkipPrevious`）、播放/停止（`PlayArrow`/`Stop`，用 `remember` 状态切换图标）、下一曲（`SkipNext`）
    - 底部展示触控采集提示卡片："触控认证已就绪，触摸屏幕开始播放"（`OutlinedCard`，次色调边框）
    - _需求：6.3、6.4_

- [x] 12. 实现数据看板界面（`DashboardScreen`）
  - [x] 12.1 创建假数据与筛选 Tab UI
    - 在文件顶部定义假数据 `fakeAuthRecords`（10 条，包含时间戳字符串、认证结果 Boolean、置信度 Float）
    - 使用 `Scaffold` + `TouchTuneTopBar`（标题"数据看板"，显示返回按钮）
    - 顶部使用 `TabRow`（Material 3）实现"全部 / 成功 / 失败"三个筛选 Tab，切换时过滤假数据列表
    - _需求：7.5_

  - [x] 12.2 实现认证记录列表与图表占位区域
    - 使用 `LazyColumn` 展示筛选后的认证记录，每条记录使用 `Card`：
      - 左侧：认证结果图标（✓ 绿色 / ✗ 红色）
      - 中间：时间戳文字 + 置信度百分比（如"置信度：87%"）
      - 右侧：`ChevronRight` 图标（点击时弹出 `Snackbar` 提示"详情功能开发中"）
    - 列表顶部展示两个 `PlaceholderChart` 组件（波形图占位、MFCC 特征图占位），各高度 120dp
    - 若筛选后列表为空，展示居中空状态提示："暂无认证记录"（图标 + 文字）
    - _需求：7.1、7.2、7.3、7.6_

- [x] 13. 整合验收检查点
  - 确保所有 9 个界面均可通过导航按钮互相跳转，无死路或崩溃
  - 确保深色/浅色主题切换在所有界面正常生效（可在 `MainActivity` 中添加临时主题切换按钮验证）
  - 确保所有界面在竖屏模式下布局无溢出、无遮挡
  - 确保项目可正常编译并在 Android 模拟器（API 29+）上运行
  - 如有问题，向用户反馈并等待确认后继续

---

## 备注

- 标注 `*` 的子任务为可选项，可在 MVP 阶段跳过
- 本阶段所有界面均使用 `remember` 状态和假数据，不依赖 ViewModel、Repository 或任何 Android 系统 API
- 导航跳转使用 `navController.navigate()`，返回使用 `navController.popBackStack()`
- 所有界面统一使用 `Scaffold + TopAppBar` 结构，保持视觉一致性
- 后续阶段将在本原型基础上逐步接入 ViewModel、Room、AudioRecord、TFLite 等真实实现

---

# 第二阶段：功能实现

## 概述

在 UI 原型基础上，逐层接入真实业务逻辑。顺序：数据层 → 领域层 → 音频采集 → 特征提取 → TFLite 推理 → ViewModel → UI 对接。

---

## 任务列表

- [ ] 14. 数据层：Room 数据库
  - [ ] 14.1 添加 Room / DataStore / Hilt 依赖
    - 在 `libs.versions.toml` 和 `app/build.gradle.kts` 中添加：Room KTX、Room 编译器（KSP）、DataStore Preferences、Hilt Android、Hilt 编译器
    - 启用 KSP 插件
    - _需求：1.5、3.5、4.7_

  - [ ] 14.2 创建 Room Entity 与 DAO
    - 创建 `UserEntity`、`VoiceprintTemplateEntity`、`AudioFileEntity`、`AuthRecordEntity`（参照设计文档 4.1）
    - 为每个 Entity 创建对应 DAO（增删查接口）
    - _需求：1、2、3、4、5、7_

  - [ ] 14.3 创建 AppDatabase
    - 创建 `AppDatabase`（Room Database），注册全部 4 张表，版本 1
    - _需求：9.5_

  - [ ] 14.4 实现 DataStore PreferenceStore
    - 创建 `PreferenceStoreImpl`，管理当前登录用户 ID 和会话状态
    - _需求：2.3、2.5_

- [ ] 15. 数据层：Repository 实现
  - [ ] 15.1 实现 UserRepository
    - 注册（用户名/密码 SHA-256 哈希）、登录验证、查询、用户数量检查（上限 10）
    - _需求：1、2_

  - [ ] 15.2 实现 VoiceprintRepository
    - 声纹模板的保存（JSON 序列化 FeatureMatrix）、读取（反序列化）、删除
    - _需求：3、4_

  - [ ] 15.3 实现 AudioRepository
    - 音频文件元数据的保存、列表查询、删除（同时删除本地文件）、数量检查（上限 50）
    - _需求：5_

  - [ ] 15.4 实现 AuthRecordRepository
    - 认证记录的保存、最近 50 条查询、按结果筛选查询
    - _需求：7_

- [ ] 16. 音频采集层：TouchCollector
  - [ ] 16.1 实现 TouchCollectorImpl
    - 通过 `MotionEvent` 检测 `ACTION_DOWN` / `ACTION_UP`，同步启停 `AudioRecord`（44100Hz、16bit、单声道）
    - `ACTION_UP` 后延迟 100ms 停止录音，捕获完整声学衰减
    - 在 IO 协程中执行录音，通过回调返回 PCM 数据和时长
    - _需求：8.1、8.2_

- [ ] 17. 特征提取层：FeatureExtractor
  - [ ] 17.1 实现 MfccFeatureExtractor
    - 信号处理流水线：预加重（0.97）→ 分帧（25ms/10ms）→ 汉明窗 → FFT（512点）→ Mel 滤波器组（26个）→ 对数能量 → DCT（取前13维）→ 一阶/二阶差分，输出 39 维特征矩阵
    - 静音帧检测（RMS 能量阈值），排除静音帧
    - 空信号/时长不足时返回对应错误
    - _需求：8.3、8.4、8.5、8.6_

- [ ] 18. 推理层：InferenceEngine
  - [ ] 18.1 集成 TensorFlow Lite
    - 在 `build.gradle.kts` 中添加 `tensorflow-lite` 依赖
    - 创建占位模型文件 `assets/voiceprint_model.tflite`（用于编译验证）
    - _需求：4.3_

  - [ ] 18.2 实现 TFLiteInferenceEngine
    - 加载 `assets/voiceprint_model.tflite`，实现 `warmUp()` 预热
    - 输入张量：`[1, MAX_FRAMES, 39]`，输出：`[1, 1]` 置信度分数
    - 推理结果封装为 `InferenceResult`（置信度、是否匹配、耗时）
    - _需求：4.3、4.6_

- [ ] 19. 领域层：Use Cases
  - [ ] 19.1 实现用户认证 Use Cases
    - `RegisterUserUseCase`：用户名/密码验证 + 注册
    - `LoginUserUseCase`：凭据验证 + 会话写入
    - `LogoutUseCase`：清除会话
    - _需求：1、2_

  - [ ] 19.2 实现声纹 Use Cases
    - `EnrollVoiceprintUseCase`：采集 → 特征提取 → 模板合并 → 持久化
    - `AuthenticateVoiceprintUseCase`：采集 → 特征提取 → TFLite 推理 → 记录结果
    - _需求：3、4_

  - [ ] 19.3 实现音频管理 Use Cases
    - `ManageAudioUseCase`：录制保存、文件导入、预设选择、删除
    - _需求：5_

  - [ ] 19.4 实现播放 Use Cases
    - `PlayAudioUseCase`：ExoPlayer 初始化、播放/停止控制、进度监听
    - _需求：6_

  - [ ] 19.5 实现看板 Use Cases
    - `GetDashboardDataUseCase`：查询认证记录、筛选、声纹特征数据
    - _需求：7_

- [ ] 20. ViewModel 层
  - [ ] 20.1 实现 AuthViewModel
    - 管理登录/注册 UI 状态，调用 `RegisterUserUseCase` / `LoginUserUseCase`
    - _需求：1、2_

  - [ ] 20.2 实现 EnrollViewModel
    - 管理声纹注册流程状态（采集次数、进度、完成状态），调用 `EnrollVoiceprintUseCase`
    - _需求：3_

  - [ ] 20.3 实现 AuthenticateViewModel
    - 管理触控认证状态（采集中、推理中、结果），调用 `AuthenticateVoiceprintUseCase`
    - _需求：4_

  - [ ] 20.4 实现 AudioViewModel
    - 管理音频列表状态，调用 `ManageAudioUseCase`
    - _需求：5_

  - [ ] 20.5 实现 PlayerViewModel
    - 管理播放状态（播放中/停止、进度），调用 `PlayAudioUseCase`
    - _需求：6_

  - [ ] 20.6 实现 DashboardViewModel
    - 管理看板数据状态（记录列表、筛选条件），调用 `GetDashboardDataUseCase`
    - _需求：7_

- [ ] 21. UI 与真实数据对接
  - [ ] 21.1 登录/注册界面对接 AuthViewModel
    - 替换假数据跳转为真实登录/注册逻辑，显示加载状态和错误提示
    - _需求：1、2_

  - [ ] 21.2 声纹注册界面对接 EnrollViewModel + TouchCollector
    - 替换模拟点击为真实 MotionEvent 采集，显示真实采集进度
    - _需求：3_

  - [ ] 21.3 触控认证界面对接 AuthenticateViewModel
    - 替换模拟延迟为真实声纹推理流程
    - _需求：4_

  - [ ] 21.4 音频管理界面对接 AudioViewModel
    - 替换假数据列表为 Room 查询结果，接入录制/导入/删除功能
    - _需求：5_

  - [ ] 21.5 播放界面对接 PlayerViewModel + ExoPlayer
    - 替换静态进度条为真实播放进度，接入播放/停止控制
    - _需求：6_

  - [ ] 21.6 数据看板界面对接 DashboardViewModel
    - 替换假数据为真实认证记录，接入筛选功能
    - _需求：7_

- [ ] 22. 权限处理
  - [ ] 22.1 实现运行时权限请求
    - 在声纹注册/认证界面首次进入时请求 `RECORD_AUDIO` 权限
    - 权限被拒绝时展示说明对话框并降级处理
    - _需求：8.1_

- [ ] 23. 错误处理与边界情况
  - [ ] 23.1 实现全局错误提示
    - 将 `AppError` 映射为用户友好的中文提示，通过 Snackbar 展示
    - _需求：9.5_

  - [ ] 23.2 处理存储空间不足场景
    - 写入前检查剩余空间（< 50MB 时拒绝并提示）
    - _需求：9.6_
