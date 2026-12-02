package com.example.data

import com.example.model.CardQuiz
import com.example.model.ResolvedAppLanguage
import com.example.model.StudyCard
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Pure org.json codec with defensive fallback parsing for both local JSON persistence
 * and Gemini structured outputs.
 */
object CardJsonCodec {

    private const val BACKUP_SCHEMA_VERSION = 1

    /** 预编译连续空白字符正则，避免高频归一化时重复编译。 */
    private val WHITESPACE_REGEX = Regex("\\s+")

    /**
     * 统一归一化日语词条文本（去除首尾空白、折叠内部连续空白并转小写），
     * 供主卡片库、离线词库去重及全库目录检索共同使用。
     *
     * @param term 原始词条文本
     * @return 归一化后的词条主键
     */
    fun normalizeTermKey(term: String): String =
        term.trim().replace(WHITESPACE_REGEX, " ").lowercase()

    fun todayDateString(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
    }

    fun encodeCardsToJson(cards: List<StudyCard>, prettyIndent: Int = 2): String {
        val root = JSONObject()
        root.put("version", BACKUP_SCHEMA_VERSION)
        root.put("exported_at", System.currentTimeMillis())
        val array = JSONArray()
        for (card in cards) {
            array.put(cardToJsonObject(card))
        }
        root.put("cards", array)
        return root.toString(prettyIndent)
    }

    fun decodeStoredCards(rawJson: String): List<StudyCard> {
        val cleaned = stripMarkdownFences(rawJson)
        if (cleaned.isBlank()) return emptyList()
        val parsed = JSONTokener(cleaned).nextValue()
        val rawObjects = extractCardObjects(parsed)
        val now = System.currentTimeMillis()
        val fallbackDate = todayDateString(now)
        return rawObjects.mapIndexedNotNull { index, obj ->
            parseCardObject(
                obj = obj,
                defaultDate = fallbackDate,
                defaultCreatedAt = now - index,
                defaultCategory = "IT 日语",
            )
        }
    }

