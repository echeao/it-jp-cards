package com.example

import com.example.model.CardQuiz
import com.example.model.CommuteAutoPlayConfig
import com.example.model.ExpansionTopicPackIds
import com.example.model.StudyCard
import com.example.model.TopicAudioPackSummary
import com.example.ui.components.resolveInitialAutoPlayPageIndex
import com.example.ui.components.resolveNextAutoPlayPageIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchTwoLogicUnitTest {

    private fun card(id: String, mastered: Boolean = false): StudyCard = StudyCard(
        id = id,
        targetTerm = "語彙$id",
        kanaReading = "ごい",
        category = "IT現場",
        meaningCn = "测试词条 $id",
        exampleSentence = "これは$id の例文です。",
        exampleKana = "これは のれいぶんです。",
        exampleTranslation = "这是 $id 的例句。",
        logicBreakdown = "用法说明",
        quiz = CardQuiz(
            question = "测试题 $id",
            options = listOf("A", "B", "C"),
            correctIndex = 0,
            explanation = "解析",
        ),
        createdDate = "2026-06-15",
        createdAtMillis = 1_750_000_000_000L,
        isMastered = mastered,
    )

    @Test
    fun `resolveInitialAutoPlayPageIndex skips mastered cards when pendingOnly is enabled`() {
        val deck = listOf(
            card("1", mastered = true),
            card("2", mastered = true),
            card("3", mastered = false),
            card("4", mastered = false),
        )

        assertEquals(0, resolveInitialAutoPlayPageIndex(deck, currentIndex = 0, pendingOnly = false))
        assertEquals(2, resolveInitialAutoPlayPageIndex(deck, currentIndex = 0, pendingOnly = true))
        assertEquals(3, resolveInitialAutoPlayPageIndex(deck, currentIndex = 3, pendingOnly = true))

        val allMastered = listOf(card("a", mastered = true), card("b", mastered = true))
        assertNull(resolveInitialAutoPlayPageIndex(allMastered, currentIndex = 0, pendingOnly = true))
        assertNull(resolveInitialAutoPlayPageIndex(emptyList(), currentIndex = 0, pendingOnly = false))
    }

    @Test
    fun `resolveNextAutoPlayPageIndex advances sequentially, skips mastered, and handles loopDeck`() {
        val deck = listOf(
            card("1", mastered = false),
            card("2", mastered = true),
            card("3", mastered = false),
            card("4", mastered = true),
        )

        // Normal linear advance without pendingOnly
        assertEquals(1, resolveNextAutoPlayPageIndex(deck, currentIndex = 0, pendingOnly = false, loopDeck = false))
        assertNull(resolveNextAutoPlayPageIndex(deck, currentIndex = 3, pendingOnly = false, loopDeck = false))

        // Linear advance with loopDeck wraps back to index 0
        assertEquals(0, resolveNextAutoPlayPageIndex(deck, currentIndex = 3, pendingOnly = false, loopDeck = true))

        // pendingOnly skips index 1 and 3
        assertEquals(2, resolveNextAutoPlayPageIndex(deck, currentIndex = 0, pendingOnly = true, loopDeck = false))
        assertNull(resolveNextAutoPlayPageIndex(deck, currentIndex = 2, pendingOnly = true, loopDeck = false))

        // pendingOnly + loopDeck wraps from index 2 back to index 0
        assertEquals(0, resolveNextAutoPlayPageIndex(deck, currentIndex = 2, pendingOnly = true, loopDeck = true))

        // Single unmastered card supports single-card loop when loopDeck = true
        val singlePending = listOf(card("solo", mastered = false))
        assertEquals(0, resolveNextAutoPlayPageIndex(singlePending, currentIndex = 0, pendingOnly = true, loopDeck = true))
        assertNull(resolveNextAutoPlayPageIndex(singlePending, currentIndex = 0, pendingOnly = true, loopDeck = false))
    }

    @Test
    fun `CommuteAutoPlayConfig coerces repeatPerCard safely between 1 and 2`() {
        assertEquals(1, CommuteAutoPlayConfig(repeatPerCard = 0).safeRepeatPerCard)
        assertEquals(1, CommuteAutoPlayConfig(repeatPerCard = 1).safeRepeatPerCard)
        assertEquals(2, CommuteAutoPlayConfig(repeatPerCard = 2).safeRepeatPerCard)
        assertEquals(2, CommuteAutoPlayConfig(repeatPerCard = 5).safeRepeatPerCard)
    }

    @Test
    fun `TopicAudioPackSummary computes coveredClips, missingClips, ratio, and completion flag`() {
        val partial = TopicAudioPackSummary(
            packId = ExpansionTopicPackIds.SRE_INCIDENT_SECURITY,
            assetFileName = "pack_01_sre_incident_security_115.json",
            cardCount = 115,
            totalClips = 230,
            bundledClips = 12,
            cachedGeminiClips = 103,
        )
        assertEquals(115, partial.coveredClips)
        assertEquals(115, partial.missingClips)
        assertEquals(0.5f, partial.coverageRatio, 0.001f)
        assertFalse(partial.isFullyCovered)

        val complete = partial.copy(bundledClips = 30, cachedGeminiClips = 200)
        assertEquals(230, complete.coveredClips)
        assertEquals(0, complete.missingClips)
        assertEquals(1f, complete.coverageRatio, 0.001f)
        assertTrue(complete.isFullyCovered)

        val empty = partial.copy(totalClips = 0, bundledClips = 0, cachedGeminiClips = 0)
        assertEquals(1f, empty.coverageRatio, 0.001f)
        assertFalse(empty.isFullyCovered)
    }
}
