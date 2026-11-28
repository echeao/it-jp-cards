package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.OfflineCardRepository
import com.example.model.CardQuiz
import com.example.model.DeckOrigin
import com.example.model.StudyCard
import com.example.model.StudyScenario
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 离线词库引擎（OfflineCardRepository）核心回归测试：
 * 覆盖三层抽卡优先级、场景筛选、自建库导入/移除与缓存一致性，以及全库目录聚合去重。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineCardRepositoryTest {

    private lateinit var context: Context
    private lateinit var repository: OfflineCardRepository

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        repository = OfflineCardRepository(context)
        repository.clearPrefetchQueue()
        repository.clearCustomOfflineDeck()
    }

    @Test
    fun `drawOfflineCards prioritizes prefetch then custom then builtin and respects scenario`() = runTest {
        val prefetchCard = sampleCard(
            id = "pf-1",
            term = "テスト専用排他制御XYZ",
            category = "仕様書読解",
        )
        repository.savePrefetchQueue(listOf(prefetchCard))

        val customJson = """
            {
              "cards": [
                {
                  "id": "custom-1",
                  "category": "仕様書読解",
                  "target_term": "テスト専用冪等性XYZ",
                  "kana_reading": "べきとうせい",
                  "meaning_cn": "测试自定义幂等性",
                  "example_sentence": "再実行時のテスト専用冪等性XYZを担保する。",
                  "example_kana": "さいじっこうじのべきとうせいをたんぽする。",
                  "example_translation": "保证重试时的幂等性。",
                  "logic_breakdown": "同一请求多次执行结果一致。",
                  "quiz": {
                    "question": "テスト専用冪等性XYZ 的含义？",
                    "options": ["多次执行结果一致", "并发加速", "自动回滚"],
                    "correct_index": 0,
                    "explanation": "重复执行不会产生额外副作用。"
                  }
                }
              ]
            }
        """.trimIndent()
        val importSummary = repository.importCustomOfflineDeck(customJson)
        assertEquals(1, importSummary.addedCount)

        val result = repository.drawOfflineCards(
            scenario = StudyScenario.SPEC_READING,
            batchCount = 3,
            existingCards = emptyList(),
            currentQueue = repository.loadPrefetchQueue(),
            todayDate = "2026-11-28",
        )

        assertEquals(3, result.cards.size)
        assertEquals(1, result.fromPrefetchCount)
        assertEquals(1, result.fromCustomDeckCount)
        assertEquals(1, result.fromBuiltInCount)
        assertEquals("テスト専用排他制御XYZ", result.cards[0].targetTerm)
        assertEquals("テスト専用冪等性XYZ", result.cards[1].targetTerm)
        assertTrue(result.remainingPrefetchQueue.isEmpty())
    }

    @Test
    fun `custom deck import deduplicates builtin terms and supports remove and clear`() = runTest {
        val builtIn = repository.loadBuiltInDeck()
        assertTrue("内置词库应非空", builtIn.isNotEmpty())
        val existingBuiltInTerm = builtIn.first().targetTerm

        val payload = """
            [
              {
                "target_term": "$existingBuiltInTerm",
                "kana_reading": "てすと",
                "meaning_cn": "重复测试",
                "example_sentence": "例句",
                "example_kana": "れいく",
                "example_translation": "翻译",
                "logic_breakdown": "解析",
                "quiz": { "question": "Q", "options": ["A", "B", "C"], "correct_index": 0, "explanation": "E" }
              },
              {
                "target_term": "独自拡張用語XYZ",
                "kana_reading": "どくじかくちょうようご",
                "meaning_cn": "自定义扩展词条",
                "example_sentence": "独自拡張用語XYZ を確認する。",
                "example_kana": "どくじかくちょうようごをかくにんする。",
                "example_translation": "确认自定义扩展词条。",
                "logic_breakdown": "仅用于测试导入去重与删除。",
                "quiz": { "question": "Q", "options": ["扩展词条", "B", "C"], "correct_index": 0, "explanation": "E" }
              }
            ]
        """.trimIndent()

        val summary = repository.importCustomOfflineDeck(payload)
        assertEquals(1, summary.addedCount)
        assertEquals(1, summary.skippedCount)
        assertEquals(1, repository.loadCustomOfflineDeck().size)

        val key = OfflineCardRepository.normalizeTermKey("独自拡張用語XYZ")
        assertTrue(repository.removeCardFromCustomDeck(key))
        assertFalse(repository.removeCardFromCustomDeck(key))
        assertEquals(0, repository.loadCustomOfflineDeck().size)

        repository.clearCustomOfflineDeck()
        assertEquals(0, repository.loadCustomOfflineDeck().size)
    }

    @Test
    fun `buildUnifiedCatalog merges learned state and deduplicates across sources`() = runTest {
        val customJson = """
            [
              {
                "target_term": "  サーキットブレーカー  ",
                "kana_reading": "さーきっとぶれーかー",
                "meaning_cn": "熔断器",
                "example_sentence": "障害時にサーキットブレーカーが作動した。",
                "example_kana": "しょうがいじにさーきっとぶれーかーがさどうした。",
                "example_translation": "故障时熔断器触发了。",
                "logic_breakdown": "防止级联雪崩。",
                "quiz": { "question": "Q", "options": ["熔断器", "B", "C"], "correct_index": 0, "explanation": "E" }
              }
            ]
        """.trimIndent()
        repository.importCustomOfflineDeck(customJson)

        val learned = listOf(
            sampleCard(
                id = "learned-1",
                term = "サーキットブレーカー",
                category = "障害報告",
                isMastered = true,
                isFavorite = true,
            ),
            sampleCard(
                id = "learned-2",
                term = "オリジナル社内用語ABC",
                category = "Teams 仕様確認",
                isMastered = false,
                isFavorite = false,
            ),
        )

        val catalog = repository.buildUnifiedCatalog(learned)
        val customMatches = catalog.filter {
            it.normalizedKey == OfflineCardRepository.normalizeTermKey("サーキットブレーカー")
        }
        assertEquals(1, customMatches.size)
        assertEquals(DeckOrigin.CUSTOM, customMatches.first().origin)
        assertTrue(customMatches.first().isLearned)
        assertTrue(customMatches.first().isMastered)
        assertTrue(customMatches.first().isFavorite)

        val personalEntry = catalog.firstOrNull {
            it.normalizedKey == OfflineCardRepository.normalizeTermKey("オリジナル社内用語ABC")
        }
        assertEquals(DeckOrigin.PERSONAL, personalEntry?.origin)
        assertEquals("learned-2", personalEntry?.learnedCardId)
    }

    private fun sampleCard(
        id: String,
        term: String,
        category: String,
        isMastered: Boolean = false,
        isFavorite: Boolean = false,
    ): StudyCard = StudyCard(
        id = id,
        createdDate = "2026-11-28",
        createdAtMillis = 1_700_000_000_000L,
        category = category,
        targetTerm = term,
        kanaReading = "かな",
        meaningCn = "中文释义",
        exampleSentence = "${term}の例句。",
        exampleKana = "れいく。",
        exampleTranslation = "例句翻译。",
        logicBreakdown = "逻辑剖析。",
        quiz = CardQuiz(
            question = "问题？",
            options = listOf("选项A", "选项B", "选项C"),
            correctIndex = 0,
            explanation = "解析",
        ),
        isMastered = isMastered,
        isFavorite = isFavorite,
    )
}
