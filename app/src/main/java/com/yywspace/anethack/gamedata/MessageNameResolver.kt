package com.yywspace.anethack.gamedata

import android.content.Context
import android.text.Spannable
import android.text.Spanned
import android.text.style.ClickableSpan
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import com.yywspace.anethack.SharedPreferencesUtils

/** 一条消息里的怪物匹配结果；同一名称可能匹配多个怪物。 */
data class MonsterMatch(
    val label: String,
    val monsters: List<Monster>
)

/** 一条消息里的物品匹配结果；同一结果可能对应多个物品。 */
data class ItemMatch(
    val label: String,
    val items: List<Item>
)

/** 一行消息里最终选中的名称：怪物或物品，二选一。 */
sealed interface ResolvedName {
    val length: Int
    data class Monster(val match: MonsterMatch, override val length: Int) : ResolvedName
    data class Item(val match: ItemMatch, override val length: Int) : ResolvedName
}

/**
 * 消息名称的统一分发：同一行同时匹配怪物和物品，只返回更长的那个。
 * 长度相同（或都命中）时优先怪物。
 */
object MessageNameResolver {

    private val monsterNamesByLower: Map<String, List<Monster>> by lazy {
        GameData.monsters
            .flatMap { monster -> monster.allNames.map { it.lowercase() to monster } }
            .groupBy({ it.first }, { it.second })
    }

    fun resolve(context: Context, line: String): ResolvedName? {
        val monster = if (SharedPreferencesUtils(context).monsterInfo)
            matchMonster(line) else null
        val item = if (SharedPreferencesUtils(context).itemInfo)
            matchItem(line) else null
        return when {
            monster != null && item != null ->
                if (monster.length >= item.length) monster else item
            monster != null -> monster
            item != null -> item
            else -> null
        }
    }

    fun highlight(
        context: Context,
        text: Spannable,
        from: Int,
        to: Int,
        onMonster: (MonsterMatch) -> Unit,
        onItem: (ItemMatch) -> Unit
    ) {
        if (to <= from)
            return
        GameData.ensureLoaded(context)
        var lineStart = from
        while (lineStart <= to) {
            val lineEnd = indexOfNewline(text, lineStart, to)
            if (lineEnd > lineStart) {
                val line = text.subSequence(lineStart, lineEnd).toString()
                when (val resolved = resolve(context, line)) {
                    is ResolvedName.Monster -> text.setSpan(
                        MessageNameSpan(
                            resolved.match,
                            resolved.match.monsters.first().colorValue,
                            onMonster
                        ),
                        lineStart,
                        lineEnd,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    is ResolvedName.Item -> text.setSpan(
                        MessageNameSpan(
                            resolved.match,
                            resolved.match.items.first().colorValue,
                            onItem
                        ),
                        lineStart,
                        lineEnd,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    null -> Unit
                }
            }
            if (lineEnd >= to)
                break
            lineStart = lineEnd + 1
        }
    }

    fun spanAtTouch(widget: TextView, event: MotionEvent): MessageNameSpan<*>? {
        val spannable = widget.text as? Spanned ?: return null
        val textLayout = widget.layout ?: return null
        val x = event.x - widget.totalPaddingLeft + widget.scrollX
        val y = event.y - widget.totalPaddingTop + widget.scrollY
        val line = textLayout.getLineForVertical(y.toInt())
        if (y < textLayout.getLineTop(line) || y > textLayout.getLineBottom(line))
            return null
        if (x < textLayout.getLineLeft(line) || x > textLayout.getLineRight(line))
            return null
        val offset = textLayout.getOffsetForHorizontal(line, x)
        return spanAt(spannable, offset, offset)
    }

    fun spanAtLine(widget: TextView, event: MotionEvent): MessageNameSpan<*>? {
        val spannable = widget.text as? Spanned ?: return null
        val textLayout = widget.layout ?: return null
        val y = event.y - widget.totalPaddingTop + widget.scrollY
        val line = textLayout.getLineForVertical(y.toInt())
        if (y < textLayout.getLineTop(line) || y > textLayout.getLineBottom(line))
            return null
        return spanAt(spannable, textLayout.getLineStart(line), textLayout.getLineEnd(line))
    }

    private fun spanAt(spannable: Spanned, start: Int, end: Int): MessageNameSpan<*>? =
        spannable.getSpans(start, end, MessageNameSpan::class.java).firstOrNull()

    private fun matchMonster(line: String): ResolvedName.Monster? {
        val lower = line.lowercase()
        val matches = monsterNamesByLower.keys.filter {
            it.isNotBlank() && lower.contains(it.lowercase())
        }
        val maxLength = matches.maxOfOrNull { it.length } ?: return null
        val monsters = matches
            .filter { it.length == maxLength }
            .flatMap { monsterNamesByLower[it].orEmpty() }
            .distinct()
        if (monsters.isEmpty())
            return null
        return ResolvedName.Monster(MonsterMatch(line, monsters), maxLength)
    }

    private fun matchItem(line: String): ResolvedName.Item? {
        val lookup = GameData.lookupItemsForTitle(line) ?: return null
        val items = lookup.specific.ifEmpty { lookup.category }
        if (items.isEmpty())
            return null
        val length = if (lookup.specific.isEmpty()) {
            // 只有类别命中：用类别名长度参与怪物/物品优先级比较。
            lookup.type.length
        } else {
            lookup.specific
                .flatMap { item -> listOfNotNull(item.name, item.appearance) }
                .filter { alias -> alias.isNotBlank() && line.contains(alias, ignoreCase = true) }
                .maxOfOrNull { it.length } ?: 0
        }
        if (length == 0)
            return null
        return ResolvedName.Item(ItemMatch(line, items), length)
    }

    private fun indexOfNewline(text: CharSequence, from: Int, limit: Int): Int {
        for (i in from until limit) {
            if (text[i] == '\n')
                return i
        }
        return limit
    }
}

/** 可点击名称：颜色、下划线和点击对象都由调用方决定。 */
class MessageNameSpan<T>(
    val value: T,
    private val color: Int,
    private val onClickValue: (T) -> Unit
) : ClickableSpan() {

    override fun onClick(widget: View) {
        onClickValue(value)
    }

    override fun updateDrawState(ds: android.text.TextPaint) {
        ds.color = color
        ds.isUnderlineText = true
    }
}
