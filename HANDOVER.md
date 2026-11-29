# 项目交接总览（AI & 开发者无缝衔接指南）

> 最后更新：2026-11-28  
> 应用名称：**IT 日语随身卡**  
> 包名 / 标识：`applicationId = "com.aistudio.itjpcards.kqmtxv"` · `namespace = "com.example"`  
> AI 协作规则文件：[`AGENTS.md`](AGENTS.md)（含**每次修改后自动更新文档**强制流程）

---

## 1. 给新 AI / 新对话的一键接手提示词（直接复制使用）

在新对话开启时，直接把下面这段话发给新 AI，即可让它在不重复踩坑的前提下秒速进入工作状态：

```text
请先阅读项目根目录的 AGENTS.md 与 HANDOVER.md，以及 docs/ARCHITECTURE.md、docs/DESIGN_AND_MOTION_SYSTEM.md、docs/DEVELOPMENT_AND_TESTING.md，全面掌握「IT 日语随身卡」当前架构、视觉与动效规范、关键红线与已实现功能。请严格遵循 AGENTS.md 中的约束（不要修改 signingConfigs/applicationId/namespace/metadata.json，保持轻量化零重依赖架构与现有 testTag，并在每次完成代码修改与编译验证后自动同步更新 HANDOVER.md 及受影响的 docs 文档），再开始执行我接下来的需求：
【在此填写你的新需求】
```

---

## 2. 项目核心红线（绝对禁止触碰）

在任何迭代、重构或排错中，必须严格遵守以下红线（完整版见 [`AGENTS.md`](AGENTS.md)）：

1. **构建与签名不可改**：
   - 严禁修改、删除 `app/build.gradle.kts` 中的 `signingConfigs`（`release` / `debugConfig`）与 `buildTypes` 的签名绑定。
   - 严禁修改或删除 `debug.keystore` / `debug.keystore.base64`。
   - 严禁创建或修改 `local.properties`。
   - 严禁更改 `applicationId`（`com.aistudio.itjpcards.kqmtxv`）与 `namespace`（`com.example`），不得重命名 `com/example/` 目录。
2. **AI Studio 平台元数据同步**：
   - `metadata.json` 中的 `majorCapabilities` 必须始终保留 `"MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"`。
   - 若修改 `res/values/strings.xml` 的 `app_name`，必须同步修改 `metadata.json` 的 `name`（若无改名需求，不要改）。
3. **轻量化与依赖原则**：
   - 项目当前刻意保持**零 Room、零 Hilt、零 Retrofit/OkHttp/Moshi、零 Firebase** 的极简依赖（未启用依赖在 `app/build.gradle.kts` 中以注释保留，便于未来按需恢复）。
   - Gemini API 采用用户在「设置 / 备份」页面自行填写的 API Key + `HttpURLConnection` 直连 REST API（**禁止硬编码任何 API Key**，也不要擅自切换为 Firebase AI Logic 破坏现有用户自带 Key 的工作流）。
4. **视觉与交互底线（历次用户明确审美的共识）**：
   - **禁止回退 AI 模板风**：闪卡顶部严禁恢复纯色粗横条，解析区块严禁恢复 4dp 粗左竖条，卡片内部区块严禁恢复「框套框」硬描边；设置页必须维持「单行品牌状态栏 + 3 组极简值回显主页 + 高频底部弹窗 + 独立二级维护页」，今日页必须维持「无框极简顶行 + 单槽位状态微条 + 底部弹窗（抽卡/趋势）+ 悬浮底坞（单手阅读开关统一归位）」，收藏夹与专享复习页必须维持「42dp 紧凑搜索顶栏 + 随列表滚走微光概览卡 + 细描边文具词卡 + 同步悬浮底坞」。
   - **禁止破坏大视口与防裁切布局**：保持全应用**无常驻全局 `TopAppBar`** 的大视口策略（`KanaTogglePill` 按场景就近挂载）；`FlashcardView` 必须保持「顶部词条区固定 + 底部 `Modifier.weight(1f)` 独立滚动区」两段式架构。
   - **严禁页面切换残影**：底栏切换与状态切换必须使用 `AppMotion` 的顺序穿透淡变（旧页先线性清场、新页延时淡入）+ 不透明底色层 + `clipToBounds()`，禁止半透明双页重叠。
   - **保留现有 `testTag` 与无障碍标准**：所有交互控件保持 `>= 48.dp` 触控热区及既有 `testTag`，新增动画/布局调整不得破坏 `testTag`。
5. **环境构建约束**：
   - 容器中无 Android Emulator / ADB，禁止编写或尝试运行 `androidTest` / `adb`。
   - 命令行执行 Gradle 任务时必须使用 `gradle`（例如 `gradle :app:testDebugUnitTest`），**严禁使用 `./gradlew`**。
6. **强制文档同步闭环（自动执行，无需用户提醒）**：
   - **每次完成功能修改、UI/动效调优或 Bug 修复并通过编译后，必须主动同步更新 `HANDOVER.md` 及对应受影响的 `docs/*.md` 与 `README.md`**（详见 `AGENTS.md` 第 2 节映射表）。

---

## 3. 已完成功能与历史迭代记录

截至交接时，应用已完全可编译运行（`compile_applet` 通过），完成的核心迭代按时间线如下：

