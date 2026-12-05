# 视觉设计、布局规范与 UI 流转动画手册

本文档记录「IT 日语随身卡」已确立的美学方向、组件布局结构与动效物理参数。后续开发新增页面或改造控件时，**必须遵循本规范以保持整体高级感与一致性**；每次改动 UI 或动效后须按 [`AGENTS.md`](../AGENTS.md) 自动同步更新本文档。

---

## 1. 视觉美学定位

- **主题气质**：**Tokyo Tech Stationery（东京科技文具风）** + **Xiaomi HyperOS 4 精致磨砂层次**。
- **核心原则**：克制、高信噪比、低饱和度语义色、极细描边与柔和大气光晕；**严禁使用廉价高饱和纯色粗顶条、粗左竖条、过度阴影、厚重堆叠卡片或花哨渐变**。
- **应用图标**：使用 `res/drawable/ic_launcher_foreground_layer.png`（按 Android `108dp` 标准画布严格预留安全区，主体双层卡落在 `72dp` 可视区中心约 `67%`，确保在小米 HyperOS 圆角方形/超椭圆、圆形及纯方形遮罩下均完整无裁切）、温润陶瓷白微渐变底 `ic_launcher_background.xml`（`#FFFFFF → #EEF3FA`，极简浅色 Xiaomi HyperOS 4 原生风格）、Android 13+ / HyperOS 单色主题图标 `ic_launcher_monochrome.xml` 及全分辨率 `mipmap-*/ic_launcher*.png`（HyperOS 4 绸缎磨砂玻璃双层叠卡 + 暖珊瑚日式书签扣 + 浮雕 `< あ >` 标志；应用内复用同比例 `app_icon_hyperos4_pro.png` 收纳于设置页顶部 `SettingsOverviewHeader` 36dp 细描边圆角方形品牌标）。

---

## 2. 色彩与排版系统

### 主题配色（`ui/theme/Color.kt` & `Theme.kt`）

- 默认 `dynamicColor = false`，始终使用精心调教的品牌双主题色板（支持设置页切换 跟随系统 / 浅色 / 深色，并同步 `WindowCompat` 状态栏与导航栏明暗图标及 `windowBackground`）：
  - **浅色（Tokyo Tech Stationery）**：主色靛蓝 `#1E3A8A`、辅助色薄荷青 `#0F766E`（已掌握/正确反馈）、强调色暖珊瑚 `#C84B31`（解析/待复习）、和纸米白背景 `#F6F7FB`、纯白卡片 `#FFFFFF`、极细冷灰描边 `#D5DCE8`。
  - **深色（Midnight Indigo-Slate）**：主色淡靛蓝 `#9FB8FF`、辅助色明青 `#5EEAD4`、强调色柔和珊瑚 `#FFB4A3`、午夜蓝灰背景 `#0E131F`、卡片表面 `#131927`。
- **冷启动零割裂衔接（XML + 系统 SplashScreen + Compose 首帧对齐）**：`values/themes.xml`（`DeviceDefault.Light.NoActionBar`）与 `values-night/themes.xml`（`DeviceDefault.NoActionBar`）分别绑定 `app_window_background`（`#F6F7FB` / `#0E131F`）与 Android 12+ `windowSplashScreenBackground`，`AppThemeManager` 同步系统每应用夜间模式，`MainActivity` 在首帧前设置匹配主题的 `SystemBarStyle`、`windowBackground` 与 `OnPreDrawListener`（350ms 安全超时），且 `ItJapaneseCardsRoot` 以 `viewModel.uiState.value` 为同步初值，确保从系统启动窗直达内容零黑屏、零先暗后亮闪烁。

### 四大职场场景语义色（`ui/theme/ScenarioStyle.kt`）

所有闪卡顶栏极光光晕、分类圆点胶囊、例句高亮底色及历史标签均通过 `scenarioColorTokensFor(category)` 统一获取（自动适配深浅色）：

| 场景关键词 | 视觉色系 | 浅色 Accent | 深色 Accent |
| --- | --- | --- | --- |
| 障害報告 / 原因 / Bug | Warm Coral-Rose（暖珊瑚） | `#C84B31` | `#FF8A70` |
| コード / 設計 / 注释 | Cool Teal-Emerald（冷青绿） | `#0F766E` | `#5EEAD4` |
| Teams / 確認 / Slack | Refined Amber-Ochre（琥珀金） | `#D97706` | `#FBBF24` |
| 仕様書読解 / 默认 | Deep Indigo（深靛蓝） | `primary` | `primary` |
| 收藏夹 / 星标（`favoriteColorTokens()`） | Warm Amber-Gold（暖琥珀金） | `#D97706`（底 `#FEF3C7`） | `#FBBF24`（底 `#47330B`） |

### 字体与字号缩放（`ui/theme/Type.kt`）

- **本地捆绑字体**（存放在 `res/font/`，不依赖 Google Downloadable Fonts）：
  - `Plus Jakarta Sans`：全部中文/日文/西文正文与标题。
  - `JetBrains Mono`：页码计数器（`MonoCounterStyle`）、日期印记（`YYYY·MM·DD`）、工作台指标数值及 `labelSmall`。
- **大字模式**：`ReadingFontScale.STANDARD (1.0f)` 与 `LARGE (1.16f)`，通过 `TextStyle.scaledBy(scaleFactor)` 按比例放大卡片阅读区文字与行高。
- **日语汉字正上方注音（振假名 / Ruby，`JapaneseFuriganaAligner.kt` & `FuriganaText.kt`）**：
  - **全应用统一启用**：主闪卡（核心词条 + 现场例句高亮）、历史复习列表、收藏夹列表、词库浏览器列表、原文解析先审后存弹窗（词条 + 展开例句）、今日小结重点词条及设置页「显示与语言」实时字号预览全部统一采用汉字正上方振假名排版，直接取代旧版独立假名行；桌面小组件因 Android 原生 `RemoteViews` 限制保留独立假名行。
  - **严格仅汉字注音 + JIS 借位（Overhang）**：仅在汉字块正上方标注小号平假名（基线精确对齐、日语禁则换行、英文缩写与数字不拆行），平假名、片假名（如 `ユーザー` / `フィックス`）、IT 英文缩写（如 `API` / `DB` / `PM`）、数字与标点上方自然留空；当振假名略宽于汉字且邻接无注音假名/标点时，允许振假名向邻位适度借位（最高 `68%` 邻宽），消除正文断层空白。
  - **收紧行高与动效联动**：沿用现有全局 `showKana` 开关（无额外设置开关）；关闭时振假名平滑淡出并同步收紧行高（`rubyProgress: 1f ↔ 0f`，自动尊重 `LocalReducedMotion`），让自测读音时版面更加紧凑干净。

