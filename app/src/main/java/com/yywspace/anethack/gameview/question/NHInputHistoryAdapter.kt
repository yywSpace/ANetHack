package com.yywspace.anethack.gameview.question

import android.content.Context
import android.widget.ArrayAdapter
import android.widget.Filter
import com.yywspace.anethack.R

/**
 * 输入历史下拉适配器。
 *
 * AutoCompleteTextView 默认的 ArrayAdapter 只匹配开头；这里改为不区分大小写地
 * 匹配任意位置。结果顺序沿用历史记录本身的顺序。
 *
 * 必须保留一份独立的历史快照：ArrayAdapter 会清空它持有的列表，而输入框在
 * 文本低于筛选阈值时也会调用 filter(null)。如果两者共用同一个列表，历史数据
 * 会在第一次筛选时被清掉，后续输入就再也找不到任何记录。
 */
class NHInputHistoryAdapter(
    context: Context,
    history: List<String>
) : ArrayAdapter<String>(context, R.layout.item_input_history, history.toMutableList()) {

    private val allItems = history.toList()

    private val historyFilter = object : Filter() {
        override fun performFiltering(constraint: CharSequence?): FilterResults =
            FilterResults().apply {
                val matches = filterInputHistory(allItems, constraint?.toString().orEmpty())
                values = matches
                count = matches.size
            }

        @Suppress("UNCHECKED_CAST")
        override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
            setNotifyOnChange(false)
            clear()
            addAll((results?.values as? List<String>).orEmpty())
            notifyDataSetChanged()
        }
    }

    override fun getFilter(): Filter = historyFilter
}

internal fun filterInputHistory(history: List<String>, query: String): List<String> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()
    return history.filter { it.contains(needle, ignoreCase = true) }
}
