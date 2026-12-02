package com.example.model

enum class StudyScenario(
    val displayName: String,
    val shortLabel: String,
    val promptGuidance: String,
) {
    MIXED(
        displayName = "混合（式样书/注释/Bug汇报/Teams）",
        shortLabel = "混合场景",
        promptGuidance = "混合覆盖仕様書読解（条件分岐・例外処理）、コードコメント・設計書、障害報告・原因分析、Teams 仕様確認四个 IT 现场高频场景，每张卡片标注对应具体场景标签。",
    ),
    SPEC_READING(
        displayName = "仕様書読解（条件分岐・例外処理）",
        shortLabel = "仕様書読解",
        promptGuidance = "聚焦日语系统仕様書中的条件分岐、境界値判定、例外処理、整合性チェック、排他制御、リトライ方針等高频读解难点。",
    ),
    CODE_COMMENT(
        displayName = "コードコメント・設計書",
        shortLabel = "注释・设计书",
        promptGuidance = "聚焦源代码注释、基本設計書、詳細設計書、API 仕様、PR レビュー 中的地道专业日语表述与动词搭配。",
    ),
    INCIDENT_REPORT(
        displayName = "障害報告・原因分析",
        shortLabel = "障害報告",
        promptGuidance = "聚焦生产故障排查、一次回答、影響範囲調査、根本原因分析、暫定対処与恒久対策等汇报用语。",
    ),
    TEAMS_CONFIRM(
        displayName = "Teams 仕様確認",
        shortLabel = "Teams 確認",
        promptGuidance = "聚焦 Microsoft Teams / Slack 中与日本 PM、SE、QA 确认规格边界、提出疑点、对齐预期与汇报进度的委婉高效表达。",
    );

    companion object {
        fun fromNameOrDefault(name: String?): StudyScenario =
            entries.firstOrNull { it.name == name } ?: MIXED
    }
}

object GeminiModelOptions {
    const val DEFAULT_MODEL = "gemini-3.8-flash"

    val supportedModels: List<String> = listOf(
        "gemini-3.8-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.6-flash",
        "gemini-4-hydrogen",
        "gemini-4-neon",
    )

    val quickQuotaLimitPresets: List<Int> = listOf(20, 50, 100, 250)

    private val retiredLegacyModels: Set<String> = setOf(
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.5-pro",
        "gemini-2.0-flash",
        "gemini-2.0-flash-lite",
        "gemini-2.0-flash-exp",
        "gemini-1.5-flash",
        "gemini-1.5-pro",
        "gemini-pro",
    )

    const val DEFAULT_BATCH_COUNT = 5
    const val TODAY_AI_IMMEDIATE_LIMIT = 5
    const val MAX_BATCH_COUNT = 20

    val batchCounts: List<Int> = listOf(5, 10, 15)

    private val LITE_MODEL_REGEX = Regex("(^|[-_.])(lite|nano|mini|8b)($|[-_.])")

    fun resolveBatchProfile(
        modelName: String,
        liveAvailableModels: List<GeminiModelDescriptor> = emptyList(),
    ): GeminiModelBatchProfile {
        val normalized = modelName.trim().removePrefix("models/").trim()
        val lower = normalized.lowercase()
        val matchedDescriptor = liveAvailableModels.firstOrNull {
            it.id.equals(normalized, ignoreCase = true)
        }
        val outputTokens = matchedDescriptor?.outputTokenLimit ?: 0

        return when {
            outputTokens in 1..16_384 -> GeminiModelBatchProfile(
                tier = GeminiBatchTier.RESTRICTED,
                tierLabel = "受限输出",
                batchOptions = listOf(5, 8, 10),
                maxBatchCount = 10,
                maxPasteExtractCards = 8,
                outputTokenLimit = outputTokens,
            )
            LITE_MODEL_REGEX.containsMatchIn(lower) -> GeminiModelBatchProfile(
                tier = GeminiBatchTier.LITE,
                tierLabel = "轻量高速",
                batchOptions = listOf(5, 8, 12),
                maxBatchCount = 12,
                maxPasteExtractCards = 10,
                outputTokenLimit = outputTokens,
            )
            !lower.contains("flash") && (
                lower.contains("neon") ||
                    lower.contains("pro") ||
                    lower.contains("ultra") ||
                    lower.contains("carbon") ||
                    lower.contains("argon")
                ) -> GeminiModelBatchProfile(
                tier = GeminiBatchTier.FLAGSHIP,
                tierLabel = "旗舰精解",
                batchOptions = listOf(5, 10, 20),
                maxBatchCount = 20,
                maxPasteExtractCards = 15,
                outputTokenLimit = outputTokens,
            )
            else -> GeminiModelBatchProfile(
                tier = GeminiBatchTier.STANDARD_FLASH,
                tierLabel = "标准主力",
                batchOptions = listOf(5, 10, 15),
                maxBatchCount = 15,
                maxPasteExtractCards = 12,
                outputTokenLimit = outputTokens,
            )
        }
    }

