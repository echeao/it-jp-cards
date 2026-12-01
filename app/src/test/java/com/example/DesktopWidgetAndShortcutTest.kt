package com.example

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.CardStorage
import com.example.data.SettingsStorage
import com.example.model.AppTab
import com.example.model.CardQuiz
import com.example.model.StudyCard
import com.example.model.WidgetFeedMode
import com.example.model.WidgetVisualStyle
import com.example.tts.SystemVoiceSelector
import com.example.tts.TtsEngineStatus
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ItJapaneseCardsTheme
import com.example.viewmodel.StudyUiState
import com.example.viewmodel.StudyViewModel
import com.example.widget.DailyStudyWidgetProvider
import com.example.widget.LauncherDeepLink
import com.example.widget.LauncherShortcutsManager
import com.example.widget.WidgetAudioPlayer
import com.example.widget.WidgetInstanceState
import com.example.widget.WidgetSizeTier
import com.example.widget.WidgetStateStore
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DesktopWidgetAndShortcutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `WidgetStateStore builds candidate pools across all 4 feed modes with safe fallback`() {
        val dueCard = testCard(id = "due_1", term = "切り分け", isMastered = false, isFavorite = false, wrongCount = 0)
        val favCard = testCard(id = "fav_1", term = "差し戻し", isMastered = true, isFavorite = true, wrongCount = 0)
        val mistakeCard = testCard(id = "err_1", term = "巻き戻し", isMastered = false, isFavorite = false, wrongCount = 2)
        val todayCard = testCard(id = "tod_1", term = "横展開", isMastered = false, isFavorite = false, wrongCount = 0)
        val all = listOf(dueCard, favCard, mistakeCard, todayCard)

        val smartPool = WidgetStateStore.buildCandidatePool(
            allCards = all,
            todayCards = listOf(todayCard),
            dueCards = listOf(dueCard),
            feedMode = WidgetFeedMode.SMART_PRIORITY,
        )
        assertEquals(listOf("tod_1", "due_1"), smartPool.take(2).map { it.id })

        val dueOnly = WidgetStateStore.buildCandidatePool(
            allCards = all,
            todayCards = listOf(todayCard),
            dueCards = listOf(dueCard),
            feedMode = WidgetFeedMode.DUE_ONLY,
        )
        assertEquals(listOf("due_1"), dueOnly.map { it.id })

        val favOnly = WidgetStateStore.buildCandidatePool(
            allCards = all,
            todayCards = listOf(todayCard),
            dueCards = listOf(dueCard),
            feedMode = WidgetFeedMode.FAVORITES_ONLY,
        )
        assertEquals(listOf("fav_1"), favOnly.map { it.id })

        val mistakesOnly = WidgetStateStore.buildCandidatePool(
            allCards = all,
            todayCards = listOf(todayCard),
            dueCards = listOf(dueCard),
            feedMode = WidgetFeedMode.MISTAKES_ONLY,
        )
        assertEquals(listOf("err_1"), mistakesOnly.map { it.id })

        // When favorites list is empty, FAVORITES_ONLY falls back safely instead of showing empty widget
        val fallbackPool = WidgetStateStore.buildCandidatePool(
            allCards = listOf(dueCard, todayCard),
            todayCards = listOf(todayCard),
            dueCards = listOf(dueCard),
            feedMode = WidgetFeedMode.FAVORITES_ONLY,
        )
        assertTrue(fallbackPool.isNotEmpty())
        assertEquals("tod_1", fallbackPool.first().id)
    }

    @Test
    fun `WidgetStateStore resolves responsive size tiers visual backgrounds and scenario dots`() {
        assertEquals(WidgetSizeTier.COMPACT, WidgetStateStore.resolveSizeTier(minWidthDp = 150, minHeightDp = 140))
        assertEquals(WidgetSizeTier.MEDIUM, WidgetStateStore.resolveSizeTier(minWidthDp = 280, minHeightDp = 140))
        assertEquals(WidgetSizeTier.LARGE, WidgetStateStore.resolveSizeTier(minWidthDp = 300, minHeightDp = 240))

        assertEquals(R.drawable.bg_widget_card, WidgetStateStore.resolveBackgroundDrawableRes(WidgetVisualStyle.STATIONERY))
        assertEquals(R.drawable.bg_widget_card_glass, WidgetStateStore.resolveBackgroundDrawableRes(WidgetVisualStyle.HYPER_GLASS))
        assertEquals(R.drawable.bg_widget_card_contrast, WidgetStateStore.resolveBackgroundDrawableRes(WidgetVisualStyle.HIGH_CONTRAST))

        assertEquals(R.drawable.ic_widget_dot_incident, WidgetStateStore.resolveScenarioDotDrawableRes("障害対応"))
        assertEquals(R.drawable.ic_widget_dot_code, WidgetStateStore.resolveScenarioDotDrawableRes("コードレビュー"))
        assertEquals(R.drawable.ic_widget_dot_teams, WidgetStateStore.resolveScenarioDotDrawableRes("Teams連絡"))
        assertEquals(R.drawable.ic_widget_dot_spec, WidgetStateStore.resolveScenarioDotDrawableRes("仕様書読解"))

        val pool = listOf(
            testCard(id = "c1", term = "A"),
            testCard(id = "c2", term = "B"),
            testCard(id = "c3", term = "C"),
        )
        val saved = WidgetInstanceState(currentCardId = "c1", cardIndex = 0)
        assertEquals(1, WidgetStateStore.resolveTargetIndex(pool, savedState = saved, step = 1))
        assertEquals(2, WidgetStateStore.resolveTargetIndex(pool, savedState = saved, step = -1))
    }

    @Test
    fun `LauncherShortcutsManager parses all shortcut actions and widget deep links`() {
        assertEquals(
            LauncherDeepLink.OpenQuickDraw,
            LauncherShortcutsManager.parseLaunchAction(Intent(LauncherShortcutsManager.ACTION_SHORTCUT_QUICK_DRAW)),
        )
        assertEquals(
            LauncherDeepLink.OpenPasteAnalyze,
            LauncherShortcutsManager.parseLaunchAction(Intent(LauncherShortcutsManager.ACTION_SHORTCUT_PASTE_ANALYZE)),
        )
        assertEquals(
            LauncherDeepLink.RequestPinWidget,
            LauncherShortcutsManager.parseLaunchAction(Intent(LauncherShortcutsManager.ACTION_SHORTCUT_PIN_WIDGET)),
        )
        assertEquals(
            LauncherDeepLink.OpenQuickDraw,
            LauncherShortcutsManager.parseLaunchAction(
                Intent().putExtra(LauncherShortcutsManager.EXTRA_WIDGET_OPEN_GENERATOR, true),
            ),
        )
        assertEquals(
            LauncherDeepLink.OpenCard("card-42"),
            LauncherShortcutsManager.parseLaunchAction(
                Intent().putExtra(DailyStudyWidgetProvider.EXTRA_WIDGET_CARD_ID, " card-42 "),
            ),
        )
        assertNull(LauncherShortcutsManager.parseLaunchAction(Intent(Intent.ACTION_MAIN)))
        assertNull(LauncherShortcutsManager.parseLaunchAction(null))
    }

    @Test
    fun `WidgetAudioPlayer bundled asset hash matches CloudJapaneseTtsClient hashing contract`() {
        val sample = "本番環境の切り分けをお願いします。"
        val normalized = SystemVoiceSelector.preprocessForNaturalProsody(sample)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("bundled|$normalized".toByteArray(Charsets.UTF_8))
        val expected = digest.take(16).joinToString("") { "%02x".format(it) }
        assertEquals(expected, WidgetAudioPlayer.bundledAssetHash(sample))
    }

    private fun waitUntil(timeoutMs: Long = 5_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            Thread.sleep(15L)
        }
        ShadowLooper.idleMainLooper()
        assertTrue("等待异步状态更新超时（${timeoutMs}ms）", condition())
    }

    @Test
    fun `CardStorage atomic mutation and ViewModel widget sync plus shortcut handlers work seamlessly`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val settingsStorage = SettingsStorage(app)
        val cardStorage = CardStorage(app)

        // Seed storage with one unmastered card
        val initialCard = testCard(id = "widget_sync_1", term = "デプロイ", isMastered = false, isFavorite = false)
        runBlocking {
            cardStorage.saveAllCards(listOf(initialCard))
        }

        val viewModel = StudyViewModel(app)
        waitUntil { !viewModel.uiState.value.isLoadingInitial }

        // Simulate background widget marking the card mastered & favorited atomically
        runBlocking {
            cardStorage.mutateCardsAtomically { cards ->
                val updated = cards.map {
                    if (it.id == "widget_sync_1") it.copy(isMastered = true, isFavorite = true) else it
                }
                updated to true
            }
        }
        val nextSeq = settingsStorage.bumpWidgetCardsMutationSeq()
        assertTrue(nextSeq > 0L)

        // Trigger ViewModel foreground sync
        viewModel.syncExternalWidgetMutationsIfNeeded()
        waitUntil {
            viewModel.uiState.value.allCards.firstOrNull { it.id == "widget_sync_1" }?.isMastered == true
        }
        val synced = viewModel.uiState.value.allCards.firstOrNull { it.id == "widget_sync_1" }
        assertTrue(synced?.isMastered == true)
        assertTrue(synced?.isFavorite == true)

        // Verify launcher shortcut ViewModel entry points
        val prevOfflineVer = viewModel.uiState.value.offlineDrawModeRequestVersion
        viewModel.openQuickDrawFromShortcut()
        assertEquals(AppTab.TODAY, viewModel.uiState.value.currentTab)
        assertTrue(viewModel.uiState.value.isGeneratorExpanded)
        assertEquals(prevOfflineVer + 1, viewModel.uiState.value.offlineDrawModeRequestVersion)

        val prevPasteVer = viewModel.uiState.value.pasteModeRequestVersion
        viewModel.openPasteAnalyzeFromShortcut()
        assertEquals(AppTab.TODAY, viewModel.uiState.value.currentTab)
        assertTrue(viewModel.uiState.value.isGeneratorExpanded)
        assertEquals(prevPasteVer + 1, viewModel.uiState.value.pasteModeRequestVersion)

        val prevWidgetSheetVer = viewModel.uiState.value.widgetSheetRequestVersion
        viewModel.openWidgetConfigSheetFromShortcut()
        assertEquals(AppTab.SETTINGS, viewModel.uiState.value.currentTab)
        assertEquals(prevWidgetSheetVer + 1, viewModel.uiState.value.widgetSheetRequestVersion)

        // Verify widget preferences persist
        viewModel.selectWidgetFeedMode(WidgetFeedMode.FAVORITES_ONLY)
        viewModel.selectWidgetVisualStyle(WidgetVisualStyle.HYPER_GLASS)
        viewModel.setWidgetRecallMaskEnabled(true)
        viewModel.setWidgetShowKana(false)
        viewModel.setWidgetAutoRotateEnabled(false)

        val reloadedSettings = settingsStorage.load()
        assertEquals(WidgetFeedMode.FAVORITES_ONLY, reloadedSettings.widgetFeedMode)
        assertEquals(WidgetVisualStyle.HYPER_GLASS, reloadedSettings.widgetVisualStyle)
        assertTrue(reloadedSettings.widgetRecallMaskEnabled)
        assertFalse(reloadedSettings.widgetShowKana)
        assertFalse(reloadedSettings.widgetAutoRotateEnabled)
    }

    @Test
    fun `SettingsScreen opens Desktop Widget config sheet and updates controls plus pin action`() {
        var feedMode by mutableStateOf(WidgetFeedMode.SMART_PRIORITY)
        var visualStyle by mutableStateOf(WidgetVisualStyle.STATIONERY)
        var recallMask by mutableStateOf(false)
        var showKana by mutableStateOf(true)
        var autoRotate by mutableStateOf(true)
        var pinRequestedCount by mutableStateOf(0)

        composeTestRule.setContent {
            ItJapaneseCardsTheme {
                SettingsScreen(
                    uiState = StudyUiState(
                        widgetFeedMode = feedMode,
                        widgetVisualStyle = visualStyle,
                        widgetRecallMaskEnabled = recallMask,
                        widgetShowKana = showKana,
                        widgetAutoRotateEnabled = autoRotate,
                        activeWidgetCount = 0,
                    ),
                    ttsStatus = TtsEngineStatus(),
                    speakingText = null,
                    onSaveApiConfig = { _, _ -> },
                    onSelectThemeMode = {},
                    onSelectFontScale = {},
                    onSelectAppLanguage = {},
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
                    onSelectWidgetFeedMode = { feedMode = it },
                    onSelectWidgetVisualStyle = { visualStyle = it },
                    onSetWidgetRecallMaskEnabled = { recallMask = it },
                    onSetWidgetShowKana = { showKana = it },
                    onSetWidgetAutoRotateEnabled = { autoRotate = it },
                    onRequestPinWidget = { pinRequestedCount += 1 },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_settings_row").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("widget_config_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_live_preview_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("widget_feed_favorites_only").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(WidgetFeedMode.FAVORITES_ONLY, feedMode)

        composeTestRule.onNodeWithTag("widget_style_hyper_glass").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(WidgetVisualStyle.HYPER_GLASS, visualStyle)

        composeTestRule.onNodeWithTag("widget_toggle_recall").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(recallMask)

        composeTestRule.onNodeWithTag("widget_toggle_kana").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertFalse(showKana)

        composeTestRule.onNodeWithTag("widget_toggle_auto_rotate").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertFalse(autoRotate)

        composeTestRule.onNodeWithTag("widget_pin_to_home_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, pinRequestedCount)
    }

    private fun testCard(
        id: String,
        term: String,
        isMastered: Boolean = false,
        isFavorite: Boolean = false,
        wrongCount: Int = 0,
    ): StudyCard = StudyCard(
        id = id,
        targetTerm = term,
        kanaReading = "てすと",
        meaningCn = "测试释义",
        exampleSentence = "本番環境で確認します。",
        exampleKana = "ほんばんかんきょうでかくにんします。",
        exampleTranslation = "在生产环境确认。",
        logicBreakdown = "IT 现场常用表达",
        quiz = CardQuiz(
            question = "测试题",
            options = listOf("A", "B", "C", "D"),
            correctIndex = 0,
            explanation = "解析",
        ),
        category = "障害対応",
        createdDate = "2026-12-01",
        createdAtMillis = 1_700_000_000_000L,
        isMastered = isMastered,
        isFavorite = isFavorite,
        wrongCount = wrongCount,
    )
}
