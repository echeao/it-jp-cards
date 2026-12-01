package com.example.data

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.R
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.DeckOrigin
import com.example.model.DeckSourceFilter
import com.example.model.DeckStudyStatusFilter
import com.example.model.GeminiBatchTier
import com.example.model.GeminiTtsVoice
import com.example.model.HistoryFilter
import com.example.model.ReadingFontScale
import com.example.model.ResolvedAppLanguage
import com.example.model.StudyScenario
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.model.WidgetFeedMode
import com.example.model.WidgetVisualStyle
import java.util.Locale

/**
 * Current resolved display language in Compose tree, used by pure-function date/SRS helpers
 * and localized formatting that needs to react immediately when user toggles language.
 */
val LocalAppLanguage = staticCompositionLocalOf { ResolvedAppLanguage.ZH }

/**
 * ContextWrapper that overrides only [Resources] and [AssetManager] for in-app locale switching
 * while preserving the underlying host [Context] (e.g. `MainActivity`) in the `baseContext` chain.
 *
 * This ensures `LocalActivityResultRegistryOwner`, `LocalOnBackPressedDispatcherOwner`, `Activity`,
 * `Window`, `Theme`, and `applicationContext` lookups continue to resolve cleanly.
 */
internal class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources,
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
    override fun getAssets(): AssetManager = localizedResources.assets
}

object AppLocaleManager {

    fun resolve(
        preference: AppLanguage,
        systemLocale: Locale = Locale.getDefault(),
    ): ResolvedAppLanguage {
        return when (preference) {
            AppLanguage.ZH -> ResolvedAppLanguage.ZH
            AppLanguage.JA -> ResolvedAppLanguage.JA
            AppLanguage.SYSTEM -> {
                if (systemLocale.language.equals("ja", ignoreCase = true)) {
                    ResolvedAppLanguage.JA
                } else {
                    ResolvedAppLanguage.ZH
                }
            }
        }
    }

    fun toLocale(resolved: ResolvedAppLanguage): Locale {
        return when (resolved) {
            ResolvedAppLanguage.ZH -> Locale.SIMPLIFIED_CHINESE
            ResolvedAppLanguage.JA -> Locale.JAPANESE
        }
    }

    fun unwrapBaseContext(context: Context): Context {
        var current = context
        while (current is LocalizedContextWrapper) {
            val next = current.baseContext ?: break
            if (next === current) break
            current = next
        }
        return current
    }

    fun systemLocaleFrom(context: Context): Locale {
        val rawBase = unwrapBaseContext(context)
        val locales = rawBase.resources.configuration.locales
        return if (!locales.isEmpty) locales[0] else Locale.getDefault()
    }

    fun localizedConfiguration(
        baseConfig: Configuration,
        preference: AppLanguage,
        systemLocale: Locale = if (!baseConfig.locales.isEmpty) baseConfig.locales[0] else Locale.getDefault(),
    ): Configuration {
        val targetLocale = toLocale(resolve(preference, systemLocale))
        return Configuration(baseConfig).apply {
            setLocale(targetLocale)
        }
    }

    fun localizedContext(
        baseContext: Context,
        preference: AppLanguage,
    ): Context {
        val rawBase = unwrapBaseContext(baseContext)
        val systemLocale = systemLocaleFrom(rawBase)
        val config = localizedConfiguration(rawBase.resources.configuration, preference, systemLocale)
        val configContext = rawBase.createConfigurationContext(config)
        return LocalizedContextWrapper(rawBase, configContext.resources)
    }

    @StringRes
    fun modelBadgeRes(modelName: String): Int {
        val normalized = modelName.trim().removePrefix("models/").trim()
        return when (normalized) {
            "gemini-3.8-flash" -> R.string.model_badge_recommended_main
            "gemini-3.5-flash-lite" -> R.string.model_badge_fast_high_quota
            "gemini-3.6-flash" -> R.string.model_badge_stable_flash
            "gemini-4-hydrogen" -> R.string.model_badge_nextgen_fast
            "gemini-4-neon" -> R.string.model_badge_deep_analysis
            else -> when {
                normalized.contains("flash-lite", ignoreCase = true) -> R.string.model_badge_light_fast
                normalized.contains("flash", ignoreCase = true) -> R.string.model_badge_flash
                normalized.contains("neon", ignoreCase = true) ||
                    normalized.contains("carbon", ignoreCase = true) ||
                    normalized.contains("pro", ignoreCase = true) -> R.string.model_badge_advanced_reasoning
                else -> R.string.model_badge_custom
            }
        }
    }

    @StringRes
    fun batchTierLabelRes(tier: GeminiBatchTier): Int = when (tier) {
        GeminiBatchTier.RESTRICTED -> R.string.batch_tier_restricted
        GeminiBatchTier.LITE -> R.string.batch_tier_lite
        GeminiBatchTier.STANDARD_FLASH -> R.string.batch_tier_standard_flash
        GeminiBatchTier.FLAGSHIP -> R.string.batch_tier_flagship
    }
}

@StringRes
fun AppLanguage.segmentLabelRes(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.language_option_system_short
    AppLanguage.ZH -> R.string.language_option_zh_short
    AppLanguage.JA -> R.string.language_option_ja_short
}

@StringRes
fun AppLanguage.displayNameRes(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.language_option_system
    AppLanguage.ZH -> R.string.language_option_zh
    AppLanguage.JA -> R.string.language_option_ja
}