| 阶段 | 核心交付内容 | 涉及核心模块 |
| --- | --- | --- |
| 基础版 | 三 Tab 架构（今日卡片 / 历史复习 / 设置与备份）、Gemini 结构化制卡与今日小结、全局假名开关、原生 Android 日语 TTS、随堂三选一自测、JSON 导入导出、每日定时提醒、7 日学习趋势图、浅/深主题与大字模式 | `MainActivity`, `StudyViewModel`, `GeminiApiClient`, `CardStorage`, `JapaneseTtsManager`, `reminder/*`, `WeeklyTrendChart` |
| 手势优化 | `HorizontalPager` 阻尼与单页吸附调优 + 新增 `SwipeableMarkCard` 左右划卡快速标记（右滑已掌握 / 左滑待复习，带角度倾斜、动态色块、阈值震动与弹性回弹）+ 顶栏一键切换「划卡 / 滑页」 | `SwipeableMarkCard.kt`, `TodayCardsScreen.kt` |
| 离线模式方案 | 实时网络监测 + 双轨离线系统：有网时可在设置页预缓存「AI 通勤缓冲池」（`offline_queue.json`），离线时自动切离线抽卡，优先消耗缓冲池再衔接内置 20 张精选 IT 日语词库（`assets/offline_it_jp_deck.json`），顶部展示实时离线状态条 | `NetworkMonitor.kt`, `OfflineCardRepository.kt`, `assets/offline_it_jp_deck.json`, `SettingsScreen.kt` |
| 视觉品牌升级 | 设计 Xiaomi HyperOS 4 风格深邃科技感应用图标与自适应启动器图标，同步更新 `mipmap-*` 图标及品牌标识 | `res/drawable/app_icon_hyperos4_1795830861200.jpg`, `res/mipmap-*`, `SettingsComponents.kt` |
| 测试词库内置 | 新增 16 张跨近 7 天分布的高质量 IT 日语测试词卡（今日 5 张 + 过去 6 天 11 张，与 20 张离线精选库零重叠）；首次安装自动静默注入一次（`demo_data_seeded_v1`），设置页提供一键载入/清空 | `SampleTestDataProvider.kt`, `SettingsStorage.kt`, `SettingsScreen.kt`, `StudyViewModel.kt` |
| 视口空间最大化 | 压缩今日页顶部控制区为单行紧凑条（集成今日进度 + 可展开七日趋势胶囊 + 划卡开关 + 生成按钮），底部合并为单行底座（`< 1/5 >` + `今日小结`），为卡片释放约 160dp+ 垂直高度 | `TodayCardsScreen.kt`, `WeeklyTrendChart.kt` |
| 双段卡片重构 | 重构 `FlashcardView` 为「顶部词条固定区 + 底部 `weight(1f)` 独立滚动区」，引入 `BoxWithConstraints` 紧凑高度自适应（`< 420.dp`）、顶部滚动投影与底部「下滑查看自测」快捷跳转胶囊 | `FlashcardView.kt` |
| 高级感视觉重设计 | 移除旧版纯色顶部蓝条与左竖条，改用 24dp 圆角细描边卡片、右上角微光径向渐变与建筑感极细同心弧线、磨砂圆点分类胶囊、等宽 `YYYY·MM·DD` 日期印记、羽化渐变分割线与玻璃描边圆形朗读按钮 | `FlashcardView.kt`, `ScenarioStyle.kt` |
| 全应用动效调教 | 新建 `AppMotion.kt` 统一物理节奏（快启慢停 Emphasized 曲线 + 弹簧参数）；落地底栏切换、今日/复习/加载骨架屏切换、页码纵向滚轮数字、历史列表 `animateItem` 顺滑位移、答题选色与掌握按钮形变渐变 | `AppMotion.kt`, `MainActivity.kt`, `TodayCardsScreen.kt`, `HistoryScreen.kt`, `FlashcardView.kt` |
| 设置页高级感重构 | 去除原先 6 张厚重堆叠卡片与大段文案，新建 `SettingsComponents.kt` 落地「Tokyo Tech Stationery × HyperOS 4」分组体系：顶部工作台微光弧线概览卡（本地词卡/已掌握/通勤缓冲三列指标 + AI/在线圆点状态）+ 极细描边分组卡片 + 已配 Key 自动收起的折叠 API 表单 + 轻盈胶囊分段选择器 + 单行提醒/离线/备份/示例操作 | `SettingsComponents.kt`, `SettingsScreen.kt` |
| 底栏切页零残影修复 | 定位并根治底栏切换残影：将 `AppMotion.tabSlideTransform` 与 `stateRevealTransform` 改为 Material 3 顺序穿透淡变（Fade-Through：旧页 85ms 线性清场 -> 新页延时 85ms 后 220ms `EmphasizedDecelerate` 淡入 + ±3.5% 轻视差 + 微缩放落位，关闭 `sizeTransform`），`MainActivity` 补充 `clipToBounds()` 与独立不透明底色层 | `AppMotion.kt`, `MainActivity.kt` |
| 去全局顶栏大视口优化 | 移除 `MainActivity` 全局常驻 64dp `TopAppBar`，为全部页面再释放约 64dp 垂直空间；新建 `KanaTogglePill` 紧凑圆点胶囊并按场景融入「今日卡片」悬浮控制条、历史单卡复习条与「历史复习」筛选栏右侧；应用品牌图标与名称优雅收纳至设置页顶部工作台卡片 | `KanaTogglePill.kt`, `MainActivity.kt`, `TodayCardsScreen.kt`, `HistoryScreen.kt`, `SettingsComponents.kt` |
| AI 协作规范固化 | 新增根目录 `AGENTS.md`，将「每次代码修改后自动同步更新交接文档与受影响技术文档」固化为项目级强制规则 | `AGENTS.md`, `HANDOVER.md`, `README.md`, `docs/*.md` |
| 远程仓库推送准备 | 全面重写面向 GitHub 展示的 `README.md`（特性、快速开始、BYOK 配置、目录与隐私声明），系统化整理 `.gitignore`（排除 `.build-outputs/`、`*.apk`/`*.aab`、`.idea/`、密钥与临时产物，同时保留 `.env.example` 与 `debug.keystore.base64`） | `README.md`, `.gitignore` |
| 收藏夹与专注复习 | 为 `StudyCard` 新增持久化字段 `isFavorite`（JSON 备份向后兼容，示例词库预标 3 张精选词卡）；在 `FlashcardView` 顶栏右上角及 `HistoryScreen` 列表项新增琥珀金星标收藏切换（含弹性动效与震动反馈）；新增独立底栏 Tab「收藏夹」与 `FavoritesScreen`（含微光概览头、关键词搜索、状态筛选、撤销取消收藏 Snackbar，以及内置 `HorizontalPager` + `SwipeableMarkCard` 收藏专享划卡/滑页复习模式） | `StudyModels.kt`, `CardJsonCodec.kt`, `SampleTestDataProvider.kt`, `ScenarioStyle.kt`, `FlashcardView.kt`, `FavoritesScreen.kt`, `HistoryScreen.kt`, `TodayCardsScreen.kt`, `StudyViewModel.kt`, `MainActivity.kt` |
| 离线优先 500+ 大词库 & 粘贴原文 AI 精解 | 落地「日常离线优先 + 遇真实难点粘贴 AI 精解入库」双轨工作流：① 内置离线词库由 20 张扩充至 **60 张**（新增 `assets/decks/core_it_jp_expansion_40.json`，支持 `assets/decks/` 模块化自动发现）；② 新增独立自建大词库池 `filesDir/custom_offline_deck.json`，升级 `OfflineCardRepository` 为三层抽卡优先级（AI 缓冲池 → 自建 500+ 离线词库 → 内置精选库），导入 500+ 词库零污染历史复习与 7 日趋势；③ 新增零依赖 Python 批量造库与校验脚本 `scripts/generate_offline_deck.py`（12 大 IT 主题、断点续跑、自动避重）；④ 重构今日页 `GeneratorPanel` 为双模式切换（「离线优先抽卡」默认主流程 / 「粘贴原文精解」），新增 `GeminiApiClient.generateCardsFromSourceText` 支持直接粘贴式样书/PR/障害/Teams 原文或生词精准解析并一键入库（可选自动标星收藏）；⑤ 升级设置页概览第三指标为「离线待学」并新增三列离线库存条与自建离线词库一键导入/清空 | `assets/decks/core_it_jp_expansion_40.json`, `scripts/generate_offline_deck.py`, `OfflineCardRepository.kt`, `GeminiApiClient.kt`, `StudyViewModel.kt`, `TodayCardsScreen.kt`, `SettingsScreen.kt`, `SettingsComponents.kt`, `MainActivity.kt` |
| Google 自然日语 TTS 引擎 & 全闪卡项播放按钮 | ① 深度升级 `JapaneseTtsManager`：显式优先绑定 Google 语音服务（`com.google.android.tts`，含 `AndroidManifest.xml` `<queries>` 包可见性声明与系统引擎自动降级）、按 `Voice.QUALITY_VERY_HIGH`/`HIGH` 与 Google 日语神经网络音色族（`ja-jp-x-jab`/`jad`/`htm`/`jac`）自动打分优选最贴近真人的高清音色（弱网/离线自动回退高清本地音色）、接入 `USAGE_MEDIA + CONTENT_TYPE_SPEECH` 音频属性与 `AudioFocus` 背景音乐自动闪避（Ducking）、优化复合 IT 术语自然停顿；② 为 `HistoryScreen` 与 `FavoritesScreen` 中**每一个列表闪卡项**补齐一键日语朗读播放按钮（带播放中 `GraphicEq` 状态与震动反馈），配合 `FlashcardView` 实现全应用闪卡项全覆盖；③ 在 `SettingsScreen` 新增「日语语音与语感（GOOGLE TTS）」分组：支持一键试听真实 IT 日语例句、三档语速切换（慢速精听 0.78× / 自然语感 0.92× / 职场原速 1.05×）、已安装日语音色下拉切换及系统语音包直达入口 | `JapaneseTtsManager.kt`, `AndroidManifest.xml`, `StudyModels.kt`, `SettingsStorage.kt`, `StudyViewModel.kt`, `HistoryScreen.kt`, `FavoritesScreen.kt`, `SettingsScreen.kt`, `MainActivity.kt`, `strings.xml` |
| 脱离系统日语包的云端真人语音 & 本地永久音频缓存 | 解决国行/仅中文语音包手机无法调用系统原生日语 TTS 的痛点：新建零依赖 `CloudJapaneseTtsClient.kt` 并升级 `JapaneseTtsManager.kt` 为四级混合播报管线——① 本地音频磁盘缓存（`filesDir/tts_audio_cache/`，播过一次即永久离线秒播，`MediaPlayer` + `PlaybackParams` 原生变速不变调）；② **Gemini 原生真人日语语音**（`gemini-2.5-flash-preview-tts` / `gemini-2.5-flash-tts`，复用用户 BYOK Key，24kHz PCM 自动封装 WAV，支持 `Kore / Aoede / Zephyr / Puck / Charon` 五种真人音色）；③ **Google 免 Key 云端日语兜底**（`translate.googleapis.com/translate_tts` 直连 MP3，零 Key 零系统包即可发标准东京音）；④ 本机系统 TTS 离线兜底；设置页新增三态引擎模式切换（AI 真人优先 / 免 Key 云端 / 仅本机引擎）、Gemini 音色选择与离线语音缓存统计/清空 | `CloudJapaneseTtsClient.kt`, `JapaneseTtsManager.kt`, `StudyModels.kt`, `SettingsStorage.kt`, `StudyViewModel.kt`, `SettingsScreen.kt`, `MainActivity.kt` |
| 549 词库内置、大模型独占语音缓存与危险操作确认体系 | ① 修复用户生成的 500 词 JSON 全部 25 处内容瑕疵（7 道自测题答案标错、1 处简体字、1 处中文错字、14 处假名读音/混排笔误），与既有 60 张去重后直接内置打包 `assets/decks/it_jp_master_expansion_489.json`，内置离线词库扩容至 **549 张**；② 收紧 `CloudJapaneseTtsClient` 与 `JapaneseTtsManager` 离线缓存策略：**仅永久缓存 Gemini 大模型生成的真实自然语音（`gm_*.wav`）**，免 Token/免 Key 的 Google 云端语音改走 `cacheDir/tts_ephemeral_stream/` 临时流式播放并在播完/停止后立即删除，同时自动清理历史遗留 `gf_*.mp3`；③ 排查并修复设置页展示细节：删除/撤销卡片后实时刷新离线余量、三列库存将「内置待学/549」置首、动态同步各语音模式真实缓存说明、备份副标补齐「收藏」；④ 建立全应用统一的 **危险操作弹窗确认方案（`DangerousActionConfirmDialog`）**，区分 `CAUTION` / `CRITICAL` 两级风险与影响范围明细，覆盖清空全部本地卡片（含二次确认勾选防误触）、清空自建离线词库、清空 AI 缓冲池、清空大模型语音缓存、清除 API Key 及历史单卡删除 | `assets/decks/it_jp_master_expansion_489.json`, `CloudJapaneseTtsClient.kt`, `JapaneseTtsManager.kt`, `DangerousActionDialog.kt`, `SettingsScreen.kt`, `HistoryScreen.kt`, `TodayCardsScreen.kt`, `StudyViewModel.kt` |
| 方案 1 离线真人语音打包管线与自动化脚本 | ① App 侧落地 **Priority #0 APK 内置离线音频层**：`CloudJapaneseTtsClient` 启动时一次性索引 `assets/audio/b_<32位SHA256>.{m4a,ogg,mp3,wav}`（O(1) 查找），`JapaneseTtsManager` 在任何模式下均优先走 `AssetFileDescriptor` 交给 `MediaPlayer` 零延迟离线秒播（兼容 `PlaybackParams` 三档变速不变调，且附带压缩资产临时流式兜底）；② `SettingsScreen` 语音分组新增条件展示的「已内置离线真人语音包（N 条）」状态指示行（`bundled_audio_pack_status`）；③ 新增可断点续跑的自动化批量造音与压制脚本 `scripts/generate_bundled_audio.py`；④ 已使用 **Microsoft Neural 日语真人女声（`ja-JP-NanamiNeural`）** 全量生成全部内置 549 词卡 + 16 张示例卡 + 设置试听句共 **1,123 条（100.0%，缺失 0 条）** 28 kbps 24 kHz `.m4a` 并打包入 `app/src/main/assets/audio/`（总体积 **12.68 MB**），APK 编译验证通过 | `app/src/main/assets/audio/*`, `scripts/generate_bundled_audio.py`, `CloudJapaneseTtsClient.kt`, `JapaneseTtsManager.kt`, `SettingsScreen.kt` |
| 全量词库浏览器与跨库检索闭环（方案 A） | ① `OfflineCardRepository` 新增 `buildUnifiedCatalog` 聚合内置 549 词库、自建导入库、AI 缓冲池与自主入库词卡（按归一化词条去重合并，保留来源与学习/掌握/收藏实时状态），并支持移除自建/缓冲池单条未学词卡；② 新建全屏二级页 `DeckBrowserScreen`（接入 `MainActivity` `BackHandler` 与 `AppMotion` 零残影穿透转场，保持底部 4 Tab 极简）：含全库覆盖率微光进度条、实时模糊搜索（词条/假名/释义/例句/解析/分类）、来源/学习状态/场景多维筛选、列表一键离线真人朗读、复用 `FlashcardView` 完整预览（含未学试听/随堂自测与「加入今日学习 / 加入并收藏」快捷底座），以及 **查无结果一键带入今日页「粘贴原文精解」AI 生成闭环**；③ 落地三大自然入口：设置页离线库存三列指标卡点击直达对应分栏 + 「浏览与检索全部词库」行、历史复习页「搜全库」胶囊与空搜直达全库按钮、今日页抽卡面板「查词库 →」快捷入口 | `DeckBrowserScreen.kt`, `StudyModels.kt`, `OfflineCardRepository.kt`, `StudyViewModel.kt`, `MainActivity.kt`, `SettingsScreen.kt`, `HistoryScreen.kt`, `TodayCardsScreen.kt` |
| P0/P1/P2 全面工程加固与回归测试 | ① **并发与原子写入**：`StudyViewModel` 引入 `cardPersistMutex` 串行化合并与落盘防旧快照覆盖，`CardStorage` / `OfflineCardRepository` / `CloudJapaneseTtsClient` 移除 `renameTo` 前多余 `delete()` 实现真原子替换；② **密钥与备份安全**：`SettingsStorage` 将 `gemini_api_key` 迁至独立 `it_jp_cards_secrets`（含无感自动迁移），并在 `backup_rules.xml` / `data_extraction_rules.xml` 排除云备份与设备迁移；`GeminiApiClient` 与 `CloudJapaneseTtsClient` 改用 `x-goog-api-key` 请求头鉴权；③ **启动与生命周期**：`CloudJapaneseTtsClient.initializeAsync()` 将 1,123 条资产索引与缓存清理移至 IO 线程，统一 `SYSTEM_ONLY` 模式优先内置语音包；`MainActivity` 隔离根部 `themeMode` 切片订阅，并在 `ON_RESUME` 跨日自动刷新、`ON_STOP` 自动停播；④ **性能与代码收口**：`StudyUiState` 预计算 7 日统计并惰性缓存派生列表，`OfflineCardRepository` 增加自建库与缓冲池内存缓存；抽取 `GeminiApiClient.executeGenerateContent` 与 `CardJsonCodec.normalizeTermKey`；⑤ **自动化测试**：新增 `OfflineCardRepositoryTest.kt` 与 `CloudTtsAndCodecTest.kt` 覆盖三层抽卡、全库聚合、WAV 封装、TTS 分块与密钥迁移 | `CardJsonCodec.kt`, `CardStorage.kt`, `OfflineCardRepository.kt`, `SettingsStorage.kt`, `GeminiApiClient.kt`, `CloudJapaneseTtsClient.kt`, `JapaneseTtsManager.kt`, `StudyViewModel.kt`, `MainActivity.kt`, `backup_rules.xml`, `data_extraction_rules.xml`, `OfflineCardRepositoryTest.kt`, `CloudTtsAndCodecTest.kt` |
| 架构模块化重构、并发一致性根治与 ViewModel 测试 | ① **彻底消除异步落盘竞态**：`StudyViewModel` 所有异步写卡链路改为在 `cardPersistMutex.withLock` 内先 `updateStateAndGet` 原子合并再写盘，确保并发收藏/掌握操作零丢失且内存与磁盘严格一致，次级库存刷新统一收口至 `refreshOfflineMetricsAndCatalog`；② **消除 TTS 冷启动竞态**：`CloudJapaneseTtsClient` 引入 `CompletableDeferred` + `awaitInitialized()`，`JapaneseTtsManager` 冷启动首播前等待索引就绪，保证首击必中 Priority #0 内置 1,123 条离线真人语音包；③ **分桶衍生缓存**：`StudyUiState` 拆出独立文件并引入 7 桶键值校验 `StudyDerivedMemo`，无关字段更新（粘贴输入框、趋势折叠等）直接复用原列表引用零重算；④ **冗余资源清理与备份规则对齐**：删除未使用旧图 `app_icon_it_jp_1795828145884.jpg` 与 `/public` 冗余文件，`backup_rules.xml` 补齐 Android 11- `study_cards.json` 备份包含项；⑤ **超大文件模块化拆分与回归测试**：无损拆分 `StudyViewModel`、`JapaneseTtsManager`、`FlashcardView`、`TodayCardsScreen`、`FavoritesScreen`、`DeckBrowserScreen`、`SettingsScreen` 为高内聚子模块（100% 保留视觉、动效与全部 `testTag`），新增 `StudyViewModelTest.kt` 并扩充 `CloudTtsAndCodecTest.kt` | `StudyUiState.kt`, `StudyCardOperations.kt`, `StudyViewModel.kt`, `CloudJapaneseTtsClient.kt`, `JapaneseTtsManager.kt`, `SystemVoiceSelector.kt`, `FlashcardSections.kt`, `TodayGeneratorPanel.kt`, `FavoritesReviewView.kt`, `DeckBrowserItems.kt`, `SettingsTtsAndApiSections.kt`, `SettingsDataAndReminderSections.kt`, `backup_rules.xml`, `StudyViewModelTest.kt`, `CloudTtsAndCodecTest.kt` |
| 设置页语音模块去噪与无系统日语 TTS 自动兜底 | ① **两级当前生效状态板**：重构 `SettingsTtsSection` 顶部为「① 内置离线真人包（按实际入包条数动态展示 · 优先）+ ② 未命中内置包 / 新词补充（Gemini · 音色 / 免 Key 云端）」两层清晰状态卡，合并原底部重复的内置语音包行，试听时实时标明当前发声来源；② **自动屏蔽不可用的本机系统 TTS**：`TtsEngineStatus` 新增 `isSystemJapaneseAvailable`、`isSystemTtsChecked`、`fallbackEngineBadge`、`fallbackEngineDetail` 与 `lastPlayedSourceLabel`；当手机未安装本机日语语音包时，设置页隐藏「本机引擎」分段项与底部「本机系统语音设置」行，`MainActivity` 与 `JapaneseTtsManager` 同步将遗留 `SYSTEM_ONLY` 自动回退至云端补充管线；③ **渐进式披露与测试覆盖**：仅在配置 Gemini API Key 且选中「AI 真人」时展开 Gemini 音色下拉框，消除无 Key 时的冗余控件；`CloudTtsAndCodecTest` 新增内置音频索引校验与无本机日语 TTS 时的状态机自动回退测试 | `SystemVoiceSelector.kt`, `JapaneseTtsManager.kt`, `MainActivity.kt`, `SettingsTtsAndApiSections.kt`, `CloudTtsAndCodecTest.kt` |
| SRS 间隔重复、主动回忆、个人备注、历史场景筛选、官方模型核对与桌面小组件 | ① **轻量 SRS 艾宾浩斯遗忘曲线 & 错题本**：`StudyCard` 新增 `reviewCount`、`wrongCount`、`nextReviewDate`、`lastReviewedDate` 持久化字段（JSON 向后兼容）；掌握后按 `1 → 3 → 7 → 14 → 30 → 60` 天动态推算下次复习日，答错随堂自测累计 `wrongCount` 并立即置为到期；今日页与历史页均新增「到期 SRS 复习」快捷横幅，历史页新增「到期复习（DUE）」「错题本（MISTAKES）」筛选与一键启动的到期专享划卡/滑页复习模式；② **主动回忆遮罩 & 个人项目备注**：新增持久化 `isRecallMaskEnabled` 与 `RecallMaskTogglePill`（「遮释义 / 显释义」），隐藏中文释义、例句翻译与易错剖析并在点击揭晓或完成自测后自动展开；`StudyCard` 新增 `personalNote` 字段与 `FlashcardPersonalNoteSection` 卡片内联编辑区，并支持在历史页检索备注内容；③ **历史复习页场景筛选**：补齐四大 IT 职场场景横向筛选 Chip 行（`history_scenario_filter_*`）与一键重置筛选，接入 `StudyDerivedMemo.HistoryBucket` 缓存；④ **核对官方 Gemini 模型清单 & 支持自定义模型 ID**：将内置预设更新为官方稳定模型（默认 `gemini-2.5-flash`，含 `gemini-2.5-flash-lite`、`gemini-2.5-pro`、`gemini-2.0-flash`），自动平滑迁移旧版占位符模型名，并在设置页支持手填任意自定义模型 ID（自动去除 `models/` 前缀）；⑤ **零依赖原生桌面小组件**：新增 `DailyStudyWidgetProvider`（Tokyo Tech Stationery 浅/深色自适应），实时展示今日学习进度、到期复习角标与精选 IT 词卡，支持原地点击「换一词」切换及点击卡片深链直达 `MainActivity` 对应闪卡 | `StudyModels.kt`, `CardJsonCodec.kt`, `SettingsStorage.kt`, `StudyCardOperations.kt`, `StudyUiState.kt`, `StudyViewModel.kt`, `KanaTogglePill.kt`, `FlashcardSections.kt`, `FlashcardView.kt`, `TodayCardsScreen.kt`, `HistoryScreen.kt`, `FavoritesReviewView.kt`, `FavoritesScreen.kt`, `DeckBrowserScreen.kt`, `SettingsTtsAndApiSections.kt`, `DailyStudyWidgetProvider.kt`, `widget_daily_study.xml`, `MainActivity.kt`, `AndroidManifest.xml`, `StudyViewModelTest.kt`, `CloudTtsAndCodecTest.kt` |
| 历史复习页 UI 深度重构（对齐 Tokyo Tech Stationery × HyperOS 4） | ① **顶部瘦身与可滚走微光概览卡**：新建模块化组件 `HistoryComponents.kt`，将原 270dp 顶部堆叠区收拢为「42dp 紧凑胶囊搜索 + 假名 + 全库」单行工具栏与「轻量状态胶囊 + 右侧可折叠场景语义圆点抽屉」，并将融合了 SRS 到期入口与统计的微光弧线档案概览卡（`HistoryArchiveOverviewCard`）移入 `LazyColumn` 随滚动自然让位，首屏列表可视高度大幅提升；② **按日期吸顶分组**：`StudyCardOperations` 新增 `groupHistoryCardsByDate` 与 `buildSrsStatusInfo` 纯函数，`LazyColumn` 按「今天 / 昨天 / YYYY·MM·DD」不透明吸顶分组头展示学习脉络；③ **细描边文具词卡与物理微交互**：淘汰阴影 `ElevatedCard`，升级为 `0.85dp` 极细描边和纸卡，日期上移释放顶栏，右上角仅外露「朗读 + 星标」，将破坏性「删除」收进「更多（⋮）」菜单（保留两级危险弹窗与撤销）；卡片内直接展示个人备注单行浅底预览与 SRS 下次复习倒计时/逾期天数足标；补充卡片入屏轻微上浮位移动画（`graphicsLayer` 14dp 上浮 + 0.985→1 渐显）与星标点击点赞式弹性缩放 + 琥珀微光扩散环反馈 | `HistoryScreen.kt`, `HistoryComponents.kt`, `StudyCardOperations.kt`, `StudyViewModelTest.kt` |
| 顶部悬浮微光磨砂提示胶囊（替换默认底部 Snackbar） | ① **全新 `StationeryToastHost`**：彻底替换深色模式下刺眼纯白且遮挡底栏的原生 M3 底部 `Snackbar`，在 `MainActivity` 顶层叠加对齐状态栏安全区下方 `8dp` 的顶部居中悬浮磨砂胶囊（自适应和纸白/午夜靛蓝高层磨砂底、`0.85dp` 语义渐变细描边、左缘径向微光与 `26dp` 语义圆标徽章）；② **去叉号、轻滑关闭与紧凑撤销**：移除冗余 `×` 按钮，支持向上轻推与左右轻扫跟手关闭（附弹簧回弹），仅删除/取消收藏等可回退操作在右侧渲染 `>= 48dp` 触控热区的紧凑「撤销」胶囊；③ **即时顶替与动效统一**：`AppMotion` 新增 `toastEnterTransition` / `toastExitTransition`，连续操作直接刷新当前胶囊内容并附微缩放反馈，彻底消除原生 Snackbar 逐条排队卡顿；`StudyViewModelTest` 补齐 6 态语义色分类单测 | `StationeryToastHost.kt`, `AppMotion.kt`, `MainActivity.kt`, `StudyViewModelTest.kt` |
| 设置页极简值回显与分层重构 | ① **首屏单行瘦身与去噪**：将原 6 分组超长瀑布流重构为「约 60dp 单行品牌状态栏（点击 AI 状态胶囊直达配置）+ 3 大极简分组（学习体验 / AI 与词库 / 数据与维护，共 7 行）」，删除所有说明书式副标题、英文全大写分组尾标及跨区块重复提示（文字量削减约 85%），首页图标统一降噪为低饱和单色；② **核心快捷操作与高频底部弹窗**：首页「日语语音」保留右侧一键试听圆钮、「每日提醒」融合可点时间胶囊与开关同行直达；点击「外观与字号（内置实时字号预览条）」「日语语音」「Gemini AI 引擎」「备份与恢复」分别呼出轻盈 `ModalBottomSheet`；③ **低频维护二级页隔离**：新增 `SettingsMaintenanceScreen`（走 `AppMotion.stateRevealTransform()` 零残影穿透切入 + `BackHandler` 返回拦截），收纳三列可点击离线库存、AI 预缓存、扩展词库导入、载入示例、测试通知及条件展示的「清理与重置」危险区（100% 沿用两级 `DangerousActionConfirmDialog`） | `SettingsComponents.kt`, `SettingsScreen.kt`, `SettingsTtsAndApiSections.kt`, `SettingsDataAndReminderSections.kt`, `strings.xml` |
| 今日卡片页极简重塑与单手悬浮底坞重构 | ① **极简顶行与单槽位防叠压**：移除厚重顶栏卡片，升级为无框顶行（`今日 x/y` + 趋势胶囊 + `小结` + `抽卡`）配 `3dp` 极细进度发丝线；将「SRS 到期提醒」与「离线状态」收敛至单优先级槽位，彻底消除多横幅叠压；② **抽卡与七日趋势升级为底部弹窗**：`GeneratorBottomSheet`（统一改用 `StationerySegmentedControl` 替代厚重原生分段按钮、合并重复库存报数）与 `WeeklyTrendBottomSheet`（3 列统计条 + 64dp 曲线图 + 7 日进度环，并清理旧版未使用死代码）均改由 `ModalBottomSheet` 承载，永不挤压主闪卡，默认收起不自动弹窗；③ **悬浮底坞与单手开关归位**：以留白悬浮药丸底坞 `TodayFloatingStudyDock` 替代紧贴全局导航栏的实心双层底栏，左侧翻页导航（`< 1/5 >`）、右侧统一收拢 `假名` / `遮罩` / `划卡` 三枚等高紧凑开关（全员补齐 `>= 48dp` 触控热区）；修正空状态移除突兀的全宽底部小结条；④ **主闪卡去框套框提纯**：例句、暖色剖析、未答自测选项与项目备注改用柔和无框浅底色块，清除「例文 / 现场例句」重复标签并精简提示语；划卡模式下底部手势提示与紧凑「标记已掌握」胶囊同行共处降噪 | `TodayCardsScreen.kt`, `TodayGeneratorPanel.kt`, `WeeklyTrendChart.kt`, `KanaTogglePill.kt`, `FlashcardView.kt`, `FlashcardSections.kt`, `StudyUiState.kt`, `StudyViewModel.kt` |
| 收藏夹与专享复习页 UI 深度重构（对齐历史页与今日页底坞） | ① **顶部大幅瘦身与概览卡滚走**：重构 `FavoritesScreen` 顶部三层常驻堆叠区为「42dp 细描边搜索胶囊 + 行内 `KanaTogglePill`」单行工具栏与带计数轻量状态胶囊（全部 / 待复习 / 已掌握 + 条件行内重置），将去冗余英文副标的琥珀金微光概览卡移入 `LazyColumn` 首项随滚动让位，释放首屏列表视口；② **细描边文具词卡与 SRS/备注融合**：淘汰阴影 `ElevatedCard`，全面对齐历史页 `0.85dp` 极细描边和纸词卡，补齐入屏 `graphicsLayer` 上浮微动效、星标轻压弹簧反馈、单行浅底个人项目备注预览、场景圆点/到期/已掌握/错题微标，以及底部等宽 `日期 · SRS 排期/逾期` 足标；③ **专享复习模式同步悬浮底坞**：升级收藏夹与历史到期 SRS 共用的 `FavoritesDeckReviewView`，移除拥挤易截断的深色反色顶栏，改用无框返回顶行（右侧等宽掌握进度徽章）+ `3dp` 进度发丝线，底部升级为与今日页完全同源的 `favorites_floating_dock` 悬浮药丸底坞，将 `< 1/N >` 与单手 `假名 / 遮罩 / 划卡` 开关统一归位（全员 `>= 48dp` 触控热区） | `FavoritesScreen.kt`, `FavoritesReviewView.kt`, `KanaTogglePill.kt` |
| 全应用 UI 动效、转场与细节微交互体系化打磨 | ① **统一动效原语与系统减弱动效适配**：新增 `MotionPrimitives.kt`（四级分层触觉 `StationeryHaptics`、`pressScale` 精密按压反馈、`stationeryItemEntrance` 列表渐进浮现、实时三柱声波 `StationeryAudioWave`、统一星标爆发 `AnimatedFavoriteStarIcon`、纵向滚动数字 `RollingCounterText` 与带薄荷微光扫光的 `MasteryProgressHairline`）；`AppMotion.kt` 新增 `LocalReducedMotion` 自动监听系统 `ANIMATOR_DURATION_SCALE == 0f`（无额外设置开关）、方向感知零残影穿透转场 `hierarchicalTransform` 与 `bottomBarEnter/ExitTransition`；`Theme.kt` 注入全局 `LocalReducedMotion` 并实现 220ms 浅/深色切换色彩平滑过渡；② **根导航与高频控件精细化**：`MainActivity` 为底栏增加显隐平滑过渡与图标轻弹、全屏二级页接入方向感知穿透转场；`StationerySegmentedControl` 升级为平滑滑动高光浮块；`KanaTogglePill` / `RecallMaskTogglePill` / `QuickSwipeTogglePill` 补齐按压缩放、圆点脉动、图标态变与 180° 旋转换向；搜索框聚焦边框平滑染色；③ **学习核心反馈与全掌握微光祝贺**：`FlashcardView` / `FlashcardSections` 落地标记已掌握顶部薄荷扫光、主动回忆遮罩轻纱揭晓、TTS 按钮实时声波与同心涟漪、自测答错阻尼微抖 + 答对微弹 + 分层震动；今日页与专享复习页在达成 100% 全掌握时触发进度条薄荷微光扫过 + 徽章弹性轻弹 + 双拍庆贺震动；`SwipeableMarkCard` 增加超阈值橡皮筋阻尼与越界徽章轻弹；`WeeklyTrendChart` / `DailySummaryDialog` / `DangerousActionDialog` / `ShimmerFlashcard` 同步打磨；④ **词库浏览器与设置页视觉/动效统一**：`DeckBrowserItems` 由 `ElevatedCard` 统一升级为 `0.85dp` 细描边文具卡并接入声波与星标原语，外观字号弹窗预览支持弹簧实时缩放，条件面板统一走平滑展开收起 | `AppMotion.kt`, `MotionPrimitives.kt`, `Theme.kt`, `MainActivity.kt`, `SettingsComponents.kt`, `KanaTogglePill.kt`, `StationeryToastHost.kt`, `FlashcardView.kt`, `FlashcardSections.kt`, `SwipeableMarkCard.kt`, `WeeklyTrendChart.kt`, `DailySummaryDialog.kt`, `DangerousActionDialog.kt`, `ShimmerFlashcard.kt`, `TodayCardsScreen.kt`, `TodayGeneratorPanel.kt`, `FavoritesReviewView.kt`, `FavoritesScreen.kt`, `HistoryScreen.kt`, `HistoryComponents.kt`, `DeckBrowserScreen.kt`, `DeckBrowserItems.kt`, `SettingsScreen.kt`, `SettingsTtsAndApiSections.kt`, `SettingsDataAndReminderSections.kt` |
| 修复设置页外观/语音/抽卡弹窗分段器闪退 | 定位并根治点击设置页「外观与字号」（及所有使用 `StationerySegmentedControl` 的弹窗）闪退：`StationerySegmentedControl` 移除 `IntrinsicSize.Min` + `BoxWithConstraints`（`SubcomposeLayout` 不支持固有尺寸测量导致的 `IllegalStateException`），改为 `Modifier.matchParentSize().layout { ... }` 零 `SubcomposeLayout` 弹簧滑动浮块；新增 `SettingsAndMotionUiTest.kt` Robolectric Compose UI 回归测试覆盖外观/语音弹窗点击、主题/字号切换与固有尺寸兼容性 | `SettingsComponents.kt`, `SettingsAndMotionUiTest.kt` |

