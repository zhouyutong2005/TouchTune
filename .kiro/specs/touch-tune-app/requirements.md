# 需求文档

## 简介

TouchTune 是一款基于触控声学识别技术的个性化交互 Android 应用。该应用将触控声学身份认证与个性化音频播放相结合，用户通过触控动作产生的声学特征完成身份注册与认证，认证成功后可播放专属音频内容。系统支持多用户切换，提供声学信号可视化数据看板，目标运行于 Android 10 及以上设备。

---

## 词汇表

- **TouchTune**：本应用系统的整体名称
- **用户（User）**：使用 TouchTune 应用的终端用户
- **声纹（Voiceprint）**：由用户触控动作产生的声学特征模板，用于身份识别
- **声纹注册器（VoiceprintEnroller）**：负责引导用户完成触控采集并建立声纹模板的模块
- **声纹认证器（VoiceprintAuthenticator）**：负责实时采集触控声学信号并与已注册声纹进行比对的模块
- **音频管理器（AudioManager）**：负责录制、导入和管理用户专属音频的模块
- **播放器（Player）**：负责播放用户专属音频并响应触控播放指令的模块
- **数据看板（Dashboard）**：展示声学信号波形、认证记录和特征可视化的界面模块
- **触控采集器（TouchCollector）**：通过 MotionEvent 和 AudioRecord 同步采集触控声学信号的组件
- **特征提取器（FeatureExtractor）**：对采集到的声学信号进行 FFT、MFCC 等特征提取的组件
- **推理引擎（InferenceEngine）**：基于 TensorFlow Lite 执行声纹匹配推理的组件
- **用户存储库（UserRepository）**：基于 Room 数据库管理用户数据和声纹模板的持久化组件
- **偏好存储（PreferenceStore）**：基于 DataStore 管理用户配置和会话状态的组件
- **安静环境**：环境噪声低于 40dB 的使用场景

---

## 需求

### 需求 1：用户注册

**用户故事：** 作为新用户，我希望能够注册账号，以便使用 TouchTune 的个性化功能。

#### 验收标准

1. THE **TouchTune** SHALL 在首次启动时展示注册入口。
2. WHEN 用户提交用户名和密码，THE **UserRepository** SHALL 验证用户名长度在 3 至 20 个字符之间且不含特殊字符。
3. WHEN 用户提交用户名和密码，THE **UserRepository** SHALL 验证密码长度不少于 6 个字符。
4. IF 用户名已被占用，THEN THE **TouchTune** SHALL 向用户展示"用户名已存在"的提示信息。
5. WHEN 注册信息通过验证，THE **UserRepository** SHALL 将新用户信息持久化存储并跳转至声纹注册流程。
6. IF 注册过程中发生存储错误，THEN THE **TouchTune** SHALL 展示错误提示并保留用户已填写的表单内容。

#### 正确性属性

- **不变量**：注册成功后，UserRepository 中的用户总数恰好增加 1。
- **错误条件**：对任意长度小于 3 或大于 20 的用户名，注册操作 SHALL 返回验证失败。
- **错误条件**：对任意长度小于 6 的密码，注册操作 SHALL 返回验证失败。

---

### 需求 2：用户登录与注销

**用户故事：** 作为已注册用户，我希望能够通过账号密码登录和注销，以便管理我的会话状态。

#### 验收标准

1. WHEN 用户输入正确的用户名和密码，THE **TouchTune** SHALL 在 2 秒内完成登录并跳转至主界面。
2. IF 用户名或密码错误，THEN THE **TouchTune** SHALL 展示"用户名或密码错误"提示，且不泄露具体错误原因。
3. WHEN 用户执行注销操作，THE **PreferenceStore** SHALL 清除当前会话状态并跳转至登录界面。
4. THE **TouchTune** SHALL 支持同一设备上最多 10 个用户账号的存储与切换。
5. WHILE 用户处于已登录状态，THE **TouchTune** SHALL 在应用重启后自动恢复登录状态。

#### 正确性属性

- **幂等性**：对同一用户连续执行注销操作，系统状态与执行一次注销后相同。
- **不变量**：登录成功后，PreferenceStore 中记录的当前用户 ID 与输入用户名对应的用户 ID 一致。
- **错误条件**：对不存在的用户名，登录操作 SHALL 返回认证失败，且响应时间不超过 2 秒。

---

### 需求 3：声纹注册

**用户故事：** 作为已注册用户，我希望通过引导式触控采集完成声纹注册，以便后续使用触控声学方式认证身份。

#### 验收标准

