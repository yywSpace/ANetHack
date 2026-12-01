package com.yywspace.anethack.gameview.menu

import android.widget.Toast
import com.yywspace.anethack.NetHack
import com.yywspace.anethack.R
import com.yywspace.anethack.command.NHCommand
import com.yywspace.anethack.command.NHKeyCommand
import com.yywspace.anethack.command.NHMenuCommand
import com.yywspace.anethack.gameapi.menu.NHMenuSelectMode

/** 自动命令序列对菜单的解析。 */
object NHMenuCommandResolver {

    fun resolve(
        nh: NetHack,
        rows: List<NHMenuRow>,
        command: NHCommand?,
        mode: NHMenuSelectMode
    ): LongArray? {
        when (command) {
            is NHKeyCommand -> {
                val selected = rows
                    .filter {
                        !it.isHeader() && !it.isHint() &&
                                it.accelerator == command.key
                    }
                    .flatMap {
                        listOf(
                            it.identifier,
                            if (command.numberPrefix > 0) command.numberPrefix.toLong()
                            else it.selectedCount
                        )
                    }
                if (selected.isNotEmpty())
                    return selected.toLongArray()
            }

            is NHMenuCommand -> {
                val pattern = command.pattern ?: return null
                val hit = rows.firstOrNull {
                    !it.isHeader() && !it.isHint() &&
                            matchesPattern(pattern, it.title.value)
                }
                if (hit == null) {
                    if (mode != NHMenuSelectMode.ANY) {
                        nh.runOnUi { _, context ->
                            Toast.makeText(
                                context,
                                context.getString(R.string.menu_match_not_found, pattern),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                } else if (mode == NHMenuSelectMode.ANY) {
                    hit.isSelected = true
                } else {
                    return longArrayOf(hit.identifier, hit.selectedCount)
                }
            }

            else -> Unit
        }
        return null
    }

    private fun matchesPattern(pattern: String, text: String): Boolean =
        try {
            Regex(pattern).containsMatchIn(text)
        } catch (_: Exception) {
            text.contains(pattern, ignoreCase = true)
        }
}
