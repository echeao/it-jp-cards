# 系统架构、数据流与持久化规范

本文档详细记录「IT 日语随身卡」的代码组织、MVVM 状态管理、数据模型、本地存储格式、Gemini API 协议及离线双轨机制。

---

## 1. 目录与模块职责总览

源码根路径：`app/src/main/java/com/example/`（注意：`namespace` 固定为 `com.example`，不要迁移包路径）。

```text
app/src/main/
├── AndroidManifest.xml                  # 权限、Activity（含 ACTION_SEND 文本/图片与 ACTION_PROCESS_TEXT 划词入口）、开机/定时提醒广播接收器
├── assets/
│   ├── offline_it_jp_deck.json                 # 内置 20 张基础精选 IT 日语离线词库（只读）
│   ├── decks/
│   │   ├── core_it_jp_expansion_40.json        # 内置 40 张核心扩充词库
│   │   ├── it_jp_master_expansion_489.json     # 内置 489 张精校 IT 职场扩充词库
│   │   ├── pack_01_sre_incident_security_115.json  # 专题包 1：障害排查・SRE 与云运维安全（115 张）
│   │   ├── pack_02_it_katakana_traps_85.json       # 专题包 2：日本 IT 外来语黑话与伪英语陷阱（85 张）
│   │   ├── pack_03_qa_uat_release_85.json          # 专题包 3：测试 QA・UAT 与发布上线流程（85 张）
│   │   ├── pack_04_collocations_spec_grammar_86.json # 专题包 4：高频动词搭配与规格书长难句骨架（86 张）
│   │   └── pack_05_negotiation_estimate_ses_80.json  # 专题包 5：职场折冲・見積报价与外包 SES 实务（80 张；自动发现合并，合计 1,000 张内置）
│   └── audio/                                  # 方案 1 已打包的 1,123 条离线真人音频 `b_<32位SHA256>.m4a`（覆盖原 549 词 + 16 示例 + 试听句；新增 451 词按需走在线 TTS）
├── res/
│   ├── drawable/                        # HyperOS 4 图标、空状态插画、通知小图标、桌面小组件三质感背景/胶囊/场景圆点/图标与长按快捷方式图标 Drawable
│   ├── font/                            # 本地字体：plus_jakarta_sans.ttf, jetbrains_mono.ttf
│   ├── layout/                          # widget_daily_study_compact.xml (2×2)、widget_daily_study.xml (4×2)、widget_daily_study_large.xml (4×3+)、widget_daily_study_preview.xml (Android 12+ 选择器预览)
│   ├── mipmap-*/                        # 自适应启动器图标各分辨率资源
│   ├── values/ & values-ja/ & values-night/ # strings.xml（简体中文/日本語 1:1 镜像）, themes.xml（浅/深双套冷启动窗口与 Android 12+ SplashScreen 底色对齐）, colors.xml（含 app_window_background 与桌面小组件日/夜三质感与场景配色）
│   └── xml/                             # backup_rules.xml, data_extraction_rules.xml, daily_study_widget_info.xml, shortcuts.xml（长按应用图标 3 项静态 App Shortcuts）
└── java/com/example/
    ├── MainActivity.kt                  # 单 Activity 入口（singleTop + configChanges="uiMode"，接入 LauncherShortcutsManager 统一处理桌面小组件卡片深链、长按图标 3 项快捷方式、每日提醒到期直达以及外部 ACTION_SEND 文本/图片与 ACTION_PROCESS_TEXT 划词入口、监听 pinSuccessEvents 与 ON_RESUME 小组件写卡双端同步）、根部统一挂载 CardEditorBottomSheet（editingCardId）与 TTS 缓存变化自动刷新专题覆盖率、首帧前主题对齐 Edge-to-Edge/WindowBackground、OnPreDrawListener（350ms 超时兜底）冷启动 Splash 轻停留、同步首值主题/语言 CompositionLocalProvider 无重建热切换、无顶栏 Scaffold + 顶层 StationeryToastHost、零残影底栏穿透过渡、TTS 生命周期、BackHandler
    ├── model/
    │   └── StudyModels.kt               # 全应用不可变数据模型与枚举（StudyCard 含 SRS/个人备注/updatedAtMillis、CommuteAutoPlayConfig/CommuteAutoPlayPhase 通勤盲听配置与相位、RegeneratedCardContent 单卡重生成载荷、TopicAudioPackSummary/AudioPackPrecacheProgress/ExpansionTopicPackIds 方案 B 专题预缓模型、ScenarioMasteryStat/ForecastDueDayStat/LearningInsightsSnapshot 学习洞察快照、FolderSyncStatus/SyncableSettings 含 reminderSkipWhenCompleted、WidgetFeedMode/WidgetVisualStyle、AppLanguage/ResolvedAppLanguage、HistoryFilter 含 DUE/MISTAKES、GeminiModelOptions 官方预设/自定义清洗与四档动态批量配置 GeminiModelBatchProfile）
    ├── viewmodel/
    │   ├── StudyUiState.kt              # 主 UI 状态快照（含今日卡片位置记忆、commuteAutoPlayConfig、isRegeneratingCardExample、topicAudioPacks/isLoadingTopicAudioPacks/audioPackPrecache、isGeneratingFromImage、reminderSkipWhenCompleted、预计算 learningInsights、离线抽卡/小组件弹窗一次性触发版本、活跃小组件数、5 项本机小组件配置）与一次性 Snackbar 事件定义
    │   ├── StudyCardOperations.kt       # 卡片排序、5+溢流批量去重分流、统计、SRS 艾宾浩斯排期（1→3→7→14→30→60 天 + computeSoftBackoffReviewCount 柔和阶梯降级）、学习洞察聚合（computeLearningInsights）与筛选纯逻辑
    │   └── StudyViewModel.kt            # 核心状态容器（cardPersistMutex 原子合并落盘 + 后台小组件变更序号同步 syncExternalWidgetMutationsIfNeeded + folderSyncMutex SAF 文件夹自动防抖同步与智能合并 + 外部分享/划词/相册识图制卡 + 闪卡原地微调 updateCardContent 与 AI 单卡重生成 regenerateCardExampleWithAi + 451 词专题包覆盖率刷新与可取消批量预缓 startTopicPackAudioPrecache/cancelTopicPackAudioPrecache + 通勤盲听偏好持久化 + 提醒达标免打扰与到期直达深链 + 长按快捷方式入口 + 小组件配置持久化 + 5+溢流缓冲路由 + 原文解析待审状态机 + 多语言 localizedContext 文案解析 + 桌面小组件同步刷新 + Snackbar SharedFlow），驱动全部业务流
    ├── data/
    │   ├── AppLocaleManager.kt          # 中/日多语言解析（SYSTEM/ZH/JA）、LocalAppLanguage CompositionLocal、非 Compose localizedContext 构造与全量枚举/批量档位/小组件枚举 @StringRes 映射
    │   ├── AppThemeManager.kt           # 浅/深色主题统一解析及 Android 12+ UiModeManager.setApplicationNightMode 每应用夜间模式系统同步（确保冷启动 StartingWindow/SplashScreen 与应用内主题一致）
    │   ├── CardJsonCodec.kt             # StudyCard 与 JSON 的双向编解码（含可选 updated_at_millis 与 internal parseQuiz）、Gemini 响应容错解析及中/日双语 MAX_TOKENS 截断检测
    │   ├── CardStorage.kt               # 主卡片库持久化（filesDir/study_cards.json 进程共享 sharedIoMutex + .tmp 原子替换，支持 mutateCardsAtomically 供后台桌面小组件安全写回）与导入去重合并
    │   ├── ImagePayloadEncoder.kt       # 零依赖截屏/相册图片安全编码器：API 28+ 优先原生 ImageDecoder（单次读流/EXIF 自动校正/HEIC·WebP）+ API 24–27 双通 BitmapFactory 回落，支持透明 PNG 白底填充、超长滚动截屏像素预算缩放（computeTargetSize，长边上限 1600px / 长图放宽至 3200px）与三档 JPEG 压缩（84→68→55）+ Base64 编码
    │   ├── LocalFolderSyncCodec.kt      # 本地文件夹同步快照编解码（严格排除 API Key 与本机音色 ID、支持 reminder_skip_completed、15 MB 大小熔断与 Schema 校验）、90 天删除墓碑清理及确定性智能合并引擎（mergeSnapshots）
    │   ├── LocalFolderSyncStorage.kt    # 零新依赖 Android SAF 文件夹存储层（DocumentsContract 持久化目录授权、两代滚动快照 it_jp_cards_sync_latest.json / prev.json、损坏自动回退与轻量修改时间探测）
    │   ├── OfflineCardRepository.kt     # 三层离线词库引擎：AI 缓冲池（offline_queue.json）→ 自建离线词库（custom_offline_deck.json，支持原子整体替换）→ 内置 1,000 张词库（assets/ 自动发现）+ loadExpansionTopicPacks() 识别 5 个 N2–N1 专题包（451 词）
    │   ├── SampleTestDataProvider.kt    # 16 张跨 7 日内置测试词卡工厂（首次启动静默注入一次，抽取离线库时自动按词条去重）
    │   ├── SettingsStorage.kt           # SharedPreferences 封装（API Key 隔离存储/模型/免费额度账本/实时模型缓存/同步元数据与删除墓碑/假名/本机通勤盲听偏好/语言/主题/字号/提醒与达标免打扰/种子标记）
    │   ├── AiQuotaTracker.kt            # 按模型隔离的每日免费额度本地账本（AiQuotaLedger，按太平洋时间午夜重置、支持自定义上限/校准与 429 归零）
    │   ├── GeminiApiClient.kt           # 零三方依赖的 Gemini REST 客户端（可用模型实时拉取 GET /v1beta/models、随机出题、粘贴原文精解、多模态图片识图制卡 generateCardsFromImage、单卡重生成例句/剖析/自测 regenerateCardExampleAndBreakdown、今日小结与 429 限流识别）
    │   └── NetworkMonitor.kt            # ConnectivityManager 实时网络状态监测（StateFlow<Boolean>）
    ├── tts/
    │   ├── CloudJapaneseTtsClient.kt    # 内置离线音频资产 O(1) 索引（含 CompletableDeferred 冷启动同步与 isBundledAssetAvailable / hasOfflineAudio 覆盖查询）+ Gemini 大模型真人 WAV 永久离线缓存（429 立即抛出 GeminiRateLimitException 中止）+ Google 免 Key 实时流
    │   ├── JapaneseTtsManager.kt        # 五级混合日语播报引擎（APK 内置离线语音包 → 大模型离线缓存 → Gemini 真人语音 → Google 免 Key 实时流 → 本机系统 TTS），新增 speakAndAwaitCompletion、真实 AudioManager.OnAudioFocusChangeListener + audioFocusLostEvents、computeTopicPackAudioCoverage 与 precacheClipWithGemini 方案 B 按需预缓能力，支持 MediaPlayer 原生变速与 AudioFocus 闪避
    │   └── SystemVoiceSelector.kt       # 本机系统日语音色发现、打分优选、韵律停顿预处理与结构化状态模型 TtsEngineStatus（含 isSystemJapaneseAvailable、fallbackEngineBadge、lastPlayedSourceLabel）
    ├── reminder/
    │   ├── DailyReminderScheduler.kt    # AlarmManager 每日定时调度（兼容 Android 12+ 精确/非精确降级）
    │   ├── DailyReminderReceiver.kt     # 定时触发时通过 goAsync() 异步读取 CardStorage 实时快照评估提醒并自动续订次日闹钟
    │   ├── BootReminderReceiver.kt      # 开机/改时区/改时间后自动恢复提醒调度
    │   └── ReminderNotificationHelper.kt# 通知渠道创建、SmartReminderSnapshot 实时状态评估（达标静默跳过/精准到期与错题文案）及 ACTION_REMINDER_OPEN_DUE 深链通知发送（含测试通知）
    ├── widget/
    │   ├── DailyStudyWidgetProvider.kt  # 零依赖原生三档自适应桌面小组件（API 31+ RemoteViews(Map<SizeF, RemoteViews>) / 旧版 Options 回退，支持原地揭晓释义、一键掌握直写 SRS、星标收藏、离线朗读、上下换词、requestPinAppWidget 一键钉选与 pinSuccessEvents 回调）
    │   ├── WidgetStateStore.kt          # 单实例小组件状态（当前词卡 ID/索引/揭晓态/上次自动轮播时间）、三档尺寸分类、四种词源候选池构造与三质感/四场景语义色映射
    │   ├── WidgetAudioPlayer.kt         # 零后台服务极轻离线发音器（复用内置 1,123 条 .m4a 与本地缓存 Gemini .wav，支持二击停播与 PlaybackParams 变速，无离线音频时优雅回落跳 App）
    │   └── LauncherShortcutsManager.kt  # 统一解析桌面小组件卡片深链、长按桌面图标 3 项静态 App Shortcuts、每日提醒到期直达与外部 ACTION_SEND（含 EXTRA_STREAM + Android 10+ ClipData 图片 URI 兜底）/ACTION_PROCESS_TEXT 意图（OpenCard / OpenQuickDraw / OpenPasteAnalyze / OpenPasteWithText / OpenImageAnalyze / OpenDueReview / RequestPinWidget）
    └── ui/
        ├── theme/
        │   ├── Color.kt                 # Tokyo Tech Stationery 浅色 + Midnight Indigo-Slate 深色色板
        │   ├── Theme.kt                 # ItJapaneseCardsTheme（含 220ms 浅/深色平滑过渡与全局 LocalReducedMotion 注入）& AppShapes
        │   ├── Type.kt                  # Plus Jakarta Sans + JetBrains Mono 排版体系 & MonoCounterStyle
        │   ├── ScenarioStyle.kt         # 四大 IT 场景语义色彩映射（自动适配深浅色）
        │   └── AppMotion.kt             # 全应用统一流转动画 Token、LocalReducedMotion 系统监听、弹簧参数与方向感知零残影 ContentTransform
        ├── screens/
        │   ├── TodayCardsScreen.kt      # 「今日卡片」主屏（极简无框顶行 + 带全掌握扫光的 3dp 进度线 / 单槽位状态微条 / Pager / 悬浮学习底坞 TodayFloatingStudyDock / 双底部弹窗宿主 + 零权限 PickVisualMedia 选图启动器）
        │   ├── TodayGeneratorPanel.kt   # 「抽取今日卡片」底部弹窗（GeneratorBottomSheet：离线抽卡 & 粘贴原文/选图识图双模式 + 免费额度内联微条 + StationerySegmentedControl，支持快捷方式强制切换离线/粘贴模式）与极简空状态 EmptyTodayState
        │   ├── FavoritesScreen.kt       # 「收藏夹」屏（42dp 紧凑搜索顶栏 + 轻量计数状态筛选 / 可滚走琥珀微光概览卡 / 对齐历史页的细描边文具星标词卡含备注预览与 SRS 足标）
        │   ├── FavoritesReviewView.kt   # 收藏夹 & 历史到期 SRS 共用的专注复习视图（极简无框返回顶行 + 带全掌握扫光的 3dp 进度发丝线 / HorizontalPager + SwipeableMarkCard / 悬浮学习底坞）
        │   ├── HistoryScreen.kt         # 「历史复习」屏编排（SRS 到期专享复习切换、吸顶日期分组列表与危险删除弹窗）
        │   ├── HistoryComponents.kt     # 历史页组件（42dp 紧凑搜索栏、轻量状态胶囊与可折叠场景抽屉、可滚走微光档案概览卡、吸顶日期头、细描边文具词卡含备注预览与 SRS 足标）
        │   ├── DeckBrowserScreen.kt     # 全屏二级页「词库总览与检索」（搜索筛选栏/跨源列表/单卡完整预览与加入今日）
        │   ├── DeckBrowserItems.kt      # 词库浏览器概览卡、统一 0.85dp 细描边文具词条列表项、空态（含直达 AI 精解）与来源徽标原语
        │   ├── SettingsScreen.kt        # 「设置 / 备份」主屏编排（极简 3 组值回显首页含桌面小部件、AI 额度与本地文件夹同步状态回显、5 类 ModalBottomSheet 宿主、方向感知 Fade-Through 二级页切换与 BackHandler 拦截、SAF OpenDocumentTree/文件/权限启动器）
        │   ├── SettingsWidgetSheet.kt   # 设置页「桌面小部件」配置弹窗（实时交互式迷你桌面预览、4 档词源队列、3 种外观质感、主动回忆/假名/自动轮换开关、一键添加到桌面主按钮与定制桌面手动指引）
        │   ├── SettingsAiConfigSheet.kt # 设置页 Gemini AI 引擎配置弹窗（API Key、一键联网拉取可用模型、预设/自定义模型选择、AiQuotaSummaryCard 每日免费额度仪表卡与自定义上限/校准面板）
        │   ├── SettingsBackupSheet.kt   # 设置页「备份与同步」底部弹窗（本地同步文件夹绑定/状态徽章/3 枚同步范围胶囊含不含 API Key/自动落盘开关/立即同步/更换与解绑 + 手动 JSON 导出导入）
        │   ├── SettingsTtsAndApiSections.kt      # 设置页其余 2 类轻盈底部弹窗内容（显示与语言 + 弹簧实时字号预览、日语语音与引擎/音色）
        │   └── SettingsDataAndReminderSections.kt# 设置页独立二级页「高级与数据维护」（三列可点离线库存、预缓存/导入扩展库、示例/测试通知、条件危险清理区）+ 危险弹窗宿主（含解除文件夹绑定确认）与选时弹窗（内置「今日达标免打扰」智能开关）
        └── components/
            ├── MotionPrimitives.kt      # 全应用共享微交互与触觉原语（StationeryHaptics 四级分层触觉、pressScale、stationeryItemEntrance、StationeryAudioWave、AnimatedFavoriteStarIcon、RollingCounterText、MasteryProgressHairline）
            ├── JapaneseFuriganaAligner.kt # 零依赖纯 Kotlin DP 汉字-假名对齐引擎（仅对汉字块注音，平假名/片假名/IT 英文缩写/数字/标点上方留空，内置常见缩写与数字读音词表）
            ├── FuriganaText.kt          # 单节点高性能 TextMeasurer Ruby 振假名排版组件（精确基线对齐、日语禁则换行、目标词连续高亮底色、showKana 关闭时平滑淡出并收紧行高）
            ├── FlashcardView.kt         # 双段式编辑感核心闪卡容器（顶部词条固定区含振假名 FuriganaText、掌握扫光与遮罩揭晓 + 底部 weight(1f) 独立滚动区）
            ├── FlashcardSections.kt     # 闪卡子区块（实时声波朗读钮、无框柔和底色振假名高亮例句/剖析/项目备注内联编辑、带答错微抖的随堂三选一自测、全宽/划卡紧凑双态掌握按钮）
            ├── SwipeableMarkCard.kt     # 无冲突水平划卡物理包装器（右滑已掌握 / 左滑待复习，含超阈值橡皮筋阻尼与徽章轻弹）
            ├── KanaTogglePill.kt        # 紧凑圆点式全局假名开关、RecallMaskTogglePill 主动回忆遮罩开关与悬浮底坞专用 QuickSwipeTogglePill（支持 compactDock 48dp 热区模式）
            ├── SettingsComponents.kt    # 设置页基础原语（单行品牌状态栏 SettingsOverviewHeader、细描边分组卡、极简值回显行 SettingsValueRow、弹窗容器 SettingsSheetContainer、带 GPU 滑动浮块的胶囊分段器）
            ├── DangerousActionDialog.kt # 统一危险操作弹窗确认方案（CAUTION / CRITICAL 两级风险、柔和景深入场、影响范围清单与高危二次勾选确认）
            ├── StationeryToastHost.kt   # 顶部居中悬浮微光磨砂提示胶囊（StationeryToastState 即时顶替控制器、6 态语义色分类、轻滑关闭与紧凑撤销）
            ├── LearningInsightsSection.kt # 「学习洞察」面板（3 列累计进度、四大 IT 职场场景掌握率柱图、未来 7 天 SRS 到期负荷预测与 Top-5 高频错题直达卡片）
            ├── WeeklyTrendChart.kt      # 顶栏七日趋势胶囊 WeeklyTrendChip + 双视图底部弹窗 WeeklyTrendBottomSheet（「近 7 天」趋势曲线/日环 ↔ 「学习洞察」面板切换）
            ├── DailySummaryDialog.kt    # 今日小结弹窗（AI 点评 + 离线降级重点清单 + 日语金句实时声波朗读）
            ├── ParsedCardsReviewSheet.kt# 原文/截屏自主精解「先审后存」全双语底部弹窗（默认全选、原地展开详情、重复徽标、TTS 试听与吸底收藏/入库控制）
            ├── CommuteAutoPlayBar.kt    # 通勤盲听自动连播开关按钮（CommuteAutoPlayToggleButton）、悬浮迷你控制条（CommuteAutoPlayControlBar）、协调器（CommuteAutoPlayCoordinatorEffect）与纯函数选页/循环算法
            ├── CardEditorSheet.kt       # 闪卡原地微调编辑 + AI 单卡重生成例句/剖析/自测底部弹窗（CardEditorBottomSheet / CardEditorSheetContent）
            ├── TopicAudioPrecacheSection.kt # 方案 B：5 个 N2–N1 专题包（451 词）离线语音覆盖率与一键按需预缓 Gemini 真人音频卡片与底部弹窗（TopicAudioPrecacheCard / TopicAudioPrecacheBottomSheet）
            └── ShimmerFlashcard.kt      # 生成卡片/解析原文/识别图片时的 24dp 极细描边文具 Shimmer 骨架加载卡片（区分 isPasteAnalysis 与 isImageAnalysis 提示）

scripts/
├── generate_offline_deck.py             # 零三方依赖 Python 3 批量造库与全库质量门禁脚本（支持 --validate-all-builtin、--rebalance-quizzes、断点续跑与自动去重）
├── generate_bundled_audio.py            # 自动化离线真人语音包批量生成与 ffmpeg 28kbps .m4a 压制脚本（覆盖 1,123 条，支持 Gemini TTS 与 Edge Neural TTS，断点续跑）
└── sync-drive.ps1                       # Windows 原生 robocopy 云盘干净源码同步脚本（Push/Pull/Status/-DryRun，排除 .git/构建产物/密钥，同步至 J:\我的云端硬盘\shareCode\it-jp-cards 并写入 .sync-meta.json）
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
  - `reviewingHistoryCard`、`pagerTargetCardId`、`todayActiveCardId`、`todayActivePageFallback`、`consumedPagerJumpVersion` 与 `resolveTodayPagerIndex()`：定位在今日页「历史复习模式」展示的历史卡片、桌面小组件/抽卡显式跳转的一次性消费，以及本次运行期间跨 Tab/进出二级页返回时的当前今日卡片无闪烁续读（优先按 `cardId` 定位，删卡自动安全回落）。
  - `favoriteCards`、`filteredFavoriteCards`、`activeFavoriteReviewCards`、`isReviewingFavorites` 与 `activeHistoryDueReviewCards`、`isReviewingHistoryDue`：分别驱动收藏夹专享复习与历史到期 SRS 专享复习的稳定 ID 快照队列与跨 Tab 当前页索引记忆（复习途中切换掌握/收藏或临时切换 Tab 均不会跳回第一张，仅退出复习时归零）。
  - `totalOfflineAvailableCount`：聚合 `prefetchQueueCount + availableCustomDeckCount + availableBuiltInCount`，实时反映当前可直接离线抽取的未学词卡总余量。
  - `pasteSourceText`、`autoFavoritePastedCards`、`isGeneratingFromPaste`、`isGeneratingFromImage`、`pendingParsedCards`、`selectedParsedCardIds`、`parsedDuplicateTermKeys`、`isRecallMaskEnabled`：驱动「粘贴原文 / 跨应用划词分享 / 截屏多模态识图 → 先审后存」暂存流转与全局主动回忆遮罩状态；`activeModelProfile`、`effectiveBatchOptions`、`effectiveBatchCount`、`effectivePrefetchCount` 实时随所选模型与联网拉取的 `outputTokenLimit` 动态适配。
  - `lastSevenDaysStats`、`weeklyMasteredCount`、`weeklyStreakDays`、`learningInsights`（`LearningInsightsSnapshot`）：在 `withComputedWeeklyStats()` 中随 `allCards` 同步预计算，驱动「近 7 天 / 学习洞察」双视图底部弹窗（四大 IT 场景掌握率、未来 7 天 SRS 到期负荷预测与 Top-5 高频错题直达）。
  - `reminderSkipWhenCompleted`：驱动「每日提醒 → 今日达标免打扰」设置与本地文件夹同步字段。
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
    val updatedAtMillis: Long = 0L,        // 卡片最后修改时间戳（JSON 可选键 updated_at_millis，用于本地文件夹智能合并；缺失时通过 effectiveUpdatedAtMillis 回退至 createdAtMillis）
)
```

