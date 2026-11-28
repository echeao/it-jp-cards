# 系统架构、数据流与持久化规范

本文档详细记录「IT 日语随身卡」的代码组织、MVVM 状态管理、数据模型、本地存储格式、Gemini API 协议及离线双轨机制。

---

## 1. 目录与模块职责总览

源码根路径：`app/src/main/java/com/example/`（注意：`namespace` 固定为 `com.example`，不要迁移包路径）。

```text
app/src/main/
├── AndroidManifest.xml                  # 权限、Activity、开机/定时提醒广播接收器
├── assets/
│   ├── offline_it_jp_deck.json                 # 内置 20 张基础精选 IT 日语离线词库（只读）
│   ├── decks/
│   │   ├── core_it_jp_expansion_40.json        # 内置 40 张核心扩充词库
│   │   └── it_jp_master_expansion_489.json     # 内置 489 张精校 IT 职场扩充词库（自动发现合并，合计 549 张内置）
│   └── audio/                                  # 方案 1 已全量打包的 1,123 条离线真人音频 `b_<32位SHA256>.m4a`（ja-JP-NanamiNeural, 12.68 MB）
├── res/
│   ├── drawable/                        # HyperOS 4 图标、空状态插画、通知小图标
│   ├── font/                            # 本地字体：plus_jakarta_sans.ttf, jetbrains_mono.ttf
│   ├── mipmap-*/                        # 自适应启动器图标各分辨率资源
│   ├── values/                          # strings.xml, themes.xml
│   └── xml/                             # backup_rules.xml & data_extraction_rules.xml（备份主卡片库并严格排除敏感密钥）
└── java/com/example/
    ├── MainActivity.kt                  # 单 Activity 入口、Edge-to-Edge、主题/状态栏联动、无顶栏 Scaffold、零残影底栏穿透过渡、TTS 生命周期、BackHandler
    ├── model/
    │   └── StudyModels.kt               # 全应用不可变数据模型与枚举（StudyCard, CardQuiz, StudyScenario 等）
    ├── viewmodel/
    │   ├── StudyViewModel.kt            # 核心状态容器（cardPersistMutex 原子合并落盘 + Snackbar SharedFlow），驱动全部业务流
    │   ├── StudyUiState.kt              # 不可变状态定义与 7 桶键值校验衍生缓存 StudyDerivedMemo
    │   └── StudyCardOperations.kt       # 卡片合并去重、搜索筛选、收藏专注复习快照与 7 日趋势纯函数
    ├── data/
    │   ├── CardJsonCodec.kt             # StudyCard 与 JSON 的双向编解码及 Gemini 响应容错解析
    │   ├── CardStorage.kt               # 主卡片库持久化（filesDir/study_cards.json 原子写）与导入去重合并
    │   ├── OfflineCardRepository.kt     # 三层离线词库引擎：AI 缓冲池（offline_queue.json）→ 自建离线词库（custom_offline_deck.json）→ 内置 549 张词库（assets/ 自动发现）
    │   ├── SampleTestDataProvider.kt    # 16 张跨 7 日内置测试词卡工厂（首次启动静默注入一次，抽取离线库时自动按词条去重）
    │   ├── SettingsStorage.kt           # SharedPreferences 封装（API Key/模型/假名/主题/字号/提醒/种子标记）
    │   ├── GeminiApiClient.kt           # 零三方依赖的 Gemini REST 客户端（随机出题制卡、粘贴原文精解制卡 & 生成今日小结）
    │   └── NetworkMonitor.kt            # ConnectivityManager 实时网络状态监测（StateFlow<Boolean>）
    ├── tts/
    │   ├── CloudJapaneseTtsClient.kt    # 内置离线音频资产 O(1) 索引（含 CompletableDeferred 冷启动同步）+ Gemini 大模型真人 WAV 永久离线缓存 + Google 免 Key 实时流
    │   ├── JapaneseTtsManager.kt        # 五级混合日语播报引擎（APK 内置离线语音包 → 大模型离线缓存 → Gemini 真人语音 → Google 免 Key 实时流 → 本机系统 TTS），无本机日语包时自动将 SYSTEM_ONLY 回退至云端管线，支持 MediaPlayer 原生变速与 AudioFocus 闪避
    │   └── SystemVoiceSelector.kt       # 本机系统日语音色发现、打分优选、韵律停顿预处理与结构化状态模型 TtsEngineStatus（含 isSystemJapaneseAvailable、fallbackEngineBadge、lastPlayedSourceLabel）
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
        │   ├── TodayCardsScreen.kt      # 「今日卡片」主屏（悬浮离线条/复习条/悬浮控制条含假名切换/骨架屏/Pager/底栏）
        │   ├── TodayGeneratorPanel.kt   # 今日页双模式抽卡与「粘贴原文精解」折叠面板（含查词库快捷入口）
        │   ├── FavoritesScreen.kt       # 「收藏夹」屏（微光概览头/搜索与状态筛选/星标词卡列表）
        │   ├── FavoritesReviewView.kt   # 收藏夹内置 HorizontalPager + SwipeableMarkCard 专注复习模式
        │   ├── HistoryScreen.kt         # 「历史复习」屏（搜索/状态筛选 + 行内假名切换/搜全库入口/星标与删除/平滑位移卡片列表）
        │   ├── DeckBrowserScreen.kt     # 全屏二级页「词库总览与检索」（搜索筛选栏/跨源列表/单卡完整预览与加入今日）
        │   ├── DeckBrowserItems.kt      # 词库浏览器概览卡、词条列表项、空态（含直达 AI 精解）与来源徽标原语
        │   ├── SettingsScreen.kt        # 「设置 / 备份」主屏编排（SAF/通知权限启动器、状态协调与分组装配）
        │   ├── SettingsTtsAndApiSections.kt      # 设置页：可折叠 Gemini API 配置、主题与字号、神经网络/混合 TTS 分组
        │   └── SettingsDataAndReminderSections.kt# 设置页：每日学习提醒与选时弹窗、离线词库库存与导入、JSON 备份与危险操作弹窗宿主
        └── components/
            ├── FlashcardView.kt         # 双段式编辑感核心闪卡容器（顶部词条固定区 + 底部 weight(1f) 独立滚动区）
            ├── FlashcardSections.kt     # 闪卡子区块（顶部词条区、职场例句、逻辑易错剖析、随堂三选一自测、底部掌握操作）
            ├── SwipeableMarkCard.kt     # 无冲突水平划卡物理包装器（右滑已掌握 / 左滑待复习）
            ├── KanaTogglePill.kt        # 紧凑圆点式全局假名切换胶囊（复用于今日控制条、历史复习条与历史筛选栏）
            ├── SettingsComponents.kt    # 设置页高级感基础原语（微光工作台概览卡、细描边分组卡、内缩分割线、操作行、胶囊分段器）
            ├── DangerousActionDialog.kt # 统一危险操作弹窗确认方案（CAUTION / CRITICAL 两级风险、影响范围清单与高危二次勾选确认）
            ├── WeeklyTrendChart.kt      # 顶栏七日趋势胶囊 + 可展开 7 天折线/达成环 Canvas 图表
            ├── DailySummaryDialog.kt    # 今日小结弹窗（AI 点评 + 离线降级重点清单 + 日语金句朗读）
            └── ShimmerFlashcard.kt      # 生成卡片时的 Shimmer 骨架加载卡片

scripts/
├── generate_offline_deck.py             # 零三方依赖 Python 3 批量造库与 JSON 校验脚本（12 主题、支持 500+ 词卡、断点续跑与自动去重）
└── generate_bundled_audio.py            # 自动化离线真人语音包批量生成与 ffmpeg 28kbps .m4a 压制脚本（覆盖 1,123 条，支持 Gemini TTS 与 Edge Neural TTS，断点续跑）
```

