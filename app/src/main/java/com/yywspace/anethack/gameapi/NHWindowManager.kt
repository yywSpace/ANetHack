package com.yywspace.anethack.gameapi


import com.yywspace.anethack.command.NHCommand
import com.yywspace.anethack.gameapi.menu.NHMenuWindow
import com.yywspace.anethack.gameapi.message.NHMessage
import com.yywspace.anethack.gameapi.message.NHMessageWindow
import com.yywspace.anethack.gameapi.status.NHStatusWindow
import com.yywspace.anethack.gameapi.text.NHTextWindow
import com.yywspace.anethack.gameapi.map.NHMapWindow
import com.yywspace.anethack.log.AppLog

/**
 * 新 API 的窗口管理器。
 *
 * 消息窗口是单例；其他窗口以后按 wid 加入 map。
 */
class NHWindowManager {
    private val windows = HashMap<Int, NHWindow>()

    val messageWindow: NHMessageWindow?
        get() = windows.values.filterIsInstance<NHMessageWindow>().lastOrNull()

    val statusWindow: NHStatusWindow?
        get() = windows.values.filterIsInstance<NHStatusWindow>().lastOrNull()

    fun menuWindow(wid: Int): NHMenuWindow? =
        windows[wid] as? NHMenuWindow

    val menuWindows: List<NHMenuWindow>
        get() = windows.values.filterIsInstance<NHMenuWindow>()

    val mapWindow: NHMapWindow?
        get() = windows.values.filterIsInstance<NHMapWindow>().lastOrNull()

    fun mapWindow(wid: Int): NHMapWindow? =
        windows[wid] as? NHMapWindow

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

    /** 地图窗口创建后通知 UI。 */
    var onMapWindowCreated: ((NHMapWindow) -> Unit)? = null

    /** 地图窗口 display 时通知 UI。 */
    var onMapWindowDisplayed: ((NHMapWindow, Boolean) -> Unit)? = null

    /** 地图窗口 clear 时通知 UI。 */
    var onMapWindowCleared: ((NHMapWindow) -> Unit)? = null

    /** 文本窗口创建后通知 UI。 */
    var onTextWindowCreated: ((NHTextWindow) -> Unit)? = null

    /** 文本窗口 display 时通知 UI。 */
    var onTextWindowDisplayed: ((NHTextWindow, Boolean) -> Unit)? = null


    /** 清理 Activity 注册的窗口回调，避免 Session 长期持有旧 UI。 */
    fun clearCallbacks() {
        onMessageWindowCreated = null
        onMessageWindowDisplayed = null
        onStatusWindowCreated = null
        onMenuWindowCreated = null
        onMenuWindowDisplayed = null
        onMapWindowCreated = null
        onMapWindowDisplayed = null
        onMapWindowCleared = null
        onTextWindowCreated = null
        onTextWindowDisplayed = null
        menuWindows.forEach { it.onMenuRequest = null }
    }

    fun create(wid: Int, type: NHWindowType): NHWindow {
        val window = when (type) {
            NHWindowType.NHW_MESSAGE -> NHMessageWindow(wid)
            NHWindowType.NHW_STATUS -> NHStatusWindow(wid)
            NHWindowType.NHW_MENU -> NHMenuWindow(wid)
            NHWindowType.NHW_TEXT -> NHTextWindow(wid)
            NHWindowType.NHW_MAP -> NHMapWindow(wid)
            else -> throw IllegalArgumentException("unsupported window type: $type")
        }
        windows[wid] = window
        AppLog.d("NHWindow", "create wid=$wid type=${window.type.name}")
        if (window is NHMessageWindow)
            onMessageWindowCreated?.invoke(window)
        if (window is NHStatusWindow)
            onStatusWindowCreated?.invoke(window)
        if (window is NHMenuWindow)
            onMenuWindowCreated?.invoke(window)
        if (window is NHTextWindow)
            onTextWindowCreated?.invoke(window)
        if (window is NHMapWindow)
            onMapWindowCreated?.invoke(window)
        return window
    }

    fun get(wid: Int): NHWindow? = windows[wid]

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
            else -> Unit
        }
    }

    fun display(wid: Int, blocking: Boolean) {
        val window = windows[wid] ?: return
        AppLog.d("NHWindow", "display wid=$wid type=${window.type.name} blocking=$blocking")
        if (window is NHMessageWindow)
            onMessageWindowDisplayed?.invoke(window, blocking)
        if (window is NHMenuWindow)
            onMenuWindowDisplayed?.invoke(window, blocking)
        if (window is NHTextWindow)
            onTextWindowDisplayed?.invoke(window, blocking)
        if (window is NHMapWindow)
            onMapWindowDisplayed?.invoke(window, blocking)
    }

    fun clear(wid: Int) {
        val window = windows[wid] ?: return
        AppLog.d("NHWindow", "clear wid=$wid type=${window.type.name}")
        window.clear()
        if (window is NHMapWindow)
            onMapWindowCleared?.invoke(window)
    }

    fun destroy(wid: Int) {
        val window = windows.remove(wid) ?: return
        AppLog.d("NHWindow", "destroy wid=$wid type=${window.type.name}")
        window.destroy()
    }
}