> **向后兼容原则**：所有新增字段（SRS、`personalNote` 与 `updatedAtMillis`）均提供默认值并在 `CardJsonCodec` 中使用 `optString` / `optInt` / `optLong` 容错读取，保证旧版备份 JSON 可无损导入。

### 支持的模型、免费额度模型与场景

- `GeminiModelOptions.DEFAULT_MODEL = "gemini-3.8-flash"`
- `GeminiModelOptions.supportedModels`：当前有效预设 `gemini-3.8-flash`（推荐 · 主力，参考 RPD 20）、`gemini-3.5-flash-lite`（极速 · 高额度，参考 RPD 100）、`gemini-3.6-flash`（稳定 Flash，参考 RPD 50）、`gemini-4-hydrogen`（新一代高速，参考 RPD 20）、`gemini-4-neon`（深度精解，参考 RPD 20）；通过 `GeminiModelOptions.sanitizeModelName()` 支持任意合法现役自定义模型 ID（自动去除 `models/` 前缀，并将已停服/弃用的 `gemini-1.*` / `gemini-2.0-*` / `gemini-2.5-*` 自动平滑迁移至默认主力模型）。
- `GeminiModelDescriptor`（含 `outputTokenLimit` / `inputTokenLimit`）/ `AiModelQuotaSnapshot` / `AiQuotaStatusLevel`（`HEALTHY` / `LOW` / `EXHAUSTED`）：描述联网拉取的模型元信息及单模型按太平洋时间（`America/Los_Angeles`）统计的当日已用/上限/剩余/限流快照。
- `GeminiModelOptions` 动态批量档位体系（已移除 1 张 / 3 张）：
  - `DEFAULT_BATCH_COUNT = 5`、`TODAY_AI_IMMEDIATE_LIMIT = 5`、`MAX_BATCH_COUNT = 20`、`batchCounts = listOf(5, 10, 15)`。
  - `GeminiBatchTier` 与 `GeminiModelBatchProfile`（通过 `resolveBatchProfile(modelId, liveModels)` 解析，结合实测 `outputTokenLimit` 与词边界正则 `Regex("(^|[-_.])(lite|nano|mini|8b)($|[-_.])")` 防止 `gemini` 误匹配 `mini`）：
    - `RESTRICTED`（`outputTokenLimit in 1..16_384`）：`[5, 8, 10]`，上限 `10`，原文自主提取上限 `8`，读取超时 `60s`。
    - `LITE`（轻量模型如 `gemini-3.5-flash-lite`）：`[5, 8, 12]`，上限 `12`，原文自主提取上限 `10`，读取超时 `75s`。
    - `STANDARD_FLASH`（默认主力如 `gemini-3.8-flash`、`3.6-flash`、`4-hydrogen`）：`[5, 10, 15]`，上限 `15`，原文自主提取上限 `12`，读取超时 `95s`。
    - `FLAGSHIP`（旗舰非 Flash 如 `gemini-4-neon`）：`[5, 10, 20]`，上限 `20`，原文自主提取上限 `15`，读取超时 `120s`。
