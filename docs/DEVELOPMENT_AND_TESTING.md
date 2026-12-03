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
- **运行本地 JVM 单元测试与 Robolectric 测试**（含 `ExampleUnitTest`、`BatchOneLogicUnitTest`、`BatchOneEnhancementsTest`、`BatchTwoLogicUnitTest`、`BatchTwoEnhancementsTest`、`FuriganaAlignerUnitTest`、`FuriganaUiTest`、`LocalizationUnitTest`、`GeminiModelAndQuotaUnitTest`、`BuiltInDeckIntegrityUnitTest`、`LocalFolderSyncUnitTest`、`DesktopWidgetAndShortcutTest`、`ExampleRobolectricTest`、`OfflineCardRepositoryTest`、`CloudTtsAndCodecTest`、`StudyViewModelTest`、`SettingsAndMotionUiTest`）：
  ```bash
  gradle :app:testDebugUnitTest
  # 离线容器下可单独运行零网络依赖的纯 JVM 单测：
  gradle :app:testDebugUnitTest --tests "*UnitTest*"
  ```
- **禁止随意运行 `gradle clean`**：会大幅拖慢增量构建速度。
- **GitHub Actions 自动打包与双层空间清理（零配置）**：
  - `.github/workflows/build-apk.yml`：推送 `main` / `master`（自动跳过纯文档改动）或手动触发时，使用 JDK 21 与 `setup-gradle@v4`（`gradle-version: wrapper`），按 `secrets.DEBUG_KEYSTORE_BASE64` → 仓库 `debug.keystore` → 仓库 `debug.keystore.base64` → `keytool` 自动生成的四级兜底准备调试签名（若 AI Studio 推送跳过了 `debug.keystore.base64`，可在仓库 Secrets 填入 `DEBUG_KEYSTORE_BASE64` 以固定签名支持覆盖安装），构建 `IT-JP-Cards-latest-debug.apk` 并原地覆盖更新固定预发布 Release（标签 `latest-debug`），并在后置 `cleanup-after-build` 作业中调用 `scripts/cleanup_github_storage.py` 即时删除全部历史旧 Artifact（仅留最新 1 份）及被取代的旧缓存（主分支按缓存族各保留最新 1 份且软顶 `1200 MB`）。
  - `.github/workflows/cleanup-storage.yml`：每周日 `03:00 UTC` 自动巡检清理超过 7 天、非主分支或超出 `1500 MB` 水位的 Actions 缓存及多余产物，同时支持在 Actions 页面手动触发（可选 `dry_run` 预览或 `purge_all_caches` 一键全量清空缓存），每次运行均输出空间对比简报。

---

## 2. 常见需求的标准扩展路径

### 2.1 新增、拉取或自定义 Gemini 模型与免费额度

1. 在 `model/StudyModels.kt` 的 `GeminiModelOptions.supportedModels` 中维护当前有效预设（并同步维护 `DEFAULT_MODEL`、`modelBadge()` 与 `defaultFreeTierRpd()` 免费参考上限，已停服模型加入 `retiredLegacyModels` / `isDeprecatedLegacyModel()` 自动迁移）。
2. 用户亦可在「设置 / 备份 → Gemini AI 引擎」点击「联网拉取」实时同步当前 API Key 账号下可用的 Gemini 文本模型，或下拉选择「自定义模型 ID…」手填任意现役模型名（自动去除 `models/` 前缀），并在额度卡内自由调整每日上限或校准今日已用次数。

### 2.2 新增一个职场训练场景

1. 在 `model/StudyModels.kt` 的 `StudyScenario` 枚举中增加新项（提供 `displayName`、`shortLabel`、`promptGuidance`）。
2. 在 `ui/theme/ScenarioStyle.kt` 的 `scenarioColorTokensFor()` 中为该场景关键词补充浅/深色低饱和配色。
3. 在 `data/OfflineCardRepository.kt` 的 `matchesScenario()` 中补充关键词匹配规则，并按需向 `assets/offline_it_jp_deck.json` 补充对应词条。

### 2.3 扩充内置离线词库或批量生成 500+ 自建大词库

