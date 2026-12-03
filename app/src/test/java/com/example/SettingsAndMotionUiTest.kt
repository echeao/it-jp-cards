package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.AppLocaleManager
import com.example.data.AppThemeManager
import com.example.data.CardJsonCodec
import com.example.data.LocalAppLanguage
import com.example.data.SampleTestDataProvider
import com.example.model.AiModelQuotaSnapshot
import com.example.model.AppLanguage
import com.example.model.AppTab
import com.example.model.AppThemeMode
import com.example.model.FolderSyncStatus
import com.example.model.ReadingFontScale
import com.example.model.StudyScenario
import com.example.tts.TtsEngineStatus
import com.example.ui.components.ParsedCardsReviewContent
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.components.formatMixedMonoText
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.GeneratorBottomSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayCardsScreen
import com.example.ui.screens.formatDisplayAndLanguageSummary
import com.example.ui.theme.ItJapaneseCardsTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.StudyUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsAndMotionUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `clicking appearance row in settings opens modal and switches theme and font scale without crashing`() {
        var currentTheme by mutableStateOf(AppThemeMode.SYSTEM)
        var currentFontScale by mutableStateOf(ReadingFontScale.STANDARD)
        var currentLanguage by mutableStateOf(AppLanguage.SYSTEM)

        composeTestRule.setContent {
            ItJapaneseCardsTheme(
                darkTheme = currentTheme == AppThemeMode.DARK,
            ) {
                SettingsScreen(
                    uiState = StudyUiState(
                        appLanguage = currentLanguage,
                        themeMode = currentTheme,
                        fontScale = currentFontScale,
                    ),
                    ttsStatus = TtsEngineStatus(),
                    speakingText = null,
                    onSaveApiConfig = { _, _ -> },
                    onSelectAppLanguage = { currentLanguage = it },
                    onSelectThemeMode = { currentTheme = it },
                    onSelectFontScale = { currentFontScale = it },
                    onSelectTtsSpeechSpeed = {},
                    onSelectTtsPreferredVoice = {},
                    onSelectTtsPlaybackMode = {},
                    onSelectGeminiTtsVoice = {},
                    onTestTtsVoice = {},
                    onClearTtsAudioCache = {},
                    onOpenSystemTtsSettings = {},
                    onSetReminderEnabled = {},
                    onSetReminderTime = { _, _ -> },
                    onSendTestReminder = {},
                    onNotificationPermissionDenied = {},
                    onPrefetchOfflineCards = {},
                    onClearPrefetchQueue = {},
                    onOpenDeckBrowser = {},
                    onImportOfflineDeckUri = {},
                    onClearCustomOfflineDeck = {},
                    onExportBackupUri = {},
                    onImportBackupUri = {},
                    onLoadSampleTestData = {},
                    onClearAllCards = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("appearance_settings_row").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("appearance_sheet_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_mode_dark").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppThemeMode.DARK, currentTheme)

        composeTestRule.onNodeWithTag("font_scale_large").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(ReadingFontScale.LARGE, currentFontScale)

        composeTestRule.onNodeWithTag("theme_mode_light").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppThemeMode.LIGHT, currentTheme)

        composeTestRule.onNodeWithTag("app_language_ja").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppLanguage.JA, currentLanguage)

        composeTestRule.onNodeWithTag("app_language_zh").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppLanguage.ZH, currentLanguage)
    }

    @Test
    fun `clicking voice sheet and maintenance page in settings renders without crashing`() {
        composeTestRule.setContent {
            ItJapaneseCardsTheme(darkTheme = false) {
                SettingsScreen(
                    uiState = StudyUiState(),
                    ttsStatus = TtsEngineStatus(bundledAudioCount = 1123),
                    speakingText = null,
                    onSaveApiConfig = { _, _ -> },
                    onSelectAppLanguage = {},
                    onSelectThemeMode = {},
                    onSelectFontScale = {},
                    onSelectTtsSpeechSpeed = {},
                    onSelectTtsPreferredVoice = {},
                    onSelectTtsPlaybackMode = {},
                    onSelectGeminiTtsVoice = {},
                    onTestTtsVoice = {},
                    onClearTtsAudioCache = {},
                    onOpenSystemTtsSettings = {},
                    onSetReminderEnabled = {},
                    onSetReminderTime = { _, _ -> },
                    onSendTestReminder = {},
                    onNotificationPermissionDenied = {},
                    onPrefetchOfflineCards = {},
                    onClearPrefetchQueue = {},
                    onOpenDeckBrowser = {},
                    onImportOfflineDeckUri = {},
                    onClearCustomOfflineDeck = {},
                    onExportBackupUri = {},
                    onImportBackupUri = {},
                    onLoadSampleTestData = {},
                    onClearAllCards = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tts_settings_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("voice_sheet_content").assertIsDisplayed()
    }

    @Test
    fun `StationerySegmentedControl supports IntrinsicSize parent without SubcomposeLayout crash`() {
        var selected by mutableStateOf(AppThemeMode.SYSTEM)
        composeTestRule.setContent {
            ItJapaneseCardsTheme(darkTheme = false) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                ) {
                    StationerySegmentedControl(
                        options = AppThemeMode.entries,
                        selectedOption = selected,
                        labelFor = { it.label },
                        tagFor = { "seg_${it.name.lowercase()}" },
                        onSelect = { selected = it },
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("seg_dark").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppThemeMode.DARK, selected)
    }

    @Test
    fun `clicking AI config row opens sheet with live model fetch button and interactive quota card`() {
        var fetchCalledWith: String? = null
        var updatedLimit: Pair<String, Int?>? = null

        val ledger = com.example.data.AiQuotaLedger(
            quotaDatePt = "2026-11-28",
            usedByModel = mapOf("gemini-3.8-flash" to 4),
        )

        composeTestRule.setContent {
            ItJapaneseCardsTheme(darkTheme = false) {
                SettingsScreen(
                    uiState = StudyUiState(
                        apiKey = "AIzaTestKey12345",
                        modelName = "gemini-3.8-flash",
                        aiQuotaLedger = ledger,
                        quotaDatePt = "2026-11-28",
                    ),
                    ttsStatus = TtsEngineStatus(),
                    speakingText = null,
                    onSaveApiConfig = { _, _ -> },
                    onFetchLiveModels = { fetchCalledWith = it },
                    onUpdateModelDailyLimit = { modelId, limit -> updatedLimit = modelId to limit },
                    onSelectAppLanguage = {},
                    onSelectThemeMode = {},
                    onSelectFontScale = {},
                    onSelectTtsSpeechSpeed = {},
                    onSelectTtsPreferredVoice = {},
                    onSelectTtsPlaybackMode = {},
                    onSelectGeminiTtsVoice = {},
                    onTestTtsVoice = {},
                    onClearTtsAudioCache = {},
                    onOpenSystemTtsSettings = {},
                    onSetReminderEnabled = {},
                    onSetReminderTime = { _, _ -> },
                    onSendTestReminder = {},
                    onNotificationPermissionDenied = {},
                    onPrefetchOfflineCards = {},
                    onClearPrefetchQueue = {},
                    onOpenDeckBrowser = {},
                    onImportOfflineDeckUri = {},
                    onClearCustomOfflineDeck = {},
                    onExportBackupUri = {},
                    onImportBackupUri = {},
                    onLoadSampleTestData = {},
                    onClearAllCards = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("api_config_expand_row").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_config_sheet_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_quota_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fetch_live_models_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("AIzaTestKey12345", fetchCalledWith)

        composeTestRule.onNodeWithTag("ai_quota_edit_toggle_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_quota_preset_50").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("gemini-3.8-flash" to 50, updatedLimit)
    }

    @Test
    fun `SettingsScreen mounts inside AppLocaleManager localizedContext without losing ActivityResultRegistryOwner`() {
        var currentLanguage by mutableStateOf(AppLanguage.JA)

        composeTestRule.setContent {
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val localizedConfig = remember(baseConfig, currentLanguage) {
                AppLocaleManager.localizedConfiguration(baseConfig, currentLanguage)
            }
            val localizedContext = remember(baseContext, currentLanguage, baseConfig) {
                AppLocaleManager.localizedContext(baseContext, currentLanguage)
            }
            assertSame(baseContext, AppLocaleManager.unwrapBaseContext(localizedContext))
            val resolved = AppLocaleManager.resolve(
                currentLanguage,
                AppLocaleManager.systemLocaleFrom(baseContext),
            )

            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext,
                LocalAppLanguage provides resolved,
            ) {
                ItJapaneseCardsTheme(darkTheme = false) {
                    SettingsScreen(
                        uiState = StudyUiState(appLanguage = currentLanguage),
                        ttsStatus = TtsEngineStatus(),
                        speakingText = null,
                        onSaveApiConfig = { _, _ -> },
                        onSelectAppLanguage = { currentLanguage = it },
                        onSelectThemeMode = {},
                        onSelectFontScale = {},
                        onSelectTtsSpeechSpeed = {},
                        onSelectTtsPreferredVoice = {},
                        onSelectTtsPlaybackMode = {},
                        onSelectGeminiTtsVoice = {},
                        onTestTtsVoice = {},
                        onClearTtsAudioCache = {},
                        onOpenSystemTtsSettings = {},
                        onSetReminderEnabled = {},
                        onSetReminderTime = { _, _ -> },
                        onSendTestReminder = {},
                        onNotificationPermissionDenied = {},
                        onPrefetchOfflineCards = {},
                        onClearPrefetchQueue = {},
                        onOpenDeckBrowser = {},
                        onImportOfflineDeckUri = {},
                        onClearCustomOfflineDeck = {},
                        onExportBackupUri = {},
                        onImportBackupUri = {},
                        onLoadSampleTestData = {},
                        onClearAllCards = {},
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("appearance_settings_row").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_language_zh").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppLanguage.ZH, currentLanguage)
    }

    @Test
    fun `ParsedCardsReviewContent renders duplicate badge on narrow screen expands card and supports JA locale`() {
        val sampleCards = SampleTestDataProvider.buildSampleCards().take(2).mapIndexed { idx, c ->
            c.copy(
                id = "parsed_$idx",
                category = "仕様書読解・条件分岐・例外処理テスト",
            )
        }
        var selectedIds by mutableStateOf(sampleCards.map { it.id }.toSet())
        var confirmed = false
        var dismissed = false

        composeTestRule.setContent {
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val localizedConfig = remember(baseConfig) {
                AppLocaleManager.localizedConfiguration(baseConfig, AppLanguage.JA)
            }
            val localizedContext = remember(baseContext, baseConfig) {
                AppLocaleManager.localizedContext(baseContext, AppLanguage.JA)
            }
            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext,
                LocalAppLanguage provides com.example.model.ResolvedAppLanguage.JA,
            ) {
                ItJapaneseCardsTheme(darkTheme = false) {
                    Box(modifier = Modifier.width(320.dp)) {
                        ParsedCardsReviewContent(
                            cards = sampleCards,
                            selectedCardIds = selectedIds,
                            duplicateTermKeys = setOf(CardJsonCodec.normalizeTermKey(sampleCards[0].targetTerm)),
                            showKana = true,
                            autoFavoritePastedCards = true,
                            speakingText = null,
                            onToggleSelectCard = { id ->
                                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                            },
                            onSelectAll = { selectedIds = sampleCards.map { it.id }.toSet() },
                            onClearAll = { selectedIds = emptySet() },
                            onSetAutoFavorite = {},
                            onSpeakJapanese = {},
                            onConfirmImport = { confirmed = true },
                            onDismiss = { dismissed = true },
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parsed_review_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parsed_review_selected_count").assertTextContains("選択 2/2")
        composeTestRule.onNodeWithTag("parsed_card_duplicate_badge_0").assertIsDisplayed().assertTextContains("登録済")

        // 点击卡片原地展开完整详情
        composeTestRule.onNodeWithTag("parsed_card_item_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parsed_card_expanded_0").assertIsDisplayed()

        // 取消勾选 1 张并确认入库
        composeTestRule.onNodeWithTag("parsed_card_checkbox_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parsed_review_selected_count").assertTextContains("選択 1/2")
        composeTestRule.onNodeWithTag("parsed_review_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, confirmed)
        assertEquals(false, dismissed)
    }

    @Test
    fun `GeneratorBottomSheet shows dynamic batch options without 1 or 3 and hides manual paste count selector`() {
        composeTestRule.setContent {
            ItJapaneseCardsTheme(darkTheme = false) {
                GeneratorBottomSheet(
                    selectedScenario = StudyScenario.MIXED,
                    batchCount = 15,
                    batchOptions = listOf(5, 10, 15),
                    modelTierLabel = "标准主力",
                    maxPasteExtractCards = 12,
                    isGenerating = false,
                    isOnline = true,
                    hasApiKey = true,
                    modelName = "gemini-3.8-flash",
                    currentModelQuota = AiModelQuotaSnapshot(),
                    prefetchQueueCount = 4,
                    availableCustomDeckCount = 0,
                    availableBuiltInCount = 900,
                    pasteSourceText = "",
                    autoFavoritePastedCards = true,
                    pasteModeRequestVersion = 0,
                    onSelectScenario = {},
                    onSelectBatchCount = {},
                    onUpdatePasteSourceText = {},
                    onSetAutoFavoritePastedCards = {},
                    onGenerate = {},
                    onExtractFromPastedText = {},
                    onDrawOffline = {},
                    onOpenDeckBrowser = {},
                    onGoToSettings = {},
                    onDismiss = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("batch_count_5").assertIsDisplayed()
        composeTestRule.onNodeWithTag("batch_count_10").assertIsDisplayed()
        composeTestRule.onNodeWithTag("batch_count_15").assertIsDisplayed()
        composeTestRule.onNodeWithTag("batch_count_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("batch_count_3").assertDoesNotExist()
        composeTestRule.onNodeWithTag("generator_batch_tier_hint").assertIsDisplayed()

        // 切换至粘贴原文模式：不应存在手动张数选择器，改为智能提取提示
        composeTestRule.onNodeWithTag("generator_mode_paste_analyze").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("paste_auto_mode_hint").assertIsDisplayed()
        composeTestRule.onNodeWithTag("paste_extract_count_segmented").assertDoesNotExist()
    }

    @Test
    fun `Backup sheet renders unbound and bound local folder sync controls with unbind confirm dialog`() {
        var isBound by mutableStateOf(false)
        var autoSyncEnabled by mutableStateOf(true)
        var syncNowClicks = 0
        var unbindConfirmed = false

        composeTestRule.setContent {
            ItJapaneseCardsTheme(darkTheme = false) {
                SettingsScreen(
                    uiState = StudyUiState(
                        folderSyncTreeUri = if (isBound) "content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FIT_JP_Cards" else "",
                        folderSyncDisplayName = if (isBound) "Documents/IT_JP_Cards" else "",
                        folderSyncAutoEnabled = autoSyncEnabled,
                        folderSyncStatus = if (isBound) FolderSyncStatus.SYNCED else FolderSyncStatus.UNBOUND,
                        folderSyncLastSyncedAtMillis = if (isBound) 1_700_000_000_000L else 0L,
                    ),
                    ttsStatus = TtsEngineStatus(),
                    speakingText = null,
                    onSaveApiConfig = { _, _ -> },
                    onSelectAppLanguage = {},
                    onSelectThemeMode = {},
                    onSelectFontScale = {},
                    onSelectTtsSpeechSpeed = {},
                    onSelectTtsPreferredVoice = {},
                    onSelectTtsPlaybackMode = {},
                    onSelectGeminiTtsVoice = {},
                    onTestTtsVoice = {},
                    onClearTtsAudioCache = {},
                    onOpenSystemTtsSettings = {},
                    onSetReminderEnabled = {},
                    onSetReminderTime = { _, _ -> },
                    onSendTestReminder = {},
                    onNotificationPermissionDenied = {},
                    onPrefetchOfflineCards = {},
                    onClearPrefetchQueue = {},
                    onOpenDeckBrowser = {},
                    onImportOfflineDeckUri = {},
                    onClearCustomOfflineDeck = {},
                    onExportBackupUri = {},
                    onImportBackupUri = {},
                    onSetFolderAutoSyncEnabled = { autoSyncEnabled = it },
                    onSyncFolderNow = { syncNowClicks++ },
                    onUnbindSyncFolder = {
                        unbindConfirmed = true
                        isBound = false
                    },
                    onLoadSampleTestData = {},
                    onClearAllCards = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("backup_sheet_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Unbound state: shows bind CTA + manual export/import rows
        composeTestRule.onNodeWithTag("backup_sheet_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bind_sync_folder_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_json_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("import_json_button").performScrollTo().assertIsDisplayed()

        // Switch to bound state and verify path, auto-sync switch, sync now, and unbind dialog
        isBound = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("folder_sync_path_text").performScrollTo().assertTextContains("Documents/IT_JP_Cards")
        composeTestRule.onNodeWithTag("folder_auto_sync_switch").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(false, autoSyncEnabled)

        composeTestRule.onNodeWithTag("sync_folder_now_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, syncNowClicks)

        composeTestRule.onNodeWithTag("unbind_sync_folder_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unbind_sync_folder_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_unbind_sync_folder_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, unbindConfirmed)
    }

    @Test
    fun `TodayCardsScreen and Favorites review preserve current card when switching tabs`() {
        val today = CardJsonCodec.todayDateString()
        val cards = SampleTestDataProvider.buildSampleCards()
            .filter { it.createdDate == today }
            .take(4)
            .map { it.copy(isFavorite = true) }
        var currentTab by mutableStateOf(AppTab.TODAY)
        var uiState by mutableStateOf(
            StudyUiState(
                isLoadingInitial = false,
                todayDate = today,
                allCards = cards,
                favoriteReviewCardIds = cards.map { it.id },
                favoriteReviewInitialIndex = 0,
            ).withRefreshedMemo(),
        )

        composeTestRule.setContent {
            ItJapaneseCardsTheme(darkTheme = false) {
                when (currentTab) {
                    AppTab.TODAY -> TodayCardsScreen(
                        uiState = uiState,
                        speakingText = null,
                        onToggleGlobalKana = {},
                        onToggleRecallMask = {},
                        onToggleGeneratorPanel = {},
                        onToggleTrendExpanded = {},
                        onToggleQuickSwipeMark = {},
                        onSelectScenario = {},
                        onSelectBatchCount = {},
                        onUpdatePasteSourceText = {},
                        onSetAutoFavoritePastedCards = {},
                        onGenerateCards = {},
                        onExtractCardsFromPastedText = {},
                        onDrawOfflineCards = {},
                        onSpeakJapanese = {},
                        onSelectQuizOption = { _, _ -> },
                        onResetQuiz = {},
                        onToggleMastered = {},
                        onSetCardMastered = { _, _ -> },
                        onToggleFavorite = {},
                        onSavePersonalNote = { _, _ -> },
                        onStartDueReview = {},
                        onExitHistoryReview = {},
                        onGoToSettings = {},
                        onOpenDeckBrowser = {},
                        onOpenDailySummary = {},
                        onRefreshDailySummary = {},
                        onDismissDailySummary = {},
                        onTodayPagerPositionChanged = { cardId, pageIndex ->
                            uiState = uiState.copy(
                                todayActiveCardId = cardId,
                                todayActivePageFallback = pageIndex,
                            ).withRefreshedMemo()
                        },
                        onConsumeTodayPagerJump = { version, landedId, landedPage ->
                            uiState = uiState.copy(
                                consumedPagerJumpVersion = maxOf(uiState.consumedPagerJumpVersion, version),
                                todayActiveCardId = landedId,
                                todayActivePageFallback = landedPage,
                            ).withRefreshedMemo()
                        },
                    )
                    AppTab.FAVORITES -> FavoritesScreen(
                        uiState = uiState,
                        speakingText = null,
                        onToggleGlobalKana = {},
                        onToggleRecallMask = {},
                        onToggleQuickSwipeMark = {},
                        onSearchQueryChange = {},
                        onSelectFilter = {},
                        onResetFilters = {},
                        onStartReview = {},
                        onExitReview = {},
                        onSpeakJapanese = {},
                        onSelectQuizOption = { _, _ -> },
                        onResetQuiz = {},
                        onToggleMastered = {},
                        onSetCardMastered = { _, _ -> },
                        onToggleFavoriteFromList = {},
                        onToggleFavoriteInReview = {},
                        onSavePersonalNote = { _, _ -> },
                        onGoToToday = {},
                        onReviewPageChanged = { page ->
                            uiState = uiState.copy(favoriteReviewInitialIndex = page).withRefreshedMemo()
                        },
                    )
                    else -> Box(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // 1. Advance TodayCardsScreen from card 1 to card 3
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("next_card_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("next_card_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(cards[2].id, uiState.todayActiveCardId)

        // 2. Switch to Favorites review, advance from card 1 to card 2
        currentTab = AppTab.FAVORITES
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("next_favorite_card_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, uiState.favoriteReviewInitialIndex)

        // 3. Switch back to Today -> must stay on card 3 (NOT reset to card 1)
        currentTab = AppTab.TODAY
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pager_counter_text").assertTextContains("3")
        composeTestRule.onNodeWithText(cards[2].targetTerm).assertIsDisplayed()
        assertEquals(cards[2].id, uiState.todayActiveCardId)

        // 4. Switch back to Favorites review -> must stay on card 2 (NOT reset to card 1)
        currentTab = AppTab.FAVORITES
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("favorites_pager_counter_text").assertTextContains("2")
        composeTestRule.onNodeWithText(cards[1].targetTerm).assertIsDisplayed()
        assertEquals(1, uiState.favoriteReviewInitialIndex)
    }

    @Test
    fun `today screen shows calm loading placeholder during initial load and never flashes empty state`() {
        val today = CardJsonCodec.todayDateString()
        val cards = SampleTestDataProvider.buildSampleCards().take(2).mapIndexed { idx, card ->
            card.copy(createdDate = today, createdAtMillis = 2000L - idx)
        }
        var uiState by mutableStateOf(
            StudyUiState(
                isLoadingInitial = true,
                todayDate = today,
                allCards = emptyList(),
                isOnline = false,
            ).withRefreshedMemo(),
        )

        composeTestRule.setContent {
            ItJapaneseCardsTheme(darkTheme = false) {
                TodayCardsScreen(
                    uiState = uiState,
                    speakingText = null,
                    onToggleGlobalKana = {},
                    onToggleRecallMask = {},
                    onToggleGeneratorPanel = {},
                    onToggleTrendExpanded = {},
                    onToggleQuickSwipeMark = {},
                    onSelectScenario = {},
                    onSelectBatchCount = {},
                    onUpdatePasteSourceText = {},
                    onSetAutoFavoritePastedCards = {},
                    onGenerateCards = {},
                    onExtractCardsFromPastedText = {},
                    onDrawOfflineCards = {},
                    onSpeakJapanese = {},
                    onSelectQuizOption = { _, _ -> },
                    onResetQuiz = {},
                    onToggleMastered = {},
                    onSetCardMastered = { _, _ -> },
                    onToggleFavorite = {},
                    onSavePersonalNote = { _, _ -> },
                    onStartDueReview = {},
                    onExitHistoryReview = {},
                    onGoToSettings = {},
                    onOpenDeckBrowser = {},
                    onOpenDailySummary = {},
                    onRefreshDailySummary = {},
                    onDismissDailySummary = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_initial_loading_placeholder").assertIsDisplayed()
        composeTestRule.onNodeWithTag("empty_draw_offline_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("offline_status_banner").assertDoesNotExist()

        uiState = uiState.copy(
            isLoadingInitial = false,
            allCards = cards,
        ).withRefreshedMemo()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("today_initial_loading_placeholder").assertDoesNotExist()
        composeTestRule.onNodeWithTag("today_cards_pager").assertIsDisplayed()
        composeTestRule.onNodeWithText(cards.first().targetTerm).assertIsDisplayed()
    }

    @Test
    fun `app theme manager resolves dark theme consistently for light dark and system modes`() {
        assertFalse(AppThemeManager.resolveDarkTheme(AppThemeMode.LIGHT, isSystemDark = true))
        assertFalse(AppThemeManager.resolveDarkTheme(AppThemeMode.LIGHT, isSystemDark = false))
        assertTrue(AppThemeManager.resolveDarkTheme(AppThemeMode.DARK, isSystemDark = false))
        assertTrue(AppThemeManager.resolveDarkTheme(AppThemeMode.DARK, isSystemDark = true))
        assertTrue(AppThemeManager.resolveDarkTheme(AppThemeMode.SYSTEM, isSystemDark = true))
        assertFalse(AppThemeManager.resolveDarkTheme(AppThemeMode.SYSTEM, isSystemDark = false))
    }

    @Test
    fun `formatDisplayAndLanguageSummary deduplicates double system and compacts explicit locales`() {
        assertEquals(
            "跟随系统 · 1.0×",
            formatDisplayAndLanguageSummary(
                themeMode = AppThemeMode.SYSTEM,
                appLanguage = AppLanguage.SYSTEM,
                fontScale = ReadingFontScale.STANDARD,
                themeFullLabel = "跟随系统",
                themeSystemShortLabel = "自动",
                languageLabel = "跟随系统",
            ),
        )
        assertEquals(
            "自动 · 1.16× · 日本語",
            formatDisplayAndLanguageSummary(
                themeMode = AppThemeMode.SYSTEM,
                appLanguage = AppLanguage.JA,
                fontScale = ReadingFontScale.LARGE,
                themeFullLabel = "跟随系统",
                themeSystemShortLabel = "自动",
                languageLabel = "日本語",
            ),
        )
        assertEquals(
            "深色 · 1.0× · 中文",
            formatDisplayAndLanguageSummary(
                themeMode = AppThemeMode.DARK,
                appLanguage = AppLanguage.ZH,
                fontScale = ReadingFontScale.STANDARD,
                themeFullLabel = "深色",
                themeSystemShortLabel = "自动",
                languageLabel = "中文",
            ),
        )
    }

    @Test
    fun `formatMixedMonoText styles numeric and model tokens in monospace while keeping CJK middots sans`() {
        val formatted = formatMixedMonoText("已学 136 · 掌握 20")
        assertEquals(2, formatted.spanStyles.size)
        val firstSpan = formatted.spanStyles[0]
        val secondSpan = formatted.spanStyles[1]
        assertEquals("136", formatted.text.substring(firstSpan.start, firstSpan.end))
        assertEquals(JetBrainsMonoFontFamily, firstSpan.item.fontFamily)
        assertEquals("20", formatted.text.substring(secondSpan.start, secondSpan.end))
        assertEquals(JetBrainsMonoFontFamily, secondSpan.item.fontFamily)

        val aiFormatted = formatMixedMonoText("3.5-flash-lite · 18/20")
        assertEquals(2, aiFormatted.spanStyles.size)
        assertEquals("3.5-flash-lite", aiFormatted.text.substring(aiFormatted.spanStyles[0].start, aiFormatted.spanStyles[0].end))
        assertEquals("18/20", aiFormatted.text.substring(aiFormatted.spanStyles[1].start, aiFormatted.spanStyles[1].end))
    }

    @Test
    fun `SettingsScreen renders mastery progress hairline deduped header and compact value echoes`() {
        val sampleCards = SampleTestDataProvider.buildSampleCards().take(4).mapIndexed { index, card ->
            card.copy(isMastered = index < 2)
        }
        val ledger = com.example.data.AiQuotaLedger(
            quotaDatePt = "2026-12-03",
            usedByModel = mapOf("gemini-3.5-flash-lite" to 2),
        )
        composeTestRule.setContent {
            ItJapaneseCardsTheme(darkTheme = true) {
                SettingsScreen(
                    uiState = StudyUiState(
                        allCards = sampleCards,
                        apiKey = "AIzaConfiguredKey",
                        modelName = "gemini-3.5-flash-lite",
                        aiQuotaLedger = ledger,
                        quotaDatePt = "2026-12-03",
                        isOnline = true,
                        appLanguage = AppLanguage.SYSTEM,
                        themeMode = AppThemeMode.SYSTEM,
                        fontScale = ReadingFontScale.STANDARD,
                    ).withRefreshedMemo(),
                    ttsStatus = TtsEngineStatus(bundledAudioCount = 1123),
                    speakingText = null,
                    onSaveApiConfig = { _, _ -> },
                    onSelectAppLanguage = {},
                    onSelectThemeMode = {},
                    onSelectFontScale = {},
                    onSelectTtsSpeechSpeed = {},
                    onSelectTtsPreferredVoice = {},
                    onSelectTtsPlaybackMode = {},
                    onSelectGeminiTtsVoice = {},
                    onTestTtsVoice = {},
                    onClearTtsAudioCache = {},
                    onOpenSystemTtsSettings = {},
                    onSetReminderEnabled = {},
                    onSetReminderTime = { _, _ -> },
                    onSendTestReminder = {},
                    onNotificationPermissionDenied = {},
                    onPrefetchOfflineCards = {},
                    onClearPrefetchQueue = {},
                    onOpenDeckBrowser = {},
                    onImportOfflineDeckUri = {},
                    onClearCustomOfflineDeck = {},
                    onExportBackupUri = {},
                    onImportBackupUri = {},
                    onLoadSampleTestData = {},
                    onClearAllCards = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_header_mastery_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_header_mastery_badge").assertIsDisplayed().assertTextContains("50%")
        composeTestRule.onNodeWithText("AI 已就绪").assertDoesNotExist()
        composeTestRule.onNodeWithTag("appearance_settings_row").assertTextContains("跟随系统 · 1.0×")
        composeTestRule.onNodeWithTag("api_config_expand_row")
            .performScrollTo()
            .assertTextContains("3.5-flash-lite · ", substring = true)
    }
}


