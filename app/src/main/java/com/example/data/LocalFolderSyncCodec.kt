package com.example.data

import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.GeminiModelOptions
import com.example.model.GeminiTtsVoice
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.model.SyncableSettings
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import org.json.JSONArray
import org.json.JSONObject

data class FolderSyncSnapshot(
    val schemaVersion: Int = LocalFolderSyncCodec.SCHEMA_VERSION,
    val syncedAtMillis: Long = 0L,
    val settingsUpdatedAtMillis: Long = 0L,
    val settings: SyncableSettings = SyncableSettings(),
    val cards: List<StudyCard> = emptyList(),
    val deletedCardTombstones: Map<String, Long> = emptyMap(),
    val customOfflineDeck: List<StudyCard> = emptyList(),
    val prefetchQueue: List<StudyCard> = emptyList(),
)

data class FolderSyncMergeResult(
    val mergedSnapshot: FolderSyncSnapshot,
    val localCardsChanged: Boolean,
    val localCustomDeckChanged: Boolean,
    val localPrefetchQueueChanged: Boolean,
    val localSettingsChanged: Boolean,
    val localTombstonesChanged: Boolean,
    val remoteNeedsWrite: Boolean,
    val addedCardsCount: Int,
    val updatedCardsCount: Int,
    val removedCardsCount: Int,
    val settingsRestored: Boolean,
) {
    val anyLocalChange: Boolean
        get() = localCardsChanged ||
            localCustomDeckChanged ||
            localPrefetchQueueChanged ||
            localSettingsChanged ||
            localTombstonesChanged
}

/**
 * 纯 Kotlin 的本地同步文件夹快照编解码与智能合并引擎。
 * - 显式排除 `apiKey` 等敏感密钥与设备特定 TTS 音色 ID，确保可见目录备份安全。
 * - 支持双向智能合并：词卡按归一化词条合并 SRS 更高进度与最新笔记/收藏，90 天删除墓碑防复活，
 *   自建词库与 AI 缓冲池按词条并集去重，设置项按最新时间戳胜出。
 */
object LocalFolderSyncCodec {

    const val SCHEMA_VERSION = 1
    const val APP_IDENTIFIER = "it_jp_cards"
    const val MAX_SNAPSHOT_BYTES = 15 * 1024 * 1024 // 15 MB 上限防止畸形文件导致 OOM
    const val TOMBSTONE_TTL_MILLIS = 90L * 24L * 60L * 60L * 1000L // 90 天墓碑有效期

    fun encodeSnapshot(
        snapshot: FolderSyncSnapshot,
        prettyIndent: Int = 2,
    ): String {
        val root = JSONObject().apply {
            put("app", APP_IDENTIFIER)
            put("schema_version", SCHEMA_VERSION)
            put("synced_at_millis", snapshot.syncedAtMillis)
            put("settings_updated_at_millis", snapshot.settingsUpdatedAtMillis)
            put("settings", encodeSettings(snapshot.settings))
            put("cards", encodeCardList(snapshot.cards))
            put("deleted_card_tombstones", encodeTombstones(snapshot.deletedCardTombstones))
            put("custom_offline_deck", encodeCardList(snapshot.customOfflineDeck))
            put("prefetch_queue", encodeCardList(snapshot.prefetchQueue))
        }
        return root.toString(prettyIndent)
    }

    fun decodeSnapshot(rawJson: String): FolderSyncSnapshot {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Snapshot JSON is empty")
        }
        val byteSize = trimmed.toByteArray(Charsets.UTF_8).size
        if (byteSize > MAX_SNAPSHOT_BYTES) {
            throw IllegalArgumentException("Snapshot exceeds maximum allowed size ($byteSize bytes)")
        }

