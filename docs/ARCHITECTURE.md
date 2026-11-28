# 系统架构、数据流与持久化规范

本文档详细记录「IT 日语随身卡」的代码组织、MVVM 状态管理、数据模型、本地存储格式、Gemini API 协议及离线双轨机制。

---

## 1. 目录与模块职责总览

源码根路径：`app/src/main/java/com/example/`（注意：`namespace` 固定为 `com.example`，不要迁移包路径）。

```text
app/src/main/
├── AndroidManifest.xml                  # 权限、Activity、开机/定时提醒广播接收器
├── assets/
│   └── offline_it_jp_deck.json          # 内置 20 张精选 IT 日语离线词库（只读）
├── res/
│   ├── drawable/                        # HyperOS 4 图标、空状态插画、通知小图标
│   ├── font/                            # 本地字体：plus_jakarta_sans.ttf, jetbrains_mono.ttf
│   ├── mipmap-*/                        # 自适应启动器图标各分辨率资源
│   └── values/                          # strings.xml, themes.xml
└── java/com/example/
    ├── MainActivity.kt                  # 单 Activity 入口、Edge-to-Edge、主题/状态栏联动、无顶栏 Scaffold、零残影底栏穿透过渡、TTS 生命周期、BackHandler
    ├── model/
    │   └── StudyModels.kt               # 全应用不可变数据模型与枚举（StudyCard, CardQuiz, StudyScenario 等）
    ├── viewmodel/
    │   └── StudyViewModel.kt            # 核心状态容器（StudyUiState + Snackbar SharedFlow），驱动全部业务流
    ├── data/
    │   ├── CardJsonCodec.kt             # StudyCard 与 JSON 的双向编解码及 Gemini 响应容错解析
    │   ├── CardStorage.kt               # 主卡片库持久化（filesDir/study_cards.json 原子写）与导入去重合并
    │   ├── OfflineCardRepository.kt     # AI 通勤缓冲池（filesDir/offline_queue.json）+ 内置 20 张精选库双轨抽卡
    │   ├── SampleTestDataProvider.kt    # 16 张跨 7 日内置测试词卡工厂（与 20 张离线库零重叠）
    │   ├── SettingsStorage.kt           # SharedPreferences 封装（API Key/模型/假名/主题/字号/提醒/种子标记）
    │   ├── GeminiApiClient.kt           # 零三方依赖的 Gemini REST 客户端（生成卡片 & 生成今日小结）
    │   └── NetworkMonitor.kt            # ConnectivityManager 实时网络状态监测（StateFlow<Boolean>）
    ├── tts/
    │   └── JapaneseTtsManager.kt        # 原生 Android TextToSpeech（Locale.JAPAN, 0.95x 语速, 点击切换播停）
    ├── reminder/
    │   ├── DailyReminderScheduler.kt    # AlarmManager 每日定时调度（兼容 Android 12+ 精确/非精确降级）
    │   ├── DailyReminderReceiver.kt     # 定时触发通知并自动续订次日闹钟
    │   ├── BootReminderReceiver.kt      # 开机/改时区/改时间后自动恢复提醒调度
    │   └── ReminderNotificationHelper.kt# 通知渠道创建与发送（含测试通知）
    └── ui/
        ├── theme/
        │   ├── Color.kt                 # Tokyo Tech Stationery 浅色 + Midnight Indigo-Slate 深色色板
        │   ├── Theme.kt                 # ItJapaneseCardsTheme & AppShapes
        │   ├── Type.kt                  # Plus Jakarta Sans + JetBrains Mono 排版体系 & MonoCounterStyle
        │   ├── ScenarioStyle.kt         # 四大 IT 场景语义色彩映射（自动适配深浅色）
        │   └── AppMotion.kt             # 全应用统一流转动画 Token、缓动曲线与 ContentTransform
        ├── screens/
        │   ├── TodayCardsScreen.kt      # 「今日卡片」主屏（悬浮离线条/复习条/悬浮控制条含假名切换/生成面板/骨架屏/Pager/底栏）
        │   ├── HistoryScreen.kt         # 「历史复习」屏（搜索/状态筛选 + 行内假名切换/平滑位移卡片列表/删除确认）
        │   └── SettingsScreen.kt        # 「设置 / 备份」屏（工作台概览/可折叠 API 配置/外观/提醒/离线预缓存/数据备份与示例词库）
        └── components/
            ├── FlashcardView.kt         # 双段式编辑感核心闪卡组件（顶部词条固定区 + 底部滚动区 + 随堂自测）
            ├── SwipeableMarkCard.kt     # 无冲突水平划卡物理包装器（右滑已掌握 / 左滑待复习）
            ├── KanaTogglePill.kt        # 紧凑圆点式全局假名切换胶囊（复用于今日控制条、历史复习条与历史筛选栏）
            ├── SettingsComponents.kt    # 设置页高级感基础原语（微光工作台概览卡、细描边分组卡、内缩分割线、操作行、胶囊分段器）
            ├── WeeklyTrendChart.kt      # 顶栏七日趋势胶囊 + 可展开 7 天折线/达成环 Canvas 图表
            ├── DailySummaryDialog.kt    # 今日小结弹窗（AI 点评 + 离线降级重点清单 + 日语金句朗读）
            └── ShimmerFlashcard.kt      # 生成卡片时的 Shimmer 骨架加载卡片
```

