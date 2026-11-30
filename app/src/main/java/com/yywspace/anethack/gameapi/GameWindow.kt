package com.yywspace.anethack.gameapi

import com.yywspace.anethack.window.NHWindowType

/** 新 API 窗口的通用生命周期。 */
abstract class GameWindow(
    val wid: Int,
    val type: NHWindowType
) {
    open fun create() = Unit
    open fun appendLine(text: String, attr: Int, color: Int) = Unit
    open fun display(blocking: Boolean) = Unit
    open fun clear() = Unit
    open fun destroy() = Unit
}
