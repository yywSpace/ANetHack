package com.yywspace.anethack.gameview.message

import android.content.Context
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yywspace.anethack.R
import com.yywspace.anethack.entity.NHColor
import com.yywspace.anethack.gamedata.ItemMatch
import com.yywspace.anethack.gamedata.MonsterMatch
import com.yywspace.anethack.gameapi.message.NHMessageStore
import com.yywspace.anethack.gameview.dialog.NHDialog
import com.yywspace.anethack.gameview.dialog.NHDialogButton

/** 新 API 的消息历史弹窗，行为对齐旧 NHMessageWindow.displayWindow。 */
object NHMessageHistoryDialog {
    fun show(
        context: Context,
        store: NHMessageStore,
        immersive: Boolean,
        newColor: NHColor,
        onMonsterClick: (MonsterMatch) -> Unit,
        onItemClick: (ItemMatch) -> Unit,
        onDismiss: (() -> Unit)? = null
    ) {
        val content = View.inflate(context, R.layout.dialog_message, null)
        content.findViewById<RecyclerView>(R.id.dialog_message_list).apply {
            // 历史弹窗的 TextView 需要保持选择状态；复用 ViewHolder
            // 会让 selection editor 指向旧文本，直接禁用复用。
            setItemViewCacheSize(0)
            recycledViewPool.setMaxRecycledViews(0, 0)
            adapter = NHMessageAdapter(
                store = store,
                itemSize = 20,
                newColor = newColor,
                onMonsterClick = onMonsterClick,
                onItemClick = onItemClick,
                inMessageBar = false
            )
            layoutManager = LinearLayoutManager(
                context,
                LinearLayoutManager.VERTICAL, false
            ).apply {
                stackFromEnd = true
            }
        }

        val dialog = NHDialog(
            context = context,
            content = content,
            title = context.getString(R.string.message_history),
            rightButton = NHDialogButton(context.getString(R.string.dialog_confirm)),
            immersive = immersive
        )
        dialog.setOnDismissListener { onDismiss?.invoke() }
        dialog.show()
    }
}
