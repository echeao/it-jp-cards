# 视觉设计、布局规范与 UI 流转动画手册

本文档记录「IT 日语随身卡」已确立的美学方向、组件布局结构与动效物理参数。后续开发新增页面或改造控件时，**必须遵循本规范以保持整体高级感与一致性**；每次改动 UI 或动效后须按 [`AGENTS.md`](../AGENTS.md) 自动同步更新本文档。

---

## 1. 视觉美学定位

- **主题气质**：**Tokyo Tech Stationery（东京科技文具风）** + **Xiaomi HyperOS 4 精致磨砂层次**。
- **核心原则**：克制、高信噪比、低饱和度语义色、极细描边与柔和大气光晕；**严禁使用廉价高饱和纯色粗顶条、粗左竖条、过度阴影、厚重堆叠卡片或花哨渐变**。
- **应用图标**：使用 `res/drawable/app_icon_hyperos4_1795830861200.jpg` 及对应生成的全分辨率 `mipmap-*/ic_launcher*.png`（HyperOS 4 玻璃拟物圆角矩形，在应用内优雅收纳于设置页顶部 `SettingsOverviewHeader` 36dp 圆角品牌标）。

---

## 2. 色彩与排版系统

### 主题配色（`ui/theme/Color.kt` & `Theme.kt`）

- 默认 `dynamicColor = false`，始终使用精心调教的品牌双主题色板（支持设置页切换 跟随系统 / 浅色 / 深色，并同步 `WindowCompat` 状态栏与导航栏明暗图标）：
  - **浅色（Tokyo Tech Stationery）**：主色靛蓝 `#1E3A8A`、辅助色薄荷青 `#0F766E`（已掌握/正确反馈）、强调色暖珊瑚 `#C84B31`（解析/待复习）、和纸米白背景 `#F6F7FB`、纯白卡片 `#FFFFFF`、极细冷灰描边 `#D5DCE8`。
  - **深色（Midnight Indigo-Slate）**：主色淡靛蓝 `#9FB8FF`、辅助色明青 `#5EEAD4`、强调色柔和珊瑚 `#FFB4A3`、午夜蓝灰背景 `#0E131F`、卡片表面 `#131927`。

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

---

## 3. 核心布局约束（去全局顶栏大视口 & 高级感页面规范）

### 全局无常驻 TopAppBar 策略（`MainActivity.kt` & `KanaTogglePill.kt`）

- `MainActivity` 的 `Scaffold` **不设常驻全局 `TopAppBar`**，状态栏安全区由 `Scaffold` 的 `innerPadding` 统一承接，底色与全应用和纸/午夜背景自然融合，为全部页面释放约 **64dp** 垂直视口高度。
- 全局假名开关抽象为紧凑的 `KanaTogglePill`（34dp 视觉胶囊 + 动态发光圆点 + 语义化无障碍开关 + `testTag("global_kana_toggle")`），按场景就近挂载：
  - **今日卡片**：悬浮控制条右侧（紧邻 `划卡/滑页` 与 `生成`）。
  - **历史单卡复习模式 / 收藏夹专享复习模式**：顶部深色复习条右侧（`onInverseSurface = true`）。
  - **收藏夹列表 / 历史复习页**：搜索框下方筛选 Chip 行最右侧（筛选行支持横向防溢出滚动）。

### 今日卡片页视口最大化（`TodayCardsScreen.kt`）

为确保中/小屏设备也能舒展阅读卡片，主屏上下外围 Chrome 保持极简：
- **顶部悬浮控制条**：`RoundedCornerShape(18.dp)` + 1dp 极细描边，与下方 `HorizontalPager` 共用 `12.dp` 左右网格对齐（左侧：`今日 x/y` + 内联 `WeeklyTrendChip` + 4.5dp 圆角进度条；右侧：`KanaTogglePill` + `划卡/滑页` 胶囊 + `抽卡/收起` 按钮）。7 日趋势图面板与抽卡/解析面板**默认折叠**（仅当今日无卡时自动展开抽卡面板）。
- **双模式抽卡与原文精解面板（`GeneratorPanel`）**：顶部以 `StationerySegmentedControl` 轻盈胶囊在「**离线优先抽卡**（默认）」与「**粘贴原文精解**」间切换：
  - **离线优先抽卡**：主按钮默认从三层离线词库（缓冲池 / 自建导入库 / 内置 549 张大词库）秒级抽取，附离线余量统计；有网时在次级动作区保留「联网 AI 随机出题」辅助按钮。
  - **粘贴原文精解**：提供多行圆角输入框（支持一键清空）、提取张数分段选择器（1/3/5）、默认开启的「入库时自动加入收藏夹」开关及「调用 AI 精准解析并入库」主按钮。
