package com.yywspace.anethack.gameapi

import com.yywspace.anethack.entity.NHMessage

import com.yywspace.anethack.command.NHCommand
import com.yywspace.anethack.window.NHWindowType
import com.yywspace.anethack.window.NHWStatus
import com.yywspace.anethack.window.NHWMessage

/**
 * 新 API 的窗口管理器。
 *
 * 消息窗口是单例；其他窗口以后按 wid 加入 map。
 */
class NHWindowManager {
    private val windows = HashMap<Int, GameWindow>()

    val messageWindow: NHWMessage?
        get() = windows.values.filterIsInstance<NHWMessage>().lastOrNull()

    val statusWindow: NHWStatus?
        get() = windows.values.filterIsInstance<NHWStatus>().lastOrNull()

    /** 消息窗口创建后通知 UI，UI 在这里注册消息监听。 */
    var onMessageWindowCreated: ((NHWMessage) -> Unit)? = null

    /** 消息窗口 display 时通知 UI，UI 在这里打开历史弹窗。 */
    var onMessageWindowDisplayed: ((NHWMessage, Boolean) -> Unit)? = null

    /** 状态窗口创建后通知 UI，UI 在这里绑定状态栏和 store。 */
    var onStatusWindowCreated: ((NHWStatus) -> Unit)? = null

    fun create(wid: Int, type: NHWindowType): GameWindow {
        val window = when (type) {
            NHWindowType.NHW_MESSAGE -> NHWMessage(wid)
            NHWindowType.NHW_STATUS -> NHWStatus(wid)
            else -> throw IllegalArgumentException("unsupported window type: $type")
        }
        windows[wid] = window
        window.create()
        if (window is NHWMessage)
            onMessageWindowCreated?.invoke(window)
        if (window is NHWStatus)
            onStatusWindowCreated?.invoke(window)
        return window
    }

    fun get(wid: Int): GameWindow? = windows[wid]

    fun updateStatus(data: IntArray, texts: Array<String>) {
        statusWindow?.update(data, texts)
    }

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
            onMessageWindowDisplayed?.invoke(window, blocking)
    }

    fun clear(wid: Int) {
        windows[wid]?.clear()
    }

    fun destroy(wid: Int) {
        val window = windows.remove(wid) ?: return
        window.destroy()
    }
}