---

## 4. 当前系统基线快照（接手速览）

截至本次交接，全项目编译稳定、文档与代码 100% 同步，核心基线如下：

- **词库规模与全库检索**：内置离线词库 **549 张**（`assets/offline_it_jp_deck.json` 20 张 + `assets/decks/core_it_jp_expansion_40.json` 40 张 + `assets/decks/it_jp_master_expansion_489.json` 489 张已校对无错词卡）+ 16 张跨 7 日示例词卡 + 独立可导入扩展池 `custom_offline_deck.json` + AI 通勤缓冲池 `offline_queue.json`；配套 `DeckBrowserScreen` 支持跨全库即时查重检索、来源/状态/场景多维筛选、闪卡预览、一键加入今日学习/收藏及查无结果一键带入 AI 精解生成。
- **日语语音管线（开箱全量离线真人语音，彻底脱离系统日语包）**：
  - 五级播放优先级：`assets/audio/b_<hash>.m4a`（**Priority #0 APK 内置离线真人语音包，已 100% 打包 1,123 条 `ja-JP-NanamiNeural` 28 kbps `.m4a`，总计 12.68 MB**，零延迟离线秒播）→ `filesDir/tts_audio_cache/gm_*.wav`（**仅缓存 Gemini 大模型真人发音**，用于新粘贴原文生成的卡片）→ Gemini 原生真人 TTS（BYOK，5 音色）→ Google 免 Key 云端实时流（`cacheDir/tts_ephemeral_stream/` 临时播放，播完/停止即删，**绝不落盘缓存**）→ 本机系统 TTS 兜底。
  - 全闪卡覆盖：`FlashcardView`（词条 + 例句）、`FavoritesScreen` 列表项、`HistoryScreen` 列表项及 `DailySummaryDialog` 均配有一键朗读按钮；支持 `0.78× / 0.92× / 1.05×` 变速不变调与 `AudioFocus` 闪避。
