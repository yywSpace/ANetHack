package com.yywspace.anethack.gameapi.menu

import com.yywspace.anethack.gameapi.NHWindow
import com.yywspace.anethack.gameapi.NHWindowType
import com.yywspace.anethack.gameapi.text.NHTextLine

/**
 * 新 API 的菜单窗口。
 *
 * native 的 start/add/end 先写入 [menu]，select 时再交给 UI。
 */
class NHMenuWindow(wid: Int) : NHWindow(wid, NHWindowType.NHW_MENU) {
    val menu = NHMenuData()

    fun start(behavior: Long) {
        menu.start(behavior)
    }

    fun add(item: NHMenuEntry) {
        menu.add(item)
    }

    fun end(title: String?) {
        menu.end(title)
    }

    fun appendText(text: String, attr: Int, color: Int) {
        menu.addText(NHTextLine(text, attr, color))
    }

    override fun clear() {
        menu.clear()
    }

    /** UI 注册菜单选择请求。 */
    var onMenuRequest: ((NHMenuRequest) -> Unit)? = null


    /** 请求一次选择；没有 UI 处理者时返回空结果。 */
    fun select(how: Int): LongArray {
        val handler = onMenuRequest ?: return LongArray(0)
        val request = NHMenuRequest(menu, how)
        handler(request)
        val result = request.await()
        // 菜单结束后清空数据，常驻菜单窗口下次 start/add 才不会累积旧条目。
        clear()
        return result
    }

}
