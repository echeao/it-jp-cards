# 开发指南、测试规范与 `testTag` 速查表

本文档提供常用构建/测试命令、变更后文档自动同步规范、功能扩展标准路径，以及全项目既有 UI `testTag` 清单（修改 UI 时务必保留）。

---

## 0. 强制工作流：每次修改后的文档同步检查（参见 [`AGENTS.md`](../AGENTS.md)）

每次完成代码修改并通过 `compile_applet` 编译校验后、结束回复之前，**必须自动检查并更新以下文档（无需用户提醒）**：

1. **`HANDOVER.md`**：更新顶部日期与「已完成功能与历史迭代记录」表；如涉及新红线或 Roadmap 项完成，一并更新。
2. **`docs/ARCHITECTURE.md`**：若增删文件、重构模块职责、新增持久化字段/键名或更改 API/离线流程，必须同步更新。
3. **`docs/DESIGN_AND_MOTION_SYSTEM.md`**：若调整页面结构、视觉层次、组件规范或 `AppMotion` 动画参数，必须同步更新。
4. **`docs/DEVELOPMENT_AND_TESTING.md`**：若新增或变更任何 `testTag`、构建方式或功能扩展路径，必须同步更新下方速查表。
5. **`README.md`**：若核心产品能力或顶层文档入口有变化，同步更新。

---

## 1. 构建与测试命令

> **注意**：当前云端环境预装全局 `gradle`，**不要使用 `./gradlew`**；且无模拟器/ADB，**不要运行 `androidTest` 或 `adb`**。

- **日常编译校验**：在 AI Studio Agent 中优先调用 `compile_applet` 工具；命令行等价任务为：
  ```bash
  gradle :app:assembleDebug
  ```
- **运行本地 JVM 单元测试与 Robolectric 测试**：
  ```bash
  gradle :app:testDebugUnitTest
  ```
- **禁止随意运行 `gradle clean`**：会大幅拖慢增量构建速度。

---

## 2. 常见需求的标准扩展路径

### 2.1 新增一个 Gemini 模型选项

1. 在 `model/StudyModels.kt` 的 `GeminiModelOptions.supportedModels` 列表中添加模型 ID（如需设为默认，同步更新 `DEFAULT_MODEL`）。
2. `SettingsStorage.kt` 与 `SettingsScreen.kt` 会自动读取 `supportedModels` 渲染下拉选择并做白名单校验，无需改动存储层。

### 2.2 新增一个职场训练场景

1. 在 `model/StudyModels.kt` 的 `StudyScenario` 枚举中增加新项（提供 `displayName`、`shortLabel`、`promptGuidance`）。
2. 在 `ui/theme/ScenarioStyle.kt` 的 `scenarioColorTokensFor()` 中为该场景关键词补充浅/深色低饱和配色。
3. 在 `data/OfflineCardRepository.kt` 的 `matchesScenario()` 中补充关键词匹配规则，并按需向 `assets/offline_it_jp_deck.json` 补充对应词条。

### 2.3 扩充内置离线精选词库或测试数据

- **内置离线精选库**：编辑 `app/src/main/assets/offline_it_jp_deck.json`，遵循 `CardJsonCodec` 字段结构（`id`, `created_date`, `created_at_millis`, `category`, `target_term`, `kana_reading`, `meaning_cn`, `example_sentence`, `example_kana`, `example_translation`, `logic_breakdown`, `quiz`, `is_mastered`）。
- **测试数据集**：编辑 `data/SampleTestDataProvider.kt`（注意保持与 `offline_it_jp_deck.json` 词条不重叠，以便同时验证离线抽卡去重效果）。

### 2.4 给 `StudyCard` 新增持久化字段

1. 在 `model/StudyModels.kt` 的 `StudyCard` 中添加带默认值的属性。
2. 在 `data/CardJsonCodec.kt` 的 `encodeCard` 与 `decodeCard` 中同步读写（解码必须使用 `opt*` + 默认值，确保兼容用户已导出的旧版备份 JSON）。

---

## 3. 核心 UI `testTag` 速查表

重构或美化界面时，**请务必保留以下 `testTag`**，确保自动化 UI 校验与回归测试持续可用：

### 全局导航与通用开关（`MainActivity.kt` & `KanaTogglePill.kt`）