- `StudyScenario`：`MIXED`、`SPEC_READING`、`CODE_COMMENT`、`INCIDENT_REPORT`、`TEAMS_CONFIRM`
- `HistoryFilter`：`ALL`、`DUE`（到期复习）、`MISTAKES`（错题本）、`PENDING`、`MASTERED`
- `AppLanguage` / `ResolvedAppLanguage`：`SYSTEM`（系统为 `ja` 时解析为 `JA`，其余默认 `ZH`）、`ZH`（简体中文）、`JA`（日本語）；`AppLocaleManager.localizedContext()` 通过 `LocalizedContextWrapper`（继承 `ContextWrapper(rawBase)` 仅覆写 `getResources()` 与 `getAssets()`，并内置 `unwrapBaseContext()` 防嵌套）保留 `MainActivity` 宿主链路，且 `MainActivity` 顶层 `CompositionLocalProvider` 显式透传 `LocalConfiguration`、`LocalContext`、`LocalAppLanguage`、`LocalActivityResultRegistryOwner` 与 `LocalOnBackPressedDispatcherOwner`，确保无重建即时切换语言时不破坏 `rememberLauncherForActivityResult`、`BackHandler` 与各类弹窗；非 Compose 层（ViewModel、TTS、每日提醒通知、桌面小组件）统一通过 `AppLocaleManager.localizedContext(context, appLanguage)` 取资源字符串。学习内容本身（闪卡释义、逻辑剖析、例句翻译、自测解析与 AI 制卡/小结）保持中文不变。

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
| `assets/offline_it_jp_deck.json` + `assets/decks/*.json` | 1,000 张（20 + 40 + 489 + 5 专题包 451） | 内置精选 IT 日语离线库，`OfflineCardRepository.loadBuiltInDeck()` 自动扫描合并 `assets/decks/` 下全部 JSON 并按归一化 `targetTerm` 去重（四大场景均衡 240–259 张/类） |
| `assets/audio/b_<32hex>.{m4a,ogg,mp3,wav}` | 1,123 条（12.68 MB） | 方案 1 已打包的 `ja-JP-NanamiNeural` 28 kbps `.m4a` 离线真人音频目录（覆盖原 549 词 + 16 示例 + 试听句；新增 451 词未命中时无缝回落在线 TTS）；`CloudJapaneseTtsClient` 初始化时在 IO 线程一次性索引并通过 `awaitInitialized()` 对冷启动首播同步，按 `SHA-256("bundled|" + preprocessForNaturalProsody(text))` 前 16 字节十六进制匹配，由 `JapaneseTtsManager` 通过 `AssetFileDescriptor` 零延迟优先播放 |
| `SampleTestDataProvider.kt` | 16 张 | 跨近 7 日分布（今日 5 张 + 过去 6 天 11 张，含已掌握与待复习）；首次启动通过 `demo_data_seeded_v1` 自动静默注入一次，离线抽卡时自动按归一化词条避重 |

