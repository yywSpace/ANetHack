package com.yywspace.anethack.command


class NHExtendCommand(
    key: Char, val idx: Int,
    /** true：用户发起扩展命令；false：对扩展命令选择器的回答。 */
    val isRequest: Boolean
) : NHCommand(key) {
    var name: String = ""

    constructor(idx: Int) : this('#', idx, false)

    constructor(name: String) : this('#', -1, true) {
        if (name.length > 1)
            this.name = name.substring(1)
    }
}
