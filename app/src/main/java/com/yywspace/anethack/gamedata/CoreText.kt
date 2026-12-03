package com.yywspace.anethack.gamedata

import com.yywspace.anethack.BuildConfig

/**
 * 核心输出文本的固定词表。
 *
 * 这些字符串用于解析 NetHack 核心的菜单和问题，必须跟随核心语言，
 * 不能使用 UI 资源，否则玩家切换界面语言后解析会失效。
 */
object CoreText {
    private val isCn = BuildConfig.IS_CN_CORE

    fun isDirectionQuestion(question: String): Boolean =
        if (isCn)
            question.contains("方向") || question.contains("哪里")
        else
            question.contains("direction", ignoreCase = true)

    val choiceSeparator: String
        get() = if (isCn) "或" else "or"

    fun isSingularArticle(word: String): Boolean =
        !isCn && (word == "a" || word == "an")

    fun isListArticle(text: String): Boolean =
        !isCn && (text.startsWith("a ") || text.startsWith("an ") ||
            text.startsWith("the "))

    fun spellMenuRegex(): Regex =
        Regex(
            if (isCn)
                "已知法术|选择施放的法术"
            else
                "Currently known spells|Choose which spell to cast"
        )

    fun priceQuoteRegex(): Regex =
        if (isCn)
            Regex("(?:未付款|出售)\\s*[,，]?\\s*[0-9]+(?:-[0-9]+)?")
        else
            Regex("(?:buy|sell)\\s*[0-9]+(?:-[0-9]+)?")

    fun priceKind(quote: String): PriceKind? {
        val token = quote.substringBefore(' ', quote)
        return when {
            isCn && token.startsWith("未付款") -> PriceKind.BUY
            isCn && token.startsWith("出售") -> PriceKind.SELL
            !isCn && token.equals("buy", ignoreCase = true) -> PriceKind.BUY
            !isCn && token.equals("sell", ignoreCase = true) -> PriceKind.SELL
            else -> null
        }
    }

    fun priceAmount(quote: String): String =
        Regex("[0-9]+(?:-[0-9]+)?").find(quote)?.value.orEmpty()

    enum class PriceKind { BUY, SELL }
}
