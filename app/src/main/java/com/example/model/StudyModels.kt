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
    const val DEFAULT_MODEL = "gemini-3.5-flash-lite"

    val supportedModels: List<String> = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash",
        "gemini-3.6-flash",
        "gemini-4-hydrogen",
    )

    val batchCounts: List<Int> = listOf(1, 3, 5)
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
)

enum class HistoryFilter(val label: String) {
    ALL("全部"),
    PENDING("待复习"),
    MASTERED("已掌握"),
}

enum class AppTab(val route: String) {
    TODAY("today_cards"),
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

enum class ReadingFontScale(val label: String, val multiplier: Float) {
    STANDARD("标准", 1.0f),
    LARGE("大字", 1.16f);

    companion object {
        fun fromNameOrDefault(name: String?): ReadingFontScale =
            entries.firstOrNull { it.name == name } ?: STANDARD
    }
}
