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
    val interactions = NHInteractionManager()

    var onMovementModeChanged: ((NHMovementMode) -> Unit)? = null
    var onFinished: (() -> Unit)? = null
    private var gameFinished = false

    var movementMode: NHMovementMode = NHMovementMode.WALK
        set(value) {
            if (field == value) return
            field = value
            onMovementModeChanged?.invoke(value)
        }

    private val emptyMessages = NHMessageStore()
    private val emptyStatus = NHStatusStore()

    val messages: NHMessageStore
        get() = windows.messageWindow?.store ?: emptyMessages

    val status: NHStatusStore
        get() = windows.statusWindow?.store ?: emptyStatus

    fun finish() {
        if (gameFinished) return
        gameFinished = true
        onFinished?.invoke()
    }

    /** 一次性绑定当前 UI 的交互/移动/结束回调。 */
    fun bindCallbacks(
        onInteraction: (NHInteraction?) -> Unit,
        onMovementModeChanged: (NHMovementMode) -> Unit,
        onFinished: () -> Unit
    ) {
        interactions.observe(onInteraction)
        this.onMovementModeChanged = onMovementModeChanged
        this.onFinished = onFinished
        if (gameFinished) onFinished()
    }

    /** 清理当前 UI 注册的回调，不影响游戏会话数据。 */
    fun clearCallbacks() {
        windows.clearCallbacks()
        onMovementModeChanged = null
        onFinished = null
        interactions.observe(null)
    }
}