    fun normalizeBatchCount(
        rawCount: Int,
        profile: GeminiModelBatchProfile,
    ): Int {
        val options = profile.batchOptions.ifEmpty { batchCounts }
        if (rawCount in options) return rawCount
        if (rawCount < DEFAULT_BATCH_COUNT) return options.first()
        return options.lastOrNull { it <= rawCount } ?: options.first()
    }

    fun formatOutputTokenBadge(outputTokenLimit: Int): String {
        if (outputTokenLimit < 1024) return ""
        return "${outputTokenLimit / 1024}K out"
    }

    fun isPresetModel(modelName: String): Boolean = modelName in supportedModels

    fun isDeprecatedLegacyModel(modelName: String): Boolean {
        val cleaned = modelName.trim().removePrefix("models/").trim().lowercase()
        if (cleaned in retiredLegacyModels) return true
        return cleaned.startsWith("gemini-1.") ||
            cleaned.startsWith("gemini-2.0-") ||
            cleaned.startsWith("gemini-2.5-")
    }

    fun shortDisplayName(modelName: String): String =
        modelName.trim().removePrefix("models/").removePrefix("gemini-").ifBlank { modelName }

    fun modelBadge(modelName: String): String {
        val normalized = modelName.trim().removePrefix("models/").trim()
        return when (normalized) {
            "gemini-3.8-flash" -> "推荐 · 主力"
            "gemini-3.5-flash-lite" -> "极速 · 高额度"
            "gemini-3.6-flash" -> "稳定 Flash"
            "gemini-4-hydrogen" -> "新一代高速"
            "gemini-4-neon" -> "深度精解"
            else -> when {
                normalized.contains("flash-lite", ignoreCase = true) -> "轻量高速"
                normalized.contains("flash", ignoreCase = true) -> "Flash"
                normalized.contains("neon", ignoreCase = true) ||
                    normalized.contains("carbon", ignoreCase = true) ||
                    normalized.contains("pro", ignoreCase = true) -> "高阶推理"
                else -> "自定义"
            }
        }
    }

    /**
     * 各模型当前免费版（Free Tier）每日参考请求上限（RPD）。
     * Google 会按账号与算力动态调整免费额度，应用支持用户在设置页随时自定义与校准。
     */
    fun defaultFreeTierRpd(modelName: String): Int {
        val normalized = modelName.trim().removePrefix("models/").trim().lowercase()
        return when {
            normalized.contains("flash-lite") -> 100
            normalized == "gemini-3.6-flash" -> 50
            normalized == "gemini-3.8-flash" -> 20
            normalized.startsWith("gemini-4-") -> 20
            normalized.contains("flash") -> 20
            else -> 20
        }
    }

    /**
     * 规范化模型名称：支持用户填写任意现役自定义 Gemini 模型 ID（自动去除首尾空白及 `models/` 前缀）；
     * 若命中已停服/弃用的 Gemini 1.x / 2.0 / 2.5 旧模型或非法空值，自动平滑迁移至当前默认主力模型。
     */
    fun sanitizeModelName(raw: String?): String {
        val cleaned = raw.orEmpty()
            .trim()
            .removePrefix("models/")
            .trim()
        if (cleaned.isEmpty() || isDeprecatedLegacyModel(cleaned)) {
            return DEFAULT_MODEL
        }
        val safe = cleaned.filter { ch ->
            ch.isLetterOrDigit() || ch == '-' || ch == '.' || ch == '_'
        }
        return if (safe.isEmpty() || isDeprecatedLegacyModel(safe)) DEFAULT_MODEL else safe
    }
}

enum class GeminiBatchTier {
    RESTRICTED,
    LITE,
    STANDARD_FLASH,
    FLAGSHIP,
}

data class GeminiModelBatchProfile(
    val tier: GeminiBatchTier,
    val tierLabel: String,
    val batchOptions: List<Int>,
    val maxBatchCount: Int,
    val maxPasteExtractCards: Int,
    val outputTokenLimit: Int = 0,
) {
    fun readTimeoutMs(targetCardCount: Int): Int = when {
        targetCardCount <= 5 -> 60_000
        targetCardCount <= 10 -> 75_000
        targetCardCount <= 15 -> 95_000
        else -> 120_000
    }
}

