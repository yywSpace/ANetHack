package com.yywspace.anethack.gameapi.message

import com.yywspace.anethack.command.NHCommand
import com.yywspace.anethack.entity.NHColor
import com.yywspace.anethack.entity.NHMessage

/**
 * 新 API 的消息存储，独立于旧的 NHMessageWindow。
 *
 * 修改方法只供适配层调用，UI 只注册监听并读取快照。
 */
class NHMessageStore {

    private val messages = ArrayList<NHMessage>()

    @Volatile
    private var latestSource: NHCommand? = null

    /** 单一 UI 监听器；消息只通知这里。 */
    var onMessage: ((NHMessage) -> Unit)? = null

    fun snapshot(): List<NHMessage> = synchronized(messages) {
        messages.toList()
    }

    fun messageAt(index: Int): String? =
        snapshot().getOrNull(index)?.text

    fun recentMessages(count: Int): List<NHMessage> =
        snapshot().asReversed().take(count)

    fun restoreMessage(text: String) {
        add(NHMessage(text, 0, NHColor.NO_COLOR.ordinal, null))
    }

    fun appendSystemMessage(attr: Int, text: String) {
        add(NHMessage(text, attr, NHColor.NO_COLOR.ordinal, null))
    }

    internal fun add(message: NHMessage) {
        synchronized(messages) {
            messages.add(message)
            while (messages.size > MAX_MESSAGES)
                messages.removeAt(0)
            latestSource = message.source
        }
        onMessage?.invoke(message)
    }

    fun isLatestBatch(message: NHMessage): Boolean =
        message.source != null && message.source === latestSource

    private companion object {
        const val MAX_MESSAGES = 500
    }
}