1. WHEN 用户进入声纹注册流程，THE **VoiceprintEnroller** SHALL 引导用户在屏幕指定区域完成 3 至 5 次触控动作。
2. WHEN 用户执行每次触控动作，THE **TouchCollector** SHALL 以 44100Hz 采样率同步采集持续时间不少于 200ms 的声学信号。
3. WHEN 声学信号采集完成，THE **FeatureExtractor** SHALL 提取 MFCC 特征向量并存储至声纹模板。
4. IF 单次采集的声学信号信噪比低于可用阈值，THEN THE **VoiceprintEnroller** SHALL 提示用户重新采集该次样本。
5. WHEN 用户完成全部采集次数，THE **VoiceprintEnroller** SHALL 合并特征向量生成声纹模板并通过 UserRepository 持久化存储。
6. IF 声纹模板生成失败，THEN THE **VoiceprintEnroller** SHALL 展示错误提示并允许用户重新开始注册流程。
7. THE **VoiceprintEnroller** SHALL 允许用户在注册完成后重新注册以覆盖已有声纹模板。

#### 正确性属性

- **不变量**：声纹模板中存储的特征向量数量等于有效采集次数（3 至 5 次）。
- **往返属性**：声纹模板序列化后存入 Room，再从 Room 读取反序列化，所得特征向量与原始向量在数值误差 1e-6 范围内一致。
- **错误条件**：对采集时长少于 200ms 的信号，FeatureExtractor SHALL 拒绝处理并返回采集不足错误。

---

### 需求 4：声纹认证

**用户故事：** 作为已完成声纹注册的用户，我希望通过触控动作完成身份认证并自动登录，以便快速进入个性化界面。

#### 验收标准

1. WHEN 用户在认证界面执行全屏触控动作，THE **TouchCollector** SHALL 以 44100Hz 采样率采集声学信号。
2. WHEN 声学信号采集完成，THE **FeatureExtractor** SHALL 提取特征向量并传递给 InferenceEngine。
3. WHEN InferenceEngine 完成推理，THE **VoiceprintAuthenticator** SHALL 在触控动作结束后 2 秒内返回认证结果。
4. WHEN 认证成功，THE **TouchTune** SHALL 自动登录对应用户并跳转至主界面。
5. IF 认证失败，THEN THE **VoiceprintAuthenticator** SHALL 展示认证失败提示并允许用户重试或切换为密码登录。
6. WHILE 处于安静环境，THE **VoiceprintAuthenticator** SHALL 达到不低于 85% 的认证准确率。
7. THE **VoiceprintAuthenticator** SHALL 记录每次认证的时间戳、结果和置信度分数至本地数据库。

#### 正确性属性

- **性能属性**：对任意有效触控声学输入，从采集结束到返回认证结果的时间 SHALL 不超过 2000ms。
- **错误条件**：对未注册声纹的用户，InferenceEngine SHALL 返回认证失败而非错误异常。
- **变形属性**：相同用户的两次触控采集，InferenceEngine 返回的置信度分数之差 SHALL 小于同一用户与不同用户之间的置信度分数之差。

---

### 需求 5：音频管理

**用户故事：** 作为已登录用户，我希望能够通过录制、导入或选择预设音频来管理我的专属音频库，以便在认证后播放个性化内容。

#### 验收标准

1. THE **AudioManager** SHALL 支持以下三种音频来源：设备麦克风录制、本地文件导入、预设音频库选择。
2. WHEN 用户选择录制语音，THE **AudioManager** SHALL 以不低于 44100Hz 采样率录制音频并保存为本地文件。
3. WHEN 用户选择本地文件导入，THE **AudioManager** SHALL 支持 MP3、AAC、WAV、FLAC 格式的音频文件。
4. IF 导入的文件格式不受支持，THEN THE **AudioManager** SHALL 展示"不支持的文件格式"提示。
5. THE **AudioManager** SHALL 为每位用户独立存储音频文件，不同用户的音频数据相互隔离。
6. WHEN 用户删除音频文件，THE **AudioManager** SHALL 同时删除对应的本地文件和数据库记录。
7. THE **AudioManager** SHALL 支持每位用户最多存储 50 个音频文件。
8. IF 用户音频文件数量达到上限，THEN THE **AudioManager** SHALL 提示用户删除已有文件后再添加。

#### 正确性属性

- **往返属性**：音频文件写入本地存储后再读取，所得文件的字节内容与原始文件完全一致。
- **不变量**：删除音频文件后，AudioManager 中该用户的音频文件总数恰好减少 1，且被删除文件不再出现在文件列表中。
- **幂等性**：对同一音频文件执行多次删除操作，系统状态与执行一次删除后相同，不产生错误。

---

### 需求 6：个性化音频播放

**用户故事：** 作为已登录用户，我希望通过触控动作触发专属音频播放，以便享受个性化的交互体验。

#### 验收标准

1. WHEN 已登录用户点击播放按钮，THE **TouchCollector** SHALL 进入全屏触控采集模式以接收播放指令。
2. WHEN 全屏触控采集完成且身份确认，THE **Player** SHALL 开始播放当前用户的专属音频。
3. THE **Player** SHALL 在播放界面实时显示播放进度，进度更新间隔不超过 500ms。
4. WHEN 用户点击停止按钮，THE **Player** SHALL 在 200ms 内停止播放并重置播放进度。
5. WHEN 音频播放完成，THE **Player** SHALL 自动恢复至播放前的界面状态。
6. IF 音频文件在播放过程中不可访问，THEN THE **Player** SHALL 停止播放并展示"音频文件不可用"提示。
7. WHILE 音频正在播放，THE **Player** SHALL 保持屏幕常亮。

