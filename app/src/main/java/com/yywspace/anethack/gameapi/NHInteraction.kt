package com.yywspace.anethack.gameapi

sealed interface NHInteraction {
    data class PlayerChoose(
        val nameSize: Int,
        val saves: List<String>
    ) : NHInteraction

    data class Question(
        val question: String,
        val choices: String,
        val ynNumber: List<Long>,
        val def: Char,
        val input: String?,
        val bufSize: Int
    ) : NHInteraction

    data class ExtCmd(val commands: List<String>) : NHInteraction
}

/** 管理 native 正在等待的 UI 交互；Activity 重建后从这里重放。 */
class NHInteractionManager {
    var current: NHInteraction? = null
        private set

    var listener: ((NHInteraction?) -> Unit)? = null

    fun observe(listener: ((NHInteraction?) -> Unit)?) {
        this.listener = listener
        listener?.invoke(current)
    }

    fun <T> withInteraction(interaction: NHInteraction, block: () -> T): T {
        return try {
            request(interaction)
            block()
        } finally {
            clear(interaction)
        }
    }

    private fun request(interaction: NHInteraction) {
        current = interaction
        listener?.invoke(interaction)
    }

    private fun clear(interaction: NHInteraction) {
        if (current !== interaction) return
        current = null
        listener?.invoke(null)
    }
}
