package com.yywspace.anethack.gameapi

import com.yywspace.anethack.gameapi.status.NHStatusStore
import com.yywspace.anethack.gameapi.message.NHMessageStore

/**
 * 一局游戏会话。
 *
 * 持有窗口管理器和会话级 UI 状态；NetHack 只负责 JNI 和游戏线程。
 */
class NHSession {
    val windows = NHWindowManager()

    var movementMode: NHMovementMode = NHMovementMode.WALK

    private val emptyMessages = NHMessageStore()
    private val emptyStatus = NHStatusStore()

    val messages: NHMessageStore
        get() = windows.messageWindow?.store ?: emptyMessages

    val status: NHStatusStore
        get() = windows.statusWindow?.store ?: emptyStatus
}