### `SharedPreferences` 键清单（默认文件：`it_jp_cards_prefs` / 敏感隔离文件：`it_jp_cards_secrets`）

| 所属文件 | Key | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `it_jp_cards_secrets` | `gemini_api_key` | String | `""` | 用户自行配置的 Gemini API Key（旧版自动从 `it_jp_cards_prefs` 无感迁移；已在 `backup_rules.xml` 与 `data_extraction_rules.xml` 显式排除云备份和设备迁移，同时两份规则均保留 `study_cards.json` 备份包含） |
| `it_jp_cards_prefs` | `gemini_model_name` | String | `gemini-3.8-flash` | 当前所选或自定义输入的 Gemini 模型 ID（已停服的 `1.x / 2.0 / 2.5` 旧模型自动迁移并写回默认主力模型） |
| `it_jp_cards_prefs` | `ai_quota_ledger_json` | String | `""` | 按模型维度隔离的每日免费额度本地账本 JSON（记录 `quota_date_pt`、`used_by_model`、`rate_limited_models`、`custom_daily_limits`，跨太平洋时间 00:00 自动归零计数并保留自定义上限） |
| `it_jp_cards_prefs` | `gemini_live_models_json` | String | `""` | 最近一次通过 `GET /v1beta/models` 联网拉取并过滤排序后的账号可用模型列表缓存（含 `output_token_limit` / `input_token_limit`，清除 API Key 时自动清空） |
| `it_jp_cards_prefs` | `show_kana` | Boolean | `true` | 全局假名显示开关 |
| `it_jp_cards_prefs` | `recall_mask_enabled` | Boolean | `false` | 主动回忆（释义遮罩）全局开关 |
| `it_jp_cards_prefs` | `quick_swipe_mark_enabled` | Boolean | `true` | 划卡快速标记模式开关（仅本机持久化，不触发同步时间戳、不写入本地同步文件夹快照） |
| `it_jp_cards_prefs` | `auto_favorite_pasted_cards` | Boolean | `true` | 粘贴原文解析入库时默认自动收藏开关（仅本机持久化，不触发同步时间戳、不写入本地同步文件夹快照） |
| `it_jp_cards_prefs` | `commute_autoplay_pending_only` | Boolean | `false` | 通勤盲听自动连播是否仅播放未掌握（待复习）词卡（仅本机持久化，不触发同步时间戳） |
| `it_jp_cards_prefs` | `commute_autoplay_repeat_count` | Int | `1` | 通勤盲听单卡重复朗读次数（`1` 或 `2`，仅本机持久化，不触发同步时间戳） |
| `it_jp_cards_prefs` | `commute_autoplay_loop` | Boolean | `false` | 通勤盲听队列播完是否自动从头循环（仅本机持久化，不触发同步时间戳） |
| `it_jp_cards_prefs` | `daily_batch_count` | Int | `5` | 单次生成/抽取张数（`5..20`，按当前模型档位动态钳制；历史遗留 `< 5` 启动时自动迁至 `5`） |
| `it_jp_cards_prefs` | `selected_scenario` | String | `MIXED` | 当前训练场景枚举名 |
| `it_jp_cards_prefs` | `daily_reminder_enabled` | Boolean | `false` | 每日学习提醒开关 |
| `it_jp_cards_prefs` | `daily_reminder_hour` | Int | `20` | 提醒小时（0..23） |
| `it_jp_cards_prefs` | `daily_reminder_minute` | Int | `0` | 提醒分钟（0..59） |
| `it_jp_cards_prefs` | `daily_reminder_skip_completed` | Boolean | `true` | 今日词卡已全部掌握且无 SRS 到期时静默跳过每日提醒（纳入 `SyncableSettings` 随本地文件夹同步） |
| `it_jp_cards_prefs` | `app_language` | String | `SYSTEM` | 界面显示语言（SYSTEM 跟随系统 / ZH 简体中文 / JA 日本語；仅影响 UI、通知与桌面小组件） |
| `it_jp_cards_prefs` | `app_theme_mode` | String | `SYSTEM` | 主题模式（SYSTEM / LIGHT / DARK） |
| `it_jp_cards_prefs` | `reading_font_scale` | String | `STANDARD` | 阅读字号（STANDARD 1.0x / LARGE 1.16x） |
| `it_jp_cards_prefs` | `tts_speech_speed` | String | `NATURAL` | 日语朗读语速档位（SLOW 0.78× / NATURAL 0.92× / NATIVE 1.05×） |
| `it_jp_cards_prefs` | `tts_preferred_voice_id` | String | `""` | 手动指定的本机系统日语音色 ID（为空表示自动优选最自然高清音色） |
| `it_jp_cards_prefs` | `tts_playback_mode` | String | `AUTO` | 日语语音引擎方案（AUTO AI 真人优先 / CLOUD_FREE 免 Key 云端 / SYSTEM_ONLY 仅本机引擎） |
| `it_jp_cards_prefs` | `gemini_tts_voice` | String | `KORE` | Gemini 原生真人日语音色（KORE / AOEDE / ZEPHYR / PUCK / CHARON） |
| `it_jp_cards_prefs` | `demo_data_seeded_v1` | Boolean | `false` | 首次启动测试数据是否已注入标记 |
| `it_jp_cards_prefs` | `settings_updated_at_millis` | Long | `0` | 常规可同步设置的最后修改毫秒时间戳（修改任意可同步设置项自动更新，用于多设备/文件夹同步按最新时间覆盖） |
| `it_jp_cards_prefs` | `folder_sync_tree_uri` | String | `""` | 用户通过 SAF `OpenDocumentTree` 绑定的本地同步文件夹持久化 URI |
| `it_jp_cards_prefs` | `folder_sync_display_name` | String | `""` | 本地同步文件夹展示名称（用于设置页与备份弹窗路径显示） |
| `it_jp_cards_prefs` | `folder_sync_auto_enabled` | Boolean | `true` | 是否启用启动/回前台检查与变更后 4 秒防抖自动落盘 |
| `it_jp_cards_prefs` | `folder_sync_last_synced_at_millis` | Long | `0` | 最近一次成功完成文件夹合并同步的时间戳 |
| `it_jp_cards_prefs` | `folder_sync_last_remote_modified_millis` | Long | `0` | 最近一次已同步快照文件的 `COLUMN_LAST_MODIFIED`（用于回前台快速跳过无变化目录） |
| `it_jp_cards_prefs` | `deleted_card_tombstones_json` | String | `""` | 90 天删除墓碑映射（归一化 `targetTerm -> deletedAtMillis`），防止已删除卡片在跨设备文件夹同步时复活 |
| `it_jp_cards_prefs` | `widget_feed_mode` | String | `SMART_PRIORITY` | 桌面小部件词源队列（`SMART_PRIORITY` / `DUE_ONLY` / `FAVORITES_ONLY` / `MISTAKES_ONLY`，本机专属不污染文件夹同步） |
| `it_jp_cards_prefs` | `widget_visual_style` | String | `STATIONERY` | 桌面小部件外观质感（`STATIONERY` 和纸微光 / `HYPER_GLASS` 轻透磨砂 / `HIGH_CONTRAST` 纯净高对比，本机专属） |
| `it_jp_cards_prefs` | `widget_recall_mask_enabled` | Boolean | `false` | 桌面小部件是否默认遮蔽释义，需点按原地揭晓（本机专属） |
| `it_jp_cards_prefs` | `widget_show_kana` | Boolean | `true` | 桌面小部件是否显示假名读音（本机专属） |
| `it_jp_cards_prefs` | `widget_auto_rotate_enabled` | Boolean | `true` | 桌面小部件是否随系统更新周期自动轮换下一张词卡（本机专属） |
| `it_jp_cards_prefs` | `widget_cards_mutation_seq` | Long | `0` | 桌面小部件后台直接修改 `study_cards.json` 时的递增版本号（`StudyViewModel` 在 `ON_RESUME` 与深链打开时比对并原子重载，同时触发本地文件夹防抖同步） |
| `it_jp_cards_widget_prefs` | `widget_card_id_<id>` / `widget_card_index_<id>` / `widget_revealed_<id>` / `widget_last_rotate_<id>` | String/Int/Boolean/Long | `""`/`0`/`false`/`0` | 桌面小部件各实例锁定词卡 ID、轮播游标、主动回忆揭晓状态与上次自动轮换时间戳（移除实例时于 `onDeleted` 自动清理） |

