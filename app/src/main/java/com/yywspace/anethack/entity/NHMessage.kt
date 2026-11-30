package com.yywspace.anethack.entity

import com.yywspace.anethack.command.NHCommand

/** 新 API 的消息对象。 */
data class NHMessage(
    val text: String,
    val attr: Int,
    val color: Int,
    val source: NHCommand?
)