---

## 3. 核心布局约束（去全局顶栏大视口 & 高级感页面规范）

### 全局无常驻 TopAppBar 策略（`MainActivity.kt` & `KanaTogglePill.kt`）

- `MainActivity` 的 `Scaffold` **不设常驻全局 `TopAppBar`**，状态栏安全区由 `Scaffold` 的 `innerPadding` 统一承接，底色与全应用和纸/午夜背景自然融合，为全部页面释放约 **64dp** 垂直视口高度。
- 全局假名开关抽象为紧凑的 `KanaTogglePill`（动态发光圆点 + 语义化无障碍开关 + `testTag("global_kana_toggle")`），并配套同源设计语言的 `RecallMaskTogglePill`（`testTag("recall_mask_toggle")`）与 `QuickSwipeTogglePill`（`testTag("quick_swipe_mode_toggle")`），按场景就近挂载：
  - **今日卡片 / 收藏夹与历史到期 SRS 专享复习模式**：三枚高频阅读辅助开关（`假名` / `遮罩` / `划卡`）统一收拢在底部悬浮学习底坞（`TodayFloatingStudyDock` / `favorites_floating_dock`）右侧（`compactDock = true`，`>= 48.dp` 触控热区），单手拇指无需够顶栏即可一键操作。
  - **历史单卡复习模式 / 词库预览模式**：统一采用无框和纸返回顶行（淘汰旧版深色反色横条），右侧并列挂载浅色 `KanaTogglePill` 与 `RecallMaskTogglePill`。
  - **收藏夹列表 / 历史复习页**：顶部 42dp 紧凑单行搜索工具栏右侧挂载 `KanaTogglePill`。

### 今日卡片页极简大视口规范（`TodayCardsScreen.kt` & `TodayGeneratorPanel.kt` & `WeeklyTrendChart.kt`）

为把 80%+ 首屏高度还给主闪卡并消除顶部层叠压迫与底部双层实心厚栏，今日页采用「无框顶行 + 单槽位微条 + 悬浮底坞 + 双底部弹窗」结构：
- **极简无框顶行 + 3dp 进度发丝线**：左侧展示 `今日 x/y` 进度文字与 `WeeklyTrendChip`（点击弹出七日趋势底部弹窗），右侧保持克制入口——有卡时新增轻巧「盲听」开关胶囊（`CommuteAutoPlayToggleButton` / `commute_autoplay_toggle`，播报时切换为 `StationeryAudioWave` 实时声波）、`小结` 轻胶囊与强调态 `抽卡` 主胶囊（全员满足 `>= 48dp` 触控高度），下方紧贴 `3.dp` 极细圆角进度发丝线，兼顾 360dp 窄屏呼吸感。
- **通勤盲听悬浮迷你控制条（`CommuteAutoPlayControlBar`）**：开启盲听连播后，于底部悬浮学习底坞上方以 `AnimatedVisibility` 优雅展开一条 `0.85dp` 细描边 `RoundedCornerShape(16.dp)` 紧凑控制条（`commute_autoplay_bar`），首行展示实时声波、当前播报阶段（朗读词条 / 停顿 / 朗读例句 / 切换下一张）与重复进度（`x/2`）及停止按钮，次行横向排列「仅待复习 / 1×·2× 重复 / 队列循环」三枚本机持久化微胶囊；在用户手动滑动翻页、切 Tab、息屏或电话/导航抢占音频焦点时自动礼让暂停并收起。
- **单槽位智能状态微条（杜绝多横幅叠压）**：同一时刻最多展示 1 条轻量单行微条——存在到期 SRS 卡片时优先展示 `today_due_review_banner`（「待复习 N 张 · 错题 M · 去复习 →」，离线时仅在同行附 `· 离线`）；无到期且离线时才展示 `offline_status_banner`。
- **双底部弹窗承载（永不挤压主闪卡）**：
  - **「抽取今日卡片」底部弹窗（`GeneratorBottomSheet`）**：`RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)` + `SettingsSheetContainer`（右上「查词库 →」快捷胶囊）；模式切换（「离线抽卡 / 粘贴原文」）与张数选择均统一使用 `StationerySegmentedControl` 轻胶囊分段器——已移除 1/3 张选项，张数档位随当前所选 Gemini 模型自动适配（`5/8/10`、`5/8/12`、`5/10/15`、`5/10/20`），下方展示单行模型档位说明（`generator_batch_tier_hint`），当批量大于 5 张时 AI 按钮文案自动切换为「AI 生成 N 张（5 张学 + 余下缓冲）」；切换至「粘贴原文」后不再显示手动张数选择器，改为轻量「AI 自动提取（最多 N 张）」提示行（`paste_auto_mode_hint`），并在主提取按钮下方提供细描边「选截屏 / 拍照识图制卡」按钮（`pick_image_extract_button`，零权限 Photo Picker，加载时 `ShimmerFlashcard` 切换至 `isImageAnalysis = true` 专属提示），生成后统一进入先审后存；在线且已配置 API Key 时，在两种模式下均就近展示可点击的免费额度内联微条（`generator_ai_quota_strip`，含语义状态圆点、当前短模型名与 `JetBrains Mono` 剩余次数，点击直达设置页调整模型或额度）。
  - **「原文/截屏解析先审后存」底部弹窗（`ParsedCardsReviewSheet`）**：`RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)` 全双语（简体中文 / 日本語）模态列表，顶栏展示共解析张数、带 `RollingCounterText` 与语义合并的已选计数胶囊（`parsed_review_selected_count`，注意 `.testTag(...)` 必须置于 `.clearAndSetSemantics` 之前）及全选/清空按钮；候选词卡延续 `0.85dp` 细描边和纸风格（未勾选淡化至 `0.60f` 透明度），分类胶囊采用 `weight(1f, fill = false)` 防截断确保「库中已有 / 登録済」重复徽标在 `320dp` 窄屏始终单行完整可见，点击卡片原地 `AnimatedVisibility` 展开完整例句/高亮、暖珊瑚逻辑剖析与精简自测题预览并支持一键 TTS 试听；底部吸底固定「自动加入收藏夹」开关与「放弃（保留原文草稿）/ 加入今日学习（N 张）」双键操作栏。
  - **「学习趋势与洞察」双视图底部弹窗（`WeeklyTrendBottomSheet` & `LearningInsightsSection`）**：顶部通过 `StationerySegmentedControl`（`trend_sheet_tab_segmented`）在「近 7 天」与「学习洞察」间丝滑切换并支持纵向滚动——「近 7 天」保留 3 列等宽统计条（连续学习 / 本周掌握 / 日均掌握）+ 64dp 高平滑曲线图 + 7 日进度环；「学习洞察」（`learning_insights_panel`）延续 `0.85dp` 极细描边和纸分块，依次呈现 3 列累计进度（总掌握率 / 累计已学 / 活跃天数）、四大 IT 职场场景语义色掌握率水平进度条（`insights_scenario_section`）、未来 7 天 SRS 到期负荷预测柱图（`insights_srs_forecast_section`）及可点击直达复盘的 Top-5 高频错题列表（`insights_top_mistakes_section`）。
