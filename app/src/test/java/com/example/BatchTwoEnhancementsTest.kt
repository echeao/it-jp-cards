package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.GeminiApiClient
import com.example.data.OfflineCardRepository
import com.example.data.SettingsStorage
import com.example.model.AudioPackPrecacheProgress
import com.example.model.CardQuiz
import com.example.model.CommuteAutoPlayConfig
import com.example.model.CommuteAutoPlayPhase
import com.example.model.ExpansionTopicPackIds
import com.example.model.GeminiTtsVoice
import com.example.model.RegeneratedCardContent
import com.example.model.ResolvedAppLanguage
import com.example.model.StudyCard
import com.example.model.TopicAudioPackSummary
import com.example.ui.components.CardEditorSheetContent
import com.example.ui.components.CommuteAutoPlayControlBar
import com.example.ui.components.TopicAudioPrecacheCard
import com.example.ui.theme.ItJapaneseCardsTheme
import com.example.viewmodel.StudyViewModel
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatchTwoEnhancementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `OfflineCardRepository loads all 5 N2-N1 expansion topic packs totaling 451 cards`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = OfflineCardRepository(app)
        val packs = runBlocking { repo.loadExpansionTopicPacks() }

        assertEquals(5, packs.size)
        assertEquals(ExpansionTopicPackIds.ORDERED_ASSET_SPECS.map { it.first }, packs.map { it.packId })
        val totalCards = packs.sumOf { it.cards.size }
        assertEquals(451, totalCards)
        assertTrue(packs.all { pack -> pack.cards.all { it.targetTerm.isNotBlank() } })
    }

    @Test
    fun `SettingsStorage persists commute auto-play config locally without bumping settingsUpdatedAtMillis`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val storage = SettingsStorage(app)
        val beforeSyncTs = storage.load().settingsUpdatedAtMillis

        storage.saveCommuteAutoPlayConfig(
            pendingOnly = true,
            repeatPerCard = 2,
            loopDeck = true,
        )

        val reloaded = storage.load()
        assertTrue(reloaded.commuteAutoPlayPendingOnly)
        assertEquals(2, reloaded.commuteAutoPlayRepeatCount)
        assertTrue(reloaded.commuteAutoPlayLoop)
        assertEquals(beforeSyncTs, reloaded.settingsUpdatedAtMillis)
    }

    @Test
    fun `GeminiApiClient builds single-card regeneration schema and parses valid JSON response`() {
        val client = GeminiApiClient()
        val card = sampleCard()
        val payload = client.buildRegenerateExamplePayload(
            card = card,
            focusHint = "PR コードレビューで指摘する場面",
        )

        val promptText = payload
            .getJSONArray("contents")
            .getJSONObject(0)
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
        assertTrue(promptText.contains(card.targetTerm))
        assertTrue(promptText.contains(card.exampleSentence))
        assertTrue(promptText.contains("PR コードレビューで指摘する場面"))

        val schemaProps = payload
            .getJSONObject("generationConfig")
            .getJSONObject("responseSchema")
            .getJSONObject("properties")
        assertTrue(schemaProps.has("example_sentence"))
        assertTrue(schemaProps.has("example_kana"))
        assertTrue(schemaProps.has("example_translation"))
        assertTrue(schemaProps.has("logic_breakdown"))
        assertTrue(schemaProps.has("quiz"))

        val innerJson = JSONObject().apply {
            put("example_sentence", "今回のPRでは例外処理の切り分けを先に対応してください。")
            put("example_kana", "こんかいのPRではれいがいしょりのきりわけをさきにたいおうしてください。")
            put("example_translation", "请先在本次 PR 中处理异常逻辑的拆分与定位。")
            put("logic_breakdown", "「切り分け」在排查故障和代码评审中表示将复杂问题拆分成可独立验证的模块。")
            put(
                "quiz",
                JSONObject().apply {
                    put("question", "在 PR 评审中提到「切り分け」最贴近哪个意思？")
                    put("options", JSONArray(listOf("拆分并逐项定位问题", "直接强制合并代码", "删除全部日志输出")))
                    put("correct_index", 0)
                    put("explanation", "「切り分け」指将问题或职责拆分以便独立验证和排查。")
                },
            )
        }
        val responseBody = JSONObject().apply {
            put(
                "candidates",
                JSONArray().put(
                    JSONObject().put(
                        "content",
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", innerJson.toString())),
                        ),
                    ),
                ),
            )
        }.toString()

        val parsed = client.parseRegeneratedCardContent(
            responseBody = responseBody,
            fallbackTerm = card.targetTerm,
            fallbackMeaning = card.meaningCn,
            language = ResolvedAppLanguage.ZH,
        )
        assertEquals("今回のPRでは例外処理の切り分けを先に対応してください。", parsed.exampleSentence)
        assertTrue(parsed.exampleKana.contains("きりわけ"))
        assertEquals("请先在本次 PR 中处理异常逻辑的拆分与定位。", parsed.exampleTranslation)
        assertTrue(parsed.logicBreakdown.contains("切り分け"))
        assertNotNull(parsed.quiz)
        assertEquals(0, parsed.quiz.correctIndex)

        // Blank example_sentence must fail loudly
        val emptyExampleBody = JSONObject().apply {
            put(
                "candidates",
                JSONArray().put(
                    JSONObject().put(
                        "content",
                        JSONObject().put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put(
                                    "text",
                                    JSONObject().put("example_sentence", "   ").toString(),
                                ),
                            ),
                        ),
                    ),
                ),
            )
        }.toString()
        try {
            client.parseRegeneratedCardContent(
                responseBody = emptyExampleBody,
                fallbackTerm = card.targetTerm,
                fallbackMeaning = card.meaningCn,
                language = ResolvedAppLanguage.ZH,
            )
            fail("Expected IllegalStateException when example_sentence is blank")
        } catch (_: IllegalStateException) {
            // Expected
        }
    }

    /**
     * 轮询等待 ViewModel 在 Dispatchers.IO 上的异步初始化与落盘完成，避免与主线程 Looper 竞态。
     */
    private fun waitUntil(timeoutMs: Long = 6_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            if (condition()) return
            Thread.sleep(15)
        }
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertTrue("等待异步状态更新超时（${timeoutMs}ms）", condition())
    }

    @Test
    fun `StudyViewModel updateCardContent updates fields, clears quiz selection on quiz change, and persists`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = StudyViewModel(app)
        waitUntil { !viewModel.uiState.value.isLoadingInitial }

        viewModel.loadSampleTestData()
        waitUntil { viewModel.uiState.value.allCards.isNotEmpty() }

        val targetCard = viewModel.uiState.value.allCards.first()
        val oldUpdatedAt = targetCard.updatedAtMillis
        viewModel.selectQuizOption(targetCard.id, 0)
        assertTrue(viewModel.uiState.value.quizSelections.containsKey(targetCard.id))

        val newQuiz = CardQuiz(
            question = "更新后的测试题目？",
            options = listOf("选项A", "选项B", "选项C"),
            correctIndex = 1,
            explanation = "更新后的解析",
        )
        viewModel.updateCardContent(
            cardId = targetCard.id,
            category = "コード・設計",
            kanaReading = "あたらしいよみ",
            meaningCn = "更新后的精准释义",
            exampleSentence = "新しい例文で動作確認を行います。",
            exampleKana = "あたらしいれいぶんでどうさかくにんをおこないます。",
            exampleTranslation = "用新例句进行动作确认。",
            logicBreakdown = "更新后的用法剖析内容。",
            updatedQuiz = newQuiz,
        )
        waitUntil {
            viewModel.uiState.value.allCards.firstOrNull { it.id == targetCard.id }?.meaningCn == "更新后的精准释义"
        }

        val updated = viewModel.uiState.value.allCards.first { it.id == targetCard.id }
        assertEquals("コード・設計", updated.category)
        assertEquals("あたらしいよみ", updated.kanaReading)
        assertEquals("更新后的精准释义", updated.meaningCn)
        assertEquals("新しい例文で動作確認を行います。", updated.exampleSentence)
        assertEquals("更新后的测试题目？", updated.quiz.question)
        assertTrue(updated.updatedAtMillis >= oldUpdatedAt)
        assertFalse(viewModel.uiState.value.quizSelections.containsKey(targetCard.id))
    }

    @Test
    fun `CommuteAutoPlayControlBar renders phase and dispatches all option toggles and stop`() {
        var pendingToggled = 0
        var repeatToggled = 0
        var loopToggled = 0
        var stopped = 0

        composeTestRule.setContent {
            ItJapaneseCardsTheme {
                CommuteAutoPlayControlBar(
                    phase = CommuteAutoPlayPhase.SPEAKING_EXAMPLE,
                    currentRepeat = 2,
                    config = CommuteAutoPlayConfig(
                        pendingOnly = true,
                        repeatPerCard = 2,
                        loopDeck = false,
                    ),
                    onTogglePendingOnly = { pendingToggled++ },
                    onToggleRepeatCount = { repeatToggled++ },
                    onToggleLoopDeck = { loopToggled++ },
                    onStop = { stopped++ },
                )
            }
        }

        composeTestRule.onNodeWithTag("commute_autoplay_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("commute_autoplay_pending_chip").performClick()
        composeTestRule.onNodeWithTag("commute_autoplay_repeat_chip").performClick()
        composeTestRule.onNodeWithTag("commute_autoplay_loop_chip").performClick()
        composeTestRule.onNodeWithTag("commute_autoplay_stop_button").performClick()

        assertEquals(1, pendingToggled)
        assertEquals(1, repeatToggled)
        assertEquals(1, loopToggled)
        assertEquals(1, stopped)
    }

    @Test
    fun `CardEditorSheetContent validates meaning, applies AI regenerated draft, and saves updated card`() {
        val card = sampleCard()
        var savedMeaning: String? = null
        var savedExample: String? = null
        var savedQuiz: CardQuiz? = null
        var aiRequestedHint: String? = null

        val regenerated = RegeneratedCardContent(
            exampleSentence = "本番障害の切り分け結果をTeamsに共有しました。",
            exampleKana = "ほんばんしょうがいのきりわけけっかをTeamsにきょうゆうしました。",
            exampleTranslation = "已在 Teams 分享了线上故障的排查定位结果。",
            logicBreakdown = "「切り分け結果」常用于向项目经理汇报问题定位进展。",
            quiz = CardQuiz(
                question = "「切り分け結果」最常出现在以下哪种汇报中？",
                options = listOf("线上故障排查定位汇报", "年度预算审批", "新员工入职指引"),
                correctIndex = 0,
                explanation = "表示拆分排查后得出的原因定位结论。",
            ),
        )

        composeTestRule.setContent {
            ItJapaneseCardsTheme {
                CardEditorSheetContent(
                    card = card,
                    isOnline = true,
                    isApiConfigured = true,
                    isRegeneratingWithAi = false,
                    onRequestAiRegenerate = { _, hint, onCompleted ->
                        aiRequestedHint = hint
                        onCompleted(Result.success(regenerated))
                    },
                    onSave = { _, _, _, meaningCn, exampleSentence, _, _, _, updatedQuiz ->
                        savedMeaning = meaningCn
                        savedExample = exampleSentence
                        savedQuiz = updatedQuiz
                    },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("card_editor_sheet").assertIsDisplayed()

        // Blank meaning should be blocked from saving
        composeTestRule.onNodeWithTag("card_editor_meaning_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("card_editor_save_button").performClick()
        assertNull(savedMeaning)

        // Restore meaning + trigger AI regeneration with hint
        composeTestRule.onNodeWithTag("card_editor_meaning_input").performScrollTo().performTextInput("问题定位与拆分")
        composeTestRule.onNodeWithTag("card_editor_ai_hint_input").performScrollTo().performTextInput("Teams 障害報告")
        composeTestRule.onNodeWithTag("card_editor_ai_regen_button").performScrollTo().performClick()

        assertEquals("Teams 障害報告", aiRequestedHint)

        // Save now persists both manual meaning edit and AI regenerated example + quiz
        composeTestRule.onNodeWithTag("card_editor_save_button").performClick()
        assertEquals("问题定位与拆分", savedMeaning)
        assertEquals("本番障害の切り分け結果をTeamsに共有しました。", savedExample)
        assertNotNull(savedQuiz)
        assertEquals("「切り分け結果」最常出现在以下哪种汇报中？", savedQuiz?.question)
    }

    @Test
    fun `TopicAudioPrecacheCard displays pack list, active progress banner, and triggers precache or cancel`() {
        var startedPackId: String? = null
        var cancelledCount = 0
        var refreshedCount = 0

        val packs = listOf(
            TopicAudioPackSummary(
                packId = ExpansionTopicPackIds.SRE_INCIDENT_SECURITY,
                assetFileName = "pack_01_sre_incident_security.json",
                cardCount = 115,
                totalClips = 230,
                bundledClips = 0,
                cachedGeminiClips = 40,
            ),
            TopicAudioPackSummary(
                packId = ExpansionTopicPackIds.KATAKANA_TRAPS,
                assetFileName = "pack_02_katakana_traps.json",
                cardCount = 85,
                totalClips = 170,
                bundledClips = 0,
                cachedGeminiClips = 170,
            ),
        )
        val activeProgress = AudioPackPrecacheProgress(
            packId = ExpansionTopicPackIds.SRE_INCIDENT_SECURITY,
            completedClips = 12,
            totalClips = 190,
            currentTerm = "切り戻し",
        )

        composeTestRule.setContent {
            ItJapaneseCardsTheme {
                TopicAudioPrecacheCard(
                    packs = packs,
                    isLoadingPacks = false,
                    activeProgress = activeProgress,
                    geminiVoice = GeminiTtsVoice.KORE,
                    isOnline = true,
                    isApiConfigured = true,
                    onRefreshCoverage = { refreshedCount++ },
                    onStartPrecachePack = { startedPackId = it },
                    onCancelPrecache = { cancelledCount++ },
                )
            }
        }

        composeTestRule.onNodeWithTag("topic_audio_precache_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("topic_precache_active_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cancel_precache_pack_button").performClick()
        assertEquals(1, cancelledCount)
        assertNull(startedPackId)
        assertEquals(0, refreshedCount)
    }

    @Test
    fun `TopicAudioPrecacheCard triggers start callback when idle`() {
        var startedPackId: String? = null
        val packs = listOf(
            TopicAudioPackSummary(
                packId = ExpansionTopicPackIds.SRE_INCIDENT_SECURITY,
                assetFileName = "pack_01_sre_incident_security.json",
                cardCount = 115,
                totalClips = 230,
                bundledClips = 0,
                cachedGeminiClips = 10,
            ),
        )

        composeTestRule.setContent {
            ItJapaneseCardsTheme {
                TopicAudioPrecacheCard(
                    packs = packs,
                    isLoadingPacks = false,
                    activeProgress = null,
                    geminiVoice = GeminiTtsVoice.KORE,
                    isOnline = true,
                    isApiConfigured = true,
                    onRefreshCoverage = {},
                    onStartPrecachePack = { startedPackId = it },
                    onCancelPrecache = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("precache_pack_button_${ExpansionTopicPackIds.SRE_INCIDENT_SECURITY}")
            .performClick()
        assertEquals(ExpansionTopicPackIds.SRE_INCIDENT_SECURITY, startedPackId)
    }

    private fun sampleCard(): StudyCard = StudyCard(
        id = "card-edit-01",
        targetTerm = "切り分け",
        kanaReading = "きりわけ",
        category = "障害・原因調査",
        meaningCn = "故障排查中的问题定位与隔离",
        exampleSentence = "フロント側かバックエンド側か、まず原因の切り分けを行いましょう。",
        exampleKana = "フロントがわかバックエンドがわか、まずげんいんのきりわけをおこないましょう。",
        exampleTranslation = "我们先排查定位一下是前端还是后端的原因吧。",
        logicBreakdown = "表示把复杂系统问题拆分成多个独立假设逐一排除。",
        quiz = CardQuiz(
            question = "「切り分け」最贴近哪个意思？",
            options = listOf("拆分并逐项定位故障原因", "直接重启所有服务器", "忽略报错继续发布"),
            correctIndex = 0,
            explanation = "用于定位故障或拆解问题范围。",
        ),
        createdDate = "2026-06-15",
        createdAtMillis = 1_750_000_000_000L,
    )
}
