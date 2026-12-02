package com.yywspace.anethack.gameapi.map

import android.graphics.Point

/**
 * 地图数据源。
 *
 * native 事件先写入待提交帧，display 时再由 UI 取走。
 */
class NHMapStore(
    val width: Int = 80,
    val height: Int = 21
) {
    val curse = Point(-1, -1)
    val player = Point(-1, -1)

    private val tiles = Array(height) { Array(width) { NHMapTile() } }
    private val pendingTiles = mutableListOf<NHMapTile>()
    private val pendingCursor = Point(-1, -1)
    private val lock = Any()

    fun tileAt(x: Int, y: Int): NHMapTile = tiles[y][x]

    fun getTile(x: Int, y: Int): NHMapTile = tileAt(x, y)

    fun getTileList(ch: Char): List<NHMapTile> = tilesWithChar(ch)

    fun tilesWithChar(ch: Char): List<NHMapTile> =
        tiles.flatMap { row -> row.filter { it.ch == ch } }

    fun applyFrame(frame: NHMapFrame) {
        frame.tiles.forEach { tile ->
            val dst = tiles[tile.y][tile.x]
            dst.x = tile.x
            dst.y = tile.y
            dst.glyph = tile.glyph
            dst.ch = tile.ch
            dst.color = tile.color
            dst.overlay = tile.overlay
        }
    }

    fun setPlayer(x: Int, y: Int) {
        player.x = x
        player.y = y
    }

    fun setCursor(x: Int, y: Int) = setPendingCursor(x, y)

    fun setPendingCursor(x: Int, y: Int) {
        synchronized(lock) {
            pendingCursor.x = x
            pendingCursor.y = y
        }
    }

    fun addPendingTile(tile: NHMapTile) {
        synchronized(lock) {
            pendingTiles.add(tile)
        }
    }

    fun buildFrame(): NHMapFrame? = synchronized(lock) {
        val cursorChanged = pendingCursor != curse
        if (cursorChanged) {
            curse.x = pendingCursor.x
            curse.y = pendingCursor.y
        }
        if (pendingTiles.isEmpty() && !cursorChanged)
            return null
        val frame = NHMapFrame(
            tiles = pendingTiles.toList(),
            curse = Point(curse.x, curse.y),
            player = Point(player.x, player.y)
        )
        pendingTiles.clear()
        frame
    }

    fun clearTiles() {
        synchronized(lock) {
            pendingTiles.clear()
            tiles.forEach { row ->
                row.forEach { tile ->
                    tile.glyph = -1
                    tile.overlay = 0
                    tile.ch = '0'
                }
            }
        }
    }
}
