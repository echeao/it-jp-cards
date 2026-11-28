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
- **运行本地 JVM 单元测试与 Robolectric 测试**（含 `ExampleUnitTest`、`ExampleRobolectricTest`、`OfflineCardRepositoryTest`、`CloudTtsAndCodecTest`、`StudyViewModelTest`）：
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

### 2.3 扩充内置离线词库或批量生成 500+ 自建大词库

- **模块化内置离线词库（APK 内置，当前 549 张）**：`OfflineCardRepository` 会自动加载 `assets/offline_it_jp_deck.json`（20 张）与 `assets/decks/*.json`（40 张核心扩充 + 489 张精校大词库）下全部词库并按 `target_term` 自动去重。直接向 `app/src/main/assets/decks/` 放入新的 JSON 文件即可无缝扩容。
- **500+ 自建大词库批量生成与校验脚本（推荐）**：使用仓库根目录的零依赖 Python 3 脚本 `scripts/generate_offline_deck.py`（支持 12 大 IT 职场子主题、断点续跑与自动排除内置词条）：
  ```bash
  # 在本地终端批量生成 500 张 IT 日语离线词库（支持中断后重跑自动续传）
  GEMINI_API_KEY="你的Key" python3 scripts/generate_offline_deck.py --target 500 --output my_it_jp_500.json

  # 仅校验任意 JSON 词库的格式完整性与去重情况
  python3 scripts/generate_offline_deck.py --validate-only my_it_jp_500.json
  ```
  生成完成后，将 `my_it_jp_500.json` 传至手机，在 App「设置 / 备份 → 离线大词库与通勤缓冲 → 导入扩展离线词库（JSON）」一键导入即可（独立存储于 `custom_offline_deck.json`，不会刷屏污染历史复习与 7 日趋势图）；或直接放进 `app/src/main/assets/decks/` 编译打包进 APK。
- **测试数据集**：编辑 `data/SampleTestDataProvider.kt`（离线抽卡时会自动按归一化词条过滤已存在卡片）。

### 2.4 给 `StudyCard` 新增持久化字段

1. 在 `model/StudyModels.kt` 的 `StudyCard` 中添加带默认值的属性。
2. 在 `data/CardJsonCodec.kt` 的 `encodeCard` 与 `decodeCard` 中同步读写（解码必须使用 `opt*` + 默认值，确保兼容用户已导出的旧版备份 JSON）。

### 2.5 自动化批量生成并打包离线真人日语语音包（方案 1）

使用 `scripts/generate_bundled_audio.py` 为内置 549 张词卡 + 16 张示例卡 + 设置试听句（共 **1,123 条**唯一文本）自动合成真人日语语音，并经 `ffmpeg` 压制为 28 kbps 24 kHz 单声道 `.m4a` 直接落盘至 `app/src/main/assets/audio/`（总体积约 10–13 MB，支持断点续跑）：

```bash
# 1) 仅校验当前覆盖率与缺口（不发起任何网络请求）
python3 scripts/generate_bundled_audio.py --verify-only

# 2) 引擎 A：Gemini 原生真人 TTS（最高自然度，适合 IT 专业汉字与英日混排，需 BYOK Key）
GEMINI_API_KEY="你的Key" python3 scripts/generate_bundled_audio.py --engine gemini --voice Kore --rpm 15

# 3) 引擎 B：Microsoft Edge Neural 日语（完全免费免 Key，需 pip install edge-tts）
pip install edge-tts
python3 scripts/generate_bundled_audio.py --engine edge --edge-voice ja-JP-NanamiNeural --workers 4
```

生成完成后直接重新编译 APK 即可，`CloudJapaneseTtsClient` 会自动发现并作为 Priority #0 零延迟离线播放。

---

## 3. 核心 UI `testTag` 速查表

重构或美化界面时，**请务必保留以下 `testTag`**，确保自动化 UI 校验与回归测试持续可用：

### 全局导航与通用开关（`MainActivity.kt` & `KanaTogglePill.kt`）

- `nav_tab_today` / `nav_tab_favorites` / `nav_tab_history` / `nav_tab_settings` — 底部四大导航 Tab
- `global_kana_toggle` — 全局假名开关圆点胶囊（就近挂载于今日悬浮控制条、历史/收藏复习顶条、收藏与历史筛选栏右侧）

