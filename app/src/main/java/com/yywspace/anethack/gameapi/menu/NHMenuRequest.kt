package com.yywspace.anethack.gameapi.menu

import java.util.concurrent.CountDownLatch

/**
 * 一次菜单选择请求。
 *
 * UI 调用 select/cancel 后，等待中的 native selectMenu 才会继续。
 */
class NHMenuRequest(
    val menu: NHMenuData,
    val how: Int
 ) {
    val mode: NHMenuSelectMode = NHMenuSelectMode.fromHow(how)

    private val latch = CountDownLatch(1)

    @Volatile
    private var result: LongArray? = null

    fun select(identifiers: LongArray) {
        if (result != null)
            return
        result = identifiers.copyOf()
        latch.countDown()
    }

    fun cancel() {
        select(longArrayOf(-1))
    }

    internal fun await(): LongArray {
        latch.await()
        return result ?: LongArray(0)
    }
}
