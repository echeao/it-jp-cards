package com.example

import com.example.data.AppLocaleManager
import com.example.model.AppLanguage
import com.example.model.CardQuiz
import com.example.model.ResolvedAppLanguage
import com.example.model.StudyCard
import com.example.viewmodel.HistorySrsStatusType
import com.example.viewmodel.StudyCardOperations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LocalizationUnitTest {

    @Test
    fun `AppLocaleManager resolve respects explicit ZH and JA regardless of system locale`() {
        assertEquals(
            ResolvedAppLanguage.ZH,
            AppLocaleManager.resolve(AppLanguage.ZH, Locale.JAPANESE),
        )
        assertEquals(
            ResolvedAppLanguage.JA,
            AppLocaleManager.resolve(AppLanguage.JA, Locale.SIMPLIFIED_CHINESE),
        )
    }

    @Test
    fun `AppLocaleManager resolve follows Japanese system locale and defaults other locales to ZH`() {
        assertEquals(
            ResolvedAppLanguage.JA,
            AppLocaleManager.resolve(AppLanguage.SYSTEM, Locale.JAPANESE),
        )
        assertEquals(
            ResolvedAppLanguage.JA,
            AppLocaleManager.resolve(AppLanguage.SYSTEM, Locale.JAPAN),
        )
        assertEquals(
            ResolvedAppLanguage.ZH,
            AppLocaleManager.resolve(AppLanguage.SYSTEM, Locale.SIMPLIFIED_CHINESE),
        )
        assertEquals(
            ResolvedAppLanguage.ZH,
            AppLocaleManager.resolve(AppLanguage.SYSTEM, Locale.US),
        )
    }

    @Test
    fun `AppLanguage fromNameOrDefault falls back safely to SYSTEM`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromNameOrDefault("SYSTEM"))
        assertEquals(AppLanguage.ZH, AppLanguage.fromNameOrDefault("ZH"))
        assertEquals(AppLanguage.JA, AppLanguage.fromNameOrDefault("JA"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromNameOrDefault("UNKNOWN"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromNameOrDefault(null))
    }

    @Test
    fun `AppLocaleManager maps resolved language to expected Locale and model badges`() {
        assertEquals(Locale.SIMPLIFIED_CHINESE, AppLocaleManager.toLocale(ResolvedAppLanguage.ZH))
        assertEquals(Locale.JAPANESE, AppLocaleManager.toLocale(ResolvedAppLanguage.JA))
        assertEquals(
            R.string.model_badge_recommended_main,
            AppLocaleManager.modelBadgeRes("gemini-3.8-flash"),
        )
        assertEquals(
            R.string.model_badge_custom,
            AppLocaleManager.modelBadgeRes("custom-model-v1"),
        )
    }

    @Test
    fun `StudyCardOperations formats history dates SRS labels and weekly weekdays in Japanese`() {
        val todayKey = "2026-11-29"
        val yesterdayKey = "2026-11-28"
        val cardToday = sampleCard(
            id = "c1",
            createdDate = todayKey,
            isMastered = true,
            nextReviewDate = "2026-12-01",
            reviewCount = 2,
        )
        val cardYesterday = sampleCard(
            id = "c2",
            createdDate = yesterdayKey,
            isMastered = false,
            nextReviewDate = "2026-11-27",
            reviewCount = 1,
        )

        val jaGroups = StudyCardOperations.groupHistoryCardsByDate(
            cards = listOf(cardToday, cardYesterday),
            todayDate = todayKey,
            language = ResolvedAppLanguage.JA,
        )
        assertEquals(2, jaGroups.size)
        assertTrue(jaGroups[0].displayLabel.contains("今日"))
        assertTrue(jaGroups[1].displayLabel.contains("昨日"))

        val srsUpcomingJa = StudyCardOperations.buildSrsStatusInfo(cardToday, todayKey, ResolvedAppLanguage.JA)
        assertEquals(HistorySrsStatusType.SCHEDULED, srsUpcomingJa.type)
        assertTrue(srsUpcomingJa.label.contains("日後"))

        val srsOverdueJa = StudyCardOperations.buildSrsStatusInfo(cardYesterday, todayKey, ResolvedAppLanguage.JA)
        assertEquals(HistorySrsStatusType.DUE, srsOverdueJa.type)
        assertTrue(srsOverdueJa.label.contains("超過"))

        val weeklyJa = StudyCardOperations.computeWeeklyStats(
            allCards = listOf(cardToday, cardYesterday),
            todayDate = todayKey,
            language = ResolvedAppLanguage.JA,
        )
        assertEquals(7, weeklyJa.lastSevenDaysStats.size)
        assertEquals("今", weeklyJa.lastSevenDaysStats.last().weekdayLabel)
        // 2026-11-28 is Saturday -> "土" in Japanese weekday map
        assertEquals("土", weeklyJa.lastSevenDaysStats[5].weekdayLabel)
    }

    private fun sampleCard(
        id: String,
        createdDate: String,
        isMastered: Boolean,
        nextReviewDate: String,
        reviewCount: Int,
    ): StudyCard = StudyCard(
        id = id,
        createdDate = createdDate,
        createdAtMillis = 1700000000000L,
        category = "仕様書・条件整理",
        targetTerm = "影響範囲",
        kanaReading = "えいきょうはんい",
        meaningCn = "影响范围",
        exampleSentence = "修正の影響範囲を確認します。",
        exampleKana = "しゅうせいのえいきょうはんいをかくにんします。",
        exampleTranslation = "确认修改的影响范围。",
        logicBreakdown = "用于变更评估。",
        quiz = CardQuiz(
            question = "含义是？",
            options = listOf("影响范围", "发布时间", "测试环境"),
            correctIndex = 0,
            explanation = "表示影响范围。",
        ),
        isMastered = isMastered,
        nextReviewDate = nextReviewDate,
        reviewCount = reviewCount,
    )
}
