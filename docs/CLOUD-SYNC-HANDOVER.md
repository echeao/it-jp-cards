# IT 日语随身卡（it-jp-cards）云盘共享副本与智能体交接说明

> **给新对话 / 外部智能体的第一条提示**：  
> 你当前看到的如果是 Google Drive 中的 `it-jp-cards` 目录，它是一份**干净的源码镜像副本**，专门用于跨工具、跨会话阅读、分析与协作编辑。它**不是**可直接在云盘内运行 Gradle 构建或 Git 操作的完整工程环境。

---

## 1. 新会话 / 智能体交接阅读顺序

为避免遗漏项目红线或重复踩坑，请严格按以下顺序阅读：

1. **[`AGENTS.md`](../AGENTS.md)**：项目最高优先级 AI 协作规范（核心红线、零重依赖策略、视觉底线与改后强制同步文档规则）。
2. **[`HANDOVER.md`](../HANDOVER.md)**：项目总览、最新迭代记录、系统基线快照与 Roadmap。
3. **本文件（`docs/CLOUD-SYNC-HANDOVER.md`）**：了解云盘副本边界与协作回传规范。
4. **根目录 `.sync-meta.json`**（仅存在于云盘副本根目录）：查看本副本的同步时间、对应的本地 Git 分支与 Commit 哈希，确认上下文是否最新。
5. **按需阅读专项技术文档**：
   - 改 UI / 布局 / 动效必读：[`docs/DESIGN_AND_MOTION_SYSTEM.md`](DESIGN_AND_MOTION_SYSTEM.md)
   - 改数据 / 业务 / 模块结构必读：[`docs/ARCHITECTURE.md`](ARCHITECTURE.md)
   - 改交互 / 控件 / 测试必读：[`docs/DEVELOPMENT_AND_TESTING.md`](DEVELOPMENT_AND_TESTING.md)

---

## 2. 本副本的目录边界（刻意排除的内容）

为避免上百 MB 的 Gradle 构建缓存污染云盘、损坏 Git 索引或泄露本地密钥，以下目录/文件**故意未同步**到云盘副本中：

| 被排除项 | 说明 |
| :--- | :--- |
| `.git\` | 防止 Google Drive 文件级异步同步破坏 Git 索引；版本控制仅在本地主仓库进行。 |
| `build\`、`app\build\`、`.gradle\`、`.kotlin\`、`.build-outputs\`、`*.apk`、`*.aab` | Android / Gradle 构建产物与中间缓存，体积大且可在本地随时重建。 |
| `debug.keystore`、`*.keystore`、`*.jks`、`*.p12`、`*.key`、`local.properties`、`.env*` | 本地签名密钥与本机环境配置（`.env.example` 与 `metadata.json` 已保留）。 |
| `.idea\`、`.vscode\`、`.tmp.driveupload\`、`.tmp.drivedownload\`、`__pycache__\`、`.venv\` | IDE 私有缓存、Google Drive 临时上传目录与 Python 虚拟环境。 |

---

## 3. 外部智能体协作编辑规范

如果你需要在云盘副本中直接修改代码或文档，请严格遵守以下约定：

1. **可直接编辑**：`app/src/` 下的 Kotlin 源码、资源文件、词库 JSON、单元测试，`scripts/` 工具脚本与 `docs/`、`HANDOVER.md` 等文档。
2. **严禁触碰的项目红线（摘自 `AGENTS.md`）**：
   - 严禁修改/删除 `app/build.gradle.kts` 中的 `signingConfigs`、`buildTypes` 签名绑定。
   - 严禁修改 `applicationId`（`com.aistudio.itjpcards.kqmtxv`）与 `namespace`（`com.example`），不得重命名 `com/example/` 目录。
   - 严禁移除 `metadata.json` 中的 `"MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"`。
   - 严禁创建/编辑 `local.properties`，严禁硬编码任何 API Key 或密钥。
   - 保持零 Room / Hilt / Retrofit / Firebase 的极简依赖策略。
3. **严禁在云盘内执行的操作**：
   - 不要运行 `git init` 或手动创建 `.git\` 目录。
   - 不要在云盘目录内运行 `gradle` / `./gradlew` 构建任务，以免把上百 MB 构建产物写入云盘。
   - 不要覆盖或伪造 `.sync-meta.json`。
4. **交接输出模板**：每次在云盘编辑完成后，请在回复末尾给出：
   - **修改文件清单**（相对路径 + 改动摘要）
   - **文档同步情况**（是否已按 `AGENTS.md` 同步更新 `HANDOVER.md` 与对应 `docs/*.md`）
   - **建议本地执行的验证命令**（常规为 `gradle :app:testDebugUnitTest` 及编译验证）

---

## 4. 本地主仓库同步命令速查

所有同步操作均在本地主仓库 `d:\code\it-jp-cards` 通过 [`scripts/sync-drive.ps1`](../scripts/sync-drive.ps1) 执行，默认云盘目标路径为 `J:\我的云端硬盘\shareCode\it-jp-cards`。

```powershell
# 1. 预览将要推送到云盘的文件（不改动磁盘）
powershell -NoProfile -File scripts/sync-drive.ps1 -Mode Push -DryRun

# 2. 本地 -> 云盘：刷新干净源码镜像（同时更新云盘 .sync-meta.json）
powershell -NoProfile -File scripts/sync-drive.ps1 -Mode Push

# 3. 只读查看本地与云盘之间的双向差异
powershell -NoProfile -File scripts/sync-drive.ps1 -Mode Status

# 4. 云盘 -> 本地：拉回其他智能体的修改（默认不删除本地文件，且会检测本地未提交改动）
powershell -NoProfile -File scripts/sync-drive.ps1 -Mode Pull -DryRun
powershell -NoProfile -File scripts/sync-drive.ps1 -Mode Pull
```

### 推荐协作闭环

1. 本地发给智能体前：运行 `scripts/sync-drive.ps1 -Mode Push`。
2. 外部智能体在云盘阅读 / 编辑并给出改动清单。
3. 本地接收修改：运行 `scripts/sync-drive.ps1 -Mode Pull`（若本地已有未提交改动，先提交/暂存或确认后加 `-Force`）。
4. 本地审查与验证：`git diff` 核对每一处修改 → 本地运行 `gradle :app:testDebugUnitTest` 验证 → 确认无误后按需提交。