- **悬浮式学习底坞（`TodayFloatingStudyDock`）**：取消紧贴全局 `NavigationBar` 的实心全宽底栏，改为左右内缩 `14.dp`、底部留白 `10.dp` 的 `RoundedCornerShape(22.dp)` 极细描边悬浮药丸坞；左侧 `< 1/5 >` 滚动页码导航，中部 `0.75dp` 竖向发丝分割线，右侧统一排列 `假名`、`遮罩`、`划卡/滑页` 三枚同构轻开关。
- **空状态主次规范（`EmptyTodayState`）与冷启动防闪空态占位（`InitialTodayLoadingPlaceholder`）**：`uiState.isLoadingInitial == true` 期间主内容区处于 `TodayBodyMode.LOADING`（并抑制状态微条），配合 `MainActivity` 的 Splash 首帧停留与极慢盘兜底静谧文具占位卡片（`today_initial_loading_placeholder`，离开 `LOADING` 走 120ms/80ms 轻快淡出），绝不误闪空状态；真实无卡时空状态取消底部反直觉全宽小结栏，主视觉聚焦「抽取今日 N 张」主按钮，下方仅保留「自定义 / 粘贴原文」与「今日小结」两个轻文字入口。

### 双段式编辑感闪卡（`FlashcardView.kt` & `FlashcardSections.kt`）

```text
┌──────────────────────────────────────────────┐  RoundedCornerShape(24.dp) + 1dp 极细描边
│ [右上角径向微光 + 极细同心建筑弧线 drawBehind] │
│ ● 分类磨砂胶囊 [错×N] 2026·11·27 (✎)(☆/★)   │  ← 顶部词条固定区 (flashcard_term_header)
│   き   わ                                    │    分类胶囊启用 weight(1f, fill = false) 保障 360dp 窄屏安全
│ 切り分け（汉字正上方振假名，关闭收紧行高）(🔊) │    右上角已学卡附克制编辑按钮 (edit_card_button) + 琥珀星标钮
│ 中文精准释义（开启遮罩时显示「点击揭晓」）     │    点击编辑在根部唤起 CardEditorBottomSheet（含 AI 一键换例句）
├╌╌╌╌╌╌╌╌╌ 羽化渐变分割线（滚动时加深） ╌╌╌╌╌╌╌╌┤
│ [向下滚动时顶部渐显 10dp 柔和阴影]            │  ← 底部独立滚动区 (Modifier.weight(1f), flashcard_scrollable_body)
│  ░ 例文（振假名+目标词圆角高亮，柔和无框+TTS）░│    去「框套框」：内部例句/剖析/备注/未答选项均采用无框柔和底色
│  ░ 逻辑剖析（极浅暖珊瑚无框块）           ░  │    Card.id 切换时自动 reset scrollTo(0)
│  ░ 随堂自测（未答无框浅底，作答后亮语义细框）░│
│  ░ 项目备注（无框单行轻提示 / 点击内联编辑）░ │
│  [ 滑页态：全宽掌握按钮 / 划卡态：提示+胶囊 ] │
│           [ ⬇ 下滑查看自测 ]（底部柔光胶囊）  │  ← 内容未触底时显示，点击平滑滚至底部
└──────────────────────────────────────────────┘
```

- **闪卡原地微调编辑 + AI 单卡换例句弹窗（`CardEditorBottomSheet`）**：于 `MainActivity` 根部统一挂载，`RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)` + `imePadding()`；顶部锁定目标词条并内置紧凑「AI 重生成例句与剖析」卡片（可选场景偏好提示输入框 + `card_editor_ai_regen_button`，返回草稿后自动回填例句/假名/译文/剖析并提示配套新自测将随保存生效），下方提供预设分类胶囊与各字段微调文本框，底部固定取消/保存双键并校验释义非空。

### 收藏夹、历史复习页与专享复习视图（`FavoritesScreen.kt` & `HistoryScreen.kt` & `HistoryComponents.kt` & `FavoritesReviewView.kt`）

- **历史复习页（`HistoryScreen.kt` & `HistoryComponents.kt`）**：
  - **紧凑顶部工具区**：顶部固定区精简为「42dp 细描边搜索胶囊 + `KanaTogglePill` + 全库胶囊」单行工具栏与「单排 5 态轻胶囊（全部 / 到期 / 错题 / 待复习 / 已掌握）+ 右侧固定可折叠『场景』抽屉触发胶囊」，展开时呈现带场景语义色圆点的四大职场场景胶囊（选中某场景时即使收起抽屉也在触发钮上回显场景色圆点与短名）；
  - **可随列表滚走的微光档案概览卡（`HistoryArchiveOverviewCard`）**：作为 `LazyColumn` 首项随手势平滑滚走释放列表视口，融合右上角径向微光与极细同心弧线、SRS 到期主入口按钮及底部等宽档案统计行；
  - **吸顶日期分组与瘦身文具词卡**：`LazyColumn` 通过不透明背景 `stickyHeader` 按「今天 / 昨天 / YYYY·MM·DD」分组归档；单卡升级为 `0.85.dp` 极细描边和纸卡片（移除厚重阴影与顶栏重复日期），右上角仅外露高频「朗读」「星标」并将破坏性「删除」收进「更多（⋮）」下拉菜单，正文下方直接展示个人项目备注单行浅底预览与等宽 SRS 复习倒计时/逾期天数足标。
