package com.yywspace.anethack.gameapi

/** 新 API 窗口的通用生命周期。 */
abstract class NHWindow(
    val wid: Int,
    val type: NHWindowType
) {
    open fun clear() = Unit
    open fun destroy() = Unit
}
