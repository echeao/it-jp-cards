package com.example.tts

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.runtime.compositionLocalOf
import com.example.R
import com.example.model.JapaneseVoiceOption
import java.util.Locale

enum class AudioSourceKind {
    IMPORTED_PACK,
    BUNDLED_PACK,
    GEMINI_CACHE,
    GEMINI_LIVE,
    GOOGLE_FREE,
    SYSTEM_TTS,
}

data class ActiveAudioFeedback(
    val lastPlayedText: String? = null,
    val lastPlayedSourceKind: AudioSourceKind? = null,
    val lastPlayedSourceLabel: String? = null,
    val isOfflineReady: (String) -> Boolean = { true },
)

val LocalAudioFeedback = compositionLocalOf { ActiveAudioFeedback() }

data class TtsEngineStatus(
    val isReady: Boolean = false,
    val isJapaneseAvailable: Boolean = false,
    val isSystemTtsChecked: Boolean = false,
    val isSystemJapaneseAvailable: Boolean = false,
    val isGoogleEngine: Boolean = false,
    val engineLabel: String = "离线语音包",
    val activeVoiceId: String = "",
    val activeVoiceLabel: String = "离线语音包优先 · 无需系统日语包",
    val fallbackEngineBadge: String = "Google 免费",
    val fallbackEngineDetail: String = "未命中离线包时在线实时朗读，不写入离线缓存",
    val lastPlayedSourceLabel: String? = null,
    val lastPlayedSourceKind: AudioSourceKind? = null,
    val lastPlayedText: String? = null,
    val bundledAudioCount: Int = 0,
    val importedAudioCount: Int = 0,
    val importedAudioBytes: Long = 0L,
    val cachedAudioCount: Int = 0,
    val availableVoices: List<JapaneseVoiceOption> = emptyList(),
)

/**
 * 系统 TTS 日语音色发现、自然度打分、韵律预处理及系统设置跳转辅助模块。
 * 从 JapaneseTtsManager 拆分，保持音频播放管线与系统音色策略职责清晰解耦。
 */
internal object SystemVoiceSelector {

    fun discoverAndSelectVoice(
        engine: TextToSpeech,
        preferredSystemVoiceId: String,
        isDeviceOnline: Boolean,
    ): Pair<List<Voice>, Voice?> {
        val allVoices = runCatching { engine.voices.orEmpty() }.getOrElse { emptyList() }
        val japaneseVoices = allVoices
            .filter { voice ->
                voice.locale?.language.equals("ja", ignoreCase = true) &&
                    !isVoiceNotInstalled(voice)
            }
            .sortedByDescending { scoreVoiceNaturalness(it, allowNetwork = isDeviceOnline) }

        val chosenVoice: Voice? = when {
            preferredSystemVoiceId.isNotBlank() -> {
                val manual = japaneseVoices.firstOrNull { it.name == preferredSystemVoiceId }
                when {
                    manual != null && (!manual.isNetworkConnectionRequired || isDeviceOnline) -> manual
                    else -> japaneseVoices.firstOrNull { !it.isNetworkConnectionRequired }
                        ?: japaneseVoices.firstOrNull()
                }
            }

            else -> {
                japaneseVoices.firstOrNull { !it.isNetworkConnectionRequired || isDeviceOnline }
                    ?: japaneseVoices.firstOrNull()
            }
        }
        return japaneseVoices to chosenVoice
    }

    fun scoreVoiceNaturalness(voice: Voice, allowNetwork: Boolean): Int {
        var score = 0
        val name = voice.name.lowercase(Locale.ROOT)
        score += when {
            voice.quality >= Voice.QUALITY_VERY_HIGH -> 520
            voice.quality >= Voice.QUALITY_HIGH -> 380
            voice.quality >= Voice.QUALITY_NORMAL -> 180
            else -> 20
        }
        if (name.contains("neural") || name.contains("wavenet") || name.contains("studio")) {
            score += 240
        }
        when {
            name.contains("ja-jp-x-jab") -> score += 160
            name.contains("ja-jp-x-jad") -> score += 155
            name.contains("ja-jp-x-htm") -> score += 150
            name.contains("ja-jp-x-jac") -> score += 135
            name.contains("ja-jp") -> score += 80
        }
        score += when {
            voice.latency <= Voice.LATENCY_VERY_LOW -> 45
            voice.latency <= Voice.LATENCY_LOW -> 30
            voice.latency <= Voice.LATENCY_NORMAL -> 15
            else -> 0
        }
        score += if (voice.isNetworkConnectionRequired) {
            if (allowNetwork) 60 else -600
        } else {
            90
        }
        return score
    }

