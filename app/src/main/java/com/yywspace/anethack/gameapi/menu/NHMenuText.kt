package com.yywspace.anethack.gameapi.menu

/** 新 API 的菜单文本行，不依赖 UI 渲染类型。 */
data class NHMenuText(
    val text: String,
    val attr: Int,
    val color: Int
)
