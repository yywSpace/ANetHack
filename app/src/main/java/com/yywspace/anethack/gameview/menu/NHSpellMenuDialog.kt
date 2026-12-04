package com.yywspace.anethack.gameview.menu

import android.content.Context
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.yywspace.anethack.R
import com.yywspace.anethack.entity.NHSpell
import com.yywspace.anethack.gameapi.menu.NHMenuRequest
import com.yywspace.anethack.gamedata.CoreText
import com.yywspace.anethack.gameview.dialog.NHEmbeddedDialog

/** 法术菜单的请求式 UI。 */
object NHSpellMenuDialog {
    const val TAG = "spell_menu"

    fun isSpellMenu(title: String): Boolean =
        CoreText.spellMenuRegex().matches(title)

    fun show(
        context: Context,
        dialogs: NHEmbeddedDialog,
        request: NHMenuRequest
    ) {
        val view = View.inflate(context, R.layout.dialog_spell_menu, null)
        view.findViewById<TextView>(R.id.spell_title).apply {
            text = request.menu.title
            visibility = if (request.menu.title.isBlank()) View.GONE else View.VISIBLE
        }
        val table = view.findViewById<TableLayout>(R.id.spell_table)
        val rows = request.menu.items.map { it.toRow() }
        buildTable(table, rows) { item ->
            if (request.mode != com.yywspace.anethack.gameapi.menu.NHMenuSelectMode.NONE) {
                dialogs.dismiss(TAG)
                request.select(longArrayOf(item.identifier, item.selectedCount))
            }
        }
        view.findViewById<View>(R.id.spell_cancel).setOnClickListener {
            dialogs.dismiss(TAG)
            request.cancel()
        }
        dialogs.show(TAG, view)
    }

    private fun buildTable(
        table: TableLayout,
        items: List<NHMenuRow>,
        onClick: (NHMenuRow) -> Unit
    ) {
        val context = table.context
        table.removeAllViews()
        val header = items.firstOrNull { it.isHeader() }?.title?.value.orEmpty()
        table.addView(buildHeader(context, NHSpell.headerLabels(header)))

        val ripple = TypedValue().also {
            context.theme.resolveAttribute(android.R.attr.selectableItemBackground, it, true)
        }
        items.filterNot { it.isHeader() }.forEach { item ->
            table.addView(buildRow(context, item, ripple.resourceId, onClick))
        }
    }

    private fun buildHeader(context: Context, labels: List<String>): TableRow {
        return TableRow(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(
                text(context, labels.getOrNull(0).orEmpty()).apply {
                    gravity = Gravity.CENTER
                    layoutParams = TableRow.LayoutParams(
                        TableRow.LayoutParams.WRAP_CONTENT,
                        TableRow.LayoutParams.WRAP_CONTENT
                    ).apply {
                        span = 2
                        gravity = Gravity.CENTER_VERTICAL
                    }
                }
            )
            addView(columnCell(context, labels.getOrNull(1).orEmpty()))
            addView(columnCell(context, labels.getOrNull(2).orEmpty()))
            addView(columnCell(context, labels.getOrNull(3).orEmpty()))
        }
    }

    private fun buildRow(
        context: Context,
        item: NHMenuRow,
        rippleRes: Int,
        onClick: (NHMenuRow) -> Unit
    ): TableRow {
        val content = NHSpell.parse(spellText(item))
        return TableRow(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(context, 40)
            setBackgroundResource(rippleRes)
            isClickable = true
            setOnClickListener { onClick(item) }

            addView(
                text(context, item.accelerator.toString()).apply {
                    layoutParams = cellParams(dp(context, 18))
                }
            )
            addView(nameColumn(context, item, content))
            addView(columnCell(context, content?.level.orEmpty()))
            addView(
                columnCell(context, content?.category.orEmpty()).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
            )
            addView(columnCell(context, content?.fail.orEmpty()))
        }
    }

    private fun spellText(item: NHMenuRow): String = buildString {
        append(item.title.value)
        if (item.hasSubtitle())
            append(" ").append(item.subtitle)
    }

    private fun nameColumn(
        context: Context,
        item: NHMenuRow,
        content: NHSpell?
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 4), dp(context, 2), dp(context, 4), dp(context, 2))
            layoutParams = cellParams(TableRow.LayoutParams.WRAP_CONTENT)

            addView(
                text(context, content?.name ?: item.title.toString()).apply {
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
            )

            val parts = buildList {
                content?.retention?.takeIf { it.isNotEmpty() }?.let(::add)
                content?.turns?.let(::add)
            }
            if (parts.isNotEmpty()) {
                addView(
                    text(context, parts.joinToString("  ")).apply {
                        textSize = 12f
                        gravity = Gravity.START or Gravity.CENTER_VERTICAL
                        setTextColor(ContextCompat.getColor(context, R.color.app_text_secondary))
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    }
                )
            }
        }
    }

    private fun columnCell(context: Context, value: String): TextView =
        text(context, value).apply {
            layoutParams = cellParams(TableRow.LayoutParams.MATCH_PARENT)
        }

    private fun text(context: Context, value: String): TextView = TextView(context).apply {
        text = value
        gravity = Gravity.CENTER
    }

    private fun cellParams(width: Int): TableRow.LayoutParams =
        TableRow.LayoutParams(width, TableRow.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_VERTICAL
        }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