- **收藏夹列表（`FavoritesScreen.kt`）**：
  - **顶部瘦身与概览卡随列表滚走**：固定顶区收敛为「42dp 细描边搜索胶囊 + 行内 `KanaTogglePill`」与「带数字计数的轻量状态胶囊（全部 / 待复习 / 已掌握 + 条件行内重置按钮）」，去除英文全大写副标后的琥珀金微光概览卡（`FavoritesOverviewHeader`）作为 `LazyColumn` 首项随手势自然滚走让位；
  - **对齐历史页的细描边文具词卡（`FavoriteCardItem`）**：淘汰阴影 `ElevatedCard`，改用 `0.85dp` 极细描边和纸卡片（到期词卡启用暖珊瑚语义细框），具备入屏 `graphicsLayer` 14dp 轻微上浮微动效与星标轻压弹簧反馈；顶栏展示场景语义圆点胶囊 + 条件「到期 / 已掌握 / 错N」微标及右侧 `>= 48dp` 朗读与星标按钮，正文下方展示单行浅底个人项目备注预览与底部等宽 `YYYY·MM·DD · SRS 排期/逾期` 足标。
- **收藏夹 & 历史到期 SRS 共用专享复习视图（`FavoritesReviewView.kt`）**：
  - **极简无框返回顶行 + 盲听开关 + 3dp 进度发丝线**：无框圆角返回按钮 + 完整标题（`bannerTestTag` 保留）+ 右侧轻巧「盲听」开关胶囊（`CommuteAutoPlayToggleButton`）与等宽已掌握进度徽章（`x/N`）及下方 `3dp` 圆角进度发丝线；开启盲听时于底部底坞上方同步展开 `CommuteAutoPlayControlBar`。
  - **同步今日页的悬浮学习底坞（`favorites_floating_dock`）**：底部以 `RoundedCornerShape(22.dp)` 留白细描边悬浮药丸坞承接 `< 1/N >` 滚动页码导航与单手 `假名 / 遮罩 / 划卡` 三枚等高开关，与全局 `NavigationBar` 呼吸分离，主体继续复用 `HorizontalPager` + `SwipeableMarkCard` + `FlashcardView`。

### 桌面小组件与长按图标快捷菜单规范（`widget_daily_study*.xml`、`shortcuts.xml`、`DailyStudyWidgetProvider.kt`、`SettingsWidgetSheet.kt`）

- **单组件三档自适应布局（零依赖纯原生 `RemoteViews`）**：API 31+ 通过 `RemoteViews(Map<SizeF, RemoteViews>)`、旧版通过 `AppWidgetOptions` 自动切换三档形态，用户拖拉小部件边界无缝变形：
  - **2×2 紧凑随身卡（`widget_daily_study_compact.xml`）**：顶行场景圆点 + 紧凑进度、中部日语词条 + 条件假名 + 释义/遮罩胶囊、底行「✓ 掌握」「🔊 离线发音」「→ 换一词」快捷条与极细进度线。
  - **4×2 黄金随身卡（`widget_daily_study.xml`）**：顶行场景圆点 + 词源/状态标签 + 今日进度 + 到期角标、中部大号词条 + 假名 + 释义/遮罩胶囊、底行「✓ 已掌握 / ✓ 已达标」药丸 + `★/☆` 收藏 + `🔊` 离线发音 + 「换一词」胶囊 + 底部薄荷青进度发丝线。
  - **4×3+ 沉浸学习大卡（`widget_daily_study_large.xml`）**：在 4×2 基础上展开柔和无框现场例句盒（`bg_widget_example_box`：日语例句 + 释义，主动回忆未揭晓时自动收起译文）与单行个人项目备注预览，底部升级为「✓ 已掌握」+ `★` + `🔊` + 「上一词 / 换一词」双向导航。
- **三种外观质感（浅/深色自动适配）**：通过 `values/colors.xml` & `values-night/colors.xml` 驱动 `和纸微光（STATIONERY）`、`轻透磨砂（HYPER_GLASS）` 与 `纯净高对比（HIGH_CONTRAST）` 三套 `bg_widget_card*.xml`，搭配 Android 12+ 系统选择器实时预览布局 `widget_daily_study_preview.xml`。
- **长按应用图标快捷菜单（`res/xml/shortcuts.xml`）**：长按桌面图标直出 3 项定制矢量图标快捷动作——**快捷抽卡**（直达今日页离线抽卡弹窗）、**原文解析**（直达今日页粘贴原文模式）、**添加小部件**（直达设置页小部件弹窗并同步唤起系统固定弹窗）。

### 设置页极简值回显与分层规范（`SettingsComponents.kt` & `SettingsScreen.kt` & `SettingsWidgetSheet.kt` & `SettingsTtsAndApiSections.kt` & `SettingsDataAndReminderSections.kt`）

