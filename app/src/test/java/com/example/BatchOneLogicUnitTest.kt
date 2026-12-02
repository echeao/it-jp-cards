package com.example

import com.example.data.ImagePayloadEncoder
import com.example.model.CardQuiz
import com.example.model.ResolvedAppLanguage
import com.example.model.StudyCard
import com.example.reminder.DailyReminderScheduler
import com.example.reminder.ReminderNotificationHelper
import java.util.Calendar
import com.example.viewmodel.StudyCardOperations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 第一批增强能力的纯 JVM 单元测试（无网络/Robolectric 依赖，可在离线容器直接运行）：
 * 1. 图片安全下采样倍数（ImagePayloadEncoder.computeInSampleSize）；
 * 2. 智能每日提醒状态评估与达标免打扰逻辑（ReminderNotificationHelper.evaluateSmartReminder）；
 * 3. SRS 柔和降级（答错折半、手动取消退 1 阶）与恢复间隔验证；
 * 4. 学习洞察聚合（4 大场景分布、未来 7 天 SRS 到期负荷、高频易错词 Top 5）。
 */
class BatchOneLogicUnitTest {

    @Test
    fun `computeInSampleSize returns safe power-of-two ratios`() {
        assertEquals(1, ImagePayloadEncoder.computeInSampleSize(800, 600, maxLongEdgePx = 1600))
        assertEquals(1, ImagePayloadEncoder.computeInSampleSize(1600, 1200, maxLongEdgePx = 1600))
        assertEquals(2, ImagePayloadEncoder.computeInSampleSize(3200, 1800, maxLongEdgePx = 1600))
        assertEquals(4, ImagePayloadEncoder.computeInSampleSize(6400, 4800, maxLongEdgePx = 1600))
        assertEquals(1, ImagePayloadEncoder.computeInSampleSize(0, 0, maxLongEdgePx = 1600))
    }

    @Test
    fun `computeTargetSize caps normal images at 1600px and preserves readable short edge for tall rolling screenshots`() {
        // Normal aspect ratios (<= 2.5)
        assertEquals(1200 to 900, ImagePayloadEncoder.computeTargetSize(1200, 900))
        assertEquals(1600 to 900, ImagePayloadEncoder.computeTargetSize(3200, 1800))

        // Tall rolling screenshot 1080x7000 (aspect ratio ~6.48 > 2.5):
        // Old logic crushed width to ~247px; new logic keeps width ~494px & height 3200px within pixel budget
        val (tallW, tallH) = ImagePayloadEncoder.computeTargetSize(1080, 7000)
        assertTrue("Expected short edge >= 450px for legible kanji/kana, got $tallW", tallW >= 450)
        assertEquals(3200, tallH)
        assertTrue(tallW.toLong() * tallH.toLong() <= 1600L * 1600L)

        // Moderate tall screenshot 1080x3000: scaled by pixel budget (~960x2667)
        val (midW, midH) = ImagePayloadEncoder.computeTargetSize(1080, 3000)
        assertTrue("Expected readable width >= 900px, got $midW", midW >= 900)
        assertTrue(midH in 2500..2700)
        assertTrue(midW.toLong() * midH.toLong() <= 1600L * 1600L + 5000L)

        // Small tall screenshot 500x2000 fits inside pixel budget & 3200px long edge without downscaling
        assertEquals(500 to 2000, ImagePayloadEncoder.computeTargetSize(500, 2000))
    }

    @Test
    fun `evaluateSmartReminder skips quietly when today completed and no due cards`() {
        val today = "2026-06-15"
        val completed = listOf(
            card("c1", "切り分け", createdDate = today, isMastered = true, nextReviewDate = "2026-06-22"),
            card("c2", "差し戻し", createdDate = today, isMastered = true, nextReviewDate = "2026-06-22"),
        )

        val quiet = ReminderNotificationHelper.evaluateSmartReminder(
            cards = completed,
            todayDate = today,
            skipWhenCompleted = true,
            isTest = false,
        )
        assertTrue(quiet.isTodayCompleted)
        assertTrue(quiet.shouldSkip)
        assertFalse(quiet.opensDueReview)

        val quietDisabled = ReminderNotificationHelper.evaluateSmartReminder(
            cards = completed,
            todayDate = today,
            skipWhenCompleted = false,
            isTest = false,
        )
        assertFalse(quietDisabled.shouldSkip)

        val testOverride = ReminderNotificationHelper.evaluateSmartReminder(
            cards = completed,
            todayDate = today,
            skipWhenCompleted = true,
            isTest = true,
        )
        assertFalse(testOverride.shouldSkip)
    }

