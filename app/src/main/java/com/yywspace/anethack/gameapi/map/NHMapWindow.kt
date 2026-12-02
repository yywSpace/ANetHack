package com.yywspace.anethack.gameapi.map

import com.yywspace.anethack.entity.NHColor
import com.yywspace.anethack.gameapi.NHWindow
import com.yywspace.anethack.gameapi.NHWindowType

/** 新 API 的地图窗口。 */
class NHMapWindow(wid: Int) : NHWindow(wid, NHWindowType.NHW_MAP) {
    val store = NHMapStore()

    fun setPlayer(playerX: Int, playerY: Int) {
        store.setPlayer(playerX, playerY)
    }

    fun putTile(
        x: Int,
        y: Int,
        glyph: Int,
        chCode: Int,
        color: Int,
        overlay: Int
    ) {
        store.addPendingTile(
            NHMapTile().apply {
                this.x = x
                this.y = y
                this.glyph = glyph
                this.ch = NHMapChars.fromCode(chCode)
                this.color = NHColor.fromInt(color)
                this.overlay = overlay
            }
        )
    }

    fun setCursor(x: Int, y: Int) {
        store.setCursor(x, y)
    }

    override fun clear() {
        store.clearTiles()
    }
}
