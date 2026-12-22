package com.yywspace.anethack

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import java.time.Instant
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty
import com.yywspace.anethack.gameview.menu.MenuActionKey


class SharedPreferencesUtils(val context: Context) {

    private val preferences: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

    private var inputPrompts by SharedPreferenceDelegates.stringSet()

    var immersiveMode by SharedPreferenceDelegates.boolean(true)
    var textReflow by SharedPreferenceDelegates.boolean(true)
    var keyboardVibrate by SharedPreferenceDelegates.boolean(true)
    var tileSet by SharedPreferenceDelegates.string("ascii")
    var customTileWidth by SharedPreferenceDelegates.int(32)
    var customTileHeight by SharedPreferenceDelegates.int(32)
    var customTileSetVersion by SharedPreferenceDelegates.int(0)
    var showIndicator by SharedPreferenceDelegates.boolean(true)
    var playAnimations by SharedPreferenceDelegates.boolean(true)
    var showLastTravelIndicator by SharedPreferenceDelegates.boolean(true)
    var indicatorSymbols by SharedPreferenceDelegates.string("<>")
    var userMapLegendEntries by SharedPreferenceDelegates.string(
        context.getString(R.string.default_map_legend_entries)
    )
    var deadZonePercent by SharedPreferenceDelegates.int(70)
    var smoothCamera by SharedPreferenceDelegates.boolean(false)
    var mapLongPressFar by SharedPreferenceDelegates.string("popup")
    var mapLongPressLook by SharedPreferenceDelegates.boolean(true)
    var mapAfterPanAction by SharedPreferenceDelegates.string("travel")
    var showMinimap by SharedPreferenceDelegates.boolean(true)
    var priceId by SharedPreferenceDelegates.boolean(false)
    var monsterInfo by SharedPreferenceDelegates.boolean(false)
    var itemInfo by SharedPreferenceDelegates.boolean(false)
    var menuActions by SharedPreferenceDelegates.stringSet(
        setOf(MenuActionKey.AMOUNT.key, MenuActionKey.ITEM.key, MenuActionKey.PRICE.key)
    )
    var messageNewColor by SharedPreferenceDelegates.string2int(2)
    var userSound by SharedPreferenceDelegates.boolean(false)
    var internalSound by SharedPreferenceDelegates.boolean(true)
    /** 已安装资源对应的 app versionCode，用于资源更新 */
    var installedAssetVersionCode by SharedPreferenceDelegates.int(-1)

    init {
        // 第一次进入游戏时，把当前界面语言的默认图例保存成用户可见、可编辑的一份配置。
        if (!preferences.contains("userMapLegendEntries")) {
            preferences.edit {
                putString("userMapLegendEntries", context.getString(R.string.default_map_legend_entries))
            }
        }
    }


    /** 解析存储条目 "prompt-时间戳"：用最后一个 '-' 分隔，prompt 内含 '-' 也不受影响 */
    private fun splitPrompt(entry: String): Pair<String, Long> {
        val idx = entry.lastIndexOf('-')
        return if (idx > 0)
            entry.substring(0, idx) to (entry.substring(idx + 1).toLongOrNull() ?: 0L)
        else
            entry to 0L
    }

    /** 历史输入（最近使用的在前；读取时按时间排序，不受 Set 无序存储影响） */
    fun getInputPrompts(): List<String> {
        return inputPrompts.map { splitPrompt(it) }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    fun addInputPrompts(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty())
            return
        val prompts = inputPrompts.map { splitPrompt(it) }
            .filterNot { it.first.equals(trimmed, ignoreCase = true) } // 大小写不敏感去重，保留最新
            .toMutableList()
        prompts.add(trimmed to Instant.now().epochSecond)
        inputPrompts = prompts.sortedByDescending { it.second }
            .take(50) // 最多保留 50 条
            .map { "${it.first}-${it.second}" }
            .toSet()
    }
    private object SharedPreferenceDelegates {

        fun int(defaultValue: Int = 0) = object : ReadWriteProperty<SharedPreferencesUtils, Int> {

            override fun getValue(thisRef: SharedPreferencesUtils, property: KProperty<*>): Int {
                return thisRef.preferences.getInt(property.name, defaultValue)
            }

            override fun setValue(thisRef: SharedPreferencesUtils, property: KProperty<*>, value: Int) {
                thisRef.preferences.edit { putInt(property.name, value) }
            }
        }

        fun string2int(defaultValue: Int = 0) = object : ReadWriteProperty<SharedPreferencesUtils, Int> {
            override fun getValue(thisRef: SharedPreferencesUtils, property: KProperty<*>): Int {
                return try {
                    thisRef.preferences.getString(property.name, defaultValue.toString())
                        ?.toIntOrNull() ?: defaultValue
                } catch (_: ClassCastException) {
                    thisRef.preferences.getInt(property.name, defaultValue)
                }
            }

            override fun setValue(thisRef: SharedPreferencesUtils, property: KProperty<*>, value: Int) {
                thisRef.preferences.edit { putString(property.name, value.toString()) }
            }
        }

        fun boolean(defaultValue: Boolean = false) = object : ReadWriteProperty<SharedPreferencesUtils, Boolean> {
            override fun getValue(thisRef: SharedPreferencesUtils, property: KProperty<*>): Boolean {
                return thisRef.preferences.getBoolean(property.name, defaultValue)
            }

            override fun setValue(thisRef: SharedPreferencesUtils, property: KProperty<*>, value: Boolean) {
                thisRef.preferences.edit { putBoolean(property.name, value) }
            }
        }

        fun string(defaultValue: String? = null) = object : ReadWriteProperty<SharedPreferencesUtils, String?> {
            override fun getValue(thisRef: SharedPreferencesUtils, property: KProperty<*>): String? {
                return thisRef.preferences.getString(property.name, defaultValue)
            }

            override fun setValue(thisRef: SharedPreferencesUtils, property: KProperty<*>, value: String?) {
                thisRef.preferences.edit { putString(property.name, value) }
            }
        }

        fun stringSet(defaultValue: Set<String> = emptySet()) = object : ReadWriteProperty<SharedPreferencesUtils, Set<String>> {
            override fun getValue(thisRef: SharedPreferencesUtils, property: KProperty<*>): Set<String> {
                return thisRef.preferences.getStringSet(property.name, defaultValue)?: emptySet()
            }

            override fun setValue(thisRef: SharedPreferencesUtils, property: KProperty<*>, value: Set<String>) {
                thisRef.preferences.edit { putStringSet(property.name, value) }
            }
        }
    }
}
