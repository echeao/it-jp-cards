package com.example.data

import com.example.model.AiModelQuotaSnapshot
import com.example.model.GeminiModelOptions
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 按模型维度隔离的每日免费额度本地账本。
 * 遵循 Google AI Studio 官方规则，按太平洋时间（America/Los_Angeles）午夜 00:00 自动归零当日已用次数，
 * 同时永久保留用户为各模型手动设定的每日上限（customDailyLimits）。
 */
data class AiQuotaLedger(
    val quotaDatePt: String,
    val usedByModel: Map<String, Int> = emptyMap(),
    val rateLimitedModels: Set<String> = emptySet(),
    val customDailyLimits: Map<String, Int> = emptyMap(),
) {
    fun normalizedForDate(currentPtDate: String): AiQuotaLedger {
        if (quotaDatePt == currentPtDate) return this
        return copy(
            quotaDatePt = currentPtDate,
            usedByModel = emptyMap(),
            rateLimitedModels = emptySet(),
        )
    }

    fun snapshotFor(
        rawModelId: String,
        currentPtDate: String = AiQuotaTracker.currentPacificDateString(),
    ): AiModelQuotaSnapshot {
        val normalized = normalizedForDate(currentPtDate)
        val modelId = GeminiModelOptions.sanitizeModelName(rawModelId)
        val referenceLimit = GeminiModelOptions.defaultFreeTierRpd(modelId)
        val customLimit = normalized.customDailyLimits[modelId]?.takeIf { it > 0 }
        val effectiveLimit = customLimit ?: referenceLimit
        val used = (normalized.usedByModel[modelId] ?: 0).coerceAtLeast(0)
        val hit429 = modelId in normalized.rateLimitedModels
        return AiModelQuotaSnapshot(
            modelId = modelId,
            quotaDatePt = normalized.quotaDatePt,
            usedToday = used,
            dailyLimit = effectiveLimit,
            defaultReferenceLimit = referenceLimit,
            isCustomLimit = customLimit != null,
            hitRateLimitToday = hit429,
        )
    }

    fun recordSuccess(
        rawModelId: String,
        currentPtDate: String = AiQuotaTracker.currentPacificDateString(),
    ): AiQuotaLedger {
        val normalized = normalizedForDate(currentPtDate)
        val modelId = GeminiModelOptions.sanitizeModelName(rawModelId)
        val nextUsed = (normalized.usedByModel[modelId] ?: 0).coerceAtLeast(0) + 1
        return normalized.copy(
            usedByModel = normalized.usedByModel + (modelId to nextUsed),
            rateLimitedModels = normalized.rateLimitedModels - modelId,
        )
    }

    fun recordRateLimitHit(
        rawModelId: String,
        currentPtDate: String = AiQuotaTracker.currentPacificDateString(),
    ): AiQuotaLedger {
        val normalized = normalizedForDate(currentPtDate)
        val modelId = GeminiModelOptions.sanitizeModelName(rawModelId)
        val effectiveLimit = normalized.customDailyLimits[modelId]?.takeIf { it > 0 }
            ?: GeminiModelOptions.defaultFreeTierRpd(modelId)
        val currentUsed = (normalized.usedByModel[modelId] ?: 0).coerceAtLeast(0)
        return normalized.copy(
            usedByModel = normalized.usedByModel + (modelId to maxOf(currentUsed, effectiveLimit)),
            rateLimitedModels = normalized.rateLimitedModels + modelId,
        )
    }

    fun setCustomDailyLimit(
        rawModelId: String,
        dailyLimit: Int?,
        currentPtDate: String = AiQuotaTracker.currentPacificDateString(),
    ): AiQuotaLedger {
        val normalized = normalizedForDate(currentPtDate)
        val modelId = GeminiModelOptions.sanitizeModelName(rawModelId)
        val nextLimits = if (dailyLimit == null || dailyLimit <= 0) {
            normalized.customDailyLimits - modelId
        } else {
            val clamped = dailyLimit.coerceIn(1, MAX_DAILY_LIMIT)
            normalized.customDailyLimits + (modelId to clamped)
        }
        val effectiveLimit = nextLimits[modelId] ?: GeminiModelOptions.defaultFreeTierRpd(modelId)
        val used = normalized.usedByModel[modelId] ?: 0
        val nextRateLimited = if (used < effectiveLimit) {
            normalized.rateLimitedModels - modelId
        } else {
            normalized.rateLimitedModels
        }
        return normalized.copy(
            customDailyLimits = nextLimits,
            rateLimitedModels = nextRateLimited,
        )
    }

    fun setUsedCount(
        rawModelId: String,
        usedCount: Int,
        currentPtDate: String = AiQuotaTracker.currentPacificDateString(),
    ): AiQuotaLedger {
        val normalized = normalizedForDate(currentPtDate)
        val modelId = GeminiModelOptions.sanitizeModelName(rawModelId)
        val safeUsed = usedCount.coerceIn(0, MAX_DAILY_LIMIT)
        val nextUsedMap = if (safeUsed == 0) {
            normalized.usedByModel - modelId
        } else {
            normalized.usedByModel + (modelId to safeUsed)
        }
        return normalized.copy(
            usedByModel = nextUsedMap,
            rateLimitedModels = normalized.rateLimitedModels - modelId,
        )
    }

    companion object {
        const val MAX_DAILY_LIMIT = 10_000

        fun empty(currentPtDate: String = AiQuotaTracker.currentPacificDateString()): AiQuotaLedger =
            AiQuotaLedger(quotaDatePt = currentPtDate)
    }
}