        val root = JSONObject(trimmed)
        val hasSchemaVersion = root.has("schema_version")
        val hasCards = root.has("cards")
        val hasSettings = root.has("settings")
        if (!hasSchemaVersion && !(hasCards && hasSettings)) {
            throw IllegalArgumentException("Unrecognized sync snapshot schema")
        }
        val appTag = root.optString("app", "").trim()
        if (appTag.isNotEmpty() && appTag != APP_IDENTIFIER) {
            throw IllegalArgumentException("Snapshot belongs to another app: $appTag")
        }

        val schemaVersion = root.optInt("schema_version", SCHEMA_VERSION).coerceAtLeast(1)
        val syncedAtMillis = root.optLong("synced_at_millis", 0L).coerceAtLeast(0L)
        val settingsUpdatedAtMillis = root.optLong("settings_updated_at_millis", 0L).coerceAtLeast(0L)
        val settings = decodeSettings(root.optJSONObject("settings"))
        val cards = decodeCardList(root.optJSONArray("cards"))
        val tombstones = decodeTombstones(root.optJSONObject("deleted_card_tombstones"))
        val customDeck = decodeCardList(root.optJSONArray("custom_offline_deck"))
        val prefetchQueue = decodeCardList(root.optJSONArray("prefetch_queue"))

