package com.example.widget

import android.content.Intent

/**
 * 统一解析来自「桌面小部件点击」与「长按桌面应用图标快捷菜单（App Shortcuts）」的深链动作。
 */
sealed interface LauncherDeepLink {
    data class OpenCard(val cardId: String) : LauncherDeepLink
    data object OpenQuickDraw : LauncherDeepLink
    data object OpenPasteAnalyze : LauncherDeepLink
    data object RequestPinWidget : LauncherDeepLink
}

object LauncherShortcutsManager {
    const val ACTION_SHORTCUT_QUICK_DRAW = "com.example.action.SHORTCUT_QUICK_DRAW"
    const val ACTION_SHORTCUT_PASTE_ANALYZE = "com.example.action.SHORTCUT_PASTE_ANALYZE"
    const val ACTION_SHORTCUT_PIN_WIDGET = "com.example.action.SHORTCUT_PIN_WIDGET"

    const val EXTRA_WIDGET_OPEN_GENERATOR = "extra_widget_open_generator"

    fun parseLaunchAction(intent: Intent?): LauncherDeepLink? {
        if (intent == null) return null
        return when (intent.action) {
            ACTION_SHORTCUT_QUICK_DRAW -> LauncherDeepLink.OpenQuickDraw
            ACTION_SHORTCUT_PASTE_ANALYZE -> LauncherDeepLink.OpenPasteAnalyze
            ACTION_SHORTCUT_PIN_WIDGET -> LauncherDeepLink.RequestPinWidget
            else -> {
                if (intent.getBooleanExtra(EXTRA_WIDGET_OPEN_GENERATOR, false)) {
                    return LauncherDeepLink.OpenQuickDraw
                }
                val cardId = intent.getStringExtra(DailyStudyWidgetProvider.EXTRA_WIDGET_CARD_ID)?.trim()
                if (!cardId.isNullOrEmpty()) {
                    LauncherDeepLink.OpenCard(cardId)
                } else {
                    null
                }
            }
        }
    }
}