    @Test
    fun `evaluateSmartReminder routes to due review when overdue cards exist even if today mastered`() {
        val today = "2026-06-15"
        val mixed = listOf(
            card("c1", "切り分け", createdDate = today, isMastered = true, nextReviewDate = "2026-06-22"),
            card("due1", "巻き戻し", createdDate = "2026-06-08", isMastered = true, nextReviewDate = today),
        )

        val snap = ReminderNotificationHelper.evaluateSmartReminder(
            cards = mixed,
            todayDate = today,
            skipWhenCompleted = true,
            isTest = false,
        )
        assertFalse(snap.shouldSkip)
        assertTrue(snap.opensDueReview)
        assertEquals(1, snap.dueCount)
        assertEquals(0, snap.todayPending)
    }

    @Test
    fun `soft SRS backoff halves reviewCount on wrong answer and steps back by 1 on manual pending`() {
        assertEquals(0, StudyCardOperations.computeSoftBackoffReviewCount(0, isWrongAnswer = true))
        assertEquals(0, StudyCardOperations.computeSoftBackoffReviewCount(1, isWrongAnswer = true))
        assertEquals(1, StudyCardOperations.computeSoftBackoffReviewCount(2, isWrongAnswer = true))
        assertEquals(1, StudyCardOperations.computeSoftBackoffReviewCount(3, isWrongAnswer = true))
        assertEquals(2, StudyCardOperations.computeSoftBackoffReviewCount(4, isWrongAnswer = true))
        assertEquals(2, StudyCardOperations.computeSoftBackoffReviewCount(5, isWrongAnswer = true))

        assertEquals(0, StudyCardOperations.computeSoftBackoffReviewCount(1, isWrongAnswer = false))
        assertEquals(1, StudyCardOperations.computeSoftBackoffReviewCount(2, isWrongAnswer = false))
        assertEquals(4, StudyCardOperations.computeSoftBackoffReviewCount(5, isWrongAnswer = false))

        val veteran = card(
            id = "v1",
            term = "手戻り",
            createdDate = "2026-05-01",
            isMastered = true,
            reviewCount = 5,
            nextReviewDate = "2026-06-15",
        )
        val wrong = StudyCardOperations.scheduleOnPendingOrWrong(
            card = veteran,
            todayDate = "2026-06-15",
            incrementWrong = true,
        )
        assertFalse(wrong.isMastered)
        assertEquals(2, wrong.reviewCount)
        assertEquals(1, wrong.wrongCount)
        assertEquals("2026-06-15", wrong.nextReviewDate)

        // 柔和降级后再次掌握：reviewCount 2 -> 3，对应 7 天间隔而非回到 1 天
        val recovered = StudyCardOperations.scheduleOnMastered(wrong, todayDate = "2026-06-15")
        assertTrue(recovered.isMastered)
        assertEquals(3, recovered.reviewCount)
        assertEquals("2026-06-22", recovered.nextReviewDate)

        val manualUnmaster = StudyCardOperations.scheduleOnPendingOrWrong(
            card = veteran,
            todayDate = "2026-06-15",
            incrementWrong = false,
        )
        assertFalse(manualUnmaster.isMastered)
        assertEquals(4, manualUnmaster.reviewCount)
        assertEquals(0, manualUnmaster.wrongCount)
    }