---

## 2. 状态管理与单向数据流（MVVM）

- **单一真相源**：`StudyViewModel` 继承自 `AndroidViewModel`，对外暴露两个流：
  - `uiState: StateFlow<StudyUiState>`：在 `MainActivity` 使用 `collectAsStateWithLifecycle()` 收集并向下透传。
  - `snackbarEvents: SharedFlow<SnackbarNotification>`：一次性提示事件（支持删除卡片后的「撤销」回调 `restoreDeletedCard` 与在收藏列表中取消收藏后的「撤销」回调 `restoreFavorite`）。
- **并发持久化一致性**：所有会修改 `allCards` 的异步操作（冷启动、AI 制卡、粘贴原文精解、离线抽卡、词库加今日、JSON 导入、示例载入、清空全部）均在 `cardPersistMutex.withLock` 内先执行原子 `updateStateAndGet` 合并，再调用 `cardStorage.saveAllCards(committed.allCards)` 落盘，彻底杜绝异步写入期间用户并发收藏/掌握操作被旧快照覆盖。
- **核心派生计算与分桶缓存（`StudyUiState.kt` & `StudyDerivedMemo`）**：
  - `StudyUiState` 通过 7 桶不可变缓存（`TodayBucket`、`HistoryBucket`、`FavoritesBucket`、`FilteredFavoritesBucket`、`FavoriteReviewBucket`、`DeckTotalsBucket`、`FilteredDeckBucket`）按输入对象引用（`===`）与筛选值精确校验；无关字段（如粘贴文本框、趋势展开开关）变更时直接复用既有 `List` 引用，零重复过滤。
  - `todayCards`：筛选 `createdDate == todayDate` 的卡片。
  - `reviewingHistoryCard`：通过 `reviewingHistoryCardId` 定位当前在今日页「历史复习模式」中展示的历史卡片（不修改其原始时间戳或排序）。
  - `favoriteCards`、`filteredFavoriteCards`、`activeFavoriteReviewCards`、`isReviewingFavorites`：筛选 `isFavorite == true` 的收藏词卡，支持搜索/状态过滤以及以 ID 快照驱动的收藏夹专享复习队列（复习途中切换收藏/掌握状态不会导致 Pager 异常跳页）。
  - `totalOfflineAvailableCount`：聚合 `prefetchQueueCount + availableCustomDeckCount + availableBuiltInCount`，实时反映当前可直接离线抽取的未学词卡总余量（同步展示于设置页工作台概览卡「离线待学」与今日页抽卡面板）。
  - `pasteSourceText`、`autoFavoritePastedCards`：驱动今日页「粘贴原文精解」模式输入与入库自动标星收藏开关（默认开启）。
  - `lastSevenDaysStats`、`weeklyMasteredCount`、`weeklyStreakDays`：动态按本地日历近 7 天聚合，驱动 `WeeklyTrendChart`。
  - `filteredHistoryCards`：综合 `historyFilter`（全部/待复习/已掌握）与 `historySearchQuery`（匹配词条、假名、中文释义、逻辑剖析、例句、分类）实时过滤。
  - `deckCatalogEntries`、`filteredDeckEntries`、`previewingDeckEntry`：聚合「自建导入库 → AI 缓冲池 → 内置 549 词库 → 自主入库」四源去重目录，支持按来源/学习状态/场景与关键词即时过滤、单卡完整预览、一键加入今日学习/收藏及查无结果带入今日页「粘贴原文精解」（通过 `pasteModeRequestVersion` 自动切至精解模式）。
