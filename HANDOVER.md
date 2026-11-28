# 项目交接总览（AI & 开发者无缝衔接指南）

> 最后更新：2026-11-27  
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
   - **禁止回退 AI 模板风**：闪卡顶部严禁恢复纯色粗横条，解析区块严禁恢复 4dp 粗左竖条；设置页必须维持「微光工作台概览卡 + 20dp 细描边分组列表 + 可折叠表单 + 轻盈胶囊分段选择器」，严禁回退为大段文案与厚重堆叠按钮卡片。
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

---

## 4. 当前已知边界与建议后续 Roadmap

目前所有已实现功能均稳定可用，无阻断性 Bug。以下是自然延伸的下一阶段高价值演进方向（按优先级建议）：

1. **间隔重复复习算法（SRS / 艾宾浩斯遗忘曲线）**：
   - 在 `StudyCard` 增加 `reviewCount`、`nextReviewDate`、`easeLevel`（兼容旧 JSON 默认值），在「历史复习」增加「今日到期复习」队列。
2. **自定义词卡录入 / 拍照识别式样书制卡**：
   - 允许用户粘贴一段真实日语式样书或 Teams 消息，由 Gemini 提取关键难点并直接生成专属学习卡。
3. **TTS 语音精细控制**：
   - 在设置页增加日语朗读语速调节（如 0.75x / 0.95x / 1.15x）与自动跟读连播模式（适合电车通勤盲听）。
4. **错题本与标签多维筛选**：
   - 在「历史复习」增加按四大职场场景（仕様書 / 注释 / 障害 / Teams）筛选的横向 Chip 栏。
5. **平板 / 折叠屏自适应增强**：
   - `MainActivity` 与 `HistoryScreen` 目前使用 `widthIn(max = 640.dp)` 居中约束，后续可在 `Expanded` 宽度下升级为 `NavigationRail` + 历史列表-卡片详情左右双栏布局。
6. **Robolectric 回归测试补齐**：
   - 目前测试目录下仅有 `ExampleUnitTest.kt` 和 `ExampleRobolectricTest.kt`，建议为 `CardJsonCodec`、`OfflineCardRepository` 去重抽取逻辑、以及核心 Compose UI 交互补充自动化单测。
