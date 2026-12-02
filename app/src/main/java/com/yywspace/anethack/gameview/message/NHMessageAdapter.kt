package com.yywspace.anethack.gameview.message

import android.annotation.SuppressLint
import android.text.SpannableStringBuilder
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.yywspace.anethack.R
import com.yywspace.anethack.command.NHPosCommand
import com.yywspace.anethack.entity.NHColor
import com.yywspace.anethack.entity.NHString
import com.yywspace.anethack.gamedata.ItemMatch
import com.yywspace.anethack.gamedata.MessageNameResolver
import com.yywspace.anethack.gamedata.MonsterMatch
import com.yywspace.anethack.gameapi.message.NHMessage
import com.yywspace.anethack.gameapi.message.NHMessageStore
import java.lang.Integer.min
import kotlin.math.ceil

/**
 * 消息列表适配器：按 itemSize 把多条消息组合成一个 item。
 * 消息栏每条一个 item；历史弹窗每 20 条一个 item。
 */
class NHMessageAdapter(
    private val store: NHMessageStore,
    private val itemSize: Int,
    private val newColor: NHColor,
    private val onMonsterClick: (MonsterMatch) -> Unit,
    private val onItemClick: (ItemMatch) -> Unit,
    private val onMessageClick: (() -> Unit)? = null,
    private val onMessageLongClick: (() -> Unit)? = null,
    private val inMessageBar: Boolean = false
) : RecyclerView.Adapter<NHMessageAdapter.MessageViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.dialog_message_item, parent, false)
        return MessageViewHolder(view)
    }

    private fun snapshot(): List<NHMessage> =
        if (inMessageBar) store.snapshot() else store.historySnapshot()

    override fun getItemCount(): Int =
        ceil(snapshot().size / itemSize.toDouble()).toInt()

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
        // 游戏线程可能同时追加；绑定阶段使用稳定快照，避免并发修改
        val snapshot = snapshot()
        val start = position * itemSize
        val end = min(start + itemSize, snapshot.size)
        if (start >= end) return
        val subList = snapshot.subList(start, end)

        val itemContext = holder.itemView.context
        // 旧消息（非最新一批）用默认文字色：消息栏/深色主题用白色，历史弹窗浅色用黑色
        // 消息栏背景始终是黑色；历史弹窗跟随主题
        val oldMsgColor =
            if (inMessageBar || NHColor.darkPalette) NHColor.CLR_WHITE else NHColor.CLR_BLACK
        val messageText = SpannableStringBuilder()
        for ((idx, message) in subList.withIndex()) {
            if (idx != 0)
                messageText.append("\n")
            val lineStart = messageText.length
            val color = if (store.isLatestBatch(message)) newColor else oldMsgColor
            messageText.append(
                NHString(message.text.trim(), message.attr, color.ordinal).toSpannableString()
            )
            // 只解析 look 指令产生的消息（格式可预期），其它消息保持原样
            if (fromInspect(message)) {
                MessageNameResolver.highlight(
                    itemContext, messageText, lineStart, messageText.length,
                    onMonster = { match -> onMonsterClick(match) },
                    onItem = { item -> onItemClick(item) }
                )
            }
        }

        holder.itemMessage.apply {
            setTextIsSelectable(!inMessageBar)
            text = messageText
            if (inMessageBar) {
                isClickable = true
                setOnClickListener { onMessageClick?.invoke() }
                setOnLongClickListener {
                    onMessageLongClick?.invoke()
                    true
                }
            }
            // 长按选择文字时的底色：不要设成透明，否则深色主题下看不见选区
            highlightColor = ContextCompat.getColor(
                itemContext, R.color.text_selection_highlight
            )
            setOnTouchListener { view, event ->
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    // 消息栏只响应文字本身；历史 dialog 允许点整行
                    val span = if (inMessageBar)
                        MessageNameResolver.spanAtTouch(this, event)
                    else
                        MessageNameResolver.spanAtLine(this, event)
                    if (span != null) {
                        span.onClick(view)
                        return@setOnTouchListener true
                    }
                }
                false
            }
        }
    }

    private fun fromInspect(message: NHMessage): Boolean =
        (message.source as? NHPosCommand)?.mod == NHPosCommand.PosMod.CLICK_2.ordinal

    class MessageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val itemMessage: TextView = itemView.findViewById(R.id.message)
    }
}