---

## 2. 状态管理与单向数据流（MVVM）

- **单一真相源**：`StudyViewModel` 继承自 `AndroidViewModel`，对外暴露两个流：
  - `uiState: StateFlow<StudyUiState>`：在 `MainActivity` 使用 `collectAsStateWithLifecycle()` 收集并向下透传。
  - `snackbarEvents: SharedFlow<SnackbarNotification>`：一次性提示事件（支持删除卡片后的「撤销」动作回调 `restoreDeletedCard`）。
- **核心派生计算属性**（定义在 `StudyUiState` 内部）：
  - `todayCards`：筛选 `createdDate == todayDate` 的卡片。
  - `reviewingHistoryCard`：通过 `reviewingHistoryCardId` 定位当前在今日页「历史复习模式」中展示的历史卡片（不修改其原始时间戳或排序）。
  - `lastSevenDaysStats`、`weeklyMasteredCount`、`weeklyStreakDays`：动态按本地日历近 7 天聚合，驱动 `WeeklyTrendChart`。
  - `filteredHistoryCards`：综合 `historyFilter`（全部/待复习/已掌握）与 `historySearchQuery`（匹配词条、假名、中文释义、逻辑剖析、例句、分类）实时过滤。
- **返回键行为**：`MainActivity` 中的 `BackHandler` 统一处理非导航库状态回退：若处于历史卡片复习模式，先退出复习返回今日卡片；若位于「历史复习」或「设置」Tab，先回到「今日卡片」。

---

## 3. 核心数据模型（`StudyModels.kt`）

### `StudyCard` & `CardQuiz`

```kotlin
data class StudyCard(
    val id: String,               // UUID 或固定测试前缀 ID
    val createdDate: String,      // "yyyy-MM-dd" 本地日期字符串
    val createdAtMillis: Long,    // 创建时间戳（用于倒序排列）
    val category: String,         // 场景标签，如 "仕様書読解"、"コードコメント"、"障害報告"、"Teams 仕様確認"
    val targetTerm: String,       // 日语核心词条（去重主键之一，会做 trim + 折叠空白 + lowercase 归一化）
    val kanaReading: String,      // 纯假名读音
    val meaningCn: String,        // 中文职场释义
    val exampleSentence: String,  // 现场例句（渲染时自动高亮 targetTerm）
    val exampleKana: String,      // 例句假名读音
    val exampleTranslation: String, // 例句中文翻译
    val logicBreakdown: String,   // 逻辑边界与易错剖析
    val quiz: CardQuiz,           // 随堂三选一自测（question, options[3], correctIndex 0..2, explanation）
    val isMastered: Boolean = false,
)
```

> **向后兼容原则**：未来若扩展 `StudyCard` 字段（如 SRS 复习时间、笔记等），必须提供默认值并在 `CardJsonCodec` 中使用 `optString` / `optInt` / `optLong` 容错读取，保证旧版备份 JSON 可无损导入。

### 支持的模型与场景

- `GeminiModelOptions.DEFAULT_MODEL = "gemini-3.5-flash-lite"`
- `GeminiModelOptions.supportedModels`：`gemini-3.5-flash-lite`、`gemini-3.8-flash`、`gemini-3.6-flash`、`gemini-4-hydrogen`
- `GeminiModelOptions.batchCounts`：`listOf(1, 3, 5)`
- `StudyScenario`：`MIXED`、`SPEC_READING`、`CODE_COMMENT`、`INCIDENT_REPORT`、`TEAMS_CONFIRM`

---

## 4. 本地持久化与文件清单

### 文件持久化（`context.filesDir`）

