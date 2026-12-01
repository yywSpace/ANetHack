package com.yywspace.anethack.gameapi.menu

/**
 * 一次菜单构建过程的数据。
 *
 * native 的 start/add/end 先写到这里，select 时再交给 UI。
 */
class NHMenuData(val wid: Int) {
    var title: String = ""
        private set

    var behavior: Long = -1
        private set

    val items: List<NHMenuEntry>
        field = ArrayList<NHMenuEntry>()

    val text: List<NHMenuText>
        field = ArrayList<NHMenuText>()

    fun start(behavior: Long) {
        this.behavior = behavior
    }

    fun add(item: NHMenuEntry) {
        items.add(item)
    }

    fun addText(text: NHMenuText) {
        this.text.add(text)
    }

    fun end(title: String?) {
        this.title = title ?: ""
    }
}
