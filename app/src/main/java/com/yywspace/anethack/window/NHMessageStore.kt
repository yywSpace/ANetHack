package com.yywspace.anethack.window

import com.yywspace.anethack.command.NHCommand
import com.yywspace.anethack.entity.NHMessage

/**
 * 新 API 的消息存储，独立于旧的 NHWMessage。
 *
 * 修改方法只供适配层调用，UI 只注册监听并读取快照。
 */
class NHMessageStore(val wid: Int) {
    private val messages = ArrayList<NHMessage>()

    @Volatile
    private var latestSource: NHCommand? = null

    /** 单一 UI 监听器；消息只通知这里。 */
    var onMessage: ((NHMessage) -> Unit)? = null

    fun snapshot(): List<NHMessage> = synchronized(messages) {
        messages.toList()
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