### 本地同步文件夹快照协议与智能合并（`LocalFolderSyncCodec.kt` & `LocalFolderSyncStorage.kt`）

- **零新依赖、零敏感权限的 SAF 单目录授权**：通过系统 `ActivityResultContracts.OpenDocumentTree` 仅向用户主动选择的单个可见文件夹申请持久化读写权限（`takePersistableUriPermission`），无需申请 `READ_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE`，亦无需引入 Google OAuth 或云端 SDK；用户可自由配合 Syncthing、FolderSync、DriveSync、坚果云或 USB 拷出实现跨设备同步。
- **两代滚动备份与损坏自愈**：目录内写入固定文件名 `it_jp_cards_sync_latest.json`，每次覆盖前先将旧版滚动备份至 `it_jp_cards_sync_prev.json`；读取时若 `latest` 损坏或解析失败自动回退至 `prev`，并实施 15 MB 大小熔断与 `schema_version` 结构校验。
- **安全边界（严格排除密钥与设备绑定项）**：快照包含 `cards`（全部已学词卡与 SRS/收藏/备注）、`deleted_card_tombstones`、`custom_offline_deck`、`offline_queue` 及 `settings`（含 `ai_custom_daily_limits`），**严格不包含 `it_jp_cards_secrets` 中的 `gemini_api_key`**、本机 `tts_preferred_voice_id` 与本地 TTS 音频缓存。
- **确定性智能合并与触发时机**：
  - 词卡按归一化 `targetTerm` 合并：`reviewCount` / `wrongCount` 取较大值，SRS 排期与掌握态取较新的 `lastReviewedDate`，收藏与个人备注取较新的 `effectiveUpdatedAtMillis`，90 天墓碑可正确同步删除；自建库与 AI 缓冲池取并集去重（缓冲池自动剔除已学词条）；常规设置按较新的 `settingsUpdatedAtMillis` 整体覆盖。
  - 触发链路：应用冷启动自动同步 → `ON_RESUME` 间隔 >= 15 秒轻量检测文件修改时间（有外部更新才拉取合并）→ 词卡/词库/设置变更后 4 秒防抖自动落盘 → 备份弹窗一键「立即同步」（全链路受 `folderSyncMutex` 互斥保护）。

