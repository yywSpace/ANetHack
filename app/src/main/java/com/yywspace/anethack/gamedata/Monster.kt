package com.yywspace.anethack.gamedata

import com.yywspace.anethack.entity.NHColor

/**
 * 图鉴里的一条怪物信息，字段顺序与 wiki 怪物信息框一致
 * （数据来自 NetHack 5.0.0 源码 monsters.h，`experience` 取自 wiki）。
 *
 * 对应 assets/gamedata/monsters.json 里的每一条。
 */
data class Monster(
    /** 核心源码中的 PM_* 枚举名 */
    val id: String = "",
    /** 屏幕符号 */
    val symbol: String = "",
    /** 仅用于阅读的颜色名称，如 white */
    val color: String = "",
    /** NHColor 数字枚举值，渲染时使用 */
    val colorCode: Int = 0,
    /** 当前语言的主显示名称，由 PM ID 查语言表得到 */
    var name: String = "",
    /** 同一个 PM ID 的其他显示名称，用于搜索和消息匹配 */
    var aliases: List<String> = emptyList(),
    val difficulty: Int = 0,
    /** 攻击列表，按源码里的攻击槽顺序，如 ["Bite 1d4 physical", "Claw 1d8 physical"] */
    var attacks: List<String> = emptyList(),
    val baseLevel: Int = 0,
    /** 击杀经验（wiki 数据，源码表里没有该字段） */
    val experience: Int? = null,
    val speed: Int = 0,
    val baseAC: Int = 0,
    val baseMR: Int = 0,
    /** 阵营数值：正数 lawful、负数 chaotic、0 neutral */
    val alignment: Int = 0,
    /** 当前语言的阵营名称 */
    var alignmentName: String = "",
    /** 出现频率（源码里的数字，可能带注释，所以用字符串） */
    val frequency: Int = 0,
    val genocidable: Boolean = false,
    val weight: Int = 0,
    val nutrition: Int = 0,
    /** 当前语言的体型名；源码用全零占位的特殊条目（如长蠕虫尾）为 null */
    var size: String? = null,
    var resistances: List<String> = emptyList(),
    var resistancesConveyed: List<String> = emptyList(),
    /** 属性标识，如 nohands / animal / hostile */
    val attributes: List<String> = emptyList()
) {
    /** 主名称及所有别名；用于消息高亮和搜索。 */
    val allNames: List<String>
        get() = (listOf(name) + aliases).filter { it.isNotBlank() }.distinct()

    /** 把数据里的 colorCode 映射成当前主题下的实际颜色 */
    val colorValue: Int
        get() = NHColor.fromInt(colorCode).toColor()
}