- **单行品牌状态栏（`SettingsOverviewHeader`）**：瘦身为紧凑圆角细描边卡片（`RoundedCornerShape(20.dp)` + `0.85.dp` 描边 + 克制右上微光与单圈细弧），左侧展示 `36.dp` 细描边 HyperOS 4 品牌图标（深色模式下叠 7% 柔暗面纱消除陶瓷白刺眼感）、应用名与中英等宽混排统计 `已学 N · 掌握 M`（`formatMixedMonoText` 仅对数字/ASCII 段施以 `JetBrains Mono`，避免中文标点与中点间距拉扯）；右侧去重「AI 已就绪」冗余徽章——在线且已配 Key 且有词卡时展示精简掌握率徽章 `settings_header_mastery_badge`（如 `15%`，含 `semantics(mergeDescendants = true)`），仅在未配 Key（可点直达 AI 弹窗）或离线时点亮状态胶囊；卡片底缘新增 `2.5.dp` 全宽掌握进度发丝线（`settings_header_mastery_bar`）。
- **首页 3 大极简值回显分组（`SettingsSectionHeader` + `SettingsGroupCard` + `SettingsValueRow`）**：
  - 遵循格式塔接近律：组间保持 `16.dp` 明确留白，分组标题贴近所属卡片仅 `6.dp`；图标徽章收敛为 `28.dp` / `8.dp` 圆角低饱和单色盒（深色采用柔和 `0.62f` 容器底 + 极细边框）；组内分隔线 `SettingsInsetDivider` 严格对齐标题左缘（`start = 56.dp`、`0.55.dp` 极细线）。
  - **右对齐发丝基准线与等高行律**：`SettingsValueRow` 统一为 `54.dp` 行高（无 `trailing` 时 `vertical = 10.dp`，含 `48.dp` 交互 `trailing` 时 `vertical = 3.dp`，消除每日提醒行异常拉高）；标题按自然宽度展示（上限 `156.dp`、`15.sp`），右侧值容器使用 `Modifier.weight(1f)` + `Alignment.End`，彻底锁死所有行末 `>` 箭头紧贴右缘垂直成一条直线，消除悬浮悬空箭头与长状态截断；值回显统一经 `formatMixedMonoText` 渲染（中文字体干净紧致，数字/模型号保持等宽精度）。
  - 所有设置行采用「单行标题 + 智能精简值回显（Value-Echo）+ 贴边右箭头」：
    - **学习体验**：`显示与语言`（经 `formatDisplayAndLanguageSummary` 智能去重双「跟随系统」，如 `跟随系统 · 1.0×`、`自动 · 1.16× · 日本語`、`深色 · 1.0× · 中文`） / `日语语音`（回显 `内置离线 · 0.92×` + 右侧外层 `48.dp` 触控热区包内层 `30.dp` 试听圆钮，杜绝波纹裁切） / `每日提醒`（单行融合 `48.dp` 热区包轻量时间胶囊 `08:30` 与统一 `StationerySwitch`） / `桌面小部件`（回显 `已添 N 个 · 智能` 或 `未添加 · 智能`，已添加时附薄荷青状态圆点）。
    - **AI 与词库**：`Gemini AI 引擎`（按额度状态着色语义圆点 + 紧凑回显 `3.5-flash-lite · 16/20`，耗尽时暖珊瑚高亮 `3.5-flash-lite · 已用尽`，未配 Key 显示 `未配置`） / `全部词库`（回显 `待学 X/Y`，直达全屏 `DeckBrowserScreen`）。
    - **数据与维护**：`备份与同步`（未绑定回显 `N 张本地`；已绑定按同步状态着色语义圆点并动态回显 `自动同步 · 刚刚 / HH:mm`、`同步中…`、`权限失效` 或 `同步异常`） / `高级与数据维护`（动态回显缓冲/自建/缓存摘要或 `词库 · 清理`）。
- **高频底部弹窗与控件细节统一（`ModalBottomSheet` + `SettingsSheetContainer` + `SettingsSheetSectionLabel` + `StationerySwitch`）**：
  - 全设置体系弹窗与二级页统一采用 `SettingsSheetSectionLabel(title, trailing)` 渲染段标（同步修复备份弹窗内原 `SettingsSectionHeader` `fillMaxWidth()` 挤压右侧状态徽章的隐患）、统一采用 `StationerySwitch`（`0.84f` 精致比例 + 统一深浅色轨道边框 + 内置轻触觉）与统一 `14.dp` 主 CTA 圆角。
  - **显示与语言弹窗（原「外观与字号」）**：顶部附带迷你日文词条实时字号预览条（`切り分け · 故障定位` 随 `ReadingFontScale.multiplier` 实时缩放，中文释义保持不变以契合双语学习边界），下方依次承接「界面语言（`跟随系统 / 中文 / 日本語`）」「主题外观」「卡片字号」三组 `StationerySegmentedControl`，切换语言即刻热刷新全应用 UI 且不重建 Activity、不中断当前学习进度。
  - **日语语音弹窗**：顶部单行紧凑状态条（`内置离线 · N 条` + `新词补充 · 引擎`，经 `formatMixedMonoText` 混排）与右上试听按钮，下方提供语速与补充引擎分段选择器（自动隐藏不可用的本机系统引擎）、渐进披露的 Gemini/本机音色下拉框（未配 Key 时提供单行可点击跳转 AI 配置条）及条件缓存清理行。
  - **桌面小部件配置弹窗（`SettingsWidgetSheet.kt`）**：顶部在柔和氛围壁纸底板上内嵌可点击交互的实时迷你 4×2 小部件预览卡（实时响应词源队列、三种外观质感、假名开关与主动回忆遮罩点按揭晓），下方依次为已添状态条、词源队列 4 态分段器、外观质感 3 态分段器、桌面学习辅助 3 项 `StationerySwitch` 分组卡、`48dp` 全宽「一键添加到桌面 / 再添加一个到桌面」主按钮及针对 HyperOS 等定制桌面的柔和手动添加指引盒。
  - **Gemini AI 配置弹窗（`SettingsAiConfigSheet.kt`）**：支持 `imePadding()` 自动避让软键盘，内置 API Key 输入框（含显隐切换）、标题行「联网拉取」一键同步账号可用模型胶囊（带加载指示与实时同步角标）、现役 Flash/4 预设与实时模型下拉（副行合并展示能力标签、单次批量上限如「单次上限 15 张」、实测输出 Token 如 `64K out` 与参考 RPD）+ 自定义模型 ID 展开项、独立 `AiQuotaSummaryCard` 免费额度仪表卡（`0.85dp` 细描边、`formatMixedMonoText` 混排计数、`3dp` 语义进度发丝线、太平洋时间重置说明与可折叠的 20/50/100/250 预设+自定义上限/归零校准面板），以及统一 `14.dp` 圆角保存按钮（置空已有 Key 时弹出 `CLEAR_API_KEY` 确认弹窗）。
  - **备份与同步弹窗（`SettingsBackupSheet.kt`）**：分为两区——上方为 `0.85dp` 细描边「本地文件夹自动备份」文具主卡片（`SettingsSheetSectionLabel` 同行展示状态徽章；未绑定展示引导说明、3 枚同步范围微胶囊含薄荷青「不含 API Key」标识与「选择同步文件夹」主按钮；已绑定展示文件夹路径、`formatMixedMonoText` 最近同步时间、自动落盘 `StationerySwitch`、权限失效/异常暖珊瑚提示条、「立即同步 / 重新授权」主按钮及「更换文件夹 / 解除绑定」双轻按钮），下方保留极简 2 行手动导出/导入 JSON 入口。