---

## 5. Gemini API 集成与三层离线优先流转

### Gemini REST 调用（`GeminiApiClient.kt`）

- 生成端点：`https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`（通过请求头 `x-goog-api-key` 传递 API Key，不拼接在 URL Query 中）。
- 模型发现端点：`GET https://generativelanguage.googleapis.com/v1beta/models?pageSize=100`（`fetchAvailableModels()`，支持 `nextPageToken` 最多 3 页分页；解析 `outputTokenLimit` / `inputTokenLimit`，自动过滤仅保留支持 `generateContent` 的现役 Gemini 文本模型，剔除已停服 `1.x/2.x` 及 `embedding/tts/imagen/veo/aqa/robotics` 等专用模型，按 Flash 优先排序）。
- 动态超时、`MAX_TOKENS` 截断检测与 429 限流识别：连接 20s / 读取按模型档位动态设为 `60s / 75s / 95s / 120s`（统一经由 `executeGenerateContent()` 执行与错误映射）；`CardJsonCodec.parseGeminiResponseBody` 在 `finishReason == "MAX_TOKENS"` 时返回中/日双语截断提示；遇到 `HTTP 429` 抛出专用 `GeminiRateLimitException`，由 `StudyViewModel` 自动将该模型当日剩余免费额度校准为 `0` 并弹出顶部警示提示。
- **结构化输出与大批量防注水保证**：随机出题（`generateCards`）与粘贴原文精解（`generateCardsFromSourceText`）共用 `buildCardsResponseSchema()`，均设置 `generationConfig.responseMimeType = "application/json"` 及严格 `responseSchema`；当单次请求 `>= 10` 张时，Prompt 自动附加去重防注水约束，避重窗口扩至 `MAX_AVOID_TERMS = 120`。
- **今日大批量 5+溢流路由 & 动态预缓存**：今日页点击 AI 联网生成超过 `5` 张（如 10 / 15 / 20 张）时，仅消耗 **1 次 API 调用**，由 `StudyCardOperations.deduplicateBatchAndSplit` 全量去重并将前 `5` 张（`TODAY_AI_IMMEDIATE_LIMIT`）直接并入今日学习、余下新卡自动追加至 `offline_queue.json` 供后续离线免费抽卡；设置页「高级与数据维护」一键预缓存默认采用当前模型的 `effectivePrefetchCount`（10 / 12 / 15 / 20 张）。
- **粘贴原文与多模态截屏识图自主解析 + 先审后存（`generateCardsFromSourceText` & `generateCardsFromImage`）**：文本模式使用较低温度（`0.45`）与 `MAX_PASTE_SOURCE_CHARS = 3_500` 上限；识图模式经零依赖 `ImagePayloadEncoder` 双轨解码（API 28+ 原生 `ImageDecoder` 单次读流/EXIF 自动校正 + API 24–27 双通 `BitmapFactory` 回落、透明 PNG 白底填充、常规图长边 `1600px` / 超长滚动截屏按像素预算放宽至 `3200px`、三档 JPEG 质量 `84 → 68 → 55` 与 Base64 编码）后通过 Gemini 多模态 `inlineData` 一次调用直接识别日语技术截图/式样书拍照并复用 `buildCardsResponseSchema()` 提取词卡（零 ML Kit、零存储权限）。两种模式均由模型按知识密度自主决定提取数量（上限受模型 `maxPasteExtractCards` 约束：8 / 10 / 12 / 15 张），结果先暂存至 `pendingParsedCards` 并拉起双语 `ParsedCardsReviewSheet` 勾选确认后再入库。
- **单卡原地重生成例句/剖析/微测验（`regenerateCardExampleAndBreakdown`）**：接收目标闪卡与可选用户场景偏好提示（`focusHint`，上限 120 字），在 Prompt 中显式规避旧例句并通过严格 `responseSchema` 返回 `example_sentence`、`example_kana`、`example_translation`、`logic_breakdown` 与 `quiz` 五字段；由编辑表单展示草稿供用户预览调整后再确认保存，保存时刷新 `updatedAtMillis`、按需重置该卡旧自测作答记录并触发本地与文件夹防抖同步。
- **方案 B：451 词专题包按需预缓 Gemini 真人语音（`startTopicPackAudioPrecache` & `precacheClipWithGemini`）**：`OfflineCardRepository.loadExpansionTopicPacks()` 加载 5 个 N2–N1 专题包，`JapaneseTtsManager.computeTopicPackAudioCoverage()` 统计每包已覆盖（内置 `.m4a` + 已缓存 `gm_*.wav`）与待缓存片段数；点击预缓后串行跳过已覆盖片段、对缺失片段按 280ms 礼貌间隔调用 Gemini 原生 TTS 并仅落盘 `gm_*.wav`（绝不缓存免 Key Google MP3），遇到手动停止、断网或 `GeminiRateLimitException`（HTTP 429）时立即安全暂停并保留全部已完成片段，下次点击自动断点续缓。
- **SRS 柔和阶梯降级（`StudyCardOperations.computeSoftBackoffReviewCount`）**：随堂自测答错不再将高阶段 `reviewCount` 粗暴清零，而是采用阶梯减半（`reviewCount / 2`，如 5→2、3→1）并立即设为今日到期；手动取消已掌握仅温和回退 1 级（`(reviewCount - 1).coerceAtLeast(0)`），兼顾遗忘纠错与长期学习成就感。
- **自动避重与本地额度记账**：每次随机生成、原文精解、识图提取、预缓存或今日小结调用成功后，自动累计对应模型的当日已用次数，并在剩余偏低（`<= 3` 或 `<= 20%`）或归零时触发 `StationeryToastHost` 顶部警示胶囊；同时每次制卡均提取最近最多 120 条已学词条传入 Prompt 避重名单。
- **今日小结缓存指纹**：`StudyViewModel.buildSummaryFingerprint(todayCards)` 基于 `"${card.id}:${card.isMastered}"` 拼接；若今日卡片列表与掌握状态未变化，再次打开弹窗直接复用缓存，不重复消耗 API；若处于离线模式，则自动降级展示本地重点词条清单。

