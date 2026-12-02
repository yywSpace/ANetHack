package com.yywspace.anethack.gameview.map

import android.content.Context
import com.yywspace.anethack.gameapi.map.NHMapStore
import android.graphics.Color
import android.widget.HorizontalScrollView
import androidx.core.graphics.drawable.toDrawable
import com.yywspace.anethack.R
import com.yywspace.anethack.window.NHDialog
import com.yywspace.anethack.window.NHDialogButton

/**
 * 长按小地图后显示的整图弹窗。
 *
 * 按小地图相同的字符比例绘制整张地图；点击某一格后关闭弹窗并回调坐标。
 */
class NHMapDialog(
    private val context: Context,
    private val store: NHMapStore,
    private val immersive: Boolean,
    private val onTileSelected: (Int, Int) -> Unit
) {
    fun show() {
        val map = NHMapMinimapView(context).apply {
            fullMap = true
            bind(store)
        }
        val scroll = HorizontalScrollView(context).apply {
            isFillViewport = false
            setBackgroundColor(Color.BLACK)
            addView(map)
        }
        lateinit var dialog: NHDialog
        map.onTileClick = { x, y ->
            dialog.dismiss()
            onTileSelected(x, y)
        }
        dialog = NHDialog(
            context = context,
            content = scroll,
            title = context.getString(R.string.map_title),
            rightButton = NHDialogButton(context.getString(R.string.dialog_confirm)),
            immersive = immersive
        )
        dialog.show()
        dialog.window?.setBackgroundDrawable(Color.BLACK.toDrawable())
        // 打开后把玩家所在列滚到视口中央。
        scroll.post {
            val cellW = map.width.toFloat() / store.width.coerceAtLeast(1)
            val target = (store.player.x + 0.5f) * cellW - scroll.width / 2f
            val maxScroll = (map.width - scroll.width).coerceAtLeast(0)
            scroll.scrollTo(target.toInt().coerceIn(0, maxScroll), 0)
        }
    }
}
