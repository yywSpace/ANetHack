package com.yywspace.anethack.entity

import androidx.core.text.isDigitsOnly

data class NHMenuItem(
    val glyph: Int,
    val flags: Int,
    val identifier: Long,
    val accelerator: Char,
    val groupAcc: Char,
    val title: NHString,
    val preselected: Boolean
) {
    var isSelected:Boolean = preselected
    var subtitle:String = ""
    /** 大括号价格内容（如 "sell 7"），无则空串 */
    var priceQuote:String = ""
    var selectedCount :Long = -1
    var count = -1
    init {
        if(!isHeader() and !isHint()) {
            // 圆括号 → 子信息；大括号内容独立存到 priceQuote（如 "scroll (KO BATE) {sell 7}"
            // → 主标题 "scroll"，子信息 "KO BATE"，priceQuote "{sell 7}"）
            Regex("(.*?)\\s*(?<!\\[)\\((.*?)\\)\\s*(?:\\{(.*?)\\})?(?!])").find(title.value)?.apply {
                if(groupValues.size >= 3 && groupValues[1].isNotEmpty()) {
                    title.value = groupValues[1]
                    subtitle = groupValues[2]
                    priceQuote = if (groupValues[3].isNotEmpty()) "{${groupValues[3]}}" else ""
                }
            }
            // 大括号独立提取：兼容没有圆括号的文本（如 "scroll {sell 7}"）
            if (priceQuote.isEmpty()) {
                Regex("\\{(.*?)\\}").find(title.value)?.apply {
                    title.value = title.value.replace(" {${groupValues[1]}}", "").trim()
                    priceQuote = "{${groupValues[1]}}"
                }
            }

            val num = title.value.split(" ").first()
            count = if(num == "a" || num == "an")
                1
            else if(num.isDigitsOnly() && num.isNotEmpty())
                num.toInt()
            else
                -1
        }
    }

    fun isHeader():Boolean {
        return (accelerator.code == 0) and (identifier == 0L) and (title.attr == 128)
    }

    // 括号内用于提示上一个选项作用的Item，一般被括号括起来
    // (ignored unless some other choices are also picked)
    fun isHint():Boolean {
        return !isHeader() && (accelerator.code == 0) and (identifier == 0L)
    }

    fun hasSubtitle():Boolean {
        return subtitle.isNotEmpty()
    }

    /** 长按菜单里可配置的 action；key 同时用于偏好存储。 */
    enum class MenuActionKey(val key: String) {
        AMOUNT("amount"),
        ITEM("item"),
        PRICE("price")
    }
}
