package com.yywspace.anethack.window

import com.yywspace.anethack.entity.NHColor
import com.yywspace.anethack.entity.NHMessage
import com.yywspace.anethack.gameapi.GameWindow

/** 新 API 的消息窗口；一个游戏会话只有一个。 */
class NHWMessage(wid: Int) : GameWindow(wid, NHWindowType.NHW_MESSAGE) {
    val store = NHMessageStore(wid)

    fun appendMessage(message: NHMessage) {
        store.add(message)
    }

    fun appendSystemMessage(attr: Int, text: String) {
        appendMessage(
            NHMessage(text, attr, NHColor.NO_COLOR.ordinal, null)
        )
    }

    fun recentMessages(count: Int): List<NHMessage> =
        store.snapshot().asReversed().take(count)

    fun messageAt(index: Int): String? =
        store.snapshot().getOrNull(index)?.text

    fun restoreMessage(text: String) {
        appendMessage(
            NHMessage(text, 0, NHColor.NO_COLOR.ordinal, null)
        )
    }

    override fun destroy() {
        store.onMessage = null
    }
}
