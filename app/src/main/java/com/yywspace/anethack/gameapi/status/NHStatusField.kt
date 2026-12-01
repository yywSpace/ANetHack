package com.yywspace.anethack.gameapi.status

/** 状态字段，顺序与 NetHack 的 status field 一致。 */
enum class NHStatusField {
    TITLE,
    STR, DX, CO, IN, WI, CH,
    ALIGN, SCORE, CAP, GOLD, ENE, ENEMAX,
    XP, AC, HD, TIME, HUNGER, HP,
    HPMAX, LEVELDESC, EXP, CONDITION,
    UNKNOWN;

    companion object {
        fun fromIndex(index: Int): NHStatusField =
            entries.getOrNull(index) ?: UNKNOWN
    }
}