- **返回键行为**：`MainActivity` 中的 `BackHandler` 统一处理全应用状态回退优先级：若「词库浏览器」处于单卡预览模式先退回词库列表 → 若「词库浏览器」打开则关闭回主视图 → 若处于「收藏夹」专享复习模式先退回收藏列表 → 若处于「今日卡片」历史单卡复习模式先退回今日卡片 → 若位于非「今日卡片」Tab 先回到「今日卡片」。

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
    val isFavorite: Boolean = false, // 是否已加入收藏夹（JSON 键 is_favorite，旧备份默认 false）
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
| `custom_offline_deck.json` | `OfflineCardRepository` | `Mutex` 互斥锁 + `.tmp` 临时文件原子替换 | 用户导入的自建 500+ 离线词库池（与已学主库隔离，不污染历史复习与 7 日趋势图，仅在抽卡时逐批出库并去重） |
| `tts_audio_cache/` | `CloudJapaneseTtsClient` | 按 SHA-256 哈希命名 + `.tmp` 原子替换 | **仅缓存** Gemini 大模型真人日语 WAV 音频（`gm_*.wav`），供永久离线回放；免 Token/免 Key 的 Google 云端语音仅经 `cacheDir/tts_ephemeral_stream/` 临时播放并在结束/停止时即刻删除，绝不落盘缓存 |