- **底部控制坞**：单行底座（左侧：`<` + 滚动页码胶囊 + `>`；右侧：`今日小结` 按钮）。

### 双段式编辑感闪卡（`FlashcardView.kt`）

```text
┌──────────────────────────────────────────────┐  RoundedCornerShape(24.dp) + 1dp 极细描边
│ [右上角径向微光 + 极细同心建筑弧线 drawBehind] │
│ ● 分类磨砂胶囊           2026·11·27  (☆/★)  │  ← 顶部词条固定区 (flashcard_term_header)
│ 目标日语词条                          (🔊)   │    BoxWithConstraints: maxHeight < 420.dp 自动切换紧凑字号/间距
│ │ 假名读音（全局开关平滑展开）                │    右上角 FavoriteStarButton 弹性形变 + 琥珀金玻璃描边圆钮
│ 中文精准释义                                 │
├╌╌╌╌╌╌╌╌╌ 羽化渐变分割线（滚动时加深） ╌╌╌╌╌╌╌╌┤
│ [向下滚动时顶部渐显 10dp 柔和阴影]            │  ← 底部独立滚动区 (Modifier.weight(1f), flashcard_scrollable_body)
│  ┌─ 现场例句卡（目标词自动高亮 + 独立 TTS）─┐ │    Card.id 切换时自动 reset scrollTo(0)
│  ┌─ 逻辑边界与易错剖析（圆标 + 极细暖色框）─┐ │
│  ┌─ 随堂自测（A/B/C 选项 + 震动 + 解析展开）─┐│
│  [ 标记已掌握 / 取消掌握 形态渐变按钮 ]       │
│           [ ⬇ 下滑查看自测 ]（底部柔光胶囊）  │  ← 内容未触底时显示，点击平滑滚至底部
└──────────────────────────────────────────────┘
```

### 收藏夹与专注复习视图（`FavoritesScreen.kt`）

- **列表模式**：顶部采用与设置页/闪卡同源的 `RoundedCornerShape(22.dp)` 微光弧线概览卡（`favorites_overview_header`，暖琥珀金径向微光 + 同心细弧 + 等宽统计行 + 一键「开始复习」按钮）；下方集成搜索框、全部/待复习/已掌握筛选 Chip 与行内 `KanaTogglePill`，以及支持 `animateItem` 平滑重排的星标词卡列表（每张卡片项右端均配有原生 Google 日语朗读按钮与一键取消收藏按钮，取消收藏触发 Snackbar 撤销；`HistoryScreen` 列表项亦同步配备原生日语朗读按钮）。
- **专注复习模式**：点击「开始复习」或任意收藏卡平滑穿透切换至 `FavoritesDeckReviewView`，顶部深色复习条集成返回、假名切换与「划卡/滑页」切换，主体复用 `HorizontalPager` + `SwipeableMarkCard` + `FlashcardView`，底部采用与今日页一致的单行滚轮页码底座与已掌握统计胶囊。

### 设置页高级感分组规范（`SettingsComponents.kt` & `SettingsScreen.kt`）

- **顶部工作台概览卡（`SettingsOverviewHeader`）**：`RoundedCornerShape(24.dp)` + 1dp 细描边，复用闪卡同源的右上角径向微光与极细同心弧线；集成 36dp HyperOS 4 品牌图标、应用名、AI/网络圆点状态胶囊与 3 列等宽数据栏（本地词卡 / 已掌握 / 离线待学）。
- **统一分组列表（`SettingsSectionHeader` + `SettingsGroupCard` + `SettingsInsetDivider`）**：
  - 每个功能区以安静的眉标 + 等宽英文副标引导，内容收束在 `RoundedCornerShape(20.dp)` 极细描边卡片内，行间使用 `0.6.dp` 内缩分割线（`start = 62.dp`）。
  - 所有操作行统一使用 `SettingsActionRow`（34dp 软色圆角图标徽章 `SettingsIconBadge` + 标题/单行精炼副标 + 右侧控件或 `AutoMirrored` 箭头），消除满屏大按钮与冗长说明文字。
  - **日语语音与语感分组（`VOICE`）**：顶部以「当前生效方案」统一状态板 + 一键「试听」按钮取代原先冗长拼接文案与底部重复行，内嵌极细描边两级优先级卡片直显「`1` 内置离线真人包（动态展示已入包条数 · 优先）」与「`2` 未命中内置包 / 新词补充（Gemini · 音色 / 免 Key 云端）」，试听时实时标明当前播报来源；下方「补充发音引擎」默认仅展示本机实际可用的云端方案（当手机无本机日语语音包时自动隐藏「本机引擎」与底部「本机系统语音设置」行，并自动回退历史 `SYSTEM_ONLY` 配置）；Gemini 真人音色下拉框遵循渐进式披露，仅在已配置 API Key 且选中「AI 真人」时展示；下方紧接三档自然语速分段切换（`0.78× / 0.92× / 1.05×`）与条件展开的大模型离线语音缓存清空行。
  - **离线大词库与通勤缓冲分组**：顶部以三列等宽可点击库存栏直显「内置待学/549（首列高亮）· 自建导入库 · AI 缓冲池」（点击对应卡片直接进入词库浏览对应分栏），下方提供「浏览与检索全部词库」、「导入扩展离线词库（JSON）」（SAF 独立导入自建池，不污染历史）、「联网预缓存 AI 卡片」及条件展开的清空项。
