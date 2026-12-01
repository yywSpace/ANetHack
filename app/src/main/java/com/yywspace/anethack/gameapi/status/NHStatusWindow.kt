package com.yywspace.anethack.gameapi.status

import com.yywspace.anethack.gameapi.GameWindow
import com.yywspace.anethack.gameapi.NHWindowType

/** 新 API 的状态窗口。 */
class NHStatusWindow(wid: Int) : GameWindow(wid, NHWindowType.NHW_STATUS) {
    val store = NHStatusStore()

    override fun destroy() {
        store.onStatusChanged = null
    }

    fun update(data: IntArray, texts: Array<String>) {
        store.update(data, texts)
    }
}