### 只读内置资源 & 测试数据

| 来源 | 张数 | 说明 |
| --- | --- | --- |
| `assets/offline_it_jp_deck.json` + `assets/decks/*.json` | 549 张（20 + 40 + 489） | 内置精选 IT 日语离线库，`OfflineCardRepository.loadBuiltInDeck()` 自动扫描合并 `assets/decks/` 下全部 JSON 并按归一化 `targetTerm` 去重 |
| `assets/audio/b_<32hex>.{m4a,ogg,mp3,wav}` | 全量 1,123 条（12.68 MB） | 方案 1 已全量打包的 `ja-JP-NanamiNeural` 28 kbps `.m4a` 离线真人音频目录；`CloudJapaneseTtsClient` 初始化时在 IO 线程一次性索引并通过 `awaitInitialized()` 对冷启动首播同步，按 `SHA-256("bundled|" + preprocessForNaturalProsody(text))` 前 16 字节十六进制匹配，由 `JapaneseTtsManager` 通过 `AssetFileDescriptor` 零延迟优先播放 |
| `SampleTestDataProvider.kt` | 16 张 | 跨近 7 日分布（今日 5 张 + 过去 6 天 11 张，含已掌握与待复习）；首次启动通过 `demo_data_seeded_v1` 自动静默注入一次，离线抽卡时自动按归一化词条避重 |

### `SharedPreferences` 键清单（默认文件：`it_jp_cards_prefs` / 敏感隔离文件：`it_jp_cards_secrets`）

| 所属文件 | Key | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `it_jp_cards_secrets` | `gemini_api_key` | String | `""` | 用户自行配置的 Gemini API Key（旧版自动从 `it_jp_cards_prefs` 无感迁移；已在 `backup_rules.xml` 与 `data_extraction_rules.xml` 显式排除云备份和设备迁移，同时两份规则均保留 `study_cards.json` 备份包含） |
| `it_jp_cards_prefs` | `gemini_model_name` | String | `gemini-3.5-flash-lite` | 当前所选 Gemini 模型 |
| `it_jp_cards_prefs` | `show_kana` | Boolean | `true` | 全局假名显示开关 |
| `it_jp_cards_prefs` | `daily_batch_count` | Int | `3` | 单次生成/抽取张数（1 / 3 / 5） |
| `it_jp_cards_prefs` | `selected_scenario` | String | `MIXED` | 当前训练场景枚举名 |
| `it_jp_cards_prefs` | `daily_reminder_enabled` | Boolean | `false` | 每日学习提醒开关 |
| `it_jp_cards_prefs` | `daily_reminder_hour` | Int | `20` | 提醒小时（0..23） |
| `it_jp_cards_prefs` | `daily_reminder_minute` | Int | `0` | 提醒分钟（0..59） |
| `it_jp_cards_prefs` | `app_theme_mode` | String | `SYSTEM` | 主题模式（SYSTEM / LIGHT / DARK） |
| `it_jp_cards_prefs` | `reading_font_scale` | String | `STANDARD` | 阅读字号（STANDARD 1.0x / LARGE 1.16x） |
| `it_jp_cards_prefs` | `tts_speech_speed` | String | `NATURAL` | 日语朗读语速档位（SLOW 0.78× / NATURAL 0.92× / NATIVE 1.05×） |
| `it_jp_cards_prefs` | `tts_preferred_voice_id` | String | `""` | 手动指定的本机系统日语音色 ID（为空表示自动优选最自然高清音色） |
| `it_jp_cards_prefs` | `tts_playback_mode` | String | `AUTO` | 日语语音引擎方案（AUTO AI 真人优先 / CLOUD_FREE 免 Key 云端 / SYSTEM_ONLY 仅本机引擎） |
| `it_jp_cards_prefs` | `gemini_tts_voice` | String | `KORE` | Gemini 原生真人日语音色（KORE / AOEDE / ZEPHYR / PUCK / CHARON） |
| `it_jp_cards_prefs` | `demo_data_seeded_v1` | Boolean | `false` | 首次启动测试数据是否已注入标记 |

