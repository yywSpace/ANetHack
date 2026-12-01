package com.yywspace.anethack.window

import com.yywspace.anethack.gameapi.GameWindow

/** 新 API 的状态窗口。 */
class NHWStatus(wid: Int) : GameWindow(wid, NHWindowType.NHW_STATUS) {
    val store = NHStatusStore()

    override fun destroy() {
        store.onStatusChanged = null
    }

    fun update(data: IntArray, texts: Array<String>) {
        store.update(data, texts)
    }
}
