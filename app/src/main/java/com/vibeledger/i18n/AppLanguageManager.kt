package com.vibeledger.i18n

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.vibeledger.ui.Formatters
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val locale: Locale,
) {
    RUSSIAN(code = "ru", locale = Locale.forLanguageTag("ru-BY")),
    ENGLISH(code = "en", locale = Locale.US),
    ;

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

object AppLanguageManager {
    const val PREFS_NAME = "vibe_ledger_language_prefs"
    const val KEY_LANGUAGE_CODE = "app_language_code"

    fun getLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE_CODE, AppLanguage.ENGLISH.code))
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE_CODE, language.code)
            .commit()
        applyLocaleDefaults(language)
    }

    fun wrapContext(base: Context): Context {
        val language = getLanguage(base)
        applyLocaleDefaults(language)
        val config = Configuration(base.resources.configuration)
        config.setLocale(language.locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(LocaleList(language.locale))
        }
        config.setLayoutDirection(language.locale)
        return base.createConfigurationContext(config)
    }

    private fun applyLocaleDefaults(language: AppLanguage) {
        Locale.setDefault(language.locale)
        Formatters.setLanguage(language)
    }
}
