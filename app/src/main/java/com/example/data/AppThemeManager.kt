package com.example.data

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import com.example.model.AppThemeMode

/**
 * 统一解析浅色/深色主题，并在 Android 12+ 上同步系统级每应用夜间模式
 * (`UiModeManager.setApplicationNightMode`)，使冷启动 StartingWindow / SplashScreen
 * 无需等待首帧渲染即可命中用户已选主题。
 */
object AppThemeManager {

    fun resolveDarkTheme(themeMode: AppThemeMode, isSystemDark: Boolean): Boolean {
        return when (themeMode) {
            AppThemeMode.SYSTEM -> isSystemDark
            AppThemeMode.LIGHT -> false
            AppThemeMode.DARK -> true
        }
    }

    fun isSystemInDarkMode(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    fun resolveDarkTheme(context: Context, themeMode: AppThemeMode): Boolean {
        return resolveDarkTheme(themeMode, isSystemInDarkMode(context))
    }

    fun syncSystemNightMode(context: Context, themeMode: AppThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val uiModeManager = context.getSystemService(UiModeManager::class.java) ?: return
        val targetMode = when (themeMode) {
            AppThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            AppThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
            AppThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
        }
        runCatching {
            uiModeManager.setApplicationNightMode(targetMode)
        }
    }
}