#### 正确性属性

- **不变量**：播放完成后，Player 的播放状态 SHALL 为"已停止"，播放进度 SHALL 重置为 0。
- **幂等性**：在已停止状态下多次点击停止按钮，Player 状态与点击一次后相同，不产生异常。
- **错误条件**：对不存在或已损坏的音频文件路径，Player SHALL 返回播放失败错误而非崩溃。

---

### 需求 7：数据看板

**用户故事：** 作为已登录用户，我希望查看声学信号波形、认证记录和特征可视化，以便了解系统的工作状态和我的使用历史。

#### 验收标准

1. THE **Dashboard** SHALL 展示最近 50 条认证记录，每条记录包含时间戳、认证结果和置信度分数。
2. WHEN 用户选择某条认证记录，THE **Dashboard** SHALL 展示该次采集的声学信号波形图。
3. THE **Dashboard** SHALL 展示当前用户声纹模板的 MFCC 特征可视化图表。
4. WHEN 认证记录超过 50 条，THE **Dashboard** SHALL 仅保留最新的 50 条记录用于展示。
5. THE **Dashboard** SHALL 支持按认证结果（成功/失败）筛选认证记录。
6. IF 当前用户尚无认证记录，THEN THE **Dashboard** SHALL 展示"暂无认证记录"的空状态提示。

#### 正确性属性

- **不变量**：Dashboard 展示的认证记录数量 SHALL 不超过 50 条，且所有记录均属于当前登录用户。
- **变形属性**：按"成功"筛选后的记录数量加上按"失败"筛选后的记录数量 SHALL 等于未筛选时的总记录数量。
- **错误条件**：当数据库查询失败时，Dashboard SHALL 展示错误提示而非空白界面或崩溃。

---

### 需求 8：信号采集与特征提取

**用户故事：** 作为系统，我需要准确采集触控声学信号并提取有效特征，以便支撑声纹注册和认证的核心功能。

#### 验收标准

1. THE **TouchCollector** SHALL 通过 MotionEvent 检测触控事件并同步触发 AudioRecord 开始录音。
2. WHEN 触控事件结束，THE **TouchCollector** SHALL 延迟 100ms 后停止录音以捕获完整的声学衰减信号。
3. THE **FeatureExtractor** SHALL 对采集信号执行预加重、分帧（帧长 25ms、帧移 10ms）和汉明窗处理。
4. THE **FeatureExtractor** SHALL 提取 13 维 MFCC 特征向量及其一阶差分和二阶差分，共 39 维特征。
5. IF 采集信号的均方根能量低于静音阈值，THEN THE **FeatureExtractor** SHALL 将该帧标记为静音帧并从特征提取中排除。
6. THE **FeatureExtractor** SHALL 在 500ms 内完成单次触控信号的特征提取。

#### 正确性属性

- **往返属性（解析器）**：对任意有效的声学信号帧，FeatureExtractor 提取 MFCC 特征后，使用相同参数对相同信号重新提取，所得特征向量与首次提取结果在数值误差 1e-5 范围内一致（确定性）。
- **不变量**：对任意非静音输入信号，FeatureExtractor 输出的特征向量维度 SHALL 恒为 39 维。
- **性能属性**：对任意长度不超过 2 秒的采集信号，FeatureExtractor SHALL 在 500ms 内完成特征提取。
- **错误条件**：对长度为 0 的空信号，FeatureExtractor SHALL 返回空信号错误而非产生空特征向量。

---

### 需求 9：系统兼容性与性能

**用户故事：** 作为用户，我希望 TouchTune 在主流 Android 设备上稳定运行，以便获得一致的使用体验。

#### 验收标准

1. THE **TouchTune** SHALL 支持运行于 Android 10（API Level 29）及以上版本的设备。
2. THE **TouchTune** SHALL 在主流 Android 设备机型上运行时不出现界面布局异常或功能性崩溃。
3. THE **TouchTune** SHALL 将核心操作路径（从启动到完成认证播放）控制在 3 步以内。
4. WHEN 应用在后台运行超过 5 分钟后恢复前台，THE **TouchTune** SHALL 恢复至用户离开前的界面状态。
5. THE **TouchTune** SHALL 在应用运行期间不出现严重级别（Severity 1）的崩溃或数据丢失问题。
6. IF 设备存储空间不足（剩余空间低于 50MB），THEN THE **TouchTune** SHALL 提示用户清理存储空间并拒绝新的音频文件写入操作。

#### 正确性属性

- **不变量**：在任意正常操作序列执行后，UserRepository 中的数据完整性约束（用户 ID 唯一、声纹模板与用户关联）SHALL 始终保持有效。
- **错误条件**：当设备存储空间不足时，所有写入操作 SHALL 返回存储不足错误，且不产生部分写入的损坏数据。