### 今日卡片页（`TodayCardsScreen.kt` & `TodayGeneratorPanel.kt` & `WeeklyTrendChart.kt` & `SwipeableMarkCard.kt`）

- `offline_status_banner` — 顶部实时离线状态条
- `history_review_banner` — 历史卡片复习模式返回顶条
- `today_progress_text` — `今日 x/y` 进度文字
- `weekly_trend_toggle_chip` — 7 日趋势折叠胶囊
- `quick_swipe_mode_toggle` — `划卡 / 滑页` 模式切换胶囊
- `toggle_generator_button` — `抽卡 / 收起` 面板按钮
- `generator_panel`、`generator_mode_segmented`、`generator_mode_offline_draw`、`generator_mode_paste_analyze`
- `scenario_dropdown`、`batch_count_segmented`、`batch_count_1/3/5`
- `offline_draw_primary_button`、`generate_cards_button`、`today_open_deck_browser_button`、`goto_settings_inline_button`
- `paste_source_input`、`clear_paste_source_button`、`paste_extract_count_segmented`、`auto_favorite_pasted_switch`、`extract_from_text_button`
- `today_cards_pager` — `HorizontalPager` 容器
- `swipeable_mark_container_<cardId>` — 单卡左右划卡容器
- `prev_card_button`、`pager_counter_text`、`next_card_button`、`daily_summary_button`

### 闪卡核心组件（`FlashcardView.kt` & `FlashcardSections.kt`）

- `flashcard_container` — 整张卡片 Surface
- `flashcard_term_header` — 顶部固定词条区
- `flashcard_scrollable_body` — 底部 `weight(1f)` 独立滚动区
- `card_mastered_badge` — 右上角「已掌握」徽章
- `favorite_star_button` — 右上角星标收藏切换按钮
- `card_target_term`、`card_kana_reading`、`speak_term_button`
- `card_example_sentence`、`speak_example_button`
- `quiz_option_0` / `quiz_option_1` / `quiz_option_2`、`reset_quiz_button`、`quiz_explanation_box`
- `toggle_mastered_button` — 底部「标记已掌握 / 取消掌握」按钮
- `swipe_gesture_hint_text` — 划卡手势提示文字
- `scroll_to_quiz_hint` — 底部「下滑查看自测」提示胶囊

### 收藏夹页（`FavoritesScreen.kt` & `FavoritesReviewView.kt`）

- `favorites_overview_header`、`start_favorites_review_button`、`favorites_stats_text`
- `favorites_search_input`、`clear_favorites_search_button`
- `favorites_filter_all` / `favorites_filter_pending` / `favorites_filter_mastered`
- `favorites_list`、`favorite_item_<cardId>`、`speak_favorite_item_<cardId>`、`toggle_favorite_item_<cardId>`
- `favorites_empty_state`、`goto_today_from_favorites_button`、`reset_favorites_filter_button`
- `favorites_review_banner`、`favorites_quick_swipe_toggle`、`favorites_review_pager`
- `prev_favorite_card_button`、`favorites_pager_counter_text`、`next_favorite_card_button`

### 历史复习页（`HistoryScreen.kt`）

- `history_search_input`、`clear_search_button`
- `history_filter_all` / `history_filter_pending` / `history_filter_mastered`
- `history_stats_text`、`history_open_deck_browser_button`、`history_empty_search_all_decks_button`、`history_list`
- `history_item_<cardId>`、`speak_history_item_<cardId>`、`favorite_history_item_<cardId>`、`delete_history_item_<cardId>`、`delete_card_confirm_dialog`、`confirm_delete_card_button`

### 词库总览与全库检索页（`DeckBrowserScreen.kt` & `DeckBrowserItems.kt`）

- `deck_browser_back_button`、`deck_browser_summary_text`、`deck_browser_overview_card`
- `deck_browser_search_input`、`deck_browser_clear_search_button`、`deck_browser_match_text`
- `deck_source_filter_all/builtin/custom/prefetch/personal`、`deck_status_filter_all/unlearned/learned`、`deck_scenario_filter_*`
- `deck_reset_filters_inline_button`、`deck_reset_filters_button`、`deck_jump_to_ai_paste_button`
- `deck_browser_empty_state`、`deck_browser_list`、`deck_item_<hash>`、`speak_deck_item_<hash>`、`add_deck_item_<hash>`、`favorite_deck_item_<hash>`、`remove_deck_item_<hash>`
- `deck_preview_banner`、`deck_preview_back_button`、`deck_preview_add_today_button`、`deck_preview_add_favorite_button`、`deck_preview_remove_button`、`remove_deck_entry_dialog`、`confirm_remove_deck_entry_button`

