package com.yywspace.anethack.gameapi.menu

/** 菜单选择模式。 */
enum class NHMenuSelectMode {
    NONE,
    ONE,
    ANY;

    companion object {
        fun fromHow(how: Int): NHMenuSelectMode = when (how) {
            0 -> NONE
            1 -> ONE
            else -> ANY
        }
    }
}
