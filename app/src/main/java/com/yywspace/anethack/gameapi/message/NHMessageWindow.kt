package com.yywspace.anethack.gameapi.message

import com.yywspace.anethack.entity.NHMessage
import com.yywspace.anethack.gameapi.GameWindow
import com.yywspace.anethack.window.NHWindowType

/** 新 API 的消息窗口；一个游戏会话只有一个。 */
class NHMessageWindow(wid: Int) : GameWindow(wid, NHWindowType.NHW_MESSAGE) {
    val store = NHMessageStore()

    fun appendMessage(message: NHMessage) {
        store.add(message)
    }

    override fun destroy() {
        store.onMessage = null
    }
}