- **全屏二级页「词库总览与检索」（`DeckBrowserScreen.kt`）**：
  - 采用不增加底栏负担的方案 A 全屏二级架构（`MainActivity` 顶层 `AppMotion.stateRevealTransform()` 零残影穿透切入，自动隐藏底栏最大化列表视口），支持由设置页、历史复习页「搜全库 / 空搜直达」及今日页抽卡面板「查词库 →」三个自然入口进入。
  - 顶部采用紧凑返回栏 + `KanaTogglePill` + 微光覆盖率进度条，下方集成全库实时搜索框、来源分栏 Chip（全部 / 内置 / 自建 / 缓冲 / 自主入库）与状态+场景双维筛选行；列表项展示场景磨砂标、来源微标、掌握/学习中/未抽学状态标、一键离线真人朗读与快捷加入今日按钮；查无结果时提供「用 AI 精解生成」闭环按钮；点击卡片进入完整 `FlashcardView` 预览与底部双键加入底座。
- **渐进式披露与轻盈控件**：
  - **Gemini API 表单**：已配置 API Key 时默认折叠为单行摘要，未配置时自动展开；保存成功后自动优雅收起；若将已有 Key 置空保存则弹出危险操作确认。
  - **主题 / 字号 / 抽卡模式切换**：统一采用自研 `StationerySegmentedControl` 轻盈胶囊轨道选择器，取代厚重的描边分段按钮。
- **统一危险操作弹窗确认规范（`DangerousActionDialog.kt`）**：
  - 全应用所有破坏性或消耗配额的操作均收口至 `DangerousActionConfirmDialog`（`RoundedCornerShape(24.dp)`、细语义描边、44dp 风险徽章、结构化「影响范围」明细盒、`>= 48.dp` 平衡双按钮与确认震动反馈），分两级管控：
    - `DangerLevel.CAUTION`（暖珊瑚提示）：清空大模型离线语音缓存、清空 AI 通勤缓冲池、清除已保存的 API Key、历史列表删除单张词卡（删后仍保留 Snackbar 撤销双重保险）、词库浏览器移除自建/缓冲池未学单卡。
    - `DangerLevel.CRITICAL`（高危红警）：清空自建离线词库、清空全部本地卡片（其中清空全部本地卡片强制启用「我已确认永久删除且无法恢复」二次勾选确认框 `danger_dialog_acknowledge_checkbox`，彻底防误触）。

---

## 4. 全应用 UI 流转动画规范（`ui/theme/AppMotion.kt`）

所有页面转场、状态切换与微交互统一引用 `AppMotion` 中的物理参数，杜绝硬切、残影与节奏割裂：

### 统一动效 Token

| Token | 数值 / 定义 | 用途 |
| --- | --- | --- |
| `EmphasizedDecelerate` | `CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)` | 入场、展开、进度推进（快启慢停，丝滑落位） |
| `EmphasizedAccelerate` | `CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)` | 退场位移、收起（干脆利落不拖泥带水） |
| `StandardEasing` | `CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)` | 颜色渐变、按钮状态形变、胶囊切换 |
| `TAB_EXIT_DURATION` / `TAB_ENTER_DURATION` | `85ms` / `220ms`（入场 `delayMillis = 85`） | 顺序穿透淡变（Fade-Through）零残影标准时序 |
| `DURATION_FAST` / `MEDIUM` / `EMPHASIZED` | `180ms` / `280ms` / `360ms` | 常规微交互三档标准时长 |
| `gentleSpring()` | `NoBouncy`, `StiffnessMediumLow` | 温和回弹与容器过渡 |
| `snappySpring()` | `LowBouncy`, `StiffnessMedium` | 对错图标、掌握徽章轻弹性弹出 |
| `listPlacementSpring` | `IntOffset` `NoBouncy`, `StiffnessMediumLow` | 列表筛选/增删重排平滑位移 |

