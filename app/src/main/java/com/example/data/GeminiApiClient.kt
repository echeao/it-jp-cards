package com.example.data

import android.net.Uri
import com.example.model.DailySummaryResult
import com.example.model.StudyCard
import com.example.model.StudyScenario
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

class GeminiApiClient {

    suspend fun generateCards(
        apiKey: String,
        modelName: String,
        scenario: StudyScenario,
        batchCount: Int,
        recentLearnedTerms: List<String>,
    ): Result<List<StudyCard>> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("请先在「设置 / 备份」页面填写并保存 Gemini API Key"),
            )
        }

        val encodedModel = Uri.encode(modelName.trim())
        val encodedKey = Uri.encode(trimmedKey)
        val endpoint =
            "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent?key=$encodedKey"

        var connection: HttpURLConnection? = null
        try {
            val url = URL(endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }

            val payload = buildRequestPayload(
                scenario = scenario,
                batchCount = batchCount,
                recentLearnedTerms = recentLearnedTerms.take(30),
            )

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val statusCode = connection.responseCode
            val responseText = readStream(
                if (statusCode in 200..299) connection.inputStream else connection.errorStream,
            )

            if (statusCode !in 200..299) {
                val apiError = extractApiErrorMessage(responseText)
                val friendlyError = when (statusCode) {
                    400 -> "请求参数错误（400）：$apiError"
                    401, 403 -> "API Key 无效或无权限（$statusCode）：$apiError"
                    404 -> "所选模型「$modelName」不可用（404）：$apiError"
                    429 -> "请求过于频繁或配额已用尽（429），请稍后再试"
                    in 500..599 -> "Gemini 服务端暂时异常（$statusCode），请稍后重试"
                    else -> "请求失败（HTTP $statusCode）：$apiError"
                }
                return@withContext Result.failure(IllegalStateException(friendlyError))
            }

            val parsedCards = CardJsonCodec.parseGeminiResponseBody(
                responseBody = responseText,
                defaultCategory = scenario.shortLabel,
            )
            Result.success(parsedCards)
        } catch (e: UnknownHostException) {
            Result.failure(IllegalStateException("无法连接网络，请检查当前网络连接"))
        } catch (e: SocketTimeoutException) {
            Result.failure(IllegalStateException("请求超时，请检查网络或减少单次生成张数后重试"))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "生成卡片失败，请稍后重试"))
        } finally {
            connection?.disconnect()
        }
    }

    internal fun buildRequestPayload(
        scenario: StudyScenario,
        batchCount: Int,
        recentLearnedTerms: List<String>,
    ): JSONObject {
        val avoidListText = if (recentLearnedTerms.isEmpty()) {
            "暂无历史词条。"
        } else {
            recentLearnedTerms.joinToString(separator = "、")
        }

        val prompt = """
            你是一位深耕日本 IT 现场（SIer / Web 后端 / 系统开发）的资深双语技术导师，正在为在日华人软件工程师制作高质量的「IT 日语随身学习卡」。

            请严格按照以下要求生成 $batchCount 张全新的职场 IT 日语学习卡片：
            1. 侧重场景：${scenario.displayName}
               场景说明：${scenario.promptGuidance}
            2. 避重名单（最近 30 条已学词条，严禁重复或仅做微小词形变化）：
               $avoidListText
            3. 每张卡片的内容标准：
               - category：简洁的场景标签（例如：仕様書読解、コードコメント、障害報告、Teams 仕様確認）。
               - target_term：高价值的日语 IT 现场核心词条、惯用句型或语法结构（优先选择华人工程师在式样书/代码评审/排障/Teams 沟通中容易误解边界或自他动词混淆的表达）。
               - kana_reading：target_term 的准确平假名/片假名读音（纯假名，便于 TTS 与速读）。
               - meaning_cn：精准的中文技术/职场释义（简洁直观）。
               - example_sentence：真实、地道的日本 IT 开发现场例句（如式样书条款、PR 评论、故障报告、Teams 消息）。
               - example_kana：example_sentence 对应的完整假名读音。
               - example_translation：example_sentence 的自然中文翻译。
               - logic_breakdown：深度剖析该词条的逻辑边界（例如「〜以上 / 〜を超える」「〜に限り」「〜を踏まえ」）、自动词/他动词区别、或华人工程师常见踩坑盲点（60~140字，干货密集）。
               - quiz：1 道紧扣该词条实战理解的随堂选择题，包含 question、3 个互斥的中文或日语 options、correct_index（0~2 整数，请随机分布正确答案位置，不要总是 0）以及简明清晰的 explanation。
            4. 严格输出符合 responseSchema 的合法 JSON 对象，顶层键为 "cards"，数组长度必须精确为 $batchCount。
        """.trimIndent()

        val quizSchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("question", JSONObject().put("type", "STRING"))
                    put(
                        "options",
                        JSONObject().apply {
                            put("type", "ARRAY")
                            put("items", JSONObject().put("type", "STRING"))
                        },
                    )
                    put("correct_index", JSONObject().put("type", "INTEGER"))
                    put("explanation", JSONObject().put("type", "STRING"))
                },
            )
            put("required", JSONArray(listOf("question", "options", "correct_index", "explanation")))
        }

        val cardSchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("category", JSONObject().put("type", "STRING"))
                    put("target_term", JSONObject().put("type", "STRING"))
                    put("kana_reading", JSONObject().put("type", "STRING"))
                    put("meaning_cn", JSONObject().put("type", "STRING"))
                    put("example_sentence", JSONObject().put("type", "STRING"))
                    put("example_kana", JSONObject().put("type", "STRING"))
                    put("example_translation", JSONObject().put("type", "STRING"))
                    put("logic_breakdown", JSONObject().put("type", "STRING"))
                    put("quiz", quizSchema)
                },
            )
            put(
                "required",
                JSONArray(
                    listOf(
                        "category",
                        "target_term",
                        "kana_reading",
                        "meaning_cn",
                        "example_sentence",
                        "example_kana",
                        "example_translation",
                        "logic_breakdown",
                        "quiz",
                    ),
                ),
            )
        }

        val responseSchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put(
                        "cards",
                        JSONObject().apply {
                            put("type", "ARRAY")
                            put("items", cardSchema)
                        },
                    )
                },
            )
            put("required", JSONArray(listOf("cards")))
        }

        val generationConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put("responseSchema", responseSchema)
            put("temperature", 0.7)
        }

        val contents = JSONArray().put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            },
        )

        return JSONObject().apply {
            put("contents", contents)
            put("generationConfig", generationConfig)
        }
    }

    suspend fun generateDailySummary(
        apiKey: String,
        modelName: String,
        todayCards: List<StudyCard>,
    ): Result<DailySummaryResult> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("尚未配置 Gemini API Key，请前往「设置 / 备份」填写后生成 AI 复习建议"),
            )
        }
        if (todayCards.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("今日暂无学习卡片，生成卡片后即可查看今日小结"),
            )
        }

        val encodedModel = Uri.encode(modelName.trim())
        val encodedKey = Uri.encode(trimmedKey)
        val endpoint =
            "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent?key=$encodedKey"

        var connection: HttpURLConnection? = null
        try {
            val url = URL(endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }

            val payload = buildDailySummaryPayload(todayCards)
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val statusCode = connection.responseCode
            val responseText = readStream(
                if (statusCode in 200..299) connection.inputStream else connection.errorStream,
            )

            if (statusCode !in 200..299) {
                val apiError = extractApiErrorMessage(responseText)
                val friendlyError = when (statusCode) {
                    401, 403 -> "API Key 无效或无权限（$statusCode）：$apiError"
                    404 -> "所选模型「$modelName」不可用（404）：$apiError"
                    429 -> "请求过于频繁或配额已用尽（429），请稍后重试"
                    else -> "生成小结失败（HTTP $statusCode）：$apiError"
                }
                return@withContext Result.failure(IllegalStateException(friendlyError))
            }

            val summary = parseDailySummaryResponse(responseText)
            Result.success(summary)
        } catch (e: UnknownHostException) {
            Result.failure(IllegalStateException("无法连接网络，请检查网络连接后重试"))
        } catch (e: SocketTimeoutException) {
            Result.failure(IllegalStateException("生成小结超时，请稍后重试"))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "生成今日小结失败，请稍后重试"))
        } finally {
            connection?.disconnect()
        }
    }

    private fun buildDailySummaryPayload(todayCards: List<StudyCard>): JSONObject {
        val cardLines = todayCards.joinToString(separator = "\n") { card ->
            val status = if (card.isMastered) "已掌握" else "待巩固"
            "- [${card.category}][$status] ${card.targetTerm}（${card.kanaReading}）：${card.meaningCn}｜要点：${card.logicBreakdown}"
        }

        val prompt = """
            你是一位面向在日华人软件工程师的日语职场导师。请根据用户今天学习的 IT 日语卡片列表，生成一份精炼、实用、有激励感的「今日小结」：

            今日卡片：
            $cardLines

            要求：
            1. headline：一句简短凝练的今日学习标题（12~24字）。
            2. review_advice：一段 60~110 字的中文复习建议，优先点出「待巩固」词条的记忆抓手或今天涉及场景中的共通规律，语言简洁干货。
            3. key_focus_points：2~3 条简短重点词汇/句型复习提示（每条不超过 40 字，指出最值得在写式样书/代码评审/Teams沟通时复用的表达或易错点）。
            4. jp_closing_sentence：一句地道自然的日本 IT 职场鼓励或今日串联例句（日语，20~45字）。
            5. jp_closing_translation：jp_closing_sentence 的自然中文翻译。
            严格按 JSON schema 输出。
        """.trimIndent()

        val responseSchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("headline", JSONObject().put("type", "STRING"))
                    put("review_advice", JSONObject().put("type", "STRING"))
                    put(
                        "key_focus_points",
                        JSONObject().apply {
                            put("type", "ARRAY")
                            put("items", JSONObject().put("type", "STRING"))
                        },
                    )
                    put("jp_closing_sentence", JSONObject().put("type", "STRING"))
                    put("jp_closing_translation", JSONObject().put("type", "STRING"))
                },
            )
            put(
                "required",
                JSONArray(
                    listOf(
                        "headline",
                        "review_advice",
                        "key_focus_points",
                        "jp_closing_sentence",
                        "jp_closing_translation",
                    ),
                ),
            )
        }

        val generationConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put("responseSchema", responseSchema)
            put("temperature", 0.6)
        }

        val contents = JSONArray().put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            },
        )

        return JSONObject().apply {
            put("contents", contents)
            put("generationConfig", generationConfig)
        }
    }

    private fun parseDailySummaryResponse(responseBody: String): DailySummaryResult {
        val outer = JSONObject(responseBody)
        val parts = outer.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: throw IllegalStateException("模型未返回有效小结内容")

        val rawText = buildString {
            for (i in 0 until parts.length()) {
                val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                if (t.isNotBlank()) {
                    if (isNotEmpty()) append('\n')
                    append(t)
                }
            }
        }.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

        val jsonStart = rawText.indexOf('{')
        val jsonEnd = rawText.lastIndexOf('}')
        val jsonSlice = if (jsonStart != -1 && jsonEnd > jsonStart) {
            rawText.substring(jsonStart, jsonEnd + 1)
        } else {
            rawText
        }

        val obj = JSONObject(jsonSlice)
        val focusPoints = mutableListOf<String>()
        val pointsArray = obj.optJSONArray("key_focus_points")
        if (pointsArray != null) {
            for (i in 0 until pointsArray.length()) {
                val item = pointsArray.optString(i).trim()
                if (item.isNotEmpty()) focusPoints.add(item)
            }
        }

        return DailySummaryResult(
            headline = obj.optString("headline").trim().ifBlank { "今日 IT 日语复习要点" },
            reviewAdvice = obj.optString("review_advice").trim()
                .ifBlank { "建议优先复盘待巩固词条，并结合现场例句跟读一遍以强化语感。" },
            keyFocusPoints = focusPoints,
            jpClosingSentence = obj.optString("jp_closing_sentence").trim(),
            jpClosingTranslation = obj.optString("jp_closing_translation").trim(),
        )
    }

    private fun readStream(stream: java.io.InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            reader.readText()
        }
    }

    private fun extractApiErrorMessage(errorBody: String): String {
        if (errorBody.isBlank()) return "无详细错误信息"
        return runCatching {
            val obj = JSONObject(errorBody)
            obj.optJSONObject("error")?.optString("message").takeIf { !it.isNullOrBlank() }
                ?: errorBody.take(180)
        }.getOrElse { errorBody.take(180) }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 20_000
        const val READ_TIMEOUT_MS = 60_000
    }
}
