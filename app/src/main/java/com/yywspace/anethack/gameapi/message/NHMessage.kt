package com.yywspace.anethack.gameapi.message

import com.yywspace.anethack.command.NHCommand

/** 新 API 的消息对象。 */
data class NHMessage(
    val text: String,
    val attr: Int,
    val color: Int,
    val source: NHCommand?
)
