package com.yywspace.anethack.gameapi.menu

/** 新 API 的菜单项数据，不依赖 UI 渲染类型。 */
data class NHMenuEntry(
    val glyph: Int,
    val flags: Int,
    val identifier: Long,
    val accelerator: Char,
    val groupAcc: Char,
    val text: String,
    val attr: Int,
    val color: Int,
    val preselected: Boolean,
    val isObject: Boolean
)