    fun toVoiceOption(
        voice: Voice,
        fallbackIndex: Int,
        isUsingGoogleEngine: Boolean,
        localizedContext: Context? = null,
    ): JapaneseVoiceOption {
        val name = voice.name.lowercase(Locale.ROOT)
        val friendlyName = if (localizedContext != null) {
            when {
                name.contains("ja-jp-x-jab") -> localizedContext.getString(R.string.tts_voice_google_female_a)
                name.contains("ja-jp-x-jad") -> localizedContext.getString(R.string.tts_voice_google_male)
                name.contains("ja-jp-x-htm") -> localizedContext.getString(R.string.tts_voice_google_female_b)
                name.contains("ja-jp-x-jac") -> localizedContext.getString(R.string.tts_voice_google_male_calm)
                name.contains("neural") || name.contains("wavenet") ->
                    localizedContext.getString(R.string.tts_voice_google_neural, fallbackIndex)
                isUsingGoogleEngine -> localizedContext.getString(R.string.tts_voice_google_generic, fallbackIndex)
                else -> localizedContext.getString(R.string.tts_voice_system_generic, fallbackIndex)
            }
        } else {
            when {
                name.contains("ja-jp-x-jab") -> "Google 日语自然女声 A"
                name.contains("ja-jp-x-jad") -> "Google 日语自然男声"
                name.contains("ja-jp-x-htm") -> "Google 日语自然女声 B"
                name.contains("ja-jp-x-jac") -> "Google 日语沉稳男声"
                name.contains("neural") || name.contains("wavenet") -> "Google 神经网络日语 #$fallbackIndex"
                isUsingGoogleEngine -> "Google 日语音色 #$fallbackIndex"
                else -> "系统日语音色 #$fallbackIndex"
            }
        }
        val qualityBadge = if (localizedContext != null) {
            when {
                voice.isNetworkConnectionRequired && voice.quality >= Voice.QUALITY_HIGH ->
                    localizedContext.getString(R.string.tts_badge_cloud_hd)
                voice.isNetworkConnectionRequired ->
                    localizedContext.getString(R.string.tts_badge_cloud_natural)
                voice.quality >= Voice.QUALITY_VERY_HIGH ->
                    localizedContext.getString(R.string.tts_badge_offline_uhd)
                voice.quality >= Voice.QUALITY_HIGH ->
                    localizedContext.getString(R.string.tts_badge_offline_hd)
                else -> localizedContext.getString(R.string.tts_badge_offline_std)
            }
        } else {
            when {
                voice.isNetworkConnectionRequired && voice.quality >= Voice.QUALITY_HIGH -> "云端超拟真"
                voice.isNetworkConnectionRequired -> "云端自然"
                voice.quality >= Voice.QUALITY_VERY_HIGH -> "离线超高清"
                voice.quality >= Voice.QUALITY_HIGH -> "离线高清"
                else -> "离线标准"
            }
        }
        return JapaneseVoiceOption(
            id = voice.name,
            displayName = friendlyName,
            qualityBadge = qualityBadge,
            isNetworkVoice = voice.isNetworkConnectionRequired,
        )
    }

    fun isVoiceNotInstalled(voice: Voice): Boolean {
        val features = voice.features ?: return false
        return TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in features
    }

    fun preprocessForNaturalProsody(raw: String): String {
        return raw
            .replace("／", "、")
            .replace(" / ", "、")
            .replace("/", "、")
            .replace("・", "、")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun openSystemTtsSettings(context: Context): Boolean {
        return runCatching {
            val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