        return FolderSyncSnapshot(
            schemaVersion = schemaVersion,
            syncedAtMillis = syncedAtMillis,
            settingsUpdatedAtMillis = settingsUpdatedAtMillis,
            settings = settings,
            cards = cards,
            deletedCardTombstones = tombstones,
            customOfflineDeck = customDeck,
            prefetchQueue = prefetchQueue,
        )
    }

    fun encodeTombstonesMap(tombstones: Map<String, Long>): String =
        encodeTombstones(tombstones).toString()

    fun decodeTombstonesMap(rawJson: String?): Map<String, Long> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            decodeTombstones(JSONObject(rawJson))
        }.getOrDefault(emptyMap())
    }

    fun pruneExpiredTombstones(
        tombstones: Map<String, Long>,
        nowMillis: Long,
    ): Map<String, Long> {
        if (tombstones.isEmpty()) return emptyMap()
        val cutoff = (nowMillis - TOMBSTONE_TTL_MILLIS).coerceAtLeast(0L)
        return tombstones.filter { (key, deletedAt) ->
            key.isNotBlank() && deletedAt >= cutoff
        }
    }

    /**
     * 对本地状态快照与文件夹快照执行确定性双向智能合并。
     */
    fun mergeSnapshots(
        local: FolderSyncSnapshot,
        remote: FolderSyncSnapshot,
        nowMillis: Long = System.currentTimeMillis(),
    ): FolderSyncMergeResult {
        val mergedTombstones = LinkedHashMap<String, Long>()
        for ((k, ts) in pruneExpiredTombstones(local.deletedCardTombstones, nowMillis)) {
            val key = CardJsonCodec.normalizeTermKey(k)
            if (key.isNotEmpty() && ts > 0L) {
                mergedTombstones[key] = maxOf(mergedTombstones[key] ?: 0L, ts)
            }
        }
        for ((k, ts) in pruneExpiredTombstones(remote.deletedCardTombstones, nowMillis)) {
            val key = CardJsonCodec.normalizeTermKey(k)
            if (key.isNotEmpty() && ts > 0L) {
                mergedTombstones[key] = maxOf(mergedTombstones[key] ?: 0L, ts)
            }
        }

        val localByKey = LinkedHashMap<String, StudyCard>(local.cards.size)
        for (card in local.cards) {
            val key = cardMergeKey(card)
            if (key.isNotEmpty() && key !in localByKey) {
                localByKey[key] = card
            }
        }
        val remoteByKey = LinkedHashMap<String, StudyCard>(remote.cards.size)
        for (card in remote.cards) {
            val key = cardMergeKey(card)
            if (key.isNotEmpty() && key !in remoteByKey) {
                remoteByKey[key] = card
            }
        }

        val allKeys = LinkedHashSet<String>(localByKey.size + remoteByKey.size).apply {
            addAll(localByKey.keys)
            addAll(remoteByKey.keys)
        }

        val mergedCardsList = ArrayList<StudyCard>(allKeys.size)
        val survivingTombstones = LinkedHashMap<String, Long>(mergedTombstones)
        var addedCardsCount = 0
        var updatedCardsCount = 0
        var removedCardsCount = 0

        for (key in allKeys) {
            val localCard = localByKey[key]
            val remoteCard = remoteByKey[key]
            val deletedAt = mergedTombstones[key] ?: 0L

            when {
                localCard != null && remoteCard == null -> {
                    if (deletedAt > localCard.effectiveUpdatedAtMillis) {
                        removedCardsCount++
                    } else {
                        mergedCardsList.add(localCard)
                        if (deletedAt > 0L) survivingTombstones.remove(key)
                    }
                }
                localCard == null && remoteCard != null -> {
                    if (deletedAt > remoteCard.effectiveUpdatedAtMillis) {
                        // Deleted locally after remote was last touched
                    } else {
                        mergedCardsList.add(remoteCard)
                        addedCardsCount++
                        if (deletedAt > 0L) survivingTombstones.remove(key)
                    }
                }
                localCard != null && remoteCard != null -> {
                    val newestActivity = maxOf(localCard.effectiveUpdatedAtMillis, remoteCard.effectiveUpdatedAtMillis)
                    if (deletedAt > newestActivity) {
                        removedCardsCount++
                    } else {
                        val mergedCard = mergeCardPair(localCard, remoteCard)
                        mergedCardsList.add(mergedCard)
                        if (mergedCard != localCard) {
                            updatedCardsCount++
                        }
                        if (deletedAt > 0L) survivingTombstones.remove(key)
                    }
                }
            }
        }

        val sortedMergedCards = mergedCardsList.sortedByDescending { it.createdAtMillis }
        val learnedKeys = sortedMergedCards.map { cardMergeKey(it) }.toSet()

        val mergedCustomDeck = unionCardsByTerm(local.customOfflineDeck, remote.customOfflineDeck)
        val mergedPrefetchQueue = unionCardsByTerm(local.prefetchQueue, remote.prefetchQueue)
            .filter { cardMergeKey(it) !in learnedKeys }

        val remoteSettingsNewer = remote.settingsUpdatedAtMillis > local.settingsUpdatedAtMillis
        val mergedSettings = if (remoteSettingsNewer) remote.settings else local.settings
        val mergedSettingsUpdatedAt = maxOf(local.settingsUpdatedAtMillis, remote.settingsUpdatedAtMillis)
        val settingsRestored = remoteSettingsNewer && mergedSettings != local.settings

        val localCardsChanged = !cardListsSemanticallyEqual(local.cards, sortedMergedCards)
        val localCustomDeckChanged = !cardListsByTermEqual(local.customOfflineDeck, mergedCustomDeck)
        val localPrefetchQueueChanged = !cardListsByTermEqual(local.prefetchQueue, mergedPrefetchQueue)
        val localSettingsChanged = settingsRestored ||
            (remoteSettingsNewer && local.settingsUpdatedAtMillis != mergedSettingsUpdatedAt)
        val localTombstonesChanged = survivingTombstones != pruneExpiredTombstones(local.deletedCardTombstones, nowMillis)

        val remoteCardsChanged = !cardListsSemanticallyEqual(remote.cards, sortedMergedCards)
        val remoteCustomDeckChanged = !cardListsByTermEqual(remote.customOfflineDeck, mergedCustomDeck)
        val remotePrefetchQueueChanged = !cardListsByTermEqual(remote.prefetchQueue, mergedPrefetchQueue)
        val remoteSettingsChanged = mergedSettings != remote.settings ||
            mergedSettingsUpdatedAt != remote.settingsUpdatedAtMillis
        val remoteTombstonesChanged = survivingTombstones != remote.deletedCardTombstones

        val remoteNeedsWrite = remoteCardsChanged ||
            remoteCustomDeckChanged ||
            remotePrefetchQueueChanged ||
            remoteSettingsChanged ||
            remoteTombstonesChanged

        val finalSyncedAt = if (remoteNeedsWrite) nowMillis else maxOf(remote.syncedAtMillis, nowMillis)

        return FolderSyncMergeResult(
            mergedSnapshot = FolderSyncSnapshot(
                schemaVersion = SCHEMA_VERSION,
                syncedAtMillis = finalSyncedAt,
                settingsUpdatedAtMillis = mergedSettingsUpdatedAt,
                settings = mergedSettings,
                cards = sortedMergedCards,
                deletedCardTombstones = survivingTombstones,
                customOfflineDeck = mergedCustomDeck,
                prefetchQueue = mergedPrefetchQueue,
            ),
            localCardsChanged = localCardsChanged,
            localCustomDeckChanged = localCustomDeckChanged,
            localPrefetchQueueChanged = localPrefetchQueueChanged,
            localSettingsChanged = localSettingsChanged,
            localTombstonesChanged = localTombstonesChanged,
            remoteNeedsWrite = remoteNeedsWrite,
            addedCardsCount = addedCardsCount,
            updatedCardsCount = updatedCardsCount,
            removedCardsCount = removedCardsCount,
            settingsRestored = settingsRestored,
        )
    }

    private fun mergeCardPair(local: StudyCard, remote: StudyCard): StudyCard {
        val localUpdated = local.effectiveUpdatedAtMillis
        val remoteUpdated = remote.effectiveUpdatedAtMillis

        val mergedReviewCount = maxOf(local.reviewCount, remote.reviewCount)
        val mergedWrongCount = maxOf(local.wrongCount, remote.wrongCount)

        // SRS 掌握态与排期：最近复习日期较新者优先；同日时复习次数高者优先；仍相同时更新时间新者优先
        val srsFromRemote = when {
            remote.lastReviewedDate != local.lastReviewedDate -> remote.lastReviewedDate > local.lastReviewedDate
            remote.reviewCount != local.reviewCount -> remote.reviewCount > local.reviewCount
            remoteUpdated != localUpdated -> remoteUpdated > localUpdated
            else -> !local.isMastered && remote.isMastered
        }
        val mergedMastered = if (srsFromRemote) remote.isMastered else local.isMastered
        val mergedLastReviewed = if (srsFromRemote) {
            remote.lastReviewedDate.ifBlank { local.lastReviewedDate }
        } else {
            local.lastReviewedDate.ifBlank { remote.lastReviewedDate }
        }
        val mergedNextReview = if (srsFromRemote) {
            remote.nextReviewDate.ifBlank { local.nextReviewDate }
        } else {
            local.nextReviewDate.ifBlank { remote.nextReviewDate }
        }

        // 收藏与备注：按更新时间较新者胜出；时间戳相同时优先保留收藏与非空备注
        val mergedFavorite = when {
            remoteUpdated > localUpdated -> remote.isFavorite
            localUpdated > remoteUpdated -> local.isFavorite
            else -> local.isFavorite || remote.isFavorite
        }
        val mergedNote = when {
            remoteUpdated > localUpdated -> remote.personalNote
            localUpdated > remoteUpdated -> local.personalNote
            local.personalNote.isNotBlank() -> local.personalNote
            else -> remote.personalNote
        }

        return local.copy(
            isMastered = mergedMastered,
            isFavorite = mergedFavorite,
            reviewCount = mergedReviewCount,
            wrongCount = mergedWrongCount,
            nextReviewDate = mergedNextReview,
            lastReviewedDate = mergedLastReviewed,
            personalNote = mergedNote,
            updatedAtMillis = maxOf(localUpdated, remoteUpdated),
        )
    }

    private fun unionCardsByTerm(
        primary: List<StudyCard>,
        secondary: List<StudyCard>,
    ): List<StudyCard> {
        val seen = LinkedHashSet<String>(primary.size + secondary.size)
        val result = ArrayList<StudyCard>(primary.size + secondary.size)
        for (card in primary) {
            val key = cardMergeKey(card)
            if (key.isNotEmpty() && seen.add(key)) {
                result.add(card)
            }
        }
        for (card in secondary) {
            val key = cardMergeKey(card)
            if (key.isNotEmpty() && seen.add(key)) {
                result.add(card)
            }
        }
        return result
    }

    private fun cardMergeKey(card: StudyCard): String {
        val termKey = CardJsonCodec.normalizeTermKey(card.targetTerm)
        return termKey.ifEmpty { card.id.trim().lowercase() }
    }

    private fun cardListsByTermEqual(a: List<StudyCard>, b: List<StudyCard>): Boolean {
        if (a.size != b.size) return false
        val aKeys = a.map { cardMergeKey(it) }.toSet()
        val bKeys = b.map { cardMergeKey(it) }.toSet()
        return aKeys == bKeys
    }

    private fun cardListsSemanticallyEqual(a: List<StudyCard>, b: List<StudyCard>): Boolean {
        if (a.size != b.size) return false
        val aMap = a.associateBy { cardMergeKey(it) }
        if (aMap.size != b.size) return false
        for (cardB in b) {
            val cardA = aMap[cardMergeKey(cardB)] ?: return false
            if (
                cardA.isMastered != cardB.isMastered ||
                cardA.isFavorite != cardB.isFavorite ||
                cardA.reviewCount != cardB.reviewCount ||
                cardA.wrongCount != cardB.wrongCount ||
                cardA.nextReviewDate != cardB.nextReviewDate ||
                cardA.lastReviewedDate != cardB.lastReviewedDate ||
                cardA.personalNote != cardB.personalNote ||
                cardA.effectiveUpdatedAtMillis != cardB.effectiveUpdatedAtMillis
            ) {
                return false
            }
        }
        return true
    }

    private fun encodeCardList(cards: List<StudyCard>): JSONArray {
        val arr = JSONArray()
        for (card in cards) {
            arr.put(CardJsonCodec.cardToJsonObject(card))
        }
        return arr
    }

    private fun decodeCardList(array: JSONArray?): List<StudyCard> {
        if (array == null || array.length() == 0) return emptyList()
        val now = System.currentTimeMillis()
        val fallbackDate = CardJsonCodec.todayDateString(now)
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                CardJsonCodec.parseCardObject(
                    obj = obj,
                    defaultDate = fallbackDate,
                    defaultCreatedAt = now - i,
                    defaultCategory = "IT 日语",
                )?.let { add(it) }
            }
        }
    }

    private fun encodeTombstones(tombstones: Map<String, Long>): JSONObject {
        val obj = JSONObject()
        tombstones.forEach { (key, deletedAt) ->
            val normalized = CardJsonCodec.normalizeTermKey(key)
            if (normalized.isNotEmpty() && deletedAt > 0L) {
                obj.put(normalized, deletedAt)
            }
        }
        return obj
    }

    private fun decodeTombstones(obj: JSONObject?): Map<String, Long> {
        if (obj == null) return emptyMap()
        val result = LinkedHashMap<String, Long>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val rawKey = keys.next()
            val normalized = CardJsonCodec.normalizeTermKey(rawKey)
            val ts = obj.optLong(rawKey, 0L)
            if (normalized.isNotEmpty() && ts > 0L) {
                result[normalized] = ts
            }
        }
        return result
    }

    private fun encodeSettings(settings: SyncableSettings): JSONObject {
        val limitsObj = JSONObject()
        settings.customDailyQuotaLimits.forEach { (modelId, limit) ->
            val sanitized = GeminiModelOptions.sanitizeModelName(modelId)
            if (sanitized.isNotBlank() && limit > 0) {
                limitsObj.put(sanitized, limit.coerceIn(1, AiQuotaLedger.MAX_DAILY_LIMIT))
            }
        }
        return JSONObject().apply {
            put("model_name", GeminiModelOptions.sanitizeModelName(settings.modelName))
            put(
                "daily_batch_count",
                settings.dailyBatchCount.coerceIn(
                    GeminiModelOptions.DEFAULT_BATCH_COUNT,
                    GeminiModelOptions.MAX_BATCH_COUNT,
                ),
            )
            put("selected_scenario", settings.selectedScenario.name)
            put("show_kana", settings.showKana)
            put("is_recall_mask_enabled", settings.isRecallMaskEnabled)
            put("app_language", settings.appLanguage.name)
            put("theme_mode", settings.themeMode.name)
            put("font_scale", settings.fontScale.name)
            put("tts_speech_speed", settings.ttsSpeechSpeed.name)
            put("tts_playback_mode", settings.ttsPlaybackMode.name)
            put("gemini_tts_voice", settings.geminiTtsVoice.name)
            put("reminder_enabled", settings.reminderEnabled)
            put("reminder_hour", settings.reminderHour.coerceIn(0, 23))
            put("reminder_minute", settings.reminderMinute.coerceIn(0, 59))
            put("reminder_skip_completed", settings.reminderSkipWhenCompleted)
            put("custom_daily_quota_limits", limitsObj)
        }
    }

    private fun decodeSettings(obj: JSONObject?): SyncableSettings {
        if (obj == null) return SyncableSettings()
        val limitsMap = linkedMapOf<String, Int>()
        val limitsObj = obj.optJSONObject("custom_daily_quota_limits")
        if (limitsObj != null) {
            val keys = limitsObj.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next()
                val limit = limitsObj.optInt(rawKey, 0)
                if (rawKey.isNotBlank() && limit > 0) {
                    val sanitized = GeminiModelOptions.sanitizeModelName(rawKey)
                    limitsMap[sanitized] = limit.coerceIn(1, AiQuotaLedger.MAX_DAILY_LIMIT)
                }
            }
        }
        return SyncableSettings(
            modelName = GeminiModelOptions.sanitizeModelName(
                obj.optString("model_name", GeminiModelOptions.DEFAULT_MODEL),
            ),
            dailyBatchCount = obj.optInt("daily_batch_count", GeminiModelOptions.DEFAULT_BATCH_COUNT)
                .coerceIn(GeminiModelOptions.DEFAULT_BATCH_COUNT, GeminiModelOptions.MAX_BATCH_COUNT),
            selectedScenario = StudyScenario.fromNameOrDefault(obj.optString("selected_scenario", "")),
            showKana = obj.optBoolean("show_kana", true),
            isRecallMaskEnabled = obj.optBoolean("is_recall_mask_enabled", false),
            appLanguage = AppLanguage.fromNameOrDefault(obj.optString("app_language", "")),
            themeMode = AppThemeMode.fromNameOrDefault(obj.optString("theme_mode", "")),
            fontScale = ReadingFontScale.fromNameOrDefault(obj.optString("font_scale", "")),
            ttsSpeechSpeed = TtsSpeechSpeed.fromNameOrDefault(obj.optString("tts_speech_speed", "")),
            ttsPlaybackMode = TtsPlaybackMode.fromNameOrDefault(obj.optString("tts_playback_mode", "")),
            geminiTtsVoice = GeminiTtsVoice.fromNameOrDefault(obj.optString("gemini_tts_voice", "")),
            reminderEnabled = obj.optBoolean("reminder_enabled", false),
            reminderHour = obj.optInt("reminder_hour", 20).coerceIn(0, 23),
            reminderMinute = obj.optInt("reminder_minute", 0).coerceIn(0, 59),
            reminderSkipWhenCompleted = obj.optBoolean("reminder_skip_completed", true),
            customDailyQuotaLimits = limitsMap,
        )
    }
}
