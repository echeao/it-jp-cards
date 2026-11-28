package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CardJsonCodec
import com.example.data.CardStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("IT 日语随身卡", appName)
    }

    @Test
    fun `parse standard cards object and fallback single object and malformed quiz`() {
        val singleObjectPayload = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"category\":\"仕様書読解\",\"target_term\":\"〜に限り\",\"kana_reading\":\"にかぎり\",\"meaning_cn\":\"仅限于…\",\"example_sentence\":\"管理者権限を持つユーザーに限り実行可能。\",\"example_kana\":\"かんりしゃけんげんをもつゆーざーにかぎりじっこうかのう。\",\"example_translation\":\"仅限拥有管理员权限的用户可执行。\",\"logic_breakdown\":\"强限定条件，边界外一律拒绝。\",\"quiz\":{\"question\":\"以下哪项正确？\",\"options\":[\"仅限满足条件者\"],\"correct_index\":9,\"explanation\":\"表示严格限定范围。\"}}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val cards = CardJsonCodec.parseGeminiResponseBody(singleObjectPayload, "仕様書読解")
        assertEquals(1, cards.size)
        val card = cards.first()
        assertEquals("〜に限り", card.targetTerm)
        assertEquals(3, card.quiz.options.size)
        assertTrue(card.quiz.correctIndex in 0..2)
    }

    @Test
    fun `export and merge import deduplicates by term and preserves timestamps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = CardStorage(context)

        val initialJson = """
            [
              {
                "id": "card-1",
                "created_date": "2026-11-26",
                "created_at_millis": 1000,
                "category": "障害報告",
                "target_term": "切り分け",
                "kana_reading": "きりわけ",
                "meaning_cn": "故障定位/隔离排查",
                "example_sentence": "原因の切り分けを進めています。",
                "example_kana": "げんいんのきりわけをすすめています。",
                "example_translation": "正在推进故障原因定位。",
                "logic_breakdown": "常用于区分前端、后端或基础设施问题归属。",
                "quiz": {
                  "question": "切り分け 的含义是？",
                  "options": ["故障隔离定位", "代码回滚", "数据库迁移"],
                  "correct_index": 0,
                  "explanation": "切り分け 指逐步缩小并定位问题范围。"
                },
                "is_mastered": true
              }
            ]
        """.trimIndent()

        val existing = CardJsonCodec.decodeStoredCards(initialJson)
        val importPayload = """
            {
              "cards": [
                {
                  "id": "card-dup",
                  "created_date": "2026-11-27",
                  "created_at_millis": 2000,
                  "category": "障害報告",
                  "target_term": "切り分け",
                  "kana_reading": "きりわけ",
                  "meaning_cn": "重复词条",
                  "example_sentence": "テスト",
                  "example_kana": "てすと",
                  "example_translation": "测试",
                  "logic_breakdown": "测试",
                  "quiz": { "question": "Q", "options": ["A", "B", "C"], "correct_index": 0, "explanation": "E" }
                },
                {
                  "id": "card-2",
                  "created_date": "2026-11-27",
                  "created_at_millis": 3000,
                  "category": "Teams 確認",
                  "target_term": "認識合わせ",
                  "kana_reading": "にんしきあわせ",
                  "meaning_cn": "对齐认知/统一理解",
                  "example_sentence": "仕様について認識合わせをさせてください。",
                  "example_kana": "しようについてにんしきあわせをさせてください。",
                  "example_translation": "关于规格，请允许我们对齐一下理解。",
                  "logic_breakdown": "比确认更强调双方消除理解偏差。",
                  "quiz": { "question": "Q", "options": ["对齐认知", "发布上线", "关闭工单"], "correct_index": 0, "explanation": "E" }
                }
              ]
            }
        """.trimIndent()

        val (merged, summary) = storage.mergeImportedJson(existing, importPayload)
        assertEquals(1, summary.addedCount)
        assertEquals(1, summary.skippedCount)
        assertEquals(2, summary.totalAfterImport)
        assertEquals("card-2", merged[0].id)
        assertEquals("card-1", merged[1].id)
        assertEquals(1000L, merged[1].createdAtMillis)
    }

    @Test
    fun `encode and decode preserves favorite status and defaults legacy json to false`() {
        val legacyJson = """
            [
              {
                "id": "legacy-1",
                "created_date": "2026-11-26",
                "created_at_millis": 1000,
                "category": "仕様書読解",
                "target_term": "〜に限り",
                "kana_reading": "にかぎり",
                "meaning_cn": "仅限于…",
                "example_sentence": "管理者に限り実行可能。",
                "example_kana": "かんりしゃにかぎりじっこうかのう。",
                "example_translation": "仅限管理员可执行。",
                "logic_breakdown": "强限定条件。",
                "quiz": {
                  "question": "含义？",
                  "options": ["仅限于", "包含", "排除"],
                  "correct_index": 0,
                  "explanation": "表示限定。"
                },
                "is_mastered": false
              }
            ]
        """.trimIndent()

        val decodedLegacy = CardJsonCodec.decodeStoredCards(legacyJson)
        assertEquals(1, decodedLegacy.size)
        assertEquals(false, decodedLegacy.first().isFavorite)

        val starred = decodedLegacy.first().copy(isFavorite = true)
        val encoded = CardJsonCodec.encodeCardsToJson(listOf(starred))
        val redecoded = CardJsonCodec.decodeStoredCards(encoded)
        assertEquals(1, redecoded.size)
        assertTrue(redecoded.first().isFavorite)
    }
}