---

## 5. Gemini API 集成与三层离线优先流转

### Gemini REST 调用（`GeminiApiClient.kt`）

- 端点：`https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`（通过请求头 `x-goog-api-key` 传递 API Key，不拼接在 URL Query 中）。
- 超时：连接 20s / 读取 60s（统一经由 `executeGenerateContent()` 执行与错误映射）。
- **结构化输出保证**：随机出题（`generateCards`）与粘贴原文精解（`generateCardsFromSourceText`）共用 `buildCardsResponseSchema()`，均设置 `generationConfig.responseMimeType = "application/json"` 及严格 `responseSchema`，并在解析层额外兼容 Markdown 代码块包裹剥离。
- **粘贴原文精准解析（`generateCardsFromSourceText`）**：使用较低温度（`0.45`）确保忠实还原用户粘贴的真实式样书/PR/障害报告/Teams 聊天或单个生词，按设定张数（1/3/5）提炼核心词条、读音、工程语境例句、逻辑易错剖析与随堂自测，生成后直接并入主卡片库 `study_cards.json`（若勾选「自动加入收藏夹」，入库时直接标记 `isFavorite = true`）。
- **自动避重**：每次随机生成、原文精解或预缓存时，提取最近已学词条传入 Prompt 避重名单。
- **今日小结缓存指纹**：`StudyViewModel.buildSummaryFingerprint(todayCards)` 基于 `"${card.id}:${card.isMastered}"` 拼接；若今日卡片列表与掌握状态未变化，再次打开弹窗直接复用缓存，不重复消耗 API；若处于离线模式，则自动降级展示本地重点词条清单。

### 三层离线优先抽卡优先级（`OfflineCardRepository.drawOfflineCards`）

日常抽卡默认优先走离线词库（零等待、零 API 消耗）：

1. **Pass 1 & 2（AI 通勤缓冲池）**：优先从 `offline_queue.json` 抽取匹配当前 `StudyScenario` 且未学过的卡片，不足再抽取缓冲池中任意未学卡片。
2. **Pass 3（自建 500+ 离线词库）**：若张数仍不足，从用户导入的 `custom_offline_deck.json` 中先按场景随机抽取未学卡片，再从剩余未学卡片中随机补足。
3. **Pass 4（内置 549 张精选库）**：若仍不足，从 `assets/offline_it_jp_deck.json` + `assets/decks/*.json` 中先按场景随机抽取、再任意未学随机补足。
4. 所有抽出的卡片均重新赋予 `UUID`、`createdDate = todayDate`、递增的 `createdAtMillis` 与 `isMastered = false` / `isFavorite = false`，并同步写回剩余缓冲池与主卡片库 `study_cards.json`。

---

## 6. 权限与系统集成（`AndroidManifest.xml`）

- `INTERNET` / `ACCESS_NETWORK_STATE`：安装时普通权限，用于 Gemini API 请求与 `NetworkMonitor`。
- `POST_NOTIFICATIONS`：Android 13+ 运行时权限，在 `SettingsScreen` 开启每日提醒或发送测试通知时动态申请。
- `RECEIVE_BOOT_COMPLETED`：配合 `BootReminderReceiver` 在设备重启、修改时间或时区后重新调度每日学习提醒。
- `<queries>` 声明 `android.intent.action.TTS_SERVICE` 与 `<package android:name="com.google.android.tts" />`：确保 Android 11+ 包可见性下可优先检测并绑定 Google 语音服务原生高清日语引擎。