### 三层离线优先抽卡优先级（`OfflineCardRepository.drawOfflineCards`）

日常抽卡默认优先走离线词库（零等待、零 API 消耗）：

1. **Pass 1 & 2（AI 通勤缓冲池）**：优先从 `offline_queue.json` 抽取匹配当前 `StudyScenario` 且未学过的卡片，不足再抽取缓冲池中任意未学卡片。
2. **Pass 3（自建 500+ 离线词库）**：若张数仍不足，从用户导入的 `custom_offline_deck.json` 中先按场景随机抽取未学卡片，再从剩余未学卡片中随机补足。
3. **Pass 4（内置 1,000 张精选库）**：若仍不足，从 `assets/offline_it_jp_deck.json` + `assets/decks/*.json` 中先按场景随机抽取、再任意未学随机补足。
4. 所有抽出的卡片均重新赋予 `UUID`、`createdDate = todayDate`、递增的 `createdAtMillis` 与 `isMastered = false` / `isFavorite = false`，并同步写回剩余缓冲池与主卡片库 `study_cards.json`。

---

## 6. 权限与系统集成（`AndroidManifest.xml`）

- `INTERNET` / `ACCESS_NETWORK_STATE`：安装时普通权限，用于 Gemini API 请求与 `NetworkMonitor`。
- `POST_NOTIFICATIONS`：Android 13+ 运行时权限，在 `SettingsScreen` 开启每日提醒或发送测试通知时动态申请。
- `RECEIVE_BOOT_COMPLETED`：配合 `BootReminderReceiver` 在设备重启、修改时间或时区后重新调度每日学习提醒。
- `<queries>` 声明 `android.intent.action.TTS_SERVICE` 与 `<package android:name="com.google.android.tts" />`：确保 Android 11+ 包可见性下可优先检测并绑定 Google 语音服务原生高清日语引擎。
- **零权限系统分享与选图入口**：`MainActivity` 声明 `ACTION_SEND`（`text/plain`、`image/*`）与 `ACTION_PROCESS_TEXT`（`text/plain`）意图过滤器，并在今日页挂载零存储权限 Android Photo Picker（`ActivityResultContracts.PickVisualMedia`），完全符合 Google Play 最小权限规范。
