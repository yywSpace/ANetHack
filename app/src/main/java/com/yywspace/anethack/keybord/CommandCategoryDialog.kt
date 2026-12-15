package com.yywspace.anethack.keybord

import android.content.Context
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.yywspace.anethack.R
import com.yywspace.anethack.gameview.dialog.NHDialog
import com.yywspace.anethack.gameview.dialog.NHDialogButton

/** 分类名称和删除确认弹窗。 */
object CommandCategoryDialog {
    fun showName(
        context: Context,
        initialName: String?,
        titleRes: Int,
        onConfirm: (String) -> Unit
    ) {
        val root = FrameLayout(context)
        val view = LayoutInflater.from(context)
            .inflate(R.layout.dialog_category_edit, root, false)
        val input = view.findViewById<EditText>(R.id.category_edit_name)
        initialName?.let { input.setText(it) }
        lateinit var dialog: NHDialog
        dialog = NHDialog(
            context = context,
            content = view,
            title = context.getString(titleRes),
            leftButton = NHDialogButton(context.getString(R.string.dialog_cancel)),
            rightButton = NHDialogButton(
                text = context.getString(R.string.dialog_confirm),
                dismissOnClick = false,
                onClick = {
                    val title = input.text.toString().trim()
                    if (title.isEmpty()) {
                        Toast.makeText(
                            context,
                            R.string.command_editor_category_invalid,
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        onConfirm(title)
                        dialog.dismiss()
                    }
                }
            )
        )
        dialog.show()
    }

    fun showDelete(context: Context, name: String, onConfirm: () -> Unit) {
        lateinit var dialog: NHDialog
        dialog = NHDialog(
            context = context,
            content = TextView(context).apply {
                text = context.getString(
                    R.string.command_editor_delete_category_message,
                    name
                )
                setPadding(24, 8, 24, 8)
            },
            title = context.getString(R.string.command_editor_delete_category),
            leftButton = NHDialogButton(context.getString(R.string.dialog_cancel)),
            rightButton = NHDialogButton(
                text = context.getString(R.string.dialog_confirm),
                onClick = {
                    onConfirm()
                    dialog.dismiss()
                }
            )
        )
        dialog.show()
    }
}
