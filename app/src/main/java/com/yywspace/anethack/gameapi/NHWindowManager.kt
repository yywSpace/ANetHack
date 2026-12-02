package com.yywspace.anethack.gameapi


import com.yywspace.anethack.command.NHCommand
import com.yywspace.anethack.gameapi.menu.NHMenuWindow
import com.yywspace.anethack.gameapi.message.NHMessage
import com.yywspace.anethack.gameapi.message.NHMessageWindow
import com.yywspace.anethack.gameapi.status.NHStatusWindow
import com.yywspace.anethack.gameapi.text.NHTextWindow

/**
 * 新 API 的窗口管理器。
 *
 * 消息窗口是单例；其他窗口以后按 wid 加入 map。
 */
class NHWindowManager {
    private val windows = HashMap<Int, GameWindow>()

    val messageWindow: NHMessageWindow?
        get() = windows.values.filterIsInstance<NHMessageWindow>().lastOrNull()

    val statusWindow: NHStatusWindow?
        get() = windows.values.filterIsInstance<NHStatusWindow>().lastOrNull()

    fun menuWindow(wid: Int): NHMenuWindow? =
        windows[wid] as? NHMenuWindow

    fun textWindow(wid: Int): NHTextWindow? =
        windows[wid] as? NHTextWindow

    /** 消息窗口创建后通知 UI，UI 在这里注册消息监听。 */
    var onMessageWindowCreated: ((NHMessageWindow) -> Unit)? = null

    /** 消息窗口 display 时通知 UI，UI 在这里打开历史弹窗。 */
    var onMessageWindowDisplayed: ((NHMessageWindow, Boolean) -> Unit)? = null

    /** 状态窗口创建后通知 UI，UI 在这里绑定状态栏和 store。 */
    var onStatusWindowCreated: ((NHStatusWindow) -> Unit)? = null

    /** 菜单窗口创建后通知 UI。 */
    var onMenuWindowCreated: ((NHMenuWindow) -> Unit)? = null

    /** 菜单窗口 display 时通知 UI，用于属性/Conduct 等文本菜单。 */
    var onMenuWindowDisplayed: ((NHMenuWindow, Boolean) -> Unit)? = null

    /** 文本窗口创建后通知 UI。 */
    var onTextWindowCreated: ((NHTextWindow) -> Unit)? = null

    /** 文本窗口 display 时通知 UI。 */
    var onTextWindowDisplayed: ((NHTextWindow, Boolean) -> Unit)? = null


    fun create(wid: Int, type: NHWindowType): GameWindow {
        val window = when (type) {
            NHWindowType.NHW_MESSAGE -> NHMessageWindow(wid)
            NHWindowType.NHW_STATUS -> NHStatusWindow(wid)
            NHWindowType.NHW_MENU -> NHMenuWindow(wid)
            NHWindowType.NHW_TEXT -> NHTextWindow(wid)
            else -> throw IllegalArgumentException("unsupported window type: $type")
        }
        windows[wid] = window
        window.create()
        if (window is NHMessageWindow)
            onMessageWindowCreated?.invoke(window)
        if (window is NHStatusWindow)
            onStatusWindowCreated?.invoke(window)
        if (window is NHMenuWindow)
            onMenuWindowCreated?.invoke(window)
        if (window is NHTextWindow)
            onTextWindowCreated?.invoke(window)
        return window
    }

    fun get(wid: Int): GameWindow? = windows[wid]

    fun appendLine(
        wid: Int,
        text: String,
        attr: Int,
        color: Int,
        source: NHCommand?
    ) {
        val window = windows[wid] ?: return
        when (window) {
            is NHMessageWindow -> window.appendMessage(NHMessage(text, attr, color, source))
            is NHMenuWindow -> window.appendText(text, attr, color)
            is NHTextWindow -> window.append(text, attr, color)
            else -> window.appendLine(text, attr, color)
        }
    }

    fun display(wid: Int, blocking: Boolean) {
        val window = windows[wid] ?: return
        window.display(blocking)
        if (window is NHMessageWindow)
            onMessageWindowDisplayed?.invoke(window, blocking)
        if (window is NHMenuWindow)
            onMenuWindowDisplayed?.invoke(window, blocking)
        if (window is NHTextWindow)
            onTextWindowDisplayed?.invoke(window, blocking)
    }

    fun clear(wid: Int) {
        windows[wid]?.clear()
    }

    fun destroy(wid: Int) {
        val window = windows.remove(wid) ?: return
        window.destroy()
    }
}
