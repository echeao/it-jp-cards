package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.GeminiModelDescriptor
import com.example.model.GeminiModelOptions
import com.example.model.GeminiTtsVoice
import com.example.model.ReadingFontScale
import com.example.model.StudyScenario
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.model.SyncableSettings
import com.example.model.WidgetFeedMode
import com.example.model.WidgetVisualStyle
import org.json.JSONArray
import org.json.JSONObject

data class AppSettings(
    val apiKey: String = "",
    val modelName: String = GeminiModelOptions.DEFAULT_MODEL,
    val showKana: Boolean = true,
    val dailyBatchCount: Int = GeminiModelOptions.DEFAULT_BATCH_COUNT,
    val selectedScenario: StudyScenario = StudyScenario.MIXED,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val reminderSkipWhenCompleted: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val fontScale: ReadingFontScale = ReadingFontScale.STANDARD,
    val ttsSpeechSpeed: TtsSpeechSpeed = TtsSpeechSpeed.NATURAL,
    val ttsPreferredVoiceId: String = "",
    val ttsPlaybackMode: TtsPlaybackMode = TtsPlaybackMode.AUTO,
    val geminiTtsVoice: GeminiTtsVoice = GeminiTtsVoice.KORE,
    val isRecallMaskEnabled: Boolean = false,
    val isQuickSwipeMarkEnabled: Boolean = true,
    val autoFavoritePastedCards: Boolean = true,
    val demoDataSeeded: Boolean = false,
    val settingsUpdatedAtMillis: Long = 0L,
    val folderSyncTreeUri: String = "",
    val folderSyncDisplayName: String = "",
    val folderSyncAutoEnabled: Boolean = true,
    val folderSyncLastSyncedAtMillis: Long = 0L,
    val folderSyncLastRemoteModifiedMillis: Long = 0L,
    val widgetFeedMode: WidgetFeedMode = WidgetFeedMode.SMART_PRIORITY,
    val widgetVisualStyle: WidgetVisualStyle = WidgetVisualStyle.STATIONERY,
    val widgetRecallMaskEnabled: Boolean = false,
    val widgetShowKana: Boolean = true,
    val widgetAutoRotateEnabled: Boolean = true,
    val commuteAutoPlayPendingOnly: Boolean = false,
    val commuteAutoPlayRepeatCount: Int = 1,
    val commuteAutoPlayLoop: Boolean = false,
)

class SettingsStorage(context: Context) {

    /** 常规应用设置偏好文件（可随系统备份） */
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 敏感密钥专用偏好文件（已在 backup_rules / data_extraction_rules 中显式排除云备份） */
    private val secretPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(SECRETS_PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateLegacyApiKeyIfNeeded()
    }

    /**
     * 无感将旧版存储在常规 prefs 中的 API Key 迁移至受保护的 secretPrefs，并清理旧键残留。
     */
    private fun migrateLegacyApiKeyIfNeeded() {
        if (!prefs.contains(KEY_API_KEY)) return
        val legacyKey = prefs.getString(KEY_API_KEY, "").orEmpty().trim()
        val currentSecret = secretPrefs.getString(KEY_API_KEY, "").orEmpty().trim()
        if (legacyKey.isNotEmpty() && currentSecret.isEmpty()) {
            secretPrefs.edit().putString(KEY_API_KEY, legacyKey).apply()
        }
        prefs.edit().remove(KEY_API_KEY).apply()
    }

