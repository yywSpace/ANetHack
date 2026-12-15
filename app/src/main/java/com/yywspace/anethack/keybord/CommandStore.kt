package com.yywspace.anethack.keybord

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.yywspace.anethack.AssetsUtils
import com.yywspace.anethack.i18n.AppLanguage
import java.io.File
import java.lang.reflect.Type

/** 命令栏 / 命令面板里的一个按钮：显示文字 + 实际发送的命令 */
data class CommandEntry(val label: String, val command: String)

/** 命令面板的一类命令：是否启用 + 分类标题 + 命令 */
data class CommandCategory(
    val enabled: Boolean = true,
    val title: String? = null,
    val commands: MutableList<CommandEntry> = mutableListOf()
)

/** 导入/导出的整体配置：命令栏 + 命令面板。 */
data class CommandConfig(
    val bar: List<CommandEntry>? = null,
    val commandPad: List<CommandCategory>? = null
)

/**
 * 命令配置的持久化：应用私有目录里的 JSON 文件。
 *
 * 首次启动时从 assets 复制默认值；命令面板读取 command_pad.json。
 */
object CommandStore {
    private const val DIR = "commands"
    private const val ENGLISH_ASSET_DIR = "commands"
    private const val CHINESE_ASSET_DIR = "commands-zh"
    private const val BAR_FILE = "command_bar.json"
    private const val COMMAND_PAD_FILE = "command_pad.json"

    private val gson = Gson()
    private val prettyGson = GsonBuilder().setPrettyPrinting().create()

    private val barType: Type = object : TypeToken<List<CommandEntry>>() {}.type
    private val commandPadType: Type = object : TypeToken<List<CommandCategory>>() {}.type

    fun readBar(context: Context): List<CommandEntry> =
        parseBar(readText(context, BAR_FILE))

    fun readDefaultBar(context: Context): List<CommandEntry> =
        parseBar(readDefaultAsset(context, BAR_FILE))

    fun writeBar(context: Context, entries: List<CommandEntry>) {
        writeText(context, BAR_FILE, gson.toJson(entries, barType))
    }

    fun readCommandPad(context: Context): List<CommandCategory> =
        parseCommandPad(readText(context, COMMAND_PAD_FILE))

    fun readDefaultCommandPad(context: Context): List<CommandCategory> =
        parseCommandPad(readDefaultAsset(context, COMMAND_PAD_FILE))

    fun writeCommandPad(context: Context, categories: List<CommandCategory>) {
        writeText(context, COMMAND_PAD_FILE, gson.toJson(categories, commandPadType))
    }

    private fun parseBar(text: String?): List<CommandEntry> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching { gson.fromJson<List<CommandEntry>>(text, barType) }
            .getOrNull().orEmpty()
    }

    private fun parseCommandPad(text: String?): List<CommandCategory> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching {
            gson.fromJson<List<CommandCategory>>(text, commandPadType)
        }.getOrNull().orEmpty()
    }

    private fun assetDir(context: Context): String =
        if (AppLanguage.usesChinese(context)) CHINESE_ASSET_DIR else ENGLISH_ASSET_DIR

    private fun readDefaultAsset(context: Context, name: String): String? =
        AssetsUtils.readText(context, "${assetDir(context)}/$name")

    fun exportJson(
        bar: List<CommandEntry>,
        commandPad: List<CommandCategory>
    ): String = prettyGson.toJson(CommandConfig(bar = bar, commandPad = commandPad)) + "\n"

    fun importJson(json: String): CommandConfig? =
        runCatching { gson.fromJson(json, CommandConfig::class.java) }.getOrNull()

    /** 读文件；不存在时从 assets 复制默认值。 */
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
