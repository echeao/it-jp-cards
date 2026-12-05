package com.example.data

import android.net.Uri
import com.example.model.DailySummaryResult
import com.example.model.GeminiModelDescriptor
import com.example.model.GeminiModelOptions
import com.example.model.ResolvedAppLanguage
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

class GeminiRateLimitException(message: String) : IllegalStateException(message)

class GeminiApiClient {

    /**
     * 直连 Google Gemini Models API（GET /v1beta/models）实时拉取当前 API Key 账号下
     * 支持 generateContent 的现役文本模型，自动过滤非文本/已停服旧世代并按 Flash 优先排序。
     */
    suspend fun fetchAvailableModels(
        apiKey: String,
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): Result<List<GeminiModelDescriptor>> = withContext(Dispatchers.IO) {
        val isJa = language == ResolvedAppLanguage.JA
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isJa) "先に Gemini APIキーを入力してからモデル一覧を取得してください"
                    else "请先填写 Gemini API Key 后再拉取可用模型",
                ),
            )
        }

        val collected = linkedMapOf<String, GeminiModelDescriptor>()
        var pageToken: String? = null
        var pageCount = 0

        try {
            do {
                val query = buildString {
                    append("pageSize=100")
                    if (!pageToken.isNullOrBlank()) {
                        append("&pageToken=")
                        append(Uri.encode(pageToken))
                    }
                }
                val endpoint = "https://generativelanguage.googleapis.com/v1beta/models?$query"
                var connection: HttpURLConnection? = null
                val responseText = try {
                    connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = MODEL_LIST_READ_TIMEOUT_MS
                        doInput = true
                        setRequestProperty("Accept", "application/json")
                        setRequestProperty("x-goog-api-key", trimmedKey)
                    }
                    val statusCode = connection.responseCode
                    val body = readStream(
                        if (statusCode in 200..299) connection.inputStream else connection.errorStream,
                    )
                    if (statusCode !in 200..299) {
                        val apiError = extractApiErrorMessage(body, language)
                        val friendly = if (isJa) {
                            when (statusCode) {
                                401, 403 -> "APIキーが無効または権限不足です（$statusCode）：$apiError"
                                429 -> "モデル一覧の取得回数が上限に達しました（429）。しばらくして再試行してください"
                                in 500..599 -> "Gemini サーバーで一時的なエラーが発生しました（$statusCode）"
                                else -> "モデル一覧の取得に失敗しました（HTTP $statusCode）：$apiError"
                            }
                        } else {
                            when (statusCode) {
                                401, 403 -> "API Key 无效或无权限（$statusCode）：$apiError"
                                429 -> "拉取模型列表过于频繁（429），请稍后再试"
                                in 500..599 -> "Gemini 服务端暂时异常（$statusCode），请稍后重试"
                                else -> "拉取可用模型失败（HTTP $statusCode）：$apiError"
                            }
                        }
                        return@withContext Result.failure(IllegalStateException(friendly))
                    }
                    body
                } finally {
                    connection?.disconnect()
                }

                val parsedPage = parseAvailableModelsResponse(responseText)
                parsedPage.forEach { descriptor ->
                    collected.putIfAbsent(descriptor.id, descriptor)
                }
                pageToken = runCatching {
                    JSONObject(responseText).optString("nextPageToken", "").trim().ifEmpty { null }
                }.getOrNull()
                pageCount++
            } while (!pageToken.isNullOrBlank() && pageCount < 3)

            val sorted = sortLiveModels(collected.values.toList())
            if (sorted.isEmpty()) {
                Result.failure(
                    IllegalStateException(
                        if (isJa) "この APIキーで利用可能な最新 Gemini テキストモデルが見つかりません"
                        else "未在当前 API Key 下检测到可用的最新 Gemini 文本模型",
                    ),
                )
            } else {
                Result.success(sorted)
            }
        } catch (e: UnknownHostException) {
            Result.failure(
                IllegalStateException(
                    if (isJa) "ネットワークに接続できません。接続状態を確認してください"
                    else "无法连接网络，请检查网络连接后再拉取模型",
                ),
            )
        } catch (e: SocketTimeoutException) {
            Result.failure(
                IllegalStateException(
                    if (isJa) "モデル一覧の取得がタイムアウトしました。しばらくして再試行してください"
                    else "拉取可用模型超时，请稍后重试",
                ),
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.message ?: if (isJa) "モデル一覧の取得に失敗しました" else "拉取可用模型失败，请稍后重试",
                ),
            )
        }
    }

    internal fun parseAvailableModelsResponse(responseBody: String): List<GeminiModelDescriptor> {
        val root = JSONObject(responseBody)
        val arr = root.optJSONArray("models") ?: return emptyList()
        val seen = linkedMapOf<String, GeminiModelDescriptor>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawName = obj.optString("name", "").trim()
            val modelId = rawName.removePrefix("models/").trim()
            if (modelId.isEmpty()) continue
            if (!isEligibleTextGenerationModel(modelId, obj.optJSONArray("supportedGenerationMethods"))) {
                continue
            }
            val displayName = obj.optString("displayName", "").trim()
            val outputTokenLimit = obj.optInt("outputTokenLimit", 0).coerceAtLeast(0)
            val inputTokenLimit = obj.optInt("inputTokenLimit", 0).coerceAtLeast(0)
            seen.putIfAbsent(
                modelId,
                GeminiModelDescriptor(
                    id = modelId,
                    displayName = displayName,
                    isFromLiveApi = true,
                    outputTokenLimit = outputTokenLimit,
                    inputTokenLimit = inputTokenLimit,
                ),
            )
        }
        return sortLiveModels(seen.values.toList())
    }

    private fun isEligibleTextGenerationModel(
        modelId: String,
        methods: JSONArray?,
    ): Boolean {
        val lower = modelId.lowercase()
        if (!lower.startsWith("gemini-")) return false
        if (GeminiModelOptions.isDeprecatedLegacyModel(lower)) return false
        if (NON_TEXT_MODEL_KEYWORDS.any { keyword -> lower.contains(keyword) }) return false
        if (methods == null || methods.length() == 0) return false
        for (i in 0 until methods.length()) {
            if (methods.optString(i) == "generateContent") return true
        }
        return false
    }

    private fun sortLiveModels(models: List<GeminiModelDescriptor>): List<GeminiModelDescriptor> {
        return models.sortedWith(
            compareBy<GeminiModelDescriptor> { modelSortPriority(it.id) }
                .thenBy { it.id.contains("preview", ignoreCase = true) || it.id.contains("exp", ignoreCase = true) }
                .thenByDescending { it.id },
        )
    }

    private fun modelSortPriority(modelId: String): Int {
        val lower = modelId.lowercase()
        val presetIndex = GeminiModelOptions.supportedModels.indexOf(lower)
        if (presetIndex >= 0) return presetIndex
        return when {
            lower.contains("flash-lite") -> 10
            lower.contains("flash") -> 11
            lower.startsWith("gemini-4-") -> 15
            lower.startsWith("gemini-3") -> 18
            else -> 25
        }
    }

    suspend fun generateCards(
        apiKey: String,
        modelName: String,
        scenario: StudyScenario,
        batchCount: Int,
        recentLearnedTerms: List<String>,
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
        readTimeoutMs: Int = GeminiModelOptions.resolveBatchProfile(modelName).readTimeoutMs(batchCount),
    ): Result<List<StudyCard>> = withContext(Dispatchers.IO) {
        val isJa = language == ResolvedAppLanguage.JA
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isJa) "先に「設定」で Gemini APIキーを入力して保存してください"
                    else "请先在「设置 / 备份」页面填写并保存 Gemini API Key",
                ),
            )
        }

        val safeBatchCount = batchCount.coerceIn(
            GeminiModelOptions.DEFAULT_BATCH_COUNT,
            GeminiModelOptions.MAX_BATCH_COUNT,
        )
        val payload = buildRequestPayload(
            scenario = scenario,
            batchCount = safeBatchCount,
            recentLearnedTerms = recentLearnedTerms.take(MAX_AVOID_TERMS),
        )

        executeGenerateContent(
            apiKey = trimmedKey,
            modelName = modelName,
            payload = payload,
            language = language,
            readTimeoutMs = readTimeoutMs,
            networkErrorMsg = if (isJa) "ネットワークに接続できません。接続状態を確認してください" else "无法连接网络，请检查当前网络连接",
            timeoutErrorMsg = if (isJa) "タイムアウトしました。枚数を減らすか、しばらくして再試行してください" else "请求超时，请检查网络或减少单次生成张数后重试",
            httpFallbackPrefix = if (isJa) "リクエスト失敗" else "请求失败",
            genericFallbackMsg = if (isJa) "カードの生成に失敗しました。再試行してください" else "生成卡片失败，请稍后重试",
        ).mapCatching { responseText ->
            CardJsonCodec.parseGeminiResponseBody(
                responseBody = responseText,
                defaultCategory = scenario.shortLabel,
                language = language,
            )
        }
    }

    /**
     * Precision analysis of user-pasted real workplace Japanese text (仕様書, PR comments,
     * incident reports, Teams/Slack messages, or raw terms) to autonomously extract structured flashcards.
     */
    suspend fun generateCardsFromSourceText(
        apiKey: String,
        modelName: String,
        sourceText: String,
        scenario: StudyScenario,
        maxCards: Int = GeminiModelOptions.resolveBatchProfile(modelName).maxPasteExtractCards,
        recentLearnedTerms: List<String>,
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
        readTimeoutMs: Int = GeminiModelOptions.resolveBatchProfile(modelName).readTimeoutMs(maxCards),
    ): Result<List<StudyCard>> = withContext(Dispatchers.IO) {
        val isJa = language == ResolvedAppLanguage.JA
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isJa) "先に「設定」で Gemini APIキーを入力して保存してください"
                    else "请先在「设置 / 备份」页面填写并保存 Gemini API Key",
                ),
            )
        }
        val cleanedSource = sourceText.trim()
        if (cleanedSource.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isJa) "先に日本語原文・業務メッセージまたは解析したい語句を貼り付けてください"
                    else "请先粘贴日语原文、工作消息或待解析的词条",
                ),
            )
        }

        val safeMaxCards = maxCards.coerceIn(1, GeminiModelOptions.MAX_BATCH_COUNT)
        val payload = buildSourceTextRequestPayload(
            sourceText = cleanedSource.take(MAX_PASTE_SOURCE_CHARS),
            scenario = scenario,
            maxCards = safeMaxCards,
            recentLearnedTerms = recentLearnedTerms.take(MAX_AVOID_TERMS),
        )

        executeGenerateContent(
            apiKey = trimmedKey,
            modelName = modelName,
            payload = payload,
            language = language,
            readTimeoutMs = readTimeoutMs,
            networkErrorMsg = if (isJa) "ネットワークに接続できません。オンライン接続後に解析してください" else "无法连接网络，请检查网络连接后再解析原文",
            timeoutErrorMsg = if (isJa) "解析がタイムアウトしました。テキストを短くして再試行してください" else "解析超时，请缩短粘贴文本或稍后重试",
            httpFallbackPrefix = if (isJa) "解析失敗" else "解析失败",
            genericFallbackMsg = if (isJa) "原文の解析に失敗しました。再試行してください" else "解析原文失败，请稍后重试",
        ).mapCatching { responseText ->
            CardJsonCodec.parseGeminiResponseBody(
                responseBody = responseText,
                defaultCategory = if (scenario == StudyScenario.MIXED) "仕様書読解" else scenario.shortLabel,
                language = language,
            )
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

        val largeBatchQualityRule = if (batchCount >= 10) {
            """
            4. 大批量生成防稀释红线（本批 $batchCount 张）：
               - 批内所有 target_term 必须完全互异、覆盖不同知识点与表达维度，严禁为了凑齐数量而重复近义词、拆分同一词组或塞入基础入门词。
               - 即使生成到最后几张，也必须保持与第 1 张同等的信息密度：每张的 logic_breakdown 须写满 60~140 字干货剖析，example_sentence 须贴近真实日本 IT 现场，quiz 选项须具备真实干扰性且 correct_index 均匀随机分布在 0/1/2。
            """.trimIndent()
        } else {
            ""
        }

        val prompt = """
            你是一位深耕日本 IT 现场（SIer / Web 后端 / 系统开发）的资深双语技术导师，正在为在日华人软件工程师制作高质量的「IT 日语随身学习卡」。

            请严格按照以下要求生成 $batchCount 张全新的职场 IT 日语学习卡片：
            1. 侧重场景：${scenario.displayName}
               场景说明：${scenario.promptGuidance}
            2. 避重名单（近期已覆盖 ${recentLearnedTerms.size} 条词条，严禁重复或仅做微小词形变化）：
               $avoidListText
            3. 每张卡片的内容标准：
               - category：简洁的场景标签（例如：仕様書読解、コードコメント、障害報告、Teams 仕様確認）。
               - target_term：高价值的日语 IT 现场核心词条、惯用句型或语法结构（优先选择华人工程师在式样书/代码评审/排障/Teams 沟通中容易误解边界或自他动词混淆的表达）。
               - kana_reading：target_term 的准确平假名/片假名读音（纯假名，便于 TTS 与速读）。
               - meaning_cn：精准的中文技术/职场释义（简洁直观）。
               - example_sentence：真实、地道的日本 IT 开发现场例句（25~55字），严格按场景分语体：「Teams 仕様確認」必须使用可直接复制发送的柔和敬体（です・ます／でしょうか／いただけますか），「仕様書読解」使用简体/体言止め，「コードコメント・設計書」贴合 PR/设计书，「障害報告・原因分析」使用客观复盘语气。
               - example_kana：example_sentence 对应的完整纯假名读音（严禁夹杂汉字、英文字母或阿拉伯数字）。
               - example_translation：example_sentence 的自然中文翻译。
               - logic_breakdown：深度剖析日语语言点（75~135字，干货密集）：必须写明真实动宾搭配、助词边界（如「〜以上 / 〜を超える」「〜に限り」）、自他动词区别、近义词辨析或汉字读音陷阱（如 責務=せきむ），严禁写成空洞的中文软件工程常识科普。
               - quiz：1 道紧扣该词条日语实战辨析的三选一题目，题干或选项必须包含日语表达；3 个互斥 options 长度须大致均衡且具备真实迷惑性（严禁滑稽干扰项，严禁总是让最长选项为正确答案），correct_index（0~2 整数）均匀随机分布，并附简明清晰的 explanation。
            $largeBatchQualityRule
            5. 严格输出符合 responseSchema 的合法 JSON 对象，顶层键为 "cards"，数组长度必须精确为 $batchCount。
        """.trimIndent()

        val generationConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put("responseSchema", buildCardsResponseSchema())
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

    internal fun buildSourceTextRequestPayload(
        sourceText: String,
        scenario: StudyScenario,
        maxCards: Int,
        recentLearnedTerms: List<String>,
    ): JSONObject {
        val avoidListText = if (recentLearnedTerms.isEmpty()) {
            "暂无"
        } else {
            recentLearnedTerms.joinToString(separator = "、")
        }
        val categoryHint = if (scenario == StudyScenario.MIXED) {
            "请根据原文语境自动归类为以下标签之一：仕様書読解、コードコメント・設計書、障害報告・原因分析、Teams 仕様確認。"
        } else {
            "category 优先归类为「${scenario.shortLabel}」（若原文明显属于其他四大场景也可如实标注）。"
        }

        val prompt = """
            你是一位深耕日本 IT 现场的资深双语技术导师。用户从实际工作中粘贴了一段日语文本（可能是仕様書条款、代码注释、PR 评审、障害报告、Teams/Slack 沟通消息，或若干生词），请你自主判断这段原文的信息密度，挑出真正值得收入个人词库的核心词条/句型并制卡（生成后将由用户逐张勾选保留）。

            【用户粘贴的原文】
            $sourceText

            【智能抽取与制卡要求】
            1. 数量由你自主判断（严禁凑数，上限不超过 $maxCards 张）：
               - 短词条或单句（仅 1~2 个核心知识点）：精准生成 1~2 张深度卡片，绝不强行拆词或编造原文未出现的词条。
               - 中长段落 / 完整仕様書条款 / 故障排查记录：自主覆盖文中所有高价值表达（逻辑边界词、易错自他动词、技术惯用搭配、委婉商务措辞），按重要度排序，宁缺毋滥，上限 $maxCards 张。
               - 批内所有 target_term 必须完全互异。
            2. 避重参考（原文中明确出现的关键核心词可照常提取供用户自行决定是否保留，不必强行跳过）：$avoidListText
            3. 场景分类：$categoryHint
            4. 每张卡片的精细标准：
               - target_term：从原文精准提取的核心日语词条、技术术语或句型结构。
               - kana_reading：准确的纯假名读音（便于 TTS 朗读）。
               - meaning_cn：结合原文语境的精准中文技术/职场释义。
               - example_sentence：优先直接摘取或微调精炼用户粘贴原文中的真实句子（确保包含 target_term）；若用户仅输入单词，则按场景语体构造 1 句地道日本 IT 现场例句（Teams 场景须用柔和敬体です・ます）。
               - example_kana：example_sentence 的完整纯假名读音（严禁夹杂汉字、字母或数字）。
               - example_translation：example_sentence 的准确中文翻译。
               - logic_breakdown：紧扣原文语境深度剖析日语语言点（75~140字，高信噪比）：聚焦动宾搭配、助词/逻辑边界、近义词辨析、读音陷阱或职场潜台词，严禁写成空洞的中文技术常识科普。
               - quiz：1 道围绕该词条日语实战辨析的三选一题目（题干或选项须含日语），3 个 options 长度大致均衡且干扰项真实（严禁滑稽选项或最长即答案），correct_index 随机分布于 0/1/2，并附清晰 explanation。
            5. 严格输出符合 responseSchema 的合法 JSON 对象，顶层键为 "cards"。
        """.trimIndent()

        val generationConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put("responseSchema", buildCardsResponseSchema())
            put("temperature", 0.45)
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

    /**
     * Multimodal extraction from a screenshot or photo of Japanese IT specifications, PR comments,
     * Teams/Slack messages, or error screens via Gemini inlineData (zero extra OCR SDK needed).
     */
    suspend fun generateCardsFromImage(
        apiKey: String,
        modelName: String,
        imageBase64: String,
        mimeType: String = "image/jpeg",
        optionalHintText: String = "",
        scenario: StudyScenario,
        maxCards: Int = GeminiModelOptions.resolveBatchProfile(modelName).maxPasteExtractCards,
        recentLearnedTerms: List<String>,
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
        readTimeoutMs: Int = GeminiModelOptions.resolveBatchProfile(modelName).readTimeoutMs(maxCards),
    ): Result<List<StudyCard>> = withContext(Dispatchers.IO) {
        val isJa = language == ResolvedAppLanguage.JA
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isJa) "先に「設定」で Gemini APIキーを入力して保存してください"
                    else "请先在「设置 / 备份」页面填写并保存 Gemini API Key",
                ),
            )
        }
        val cleanedBase64 = imageBase64.trim()
        if (cleanedBase64.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isJa) "画像データの読み込みに失敗しました。別の画像でお試しください"
                    else "图片数据为空，请重新选择清晰的截图或照片",
                ),
            )
        }

        val safeMaxCards = maxCards.coerceIn(1, GeminiModelOptions.MAX_BATCH_COUNT)
        val payload = buildImageRequestPayload(
            imageBase64 = cleanedBase64,
            mimeType = mimeType.ifBlank { "image/jpeg" },
            optionalHintText = optionalHintText.trim().take(400),
            scenario = scenario,
            maxCards = safeMaxCards,
            recentLearnedTerms = recentLearnedTerms.take(MAX_AVOID_TERMS),
        )

        executeGenerateContent(
            apiKey = trimmedKey,
            modelName = modelName,
            payload = payload,
            language = language,
            readTimeoutMs = readTimeoutMs.coerceAtLeast(75_000),
            networkErrorMsg = if (isJa) "ネットワークに接続できません。オンライン接続後に画像を解析してください" else "无法连接网络，请检查网络连接后再识图解析",
            timeoutErrorMsg = if (isJa) "画像解析がタイムアウトしました。文字が鮮明な画像で再試行してください" else "识图解析超时，请裁切清晰区域或稍后重试",
            httpFallbackPrefix = if (isJa) "画像解析失敗" else "识图解析失败",
            genericFallbackMsg = if (isJa) "画像の解析に失敗しました。再試行してください" else "识图解析失败，请稍后重试",
        ).mapCatching { responseText ->
            CardJsonCodec.parseGeminiResponseBody(
                responseBody = responseText,
                defaultCategory = if (scenario == StudyScenario.MIXED) "仕様書読解" else scenario.shortLabel,
                language = language,
            )
        }
    }

    internal fun buildImageRequestPayload(
        imageBase64: String,
        mimeType: String,
        optionalHintText: String,
        scenario: StudyScenario,
        maxCards: Int,
        recentLearnedTerms: List<String>,
    ): JSONObject {
        val avoidListText = if (recentLearnedTerms.isEmpty()) {
            "暂无"
        } else {
            recentLearnedTerms.joinToString(separator = "、")
        }
        val categoryHint = if (scenario == StudyScenario.MIXED) {
            "请根据图片语境自动归类为以下标签之一：仕様書読解、コードコメント・設計書、障害報告・原因分析、Teams 仕様確認。"
        } else {
            "category 优先归类为「${scenario.shortLabel}」（若图片内容明显属于其他四大场景也可如实标注）。"
        }
        val extraHintBlock = if (optionalHintText.isNotBlank()) {
            "\n【用户补充关注点】\n$optionalHintText\n"
        } else {
            ""
        }

        val prompt = """
            你是一位深耕日本 IT 现场的资深双语技术导师。用户上传了一张实际工作中的日语截图或照片（可能是仕様書、代码注释、PR 评审、障害排查日志、Teams/Slack 对话或白板笔记）。
            请你先精准识读图片中的日语文字，再自主判断信息密度，挑出真正值得收入个人词库的核心 IT 日语词条/句型并制卡（生成后将由用户逐张勾选保留）。
            $extraHintBlock
            【识图与智能制卡要求】
            1. 数量由你自主判断（严禁凑数，上限不超过 $maxCards 张）：
               - 图中仅有少量关键表达：精准生成 1~3 张深度卡片，严禁编造图片中未出现的内容。
               - 图中包含完整条款、聊天记录或错误排查文档：自主提取最具实战价值的边界词、自他动词、技术惯用搭配与职场委婉表达，按重要度排序，上限 $maxCards 张。
               - 批内所有 target_term 必须完全互异；若图片中几乎无日语文本，也请尽量提取其中核心技术日英术语或返回空数组。
            2. 避重参考（图中明确出现的关键核心词可照常提取供用户自行决定是否保留）：$avoidListText
            3. 场景分类：$categoryHint
            4. 每张卡片的精细标准：
               - target_term：从图片精准识别提取的核心日语词条、技术术语或句型结构。
               - kana_reading：准确的纯假名读音（便于 TTS 朗读）。
               - meaning_cn：结合图片上下文的精准中文技术/职场释义。
               - example_sentence：优先直接摘取或微调精炼图片中的真实原句（确保包含 target_term）；若图中仅有碎片词条，则按场景语体构造 1 句地道日本 IT 现场例句（Teams 场景须用柔和敬体です・ます）。
               - example_kana：example_sentence 的完整纯假名读音（严禁夹杂汉字、字母或数字）。
               - example_translation：example_sentence 的准确中文翻译。
               - logic_breakdown：紧扣图片语境深度剖析日语语言点（75~140字，高信噪比）：聚焦动宾搭配、助词/逻辑边界、近义词辨析、读音陷阱或职场潜台词，严禁写成空洞的中文技术常识科普。
               - quiz：1 道围绕该词条日语实战辨析的三选一题目（题干或选项须含日语），3 个 options 长度大致均衡且干扰项真实（严禁滑稽选项或最长即答案），correct_index 随机分布于 0/1/2，并附清晰 explanation。
            5. 严格输出符合 responseSchema 的合法 JSON 对象，顶层键为 "cards"。
        """.trimIndent()

        val generationConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put("responseSchema", buildCardsResponseSchema())
            put("temperature", 0.4)
        }

        val parts = JSONArray()
            .put(JSONObject().put("text", prompt))
            .put(
                JSONObject().put(
                    "inlineData",
                    JSONObject().apply {
                        put("mimeType", mimeType)
                        put("data", imageBase64)
                    },
                ),
            )

        val contents = JSONArray().put(
            JSONObject().apply {
                put("role", "user")
                put("parts", parts)
            },
        )

        return JSONObject().apply {
            put("contents", contents)
            put("generationConfig", generationConfig)
        }
    }

    private fun buildCardsResponseSchema(): JSONObject {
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

        return JSONObject().apply {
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
    }

    suspend fun generateDailySummary(
        apiKey: String,
        modelName: String,
        todayCards: List<StudyCard>,
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): Result<DailySummaryResult> = withContext(Dispatchers.IO) {
        val isJa = language == ResolvedAppLanguage.JA
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isJa) "Gemini APIキーが未設定です。「設定」から入力するとAI復習アドバイスを生成できます"
                    else "尚未配置 Gemini API Key，请前往「设置 / 备份」填写后生成 AI 复习建议",
                ),
            )
        }
        if (todayCards.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    if (isJa) "今日の学習カードがありません。カードを作成してからまとめを確認してください"
                    else "今日暂无学习卡片，生成卡片后即可查看今日小结",
                ),
            )
        }

        val payload = buildDailySummaryPayload(todayCards)

        executeGenerateContent(
            apiKey = trimmedKey,
            modelName = modelName,
            payload = payload,
            language = language,
            networkErrorMsg = if (isJa) "ネットワークに接続できません。接続を確認して再試行してください" else "无法连接网络，请检查网络连接后重试",
            timeoutErrorMsg = if (isJa) "まとめの生成がタイムアウトしました。再試行してください" else "生成小结超时，请稍后重试",
            httpFallbackPrefix = if (isJa) "まとめ生成失敗" else "生成小结失败",
            genericFallbackMsg = if (isJa) "今日のまとめの生成に失敗しました。再試行してください" else "生成今日小结失败，请稍后重试",
        ).mapCatching { responseText ->
            parseDailySummaryResponse(responseText)
        }
    }

    /**
     * 统一的 Gemini REST `generateContent` 请求执行器：
     * 通过 `x-goog-api-key` 请求头传递密钥（避免暴露在 URL Query 中），
     * 并集中处理 HTTP 状态码映射、超时及网络异常。
     */
    private fun executeGenerateContent(
        apiKey: String,
        modelName: String,
        payload: JSONObject,
        language: ResolvedAppLanguage,
        networkErrorMsg: String,
        timeoutErrorMsg: String,
        httpFallbackPrefix: String,
        genericFallbackMsg: String,
        readTimeoutMs: Int = READ_TIMEOUT_MS,
    ): Result<String> {
        val isJa = language == ResolvedAppLanguage.JA
        val encodedModel = Uri.encode(modelName.trim())
        val endpoint =
            "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent"

        var connection: HttpURLConnection? = null
        return try {
            val url = URL(endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = readTimeoutMs
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val statusCode = connection.responseCode
            val responseText = readStream(
                if (statusCode in 200..299) connection.inputStream else connection.errorStream,
            )

            if (statusCode !in 200..299) {
                val apiError = extractApiErrorMessage(responseText, language)
                if (statusCode == 429) {
                    return Result.failure(
                        GeminiRateLimitException(
                            if (isJa) "リクエスト超過または無料枠上限（429）です。flash-lite 切替やオフラインデッキをご利用ください"
                            else "请求过于频繁或配额已用尽（429），可切换至 flash-lite 或改用离线词库",
                        ),
                    )
                }
                val friendlyError = if (isJa) {
                    when (statusCode) {
                        400 -> "リクエストパラメータエラー（400）：$apiError"
                        401, 403 -> "APIキーが無効または権限不足です（$statusCode）：$apiError"
                        404 -> "選択中のモデル「$modelName」は利用できません（404）：$apiError"
                        in 500..599 -> "Gemini サーバーで一時的なエラーが発生しました（$statusCode）"
                        else -> "$httpFallbackPrefix（HTTP $statusCode）：$apiError"
                    }
                } else {
                    when (statusCode) {
                        400 -> "请求参数错误（400）：$apiError"
                        401, 403 -> "API Key 无效或无权限（$statusCode）：$apiError"
                        404 -> "所选模型「$modelName」不可用（404）：$apiError"
                        in 500..599 -> "Gemini 服务端暂时异常（$statusCode），请稍后重试"
                        else -> "$httpFallbackPrefix（HTTP $statusCode）：$apiError"
                    }
                }
                return Result.failure(IllegalStateException(friendlyError))
            }

            Result.success(responseText)
        } catch (e: UnknownHostException) {
            Result.failure(IllegalStateException(networkErrorMsg))
        } catch (e: SocketTimeoutException) {
            Result.failure(IllegalStateException(timeoutErrorMsg))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: genericFallbackMsg))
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

    /**
     * AI 单卡重生成例句、假名注音、中文翻译、实战剖析与配套 3 选 1 微测验。
     * 严格复用用户自带 API Key 与当前模型，输出受 JSON `responseSchema` 约束。
     */
    suspend fun regenerateCardExampleAndBreakdown(
        apiKey: String,
        modelName: String,
        card: StudyCard,
        focusHint: String = "",
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): Result<com.example.model.RegeneratedCardContent> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException(
                    if (language == ResolvedAppLanguage.JA) {
                        "先に「設定」で Gemini API Key を入力してください"
                    } else {
                        "请先在「设置」中填入有效的 Gemini API Key"
                    },
                ),
            )
        }

        val payload = buildRegenerateExamplePayload(card = card, focusHint = focusHint)
        val rawResult = executeGenerateContent(
            apiKey = trimmedKey,
            modelName = modelName,
            payload = payload,
            readTimeoutMs = READ_TIMEOUT_MS,
            language = language,
            networkErrorMsg = if (language == ResolvedAppLanguage.JA) {
                "ネットワークに接続できないため、例文を再生成できません"
            } else {
                "无法连接网络，请检查后重试"
            },
            timeoutErrorMsg = if (language == ResolvedAppLanguage.JA) {
                "例文の再生成がタイムアウトしました。しばらくして再試行してください"
            } else {
                "重生成例句超时，请稍后再试"
            },
            httpFallbackPrefix = if (language == ResolvedAppLanguage.JA) "例文の再生成に失敗しました" else "重生成例句失败",
            genericFallbackMsg = if (language == ResolvedAppLanguage.JA) "例文の再生成に失敗しました" else "重生成例句失败",
        )

        rawResult.mapCatching { body ->
            parseRegeneratedCardContent(
                responseBody = body,
                fallbackTerm = card.targetTerm,
                fallbackMeaning = card.meaningCn,
                language = language,
            )
        }
    }

    internal fun buildRegenerateExamplePayload(
        card: StudyCard,
        focusHint: String = "",
    ): JSONObject {
        val cleanHint = focusHint.trim().take(120)
        val hintClause = if (cleanHint.isNotEmpty()) {
            "用户额外指定的偏好/场景要求：$cleanHint\n"
        } else {
            ""
        }
        val previousExample = card.exampleSentence.trim()
        val avoidClause = if (previousExample.isNotEmpty()) {
            "请勿重复旧例句：「$previousExample」，换一个更贴近真实日本 IT 研发/运维/沟通现场的新场景。\n"
        } else {
            ""
        }

        val prompt = """
            你是一位面向在日华人软件工程师的日语 IT 实战教练。请为下面这张学习卡重生成一套全新的地道例句、实战剖析和 3 选 1 微测验：

            词条：${card.targetTerm}
            读音：${card.kanaReading}
            分类：${card.category}
            中文释义：${card.meaningCn}
            ${avoidClause}${hintClause}
            要求：
            1. example_sentence：一条自然地道的日本 IT 职场实景例句（必须自然包含「${card.targetTerm}」，长度 22~60 字；若分类为「Teams 仕様確認」须使用可直接发送的柔和敬体です・ます，式样书则用简体/体言止め）。
            2. example_kana：example_sentence 对应的完整纯平假名/片假名读音（严禁夹杂汉字、英文字母或数字，保留日语标点）。
            3. example_translation：example_sentence 的准确自然中文翻译。
            4. logic_breakdown：简明干货的日语语言点剖析（75~135 字，必须指出真实动宾搭配、助词边界、近义词辨析或读音陷阱，严禁写成空洞中文 IT 常识）。
            5. quiz：围绕该词条在日语语境中的含义/用法出 1 道 3 选 1 微测验（题干或选项须含日语，3 个选项长度大致均衡且干扰项真实、严禁总是让最长选项为答案，correct_index 随机分布 0/1/2，含简明 explanation）。
            严格按 JSON schema 输出，不要输出额外解释。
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

        val responseSchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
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
                        "example_sentence",
                        "example_kana",
                        "example_translation",
                        "logic_breakdown",
                        "quiz",
                    ),
                ),
            )
        }

        val generationConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put("responseSchema", responseSchema)
            put("temperature", 0.75)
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

    internal fun parseRegeneratedCardContent(
        responseBody: String,
        fallbackTerm: String,
        fallbackMeaning: String,
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): com.example.model.RegeneratedCardContent {
        val outer = JSONObject(responseBody)
        val parts = outer.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: throw IllegalStateException(
                if (language == ResolvedAppLanguage.JA) {
                    "モデルから有効な例文データが返されませんでした"
                } else {
                    "模型未返回有效的例句数据"
                },
            )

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
        val exampleSentence = obj.optString("example_sentence").trim()
            .ifBlank { obj.optString("exampleSentence").trim() }
        if (exampleSentence.isBlank()) {
            throw IllegalStateException(
                if (language == ResolvedAppLanguage.JA) {
                    "再生成された例文が空です。もう一度お試しください"
                } else {
                    "AI 返回的例句为空，请重试"
                },
            )
        }

        val exampleKana = obj.optString("example_kana").trim()
            .ifBlank { obj.optString("exampleKana").trim() }
        val exampleTranslation = obj.optString("example_translation").trim()
            .ifBlank { obj.optString("exampleTranslation").trim() }
        val logicBreakdown = obj.optString("logic_breakdown").trim()
            .ifBlank { obj.optString("logicBreakdown").trim() }
        val quiz = CardJsonCodec.parseQuiz(
            quizObj = obj.optJSONObject("quiz"),
            targetTerm = fallbackTerm,
            meaningCn = fallbackMeaning,
        )

        return com.example.model.RegeneratedCardContent(
            exampleSentence = exampleSentence,
            exampleKana = exampleKana,
            exampleTranslation = exampleTranslation,
            logicBreakdown = logicBreakdown,
            quiz = quiz,
        )
    }

    private fun readStream(stream: java.io.InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            reader.readText()
        }
    }

    private fun extractApiErrorMessage(
        errorBody: String,
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): String {
        if (errorBody.isBlank()) {
            return if (language == ResolvedAppLanguage.JA) "詳細エラー情報なし" else "无详细错误信息"
        }
        return runCatching {
            val obj = JSONObject(errorBody)
            obj.optJSONObject("error")?.optString("message").takeIf { !it.isNullOrBlank() }
                ?: errorBody.take(180)
        }.getOrElse { errorBody.take(180) }
    }

    companion object {
        const val MAX_AVOID_TERMS = 120
        const val MAX_PASTE_SOURCE_CHARS = 3_500
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 60_000
        private const val MODEL_LIST_READ_TIMEOUT_MS = 20_000

        val NON_TEXT_MODEL_KEYWORDS = listOf(
            "tts",
            "image",
            "imagen",
            "veo",
            "embedding",
            "aqa",
            "audio",
            "live",
            "robotics",
            "computer-use",
            "deep-research",
            "vision",
        )
    }
}
