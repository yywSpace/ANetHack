package com.yywspace.anethack.keybord

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.yywspace.anethack.AssetsUtils
import com.yywspace.anethack.i18n.AppLanguage
import java.io.File
import java.lang.reflect.Type

/** 命令栏 / 扩展面板里的一个按钮：显示的文字 + 实际发送的命令 */
data class CommandEntry(val label: String, val command: String)

/** 扩展面板的一行：是否启用 + 这一行的命令 */
data class CommandRow(
    val enabled: Boolean = true,
    val commands: MutableList<CommandEntry> = mutableListOf()
)

/** 导入/导出的整体配置：自定义键盘 + 扩展面板 + 命令栏 */
data class CommandConfig(
    /** 自定义键盘的中间三行 */
    val keyboard: List<List<CommandEntry>>? = null,
    val extra: List<CommandRow>? = null,
    val bar: List<CommandEntry>? = null
)

/**
 * 命令面板的持久化：直接读写应用私有目录里的两个 JSON 文件。
 *
 * - 首次启动时从 assets 复制一份默认配置到 [android.content.Context.getFilesDir]；
 * - 之后面板和编辑器都直接改这两个文件，不再经过 SharedPreferences。
 */
object CommandStore {

    private const val DIR = "commands"
    private const val ENGLISH_ASSET_DIR = "commands"
    private const val CHINESE_ASSET_DIR = "commands-zh"
    private const val BAR_FILE = "bottom_command_bar.json"
    private const val EXTRA_FILE = "extra_command_panel.json"

    private val gson = Gson()
    /** 导出用：带缩进、易读的格式 */
    private val prettyGson = GsonBuilder().setPrettyPrinting().create()

    private val barType: Type = object : TypeToken<List<CommandEntry>>() {}.type
    private val extraType: Type = object : TypeToken<List<CommandRow>>() {}.type

    /** 底部命令栏的命令 */
    fun readBar(context: Context): List<CommandEntry> =
        parseBar(readText(context, BAR_FILE))

    /** 当前 UI 语言对应的底部命令栏默认值 */
    fun readDefaultBar(context: Context): List<CommandEntry> =
        parseBar(readDefaultAsset(context, BAR_FILE))

    fun writeBar(context: Context, entries: List<CommandEntry>) {
        writeText(context, BAR_FILE, gson.toJson(entries, barType))
    }

    /** 扩展面板的分组命令 */
    fun readExtra(context: Context): List<CommandRow> =
        parseExtra(readText(context, EXTRA_FILE))

    /** 当前 UI 语言对应的扩展面板默认值 */
    fun readDefaultExtra(context: Context): List<CommandRow> =
        parseExtra(readDefaultAsset(context, EXTRA_FILE))

    private fun parseBar(text: String?): List<CommandEntry> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching { gson.fromJson<List<CommandEntry>>(text, barType) }
            .getOrNull().orEmpty()
    }

    private fun parseExtra(text: String?): List<CommandRow> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching { gson.fromJson<List<CommandRow>>(text, extraType) }
            .getOrNull().orEmpty()
    }

    /** 命令默认资源所在目录；命令标签属于 UI，跟随 UI 语言。 */
    private fun assetDir(context: Context): String =
        if (AppLanguage.usesChinese(context)) CHINESE_ASSET_DIR else ENGLISH_ASSET_DIR

    private fun readDefaultAsset(context: Context, name: String): String? =
        AssetsUtils.readText(context, "${assetDir(context)}/$name")

    /** 把命令栏、扩展面板、自定义键盘三份配置导出成一段格式化（带缩进）的 JSON 文本 */
    fun exportJson(
        bar: List<CommandEntry>,
        extra: List<CommandRow>,
        keyboard: List<List<CommandEntry>>
    ): String = prettyGson.toJson(CommandConfig(keyboard = keyboard, extra = extra, bar = bar)) + "\n"

    /** 解析导入的 JSON；格式不对返回 null */
    fun importJson(json: String): CommandConfig? =
        runCatching { gson.fromJson(json, CommandConfig::class.java) }.getOrNull()

    fun writeExtra(context: Context, rows: List<CommandRow>) {
        writeText(context, EXTRA_FILE, gson.toJson(rows, extraType))
    }

    /** 读文件；文件不存在时先从 assets 复制默认值过来 */
    private fun readText(context: Context, name: String): String? {
        val target = file(context, name)
        if (!target.exists()) {
            val default = readDefaultAsset(context, name) ?: return null
            runCatching {
                target.parentFile?.mkdirs()
                target.writeText(default)
            }
            return default
        }
        return runCatching { target.readText() }.getOrNull()
    }

    private fun writeText(context: Context, name: String, text: String) {
        runCatching {
            val target = file(context, name)
            target.parentFile?.mkdirs()
            target.writeText(text)
        }
    }

    private fun file(context: Context, name: String): File =
        File(File(context.filesDir, DIR), name)
}