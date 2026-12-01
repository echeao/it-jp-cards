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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.AppLocaleManager
import com.example.data.CardJsonCodec
import com.example.data.LocalAppLanguage
import com.example.data.SampleTestDataProvider
import com.example.model.AiModelQuotaSnapshot
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.ReadingFontScale
import com.example.model.StudyScenario
import com.example.tts.TtsEngineStatus
import com.example.ui.components.ParsedCardsReviewContent
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.screens.GeneratorBottomSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ItJapaneseCardsTheme
import com.example.viewmodel.StudyUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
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
        composeTestRule.onNodeWithTag("api_config_expand_row").assertIsDisplayed().performClick()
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
}
