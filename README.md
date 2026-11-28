# IT 日语随身卡（IT JP Cards）

> 面向在日软件工程师的轻量级、离线优先（Local-First）IT 职场日语随身闪卡 Android 应用。  
> 以「**Tokyo Tech Stationery（东京科技文具风）× HyperOS 4**」克制精致的视觉语言，将每天通勤的 3 分钟碎片时间转化为高信噪比的实战日语积累。

![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--36)-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Design](https://img.shields.io/badge/Design-Material%203%20%C2%B7%20Edge--to--Edge-1E3A8A)
![Architecture](https://img.shields.io/badge/Data-Local--First%20%C2%B7%20BYOK%20Gemini%20API-0F766E)

---

## 核心特性

### 1. AI 结构化制卡 & 今日小结（BYOK）
- **四大真实 IT 职场场景**：支持「仕様書読解」「コードコメント・設計書」「障害報告・原因分析」「Teams 仕様確認」以及「综合混合」模式。
- **高信噪比卡片结构**：基于 Gemini REST API + 严格 `responseSchema` 结构化生成——包含核心词条、纯假名读音、中文职场释义、目标词高亮现场例句、逻辑边界与易错剖析，以及随堂三选一自测题。
- **智能避重 & 今日小结**：制卡时自动携带近 30 条词条避重；支持一键生成「AI 今日小结」（基于卡片状态指纹缓存，离线自动降级为本地重点清单），附带日语激励金句朗读。

### 2. 双轨离线通勤模式
- **实时网络感知**：断网自动展示顶部悬浮离线状态条，学习体验零中断。
- **AI 通勤缓冲池 + 内置精选库**：有网时可在设置页预先缓存 AI 卡片存入本地缓冲池；地铁断网时优先秒级抽取缓冲池卡片，不足时自动从内置 **20 张精选 IT 日语词库** 无缝补齐。
- **零门槛开箱体验**：首次安装自动静默注入 **16 张跨 7 日示例词卡**（与内置离线库零重叠），无需 API Key 即可完整体验刷卡、自测、朗读与趋势图。

### 3. 沉浸式大视口闪卡与物理手势
- **去全局顶栏大视口**：移除常驻顶部标题栏，释放约 `64dp` 核心可视高度；紧凑圆点式「假名开关」按场景就近融入今日悬浮控制条、历史复习条与历史筛选栏。
- **双段式编辑感闪卡**：顶部词条固定区 + 底部 `weight(1f)` 独立滚动区，小屏不裁切例句与自测；自动适配紧凑高度并提供「下滑查看自测」快捷跳转胶囊。
- **划卡 / 滑页双模式**：支持一键切换「左右划卡快速标记」（右滑已掌握 / 左滑待复习，含物理倾角、动态底色与震动反馈）与「自由滑页模式」。
- **原生语音与自测闭环**：集成 Android 原生 `TextToSpeech`（`Locale.JAPAN`，0.95x 清晰语速），支持词条/例句/金句点播；随堂三选一答对自动标记掌握。

### 4. 历史复习、节律提醒与数据自主掌控
- **多维检索与原位复习**：支持按词条/假名/释义/解析关键词实时搜索、状态筛选（全部 / 待复习 / 已掌握）、原位复习模式与删除后 Snackbar 撤销。
- **可视化成长与提醒**：折叠式 7 日学习趋势折线与达成环图表；支持 `AlarmManager` 每日定时学习提醒（含重启自动恢复与测试通知）。
- **本地 JSON 备份与恢复**：通过系统 SAF 文件选择器一键导出 `.json` 备份；导入时按 ID 与归一化词条智能去重合并，绝不覆盖已有学习进度。
- **高级感阅读与设置体验**：内置「和纸浅色 / 午夜深蓝 / 跟随系统」三态主题与「标准 / 大字（1.16×）」模式；设置页采用微光工作台概览卡 + 细描边分组列表 + 可折叠 API 配置表单。

---

## 快速开始

### 环境要求
- **Android Studio**（建议 Ladybug / Meerkat 或更新版本）
- **JDK 11+**
- **Android SDK**：`compileSdk = 36` · `targetSdk = 36` · `minSdk = 24`

### 获取并运行项目

```bash
git clone <你的远程仓库地址>
cd it-jp-cards-android
```

1. **Android Studio 运行**：直接以 Android Studio 打开项目根目录，等待 Gradle 同步完成后点击 **Run** 安装至真机或模拟器。
2. **命令行构建与测试**：
   - 本地标准环境（若包含 Wrapper）：`./gradlew :app:assembleDebug` / `./gradlew :app:testDebugUnitTest`
   - 已预装全局 Gradle 环境：`gradle :app:assembleDebug` / `gradle :app:testDebugUnitTest`

### 配置 Gemini API Key（可选，零 Key 也可体验离线与示例库）
1. 前往 [Google AI Studio](https://aistudio.google.com/) 创建免费或付费 Gemini API Key。
2. 打开 App 底部 **「设置 / 备份」** Tab，展开 **「Gemini API 与模型」**，粘贴 API Key 并选择模型后点击 **「保存配置」**。
3. API Key **仅保存在本机应用私有 `SharedPreferences` 中**，由客户端直连 Google Gemini REST API，不经任何第三方服务器，也不会提交到代码仓库。

---

## 技术栈与架构原则

本项目刻意保持 **极致轻量与零重型三方依赖**，确保体积小、启动快、维护简单：

| 维度 | 选型与实现 |
| --- | --- |
| **UI 框架** | Kotlin + Jetpack Compose + Material Design 3（Edge-to-Edge） |
| **架构模式** | 单 Activity + MVVM（`StudyViewModel` + `StateFlow` / `SharedFlow`） |
| **视觉与动效** | 本地捆绑 `Plus Jakarta Sans` & `JetBrains Mono` 字体；`AppMotion` 统一顺序穿透淡变（Fade-Through，零残影）与弹簧曲线 |
| **网络请求** | 标准库 `HttpURLConnection` + `org.json` 直连 Gemini REST API（零 Retrofit / OkHttp） |
| **本地持久化** | `filesDir` 原子化 JSON 文件（`Mutex` + `.tmp` 替换）+ `SharedPreferences`（零 Room / Hilt / Firebase） |
| **语音与提醒** | 原生 Android `TextToSpeech` + `AlarmManager` + `ConnectivityManager` |

---

## 项目目录结构

```text
.
├── AGENTS.md                            # AI 协作规则与变更后自动同步文档规范
├── HANDOVER.md                          # 项目交接总览、核心红线、迭代日志与 Roadmap
├── docs/
│   ├── ARCHITECTURE.md                  # 系统架构、数据模型、持久化与双轨离线流转
│   ├── DESIGN_AND_MOTION_SYSTEM.md      # 视觉设计语言、布局规范与 AppMotion 动效手册
│   └── DEVELOPMENT_AND_TESTING.md       # 构建/测试命令、扩展指南与全项目 testTag 速查表
└── app/src/main/
    ├── assets/offline_it_jp_deck.json   # 内置 20 张精选 IT 日语离线词库
    ├── res/font/                        # 本地字体：Plus Jakarta Sans & JetBrains Mono
    └── java/com/example/
        ├── MainActivity.kt              # 入口、Edge-to-Edge、主题联动、无顶栏 Scaffold、底栏零残影切换
        ├── model/                       # StudyCard、CardQuiz、StudyScenario 等不可变模型
        ├── viewmodel/                   # StudyViewModel 与 StudyUiState
        ├── data/                        # GeminiApiClient、CardStorage、OfflineCardRepository、NetworkMonitor 等
        ├── tts/                         # JapaneseTtsManager 原生语音封装
        ├── reminder/                    # 每日提醒调度、广播接收与通知渠道
        └── ui/
            ├── theme/                   # Color、Theme、Type、ScenarioStyle、AppMotion
            ├── screens/                 # TodayCardsScreen、HistoryScreen、SettingsScreen
            └── components/              # FlashcardView、SwipeableMarkCard、KanaTogglePill、SettingsComponents 等
```

---

## 文档导航（开发者 / 新 AI 接手必读）

| 文档 | 说明 |
| --- | --- |
| [`AGENTS.md`](AGENTS.md) | **AI 协作强制规范**：会话启动必读清单、核心红线与每次代码修改后自动同步文档的闭环流程 |
| [`HANDOVER.md`](HANDOVER.md) | **项目交接总览**：一键接手提示词、已完成迭代时间线与后续演进 Roadmap |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | **系统架构手册**：模块职责、MVVM 状态流、JSON/SharedPreferences 清单与双轨离线逻辑 |
| [`docs/DESIGN_AND_MOTION_SYSTEM.md`](docs/DESIGN_AND_MOTION_SYSTEM.md) | **视觉与动效手册**：Tokyo Tech Stationery × HyperOS 4 美学规范、布局约束与 `AppMotion` 参数 |
| [`docs/DEVELOPMENT_AND_TESTING.md`](docs/DEVELOPMENT_AND_TESTING.md) | **开发与测试手册**：Gradle 命令、常见功能扩展路径、全项目 `testTag` 索引与排查指南 |

---

## 隐私与安全声明

- **完全本地优先**：所有卡片记录、掌握进度、提醒配置与 API Key 均存储在用户设备本地，无账号体系、无云端追踪。
- **安全边界**：`.gitignore` 已屏蔽 `.env`、`local.properties`、`debug.keystore`、`*.apk` 与构建缓存，防止敏感密钥与二进制产物误提交至远程仓库。