object AiQuotaTracker {
    private const val PACIFIC_TIME_ZONE_ID = "America/Los_Angeles"

    fun currentPacificDateString(nowMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(PACIFIC_TIME_ZONE_ID)
        }
        return formatter.format(Date(nowMillis))
    }

    fun encodeLedger(ledger: AiQuotaLedger): String {
        val root = JSONObject().apply {
            put("quota_date_pt", ledger.quotaDatePt)
            val usedObj = JSONObject()
            ledger.usedByModel.forEach { (k, v) ->
                if (k.isNotBlank() && v > 0) usedObj.put(k, v)
            }
            put("used_by_model", usedObj)

            val rateLimitedArr = JSONArray()
            ledger.rateLimitedModels.forEach { model ->
                if (model.isNotBlank()) rateLimitedArr.put(model)
            }
            put("rate_limited_models", rateLimitedArr)

            val customLimitsObj = JSONObject()
            ledger.customDailyLimits.forEach { (k, v) ->
                if (k.isNotBlank() && v > 0) customLimitsObj.put(k, v)
            }
            put("custom_daily_limits", customLimitsObj)
        }
        return root.toString()
    }

    fun decodeLedger(
        rawJson: String?,
        currentPtDate: String = currentPacificDateString(),
    ): AiQuotaLedger {
        if (rawJson.isNullOrBlank()) {
            return AiQuotaLedger.empty(currentPtDate)
        }
        return runCatching {
            val root = JSONObject(rawJson)
            val storedDate = root.optString("quota_date_pt", "").trim()
            val usedMap = linkedMapOf<String, Int>()
            val usedObj = root.optJSONObject("used_by_model")
            if (usedObj != null) {
                val keys = usedObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val count = usedObj.optInt(key, 0)
                    if (key.isNotBlank() && count > 0) {
                        usedMap[key] = count
                    }
                }
            }

            val rateLimitedSet = linkedSetOf<String>()
            val rlArr = root.optJSONArray("rate_limited_models")
            if (rlArr != null) {
                for (i in 0 until rlArr.length()) {
                    val item = rlArr.optString(i).trim()
                    if (item.isNotEmpty()) rateLimitedSet.add(item)
                }
            }

            val limitsMap = linkedMapOf<String, Int>()
            val limitsObj = root.optJSONObject("custom_daily_limits")
            if (limitsObj != null) {
                val keys = limitsObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val limit = limitsObj.optInt(key, 0)
                    if (key.isNotBlank() && limit > 0) {
                        limitsMap[key] = limit.coerceIn(1, AiQuotaLedger.MAX_DAILY_LIMIT)
                    }
                }
            }

            AiQuotaLedger(
                quotaDatePt = storedDate.ifEmpty { currentPtDate },
                usedByModel = usedMap,
                rateLimitedModels = rateLimitedSet,
                customDailyLimits = limitsMap,
            ).normalizedForDate(currentPtDate)
        }.getOrElse {
            AiQuotaLedger.empty(currentPtDate)
        }
    }
}
