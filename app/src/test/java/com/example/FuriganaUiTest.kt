package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.model.CardQuiz
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.ui.components.FlashcardView
import com.example.ui.components.FuriganaText
import com.example.ui.theme.ItJapaneseCardsTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FuriganaUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleKanjiCard(): StudyCard = StudyCard(
        id = "ruby-test-1",
        createdDate = "2026-12-01",
        createdAtMillis = 1_000L,
        category = "仕様書読解",
        targetTerm = "排他制御",
        kanaReading = "はいたせいぎょ",
        meaningCn = "并发互斥控制 / 锁控制",
        exampleSentence = "在庫更新処理では、楽観ロックによる排他制御を実装すること。",
        exampleKana = "ざいここうしんしょりでは、らっかんろっくによるはいたせいぎょをじっそうすること。",
        exampleTranslation = "库存更新处理需采用乐观锁实现并发互斥控制。",
        logicBreakdown = "基本设计书高频术语。",
        quiz = CardQuiz(
            question = "排他制御的作用是？",
            options = listOf("防止并发脏写", "隐藏按钮", "压缩图片"),
            correctIndex = 0,
            explanation = "用于并发锁控制。",
        ),
    )

    private fun sampleKatakanaCard(): StudyCard = sampleKanjiCard().copy(
        id = "ruby-test-2",
        targetTerm = "フィックス",
        kanaReading = "ふぃっくす",
        meaningCn = "敲定 / 最终定版",
    )

    @Test
    fun `furigana text collapses height cleanly when showKana toggles off`() {
        var showKana by mutableStateOf(true)

        composeTestRule.setContent {
            ItJapaneseCardsTheme {
                Box(modifier = Modifier.width(320.dp)) {
                    FuriganaText(
                        text = "管理者権限を持つユーザーに限り、削除を許可する。",
                        kanaReading = "かんりしゃけんげんをもつゆーざーにかぎり、さくじょをきょかする。",
                        showKana = showKana,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        rubyColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("furigana_sample"),
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        val shownBounds = composeTestRule.onNodeWithTag("furigana_sample").getUnclippedBoundsInRoot()
        composeTestRule.onNodeWithTag("furigana_sample")
            .assertIsDisplayed()
            .assertTextEquals("管理者権限を持つユーザーに限り、削除を許可する。")

        showKana = false
        composeTestRule.waitForIdle()
        val hiddenBounds = composeTestRule.onNodeWithTag("furigana_sample").getUnclippedBoundsInRoot()

        assertTrue(
            "关闭假名后高度应平滑收紧 (shown=${shownBounds.height}, hidden=${hiddenBounds.height})",
            hiddenBounds.height < shownBounds.height,
        )
    }

    @Test
    fun `flashcard preserves target term, example sentence, and kana testTags across toggle and katakana cards`() {
        var showKana by mutableStateOf(true)
        var activeCard by mutableStateOf(sampleKanjiCard())

        composeTestRule.setContent {
            ItJapaneseCardsTheme {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    FlashcardView(
                        card = activeCard,
                        showKana = showKana,
                        speakingText = null,
                        fontScale = ReadingFontScale.STANDARD,
                        selectedQuizOption = null,
                        onSpeakJapanese = {},
                        onSelectQuizOption = {},
                        onResetQuiz = {},
                        onToggleMastered = {},
                        onToggleFavorite = {},
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_target_term")
            .assertIsDisplayed()
            .assertTextEquals("排他制御")
        composeTestRule.onNodeWithTag("card_kana_reading").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_example_sentence")
            .assertIsDisplayed()
            .assertTextEquals("在庫更新処理では、楽観ロックによる排他制御を実装すること。")

        // Toggle kana off: target term stays, card_kana_reading disappears
        showKana = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_target_term").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_kana_reading").assertDoesNotExist()

        // Switch to pure katakana card with kana enabled: no ruby tag emitted above katakana
        showKana = true
        activeCard = sampleKatakanaCard()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_target_term")
            .assertIsDisplayed()
            .assertTextEquals("フィックス")
        composeTestRule.onNodeWithTag("card_kana_reading").assertDoesNotExist()
    }
}