    /**
     * Parses the outer Gemini REST generateContent response body and extracts validated StudyCards.
     * Supports standard `{ "cards": [...] }`, raw array `[...]`, and single-card object `{...}` payloads.
     */
    fun parseGeminiResponseBody(
        responseBody: String,
        defaultCategory: String,
        nowMillis: Long = System.currentTimeMillis(),
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): List<StudyCard> {
        val isJa = language == ResolvedAppLanguage.JA
        val outer = JSONObject(responseBody)
        val candidates = outer.optJSONArray("candidates")
            ?: throw IllegalStateException(
                if (isJa) "モデルから有効な候補が返されませんでした（candidates が空）"
                else "模型未返回有效候选内容（candidates 为空）",
            )
        if (candidates.length() == 0) {
            val blockReason = outer.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            val detail = if (blockReason.isNotBlank()) {
                if (isJa) "（理由：$blockReason）" else "（原因：$blockReason）"
            } else {
                ""
            }
            throw IllegalStateException(
                if (isJa) "カードが生成されませんでした$detail" else "模型未生成任何卡片内容$detail",
            )
        }

        val firstCandidate = candidates.optJSONObject(0)
            ?: throw IllegalStateException(
                if (isJa) "候補レスポンス形式が不正です" else "候选响应格式异常",
            )
        val finishReason = firstCandidate.optString("finishReason").trim()
        val maxTokensMessage = if (isJa) {
            "出力が上限に達し JSON が途中で切れました（MAX_TOKENS）。1回の生成枚数を減らすか、出力上限の高いモデルへ切り替えて再試行してください"
        } else {
            "本次输出过长导致 JSON 被截断（MAX_TOKENS），请调低单次生成张数或切换更高输出上限的模型后重试"
        }
        val content = firstCandidate.optJSONObject("content")
        val parts = content?.optJSONArray("parts")
            ?: run {
                if (finishReason.equals("MAX_TOKENS", ignoreCase = true)) {
                    throw IllegalStateException(maxTokensMessage)
                }
                throw IllegalStateException(
                    if (isJa) "モデル応答にテキストが含まれていません（parts が空）"
                    else "模型响应缺少文本内容（parts 为空）",
                )
            }

        val textBuilder = StringBuilder()
        for (i in 0 until parts.length()) {
            val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
            if (partText.isNotBlank()) {
                if (textBuilder.isNotEmpty()) textBuilder.append('\n')
                textBuilder.append(partText)
            }
        }

        val rawModelText = stripMarkdownFences(textBuilder.toString())
        if (rawModelText.isBlank()) {
            if (finishReason.equals("MAX_TOKENS", ignoreCase = true)) {
                throw IllegalStateException(maxTokensMessage)
            }
            throw IllegalStateException(
                if (isJa) "モデルから空のテキストが返されました。再試行してください"
                else "模型返回文本为空，请稍后重试",
            )
        }

        val parsedPayload = runCatching { JSONTokener(rawModelText).nextValue() }
            .getOrElse {
                val recovered = extractFirstJsonBlock(rawModelText)
                if (recovered != null) {
                    runCatching { JSONTokener(recovered).nextValue() }.getOrElse { innerErr ->
                        if (finishReason.equals("MAX_TOKENS", ignoreCase = true)) {
                            throw IllegalStateException(maxTokensMessage)
                        }
                        throw IllegalStateException(
                            if (isJa) "有効な JSON 形式ではありません：${innerErr.message}"
                            else "返回内容不是有效 JSON：${innerErr.message}",
                        )
                    }
                } else {
                    if (finishReason.equals("MAX_TOKENS", ignoreCase = true)) {
                        throw IllegalStateException(maxTokensMessage)
                    }
                    throw IllegalStateException(
                        if (isJa) "有効な JSON 形式ではありません：${it.message}"
                        else "返回内容不是有效 JSON：${it.message}",
                    )
                }
            }

        val cardObjects = extractCardObjects(parsedPayload)
        if (cardObjects.isEmpty()) {
            throw IllegalStateException(
                if (isJa) "返された JSON から有効なカードを解析できませんでした"
                else "未能从返回 JSON 中解析出任何有效卡片",
            )
        }

        val today = todayDateString(nowMillis)
        val result = cardObjects.mapIndexedNotNull { idx, obj ->
            parseCardObject(
                obj = obj,
                defaultDate = today,
                defaultCreatedAt = nowMillis + (cardObjects.size - idx),
                defaultCategory = defaultCategory,
            )
        }
        if (result.isEmpty()) {
            throw IllegalStateException(
                if (isJa) "解析したカードに主要語彙が不足しています。再試行してください"
                else "解析出的卡片缺少核心词条，请重试",
            )
        }
        return result
    }

    private fun extractCardObjects(parsed: Any?): List<JSONObject> {
        return when (parsed) {
            is JSONArray -> {
                buildList {
                    for (i in 0 until parsed.length()) {
                        parsed.optJSONObject(i)?.let { add(it) }
                    }
                }
            }
            is JSONObject -> {
                val cardsArray = parsed.optJSONArray("cards")
                    ?: parsed.optJSONArray("items")
                    ?: parsed.optJSONArray("data")
                if (cardsArray != null) {
                    buildList {
                        for (i in 0 until cardsArray.length()) {
                            cardsArray.optJSONObject(i)?.let { add(it) }
                        }
                    }
                } else if (parsed.has("target_term") || parsed.has("targetTerm") || parsed.has("term")) {
                    listOf(parsed)
                } else {
                    emptyList()
                }
            }
            else -> emptyList()
        }
    }

