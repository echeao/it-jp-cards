package com.example

import com.example.data.SampleTestDataProvider
import com.example.ui.components.FuriganaSegment
import com.example.ui.components.FuriganaSegmentKind
import com.example.ui.components.JapaneseFuriganaAligner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FuriganaAlignerUnitTest {

    private fun kanjiReadings(segments: List<FuriganaSegment>): List<Pair<String, String?>> =
        segments.filter { it.kind == FuriganaSegmentKind.KANJI }.map { it.text to it.furigana }

    private fun assertNonKanjiAreBlank(segments: List<FuriganaSegment>) {
        segments.filter { it.kind != FuriganaSegmentKind.KANJI }.forEach { seg ->
            assertNull("非汉字片段不应出现振假名: $seg", seg.furigana)
        }
    }

    @Test
    fun `aligns okurigana and grammar prefix markers cleanly`() {
        val cut = JapaneseFuriganaAligner.align("切り分け", "きりわけ")
        assertEquals("切り分け", cut.joinToString("") { it.text })
        assertEquals(listOf("切" to "き", "分" to "わ"), kanjiReadings(cut))
        assertNonKanjiAreBlank(cut)

        val limited = JapaneseFuriganaAligner.align("〜に限り", "にかぎり")
        assertEquals("〜に限り", limited.joinToString("") { it.text })
        assertEquals(listOf("限" to "かぎ"), kanjiReadings(limited))
        assertNonKanjiAreBlank(limited)

        val range = JapaneseFuriganaAligner.align("〜以上 / 〜を超える", "いじょう / をこえる")
        assertEquals("〜以上 / 〜を超える", range.joinToString("") { it.text })
        assertEquals(listOf("以上" to "いじょう", "超" to "こ"), kanjiReadings(range))
        assertNonKanjiAreBlank(range)
    }

    @Test
    fun `aligns complex IT Japanese sentences with katakana, ASCII acronyms, and numbers`() {
        val s1 = JapaneseFuriganaAligner.align(
            "管理者権限を持つユーザーに限り、マスタデータの削除を許可する。",
            "かんりしゃけんげんをもつゆーざーにかぎり、ますたでーたのさくじょをきょかする。",
        )
        assertEquals(
            listOf(
                "管理者権限" to "かんりしゃけんげん",
                "持" to "も",
                "限" to "かぎ",
                "削除" to "さくじょ",
                "許可" to "きょか",
            ),
            kanjiReadings(s1),
        )
        assertNonKanjiAreBlank(s1)

        val s2 = JapaneseFuriganaAligner.align(
            "決済コールバックAPIは再送を考慮し、冪等性を担保する設計とする。",
            "けっさいこーるばっくえーぴーあいはさいそうをこうりょし、べきとうせいをたんぽするせっけいとする。",
        )
        assertEquals(
            listOf(
                "決済" to "けっさい",
                "再送" to "さいそう",
                "考慮" to "こうりょ",
                "冪等性" to "べきとうせい",
                "担保" to "たんぽ",
                "設計" to "せっけい",
            ),
            kanjiReadings(s2),
        )
        assertNonKanjiAreBlank(s2)

        val s3 = JapaneseFuriganaAligner.align(
            "障害対応で工数が逼迫しているため、PM間で急ぎアサイン調整を行っている。",
            "しょうがいたいおうでこうすうがひっぱくしているため、ぴーえむかんでいそぎあさいんちょうせいをおこなっている。",
        )
        assertEquals(
            listOf(
                "障害対応" to "しょうがいたいおう",
                "工数" to "こうすう",
                "逼迫" to "ひっぱく",
                "間" to "かん",
                "急" to "いそ",
                "調整" to "ちょうせい",
                "行" to "おこな",
            ),
            kanjiReadings(s3),
        )
        assertNonKanjiAreBlank(s3)

        val s4 = JapaneseFuriganaAligner.align(
            "入力文字数が100文字を超える場合はバリデーションエラーとする。",
            "にゅうりょくもじすうがひゃくもじをこえるばあいはばりでーしょんえらーとする。",
        )
        assertEquals(
            listOf(
                "入力文字数" to "にゅうりょくもじすう",
                "文字" to "もじ",
                "超" to "こ",
                "場合" to "ばあい",
            ),
            kanjiReadings(s4),
        )
        assertNonKanjiAreBlank(s4)

        // Duplicate hiragana particle inside kanji reading ('し' in 表示し再認証)
        val s5 = JapaneseFuriganaAligner.align(
            "アカウント削除に際して、確認ダイアログを表示し再認証を求める。",
            "あかうんとさくじょにさいして、かくにんだいあろぐをひょうじしさいにんしょうをもとめる。",
        )
        assertEquals(
            listOf(
                "削除" to "さくじょ",
                "際" to "さい",
                "確認" to "かくにん",
                "表示" to "ひょうじ",
                "再認証" to "さいにんしょう",
                "求" to "もと",
            ),
            kanjiReadings(s5),
        )
        assertNonKanjiAreBlank(s5)
    }

    @Test
    fun `leaves pure katakana and ASCII terms completely unannotated`() {
        val katakana = JapaneseFuriganaAligner.align("フィックス", "ふぃっくす")
        assertEquals("フィックス", katakana.joinToString("") { it.text })
        assertTrue(katakana.all { it.furigana == null })

        val ascii = JapaneseFuriganaAligner.align("API / DB", "えーぴーあい / でぃーびー")
        assertEquals("API / DB", ascii.joinToString("") { it.text })
        assertTrue(ascii.all { it.furigana == null })
    }

    @Test
    fun `gracefully falls back when kana is mismatched or empty`() {
        val emptyKana = JapaneseFuriganaAligner.align("排他制御", "")
        assertEquals("排他制御", emptyKana.joinToString("") { it.text })
        assertTrue(emptyKana.all { it.furigana == null })

        val corrupted = JapaneseFuriganaAligner.align(
            "管理者権限を持つユーザーに限り削除を許可する。",
            "まったくかんけいのないかな",
        )
        assertEquals("管理者権限を持つユーザーに限り削除を許可する。", corrupted.joinToString("") { it.text })
        assertTrue(corrupted.all { it.furigana == null })
    }

    @Test
    fun `aligns across all 1000 built-in cards and 16 sample cards with high accuracy`() {
        val sampleCards = SampleTestDataProvider.buildSampleCards()
        sampleCards.forEach { card ->
            val termSegs = JapaneseFuriganaAligner.align(card.targetTerm, card.kanaReading)
            assertEquals(card.targetTerm, termSegs.joinToString("") { it.text })
            assertNonKanjiAreBlank(termSegs)
            if (JapaneseFuriganaAligner.containsKanji(card.targetTerm)) {
                assertTrue(
                    "示例词条应成功对齐振假名: ${card.targetTerm} (${card.kanaReading})",
                    termSegs.any { !it.furigana.isNullOrEmpty() },
                )
            }

            val exSegs = JapaneseFuriganaAligner.align(card.exampleSentence, card.exampleKana)
            assertEquals(card.exampleSentence, exSegs.joinToString("") { it.text })
            assertNonKanjiAreBlank(exSegs)
            if (JapaneseFuriganaAligner.containsKanji(card.exampleSentence)) {
                assertTrue(
                    "示例例句应成功对齐振假名: ${card.exampleSentence}",
                    exSegs.any { !it.furigana.isNullOrEmpty() },
                )
            }
        }

        // Sweep all 1,000 built-in JSON cards
        val assetsDir = listOf(File("src/main/assets"), File("app/src/main/assets"))
            .first { it.isDirectory }
        val jsonFiles = buildList {
            add(File(assetsDir, "offline_it_jp_deck.json"))
            File(assetsDir, "decks")
                .listFiles { f -> f.isFile && f.name.endsWith(".json") }
                .orEmpty()
                .sortedBy { it.name }
                .forEach { add(it) }
        }

        val termPattern = Regex("\"target_term\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        val kanaPattern = Regex("\"kana_reading\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        val exPattern = Regex("\"example_sentence\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        val exKanaPattern = Regex("\"example_kana\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")

        var kanjiTermTotal = 0
        var kanjiTermAligned = 0
        var kanjiExTotal = 0
        var kanjiExAligned = 0
        val failedSamples = mutableListOf<String>()

        jsonFiles.forEach { file ->
            val raw = file.readText(Charsets.UTF_8)
            val terms = termPattern.findAll(raw).map { unescapeJson(it.groupValues[1]) }.toList()
            val kanas = kanaPattern.findAll(raw).map { unescapeJson(it.groupValues[1]) }.toList()
            val exs = exPattern.findAll(raw).map { unescapeJson(it.groupValues[1]) }.toList()
            val exKanas = exKanaPattern.findAll(raw).map { unescapeJson(it.groupValues[1]) }.toList()
            assertEquals(terms.size, kanas.size)
            assertEquals(exs.size, exKanas.size)

            for (i in terms.indices) {
                val segs = JapaneseFuriganaAligner.align(terms[i], kanas[i])
                assertEquals(terms[i], segs.joinToString("") { it.text })
                assertNonKanjiAreBlank(segs)
                if (JapaneseFuriganaAligner.containsKanji(terms[i])) {
                    kanjiTermTotal++
                    if (segs.any { !it.furigana.isNullOrEmpty() }) {
                        kanjiTermAligned++
                    } else if (failedSamples.size < 10) {
                        failedSamples += "TERM: ${terms[i]} | ${kanas[i]}"
                    }
                }
            }

            for (i in exs.indices) {
                val segs = JapaneseFuriganaAligner.align(exs[i], exKanas[i])
                assertEquals(exs[i], segs.joinToString("") { it.text })
                assertNonKanjiAreBlank(segs)
                if (JapaneseFuriganaAligner.containsKanji(exs[i])) {
                    kanjiExTotal++
                    if (segs.any { !it.furigana.isNullOrEmpty() }) {
                        kanjiExAligned++
                    } else if (failedSamples.size < 10) {
                        failedSamples += "EX: ${exs[i]} | ${exKanas[i]}"
                    }
                }
            }
        }

        assertTrue("应扫描到足够数量的内置含汉字词条", kanjiTermTotal > 600)
        assertTrue("应扫描到足够数量的内置含汉字例句", kanjiExTotal > 900)
        val termRate = kanjiTermAligned.toDouble() / kanjiTermTotal
        val exRate = kanjiExAligned.toDouble() / kanjiExTotal
        assertTrue(
            "内置词条振假名对齐率过低: $kanjiTermAligned/$kanjiTermTotal (${"%.1f".format(termRate * 100)}%) samples=$failedSamples",
            termRate >= 0.98,
        )
        assertTrue(
            "内置例句振假名对齐率过低: $kanjiExAligned/$kanjiExTotal (${"%.1f".format(exRate * 100)}%) samples=$failedSamples",
            exRate >= 0.96,
        )
    }

    private fun unescapeJson(s: String): String =
        s.replace("\\\"", "\"").replace("\\\\", "\\").replace("\\/", "/")
}
