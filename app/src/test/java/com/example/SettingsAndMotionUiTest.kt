package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.AppLocaleManager
import com.example.data.LocalAppLanguage
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.ReadingFontScale
import com.example.tts.TtsEngineStatus
import com.example.ui.components.StationerySegmentedControl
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

        composeTestRule.onNodeWithTag("font_scale_large").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ReadingFontScale.LARGE, currentFontScale)

        composeTestRule.onNodeWithTag("theme_mode_light").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppThemeMode.LIGHT, currentTheme)

        composeTestRule.onNodeWithTag("app_language_ja").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppLanguage.JA, currentLanguage)

        composeTestRule.onNodeWithTag("app_language_zh").performClick()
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

        composeTestRule.onNodeWithTag("ai_quota_edit_toggle_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_quota_preset_50").performClick()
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
}