- **模块化内置离线词库（APK 内置，当前 1,000 张）**：`OfflineCardRepository` 会自动加载 `assets/offline_it_jp_deck.json`（20 张）与 `assets/decks/*.json`（40 张核心扩充 + 489 张精校大词库 + 5 个 N2–N1 高痛点实战专题包共 451 张）下全部词库并按 `target_term` 自动去重。直接向 `app/src/main/assets/decks/` 放入新的 JSON 文件即可无缝扩容。
- **自建大词库批量生成与全库质量门禁脚本（推荐）**：使用仓库根目录的零依赖 Python 3 脚本 `scripts/generate_offline_deck.py`（支持 12 大 IT 职场子主题、断点续跑、全库跨包去重与质量门禁校验、自测选项均衡重排）：
  ```bash
  # 全量校验所有内置词库（唯一性、四大场景分布、示例词库防碰撞、假名纯度、JIS 汉字与自测均衡）
  python3 scripts/generate_offline_deck.py --validate-all-builtin

  # 按 0/1/2 均衡重排指定词库包的自测选项顺序
  python3 scripts/generate_offline_deck.py --rebalance-quizzes app/src/main/assets/decks/my_pack.json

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

### 2.6 新增或修改多语言 UI 文案（简体中文 / 日本語）

1. 所有界面可见文案、弹窗、无障碍 `contentDescription`、Toast 提示、每日通知与桌面小组件文案必须同步添加至 `app/src/main/res/values/strings.xml`（简体中文默认）与 `app/src/main/res/values-ja/strings.xml`（日本語），确保键名与格式占位符 1:1 对称。
2. Compose 界面直接使用 `stringResource(R.string.*)`，纯函数日期/SRS/周历格式化通过 `LocalAppLanguage.current` 读取当前已解析语言；ViewModel、TTS、通知与桌面小组件统一经 `AppLocaleManager.localizedContext(context, appLanguage)` 解析文案。
3. 闪卡学习内容本身（`meaningCn`、`logicBreakdown`、`exampleTranslation`、自测题解析、内置词库与 AI 制卡/小结输出）保持中文不变。

---

## 3. 核心 UI `testTag` 速查表

重构或美化界面时，**请务必保留以下 `testTag`**，确保自动化 UI 校验与回归测试持续可用：

### 全局导航与通用开关（`MainActivity.kt` & `KanaTogglePill.kt` & `StationeryToastHost.kt`）

- `nav_tab_today` / `nav_tab_favorites` / `nav_tab_history` / `nav_tab_settings` — 底部四大导航 Tab
- `global_kana_toggle` — 全局假名开关圆点胶囊（今日页与收藏/到期专享复习挂载于底部悬浮学习底坞，其余就近挂载于历史单卡/词库预览顶条及收藏/历史搜索工具栏右侧）
- `recall_mask_toggle` — 主动回忆（释义遮罩）开关胶囊（挂载于今日页及收藏/到期专享复习的底部悬浮学习底坞，以及历史单卡/词库预览顶条）
- `app_toast_capsule` / `app_toast_message` / `app_toast_action_button` — 顶部悬浮微光磨砂提示胶囊、提示文案与条件撤销按钮

### 今日卡片页（`TodayCardsScreen.kt` & `TodayGeneratorPanel.kt` & `WeeklyTrendChart.kt` & `SwipeableMarkCard.kt`）

- `offline_status_banner` — 顶部单槽位离线状态微条（无到期复习且离线时展示）
- `history_review_banner` — 历史卡片复习模式返回顶条
- `today_due_review_banner` — 顶部单槽位 SRS 到期复习快捷微条
- `today_progress_text` — 极简顶行 `今日 x/y` 进度文字
- `weekly_trend_toggle_header`、`weekly_mastered_badge` — 顶行七日趋势触发胶囊与周掌握计数（点击弹出底部弹窗）
- `weekly_trend_chart`、`weekly_trend_inspected_label`、`weekly_day_ring_0..6` — 七日学习趋势底部弹窗主体、明细胶囊与 7 日进度环
- `trend_sheet_tab_segmented`、`trend_sheet_tab_trend`、`trend_sheet_tab_insights` — 趋势底部弹窗顶部「近 7 天 / 学习洞察」分段切换器
- `learning_insights_panel`、`insights_scenario_section`、`insights_srs_forecast_section`、`insights_top_mistakes_section`、`insights_mistake_item_<cardId>` — 学习洞察面板、场景掌握分布、未来 7 天 SRS 到期负荷预测与高频错题直达卡片
- `toggle_generator_button` — 顶行 `抽卡` 主胶囊（呼出抽卡底部弹窗）
- `generator_panel`、`generator_mode_segmented`、`generator_mode_offline_draw`、`generator_mode_paste_analyze`
- `scenario_dropdown`、`batch_count_segmented`、`batch_count_<5|8|10|12|15|20>`（按所选模型档位动态渲染，已移除 `1`/`3`）、`generator_batch_tier_hint`
- `offline_draw_primary_button`、`generate_cards_button`、`generator_ai_quota_strip`、`today_open_deck_browser_button`、`goto_settings_inline_button`
- `paste_source_input`、`clear_paste_source_button`、`paste_auto_mode_hint`（已移除手动张数选择器 `paste_extract_count_segmented`）、`auto_favorite_pasted_switch`、`extract_from_text_button`、`pick_image_extract_button`（粘贴模式下零权限 Photo Picker 截屏识图制卡按钮）
- `today_initial_loading_placeholder` — 初始读盘兜底静谧文具占位卡片（`isLoadingInitial == true` 时替代空态渲染）
- `empty_draw_offline_button`、`empty_goto_settings_button` — 空状态主抽卡与配置入口按钮
- `today_cards_pager` — `HorizontalPager` 容器
- `swipeable_mark_container_<cardId>` — 单卡左右划卡容器
- `today_floating_dock` — 底部悬浮学习底坞（左侧 `prev_card_button` / `pager_counter_text` / `next_card_button`，右侧 `global_kana_toggle` / `recall_mask_toggle` / `quick_swipe_mode_toggle`）
- `daily_summary_button` — 今日小结入口（有卡时位于顶行右侧，空态时作为次要文字链接）

### 原文解析先审后存弹窗（`ParsedCardsReviewSheet.kt`）

- `parsed_review_sheet`、`parsed_review_selected_count`、`parsed_review_toggle_all_button`
- `parsed_card_item_<index>`、`parsed_card_checkbox_<index>`、`parsed_card_duplicate_badge_<index>`、`parsed_card_speak_<index>`、`parsed_card_expanded_<index>`
- `parsed_review_auto_favorite_switch`、`parsed_review_discard_button`、`parsed_review_confirm_button`

### 闪卡核心组件、通勤盲听与原地编辑（`FlashcardView.kt` & `FlashcardSections.kt` & `CommuteAutoPlayBar.kt` & `CardEditorSheet.kt`）

- `flashcard_container` — 整张卡片 Surface
- `flashcard_term_header` — 顶部固定词条区
- `flashcard_scrollable_body` — 底部 `weight(1f)` 独立滚动区
- `card_mastered_badge` — 右上角「已掌握」徽章
- `edit_card_button` — 右上角已学闪卡原地微调编辑按钮
- `favorite_star_button` — 右上角星标收藏切换按钮
- `card_target_term`、`card_kana_reading`（开启全局假名且词条含汉字时随 `FuriganaText` 挂载，保留既有回归测试定位）、`speak_term_button`、`recall_reveal_button`、`card_meaning_cn`
- `card_example_sentence`（已升级为 `FuriganaText` 汉字振假名 + 目标词连续圆角高亮）、`speak_example_button`
- `add_personal_note_button`、`personal_note_display`、`edit_personal_note_button`、`personal_note_input`、`save_personal_note_button`
- `quiz_option_0` / `quiz_option_1` / `quiz_option_2`、`reset_quiz_button`、`quiz_explanation_box`
- `toggle_mastered_button` — 底部「标记已掌握 / 取消掌握」按钮
- `swipe_gesture_hint_text` — 划卡手势提示文字
- `scroll_to_quiz_hint` — 底部「下滑查看自测」提示胶囊
- **通勤盲听自动连播（`CommuteAutoPlayBar.kt`，复用在今日页与收藏/到期专享复习）**：`commute_autoplay_toggle`、`commute_autoplay_bar`、`commute_autoplay_pending_chip`、`commute_autoplay_repeat_chip`、`commute_autoplay_loop_chip`、`commute_autoplay_stop_button`
- **闪卡原地编辑与 AI 换例句弹窗（`CardEditorSheet.kt`）**：`card_editor_sheet`、`card_editor_close_button`、`card_editor_ai_hint_input`、`card_editor_ai_regen_button`、`card_editor_kana_input`、`card_editor_meaning_input`、`card_editor_example_input`、`card_editor_example_kana_input`、`card_editor_example_trans_input`、`card_editor_logic_input`、`card_editor_cancel_button`、`card_editor_save_button`

### 收藏夹页（`FavoritesScreen.kt` & `FavoritesReviewView.kt`）

- `favorites_overview_header`、`start_favorites_review_button`、`favorites_stats_text`
- `favorites_search_input`、`clear_favorites_search_button`、`favorites_inline_reset_button`
- `favorites_filter_all` / `favorites_filter_pending` / `favorites_filter_mastered`
- `favorites_list`、`favorite_item_<cardId>`、`speak_favorite_item_<cardId>`、`toggle_favorite_item_<cardId>`、`favorite_note_preview_<cardId>`、`favorite_srs_footer_<cardId>`
- `favorites_empty_state`、`goto_today_from_favorites_button`、`reset_favorites_filter_button`
- `favorites_review_banner`、`favorites_review_pager`、`favorites_floating_dock`
- `prev_favorite_card_button`、`favorites_pager_counter_text`、`next_favorite_card_button`、`favorites_quick_swipe_toggle`

### 历史复习页（`HistoryScreen.kt` & `HistoryComponents.kt`）

- `history_due_review_banner`、`start_due_review_button`、`history_due_review_mode_banner`、`history_inline_reset_button`
- `history_search_input`、`clear_search_button`
- `history_filter_all` / `history_filter_due` / `history_filter_mistakes` / `history_filter_pending` / `history_filter_mastered`
- `history_scenario_drawer_toggle`、`history_scenario_filter_mixed` / `history_scenario_filter_spec_reading` / `history_scenario_filter_code_comment` / `history_scenario_filter_incident_report` / `history_scenario_filter_teams_confirm`
- `history_stats_text`、`history_open_deck_browser_button`、`history_reset_filters_button`、`history_empty_search_all_decks_button`、`history_list`、`history_date_header_<dateKey>`
- `history_item_<cardId>`、`speak_history_item_<cardId>`、`favorite_history_item_<cardId>`、`more_history_item_<cardId>`、`delete_history_item_<cardId>`、`history_note_preview_<cardId>`、`history_srs_footer_<cardId>`、`delete_card_confirm_dialog`、`confirm_delete_card_button`

### 词库总览、全库检索与专题语音预缓（`DeckBrowserScreen.kt` & `DeckBrowserItems.kt` & `TopicAudioPrecacheSection.kt`）

- `deck_browser_back_button`、`deck_audio_precache_button`、`deck_browser_summary_text`、`deck_browser_overview_card`
- `deck_browser_search_input`、`deck_browser_clear_search_button`、`deck_browser_match_text`
- `deck_source_filter_all/builtin/custom/prefetch/personal`、`deck_status_filter_all/unlearned/learned`、`deck_scenario_filter_*`
- `deck_reset_filters_inline_button`、`deck_reset_filters_button`、`deck_jump_to_ai_paste_button`
- `deck_browser_empty_state`、`deck_browser_list`、`deck_item_<hash>`、`speak_deck_item_<hash>`、`add_deck_item_<hash>`、`favorite_deck_item_<hash>`、`remove_deck_item_<hash>`
- `deck_preview_banner`、`deck_preview_back_button`、`deck_preview_add_today_button`、`deck_preview_add_favorite_button`、`deck_preview_remove_button`、`remove_deck_entry_dialog`、`confirm_remove_deck_entry_button`
- **451 词专题包按需预缓（`TopicAudioPrecacheSection.kt`，复用于词库浏览器弹窗与设置维护页）**：`topic_audio_precache_card`、`topic_audio_precache_sheet`、`topic_precache_active_banner`、`refresh_topic_precache_button`、`cancel_precache_pack_button`、`precache_pack_button_<packId>`

### 设置与备份页 & 统一危险操作弹窗（`SettingsScreen.kt` & `SettingsWidgetSheet.kt` & `SettingsAiConfigSheet.kt` & `SettingsBackupSheet.kt` & `SettingsTtsAndApiSections.kt` & `SettingsDataAndReminderSections.kt` & `SettingsComponents.kt` & `DangerousActionDialog.kt`）

- **设置首页**：`settings_overview_header`（单行品牌状态栏）、`settings_header_mastery_badge`（顶部掌握率徽章）、`settings_header_mastery_bar`（顶部 2.5dp 掌握进度发丝线）、`appearance_settings_card`、`appearance_settings_row`、`tts_settings_card`、`test_tts_voice_button`、`daily_reminder_card`、`reminder_time_row`、`reminder_time_text`、`daily_reminder_switch`、`widget_settings_row`、`api_config_expand_row`、`open_deck_browser_button`、`backup_sheet_row`、`advanced_maintenance_row`
- **底部弹窗（ModalBottomSheet）**：
  - 显示与语言（原外观与字号）：`appearance_sheet_content`、`app_language_segmented`、`app_language_system/zh/ja`、`theme_mode_segmented`、`theme_mode_system/light/dark`、`font_scale_segmented`、`font_scale_standard/large`
  - 日语语音：`voice_sheet_content`、`sheet_test_tts_voice_button`、`bundled_audio_pack_status`、`active_fallback_tts_status`、`tts_speed_segmented`、`tts_speed_slow/natural/native`、`tts_mode_segmented`、`tts_mode_auto/cloud_free/system_only`、`gemini_tts_voice_dropdown`、`tts_voice_dropdown`、`sheet_clear_tts_cache_button`、`open_tts_system_settings_button`
  - 桌面小部件（`SettingsWidgetSheet.kt`）：`widget_config_sheet`、`widget_live_preview_card`、`widget_sheet_status_text`、`widget_feed_segmented`、`widget_feed_smart_priority/due_only/favorites_only/mistakes_only`、`widget_style_segmented`、`widget_style_stationery/hyper_glass/high_contrast`、`widget_toggle_recall`、`widget_toggle_kana`、`widget_toggle_auto_rotate`、`widget_pin_to_home_button`、`widget_manual_guide_box`
  - Gemini AI（`SettingsAiConfigSheet.kt`）：`ai_config_sheet_content`、`api_key_input`、`toggle_api_key_visibility_button`、`live_models_synced_badge`、`fetch_live_models_button`、`model_dropdown`、`model_option_<modelId>`、`model_option_custom`、`custom_model_input`、`ai_quota_summary_card`、`ai_quota_remaining_text`、`ai_quota_edit_toggle_button`、`ai_quota_editor_panel`、`ai_quota_preset_<20|50|100|250>`、`ai_quota_custom_limit_input`、`ai_quota_apply_limit_button`、`ai_quota_reset_used_button`、`ai_quota_restore_default_button`、`save_settings_button`
  - 备份与同步（`SettingsBackupSheet.kt`）：`backup_sheet_content`、`folder_sync_section_card`、`folder_sync_status_badge`、`folder_sync_status_text`、`bind_sync_folder_button`、`folder_sync_path_text`、`folder_sync_last_time_text`、`folder_sync_warning_banner`、`folder_auto_sync_switch`、`rebind_sync_folder_button`、`sync_folder_now_button`、`change_sync_folder_button`、`unbind_sync_folder_button`、`export_json_button`、`import_json_button`
- **二级页「高级与数据维护」（`SettingsMaintenanceScreen`）**：
  - `settings_maintenance_screen`、`maintenance_back_button`、`offline_prefetch_card`、`builtin_inventory_tile`、`custom_inventory_tile`、`prefetch_inventory_tile`、`builtin_remaining_count_text`、`custom_deck_remaining_count_text`、`prefetch_queue_count_text`、`prefetch_offline_button`、`import_offline_deck_button`
  - `sample_data_card`、`load_sample_data_button`、`test_reminder_button`
  - `maintenance_danger_zone_card`、`clear_prefetch_queue_button`、`clear_tts_cache_button`、`clear_custom_deck_button`、`clear_all_cards_button`
- **选时弹窗与统一危险操作弹窗**：`reminder_time_picker_dialog`、`reminder_smart_skip_switch`（今日达标免打扰开关）、`confirm_reminder_time_button`、`clear_api_key_dialog`、`confirm_clear_api_key_button`、`unbind_sync_folder_dialog`、`confirm_unbind_sync_folder_button`、`clear_tts_cache_dialog`、`confirm_clear_tts_cache_button`、`clear_custom_deck_dialog`、`confirm_clear_custom_deck_button`、`clear_prefetch_queue_dialog`、`confirm_clear_prefetch_queue_button`、`clear_all_cards_dialog`、`confirm_clear_all_cards_button`、`danger_dialog_cancel_button`、`danger_dialog_acknowledge_checkbox`

---

## 4. 常见问题排查

1. **为什么离线抽卡抽不到新卡？**
   - 检查 `offline_queue.json`、`custom_offline_deck.json` 与内置 1,000 张词库（`assets/offline_it_jp_deck.json` + `assets/decks/*.json`）中的词条是否都已出现在当前 `allCards` 中（去重按归一化后的 `targetTerm` 判断）。在设置页导入通过 `scripts/generate_offline_deck.py` 生成的扩展离线词库 JSON，或在联网时预缓存新卡片即可恢复。
2. **手机只有中文语音包（无日语系统 TTS）怎么办？语音缓存规则是什么？**
   - APK 已内置 **1,123 条** `ja-JP-NanamiNeural` 神经日语真人 `.m4a` 离线音频（12.68 MB，覆盖原 549 内置词卡 + 16 示例卡 + 设置试听句），完全断网、无系统日语包也能零延迟秒播；
   - 对于新增 451 词及用户新粘贴原文生成的词卡，默认采用「AI 真人优先」按需联网管线：已配置 Gemini API Key 时调用 Gemini 原生真人日语并**永久缓存到本机 `filesDir/tts_audio_cache/gm_*.wav`**；未配 Key 或选择「免 Key 云端」时走 Google 免 Key 云端实时流式播放（**仅在线播报、绝不占用本机离线缓存**，播放结束自动清理临时文件）。
3. **为什么不直接把依赖全取消注释？**
   - `app/build.gradle.kts` 中注释掉的依赖（Room、Retrofit、Firebase 等）是为了控制 APK 体积和加速构建；仅当新需求确实引入对应能力时再按需取消注释。
4. **动效与无障碍 / UI 断言注意事项**：
   - 应用通过 `LocalReducedMotion` 自动读取系统 `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` 降级动画，无需在设置页新增开关；
   - 凡使用 `RollingCounterText` 的进度徽章（如 `today_progress_text`、`parsed_review_selected_count`）均通过外层 `Modifier.testTag(...).clearAndSetSemantics { text = AnnotatedString(...) }`（**`.testTag(...)` 必须写在 `.clearAndSetSemantics` 之前**，否则会被清除）保持完整文本语义，使用 `StationeryAudioWave` 的朗读按钮均显式透传 `contentDescription`，确保无障碍朗读与 UI 文本断言稳定兼容。
5. **多语言热切换防闪退红线（`LocalContext` 不可替换为原始 `createConfigurationContext`）**：
   - `baseContext.createConfigurationContext(config)` 返回的底层 `ContextImpl` 不继承 `ContextWrapper` 且不包含 `MainActivity`，若直接覆写 `LocalContext` 会导致 `rememberLauncherForActivityResult`（`LocalActivityResultRegistryOwner`）与 `BackHandler`（`LocalOnBackPressedDispatcherOwner`）在进入设置页时抛出 `IllegalStateException`；
   - 必须始终经由 `AppLocaleManager.localizedContext()` 返回的 `LocalizedContextWrapper`（保留 `baseContext = MainActivity`，仅覆写 `getResources()` / `getAssets()`）并在 `MainActivity` 显式透传宿主 `Owner`，同时对所有 SAF / 权限 `.launch()` 调用做好 `runCatching` 防 `ActivityNotFoundException`。
