package com.yywspace.anethack.gameapi.text

import com.yywspace.anethack.gameapi.GameWindow
import com.yywspace.anethack.gameapi.NHWindowType

/** 新 API 的文本窗口。 */
class NHTextWindow(wid: Int) : GameWindow(wid, NHWindowType.NHW_TEXT) {
    private val lines = ArrayList<NHTextLine>()

    fun append(text: String, attr: Int, color: Int) {
        synchronized(lines) {
            lines.add(NHTextLine(text, attr, color))
        }
    }

    fun snapshot(): List<NHTextLine> = synchronized(lines) {
        lines.toList()
    }

    override fun clear() {
        synchronized(lines) {
            lines.clear()
        }
    }

}
