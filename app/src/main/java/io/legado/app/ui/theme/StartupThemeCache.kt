package io.legado.app.ui.theme

import android.content.Context
import androidx.core.content.edit

/**
 * 记住上一次主题解析后的最终取色，供下次冷启动在 Compose 首帧前设置窗口背景。
 * 日/夜分槽保存：系统深浅色或应用换主题后，按当前 isDark 读取对应槽位，避免用过期颜色。
 * 系统启动窗（进程启动前）仍由静态启动主题控制，不在这里处理。
 */
object StartupThemeCache {
    private const val PREFS_NAME = "startup_theme_cache"

    private fun keyWindowBackground(isDark: Boolean) =
        if (isDark) "window_background_dark" else "window_background_light"

    private fun keySurface(isDark: Boolean) =
        if (isDark) "surface_dark" else "surface_light"

    private fun keyPrimary(isDark: Boolean) =
        if (isDark) "primary_dark" else "primary_light"

    fun save(
        context: Context,
        isDark: Boolean,
        windowBackground: Int,
        surface: Int,
        primary: Int,
    ) {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val bgKey = keyWindowBackground(isDark)
        val surfaceKey = keySurface(isDark)
        val primaryKey = keyPrimary(isDark)
        if (prefs.getInt(bgKey, 0) == windowBackground &&
            prefs.getInt(surfaceKey, 0) == surface &&
            prefs.getInt(primaryKey, 0) == primary
        ) return
        prefs.edit {
            putInt(bgKey, windowBackground)
            putInt(surfaceKey, surface)
            putInt(primaryKey, primary)
        }
    }

    fun windowBackground(context: Context, isDark: Boolean): Int? {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = keyWindowBackground(isDark)
        return if (prefs.contains(key)) prefs.getInt(key, 0) else null
    }

    fun surface(context: Context, isDark: Boolean): Int? {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = keySurface(isDark)
        return if (prefs.contains(key)) prefs.getInt(key, 0) else null
    }

    fun primary(context: Context, isDark: Boolean): Int? {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = keyPrimary(isDark)
        return if (prefs.contains(key)) prefs.getInt(key, 0) else null
    }
}