- **独立二级页「高级与数据维护」（`SettingsMaintenanceScreen`）与每日提醒选时弹窗（`ReminderTimePickerDialog`）**：
  - 维护页保持与首页一致的格式塔 `16.dp`/`6.dp` 组距节奏，通过 `AnimatedContent` + `AppMotion.stateRevealTransform()` 顺序穿透淡变 + 不透明底色层 + `clipToBounds()` 切入，并由内部 `BackHandler` 优先拦截返回键退回设置首页，集中收纳「离线词库与缓冲（三列可点库存卡 + 按当前模型动态上限展示的『预缓存 N 张 / N 枚先読み』+ 导入扩展词库 JSON）」、「工具与调试（载入 16 张示例词卡 + 发送测试通知）」及条件展示的「清理与重置（危险区）」。
  - `ReminderTimePickerDialog` 在保留紧凑时间输入的基础上，于下方融入一枚 `0.85dp` 浅底细描边「今日达标免打扰」`StationerySwitch` 卡片（`reminder_smart_skip_switch`，默认开启），无需为设置首页新增额外行即可精细控制智能提醒行为。
- **全屏二级页「词库总览与检索」（`DeckBrowserScreen.kt` & `DeckBrowserItems.kt`）**：
  - 采用不增加底栏负担的方案 A 全屏二级架构（`MainActivity` 顶层 `AppMotion.hierarchicalTransform()` 方向感知零残影穿透切入，底栏同步走 `bottomBarEnterTransition` / `bottomBarExitTransition` 平滑收起以最大化列表视口），支持由设置页、历史复习页「搜全库 / 空搜直达」及今日页抽卡面板「查词库 →」三个自然入口进入。
  - 顶部采用紧凑返回栏 + `KanaTogglePill` + 贴栏 `MasteryProgressHairline` 覆盖率进度发丝线（去独立大卡片），下方集成对齐历史/收藏页的 `42dp` 紧凑圆角搜索胶囊（聚焦时边框与图标平滑染色）、来源轻胶囊行与「学习状态轻胶囊 + 右侧独立可折叠『场景』抽屉（`deck_scenario_drawer_toggle`）」；列表项已全面对齐 `0.85dp` 极细描边文具 `Surface` 与带语义色圆点细框场景胶囊，带 `stationeryItemEntrance` 入屏浮现、实时 `StationeryAudioWave` 朗读声波、`AnimatedFavoriteStarIcon` 与快捷加入按钮；查无结果时提供「用 AI 精解生成」闭环按钮；点击卡片进入完整 `FlashcardView` 预览（已学卡支持原地编辑）与底部 `AnimatedVisibility` 双键加入底座。
- **统一危险操作弹窗确认规范（`DangerousActionDialog.kt`）**：
  - 全应用所有破坏性或消耗配额的操作均收口至 `DangerousActionConfirmDialog`（`RoundedCornerShape(24.dp)`、细语义描边、44dp 风险徽章、结构化「影响范围」明细盒、`>= 48.dp` 平衡双按钮与分层震动反馈），入场附带柔和景深上浮动画（`0.95f -> 1f` + `12dp` 上浮 + 渐显），`CRITICAL` 高危态带极克制边框呼吸脉动，二次勾选确认框带平滑颜色过渡，分两级管控：
    - `DangerLevel.CAUTION`（暖珊瑚提示）：清空大模型离线语音缓存、清空 AI 通勤缓冲池、清除已保存的 API Key、解除同步文件夹绑定（保留文件夹内已有备份 JSON 文件）、历史列表删除单张词卡（删后仍保留顶部悬浮提示胶囊撤销双重保险）、词库浏览器移除自建/缓冲池未学单卡。
    - `DangerLevel.CRITICAL`（高危红警）：清空自建离线词库、清空全部本地卡片（其中清空全部本地卡片强制启用「我已确认永久删除且无法恢复」二次勾选确认框 `danger_dialog_acknowledge_checkbox`，彻底防误触）。
- **顶部悬浮微光磨砂提示胶囊（`StationeryToastHost.kt`）**：
  - 全应用轻提示彻底摒弃默认底部白色矩形 `Snackbar`，改由挂载在 `MainActivity` 顶层的 `StationeryToastHost` 在系统状态栏安全区下方 `8dp` 居中悬浮展示（宽度 `148.dp..352.dp` 自适应内容，零遮挡今日页底部翻页控制坞与底部导航栏）。
  - **材质与语义**：浅色采用 `surfaceContainerLowest`（96% alpha）和纸微透底，深色采用 `surfaceContainerHigh`（`#232C42` 95% alpha，彻底告别深色刺眼白块）；搭配 `0.85.dp` 语义渐变细描边、左缘径向语义微光与 `26dp` 语义圆标（暖琥珀星标 / 薄荷青勾选 / 暖珊瑚删除或提醒 / 靛蓝信息）。
  - **去叉号与轻滑关闭**：去除冗余 `×` 按钮，仅删除词卡或取消收藏时在右侧展示低饱和「撤销」胶囊（带 `pressScale` 按压反馈与 `>= 48.dp` 无障碍触控热区）；支持向上轻推（阈值 `24dp`，下拉带温和橡皮筋阻尼）与左右轻扫（阈值 `56dp`）跟手关闭，松手未达阈值由 `gentleSpring()` 平滑复位；连续操作即时顶替当前提示并附轻量缩放反馈，消除队列积压延迟。

---

## 4. 全应用 UI 流转动画与细节微交互规范（`AppMotion.kt` & `MotionPrimitives.kt`）

所有页面转场、状态切换、按压反馈与触觉协同统一遵循**精密文具感（克制、丝滑、轻弹零拖沓）**，并**自动尊重 Android 系统「移除动画 / 减弱动效」设置**（通过 `LocalReducedMotion` 监听 `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`，无需在设置页增加额外开关；开启减弱动效时全部位移、旋转、微抖与无限循环动画自动降级为瞬时切换或极简淡变）。