data class GeminiModelDescriptor(
    val id: String,
    val displayName: String = "",
    val isFromLiveApi: Boolean = false,
    val outputTokenLimit: Int = 0,
    val inputTokenLimit: Int = 0,
)

enum class AiQuotaStatusLevel {
    HEALTHY,
    LOW,
    EXHAUSTED,
}

data class AiModelQuotaSnapshot(
    val modelId: String = GeminiModelOptions.DEFAULT_MODEL,
    val quotaDatePt: String = "",
    val usedToday: Int = 0,
    val dailyLimit: Int = GeminiModelOptions.defaultFreeTierRpd(GeminiModelOptions.DEFAULT_MODEL),
    val defaultReferenceLimit: Int = GeminiModelOptions.defaultFreeTierRpd(GeminiModelOptions.DEFAULT_MODEL),
    val isCustomLimit: Boolean = false,
    val hitRateLimitToday: Boolean = false,
) {
    val remainingToday: Int
        get() = if (hitRateLimitToday) 0 else (dailyLimit - usedToday).coerceAtLeast(0)

    val usageRatio: Float
        get() = when {
            hitRateLimitToday -> 1f
            dailyLimit <= 0 -> 1f
            else -> (usedToday.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f)
        }

    val statusLevel: AiQuotaStatusLevel
        get() = when {
            hitRateLimitToday || remainingToday <= 0 -> AiQuotaStatusLevel.EXHAUSTED
            remainingToday <= 3 || remainingToday.toFloat() / dailyLimit.coerceAtLeast(1) <= 0.20f ->
                AiQuotaStatusLevel.LOW
            else -> AiQuotaStatusLevel.HEALTHY
        }
}