@StringRes
fun AppThemeMode.labelRes(): Int = when (this) {
    AppThemeMode.SYSTEM -> R.string.theme_mode_system
    AppThemeMode.LIGHT -> R.string.theme_mode_light
    AppThemeMode.DARK -> R.string.theme_mode_dark
}

@StringRes
fun ReadingFontScale.labelRes(): Int = when (this) {
    ReadingFontScale.STANDARD -> R.string.font_scale_standard
    ReadingFontScale.LARGE -> R.string.font_scale_large
}

@StringRes
fun TtsSpeechSpeed.labelRes(): Int = when (this) {
    TtsSpeechSpeed.SLOW -> R.string.tts_speed_slow
    TtsSpeechSpeed.NATURAL -> R.string.tts_speed_natural
    TtsSpeechSpeed.NATIVE -> R.string.tts_speed_native
}

@StringRes
fun TtsPlaybackMode.labelRes(): Int = when (this) {
    TtsPlaybackMode.AUTO -> R.string.tts_mode_auto
    TtsPlaybackMode.CLOUD_FREE -> R.string.tts_mode_cloud_free
    TtsPlaybackMode.SYSTEM_ONLY -> R.string.tts_mode_system_only
}

@StringRes
fun GeminiTtsVoice.displayNameRes(): Int = when (this) {
    GeminiTtsVoice.KORE -> R.string.gemini_voice_kore
    GeminiTtsVoice.AOEDE -> R.string.gemini_voice_aoede
    GeminiTtsVoice.ZEPHYR -> R.string.gemini_voice_zephyr
    GeminiTtsVoice.PUCK -> R.string.gemini_voice_puck
    GeminiTtsVoice.CHARON -> R.string.gemini_voice_charon
}

@StringRes
fun StudyScenario.displayNameRes(): Int = when (this) {
    StudyScenario.MIXED -> R.string.scenario_mixed_full
    StudyScenario.SPEC_READING -> R.string.scenario_spec_full
    StudyScenario.CODE_COMMENT -> R.string.scenario_code_full
    StudyScenario.INCIDENT_REPORT -> R.string.scenario_incident_full
    StudyScenario.TEAMS_CONFIRM -> R.string.scenario_teams_full
}

@StringRes
fun StudyScenario.shortLabelRes(): Int = when (this) {
    StudyScenario.MIXED -> R.string.scenario_mixed_short
    StudyScenario.SPEC_READING -> R.string.scenario_spec_short
    StudyScenario.CODE_COMMENT -> R.string.scenario_code_short
    StudyScenario.INCIDENT_REPORT -> R.string.scenario_incident_short
    StudyScenario.TEAMS_CONFIRM -> R.string.scenario_teams_short
}

@StringRes
fun HistoryFilter.labelRes(): Int = when (this) {
    HistoryFilter.ALL -> R.string.history_filter_all
    HistoryFilter.DUE -> R.string.history_filter_due
    HistoryFilter.MISTAKES -> R.string.history_filter_mistakes
    HistoryFilter.PENDING -> R.string.history_filter_pending
    HistoryFilter.MASTERED -> R.string.history_filter_mastered
}

@StringRes
fun DeckOrigin.labelRes(): Int = when (this) {
    DeckOrigin.BUILTIN -> R.string.deck_origin_builtin
    DeckOrigin.CUSTOM -> R.string.deck_origin_custom
    DeckOrigin.PREFETCH -> R.string.deck_origin_prefetch
    DeckOrigin.PERSONAL -> R.string.deck_origin_personal
}

@StringRes
fun DeckSourceFilter.labelRes(): Int = when (this) {
    DeckSourceFilter.ALL -> R.string.deck_source_all
    DeckSourceFilter.BUILTIN -> R.string.deck_source_builtin
    DeckSourceFilter.CUSTOM -> R.string.deck_source_custom
    DeckSourceFilter.PREFETCH -> R.string.deck_source_prefetch
    DeckSourceFilter.PERSONAL -> R.string.deck_source_personal
}

@StringRes
fun DeckStudyStatusFilter.labelRes(): Int = when (this) {
    DeckStudyStatusFilter.ALL -> R.string.deck_status_all
    DeckStudyStatusFilter.UNLEARNED -> R.string.deck_status_unlearned
    DeckStudyStatusFilter.LEARNED -> R.string.deck_status_learned
}

@StringRes
fun WidgetFeedMode.labelRes(): Int = when (this) {
    WidgetFeedMode.SMART_PRIORITY -> R.string.widget_feed_smart
    WidgetFeedMode.DUE_ONLY -> R.string.widget_feed_due
    WidgetFeedMode.FAVORITES_ONLY -> R.string.widget_feed_favorites
    WidgetFeedMode.MISTAKES_ONLY -> R.string.widget_feed_mistakes
}

@StringRes
fun WidgetFeedMode.shortLabelRes(): Int = when (this) {
    WidgetFeedMode.SMART_PRIORITY -> R.string.widget_feed_smart_short
    WidgetFeedMode.DUE_ONLY -> R.string.widget_feed_due_short
    WidgetFeedMode.FAVORITES_ONLY -> R.string.widget_feed_favorites_short
    WidgetFeedMode.MISTAKES_ONLY -> R.string.widget_feed_mistakes_short
}

@StringRes
fun WidgetVisualStyle.labelRes(): Int = when (this) {
    WidgetVisualStyle.STATIONERY -> R.string.widget_style_stationery
    WidgetVisualStyle.HYPER_GLASS -> R.string.widget_style_glass
    WidgetVisualStyle.HIGH_CONTRAST -> R.string.widget_style_contrast
}