### 统一动效 Token（`ui/theme/AppMotion.kt`）

| Token | 数值 / 定义 | 用途 |
| --- | --- | --- |
| `LocalReducedMotion` | `compositionLocalOf { false }`（由 `Theme.kt` 根部注入 `rememberSystemReducedMotion()`） | 全应用系统级减弱动效信号源（监听 `ANIMATOR_DURATION_SCALE == 0f`） |
| `EmphasizedDecelerate` | `CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)` | 入场、展开、进度推进（快启慢停，丝滑落位） |
| `EmphasizedAccelerate` | `CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)` | 退场位移、收起（干脆利落不拖泥带水） |
| `StandardEasing` | `CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)` | 颜色渐变、按钮状态形变、主题切换、胶囊切换 |
| `TAB_EXIT_DURATION` / `TAB_ENTER_DURATION` | `85ms` / `220ms`（入场 `delayMillis = 85`） | 顺序穿透淡变（Fade-Through）零残影标准时序 |
| `DURATION_INSTANT` / `FAST` / `MEDIUM` / `EMPHASIZED` | `100ms` / `180ms` / `280ms` / `360ms` | 减弱动效与常规微交互四档标准时长 |
| `pressSpring()` | `NoBouncy`, `StiffnessHigh` | 按钮/胶囊/卡片按压回弹（干净利落无多余晃动） |
| `gentleSpring()` | `NoBouncy`, `StiffnessMediumLow` | 温和回弹、滑块移动、字号预览缩放与容器过渡 |
| `snappySpring()` | `LowBouncy`, `StiffnessMedium` | 对错图标、掌握徽章、导航图标轻弹性弹出 |
| `celebrationSpring()` | `DampingRatioMediumBouncy`, `StiffnessMediumLow` | 收藏星标与全掌握庆贺徽章的克制轻弹 |
| `hierarchicalTransform(isForward, reducedMotion)` | 85ms 线性退场 -> 85ms 延时后 220ms 方向视差进场（`sizeTransform = null`） | 二级页/复习模式/抽卡模式/设置维护页的前进与返回方向感知零残影穿透转场 |
| `bottomBarEnterTransition` / `ExitTransition` | `220ms` 淡入微上浮 / `140ms` 淡出微下沉 | 进入全屏二级页（如词库浏览器）时底部导航栏平滑显隐 |
| `listPlacementSpring` | `IntOffset` `NoBouncy`, `StiffnessMediumLow` | 列表筛选/增删重排平滑位移 |

### 共享动效与分层触觉原语（`ui/components/MotionPrimitives.kt`）

| 原语 | 核心行为 | 使用位置 |
| --- | --- | --- |
| `StationeryHaptics` | 四级分层触觉：`lightTap`（高频切换/点击，轻量）、`confirm`（保存/掌握/答对/收藏，清晰确认）、`reject`（答错/危险操作，阻尼警示）、`suspend fun celebrate`（全掌握双拍庆贺节奏） | 全应用按钮、开关、自测、星标、划卡与达成反馈 |
| `Modifier.pressScale(pressedScale)` | 基于 `MutableInteractionSource` 的纯 GPU `graphicsLayer` 按压缩放（`0.96f..0.985f`），减弱动效时自动跳过 | 全应用按钮、胶囊、设置行、词卡、趋势芯片与弹窗操作 |
| `Modifier.stationeryItemEntrance(key, index)` | 纯 `graphicsLayer` 首屏微浮入场（12dp 上浮 + `0.988f -> 1f` 渐显，前 8 项错峰 26ms 级联，滚动复用不重播） | 历史词卡、收藏词卡、词库总览词卡 |
| `StationeryAudioWave` | 3 根等宽圆角声波柱（不对称相位平滑跳动），减弱动效时切换静态优雅三柱，保留完整 `contentDescription` 语义 | 闪卡词条/例句朗读、历史/收藏/词库列表项朗读、今日小结朗读、设置试听 |
| `AnimatedFavoriteStarIcon` | 全应用统一星标微交互：标星时弹性轻弹 + 320ms 琥珀金细环扩散微光，取消时克制轻压回弹 | 闪卡顶栏、历史列表、收藏列表、词库浏览器 |
| `RollingCounterText` | 纵向里程表滚动数字（支持方向感知），配合外层 `clearAndSetSemantics` 100% 保持完整可读语义与既有 `testTag` 文本断言 | 今日顶行掌握进度、专享复习掌握进度、底坞页码 |
| `MasteryProgressHairline` | `3dp` 极细圆角进度条，进度推进走 `EmphasizedDecelerate`，当 `celebrateKey` 递增时触发薄荷青光束平滑扫过全条（减弱动效跳过扫光） | 今日页顶行、收藏/到期专享复习顶行、词库覆盖率进度条 |

### 全应用已落地的流转动画清单

1. **主题切换与根级导航**（`Theme.kt` & `MainActivity.kt`）：
   - 浅色 / 深色主题切换时，`ColorScheme` 全部核心表面与文字色彩执行 `220ms StandardEasing` 平滑过渡（减弱动效时瞬时切换）。
   - 底栏四大 Tab 切换走 `AppMotion.tabSlideTransform(isMovingForward, reducedMotion)` 顺序穿透淡变 + `clipToBounds()` + 不透明底色层，选中图标伴随 `snappySpring()` 微弹与填充态平滑过渡；进入/退出全屏词库浏览器时走方向感知 `hierarchicalTransform` 并联动 `AnimatedVisibility` 收放底栏。
2. **层级与模式转场（方向感知零残影）**（`TodayCardsScreen.kt` / `TodayGeneratorPanel.kt` / `FavoritesScreen.kt` / `HistoryScreen.kt` / `DeckBrowserScreen.kt` / `SettingsScreen.kt`）：
   - 历史单卡复习、收藏/到期专享复习、词库单卡预览、设置二级维护页以及抽卡双模式均采用 `AppMotion.hierarchicalTransform(isForward, reducedMotion)` + `clipToBounds()` + 不透明背景层，彻底消除双页重叠残影并建立明确空间进出方向。
