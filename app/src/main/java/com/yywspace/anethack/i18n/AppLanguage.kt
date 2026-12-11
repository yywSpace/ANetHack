package com.yywspace.anethack.i18n

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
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

    const val CHINESE = "zh"
    const val ENGLISH = "en"

    fun apply(context: Context, value: String? = null) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val stored = prefs.getString(KEY_LANGUAGE, null)
        val language = value ?: stored ?: defaultLanguage()
        if (value != null || stored == null)
            prefs.edit { putString(KEY_LANGUAGE, language) }

        val tag = when (language) {
            CHINESE -> "zh-CN"
            ENGLISH -> "en"
            else -> null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList()
                else LocaleList.forLanguageTags(tag)
        } else {
            val locales = when (language) {
                CHINESE -> LocaleListCompat.forLanguageTags("zh-CN")
                ENGLISH -> LocaleListCompat.forLanguageTags("en")
                else -> LocaleListCompat.getEmptyLocaleList()
            }
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    /** 当前实际使用的 UI 语言；system 跟随系统语言，不依赖核心语言。 */
    fun current(context: Context): String {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return when (val stored = prefs.getString(KEY_LANGUAGE, null)) {
            CHINESE, ENGLISH -> stored
            else -> if (context.resources.configuration.locales[0].language == "zh")
                CHINESE else ENGLISH
        }
    }

    /** 当前 UI 语言是否中文；供 assets 等非资源内容选择语言。 */
    fun usesChinese(context: Context): Boolean = current(context) == CHINESE

    private fun defaultLanguage(): String =
        if (BuildConfig.IS_CN_CORE) CHINESE else ENGLISH
}
