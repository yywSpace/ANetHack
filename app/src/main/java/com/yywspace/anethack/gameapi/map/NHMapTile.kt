package com.yywspace.anethack.gameapi.map

import android.graphics.Point
import com.yywspace.anethack.entity.NHColor

/** 地图上的一个格子。 */
class NHMapTile {
    var x = -1
    var y = -1
    var glyph = -1
    var overlay: Int = 0
    var ch: Char = '0'
    var color: NHColor = NHColor.NO_COLOR

    val isLookTarget: Boolean
        get() = overlay and com.yywspace.anethack.NHTileSet.LOOK_TARGET != 0
}

/** 一次地图更新帧。 */
data class NHMapFrame(
    val tiles: List<NHMapTile>,
    val curse: Point,
    val player: Point
)
