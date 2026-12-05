# AGENTS.md — AI 协作与项目强制规范

> 本文件为「IT 日语随身卡（IT JP Cards）」仓库的最高优先级 AI 协作规则文件。任何 AI 助手在开启新对话、接手任务或修改代码时，**必须自动遵循本规范，无需用户重复提醒**。

---

## 1. 会话启动必读（Read First）

在修改任何代码文件前，先按需阅读以下项目真相源文档，确保延续既有设计、架构与审美共识：

1. [`HANDOVER.md`](HANDOVER.md) — 项目总览、核心红线、历史迭代记录与 Roadmap。
2. [`docs/DESIGN_AND_MOTION_SYSTEM.md`](docs/DESIGN_AND_MOTION_SYSTEM.md) — 视觉美学（Tokyo Tech Stationery × HyperOS 4）、布局约束与 `AppMotion` 动效规范（改 UI / 动画必读）。
3. [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — 目录结构、MVVM 状态机、本地存储、Gemini REST 协议与双轨离线逻辑（改数据 / 业务 / 模块结构必读）。
4. [`docs/DEVELOPMENT_AND_TESTING.md`](docs/DEVELOPMENT_AND_TESTING.md) — 构建/测试命令、扩展路径与全项目 `testTag` 速查表（改交互 / 控件必读）。

---

## 2. 强制规则：每次修改后自动更新交接与相关文档（MANDATORY）

**凡是在本轮对话中完成了代码修改（包括但不限于：新增功能、UI/排版重构、动效调优、Bug 修复、新增/删除文件、增改持久化字段或 `testTag`），在验证编译通过后、结束回复之前，必须主动同步更新交接文档与受影响的技术文档，严禁等待用户提醒。**

### 文档同步映射表

| 本轮变更类型 | 必须同步更新的文档 | 更新要点 |
| --- | --- | --- |
| **所有有效代码变更** | `HANDOVER.md` | 更新顶部的「最后更新」日期；在「已完成功能与历史迭代记录」表追加本轮变更摘要；若涉及新红线或 Roadmap 项已完成，同步更新对应条目 |
| **新增/删除/重构模块、数据字段、存储键、API 协议** | `docs/ARCHITECTURE.md` | 同步目录树、模块职责、数据模型字段说明、`SharedPreferences` / 文件清单或数据流说明 |
| **UI 视觉、布局结构、配色字体、组件风格或 `AppMotion` 动效调整** | `docs/DESIGN_AND_MOTION_SYSTEM.md` | 同步对应页面的布局规范、组件视觉层次、动效物理参数与防踩坑提示 |
| **新增/修改 UI `testTag`、构建方式、测试或功能扩展路径** | `docs/DEVELOPMENT_AND_TESTING.md` | 同步 `testTag` 速查表、扩展路径与常见问题排查 |
| **核心产品特性或顶层文档入口变化** | `README.md` | 同步特性概述与文档导航表 |

> **例外**：仅回答纯问答、未改动任何项目代码时，无需无意义刷新文档。

---

## 3. 项目不可逾越的核心红线

1. **构建、签名与包标识**：
   - 严禁修改/删除 `app/build.gradle.kts` 中的 `signingConfigs`、`buildTypes` 签名绑定及 `debug.keystore*`。
   - 严禁创建/编辑 `local.properties`。
   - 严禁修改 `applicationId`（`com.aistudio.itjpcards.kqmtxv`）与 `namespace`（`com.example`），不得重命名 `com/example/` 包目录。
   - 严禁移除 `metadata.json` 中的 `"MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"`。
2. **轻量化与自带 Key 工作流**：
   - 保持零 Room / Hilt / Retrofit / Firebase 的极简依赖策略，未用依赖在 `app/build.gradle.kts` 保持注释状态。
   - Gemini API 采用用户自带 Key + `HttpURLConnection` 直连 REST，严禁硬编码 API Key，勿擅自切换成强制登录/云端方案。
3. **视觉与交互底线**：
   - 坚守 **Tokyo Tech Stationery × HyperOS 4** 克制高级感：极细描边、柔和微光、高信噪比分组；**严禁回退廉价纯色粗顶条/粗左竖条、厚重堆叠卡片或大段冗余文案**。
   - 保持全局无常驻 `TopAppBar` 的大视口策略（`KanaTogglePill` 随学习场景就近挂载），保持 `FlashcardView` 的「顶部固定 + 底部 `weight(1f)` 独立滚动」双段架构。
   - 页面切换动画必须保持「顺序穿透淡变（Fade-Through）+ 不透明底色层 + `clipToBounds()`」，**严禁出现半透明双页重叠残影**。
   - 保留既有 `testTag` 与 `>= 48.dp` 触控热区。
4. **环境与验证**：
   - 容器无模拟器/ADB，禁止编写或运行 `androidTest` / `adb`。
   - 编译验证使用 `compile_applet`；命令行运行 Gradle 任务必须用 `gradle`（严禁 `./gradlew`），不要随意 `gradle clean`。
5. **APK 打包与云盘自动同步（强制）**：
   - **后续每次本地打包编译 APK（Debug 或 Release），必须自动将生成的 APK 同步一份至 Google Drive 目录 `J:\我的云端硬盘\shareCode\it-jp-cards\apks`**（推荐直接执行 `powershell -NoProfile -File scripts/build-and-sync-apk.ps1`，同时保留归档包与 `latest` 包）。
   - `scripts/sync-drive.ps1` 的 `/MIR` 镜像必须始终排除云盘侧 `apks/` 与 `handoff/` 目录，防止误删已同步的 APK 与交接补丁。