    @Test
    fun `computeLearningInsights aggregates scenarios, 7-day forecast, and top 5 mistakes`() {
        val today = "2026-06-15"
        val cards = listOf(
            card("a1", "切り分け", category = "障害報告・原因分析", createdDate = "2026-06-10", isMastered = true, wrongCount = 1, nextReviewDate = today),
            card("a2", "差し戻し", category = "コードコメント・設計書", createdDate = "2026-06-11", isMastered = false, wrongCount = 5, nextReviewDate = "2026-06-16"),
            card("a3", "認識齟齬", category = "Teams 仕様確認", createdDate = "2026-06-12", isMastered = true, wrongCount = 3, nextReviewDate = "2026-06-17"),
            card("a4", "境界値", category = "仕様書読解（条件分岐・例外処理）", createdDate = today, isMastered = true, wrongCount = 0, nextReviewDate = "2026-06-20"),
            card("a5", "巻き戻し", category = "障害報告・原因分析", createdDate = today, isMastered = false, wrongCount = 2, nextReviewDate = "2026-06-14"),
            card("a6", "横展開", category = "Teams 仕様確認", createdDate = "2026-06-13", isMastered = false, wrongCount = 4, nextReviewDate = "2026-06-25"),
            card("a7", "暫定対処", category = "障害報告・原因分析", createdDate = "2026-06-14", isMastered = false, wrongCount = 1, nextReviewDate = "2026-06-18"),
        )

        val insights = StudyCardOperations.computeLearningInsights(cards, todayDate = today, language = ResolvedAppLanguage.ZH)
        assertEquals(7, insights.totalLearnedCount)
        assertEquals(3, insights.totalMasteredCount)
        assertEquals(6, insights.activeLearningDays)
        assertEquals(4, insights.scenarioStats.size)
        assertEquals(7, insights.upcomingSevenDaysDue.size)
        // Today (2026-06-15) includes a1 (due today) + a5 (overdue 2026-06-14)
        assertEquals(2, insights.upcomingSevenDaysDue[0].dueCount)
        assertEquals(1, insights.upcomingSevenDaysDue[1].dueCount) // 2026-06-16 (a2)
        assertEquals(1, insights.upcomingSevenDaysDue[2].dueCount) // 2026-06-17 (a3)
        assertEquals(1, insights.upcomingSevenDaysDue[3].dueCount) // 2026-06-18 (a7)
        assertEquals(1, insights.upcomingSevenDaysDue[5].dueCount) // 2026-06-20 (a4)
        // Top 5 mistakes sorted by wrongCount desc (capped at 5)
        assertEquals(5, insights.topMistakeCards.size)
        assertEquals(listOf("a2", "a6", "a3", "a5"), insights.topMistakeCards.take(4).map { it.id })
    }

    private fun card(
        id: String,
        term: String,
        category: String = "障害報告・原因分析",
        createdDate: String = "2026-06-15",
        isMastered: Boolean = false,
        reviewCount: Int = 0,
        wrongCount: Int = 0,
        nextReviewDate: String = createdDate,
    ): StudyCard = StudyCard(
        id = id,
        createdDate = createdDate,
        createdAtMillis = 1_700_000_000_000L,
        category = category,
        targetTerm = term,
        kanaReading = "テスト",
        meaningCn = "测试词义",
        exampleSentence = "テストの例文です。",
        exampleKana = "てすとのれいぶんです。",
        exampleTranslation = "这是测试例句。",
        logicBreakdown = "用于验证单元测试。",
        quiz = CardQuiz(
            question = "测试题",
            options = listOf("A", "B", "C"),
            correctIndex = 0,
            explanation = "解析",
        ),
        isMastered = isMastered,
        reviewCount = reviewCount,
        wrongCount = wrongCount,
        nextReviewDate = nextReviewDate,
    )

    @Test
    fun `DailyReminderScheduler computeNextTriggerMillis schedules same day when future and rolls to tomorrow when past or forced`() {
        val baseNow = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 2, 20, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val sameDayTrigger = DailyReminderScheduler.computeNextTriggerMillis(
            hour = 21,
            minute = 30,
            nowMillis = baseNow,
            forceTomorrow = false,
        )
        val sameDayCal = Calendar.getInstance().apply { timeInMillis = sameDayTrigger }
        assertEquals(2, sameDayCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(21, sameDayCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, sameDayCal.get(Calendar.MINUTE))

        val pastTimeTrigger = DailyReminderScheduler.computeNextTriggerMillis(
            hour = 19,
            minute = 45,
            nowMillis = baseNow,
            forceTomorrow = false,
        )
        val pastCal = Calendar.getInstance().apply { timeInMillis = pastTimeTrigger }
        assertEquals(3, pastCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(19, pastCal.get(Calendar.HOUR_OF_DAY))

        val forcedTomorrowTrigger = DailyReminderScheduler.computeNextTriggerMillis(
            hour = 21,
            minute = 30,
            nowMillis = baseNow,
            forceTomorrow = true,
        )
        val forcedCal = Calendar.getInstance().apply { timeInMillis = forcedTomorrowTrigger }
        assertEquals(3, forcedCal.get(Calendar.DAY_OF_MONTH))
    }
}