- **学习闭环与桌面触达（SRS + 主动回忆 + 个人备注 + 桌面小组件）**：
  - 轻量艾宾浩斯 SRS 排期（`1 → 3 → 7 → 14 → 30 → 60` 天）+ 错题本计数 + 今日/历史双入口到期专注复习；
  - 全局持久化主动回忆遮罩开关（`RecallMaskTogglePill`）+ 每张闪卡内联可编辑的「个人项目备注」（支持历史页模糊检索）；
  - 历史复习页支持「状态（全部/到期/错题本/待复习/已掌握）× 四大职场场景 × 关键词」三维联合筛选；
  - 零依赖原生 Android 桌面小组件（`DailyStudyWidgetProvider`），支持浅/深色自适应、今日进度条、到期角标、「换一词」原地轮播与点击深链直达应用内对应词卡。
- **官方 Gemini 模型清单与自定义模型**：默认 `gemini-2.5-flash`（预设含 `gemini-2.5-flash-lite`、`gemini-2.5-pro`、`gemini-2.0-flash`），支持手填任意自定义模型 ID，并自动迁移旧版占位符模型名。
- **全应用危险操作确认体系（`DangerousActionDialog.kt`）**：
  - `CRITICAL`（高危红警）：清空全部本地卡片（含二次勾选确认防误触）、清空自建离线词库。
  - `CAUTION`（暖珊瑚提示）：清空大模型离线语音缓存、清空 AI 通勤缓冲池、清除已保存的 API Key、历史列表删除单张词卡（删后仍保留顶部悬浮微光提示胶囊的「撤销」双重保险）。

