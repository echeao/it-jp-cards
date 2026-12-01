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
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val fontScale: ReadingFontScale = ReadingFontScale.STANDARD,
    val ttsSpeechSpeed: TtsSpeechSpeed = TtsSpeechSpeed.NATURAL,
    val ttsPreferredVoiceId: String = "",
    val ttsPlaybackMode: TtsPlaybackMode = TtsPlaybackMode.AUTO,
    val geminiTtsVoice: GeminiTtsVoice = GeminiTtsVoice.KORE,
    val isRecallMaskEnabled: Boolean = false,
    val demoDataSeeded: Boolean = false,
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
            themeMode = AppThemeMode.fromNameOrDefault(prefs.getString(KEY_THEME_MODE, null)),
            appLanguage = AppLanguage.fromNameOrDefault(prefs.getString(KEY_APP_LANGUAGE, null)),
            fontScale = ReadingFontScale.fromNameOrDefault(prefs.getString(KEY_FONT_SCALE, null)),
            ttsSpeechSpeed = TtsSpeechSpeed.fromNameOrDefault(prefs.getString(KEY_TTS_SPEED, null)),
            ttsPreferredVoiceId = prefs.getString(KEY_TTS_VOICE_ID, "").orEmpty(),
            ttsPlaybackMode = TtsPlaybackMode.fromNameOrDefault(prefs.getString(KEY_TTS_PLAYBACK_MODE, null)),
            geminiTtsVoice = GeminiTtsVoice.fromNameOrDefault(prefs.getString(KEY_GEMINI_TTS_VOICE, null)),
            isRecallMaskEnabled = prefs.getBoolean(KEY_RECALL_MASK_ENABLED, false),
            demoDataSeeded = prefs.getBoolean(KEY_DEMO_DATA_SEEDED, false),
        )
    }

    fun saveApiConfig(apiKey: String, modelName: String) {
        val normalizedModel = GeminiModelOptions.sanitizeModelName(modelName)
        secretPrefs.edit()
            .putString(KEY_API_KEY, apiKey.trim())
            .apply()
        prefs.edit()
            .putString(KEY_MODEL_NAME, normalizedModel)
            .remove(KEY_API_KEY)
            .apply()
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
        prefs.edit().putBoolean(KEY_SHOW_KANA, showKana).apply()
    }

    fun saveRecallMaskEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_RECALL_MASK_ENABLED, enabled).apply()
    }

    fun saveBatchCount(count: Int) {
        if (count in GeminiModelOptions.DEFAULT_BATCH_COUNT..GeminiModelOptions.MAX_BATCH_COUNT) {
            prefs.edit().putInt(KEY_BATCH_COUNT, count).apply()
        }
    }

    fun saveSelectedScenario(scenario: StudyScenario) {
        prefs.edit().putString(KEY_SCENARIO, scenario.name).apply()
    }

    fun saveReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER_ENABLED, enabled).apply()
    }

    fun saveReminderTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_REMINDER_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_REMINDER_MINUTE, minute.coerceIn(0, 59))
            .apply()
    }

    fun saveThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun saveAppLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_APP_LANGUAGE, language.name).apply()
    }

    fun saveFontScale(scale: ReadingFontScale) {
        prefs.edit().putString(KEY_FONT_SCALE, scale.name).apply()
    }

    fun saveTtsSpeechSpeed(speed: TtsSpeechSpeed) {
        prefs.edit().putString(KEY_TTS_SPEED, speed.name).apply()
    }

    fun saveTtsPreferredVoiceId(voiceId: String) {
        prefs.edit().putString(KEY_TTS_VOICE_ID, voiceId.trim()).apply()
    }

    fun saveTtsPlaybackMode(mode: TtsPlaybackMode) {
        prefs.edit().putString(KEY_TTS_PLAYBACK_MODE, mode.name).apply()
    }

    fun saveGeminiTtsVoice(voice: GeminiTtsVoice) {
        prefs.edit().putString(KEY_GEMINI_TTS_VOICE, voice.name).apply()
    }

    fun markDemoDataSeeded() {
        prefs.edit().putBoolean(KEY_DEMO_DATA_SEEDED, true).apply()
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
        const val KEY_THEME_MODE = "app_theme_mode"
        const val KEY_APP_LANGUAGE = "app_language"
        const val KEY_FONT_SCALE = "reading_font_scale"
        const val KEY_TTS_SPEED = "tts_speech_speed"
        const val KEY_TTS_VOICE_ID = "tts_preferred_voice_id"
        const val KEY_TTS_PLAYBACK_MODE = "tts_playback_mode"
        const val KEY_GEMINI_TTS_VOICE = "gemini_tts_voice"
        const val KEY_RECALL_MASK_ENABLED = "recall_mask_enabled"
        const val KEY_DEMO_DATA_SEEDED = "demo_data_seeded_v1"
    }
}
