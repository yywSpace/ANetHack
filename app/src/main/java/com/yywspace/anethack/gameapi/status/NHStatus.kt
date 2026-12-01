package com.yywspace.anethack.gameapi.status

import com.yywspace.anethack.entity.NHColor

/** 一个状态字段的值快照。 */
data class NHStatus(
    val text: String,
    val realText: String,
    val attr: Int,
    val color: Int,
    val percent: Int
) {
    val isEmpty: Boolean
        get() = text.isEmpty() && realText.isEmpty()

    companion object {
        val EMPTY = NHStatus("", "", 0, 0, 0)
    }

    /** 状态颜色索引转 Android ARGB。 */
    fun argbColor(): Int = NHColor.fromInt(color).toColor()
}
