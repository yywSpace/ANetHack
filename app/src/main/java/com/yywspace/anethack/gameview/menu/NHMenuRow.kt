package com.yywspace.anethack.gameview.menu

import androidx.core.text.isDigitsOnly
import com.yywspace.anethack.entity.NHString
import com.yywspace.anethack.gamedata.CoreText
import com.yywspace.anethack.gameapi.menu.NHMenuEntry

/**
 * 菜单项的 UI 行模型。
 *
 * 原始字段保存在 [entry] 中，标题渲染使用 [title]。
 * 选择状态属于一次 selectMenu 请求，但旧 UI 仍在行上保存。
 */
data class NHMenuRow(
    val entry: NHMenuEntry,
    val title: NHString,
    val subtitle: String,
    val priceQuote: String,
    val count: Int
) {
    var isSelected: Boolean = entry.preselected
    var selectedCount: Long = -1

    val glyph get() = entry.glyph
    val flags get() = entry.flags
    val identifier get() = entry.identifier
    val accelerator get() = entry.accelerator

    fun isHeader(): Boolean =
        entry.accelerator.code == 0 && entry.identifier == 0L && entry.attr == 128

    fun isHint(): Boolean =
        !isHeader() && entry.accelerator.code == 0 && entry.identifier == 0L

    fun hasSubtitle(): Boolean = subtitle.isNotEmpty()
}

/** 把 native 菜单项转换成 UI 行。 */
fun NHMenuEntry.toRow(): NHMenuRow {
    var title = text
    var subtitle = ""
    var priceQuote = ""

    val header = accelerator.code == 0 && identifier == 0L && attr == 128
    val hint = !header && accelerator.code == 0 && identifier == 0L
    if (!header && !hint) {
        // 圆括号 → 子信息；大括号内容独立存到 priceQuote
        Regex("(.*?)\\s*(?<!\\[)\\((.*?)\\)\\s*(?:\\{(.*?)\\})?(?!])")
            .find(title)?.apply {
                if (groupValues.size >= 3 && groupValues[1].isNotEmpty()) {
                    title = groupValues[1]
                    subtitle = groupValues[2]
                    priceQuote = if (groupValues[3].isNotEmpty()) "{${groupValues[3]}}" else ""
                }
            }
        // 兼容没有圆括号的文本
        if (priceQuote.isEmpty()) {
            Regex("\\{(.*?)\\}").find(title)?.apply {
                title = title.replace(" {${groupValues[1]}}", "").trim()
                priceQuote = "{${groupValues[1]}}"
            }
        }
    }

    val first = title.split(" ").firstOrNull().orEmpty()
    val count = when {
        CoreText.isSingularArticle(first) -> 1
        first.isNotEmpty() && first.isDigitsOnly() -> first.toInt()
        else -> -1
    }

    return NHMenuRow(
        entry = this,
        title = NHString(title, attr, color),
        subtitle = subtitle,
        priceQuote = priceQuote,
        count = count
    )
}