| 文件名 | 管理类 | 写入策略 | 用途 |
| --- | --- | --- | --- |
| `study_cards.json` | `CardStorage` | `Mutex` 互斥锁 + `.tmp` 临时文件原子替换 | 全部已学习/已载入的主卡片库（按 `createdAtMillis` 倒序） |
| `offline_queue.json` | `OfflineCardRepository` | `Mutex` 互斥锁 + `.tmp` 临时文件原子替换 | AI 通勤预缓存缓冲池（联网时在设置页预拉取，离线时优先消费） |

### 只读内置资源 & 测试数据

| 来源 | 张数 | 说明 |
| --- | --- | --- |
| `assets/offline_it_jp_deck.json` | 20 张 | 内置精选 IT 日语离线库，按场景标签与未学词条过滤抽取 |
| `SampleTestDataProvider.kt` | 16 张 | 跨近 7 日分布（今日 5 张 + 过去 6 天 11 张，含已掌握与待复习），与 20 张精选库**零词条重叠**；首次启动通过 `demo_data_seeded_v1` 自动静默注入一次 |

### `SharedPreferences` 键清单（文件名：`it_jp_cards_prefs`）

| Key | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `gemini_api_key` | String | `""` | 用户自行配置的 Gemini API Key |
| `gemini_model_name` | String | `gemini-3.5-flash-lite` | 当前所选 Gemini 模型 |
| `show_kana` | Boolean | `true` | 全局假名显示开关 |
| `daily_batch_count` | Int | `3` | 单次生成/抽取张数（1 / 3 / 5） |
| `selected_scenario` | String | `MIXED` | 当前训练场景枚举名 |
| `daily_reminder_enabled` | Boolean | `false` | 每日学习提醒开关 |
| `daily_reminder_hour` | Int | `20` | 提醒小时（0..23） |
| `daily_reminder_minute` | Int | `0` | 提醒分钟（0..59） |
| `app_theme_mode` | String | `SYSTEM` | 主题模式（SYSTEM / LIGHT / DARK） |
| `reading_font_scale` | String | `STANDARD` | 阅读字号（STANDARD 1.0x / LARGE 1.16x） |
| `demo_data_seeded_v1` | Boolean | `false` | 首次启动测试数据是否已注入标记 |

---

## 5. Gemini API 集成与双轨离线流转

### Gemini REST 调用（`GeminiApiClient.kt`）

- 端点：`https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={apiKey}`
- 超时：连接 20s / 读取 60s。
- **结构化输出保证**：均设置 `generationConfig.responseMimeType = "application/json"` 及严格 `responseSchema`，并在解析层额外兼容 Markdown 代码块包裹剥离。
- **自动避重**：每次生成或预缓存时，提取最近 30 个词条传入 Prompt 避重名单。
- **今日小结缓存指纹**：`StudyViewModel.buildSummaryFingerprint(todayCards)` 基于 `"${card.id}:${card.isMastered}"` 拼接；若今日卡片列表与掌握状态未变化，再次打开弹窗直接复用缓存，不重复消耗 API；若处于离线模式，则自动降级展示本地重点词条清单。

### 双轨离线抽卡优先级（`OfflineCardRepository.drawOfflineCards`）

1. **Pass 1**：从 `offline_queue.json`（AI 通勤缓冲池）中抽取匹配当前 `StudyScenario` 且未学过的卡片。
2. **Pass 2**：若张数仍不足，从缓冲池中抽取任意未学卡片补足。
3. **Pass 3**：若仍不足，从内置 `assets/offline_it_jp_deck.json` 中先按场景随机抽取、再任意未学随机补足。
4. 所有抽出的卡片均重新赋予 `UUID`、`createdDate = todayDate`、递增的 `createdAtMillis` 与 `isMastered = false`，并同步写回剩余缓冲池与主卡片库。

---

## 6. 权限与系统集成（`AndroidManifest.xml`）

- `INTERNET` / `ACCESS_NETWORK_STATE`：安装时普通权限，用于 Gemini API 请求与 `NetworkMonitor`。
- `POST_NOTIFICATIONS`：Android 13+ 运行时权限，在 `SettingsScreen` 开启每日提醒或发送测试通知时动态申请。
- `RECEIVE_BOOT_COMPLETED`：配合 `BootReminderReceiver` 在设备重启、修改时间或时区后重新调度每日学习提醒。
- `<queries>` 声明 `android.intent.action.TTS_SERVICE`：确保 Android 11+ 包可见性下可正常初始化系统日语 TTS 引擎。