    fun load(): AppSettings {
        val storedModel = prefs.getString(KEY_MODEL_NAME, GeminiModelOptions.DEFAULT_MODEL)
        val rawModel = GeminiModelOptions.sanitizeModelName(storedModel)
        if (!storedModel.isNullOrBlank() && storedModel != rawModel) {
            prefs.edit().putString(KEY_MODEL_NAME, rawModel).apply()
        }
        val storedBatch = prefs.getInt(KEY_BATCH_COUNT, GeminiModelOptions.DEFAULT_BATCH_COUNT)
        val rawBatch = storedBatch.coerceIn(
            GeminiModelOptions.DEFAULT_BATCH_COUNT,
            GeminiModelOptions.MAX_BATCH_COUNT,
        )
        if (prefs.contains(KEY_BATCH_COUNT) && storedBatch != rawBatch) {
            prefs.edit().putInt(KEY_BATCH_COUNT, rawBatch).apply()
        }
        val hour = prefs.getInt(KEY_REMINDER_HOUR, 20).coerceIn(0, 23)
        val minute = prefs.getInt(KEY_REMINDER_MINUTE, 0).coerceIn(0, 59)
        return AppSettings(
            apiKey = secretPrefs.getString(KEY_API_KEY, "").orEmpty(),
            modelName = rawModel,
            showKana = prefs.getBoolean(KEY_SHOW_KANA, true),
            dailyBatchCount = rawBatch,
            selectedScenario = StudyScenario.fromNameOrDefault(prefs.getString(KEY_SCENARIO, null)),
            reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false),
            reminderHour = hour,
            reminderMinute = minute,
            reminderSkipWhenCompleted = prefs.getBoolean(KEY_REMINDER_SKIP_COMPLETED, true),
            themeMode = AppThemeMode.fromNameOrDefault(prefs.getString(KEY_THEME_MODE, null)),
            appLanguage = AppLanguage.fromNameOrDefault(prefs.getString(KEY_APP_LANGUAGE, null)),
            fontScale = ReadingFontScale.fromNameOrDefault(prefs.getString(KEY_FONT_SCALE, null)),
            ttsSpeechSpeed = TtsSpeechSpeed.fromNameOrDefault(prefs.getString(KEY_TTS_SPEED, null)),
            ttsPreferredVoiceId = prefs.getString(KEY_TTS_VOICE_ID, "").orEmpty(),
            ttsPlaybackMode = TtsPlaybackMode.fromNameOrDefault(prefs.getString(KEY_TTS_PLAYBACK_MODE, null)),
            geminiTtsVoice = GeminiTtsVoice.fromNameOrDefault(prefs.getString(KEY_GEMINI_TTS_VOICE, null)),
            isRecallMaskEnabled = prefs.getBoolean(KEY_RECALL_MASK_ENABLED, false),
            isQuickSwipeMarkEnabled = prefs.getBoolean(KEY_QUICK_SWIPE_MARK_ENABLED, true),
            autoFavoritePastedCards = prefs.getBoolean(KEY_AUTO_FAVORITE_PASTED_CARDS, true),
            demoDataSeeded = prefs.getBoolean(KEY_DEMO_DATA_SEEDED, false),
            settingsUpdatedAtMillis = prefs.getLong(KEY_SETTINGS_UPDATED_AT, 0L).coerceAtLeast(0L),
            folderSyncTreeUri = prefs.getString(KEY_FOLDER_SYNC_TREE_URI, "").orEmpty(),
            folderSyncDisplayName = prefs.getString(KEY_FOLDER_SYNC_DISPLAY_NAME, "").orEmpty(),
            folderSyncAutoEnabled = prefs.getBoolean(KEY_FOLDER_SYNC_AUTO_ENABLED, true),
            folderSyncLastSyncedAtMillis = prefs.getLong(KEY_FOLDER_SYNC_LAST_SYNCED_AT, 0L).coerceAtLeast(0L),
            folderSyncLastRemoteModifiedMillis = prefs.getLong(KEY_FOLDER_SYNC_LAST_REMOTE_MOD, 0L).coerceAtLeast(0L),
            widgetFeedMode = WidgetFeedMode.fromNameOrDefault(prefs.getString(KEY_WIDGET_FEED_MODE, null)),
            widgetVisualStyle = WidgetVisualStyle.fromNameOrDefault(prefs.getString(KEY_WIDGET_VISUAL_STYLE, null)),
            widgetRecallMaskEnabled = prefs.getBoolean(KEY_WIDGET_RECALL_MASK, false),
            widgetShowKana = prefs.getBoolean(KEY_WIDGET_SHOW_KANA, true),
            widgetAutoRotateEnabled = prefs.getBoolean(KEY_WIDGET_AUTO_ROTATE, true),
            commuteAutoPlayPendingOnly = prefs.getBoolean(KEY_COMMUTE_AUTOPLAY_PENDING_ONLY, false),
            commuteAutoPlayRepeatCount = prefs.getInt(KEY_COMMUTE_AUTOPLAY_REPEAT_COUNT, 1).coerceIn(1, 2),
            commuteAutoPlayLoop = prefs.getBoolean(KEY_COMMUTE_AUTOPLAY_LOOP, false),
        )
    }

    fun loadSettingsUpdatedAtMillis(): Long =
        prefs.getLong(KEY_SETTINGS_UPDATED_AT, 0L).coerceAtLeast(0L)

    fun touchSettingsUpdatedAt(nowMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_SETTINGS_UPDATED_AT, nowMillis).apply()
    }

    /**
     * 原子写入从同步文件夹恢复的常规设置，严格不触碰 `secretPrefs` 中的 API Key 与本机 TTS 音色 ID。
     */
    fun applySyncedSettings(
        synced: SyncableSettings,
        updatedAtMillis: Long,
    ) {
        val safeModel = GeminiModelOptions.sanitizeModelName(synced.modelName)
        val safeBatch = synced.dailyBatchCount.coerceIn(
            GeminiModelOptions.DEFAULT_BATCH_COUNT,
            GeminiModelOptions.MAX_BATCH_COUNT,
        )
        prefs.edit()
            .putString(KEY_MODEL_NAME, safeModel)
            .putInt(KEY_BATCH_COUNT, safeBatch)
            .putString(KEY_SCENARIO, synced.selectedScenario.name)
            .putBoolean(KEY_SHOW_KANA, synced.showKana)
            .putBoolean(KEY_RECALL_MASK_ENABLED, synced.isRecallMaskEnabled)
            .putString(KEY_APP_LANGUAGE, synced.appLanguage.name)
            .putString(KEY_THEME_MODE, synced.themeMode.name)
            .putString(KEY_FONT_SCALE, synced.fontScale.name)
            .putString(KEY_TTS_SPEED, synced.ttsSpeechSpeed.name)
            .putString(KEY_TTS_PLAYBACK_MODE, synced.ttsPlaybackMode.name)
            .putString(KEY_GEMINI_TTS_VOICE, synced.geminiTtsVoice.name)
            .putBoolean(KEY_REMINDER_ENABLED, synced.reminderEnabled)
            .putInt(KEY_REMINDER_HOUR, synced.reminderHour.coerceIn(0, 23))
            .putInt(KEY_REMINDER_MINUTE, synced.reminderMinute.coerceIn(0, 59))
            .putBoolean(KEY_REMINDER_SKIP_COMPLETED, synced.reminderSkipWhenCompleted)
            .putLong(KEY_SETTINGS_UPDATED_AT, updatedAtMillis.coerceAtLeast(0L))
            .apply()
    }

    fun saveApiConfig(apiKey: String, modelName: String) {
        val normalizedModel = GeminiModelOptions.sanitizeModelName(modelName)
        val prevModel = prefs.getString(KEY_MODEL_NAME, GeminiModelOptions.DEFAULT_MODEL)
        secretPrefs.edit()
            .putString(KEY_API_KEY, apiKey.trim())
            .apply()
        val editor = prefs.edit()
            .putString(KEY_MODEL_NAME, normalizedModel)
            .remove(KEY_API_KEY)
        if (prevModel != normalizedModel) {
            editor.putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
        }
        editor.apply()
    }

    fun loadQuotaLedger(
        currentPtDate: String = AiQuotaTracker.currentPacificDateString(),
    ): AiQuotaLedger {
        val raw = prefs.getString(KEY_AI_QUOTA_LEDGER, null)
        return AiQuotaTracker.decodeLedger(raw, currentPtDate)
    }

    fun saveQuotaLedger(ledger: AiQuotaLedger) {
        prefs.edit()
            .putString(KEY_AI_QUOTA_LEDGER, AiQuotaTracker.encodeLedger(ledger))
            .apply()
    }

    fun loadCachedLiveModels(): List<GeminiModelDescriptor> {
        val raw = prefs.getString(KEY_LIVE_MODELS_CACHE, null)
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isNotEmpty() && !GeminiModelOptions.isDeprecatedLegacyModel(id)) {
                        add(
                            GeminiModelDescriptor(
                                id = id,
                                displayName = obj.optString("display_name").trim(),
                                isFromLiveApi = true,
                                outputTokenLimit = obj.optInt("output_token_limit", 0).coerceAtLeast(0),
                                inputTokenLimit = obj.optInt("input_token_limit", 0).coerceAtLeast(0),
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCachedLiveModels(models: List<GeminiModelDescriptor>) {
        val arr = JSONArray()
        models.forEach { item ->
            if (item.id.isNotBlank()) {
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("display_name", item.displayName)
                        if (item.outputTokenLimit > 0) put("output_token_limit", item.outputTokenLimit)
                        if (item.inputTokenLimit > 0) put("input_token_limit", item.inputTokenLimit)
                    },
                )
            }
        }
        prefs.edit()
            .putString(KEY_LIVE_MODELS_CACHE, arr.toString())
            .apply()
    }

    fun clearCachedLiveModels() {
        prefs.edit().remove(KEY_LIVE_MODELS_CACHE).apply()
    }

    fun saveShowKana(showKana: Boolean) {
        prefs.edit()
            .putBoolean(KEY_SHOW_KANA, showKana)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun saveRecallMaskEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_RECALL_MASK_ENABLED, enabled)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    /** 仅保留在本机，不更新同步时间戳、不写入本地同步文件夹快照。 */
    fun saveQuickSwipeMarkEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_QUICK_SWIPE_MARK_ENABLED, enabled)
            .apply()
    }

    /** 仅保留在本机，不更新同步时间戳、不写入本地同步文件夹快照。 */
    fun saveAutoFavoritePastedCards(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_AUTO_FAVORITE_PASTED_CARDS, enabled)
            .apply()
    }

    fun saveBatchCount(count: Int) {
        if (count in GeminiModelOptions.DEFAULT_BATCH_COUNT..GeminiModelOptions.MAX_BATCH_COUNT) {
            prefs.edit()
                .putInt(KEY_BATCH_COUNT, count)
                .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
                .apply()
        }
    }

    fun saveSelectedScenario(scenario: StudyScenario) {
        prefs.edit()
            .putString(KEY_SCENARIO, scenario.name)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun saveReminderEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_REMINDER_ENABLED, enabled)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun saveReminderTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_REMINDER_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_REMINDER_MINUTE, minute.coerceIn(0, 59))
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun saveReminderSkipWhenCompleted(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_REMINDER_SKIP_COMPLETED, enabled)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun saveThemeMode(mode: AppThemeMode) {
        prefs.edit()
            .putString(KEY_THEME_MODE, mode.name)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun saveAppLanguage(language: AppLanguage) {
        prefs.edit()
            .putString(KEY_APP_LANGUAGE, language.name)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun saveFontScale(scale: ReadingFontScale) {
        prefs.edit()
            .putString(KEY_FONT_SCALE, scale.name)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun saveTtsSpeechSpeed(speed: TtsSpeechSpeed) {
        prefs.edit()
            .putString(KEY_TTS_SPEED, speed.name)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun saveTtsPreferredVoiceId(voiceId: String) {
        prefs.edit().putString(KEY_TTS_VOICE_ID, voiceId.trim()).apply()
    }

    fun saveTtsPlaybackMode(mode: TtsPlaybackMode) {
        prefs.edit()
            .putString(KEY_TTS_PLAYBACK_MODE, mode.name)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun saveGeminiTtsVoice(voice: GeminiTtsVoice) {
        prefs.edit()
            .putString(KEY_GEMINI_TTS_VOICE, voice.name)
            .putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun markDemoDataSeeded() {
        prefs.edit().putBoolean(KEY_DEMO_DATA_SEEDED, true).apply()
    }

    fun saveFolderSyncBinding(treeUri: String, displayName: String) {
        prefs.edit()
            .putString(KEY_FOLDER_SYNC_TREE_URI, treeUri)
            .putString(KEY_FOLDER_SYNC_DISPLAY_NAME, displayName)
            .apply()
    }

    fun clearFolderSyncBinding() {
        prefs.edit()
            .remove(KEY_FOLDER_SYNC_TREE_URI)
            .remove(KEY_FOLDER_SYNC_DISPLAY_NAME)
            .remove(KEY_FOLDER_SYNC_LAST_SYNCED_AT)
            .remove(KEY_FOLDER_SYNC_LAST_REMOTE_MOD)
            .apply()
    }

    fun saveFolderSyncAutoEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FOLDER_SYNC_AUTO_ENABLED, enabled).apply()
    }

    fun saveFolderSyncTimestamps(syncedAtMillis: Long, remoteLastModifiedMillis: Long) {
        prefs.edit()
            .putLong(KEY_FOLDER_SYNC_LAST_SYNCED_AT, syncedAtMillis.coerceAtLeast(0L))
            .putLong(KEY_FOLDER_SYNC_LAST_REMOTE_MOD, remoteLastModifiedMillis.coerceAtLeast(0L))
            .apply()
    }

    fun loadFolderSyncLastRemoteModifiedMillis(): Long =
        prefs.getLong(KEY_FOLDER_SYNC_LAST_REMOTE_MOD, 0L).coerceAtLeast(0L)

    fun loadDeletedCardTombstones(): Map<String, Long> =
        LocalFolderSyncCodec.decodeTombstonesMap(prefs.getString(KEY_DELETED_CARD_TOMBSTONES, null))

    fun saveDeletedCardTombstones(tombstones: Map<String, Long>) {
        if (tombstones.isEmpty()) {
            prefs.edit().remove(KEY_DELETED_CARD_TOMBSTONES).apply()
        } else {
            prefs.edit()
                .putString(KEY_DELETED_CARD_TOMBSTONES, LocalFolderSyncCodec.encodeTombstonesMap(tombstones))
                .apply()
        }
    }

    fun recordCardDeletionTombstone(termKey: String, deletedAtMillis: Long = System.currentTimeMillis()) {
        val normalized = CardJsonCodec.normalizeTermKey(termKey)
        if (normalized.isEmpty()) return
        val current = LocalFolderSyncCodec.pruneExpiredTombstones(
            loadDeletedCardTombstones(),
            deletedAtMillis,
        ).toMutableMap()
        current[normalized] = maxOf(current[normalized] ?: 0L, deletedAtMillis)
        saveDeletedCardTombstones(current)
    }

    fun clearCardDeletionTombstones(termKeys: Collection<String>) {
        if (termKeys.isEmpty()) return
        val current = loadDeletedCardTombstones()
        if (current.isEmpty()) return
        val toRemove = termKeys.map { CardJsonCodec.normalizeTermKey(it) }.toSet()
        val filtered = current.filterKeys { it !in toRemove }
        if (filtered.size != current.size) {
            saveDeletedCardTombstones(filtered)
        }
    }

    /** 仅本机桌面小部件偏好，不更新同步时间戳、不写入同步文件夹快照。 */
    fun saveWidgetFeedMode(mode: WidgetFeedMode) {
        prefs.edit().putString(KEY_WIDGET_FEED_MODE, mode.name).apply()
    }

    fun saveWidgetVisualStyle(style: WidgetVisualStyle) {
        prefs.edit().putString(KEY_WIDGET_VISUAL_STYLE, style.name).apply()
    }

    fun saveWidgetRecallMaskEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIDGET_RECALL_MASK, enabled).apply()
    }

    fun saveWidgetShowKana(showKana: Boolean) {
        prefs.edit().putBoolean(KEY_WIDGET_SHOW_KANA, showKana).apply()
    }

    fun saveWidgetAutoRotateEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIDGET_AUTO_ROTATE, enabled).apply()
    }

    /** 仅本机通勤盲听连播偏好，不写入同步文件夹快照。 */
    fun saveCommuteAutoPlayConfig(
        pendingOnly: Boolean,
        repeatPerCard: Int,
        loopDeck: Boolean,
    ) {
        prefs.edit()
            .putBoolean(KEY_COMMUTE_AUTOPLAY_PENDING_ONLY, pendingOnly)
            .putInt(KEY_COMMUTE_AUTOPLAY_REPEAT_COUNT, repeatPerCard.coerceIn(1, 2))
            .putBoolean(KEY_COMMUTE_AUTOPLAY_LOOP, loopDeck)
            .apply()
    }

    fun loadWidgetCardsMutationSeq(): Long =
        prefs.getLong(KEY_WIDGET_CARDS_MUTATION_SEQ, 0L).coerceAtLeast(0L)

    fun bumpWidgetCardsMutationSeq(): Long {
        val next = loadWidgetCardsMutationSeq() + 1L
        prefs.edit().putLong(KEY_WIDGET_CARDS_MUTATION_SEQ, next).commit()
        return next
    }

    private companion object {
        const val PREFS_NAME = "it_jp_cards_prefs"
        const val SECRETS_PREFS_NAME = "it_jp_cards_secrets"
        const val KEY_API_KEY = "gemini_api_key"
        const val KEY_MODEL_NAME = "gemini_model_name"
        const val KEY_AI_QUOTA_LEDGER = "ai_quota_ledger_json"
        const val KEY_LIVE_MODELS_CACHE = "gemini_live_models_json"
        const val KEY_SHOW_KANA = "show_kana"
        const val KEY_BATCH_COUNT = "daily_batch_count"
        const val KEY_SCENARIO = "selected_scenario"
        const val KEY_REMINDER_ENABLED = "daily_reminder_enabled"
        const val KEY_REMINDER_HOUR = "daily_reminder_hour"
        const val KEY_REMINDER_MINUTE = "daily_reminder_minute"
        const val KEY_REMINDER_SKIP_COMPLETED = "daily_reminder_skip_completed"
        const val KEY_THEME_MODE = "app_theme_mode"
        const val KEY_APP_LANGUAGE = "app_language"
        const val KEY_FONT_SCALE = "reading_font_scale"
        const val KEY_TTS_SPEED = "tts_speech_speed"
        const val KEY_TTS_VOICE_ID = "tts_preferred_voice_id"
        const val KEY_TTS_PLAYBACK_MODE = "tts_playback_mode"
        const val KEY_GEMINI_TTS_VOICE = "gemini_tts_voice"
        const val KEY_RECALL_MASK_ENABLED = "recall_mask_enabled"
        const val KEY_QUICK_SWIPE_MARK_ENABLED = "quick_swipe_mark_enabled"
        const val KEY_AUTO_FAVORITE_PASTED_CARDS = "auto_favorite_pasted_cards"
        const val KEY_DEMO_DATA_SEEDED = "demo_data_seeded_v1"
        const val KEY_SETTINGS_UPDATED_AT = "settings_updated_at_millis"
        const val KEY_FOLDER_SYNC_TREE_URI = "folder_sync_tree_uri"
        const val KEY_FOLDER_SYNC_DISPLAY_NAME = "folder_sync_display_name"
        const val KEY_FOLDER_SYNC_AUTO_ENABLED = "folder_sync_auto_enabled"
        const val KEY_FOLDER_SYNC_LAST_SYNCED_AT = "folder_sync_last_synced_at_millis"
        const val KEY_FOLDER_SYNC_LAST_REMOTE_MOD = "folder_sync_last_remote_modified_millis"
        const val KEY_DELETED_CARD_TOMBSTONES = "deleted_card_tombstones_json"
        const val KEY_WIDGET_FEED_MODE = "widget_feed_mode"
        const val KEY_WIDGET_VISUAL_STYLE = "widget_visual_style"
        const val KEY_WIDGET_RECALL_MASK = "widget_recall_mask_enabled"
        const val KEY_WIDGET_SHOW_KANA = "widget_show_kana"
        const val KEY_WIDGET_AUTO_ROTATE = "widget_auto_rotate_enabled"
        const val KEY_WIDGET_CARDS_MUTATION_SEQ = "widget_cards_mutation_seq"
        const val KEY_COMMUTE_AUTOPLAY_PENDING_ONLY = "commute_autoplay_pending_only"
        const val KEY_COMMUTE_AUTOPLAY_REPEAT_COUNT = "commute_autoplay_repeat_count"
        const val KEY_COMMUTE_AUTOPLAY_LOOP = "commute_autoplay_loop"
    }
}
