package com.yywspace.anethack.gameapi.status

import com.yywspace.anethack.entity.NHStatusField
import com.yywspace.anethack.entity.NHStatus

/**
 * 新状态栏的数据存储。
 *
 * 直接保存字段值和条件，不额外包一层状态对象。
 */
class NHStatusStore {
    private var values: Map<NHStatusField, NHStatus> = emptyMap()
    private var conditions: List<NHStatus> = emptyList()

    var onStatusChanged: (() -> Unit)? = null

    val title get() = this[NHStatusField.TITLE]
    val hitPoints get() = this[NHStatusField.HP]
    val maxHitPoints get() = this[NHStatusField.HPMAX]
    val power get() = this[NHStatusField.ENE]
    val maxPower get() = this[NHStatusField.ENEMAX]
    val expLevel get() = this[NHStatusField.XP]
    val expPoints get() = this[NHStatusField.EXP]
    val hitDice get() = this[NHStatusField.HD]
    val charisma get() = this[NHStatusField.CH]
    val dungeonLevel get() = this[NHStatusField.LEVELDESC]
    val conditionList get() = conditions

    operator fun get(field: NHStatusField): NHStatus =
        values[field] ?: NHStatus.EMPTY

    fun update(data: IntArray, texts: Array<String>) {
        parse(data, texts)
        onStatusChanged?.invoke()
    }

    /**
     * 把 NetHack 的原始状态数组解析成字段和条件。
     *
     * data 每 4 个 int 描述一个字段：
     * field, attr, color, percent
     *
     * texts 每 2 个 String 描述一个字段：
     * formatted, real
     */
    private fun parse(data: IntArray, texts: Array<String>) {
        val count = texts.size / 2
        if (count <= 0) {
            values = emptyMap()
            conditions = emptyList()
            return
        }

        val nextValues = LinkedHashMap<NHStatusField, NHStatus>(count)
        val nextConditions = ArrayList<NHStatus>()

        for (i in 0 until count) {
            val base = i * 4
            if (base + 3 >= data.size)
                break

            val field = NHStatusField.fromIndex(data[base])
            val value = NHStatus(
                text = texts[i * 2],
                realText = texts[i * 2 + 1],
                attr = data[base + 1],
                color = data[base + 2],
                percent = data[base + 3]
            )
            if (field == NHStatusField.CONDITION)
                nextConditions.add(value)
            else if (field != NHStatusField.UNKNOWN)
                nextValues[field] = value
        }

        values = nextValues
        conditions = nextConditions
    }
}
