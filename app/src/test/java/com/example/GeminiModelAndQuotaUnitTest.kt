package com.example

import com.example.data.AiQuotaLedger
import com.example.model.AiQuotaStatusLevel
import com.example.model.GeminiModelOptions
import com.example.ui.components.StationeryToastTone
import com.example.ui.components.resolveToastTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 纯 JVM 单元测试（不依赖 Robolectric 下载）：
 * 覆盖 Gemini 模型迁移/清洗/参考额度、按太平洋时间重置的每日免费额度账本与低额度告警分类。
 */
class GeminiModelAndQuotaUnitTest {

    @Test
    fun `retired 1_x and 2_x models migrate to active default while active and custom models are preserved`() {
        assertEquals("gemini-3.8-flash", GeminiModelOptions.DEFAULT_MODEL)
        assertTrue(GeminiModelOptions.isDeprecatedLegacyModel("gemini-2.5-flash"))
        assertTrue(GeminiModelOptions.isDeprecatedLegacyModel("gemini-2.5-pro"))
        assertTrue(GeminiModelOptions.isDeprecatedLegacyModel("gemini-2.5-flash-lite"))
        assertTrue(GeminiModelOptions.isDeprecatedLegacyModel("gemini-2.0-flash"))
        assertTrue(GeminiModelOptions.isDeprecatedLegacyModel("models/gemini-1.5-pro"))

        assertEquals(GeminiModelOptions.DEFAULT_MODEL, GeminiModelOptions.sanitizeModelName("gemini-2.5-flash"))
        assertEquals(GeminiModelOptions.DEFAULT_MODEL, GeminiModelOptions.sanitizeModelName("gemini-2.0-flash"))
        assertEquals(GeminiModelOptions.DEFAULT_MODEL, GeminiModelOptions.sanitizeModelName("   "))

        assertFalse(GeminiModelOptions.isDeprecatedLegacyModel("gemini-3.8-flash"))
        assertFalse(GeminiModelOptions.isDeprecatedLegacyModel("gemini-3.5-flash-lite"))
        assertFalse(GeminiModelOptions.isDeprecatedLegacyModel("gemini-3.6-flash"))
        assertFalse(GeminiModelOptions.isDeprecatedLegacyModel("gemini-4-hydrogen"))
        assertFalse(GeminiModelOptions.isDeprecatedLegacyModel("gemini-4-neon"))

        assertEquals("gemini-3.5-flash-lite", GeminiModelOptions.sanitizeModelName("gemini-3.5-flash-lite"))
        assertEquals("gemini-3.8-flash-custom", GeminiModelOptions.sanitizeModelName("  models/gemini-3.8-flash-custom  "))
    }

    @Test
    fun `reference free tier RPD differentiates flash-lite 3_6-flash and 3_8-flash`() {
        assertEquals(100, GeminiModelOptions.defaultFreeTierRpd("gemini-3.5-flash-lite"))
        assertEquals(50, GeminiModelOptions.defaultFreeTierRpd("gemini-3.6-flash"))
        assertEquals(20, GeminiModelOptions.defaultFreeTierRpd("gemini-3.8-flash"))
        assertEquals(20, GeminiModelOptions.defaultFreeTierRpd("gemini-4-neon"))
    }

    @Test
    fun `quota ledger isolates models saturates on 429 rolls over PT date and keeps custom limits`() {
        var ledger = AiQuotaLedger(quotaDatePt = "2026-11-28")
        ledger = ledger.recordSuccess("gemini-3.8-flash", "2026-11-28")
        ledger = ledger.recordSuccess("gemini-3.5-flash-lite", "2026-11-28")

        val flashSnap = ledger.snapshotFor("gemini-3.8-flash", "2026-11-28")
        val liteSnap = ledger.snapshotFor("gemini-3.5-flash-lite", "2026-11-28")
        assertEquals(1, flashSnap.usedToday)
        assertEquals(19, flashSnap.remainingToday)
        assertEquals(AiQuotaStatusLevel.HEALTHY, flashSnap.statusLevel)
        assertEquals(1, liteSnap.usedToday)
        assertEquals(99, liteSnap.remainingToday)

        // 自定义上限并推进至低额度区间
        ledger = ledger.setCustomDailyLimit("gemini-3.8-flash", 5, "2026-11-28")
        repeat(3) {
            ledger = ledger.recordSuccess("gemini-3.8-flash", "2026-11-28")
        }
        val lowSnap = ledger.snapshotFor("gemini-3.8-flash", "2026-11-28")
        assertEquals(4, lowSnap.usedToday)
        assertEquals(1, lowSnap.remainingToday)
        assertTrue(lowSnap.isCustomLimit)
        assertEquals(AiQuotaStatusLevel.LOW, lowSnap.statusLevel)

        // 命中 429 自动将剩余校准为 0
        ledger = ledger.recordRateLimitHit("gemini-3.8-flash", "2026-11-28")
        val exhaustedSnap = ledger.snapshotFor("gemini-3.8-flash", "2026-11-28")
        assertEquals(0, exhaustedSnap.remainingToday)
        assertTrue(exhaustedSnap.hitRateLimitToday)
        assertEquals(AiQuotaStatusLevel.EXHAUSTED, exhaustedSnap.statusLevel)

        // 手动校准已用次数可解除 429 锁定
        ledger = ledger.setUsedCount("gemini-3.8-flash", 2, "2026-11-28")
        val calibratedSnap = ledger.snapshotFor("gemini-3.8-flash", "2026-11-28")
        assertEquals(2, calibratedSnap.usedToday)
        assertEquals(3, calibratedSnap.remainingToday)
        assertFalse(calibratedSnap.hitRateLimitToday)

        // 跨太平洋时间午夜后：使用计数归零，但自定义上限持久保留
        val nextDaySnap = ledger.snapshotFor("gemini-3.8-flash", "2026-11-29")
        assertEquals(0, nextDaySnap.usedToday)
        assertEquals(5, nextDaySnap.dailyLimit)
        assertEquals(5, nextDaySnap.remainingToday)
        assertTrue(nextDaySnap.isCustomLimit)

        // 传 null 恢复默认参考上限
        val restored = ledger.setCustomDailyLimit("gemini-3.8-flash", null, "2026-11-29")
        val restoredSnap = restored.snapshotFor("gemini-3.8-flash", "2026-11-29")
        assertEquals(20, restoredSnap.dailyLimit)
        assertFalse(restoredSnap.isCustomLimit)
    }

    @Test
    fun `stationery toast tone maps low quota and 429 rate-limit messages to WARNING`() {
        assertEquals(
            StationeryToastTone.WARNING,
            resolveToastTone("今日免费额度偏低：gemini-3.8-flash 仅剩 2/20 次"),
        )
        assertEquals(
            StationeryToastTone.WARNING,
            resolveToastTone("当前模型今日免费额度已用尽（20/20），建议切换 Flash-Lite"),
        )
        assertEquals(
            StationeryToastTone.WARNING,
            resolveToastTone("触发 429 频率或每日额度限制，已自动将剩余次数校准为 0"),
        )
    }
}