3. **闪卡学习核心与全掌握微光祝贺**（`FlashcardView.kt` & `FlashcardSections.kt` & `TodayCardsScreen.kt` & `FavoritesReviewView.kt`）：
   - 标记单张卡片已掌握时，闪卡顶栏触发克制的薄荷微光对角扫过；当今日卡片或专享复习队列全部达成 `100%` 掌握时，联动 `MasteryProgressHairline` 微光扫条 + 进度徽章 `celebrationSpring()` 弹性轻弹 + `StationeryHaptics.celebrate` 双拍触觉反馈。
   - 主动回忆遮罩开启/揭晓采用轻纱淡变 + `animateContentSize`；随堂自测答错触发一次克制的 5dp 阻尼水平微抖与 `reject` 震动，答对伴随微弹与 `confirm` 震动；TTS 朗读时按钮由静态喇叭平滑态变为实时 `StationeryAudioWave` + 同心呼吸环。
4. **卡片翻页与划卡物理**（`TodayCardsScreen.kt` & `SwipeableMarkCard.kt`）：
   - `HorizontalPager`：`PagerSnapDistance.atMost(1)` + `snapPositionalThreshold = 0.32f` + 非当前页缩放（`0.95f -> 1f`）、透明度（`0.75f -> 1f`）与纵深位移（减弱动效时自动跳过位移缩放）。
   - `SwipeableMarkCard`：水平专属 `draggable`，超过阈值 `104.dp` 后施加橡皮筋渐进阻尼，越过阈值瞬间联动提示徽章微弹与触觉提示，操作文案通过 `AnimatedContent` 交叉切换，松手弹簧回位。
5. **分段控制器、胶囊开关与搜索框**（`SettingsComponents.kt` & `KanaTogglePill.kt` & `HistoryComponents.kt` & `FavoritesScreen.kt` & `DeckBrowserScreen.kt`）：
   - `StationerySegmentedControl` 内置与选项宽度实时同步的 GPU 滑动高光浮块（`gentleSpring()`），告别生硬背景色突变。
   - `KanaTogglePill` / `RecallMaskTogglePill` / `QuickSwipeTogglePill` 统一具备 `pressScale`、`lightTap` 触觉、发光圆点脉动与图标/文案态变（划卡模式切换时图标平滑旋转 180°）。
   - 历史、收藏与词库浏览器搜索框在获得焦点时，边框与搜索图标平滑过渡至主题强调色。
6. **趋势图、骨架屏与弹窗**（`WeeklyTrendChart.kt` & `ShimmerFlashcard.kt` & `DailySummaryDialog.kt` & `DangerousActionDialog.kt` & `StationeryToastHost.kt`）：
   - 7 日趋势弹窗点击日期时，曲线选中圆点半径与对应日环缩放平滑联动，右上角明细标签交叉淡变；`ShimmerFlashcard` 升级为 24dp 圆角极细描边和纸骨架（尊重减弱动效）；设置页外观弹窗中的实时日文字号预览随 `gentleSpring()` 平滑缩放；条件区块统一走 `EmphasizedDecelerate/Accelerate` 展开收起。

> **Compose 作用域与布局避坑提示**：
> 1. 在 `Row` 内部的 `Box` 中调用 `AnimatedVisibility` 时，Kotlin 会优先解析到 `RowScope.AnimatedVisibility` 而触发 `DSL_SCOPE_VIOLATION` 编译错误；请显式写成 `androidx.compose.animation.AnimatedVisibility(...)`（见 `FlashcardView.kt` 顶栏徽章与日期处、`SettingsTtsAndApiSections.kt` 等）。
> 2. 严禁在带 `Modifier.height(IntrinsicSize.Min/Max)` 的容器内嵌套 `BoxWithConstraints` 等基于 `SubcomposeLayout` 的组件，否则运行时会触发 `IllegalStateException: Asking for intrinsic measurements of SubcomposeLayout layouts is not supported`；`StationerySegmentedControl` 滑动浮块统一采用 `Modifier.matchParentSize().layout { ... }` 实现零 `SubcomposeLayout` 测量与顺滑平移。
> 3. `SettingsSheetContainer` 内部已自带 `verticalScroll(scrollState)`，调用方**严禁**在其 `content` 内再嵌套同向 `verticalScroll` 或无定高 `LazyColumn`（会直接触发无限最大高度约束 `IllegalStateException` 闪退）；若需在切换 Tab 时自动回到顶部，直接向 `SettingsSheetContainer(scrollState = ...)` 透传外部 `ScrollState`（见 `WeeklyTrendBottomSheet`）。

> 4. **圆钮防双环与设置行贴边右对齐约束**：在 `IconButton` 上同时写 `.minimumInteractiveComponentSize().size(36.dp).border(..., CircleShape)` 会导致 48dp 外环套 40dp 内圆的双层靶心视觉穿帮；所有圆形图标按钮（如 `FavoriteStarButton`、`TtsSpeakerButton`、设置页行内试听钮）应使用外层 `Box(Modifier.minimumInteractiveComponentSize())` 承载触控热区，内层 `Surface(shape = CircleShape, border = ...)` 绘制精确尺寸圆面。`SettingsValueRow` 左侧标题保持自然宽度（`widthIn(max = 156.dp)`），右侧值容器固定使用 `Modifier.weight(1f)` + `Alignment.End`（切勿使用 `fill = false` 导致短回显将行末 `>` 箭头拉离右边缘悬空），含 `trailing` 交互控件时收紧垂直内边距为 `3.dp` 以确保整卡统一 `54.dp` 行高。
> 5. **顶栏同高、表单柔边与底部羽化防压字约束**：今日页顶行所有功能胶囊（`WeeklyTrendChip`、`CommuteAutoPlayToggleButton`、`TodayTopActionPill`）统一保持外层 `heightIn(min = 48.dp)` 触控热区 + 内层 `32.dp` 可视高度、`10.dp` 圆角与极细描边；全应用表单输入框与次级按钮统一调用 `stationeryOutlinedTextFieldColors()` / `stationeryOutlinedButtonBorder()` 消除原生深灰硬框；悬浮底坞三开关（`假名 / 遮罩 / 划卡`）统一收敛为主品牌靛蓝选中态与极浅冷灰未选中柔底；`FlashcardView` 底部「下滑查看自测」羽化层须保证 `62.dp` 分段渐变且底部 `26.dp+` 为 `100%` `surfaceColor` 实底，避免引导文案压住正文末行或截断观感生硬。