    internal fun parseCardObject(
        obj: JSONObject,
        defaultDate: String,
        defaultCreatedAt: Long,
        defaultCategory: String,
    ): StudyCard? {
        val targetTerm = obj.firstNonBlank("target_term", "targetTerm", "term")
        if (targetTerm.isBlank()) return null

        val category = obj.firstNonBlank("category", "scene").ifBlank { defaultCategory }
        val kanaReading = obj.firstNonBlank("kana_reading", "kanaReading", "kana")
        val meaningCn = obj.firstNonBlank("meaning_cn", "meaningCn", "meaning").ifBlank { "（未提供释义）" }
        val exampleSentence = obj.firstNonBlank("example_sentence", "exampleSentence", "example")
        val exampleKana = obj.firstNonBlank("example_kana", "exampleKana")
        val exampleTranslation = obj.firstNonBlank("example_translation", "exampleTranslation")
        val logicBreakdown = obj.firstNonBlank("logic_breakdown", "logicBreakdown", "notes")
            .ifBlank { "结合上下文关注边界条件与日语敬体/动词自他区分。" }

        val quiz = parseQuiz(obj.optJSONObject("quiz"), targetTerm, meaningCn)
        val id = obj.firstNonBlank("id").ifBlank { UUID.randomUUID().toString() }
        val createdDate = obj.firstNonBlank("created_date", "createdDate").ifBlank { defaultDate }
        val createdAt = obj.optLong("created_at_millis", obj.optLong("createdAtMillis", 0L))
            .takeIf { it > 0L } ?: defaultCreatedAt
        val isMastered = obj.optBoolean("is_mastered", obj.optBoolean("isMastered", false))
        val isFavorite = obj.optBoolean("is_favorite", obj.optBoolean("isFavorite", false))
        val reviewCount = obj.optInt("review_count", obj.optInt("reviewCount", 0)).coerceAtLeast(0)
        val wrongCount = obj.optInt("wrong_count", obj.optInt("wrongCount", 0)).coerceAtLeast(0)
        val nextReviewDate = obj.firstNonBlank("next_review_date", "nextReviewDate")
        val lastReviewedDate = obj.firstNonBlank("last_reviewed_date", "lastReviewedDate")
        val personalNote = obj.firstNonBlank("personal_note", "personalNote")
        val updatedAtMillis = obj.optLong("updated_at_millis", obj.optLong("updatedAtMillis", 0L))
            .coerceAtLeast(0L)

        return StudyCard(
            id = id,
            createdDate = createdDate,
            createdAtMillis = createdAt,
            category = category,
            targetTerm = targetTerm,
            kanaReading = kanaReading,
            meaningCn = meaningCn,
            exampleSentence = exampleSentence,
            exampleKana = exampleKana,
            exampleTranslation = exampleTranslation,
            logicBreakdown = logicBreakdown,
            quiz = quiz,
            isMastered = isMastered,
            isFavorite = isFavorite,
            reviewCount = reviewCount,
            wrongCount = wrongCount,
            nextReviewDate = nextReviewDate,
            lastReviewedDate = lastReviewedDate,
            personalNote = personalNote,
            updatedAtMillis = updatedAtMillis,
        )
    }

    internal fun parseQuiz(quizObj: JSONObject?, targetTerm: String, meaningCn: String): CardQuiz {
        if (quizObj == null) {
            return fallbackQuiz(targetTerm, meaningCn)
        }

        val question = quizObj.firstNonBlank("question", "prompt")
            .ifBlank { "以下哪项最准确地对应「$targetTerm」在 IT 现场的含义？" }

        val parsedOptions = mutableListOf<String>()
        val rawOptions = quizObj.opt("options")
        when (rawOptions) {
            is JSONArray -> {
                for (i in 0 until rawOptions.length()) {
                    val value = rawOptions.optString(i).trim()
                    if (value.isNotEmpty()) parsedOptions.add(value)
                }
            }
            is String -> {
                rawOptions.split("\n", "|", "；", ";")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { parsedOptions.add(it) }
            }
            is JSONObject -> {
                val keys = rawOptions.keys()
                while (keys.hasNext()) {
                    val v = rawOptions.optString(keys.next()).trim()
                    if (v.isNotEmpty()) parsedOptions.add(v)
                }
            }
        }

        val normalizedOptions = when {
            parsedOptions.size >= 3 -> parsedOptions.take(3)
            parsedOptions.isNotEmpty() -> {
                val padded = parsedOptions.toMutableList()
                val fillers = listOf(meaningCn, "仅用于非技术口语寒暄，不适用于技术文档", "与上述规格含义相反")
                for (filler in fillers) {
                    if (padded.size >= 3) break
                    if (filler.isNotBlank() && filler !in padded) {
                        padded.add(filler)
                    }
                }
                while (padded.size < 3) {
                    padded.add("干扰选项 ${padded.size + 1}")
                }
                padded
            }
            else -> listOf(
                meaningCn,
                "仅用于口头寒暄，与技术规格无关",
                "表示相反的业务逻辑处理",
            )
        }

        val rawCorrectIndex = when {
            quizObj.has("correct_index") -> quizObj.optInt("correct_index", 0)
            quizObj.has("correctIndex") -> quizObj.optInt("correctIndex", 0)
            else -> 0
        }
        val safeCorrectIndex = rawCorrectIndex.coerceIn(0, normalizedOptions.lastIndex)

        val explanation = quizObj.firstNonBlank("explanation", "reason")
            .ifBlank { "正确答案是「${normalizedOptions[safeCorrectIndex]}」。" }

        return CardQuiz(
            question = question,
            options = normalizedOptions,
            correctIndex = safeCorrectIndex,
            explanation = explanation,
        )
    }

