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

    @Test
    fun `resolveBatchProfile adapts tiers by model capability and outputTokenLimit without false mini match`() {
        assertEquals(5, GeminiModelOptions.DEFAULT_BATCH_COUNT)
        assertEquals(listOf(5, 10, 15), GeminiModelOptions.batchCounts)

        // 标准主力模型不应因名称 "gemini" 包含 "mini" 而误判为轻量档
        val flashProfile = GeminiModelOptions.resolveBatchProfile("gemini-3.8-flash")
        assertEquals(com.example.model.GeminiBatchTier.STANDARD_FLASH, flashProfile.tier)
        assertEquals(listOf(5, 10, 15), flashProfile.batchOptions)
        assertEquals(15, flashProfile.maxBatchCount)
        assertEquals(12, flashProfile.maxPasteExtractCards)
        assertEquals(60_000, flashProfile.readTimeoutMs(5))
        assertEquals(75_000, flashProfile.readTimeoutMs(10))
        assertEquals(95_000, flashProfile.readTimeoutMs(15))

        // 轻量高速模型
        val liteProfile = GeminiModelOptions.resolveBatchProfile("gemini-3.5-flash-lite")
        assertEquals(com.example.model.GeminiBatchTier.LITE, liteProfile.tier)
        assertEquals(listOf(5, 8, 12), liteProfile.batchOptions)
        assertEquals(12, liteProfile.maxBatchCount)
        assertEquals(10, liteProfile.maxPasteExtractCards)

        // 旗舰精解模型
        val flagshipProfile = GeminiModelOptions.resolveBatchProfile("gemini-4-neon")
        assertEquals(com.example.model.GeminiBatchTier.FLAGSHIP, flagshipProfile.tier)
        assertEquals(listOf(5, 10, 20), flagshipProfile.batchOptions)
        assertEquals(20, flagshipProfile.maxBatchCount)
        assertEquals(15, flagshipProfile.maxPasteExtractCards)
        assertEquals(120_000, flagshipProfile.readTimeoutMs(20))

        // 实时探测到低输出上限（<= 16K）时自动收紧至受限档
        val liveDescriptors = listOf(
            com.example.model.GeminiModelDescriptor(
                id = "gemini-3.8-flash",
                displayName = "Gemini 3.8 Flash",
                isFromLiveApi = true,
                outputTokenLimit = 8192,
            ),
        )
        val restrictedProfile = GeminiModelOptions.resolveBatchProfile("gemini-3.8-flash", liveDescriptors)
        assertEquals(com.example.model.GeminiBatchTier.RESTRICTED, restrictedProfile.tier)
        assertEquals(listOf(5, 8, 10), restrictedProfile.batchOptions)
        assertEquals(10, restrictedProfile.maxBatchCount)
        assertEquals("8K out", GeminiModelOptions.formatOutputTokenBadge(8192))

        // 档位切换与旧值迁移归一化
        assertEquals(5, GeminiModelOptions.normalizeBatchCount(1, flashProfile))
        assertEquals(5, GeminiModelOptions.normalizeBatchCount(3, flashProfile))
        assertEquals(15, GeminiModelOptions.normalizeBatchCount(20, flashProfile))
        assertEquals(12, GeminiModelOptions.normalizeBatchCount(15, liteProfile))
        assertEquals(8, GeminiModelOptions.normalizeBatchCount(10, liteProfile))
    }
}