### 全应用已落地的流转动画清单

1. **一级底栏切换（零残影规范）**（`MainActivity.kt` & `AppMotion.kt`）：
   - `AnimatedContent` + `AppMotion.tabSlideTransform(isMovingForward)`，采用 Material 3 **顺序穿透淡变（Fade-Through）**：旧页先以 `85ms LinearEasing` 线性淡出清场（伴随 ±2.5% 轻离场位移），彻底归零后新页在 `delayMillis = 85ms` 处以 `220ms EmphasizedDecelerate` 丝滑淡入（伴随 ±3.5% 方向轻视差 + `0.988f -> 1f` 景深渐显），且 `sizeTransform = null`。
   - 外层容器挂载 `Modifier.clipToBounds()`，每个 Tab 页面外包独立不透明 `MaterialTheme.colorScheme.background` 容器，即使连续快速点击底栏也彻底杜绝双页透底与残影。
2. **今日卡片 / 历史复习模式 / 加载骨架屏 / 空状态切换**（`TodayCardsScreen.kt` & `HistoryScreen.kt`）：
   - `AnimatedContent` + `AppMotion.stateRevealTransform()`（同样遵循 `85ms LinearEasing` 清场 -> `85ms` 延时后 `220ms EmphasizedDecelerate` 淡入 + `0.975f -> 1f` 景深渐显，`sizeTransform = null`）。
   - 复习模式使用 `contentKey = { it?.id ?: "today_mode" }`，确保在复习卡上切换「已掌握」时不会误触发整页重建。
3. **底部页码计数器**（`TodayCardsScreen.kt`）：`AppMotion.rollingNumberTransform(isIncrementing)`，翻页时当前页数字按前进/后退方向执行纵向里程表式滚轮切换。
4. **卡片翻页与划卡物理**（`TodayCardsScreen.kt` & `SwipeableMarkCard.kt`）：
   - `HorizontalPager`：`PagerSnapDistance.atMost(1)` + `snapPositionalThreshold = 0.32f` + 非当前页缩放（`0.95f -> 1f`）、透明度（`0.75f -> 1f`）与 8px 纵深位移。
   - `SwipeableMarkCard`：水平专属 `draggable`（与卡片内垂直滚动零冲突），触发阈值 `104.dp`（或轻甩 `44.dp` + `680.dp/s`），实时联动 `±7.5°` 倾角、底部状态色块与震动反馈，松手弹簧回位。
5. **卡片内部微交互**（`FlashcardView.kt`）：
   - 随堂自测答题时，选项背景/描边/文字/字母徽章全部通过 `animateColorAsState` 平滑过渡，对错图标带 `snappySpring()` 弹出，解析卡片按 `EmphasizedDecelerate` 展开。
   - 底部「标记已掌握 / 取消掌握」采用单 `Surface` + `animateColorAsState` + `AnimatedContent` 形态渐变。
   - 顶部「已掌握」徽章弹性弹出并与右上角日期印记交叉淡入淡出；TTS 朗读时伴随循环呼吸波纹动画。
6. **历史列表、设置折叠项与七日趋势图**（`HistoryScreen.kt` & `SettingsScreen.kt` & `WeeklyTrendChart.kt`）：
   - `LazyColumn` 列表项使用 `Modifier.animateItem(placementSpec = AppMotion.listPlacementSpring)`，搜索、筛选、删除、撤销时平滑让位重排。
   - 设置页 API 折叠表单、条件操作行（测试通知 / 清空缓冲池 / 清空本地卡片）以及 7 日趋势面板均统一采用 `EmphasizedDecelerate / EmphasizedAccelerate` 平滑展开收起与箭头旋转。

> **Compose 作用域避坑提示**：在 `Row` 内部的 `Box` 中调用 `AnimatedVisibility` 时，Kotlin 会优先解析到 `RowScope.AnimatedVisibility` 而触发 `DSL_SCOPE_VIOLATION` 编译错误；请显式写成 `androidx.compose.animation.AnimatedVisibility(...)`（见 `FlashcardView.kt` 顶栏徽章与日期处）。
