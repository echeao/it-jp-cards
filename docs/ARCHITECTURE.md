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
│   ├── drawable/                        # HyperOS 4 图标、空状态插画、通知小图标、桌面小组件浅/深色背景与进度条 Drawable
│   ├── font/                            # 本地字体：plus_jakarta_sans.ttf, jetbrains_mono.ttf
│   ├── layout/                          # widget_daily_study.xml（零依赖原生桌面小组件 RemoteViews 布局）
│   ├── mipmap-*/                        # 自适应启动器图标各分辨率资源
│   ├── values/ & values-night/          # strings.xml, themes.xml, colors.xml（含桌面小组件日/夜配色）
│   └── xml/                             # backup_rules.xml, data_extraction_rules.xml, daily_study_widget_info.xml
└── java/com/example/
    ├── MainActivity.kt                  # 单 Activity 入口（singleTop，支持桌面小组件深链 EXTRA_WIDGET_CARD_ID）、Edge-to-Edge、主题/状态栏联动、无顶栏 Scaffold + 顶层 StationeryToastHost 悬浮提示、零残影底栏穿透过渡、TTS 生命周期、BackHandler
    ├── model/
    │   └── StudyModels.kt               # 全应用不可变数据模型与枚举（StudyCard 含 SRS 与个人备注、HistoryFilter 含 DUE/MISTAKES、GeminiModelOptions 官方预设与自定义清洗）
    ├── viewmodel/
    │   ├── StudyViewModel.kt            # 核心状态容器（cardPersistMutex 原子合并落盘 + 桌面小组件同步刷新 + Snackbar SharedFlow），驱动全部业务流
    │   ├── StudyUiState.kt              # 不可变状态定义与 8 桶键值校验衍生缓存 StudyDerivedMemo（含 HistoryDueReviewBucket）
    │   └── StudyCardOperations.kt       # SRS 排期计算、到期/错题/场景多维过滤、卡片合并去重、专注复习快照与 7 日趋势纯函数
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
    ├── widget/
    │   └── DailyStudyWidgetProvider.kt  # 零依赖原生桌面小组件（今日进度 + 到期角标 + 精选一词 + 「换一词」广播轮播 + 点击深链直达 MainActivity）
    └── ui/
        ├── theme/
        │   ├── Color.kt                 # Tokyo Tech Stationery 浅色 + Midnight Indigo-Slate 深色色板
        │   ├── Theme.kt                 # ItJapaneseCardsTheme（含 220ms 浅/深色平滑过渡与全局 LocalReducedMotion 注入）& AppShapes
        │   ├── Type.kt                  # Plus Jakarta Sans + JetBrains Mono 排版体系 & MonoCounterStyle
        │   ├── ScenarioStyle.kt         # 四大 IT 场景语义色彩映射（自动适配深浅色）
        │   └── AppMotion.kt             # 全应用统一流转动画 Token、LocalReducedMotion 系统监听、弹簧参数与方向感知零残影 ContentTransform
        ├── screens/
        │   ├── TodayCardsScreen.kt      # 「今日卡片」主屏（极简无框顶行 + 带全掌握扫光的 3dp 进度线 / 单槽位状态微条 / Pager / 悬浮学习底坞 TodayFloatingStudyDock / 双底部弹窗宿主）
        │   ├── TodayGeneratorPanel.kt   # 「抽取今日卡片」底部弹窗（GeneratorBottomSheet：离线抽卡 & 粘贴原文双模式 + 统一 StationerySegmentedControl）与极简空状态 EmptyTodayState
        │   ├── FavoritesScreen.kt       # 「收藏夹」屏（42dp 紧凑搜索顶栏 + 轻量计数状态筛选 / 可滚走琥珀微光概览卡 / 对齐历史页的细描边文具星标词卡含备注预览与 SRS 足标）
        │   ├── FavoritesReviewView.kt   # 收藏夹 & 历史到期 SRS 共用的专注复习视图（极简无框返回顶行 + 带全掌握扫光的 3dp 进度发丝线 / HorizontalPager + SwipeableMarkCard / 悬浮学习底坞）
        │   ├── HistoryScreen.kt         # 「历史复习」屏编排（SRS 到期专享复习切换、吸顶日期分组列表与危险删除弹窗）
        │   ├── HistoryComponents.kt     # 历史页组件（42dp 紧凑搜索栏、轻量状态胶囊与可折叠场景抽屉、可滚走微光档案概览卡、吸顶日期头、细描边文具词卡含备注预览与 SRS 足标）
        │   ├── DeckBrowserScreen.kt     # 全屏二级页「词库总览与检索」（搜索筛选栏/跨源列表/单卡完整预览与加入今日）
        │   ├── DeckBrowserItems.kt      # 词库浏览器概览卡、统一 0.85dp 细描边文具词条列表项、空态（含直达 AI 精解）与来源徽标原语
        │   ├── SettingsScreen.kt        # 「设置 / 备份」主屏编排（极简 3 组值回显首页、4 类 ModalBottomSheet 宿主、方向感知 Fade-Through 二级页切换与 BackHandler 拦截、SAF/权限启动器）
        │   ├── SettingsTtsAndApiSections.kt      # 设置页 4 类轻盈底部弹窗内容（外观与弹簧实时字号预览、日语语音与引擎/音色、Gemini AI Key 与自定义模型、JSON 备份恢复）
        │   └── SettingsDataAndReminderSections.kt# 设置页独立二级页「高级与数据维护」（三列可点离线库存、预缓存/导入扩展库、示例/测试通知、条件危险清理区）+ 危险弹窗宿主与选时弹窗
        └── components/
            ├── MotionPrimitives.kt      # 全应用共享微交互与触觉原语（StationeryHaptics 四级分层触觉、pressScale、stationeryItemEntrance、StationeryAudioWave、AnimatedFavoriteStarIcon、RollingCounterText、MasteryProgressHairline）
            ├── FlashcardView.kt         # 双段式编辑感核心闪卡容器（顶部词条固定区含掌握扫光与遮罩揭晓 + 底部 weight(1f) 独立滚动区）
            ├── FlashcardSections.kt     # 闪卡子区块（实时声波朗读钮、无框柔和底色例句/剖析/项目备注内联编辑、带答错微抖的随堂三选一自测、全宽/划卡紧凑双态掌握按钮）
            ├── SwipeableMarkCard.kt     # 无冲突水平划卡物理包装器（右滑已掌握 / 左滑待复习，含超阈值橡皮筋阻尼与徽章轻弹）
            ├── KanaTogglePill.kt        # 紧凑圆点式全局假名开关、RecallMaskTogglePill 主动回忆遮罩开关与悬浮底坞专用 QuickSwipeTogglePill（支持 compactDock 48dp 热区模式）
            ├── SettingsComponents.kt    # 设置页基础原语（单行品牌状态栏 SettingsOverviewHeader、细描边分组卡、极简值回显行 SettingsValueRow、弹窗容器 SettingsSheetContainer、带 GPU 滑动浮块的胶囊分段器）
            ├── DangerousActionDialog.kt # 统一危险操作弹窗确认方案（CAUTION / CRITICAL 两级风险、柔和景深入场、影响范围清单与高危二次勾选确认）
            ├── StationeryToastHost.kt   # 顶部居中悬浮微光磨砂提示胶囊（StationeryToastState 即时顶替控制器、6 态语义色分类、轻滑关闭与紧凑撤销）
            ├── WeeklyTrendChart.kt      # 顶栏七日趋势胶囊 WeeklyTrendChip + 七日学习趋势底部弹窗 WeeklyTrendBottomSheet（3 列统计 + 64dp 曲线图 + 7 日达成环）
            ├── DailySummaryDialog.kt    # 今日小结弹窗（AI 点评 + 离线降级重点清单 + 日语金句实时声波朗读）
            └── ShimmerFlashcard.kt      # 生成卡片时的 24dp 极细描边文具 Shimmer 骨架加载卡片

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
  - `StudyUiState` 通过 8 桶不可变缓存（`TodayBucket`、`HistoryBucket`、`HistoryDueReviewBucket`、`FavoritesBucket`、`FilteredFavoritesBucket`、`FavoriteReviewBucket`、`DeckTotalsBucket`、`FilteredDeckBucket`）按输入对象引用（`===`）与筛选值精确校验；无关字段变更时直接复用既有 `List` 引用，零重复过滤。
  - `todayCards`、`dueReviewCards`、`dueReviewCount`、`mistakeCount`：计算今日词卡、SRS 到期应复习队列（`nextReviewDate <= todayDate` 或遗留旧待复习卡，按过期优先/错题优先排序）与错题总数。
  - `reviewingHistoryCard` 与 `pagerTargetCardId`：定位在今日页「历史复习模式」展示的历史卡片，以及从桌面小组件深链点击直达今日卡片时的精确 Pager 跳转目标。
  - `favoriteCards`、`filteredFavoriteCards`、`activeFavoriteReviewCards`、`isReviewingFavorites` 与 `activeHistoryDueReviewCards`、`isReviewingHistoryDue`：分别驱动收藏夹专享复习与历史到期 SRS 专享复习的稳定 ID 快照队列（复习途中切换掌握/收藏状态不会导致 Pager 异常跳页）。
  - `totalOfflineAvailableCount`：聚合 `prefetchQueueCount + availableCustomDeckCount + availableBuiltInCount`，实时反映当前可直接离线抽取的未学词卡总余量。
  - `pasteSourceText`、`autoFavoritePastedCards`、`isRecallMaskEnabled`：驱动「粘贴原文精解」模式与全局主动回忆遮罩状态。
  - `lastSevenDaysStats`、`weeklyMasteredCount`、`weeklyStreakDays`：动态按本地日历近 7 天聚合，驱动 `WeeklyTrendChart`。
  - `filteredHistoryCards`：综合 `historyFilter`（全部 / 到期复习 / 错题本 / 待复习 / 已掌握）、`historyScenarioFilter`（全部及四大职场场景）与 `historySearchQuery`（匹配词条、假名、中文释义、逻辑剖析、例句、分类与个人备注）实时过滤。
  - `deckCatalogEntries`、`filteredDeckEntries`、`previewingDeckEntry`：聚合四源去重全库目录，支持即时筛选、预览与查无结果一键带入 AI 精解。
