package com.example.widget

import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.data.GeminiApiClient

/**
 * 统一解析来自「桌面小部件点击」「长按桌面应用图标快捷菜单」「系统文本/图片分享」「划词菜单」与「每日智能提醒」的深链动作。
 */
sealed interface LauncherDeepLink {
    data class OpenCard(val cardId: String) : LauncherDeepLink
    data object OpenQuickDraw : LauncherDeepLink
    data object OpenPasteAnalyze : LauncherDeepLink
    data object RequestPinWidget : LauncherDeepLink
    data class OpenPasteWithText(val text: String) : LauncherDeepLink
    data class OpenImageAnalyze(val imageUriString: String) : LauncherDeepLink
    data object OpenDueReview : LauncherDeepLink
}

object LauncherShortcutsManager {
    const val ACTION_SHORTCUT_QUICK_DRAW = "com.example.action.SHORTCUT_QUICK_DRAW"
    const val ACTION_SHORTCUT_PASTE_ANALYZE = "com.example.action.SHORTCUT_PASTE_ANALYZE"
    const val ACTION_SHORTCUT_PIN_WIDGET = "com.example.action.SHORTCUT_PIN_WIDGET"
    const val ACTION_REMINDER_OPEN_DUE = "com.example.action.REMINDER_OPEN_DUE"

    const val EXTRA_WIDGET_OPEN_GENERATOR = "extra_widget_open_generator"

    fun parseLaunchAction(intent: Intent?): LauncherDeepLink? {
        if (intent == null) return null
        return when (intent.action) {
            ACTION_SHORTCUT_QUICK_DRAW -> LauncherDeepLink.OpenQuickDraw
            ACTION_SHORTCUT_PASTE_ANALYZE -> LauncherDeepLink.OpenPasteAnalyze
            ACTION_SHORTCUT_PIN_WIDGET -> LauncherDeepLink.RequestPinWidget
            ACTION_REMINDER_OPEN_DUE -> LauncherDeepLink.OpenDueReview
            Intent.ACTION_PROCESS_TEXT -> {
                val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
                if (selected.isNotEmpty()) {
                    LauncherDeepLink.OpenPasteWithText(
                        selected.take(GeminiApiClient.MAX_PASTE_SOURCE_CHARS),
                    )
                } else {
                    null
                }
            }
            Intent.ACTION_SEND -> {
                val mimeType = intent.type.orEmpty().lowercase()
                when {
                    mimeType.startsWith("text/") -> {
                        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                            ?.trim()
                            .orEmpty()
                        if (sharedText.isNotEmpty()) {
                            LauncherDeepLink.OpenPasteWithText(
                                sharedText.take(GeminiApiClient.MAX_PASTE_SOURCE_CHARS),
                            )
                        } else {
                            null
                        }
                    }
                    mimeType.startsWith("image/") -> {
                        val streamUri = extractSharedStreamUri(intent)
                        if (streamUri != null) {
                            LauncherDeepLink.OpenImageAnalyze(streamUri.toString())
                        } else {
                            null
                        }
                    }
                    else -> null
                }
            }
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

    @Suppress("DEPRECATION")
    private fun extractSharedStreamUri(intent: Intent): Uri? {
        val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }
        if (streamUri != null) return streamUri
        return intent.clipData
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.uri
    }
}