---

## 5. 已评估保留方案与建议后续 Roadmap

目前所有已实现功能均稳定可用，无阻断性 Bug。以下是已调研保留的技术方案与下一阶段高价值演进方向（按优先级建议）：

1. **【已完成落地】内置 549 词库真人语音离线打包方案（`assets/audio/`）**：
   - **已全量入包**：`app/src/main/assets/audio/` 已完整打包 **1,123 条**（100.0%，缺失 0 条）Microsoft Neural 日语真人女声（`ja-JP-NanamiNeural`）28 kbps `.m4a` 音频，总体积 **12.68 MB**，涵盖全部 549 张内置词卡 + 16 张示例词卡 + 设置页试听句，已通过 `compile_applet` 编译打包验证。
2. **【已完成落地】轻量 SRS 间隔重复 + 错题本 + 主动回忆 + 个人备注 + 历史场景筛选 + 桌面小组件**：
   - 已全量落地并通过编译与 Robolectric 回归测试，覆盖艾宾浩斯排期、错题追踪、到期专享复习、主动回忆遮罩、个人项目备注、历史场景筛选、官方 Gemini 模型核对/自定义输入与零依赖桌面小组件。
3. **拍照 / 截屏 OCR 识别式样书制卡（扩展「粘贴原文精解」）**：
   - 文本粘贴原文 AI 精解已落地，后续可进一步结合 Android Photo Picker / ML Kit 日语 OCR，实现拍电脑屏幕式样书直接填入精解输入框。
4. **通勤盲听自动连播模式（扩展 TTS）**：
   - 云端真人语音、大模型缓存与三档语速切换已落地，后续可在今日页与收藏夹增加「自动连播」开关（按 词条 → 停顿 → 例句 → 自动翻下张循环播报，适合电车盲听）。
5. **平板 / 折叠屏自适应增强**：
   - `MainActivity` 与 `HistoryScreen` 目前使用 `widthIn(max = 640.dp)` 居中约束，后续可在 `Expanded` 宽度下升级为 `NavigationRail` + 历史列表-卡片详情左右双栏布局。
6. **Robolectric 回归测试补齐（已覆盖核心数据、TTS、SRS、小组件与 ViewModel 状态机）**：
   - `StudyViewModelTest.kt`、`OfflineCardRepositoryTest.kt`、`CloudTtsAndCodecTest.kt` 与 `ExampleRobolectricTest.kt` 已覆盖编解码、离线三层抽卡、全库聚合去重、WAV 封装、TTS 分块与冷启动同步、密钥迁移、SRS 排期与错题/到期复习、主动回忆与备注、历史场景筛选、自定义模型迁移、桌面小组件候选池/深链与并发一致性；后续可继续补充 Compose UI 交互层自动化测试。
