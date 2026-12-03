# IT 日语随身卡（IT JP Cards）

> 面向在日软件工程师的轻量级、离线优先（Local-First）IT 职场日语随身闪卡 Android 应用。  
> 以「**Tokyo Tech Stationery（东京科技文具风）× HyperOS 4**」克制精致的视觉语言，将每天通勤的 3 分钟碎片时间转化为高信噪比的实战日语积累。

![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--36)-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Design](https://img.shields.io/badge/Design-Material%203%20%C2%B7%20Edge--to--Edge-1E3A8A)
![Architecture](https://img.shields.io/badge/Data-Local--First%20%C2%B7%20BYOK%20Gemini%20API-0F766E)

---

## 核心特性

### 1. 离线优先 1,000+ 大词库引擎 & 全库检索浏览器（日常零延迟、零 Token 消耗）
- **开箱 1,000 张精选离线词库**：内置 `offline_it_jp_deck.json`（20 张）+ `decks/` 下 7 个模块化词库包（核心扩充 40 + 精校大词库 489 + 5 个 N2–N1 高痛点专题包共 451 张：SRE 障害安全 / IT 外来语陷阱 / QA・UAT 发布 / 规格书长难句与高频搭配 / 职场折冲・見積・SES），均衡覆盖「仕様書読解」「コードコメント・設計書」「障害報告・原因分析」「Teams 仕様確認」四大真实职场场景，并支持 `assets/decks/*.json` 模块化自动加载。
- **词库总览与跨全库检索（`DeckBrowserScreen`）**：支持从设置页、历史复习页「搜全库」与今日抽卡面板直达全量词库，跨内置 1,000 词库、自建导入库、AI 缓冲池与已学记录毫秒级模糊查重、按来源/学习状态/场景筛选、预览完整闪卡并一键加入今日学习或收藏；查无结果时可一键带入今日页「粘贴原文精解」由 AI 即时生成。
- **自建扩展离线词库独立词池**：支持在设置页一键导入由 `scripts/generate_offline_deck.py` 批量生成的扩展 JSON 词库包，独立存储在 `custom_offline_deck.json` 中，**不会刷屏污染历史复习列表与 7 日趋势统计**。
- **三层智能抽卡优先级**：日常学习默认优先走离线抽卡（AI 通勤缓冲池 → 自建导入库 → 内置 1,000 张大词库），实时网络监测断网零中断；首次安装亦自动静默注入 **16 张跨 7 日示例词卡**。

### 2. 跨应用划词/分享、截屏识图与粘贴原文 AI 自主精解（先审后存 · BYOK）
- **真实难点粘贴、划词分享或截屏识图一键制卡**：在今日页抽卡面板切换至 **「粘贴原文精解」**，可直接粘贴最多 3,500 字日语式样书/PR/障害/Teams 原文，或点击「选截屏 / 拍照识图制卡」（零权限 Photo Picker + Gemini 多模态 `inlineData`）直接识别图片中的 IT 日语；亦可在其他 App 选中日语文本经系统划词菜单（`ACTION_PROCESS_TEXT`）或系统分享（`ACTION_SEND` 文本/图片）一键带入精解。模型自主判断知识密度并提取高价值词条（上限随模型自动适配 8–15 张），统一经双语审卡弹窗预览勾选后再入库。
- **模型自适应大批量制卡 & 5+溢流缓冲**：已移除低效的 1/3 张选项，单次批量按当前所选 Gemini 模型与 `outputTokenLimit` 自动适配（`5/8/10`、`5/8/12`、`5/10/15`、`5/10/20`），单次调用即可最大化产出：今日页生成超过 5 张时**前 5 张直入今日即学、余量自动进入 AI 通勤缓冲池**，设置页预缓存亦自动按模型上限拉满；并支持一键生成「AI 今日小结」（基于卡片状态指纹缓存，离线自动降级为本地重点清单）与日语激励金句朗读。

### 3. 沉浸式大视口闪卡、原地精修、通勤盲听连播与物理手势
- **去全局顶栏大视口**：移除常驻顶部标题栏，释放约 `64dp` 核心可视高度；紧凑圆点式「假名开关」与「遮释义（主动回忆）」胶囊按场景就近挂载。
- **双段式编辑感闪卡、主动回忆与原地微调**：顶部词条固定区 + 底部 `weight(1f)` 独立滚动区，小屏不裁切例句与自测；开启「遮释义」后先隐藏中文释义、例句译文与逻辑剖析，点击揭晓或答题后自动展开，并支持卡片内联记录个人项目备注；已入库闪卡支持原地微调分类、读音、释义、例句与剖析，或一键调用 **AI 重生成更贴合场景的新例句、剖析与配套微测验**。
- **划卡 / 滑页双模式 & 通勤盲听自动连播（Hands-Free Auto-Play）**：支持一键切换「左右划卡快速标记」与「自由滑页模式」；今日页、收藏夹专享复习与历史到期 SRS 复习均支持一键开启「盲听连播」（按 `词条 → 停顿 → 现场例句 → 重复 1×/2× → 自动翻页` 播报，支持仅待复习/循环，手动翻页、离屏或被电话/导航抢占音频焦点时自动暂停）。
- **内置离线神经日语语音 + 专题包按需预缓（方案 B，彻底脱离系统日语包）**：APK 已内置 **1,123 条 `ja-JP-NanamiNeural` 神经日语真人 `.m4a` 音频（12.68 MB，覆盖原 549 内置词卡 + 16 示例卡 + 试听句）**，完全断网也能零延迟秒播；剩余 451 词 5 个 N2–N1 专题包可在「设置 → 高级与数据维护」或「词库浏览器」查看离线语音覆盖率并**按需一键预缓 Gemini 真人 WAV**（支持随时停止与断点续缓，严格仅缓存大模型语音），未缓存或粘贴原文生成的卡片按需直连 Gemini 真人日语或免 Key 云端实时流（不占本机离线缓存），支持三档变速不变调（0.78×/0.92×/1.05×）与 `AudioFocus` 闪避。

### 4. 轻量 SRS 遗忘曲线、桌面小组件与数据自主掌控
- **艾宾浩斯 SRS 柔和排期、学习洞察 & 智能提醒**：掌握后按 `1 → 3 → 7 → 14 → 30 → 60` 天动态推算下次复习日，答错随堂自测采用柔和阶梯降级（避免长期记录直接归零）并立即到期；趋势弹窗升级为「近 7 天 / 学习洞察」双视图（覆盖四大 IT 职场场景掌握分布、未来 7 天 SRS 到期负荷预测与 Top-5 高频错题一键直达）；`AlarmManager` 每日提醒支持「今日达标静默免打扰」及点击直达「到期 SRS 专享复习」。
- **重点词汇收藏夹 & 历史三维筛选**：闪卡与历史列表均支持星标收藏与专享复习；历史复习页支持「状态（全部 / 到期复习 / 错题本 / 待复习 / 已掌握）× 四大 IT 职场场景 × 关键词（含个人备注）」实时多维检索。
- **零依赖原生自适应桌面小组件 & 长按图标快捷方式**：单组件支持拖拽自由切换 `2×2` / `4×2` / `4×3+` 三档版式，内置「和纸微光 / 轻透磨砂 / 纯净高对比」3 种外观质感与「智能 / 到期 / 收藏 / 错题」4 种词源队列，支持在桌面原地完成「主动回忆遮罩点按揭晓」「一键 `✓ 已掌握`（直写 SRS）」「`★` 星标收藏」「离线真人发音」与「上下换词」；设置页内置带实时预览的一键添加到桌面工坊及手动指引；长按桌面应用图标即可直出「快捷抽卡 / 原文解析 / 添加小部件」三项快捷入口。
- **最新 Gemini Flash/4 模型、实时拉取与免费额度追踪**：预设当前有效的 `gemini-3.8-flash`（默认）、`gemini-3.5-flash-lite`、`gemini-3.6-flash`、`gemini-4-hydrogen`、`gemini-4-neon`（自动迁移已停服旧模型），支持手填自定义模型 ID 与一键联网拉取账号真实可用模型；内置按太平洋时间午夜重置的每日免费额度统计与提醒（支持手动调整上限与 `429` 自动校准）。
- **简体中文 / 日本語 界面多语言即时切换**：在设置页「显示与语言」支持 `跟随系统 / 简体中文 / 日本語` 三态实时热切换，覆盖全应用界面、弹窗、通知与桌面小组件，同时保留闪卡释义、逻辑剖析与 AI 讲解为中文。
- **本地可见文件夹自动备份与智能合并（零账号 · 不含 API Key）**：在「设置 → 备份与同步」通过系统 SAF 绑定任意本地可见文件夹（无需登录或申请全盘存储权限），支持启动/回前台自动合并、词库与设置变更后 4 秒防抖自动落盘及两代滚动快照（`latest` + `prev` 自动容灾），严格排除 API Key，可自由搭配 Syncthing / DriveSync / 坚果云或 USB 换机迁移；同时保留手动 JSON 一键导出与去重合并导入及全应用统一的两级危险操作确认弹窗。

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
3. **GitHub Actions 云端自动打包与空间守护（零 Secrets 配置）**：
   - 推送代码至 `main` / `master` 分支（或在 Actions 手动触发 **Build APK & Rolling Prerelease**），云端自动复用仓库调试签名编译并原地覆盖更新仓库 Releases 顶部的 `latest-debug` 预发布 APK（手机端可直接覆盖安装不丢进度）。
   - 每次打包完成后立即自动清理旧构建产物（恒定仅保留最新 1 份）与旧 Gradle 缓存，并配套每周日定时巡检工作流（**Scheduled Storage Cleanup**，亦支持一键全清缓存），防止占满 GitHub 免费存储配额。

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
| **语音与提醒** | 内置 1,123 条神经日语 `.m4a`（`MediaPlayer` + `PlaybackParams` 变速）+ Gemini 真人 TTS 缓存 + Google 免 Key 实时流 + 系统 TTS + `AlarmManager` |

---

## 项目目录结构

```text
.
├── AGENTS.md                            # AI 协作规则与变更后自动同步文档规范
├── HANDOVER.md                          # 项目交接总览、核心红线、迭代日志与 Roadmap
├── docs/
│   ├── ARCHITECTURE.md                  # 系统架构、数据模型、持久化与三层离线流转
│   ├── DESIGN_AND_MOTION_SYSTEM.md      # 视觉设计语言、布局规范与 AppMotion 动效手册
│   └── DEVELOPMENT_AND_TESTING.md       # 构建/测试命令、500+ 词库脚本指南与全项目 testTag 速查表
├── .github/workflows/
│   ├── build-apk.yml                    # 主分支自动打包 Debug APK、覆盖更新 latest-debug 预发布并即时清理旧缓存/产物
│   └── cleanup-storage.yml              # 每周定时巡检清理 GitHub Actions 缓存与产物（支持手动一键全清）
├── scripts/
│   ├── cleanup_github_storage.py        # 零依赖 GitHub Actions 缓存与构建产物清理脚本（输出空间对比简报）
│   ├── generate_offline_deck.py         # 零依赖 Python 3 批量生成与校验 500+ 离线词库 JSON 脚本
│   └── generate_bundled_audio.py        # 自动化批量生成并压制 1,123 条离线真人语音包（.m4a）脚本
└── app/src/main/
    ├── assets/
    │   ├── offline_it_jp_deck.json      # 内置 20 张基础精选 IT 日语离线词库
    │   ├── decks/                       # 模块化内置离线扩充词库目录（含 40 + 489 + 5 大 N2–N1 专题包共 980 张，全内置合计 1,000 张）
    │   └── audio/                       # 已打包的 1,123 条神经日语离线真人 .m4a 音频（12.68 MB，覆盖原 549 词 + 16 示例 + 试听句）
    ├── res/font/                        # 本地字体：Plus Jakarta Sans & JetBrains Mono
    └── java/com/example/
        ├── MainActivity.kt              # 入口、Edge-to-Edge、主题联动、无顶栏 Scaffold、底栏零残影切换
        ├── model/                       # StudyCard、CardQuiz、StudyScenario、DeckCatalogEntry 等不可变模型
        ├── viewmodel/                   # StudyViewModel 与 StudyUiState
        ├── data/                        # GeminiApiClient（含多模态识图）、ImagePayloadEncoder、CardStorage、LocalFolderSyncStorage/Codec、OfflineCardRepository、NetworkMonitor 等
        ├── tts/                         # CloudJapaneseTtsClient & JapaneseTtsManager 五级混合日语语音引擎
        ├── reminder/                    # 每日提醒调度、实时快照评估广播接收、达标免打扰与到期直达通知
        ├── widget/                      # 零依赖原生三档自适应桌面小组件、离线发音器与长按/外部分享深链解析（DailyStudyWidgetProvider 等）
        └── ui/
            ├── theme/                   # Color、Theme、Type、ScenarioStyle、AppMotion
            ├── screens/                 # TodayCardsScreen、FavoritesScreen、HistoryScreen、DeckBrowserScreen、SettingsScreen
            └── components/              # FlashcardView、CommuteAutoPlayBar、CardEditorSheet、TopicAudioPrecacheSection、SwipeableMarkCard、KanaTogglePill、WeeklyTrendChart、LearningInsightsSection、SettingsComponents、DangerousActionDialog 等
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