- `nav_tab_today` / `nav_tab_history` / `nav_tab_settings` — 底部三大导航 Tab
- `global_kana_toggle` — 全局假名开关圆点胶囊（就近挂载于今日悬浮控制条、历史复习模式顶条及历史筛选栏右侧）

### 今日卡片页（`TodayCardsScreen.kt` & `WeeklyTrendChart.kt` & `SwipeableMarkCard.kt`）

- `offline_status_banner` — 顶部实时离线状态条
- `history_review_banner` — 历史卡片复习模式返回顶条
- `today_progress_text` — `今日 x/y` 进度文字
- `weekly_trend_toggle_chip` — 7 日趋势折叠胶囊
- `quick_swipe_mode_toggle` — `划卡 / 滑页` 模式切换胶囊
- `toggle_generator_button` — `生成 / 收起` 面板按钮
- `generator_panel`、`scenario_dropdown`、`batch_count_segmented`、`batch_count_1/3/5`
- `generate_cards_button`、`offline_draw_primary_button`、`offline_draw_secondary_button`、`goto_settings_inline_button`
- `today_cards_pager` — `HorizontalPager` 容器
- `swipeable_mark_container_<cardId>` — 单卡左右划卡容器
- `prev_card_button`、`pager_counter_text`、`next_card_button`、`daily_summary_button`

### 闪卡核心组件（`FlashcardView.kt`）

- `flashcard_container` — 整张卡片 Surface
- `flashcard_term_header` — 顶部固定词条区
- `flashcard_scrollable_body` — 底部 `weight(1f)` 独立滚动区
- `card_mastered_badge` — 右上角「已掌握」徽章
- `card_target_term`、`card_kana_reading`、`speak_term_button`
- `card_example_sentence`、`speak_example_button`
- `quiz_option_0` / `quiz_option_1` / `quiz_option_2`、`reset_quiz_button`、`quiz_explanation_box`
- `toggle_mastered_button` — 底部「标记已掌握 / 取消掌握」按钮
- `swipe_gesture_hint_text` — 划卡手势提示文字
- `scroll_more_cue_pill` — 底部「下滑查看自测」提示胶囊

### 历史复习页（`HistoryScreen.kt`）

- `history_search_input`、`clear_search_button`
- `history_filter_all` / `history_filter_pending` / `history_filter_mastered`
- `history_stats_text`、`history_list`
- `history_item_<cardId>`、`delete_history_item_<cardId>`

### 设置与备份页（`SettingsScreen.kt` & `SettingsComponents.kt`）

- `settings_overview_header` — 顶部工作台概览卡（含应用图标、指标与 AI/网络状态胶囊）
- `api_config_expand_row` — Gemini API 折叠摘要行
- `api_key_input`、`toggle_api_key_visibility_button`、`model_dropdown`、`save_settings_button`
- `appearance_settings_card`、`theme_mode_segmented`、`theme_mode_system/light/dark`、`font_scale_segmented`、`font_scale_standard/large`
- `daily_reminder_card`、`daily_reminder_switch`、`reminder_time_row`、`reminder_time_text`、`test_reminder_button`、`reminder_time_picker_dialog`、`confirm_reminder_time_button`
- `offline_prefetch_card`、`prefetch_queue_count_text`、`builtin_remaining_count_text`、`prefetch_offline_button`、`clear_prefetch_queue_button`
- `sample_data_card`、`export_json_button`、`import_json_button`、`load_sample_data_button`、`clear_all_cards_button`、`clear_all_cards_dialog`、`confirm_clear_all_cards_button`

---

## 4. 常见问题排查

1. **为什么离线抽卡抽不到新卡？**
   - 检查 `offline_queue.json` 与 `assets/offline_it_jp_deck.json` 中词条是否都已出现在当前 `allCards` 中（去重按归一化后的 `targetTerm` 判断）。清空测试数据或在联网时预缓存离线包即可恢复。
2. **为什么点击 TTS 朗读提示缺少语音包？**
   - `JapaneseTtsManager` 使用系统原生 Android TTS 引擎并请求 `Locale.JAPAN`；若模拟器或真机未安装日语语音数据，会通过 Snackbar 友好提示用户前往系统设置下载日语语音包。
3. **为什么不直接把依赖全取消注释？**
   - `app/build.gradle.kts` 中注释掉的依赖（Room、Retrofit、Firebase 等）是为了控制 APK 体积和加速构建；仅当新需求确实引入对应能力时再按需取消注释。
