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

/** 命令按钮的统一编辑弹窗，命令栏和命令面板共用。 */
object CommandEntryDialog {
    fun show(
        context: Context,
        entry: CommandEntry?,
        immersive: Boolean,
        onSave: (CommandEntry) -> Unit,
        onDelete: (() -> Unit)? = null
    ) {
        val root = FrameLayout(context)
        val view = LayoutInflater.from(context)
            .inflate(R.layout.dialog_command_edit, root, false)
        val labelInput = view.findViewById<EditText>(R.id.command_edit_label)
        val valueInput = view.findViewById<EditText>(R.id.command_edit_value)
        if (entry != null) {
            labelInput.setText(entry.label)
            valueInput.setText(entry.command)
        }

        lateinit var dialog: NHDialog
        val deleteButton = onDelete?.let {
            NHDialogButton(
                text = context.getString(R.string.command_delete),
                dismissOnClick = false,
                onClick = {
                    NHDialog(
                        context = context,
                        content = TextView(context).apply {
                            text = context.getString(
                                R.string.command_delete_confirm_msg,
                                entry?.label.orEmpty(),
                                entry?.command.orEmpty()
                            )
                            setPadding(24, 8, 24, 8)
                        },
                        title = context.getString(R.string.command_delete_confirm),
                        leftButton = NHDialogButton(context.getString(R.string.dialog_cancel)),
                        rightButton = NHDialogButton(
                            text = context.getString(R.string.dialog_confirm),
                            onClick = {
                                onDelete()
                                dialog.dismiss()
                            }
                        ),
                        immersive = immersive
                    ).show()
                }
            )
        }
        dialog = NHDialog(
            context = context,
            content = view,
            title = context.getString(
                if (entry == null) R.string.command_add_title else R.string.command_edit_title
            ),
            leftButton = NHDialogButton(context.getString(R.string.dialog_cancel)),
            middleButton = deleteButton,
            rightButton = NHDialogButton(
                text = context.getString(R.string.dialog_confirm),
                dismissOnClick = false,
                onClick = {
                    val label = labelInput.text.toString().trim()
                    val command = valueInput.text.toString().trim()
                    if (label.isEmpty() || command.isEmpty()) {
                        Toast.makeText(
                            context, R.string.command_edit_invalid, Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        onSave(CommandEntry(label, command))
                        dialog.dismiss()
                    }
                }
            ),
            immersive = immersive
        )
        dialog.show()
    }
}
