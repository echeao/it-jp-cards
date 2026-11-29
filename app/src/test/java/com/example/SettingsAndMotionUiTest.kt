package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.model.AppThemeMode
import com.example.model.ReadingFontScale
import com.example.tts.TtsEngineStatus
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ItJapaneseCardsTheme
import com.example.viewmodel.StudyUiState
import org.junit.Assert.assertEquals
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

        composeTestRule.setContent {
            ItJapaneseCardsTheme(
                darkTheme = currentTheme == AppThemeMode.DARK,
            ) {
                SettingsScreen(
                    uiState = StudyUiState(
                        themeMode = currentTheme,
                        fontScale = currentFontScale,
                    ),
                    ttsStatus = TtsEngineStatus(),
                    speakingText = null,
                    onSaveApiConfig = { _, _ -> },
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
}
