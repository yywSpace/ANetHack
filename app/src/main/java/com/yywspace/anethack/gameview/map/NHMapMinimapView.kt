package com.yywspace.anethack.gameview.map

import android.annotation.SuppressLint
import com.yywspace.anethack.gameapi.map.NHMapStore
import com.yywspace.anethack.gameapi.map.NHMapTile
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.yywspace.anethack.NHTileSet
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.min

/**
 * 左下角小地图：显示角色周围固定范围的字符。
 *
 * 统一按字符绘制，背景透明。
 */
@SuppressLint("ClickableViewAccessibility")
class NHMapMinimapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var store: NHMapStore? = null
    /** true：弹窗里显示整张地图，使用与小地图相同的字符比例。 */
    var fullMap: Boolean = false
    /** 设置里的“显示小地图”；关掉后 bind 也不会再显示。 */
    var minimapEnabled: Boolean = true
    /** 整图模式下点击格子：返回地图坐标。 */
    var onTileClick: ((Int, Int) -> Unit)? = null
    /** 普通小地图单击透传给主地图，参数是屏幕坐标。 */
    var onTapThrough: ((Float, Float) -> Unit)? = null
    /** 整图模式中当前高亮的格子。 */
    private var highlightedTile: NHMapTile? = null
    private var lastRawX = 0f
    private var lastRawY = 0f

    private val textPaint = TextPaint().apply {
        isAntiAlias = false
        typeface = Typeface.createFromAsset(context.assets, "fonts/monobold.ttf")
        textAlign = Paint.Align.LEFT
    }

    private val highlightFillPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = false
    }

    /** 与主地图 ASCII 渲染一致：字符宽取“═”的宽度，字符高取字体行高。 */
    private val baseCharWidth: Float
        get() {
            textPaint.textSize = 64f
            return textPaint.measureText("\u2550").coerceAtLeast(1f)
        }
    private val baseCharHeight: Float
        get() {
            textPaint.textSize = 64f
            val fm = textPaint.fontMetrics
            return (fm.descent - fm.ascent).coerceAtLeast(1f)
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (fullMap) {
            val storeWidth = store?.width ?: 80
            val storeHeight = store?.height ?: 21
            val cellH = floor(fullMapBaseHeightPx.toFloat() / VIEW_ROWS).coerceAtLeast(1f)
            val cellW = floor(baseCharWidth / baseCharHeight * cellH).coerceAtLeast(1f)
            setMeasuredDimension(
                resolveSize((storeWidth * cellW).roundToInt(), widthMeasureSpec),
                resolveSize((storeHeight * cellH).roundToInt(), heightMeasureSpec)
            )
            return
        }
        val h = when (MeasureSpec.getMode(heightMeasureSpec)) {
            MeasureSpec.EXACTLY -> MeasureSpec.getSize(heightMeasureSpec)
            MeasureSpec.AT_MOST -> min(minimapBaseHeightPx, MeasureSpec.getSize(heightMeasureSpec))
            else -> minimapBaseHeightPx
        }
        // 与主地图一致：cell 宽高都用整数，避免小数坐标在字符边缘留下缝隙。
        val cellH = floor(h.toFloat() / VIEW_ROWS).coerceAtLeast(1f)
        val cellW = floor(baseCharWidth / baseCharHeight * cellH).coerceAtLeast(1f)
        setMeasuredDimension(
            resolveSize((VIEW_COLS * cellW).roundToInt(), widthMeasureSpec),
            resolveSize((VIEW_ROWS * cellH).roundToInt(), heightMeasureSpec)
        )
    }

    private val minimapBaseHeightPx: Int
        get() = (MINIMAP_BASE_HEIGHT_DP * resources.displayMetrics.density).roundToInt()

    private val fullMapBaseHeightPx: Int
        get() = (minimapBaseHeightPx * FULL_MAP_HEIGHT_SCALE).roundToInt()

    /** 整图模式中高亮一个格子；传 null 清除高亮。 */
    fun setHighlightedTile(tile: NHMapTile?) {
        if (highlightedTile === tile)
            return
        highlightedTile = tile
        invalidate()
    }

    fun bind(store: NHMapStore) {
        this.store = store
        highlightedTile = null
        post {
            if (fullMap) isClickable = true
            setOnClickListener {
                if (!fullMap) onTapThrough?.invoke(lastRawX, lastRawY)
            }
            visibility = if (minimapEnabled) VISIBLE else GONE
            invalidate()
        }
    }

    fun refresh() {
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!fullMap && event.actionMasked == MotionEvent.ACTION_DOWN) {
            lastRawX = event.rawX
            lastRawY = event.rawY
        }
        if (fullMap && event.actionMasked == MotionEvent.ACTION_UP) {
            val w = store?.width ?: 0
            val h = store?.height ?: 0
            if (w > 0 && h > 0) {
                val tx = (event.x / width.toFloat() * w).toInt().coerceIn(0, w - 1)
                val ty = (event.y / height.toFloat() * h).toInt().coerceIn(0, h - 1)
                onTileClick?.invoke(tx, ty)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val store = store ?: return

        val cols = if (fullMap) store.width else min(VIEW_COLS, store.width)
        val rows = if (fullMap) store.height else min(VIEW_ROWS, store.height)
        if (cols <= 0 || rows <= 0)
            return
        val startX = if (fullMap) 0 else store.player.x - cols / 2
        val startY = if (fullMap) 0 else store.player.y - rows / 2
        val cellW = floor(width.toFloat() / cols).coerceAtLeast(1f)
        val cellH = floor(height.toFloat() / rows).coerceAtLeast(1f)
        if (cellW <= 0f || cellH <= 0f)
            return

        drawAscii(canvas, store, startX, startY, cols, rows, cellW, cellH)
    }

    private fun drawAscii(
        canvas: Canvas,
        store: NHMapStore,
        startX: Int,
        startY: Int,
        cols: Int,
        rows: Int,
        cellW: Float,
        cellH: Float
    ) {
        // 和主地图一样：字号按行高缩放，字符宽度保持字体原始比例。
        textPaint.textSize = 64f * cellH / baseCharHeight
        val metrics = textPaint.fontMetrics
        val baselineOffset = cellH - metrics.descent

        for (vy in 0 until rows) {
            for (vx in 0 until cols) {
                val x = startX + vx
                val y = startY + vy
                if (x !in 0 until store.width || y !in 0 until store.height)
                    continue
                val tile = store.getTile(x, y)
                if (tile.glyph < 0 || tile.overlay and NHTileSet.MG_UNEXPL != 0)
                    continue
                val isHighlighted = (fullMap && tile === highlightedTile)
                    || (tile.x == store.player.x && tile.y == store.player.y)
                val color = tile.color.toColor()
                if (isHighlighted) {
                    highlightFillPaint.color = color
                    canvas.drawRect(
                        (x - startX) * cellW,
                        (y - startY) * cellH,
                        (x - startX + 1) * cellW,
                        (y - startY + 1) * cellH,
                        highlightFillPaint
                    )
                }
                val ch = tile.ch
                textPaint.color = if (isHighlighted) Color.BLACK else color
                canvas.drawText(
                    ch.toString(),
                    (x - startX) * cellW,
                    (y - startY) * cellH + baselineOffset,
                    textPaint
                )
            }
        }
    }

    private companion object {
        const val VIEW_COLS = 15
        const val VIEW_ROWS = 7
        /** 小地图 7 行字符的基准高度。 */
        const val MINIMAP_BASE_HEIGHT_DP = 100
        /** 长按整图相对小地图基准高度的缩放比例。 */
        const val FULL_MAP_HEIGHT_SCALE = 0.75f
    }
}
