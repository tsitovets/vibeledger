package com.vibeledger.ui.theme

import android.content.Context

enum class AppTheme(val code: String) {
    STANDARD(code = "standard"),
    SKY_ORANGE(code = "sky_orange"),
    OCEAN_BREEZE(code = "ocean_breeze"),
    ;

    companion object {
        fun fromCode(code: String?): AppTheme =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: STANDARD
    }
}

object AppThemeManager {
    const val PREFS_NAME = "vibe_ledger_theme_prefs"
    const val KEY_THEME_CODE = "app_theme_code"

    fun getTheme(context: Context): AppTheme {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppTheme.fromCode(prefs.getString(KEY_THEME_CODE, AppTheme.STANDARD.code))
    }

    fun setTheme(context: Context, theme: AppTheme) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_CODE, theme.code)
            .commit()
    }
}
