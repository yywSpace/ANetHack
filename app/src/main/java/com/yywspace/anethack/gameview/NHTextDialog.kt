package com.yywspace.anethack.gameview

import android.content.Context
import android.view.View
import android.widget.TextView
import com.yywspace.anethack.R
import com.yywspace.anethack.gamedata.CoreText
import com.yywspace.anethack.gameview.dialog.NHEmbeddedDialog

/** 只读文本弹窗，供 text window 和菜单文本共用。 */
object NHTextDialog {
    private const val TAG_TEXT = "nhw_text"

    fun show(
        context: Context,
        dialogs: NHEmbeddedDialog,
        content: String,
        blocking: Boolean = true,
        onDismiss: (() -> Unit)? = null
    ) {
        val view = View.inflate(context, R.layout.dialog_text, null)
        view.findViewById<TextView>(R.id.text_view).text = content
        view.findViewById<com.yywspace.anethack.gameview.dialog.NHDialogButtons>(R.id.text_buttons).apply {
            visibility = View.VISIBLE
            rightButton.apply {
                visibility = View.VISIBLE
                text = context.getString(R.string.dialog_confirm)
                setOnClickListener { dialogs.dismiss(TAG_TEXT) }
            }
        }
        dialogs.show(
            TAG_TEXT, view,
            onDismiss = if (blocking) onDismiss else null
        )
    }

    /**
     * @param format true 时把 C 侧折行重新拼回段落。
     *        判断依据：缩进层级相同、不是列表项/对齐表格、上一行不是完整句子 → 视为同段续行。
     */
    fun buildContent(textList: List<String>, format: Boolean = false): String {
        if (!format)
            return textList.joinToString("\n")

        // 按空行切块；块内默认是硬折行，直接拼起来交给 TextView 自动换行。
        // 列表、表格、ASCII 图等预格式化块保留原换行。
        val blocks = mutableListOf<MutableList<String>>()
        var block = mutableListOf<String>()
        for (raw in textList) {
            val line = raw.trimEnd()
            if (line.isBlank()) {
                if (block.isNotEmpty()) {
                    blocks.add(block)
                    block = mutableListOf()
                }
            } else {
                block.add(line)
            }
        }
        if (block.isNotEmpty())
            blocks.add(block)

        return blocks.joinToString("\n\n") { lines ->
            formatBlock(lines)
        }.trimEnd()
    }

    /** 需要保留换行的块：列表、带制表符/连续空格的表格或 ASCII 图。 */
    private fun isPreformattedBlock(lines: List<String>): Boolean =
        lines.any { isPreformatted(it) }

    private fun formatBlock(lines: List<String>): String {
        val titleAt = lines.indexOfFirst { isTitle(it) }
        if (titleAt in 0 until lines.lastIndex) {
            val out = mutableListOf<String>()
            val before = lines.take(titleAt)
            if (before.isNotEmpty())
                out.add(formatPlain(before))
            out.add(lines[titleAt].trimEnd())
            lines.drop(titleAt + 1).forEach { out.add(it.trimEnd()) }
            return out.joinToString("\n")
        }
        return formatPlain(lines)
    }

    private fun formatPlain(lines: List<String>): String =
        if (isPreformattedBlock(lines) || lines.all { looksLikeListEntry(it) })
            lines.joinToString("\n")
        else
            lines.joinToString(" ") { it.trim() }

    private fun looksLikeListEntry(line: String): Boolean {
        val t = line.trim()
        if (CoreText.isListArticle(t))
            return true
        if (t[0].isDigit())
            return true
        return isListItem(t)
    }

    private fun isTitle(line: String): Boolean {
        val t = line.trim()
        return t.endsWith(":") || t.endsWith("：")
    }

    private fun isPreformatted(line: String): Boolean {
        // 核心用两个前导空格标记缩进的列表项（例如容器内容物）。
        if (line.startsWith("  "))
            return true
        val body = line.trimStart()
        return body.contains('\t') ||
            body.contains("   ") ||
            isListItem(body)
    }

    private fun isListItem(line: String): Boolean {
        val t = line.trimStart()
        if (t.startsWith("- ") || t.startsWith("* ") || t.startsWith("+ "))
            return true
        // 只把 "1. " / "1) " 当作编号列表，避免 3.0.1 这类版本号误判
        return t.length > 2 && t[0].isDigit() &&
            (t[1] == '.' || t[1] == ')') && t[2] == ' '
    }
}