data class CardQuiz(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

data class StudyCard(
    val id: String,
    val createdDate: String,
    val createdAtMillis: Long,
    val category: String,
    val targetTerm: String,
    val kanaReading: String,
    val meaningCn: String,
    val exampleSentence: String,
    val exampleKana: String,
    val exampleTranslation: String,
    val logicBreakdown: String,
    val quiz: CardQuiz,
    val isMastered: Boolean = false,
    val isFavorite: Boolean = false,
    val reviewCount: Int = 0,
    val wrongCount: Int = 0,
    val nextReviewDate: String = "",
    val lastReviewedDate: String = "",
    val personalNote: String = "",
    val updatedAtMillis: Long = 0L,
) {
    val effectiveUpdatedAtMillis: Long
        get() = maxOf(updatedAtMillis, createdAtMillis)
}

enum class HistoryFilter(val label: String) {
    ALL("全部"),
    DUE("到期复习"),
    MISTAKES("错题本"),
    PENDING("待复习"),
    MASTERED("已掌握"),
}

enum class AppTab(val route: String) {
    TODAY("today_cards"),
    FAVORITES("favorites_list"),
    HISTORY("history_review"),
    SETTINGS("settings_backup"),
}

data class ImportSummary(
    val addedCount: Int,
    val skippedCount: Int,
    val totalAfterImport: Int,
)

data class DailyLearningStat(
    val dateKey: String,
    val weekdayLabel: String,
    val shortDate: String,
    val totalCount: Int,
    val masteredCount: Int,
    val isToday: Boolean,
) {
    val masteryRatio: Float
        get() = if (totalCount == 0) 0f else (masteredCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

data class ScenarioMasteryStat(
    val scenario: StudyScenario,
    val totalCount: Int,
    val masteredCount: Int,
    val dueCount: Int,
) {
    val masteryRatio: Float
        get() = if (totalCount == 0) 0f else (masteredCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

data class ForecastDueDayStat(
    val dateKey: String,
    val weekdayLabel: String,
    val shortDate: String,
    val dueCount: Int,
    val isToday: Boolean,
)

data class LearningInsightsSnapshot(
    val totalLearnedCount: Int = 0,
    val totalMasteredCount: Int = 0,
    val activeLearningDays: Int = 0,
    val scenarioStats: List<ScenarioMasteryStat> = emptyList(),
    val upcomingSevenDaysDue: List<ForecastDueDayStat> = emptyList(),
    val topMistakeCards: List<StudyCard> = emptyList(),
) {
    val overallMasteryRatio: Float
        get() = if (totalLearnedCount == 0) 0f else (totalMasteredCount.toFloat() / totalLearnedCount.toFloat()).coerceIn(0f, 1f)

    val upcomingSevenDaysTotalDue: Int
        get() = upcomingSevenDaysDue.sumOf { it.dueCount }
}

data class DailySummaryResult(
    val headline: String,
    val reviewAdvice: String,
    val keyFocusPoints: List<String>,
    val jpClosingSentence: String,
    val jpClosingTranslation: String,
)

enum class AppThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色");

    companion object {
        fun fromNameOrDefault(name: String?): AppThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class AppLanguage(val label: String) {
    SYSTEM("跟随系统"),
    ZH("简体中文"),
    JA("日本語");

    companion object {
        fun fromNameOrDefault(name: String?): AppLanguage =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class ResolvedAppLanguage {
    ZH,
    JA,
}

enum class ReadingFontScale(val label: String, val multiplier: Float) {
    STANDARD("标准", 1.0f),
    LARGE("大字", 1.16f);

    companion object {
        fun fromNameOrDefault(name: String?): ReadingFontScale =
            entries.firstOrNull { it.name == name } ?: STANDARD
    }
}

enum class TtsSpeechSpeed(
    val label: String,
    val rate: Float,
    val rateBadge: String,
) {
    SLOW("慢速精听", 0.78f, "0.78×"),
    NATURAL("自然语感", 0.92f, "0.92×"),
    NATIVE("职场原速", 1.05f, "1.05×");

    companion object {
        fun fromNameOrDefault(name: String?): TtsSpeechSpeed =
            entries.firstOrNull { it.name == name } ?: NATURAL
    }
}

data class JapaneseVoiceOption(
    val id: String,
    val displayName: String,
    val qualityBadge: String,
    val isNetworkVoice: Boolean,
)

enum class TtsPlaybackMode(val label: String) {
    AUTO("AI 真人优先"),
    CLOUD_FREE("免 Key 云端"),
    SYSTEM_ONLY("仅本机引擎");

    companion object {
        fun fromNameOrDefault(name: String?): TtsPlaybackMode =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class GeminiTtsVoice(
    val voiceName: String,
    val displayName: String,
) {
    KORE("Kore", "Kore · 清晰自然女声（推荐）"),
    AOEDE("Aoede", "Aoede · 温和知性女声"),
    ZEPHYR("Zephyr", "Zephyr · 轻快通透女声"),
    PUCK("Puck", "Puck · 自然职场男声"),
    CHARON("Charon", "Charon · 沉稳低音男声");

    companion object {
        fun fromNameOrDefault(name: String?): GeminiTtsVoice =
            entries.firstOrNull { it.name == name || it.voiceName.equals(name, ignoreCase = true) } ?: KORE
    }
}

enum class DeckOrigin(val label: String) {
    BUILTIN("内置库"),
    CUSTOM("自建库"),
    PREFETCH("缓冲池"),
    PERSONAL("自主入库"),
}

enum class DeckSourceFilter(val label: String) {
    ALL("全部词库"),
    BUILTIN("内置词库"),
    CUSTOM("自建导入"),
    PREFETCH("AI 缓冲池"),
    PERSONAL("自主入库"),
}

enum class DeckStudyStatusFilter(val label: String) {
    ALL("全部状态"),
    UNLEARNED("未抽学"),
    LEARNED("已学过"),
}

data class DeckCatalogEntry(
    val normalizedKey: String,
    val card: StudyCard,
    val origin: DeckOrigin,
    val learnedCardId: String?,
    val isMastered: Boolean,
    val isFavorite: Boolean,
) {
    val isLearned: Boolean
        get() = learnedCardId != null
}

enum class FolderSyncStatus {
    UNBOUND,
    IDLE,
    SYNCING,
    SYNCED,
    PERMISSION_LOST,
    ERROR,
}

/**
 * 可随本地同步文件夹备份与恢复的非敏感常规设置。
 * 严格排除 `apiKey`（保存在独立的 `it_jp_cards_secrets`）以及设备相关的本机 TTS 音色 ID。
 */
data class SyncableSettings(
    val modelName: String = GeminiModelOptions.DEFAULT_MODEL,
    val dailyBatchCount: Int = GeminiModelOptions.DEFAULT_BATCH_COUNT,
    val selectedScenario: StudyScenario = StudyScenario.MIXED,
    val showKana: Boolean = true,
    val isRecallMaskEnabled: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val fontScale: ReadingFontScale = ReadingFontScale.STANDARD,
    val ttsSpeechSpeed: TtsSpeechSpeed = TtsSpeechSpeed.NATURAL,
    val ttsPlaybackMode: TtsPlaybackMode = TtsPlaybackMode.AUTO,
    val geminiTtsVoice: GeminiTtsVoice = GeminiTtsVoice.KORE,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val reminderSkipWhenCompleted: Boolean = true,
    val customDailyQuotaLimits: Map<String, Int> = emptyMap(),
)

enum class WidgetFeedMode(val label: String) {
    SMART_PRIORITY("智能优先"),
    DUE_ONLY("SRS 到期"),
    FAVORITES_ONLY("仅收藏夹"),
    MISTAKES_ONLY("错题本");

    companion object {
        fun fromNameOrDefault(name: String?): WidgetFeedMode =
            entries.firstOrNull { it.name == name } ?: SMART_PRIORITY
    }
}

enum class WidgetVisualStyle(val label: String) {
    STATIONERY("和纸微光"),
    HYPER_GLASS("轻透磨砂"),
    HIGH_CONTRAST("纯净高对比");

    companion object {
        fun fromNameOrDefault(name: String?): WidgetVisualStyle =
            entries.firstOrNull { it.name == name } ?: STATIONERY
    }
}

/**
 * 通勤盲听自动连播偏好（仅本机生效，不写入云端/文件夹同步快照）。
 */
data class CommuteAutoPlayConfig(
    val pendingOnly: Boolean = false,
    val repeatPerCard: Int = 1,
    val loopDeck: Boolean = false,
) {
    val safeRepeatPerCard: Int
        get() = repeatPerCard.coerceIn(1, 2)
}

enum class CommuteAutoPlayPhase {
    IDLE,
    SPEAKING_TERM,
    PAUSING_BETWEEN_PARTS,
    SPEAKING_EXAMPLE,
    ADVANCING,
}

/**
 * AI 单卡重生成的例句、剖析与微测验结果。
 */
data class RegeneratedCardContent(
    val exampleSentence: String,
    val exampleKana: String,
    val exampleTranslation: String,
    val logicBreakdown: String,
    val quiz: CardQuiz,
)

/**
 * 5 个后增 N2-N1 专题包的离线语音覆盖统计（方案 B：按需预缓 Gemini 真人语音）。
 */
data class TopicAudioPackSummary(
    val packId: String,
    val assetFileName: String,
    val cardCount: Int,
    val totalClips: Int,
    val bundledClips: Int,
    val cachedGeminiClips: Int,
) {
    val coveredClips: Int
        get() = (bundledClips + cachedGeminiClips).coerceAtMost(totalClips)

    val missingClips: Int
        get() = (totalClips - coveredClips).coerceAtLeast(0)

    val coverageRatio: Float
        get() = if (totalClips > 0) (coveredClips.toFloat() / totalClips.toFloat()).coerceIn(0f, 1f) else 1f

    val isFullyCovered: Boolean
        get() = totalClips > 0 && missingClips == 0
}

/**
 * 单个专题包正在执行按需 Gemini TTS 预缓时的实时进度。
 */
data class AudioPackPrecacheProgress(
    val packId: String,
    val completedClips: Int,
    val totalClips: Int,
    val newlyCachedClips: Int = 0,
    val skippedAlreadyCovered: Int = 0,
    val currentTerm: String = "",
    val isCancelling: Boolean = false,
) {
    val progressFraction: Float
        get() = if (totalClips > 0) (completedClips.toFloat() / totalClips.toFloat()).coerceIn(0f, 1f) else 0f
}

object ExpansionTopicPackIds {
    const val SRE_INCIDENT_SECURITY = "pack_01_sre_incident_security"
    const val KATAKANA_TRAPS = "pack_02_it_katakana_traps"
    const val QA_UAT_RELEASE = "pack_03_qa_uat_release"
    const val COLLOCATIONS_GRAMMAR = "pack_04_collocations_spec_grammar"
    const val NEGOTIATION_SES = "pack_05_negotiation_estimate_ses"

    val ORDERED_ASSET_SPECS: List<Pair<String, String>> = listOf(
        SRE_INCIDENT_SECURITY to "pack_01_sre_incident_security_115.json",
        KATAKANA_TRAPS to "pack_02_it_katakana_traps_85.json",
        QA_UAT_RELEASE to "pack_03_qa_uat_release_85.json",
        COLLOCATIONS_GRAMMAR to "pack_04_collocations_spec_grammar_86.json",
        NEGOTIATION_SES to "pack_05_negotiation_estimate_ses_80.json",
    )
}

