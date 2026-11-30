package com.yywspace.anethack.gameapi

import com.yywspace.anethack.entity.NHMessage

import com.yywspace.anethack.command.NHCommand
import com.yywspace.anethack.window.NHWindowType
import com.yywspace.anethack.window.NHWMessage
import com.yywspace.anethack.window.NHMessageStore

/**
 * 新 API 的窗口管理器。
 *
 * 消息窗口是单例；其他窗口以后按 wid 加入 map。
 */
class NHWindowManager {
    private val windows = HashMap<Int, GameWindow>()

    /** 消息窗口创建后通知 UI，UI 在这里注册消息监听。 */
    var onNHWMessageCreated: ((NHWMessage) -> Unit)? = null

    /** 消息窗口 display 时通知 UI，UI 在这里打开历史弹窗。 */
    var onNHWMessageDisplayed: ((NHWMessage, Boolean) -> Unit)? = null

    fun create(wid: Int, type: NHWindowType): GameWindow {
        val window = when (type) {
            NHWindowType.NHW_MESSAGE -> NHWMessage(wid)
            else -> throw IllegalArgumentException("unsupported window type: $type")
        }
        windows[wid] = window
        window.create()
        if (window is NHWMessage)
            onNHWMessageCreated?.invoke(window)
        return window
    }

    fun get(wid: Int): GameWindow? = windows[wid]

    val messageWindow: NHWMessage?
        get() = windows.values.filterIsInstance<NHWMessage>().lastOrNull()

    val messageStore: NHMessageStore?
        get() = messageWindow?.store

    fun appendLine(
        wid: Int,
        text: String,
        attr: Int,
        color: Int,
        source: NHCommand?
    ) {
        val window = windows[wid] ?: return
        if (window is NHWMessage)
            window.appendMessage(NHMessage(text, attr, color, source))
        else
            window.appendLine(text, attr, color)
    }

    fun display(wid: Int, blocking: Boolean) {
        val window = windows[wid] ?: return
        window.display(blocking)
        if (window is NHWMessage)
            onNHWMessageDisplayed?.invoke(window, blocking)
    }

    fun clear(wid: Int) {
        windows[wid]?.clear()
    }

    fun destroy(wid: Int) {
        val window = windows.remove(wid) ?: return
        window.destroy()
    }
}