### 设置与备份页 & 统一危险操作弹窗（`SettingsScreen.kt` & `SettingsTtsAndApiSections.kt` & `SettingsDataAndReminderSections.kt` & `SettingsComponents.kt` & `DangerousActionDialog.kt`）

- `settings_overview_header` — 顶部工作台概览卡（含应用图标、指标与 AI/网络状态胶囊）
- `api_config_expand_row` — Gemini API 折叠摘要行
- `api_key_input`、`toggle_api_key_visibility_button`、`model_dropdown`、`save_settings_button`、`clear_api_key_dialog`、`confirm_clear_api_key_button`
- `appearance_settings_card`、`theme_mode_segmented`、`theme_mode_system/light/dark`、`font_scale_segmented`、`font_scale_standard/large`
- `tts_settings_card`、`bundled_audio_pack_status`、`active_fallback_tts_status`、`test_tts_voice_button`、`tts_mode_segmented`、`tts_mode_auto/cloud_free/system_only`、`gemini_tts_voice_dropdown`、`tts_speed_segmented`、`tts_speed_slow/natural/native`、`tts_voice_dropdown`、`clear_tts_cache_button`、`clear_tts_cache_dialog`、`confirm_clear_tts_cache_button`、`open_tts_system_settings_button`
- `daily_reminder_card`、`daily_reminder_switch`、`reminder_time_row`、`reminder_time_text`、`test_reminder_button`、`reminder_time_picker_dialog`、`confirm_reminder_time_button`
- `offline_prefetch_card`、`builtin_inventory_tile`、`custom_inventory_tile`、`prefetch_inventory_tile`、`builtin_remaining_count_text`、`custom_deck_remaining_count_text`、`prefetch_queue_count_text`、`open_deck_browser_button`、`import_offline_deck_button`、`prefetch_offline_button`、`clear_custom_deck_button`、`clear_custom_deck_dialog`、`confirm_clear_custom_deck_button`、`clear_prefetch_queue_button`、`clear_prefetch_queue_dialog`、`confirm_clear_prefetch_queue_button`
- `sample_data_card`、`export_json_button`、`import_json_button`、`load_sample_data_button`、`clear_all_cards_button`、`clear_all_cards_dialog`、`confirm_clear_all_cards_button`
- 危险操作弹窗通用：`danger_dialog_cancel_button`、`danger_dialog_acknowledge_checkbox`

---

## 4. 常见问题排查

1. **为什么离线抽卡抽不到新卡？**
   - 检查 `offline_queue.json`、`custom_offline_deck.json` 与内置 549 张词库（`assets/offline_it_jp_deck.json` + `assets/decks/*.json`）中的词条是否都已出现在当前 `allCards` 中（去重按归一化后的 `targetTerm` 判断）。在设置页导入通过 `scripts/generate_offline_deck.py` 生成的扩展离线词库 JSON，或在联网时预缓存新卡片即可恢复。
2. **手机只有中文语音包（无日语系统 TTS）怎么办？语音缓存规则是什么？**
   - APK 已内置 **1,123 条** `ja-JP-NanamiNeural` 神经日语真人 `.m4a` 离线音频（12.68 MB，100% 覆盖 549 内置词卡 + 16 示例卡 + 设置试听句），完全断网、无系统日语包也能零延迟秒播；
   - 对于用户新粘贴原文生成的词卡，默认采用「AI 真人优先」管线：已配置 Gemini API Key 时调用 Gemini 原生真人日语并**永久缓存到本机 `filesDir/tts_audio_cache/gm_*.wav`**；未配 Key 或选择「免 Key 云端」时走 Google 免 Key 云端实时流式播放（**仅在线播报、绝不占用本机离线缓存**，播放结束自动清理临时文件）。
3. **为什么不直接把依赖全取消注释？**
   - `app/build.gradle.kts` 中注释掉的依赖（Room、Retrofit、Firebase 等）是为了控制 APK 体积和加速构建；仅当新需求确实引入对应能力时再按需取消注释。