    private fun fallbackQuiz(targetTerm: String, meaningCn: String): CardQuiz {
        return CardQuiz(
            question = "「$targetTerm」在日语 IT 现场最准确的含义是？",
            options = listOf(
                meaningCn,
                "仅表示界面视觉样式调整",
                "表示完全跳过该处理步骤",
            ),
            correctIndex = 0,
            explanation = "「$targetTerm」的核心含义为：$meaningCn。",
        )
    }

    internal fun cardToJsonObject(card: StudyCard): JSONObject {
        val quizObj = JSONObject().apply {
            put("question", card.quiz.question)
            put("options", JSONArray(card.quiz.options))
            put("correct_index", card.quiz.correctIndex)
            put("explanation", card.quiz.explanation)
        }
        return JSONObject().apply {
            put("id", card.id)
            put("created_date", card.createdDate)
            put("created_at_millis", card.createdAtMillis)
            put("category", card.category)
            put("target_term", card.targetTerm)
            put("kana_reading", card.kanaReading)
            put("meaning_cn", card.meaningCn)
            put("example_sentence", card.exampleSentence)
            put("example_kana", card.exampleKana)
            put("example_translation", card.exampleTranslation)
            put("logic_breakdown", card.logicBreakdown)
            put("quiz", quizObj)
            put("is_mastered", card.isMastered)
            put("is_favorite", card.isFavorite)
            put("review_count", card.reviewCount)
            put("wrong_count", card.wrongCount)
            if (card.nextReviewDate.isNotBlank()) put("next_review_date", card.nextReviewDate)
            if (card.lastReviewedDate.isNotBlank()) put("last_reviewed_date", card.lastReviewedDate)
            if (card.personalNote.isNotBlank()) put("personal_note", card.personalNote)
            if (card.updatedAtMillis > 0L) put("updated_at_millis", card.updatedAtMillis)
        }
    }

    private fun JSONObject.firstNonBlank(vararg keys: String): String {
        for (key in keys) {
            if (has(key) && !isNull(key)) {
                val value = optString(key).trim()
                if (value.isNotEmpty() && value != "null") return value
            }
        }
        return ""
    }

    private fun stripMarkdownFences(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```")) {
            val firstNewline = text.indexOf('\n')
            if (firstNewline != -1) {
                text = text.substring(firstNewline + 1)
            }
            if (text.endsWith("```")) {
                text = text.substring(0, text.length - 3)
            }
        }
        return text.trim()
    }

    private fun extractFirstJsonBlock(raw: String): String? {
        val objStart = raw.indexOf('{')
        val arrStart = raw.indexOf('[')
        val start = when {
            objStart == -1 -> arrStart
            arrStart == -1 -> objStart
            else -> minOf(objStart, arrStart)
        }
        if (start == -1) return null
        val closingChar = if (raw[start] == '{') '}' else ']'
        val end = raw.lastIndexOf(closingChar)
        if (end <= start) return null
        return raw.substring(start, end + 1)
    }
}
