package com.example

import com.example.data.CardJsonCodec
import com.example.data.SampleTestDataProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 纯 JVM 单元测试（不依赖 Robolectric 下载或 Android org.json stub）：
 * 解析全部内置词库（主库与 assets/decks 目录下全部 JSON），
 * 校验 1,000 张唯一性、四大场景均衡度、与示例词库零碰撞、假名纯度与自测选项均衡性。
 */
class BuiltInDeckIntegrityUnitTest {

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("无法定位 assets 目录，当前工作目录：${File(".").absolutePath}")
    }

    @Suppress("UNCHECKED_CAST")
    private fun loadAllRawBuiltInCards(): List<Pair<String, Map<String, Any?>>> {
        val assetsDir = resolveAssetsDir()
        val files = buildList {
            val baseFile = File(assetsDir, "offline_it_jp_deck.json")
            assertTrue("缺少基础内置词库文件: ${baseFile.path}", baseFile.isFile)
            add(baseFile)
            val decksDir = File(assetsDir, "decks")
            assertTrue("缺少模块词库目录: ${decksDir.path}", decksDir.isDirectory)
            decksDir.listFiles { file -> file.isFile && file.name.endsWith(".json", ignoreCase = true) }
                .orEmpty()
                .sortedBy { it.name }
                .forEach { add(it) }
        }

        val merged = mutableListOf<Pair<String, Map<String, Any?>>>()
        files.forEach { file ->
            val parsed = MinimalJsonParser(file.readText(Charsets.UTF_8)).parse()
            val rawCards = when (parsed) {
                is List<*> -> parsed
                is Map<*, *> -> parsed["cards"] as? List<*>
                    ?: error("词库文件缺少 cards 数组: ${file.name}")
                else -> error("不支持的词库根节点类型: ${file.name}")
            }
            assertTrue("词库文件卡片列表为空: ${file.name}", rawCards.isNotEmpty())
            rawCards.forEach { entry ->
                val map = entry as? Map<String, Any?>
                    ?: error("卡片条目非 JSON 对象: ${file.name}")
                merged.add(file.name to map)
            }
        }
        return merged
    }

    @Suppress("UNCHECKED_CAST")
    @Test
    fun `all builtin deck json files contain exact 1000 unique balanced valid cards`() {
        val loaded = loadAllRawBuiltInCards()
        assertEquals("内置词库原始总张数应精确为 1000", 1000, loaded.size)

        val seenKeys = mutableMapOf<String, String>()
        val cjkKanjiRegex = Regex("[\\u4E00-\\u9FFF]")

        val sampleKeys = SampleTestDataProvider.buildSampleCards()
            .map { CardJsonCodec.normalizeTermKey(it.targetTerm) }
            .toSet()

        val legacyFiles = setOf(
            "offline_it_jp_deck.json",
            "core_it_jp_expansion_40.json",
            "it_jp_master_expansion_489.json",
        )

        val categoryCounts = mutableMapOf<String, Int>()
        val quizDist = mutableMapOf<Int, Int>()

        loaded.forEach { (fileName, card) ->
            val targetTerm = (card["target_term"] as? String).orEmpty().trim()
            val kanaReading = (card["kana_reading"] as? String).orEmpty().trim()
            val meaningCn = (card["meaning_cn"] as? String).orEmpty().trim()
            val category = (card["category"] as? String).orEmpty().trim()
            val exampleSentence = (card["example_sentence"] as? String).orEmpty().trim()
            val exampleKana = (card["example_kana"] as? String).orEmpty().trim()
            val exampleTranslation = (card["example_translation"] as? String).orEmpty().trim()
            val logicBreakdown = (card["logic_breakdown"] as? String).orEmpty().trim()
            val quiz = card["quiz"] as? Map<String, Any?>
                ?: error("缺少 quiz 字段: $targetTerm ($fileName)")
            val question = (quiz["question"] as? String).orEmpty().trim()
            val options = (quiz["options"] as? List<*>)?.map { (it as? String).orEmpty().trim() }.orEmpty()
            val correctIndex = (quiz["correct_index"] as? Number)?.toInt() ?: -1
            val explanation = (quiz["explanation"] as? String).orEmpty().trim()

            val key = CardJsonCodec.normalizeTermKey(targetTerm)
            val previousFile = seenKeys.putIfAbsent(key, fileName)
            assertTrue("发现跨包重复词条 '$targetTerm' ($fileName vs $previousFile)", previousFile == null)

            if (fileName !in legacyFiles) {
                assertFalse("新增专题包词条不应与示例词库碰撞: $targetTerm ($fileName)", key in sampleKeys)
            }

            assertTrue("targetTerm 不能为空 ($fileName)", targetTerm.isNotBlank())
            assertTrue("kanaReading 不能为空: $targetTerm", kanaReading.isNotBlank())
            assertFalse("kanaReading 不应包含汉字: $targetTerm", cjkKanjiRegex.containsMatchIn(kanaReading))
            assertTrue("meaningCn 不能为空: $targetTerm", meaningCn.isNotBlank())
            assertTrue("exampleSentence 不能为空: $targetTerm", exampleSentence.isNotBlank())
            assertTrue("exampleKana 不能为空: $targetTerm", exampleKana.isNotBlank())
            assertFalse("exampleKana 不应包含汉字: $targetTerm", cjkKanjiRegex.containsMatchIn(exampleKana))
            assertTrue("exampleTranslation 不能为空: $targetTerm", exampleTranslation.isNotBlank())
            assertTrue("logicBreakdown 不能为空: $targetTerm", logicBreakdown.isNotBlank())
            assertTrue("question 不能为空: $targetTerm", question.isNotBlank())
            assertEquals("自测选项必须为 3 项: $targetTerm", 3, options.size)
            assertTrue("自测选项不得为空: $targetTerm", options.all { it.isNotBlank() })
            assertEquals("自测选项不得重复: $targetTerm", 3, options.distinct().size)
            assertTrue("correctIndex 必须在 0..2: $targetTerm", correctIndex in 0..2)
            assertTrue("explanation 不能为空: $targetTerm", explanation.isNotBlank())

            categoryCounts[category] = (categoryCounts[category] ?: 0) + 1
            quizDist[correctIndex] = (quizDist[correctIndex] ?: 0) + 1
        }

        val expectedCategories = mapOf(
            "仕様書読解" to 249,
            "コードコメント・設計書" to 259,
            "障害報告・原因分析" to 240,
            "Teams 仕様確認" to 252,
        )
        assertEquals("四大职场场景分布应精确匹配 1,000 词规划", expectedCategories, categoryCounts)

        (0..2).forEach { idx ->
            val count = quizDist[idx] ?: 0
            assertTrue("自测正确选项索引 $idx 分布过偏（实际 $count）", count >= 280)
        }
    }

    /** 零依赖纯 Kotlin RFC-8259 JSON 解析器，供无 Android stub 的纯 JVM 单测校验资产文件使用。 */
    private class MinimalJsonParser(private val text: String) {
        private var pos = 0

        fun parse(): Any? {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            if (pos != text.length) error("Unexpected trailing char at $pos")
            return value
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= text.length) error("Unexpected EOF")
            return when (text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek('}')) { pos++; return map }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                if (!peek(':')) error("Expected ':' at $pos")
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek('}') -> { pos++; return map }
                    else -> error("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek(']')) { pos++; return list }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek(']') -> { pos++; return list }
                    else -> error("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun parseString(): String {
            if (!peek('"')) error("Expected '\"' at $pos")
            pos++
            val sb = StringBuilder()
            while (pos < text.length) {
                val ch = text[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) error("Unterminated escape")
                        when (val esc = text[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = text.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> error("Invalid escape '\\$esc' at $pos")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek('-')) pos++
            while (pos < text.length && text[pos].isDigit()) pos++
            var isDouble = false
            if (peek('.')) {
                isDouble = true
                pos++
                while (pos < text.length && text[pos].isDigit()) pos++
            }
            if (peek('e') || peek('E')) {
                isDouble = true
                pos++
                if (peek('+') || peek('-')) pos++
                while (pos < text.length && text[pos].isDigit()) pos++
            }
            val raw = text.substring(start, pos)
            return if (isDouble) raw.toDouble() else raw.toLong()
        }

        private fun expect(literal: String) {
            if (!text.startsWith(literal, pos)) error("Expected '$literal' at $pos")
            pos += literal.length
        }

        private fun peek(c: Char): Boolean = pos < text.length && text[pos] == c

        private fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }
    }
}
