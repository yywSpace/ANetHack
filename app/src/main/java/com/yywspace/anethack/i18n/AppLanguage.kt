package com.yywspace.anethack.i18n

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager
import com.yywspace.anethack.BuildConfig

/**
 * UI language selection.
 *
 * This controls Android resources only. The game core language is a separate
 * build-time choice and must not follow this preference.
 */
object AppLanguage {
    private const val KEY_LANGUAGE = "uiLanguage"

    const val SYSTEM = "system"
    const val CHINESE = "zh"
    const val ENGLISH = "en"

    fun apply(context: Context, value: String? = null) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val stored = prefs.getString(KEY_LANGUAGE, null)
        val language = value ?: stored ?: defaultLanguage()
        if (value != null || stored == null)
            prefs.edit { putString(KEY_LANGUAGE, language) }

        val locales = when (language) {
            CHINESE -> LocaleListCompat.forLanguageTags("zh-CN")
            ENGLISH -> LocaleListCompat.forLanguageTags("en")
            else -> LocaleListCompat.getEmptyLocaleList()
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    private fun defaultLanguage(): String =
        if (BuildConfig.IS_CN_CORE) CHINESE else ENGLISH
}
