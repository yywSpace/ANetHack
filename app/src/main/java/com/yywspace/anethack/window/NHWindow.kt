package com.yywspace.anethack.window

import com.yywspace.anethack.gameapi.NHWindowType

abstract class NHWindow(val wid:Int, val type:NHWindowType) {
    abstract fun curs(x:Int, y:Int)

    abstract fun displayWindow(blocking: Boolean)
    abstract fun clearWindow()
    abstract fun destroyWindow()

    abstract fun putString(attr: Int, msg: String, color: Int)

}