- **返回键行为**：`MainActivity` 中的 `BackHandler` 统一处理全应用状态回退优先级：若「词库浏览器」处于单卡预览模式先退回词库列表 → 若「词库浏览器」打开则关闭回主视图 → 若处于「历史到期 SRS」专享复习模式先退回历史列表 → 若处于「收藏夹」专享复习模式先退回收藏列表 → 若处于「今日卡片」历史单卡复习模式先退回今日卡片 → 若位于非「今日卡片」Tab 先回到「今日卡片」。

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
    val isFavorite: Boolean = false,       // 是否已加入收藏夹（JSON 键 is_favorite，旧备份默认 false）
    val reviewCount: Int = 0,              // SRS 连续成功复习次数（决定 1→3→7→14→30→60 天间隔）
    val wrongCount: Int = 0,               // 随堂自测答错累计次数（>0 即进入错题本）
    val nextReviewDate: String = "",       // SRS 下次建议复习日（yyyy-MM-dd，空字符串表示尚未排期）
    val lastReviewedDate: String = "",     // 最近一次复习/标记日期（yyyy-MM-dd）
    val personalNote: String = "",         // 用户为当前词条记录的个人项目备注（JSON 键 personal_note）
)
```

> **向后兼容原则**：所有新增字段（SRS 与 `personalNote`）均提供默认值并在 `CardJsonCodec` 中使用 `optString` / `optInt` 容错读取，保证旧版备份 JSON 可无损导入。

### 支持的模型与场景

- `GeminiModelOptions.DEFAULT_MODEL = "gemini-2.5-flash"`
- `GeminiModelOptions.supportedModels`：官方稳定预设 `gemini-2.5-flash`（推荐）、`gemini-2.5-flash-lite`（极速省费）、`gemini-2.5-pro`（深度推理）、`gemini-2.0-flash`（稳定经典）；同时通过 `GeminiModelOptions.sanitizeModelName()` 支持任意合法自定义模型 ID（自动去除 `models/` 前缀，并自动将历史占位符模型名平滑迁移至默认 `gemini-2.5-flash`）。
- `GeminiModelOptions.batchCounts`：`listOf(1, 3, 5)`
- `StudyScenario`：`MIXED`、`SPEC_READING`、`CODE_COMMENT`、`INCIDENT_REPORT`、`TEAMS_CONFIRM`
- `HistoryFilter`：`ALL`、`DUE`（到期复习）、`MISTAKES`（错题本）、`PENDING`、`MASTERED`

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
| `it_jp_cards_prefs` | `gemini_model_name` | String | `gemini-2.5-flash` | 当前所选或自定义输入的 Gemini 模型 ID（旧版占位符自动迁移至默认模型） |
| `it_jp_cards_prefs` | `show_kana` | Boolean | `true` | 全局假名显示开关 |
| `it_jp_cards_prefs` | `recall_mask_enabled` | Boolean | `false` | 主动回忆（释义遮罩）全局开关 |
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
| `it_jp_cards_widget_prefs` | `widget_card_index_<id>` | Int | `0` | 桌面小组件各实例当前轮播游标（按「换一词」递增） |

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
