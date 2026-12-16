package com.yywspace.anethack.gameview

import android.content.Context
import android.graphics.Color
import android.text.Spannable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.LinearLayout
import android.widget.TextView
import com.yywspace.anethack.R
import com.yywspace.anethack.entity.NHColor
import com.yywspace.anethack.entity.NHString
import com.yywspace.anethack.gameapi.NHMovementMode
import com.yywspace.anethack.gameapi.status.NHStatus
import com.yywspace.anethack.gameapi.status.NHStatusField
import com.yywspace.anethack.gameapi.status.NHStatusStore


/**
 * 状态栏：每行用若干个 TextView 拼出来，字段值变化时只更新涉及的 TextView。
 * 比原来的 SurfaceView 简单（不需要绘制线程/锁/手动高度），并且天然支持后续加点击交互。
 *
 * 数据来源是 [NHStatusStore] 的完整快照，刷新由 updateStatus 推送，不依赖 display。
 */
class NHStatusView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private lateinit var store: NHStatusStore
    private var statusInit = false

    /** 移动模式属于 UI 状态，不属于 native 状态字段。 */
    var movementMode: NHMovementMode = NHMovementMode.WALK
        set(value) {
            if (field == value) return
            field = value
            renderMovementMode()
        }

    /** 字段 → 对应的 TextView（结构固定，只在 init 时创建一次） */
    private val fieldViews = HashMap<NHStatusField, TextView>()
    private var movementModeView: TextView
    private val rowLayouts = mutableListOf<LinearLayout>()
    private val allTextViews = mutableListOf<TextView>()
    private var currentTextSize = 0f
    /** 字段值签名：文本 + 颜色，没变就跳过 setText */
    private val valueCache = HashMap<NHStatusField, String>()
    private val refresher = RefreshCoalescer { render() }

    private val rows = listOf(
        listOf(NHStatusField.TITLE, NHStatusField.ALIGN),
        listOf(
            NHStatusField.HP, NHStatusField.STR, NHStatusField.DX, NHStatusField.CO,
            NHStatusField.IN, NHStatusField.WI, NHStatusField.CH
        ),
        listOf(
            NHStatusField.ENE, NHStatusField.GOLD, NHStatusField.AC,
            NHStatusField.XP, NHStatusField.TIME
        ),
        listOf(
            NHStatusField.LEVELDESC, NHStatusField.HUNGER, NHStatusField.CAP,
            NHStatusField.CONDITION
        )
    )

    init {
        orientation = VERTICAL
        val gap = (5 * resources.displayMetrics.density).toInt()
        var lastRow: LinearLayout? = null
        rows.forEach { rowFields ->
            val rowLayout = LinearLayout(context).apply { orientation = HORIZONTAL }
            addView(rowLayout, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            rowLayouts.add(rowLayout)
            rowFields.forEach { field ->
                val textView = newFieldView(gap)
                rowLayout.addView(textView)
                fieldViews[field] = textView
                allTextViews.add(textView)
            }
            lastRow = rowLayout
        }
        movementModeView = newFieldView(gap)
        lastRow?.addView(movementModeView)
        allTextViews.add(movementModeView)
        currentTextSize = resources.getDimension(R.dimen.status_text_size)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availableWidth =
            MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED &&
            availableWidth > 0
        ) {
            val maxSize = resources.getDimension(R.dimen.status_text_size)
            val target = if (fitsWidth(availableWidth, maxSize)) {
                maxSize
            } else {
                var low = 0f
                var high = maxSize
                repeat(8) {
                    val mid = (low + high) / 2f
                    if (fitsWidth(availableWidth, mid)) low = mid else high = mid
                }
                low
            }
            applyTextSize(target)
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun fitsWidth(availableWidth: Int, textSize: Float): Boolean {
        applyTextSize(textSize)
        rowLayouts.forEach { row ->
            row.measure(
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            )
            if (row.measuredWidth > availableWidth) return false
        }
        return true
    }

    private fun applyTextSize(size: Float) {
        if (currentTextSize == size) return
        currentTextSize = size
        allTextViews.forEach { it.setTextSize(TypedValue.COMPLEX_UNIT_PX, size) }
    }

    /** 从任意线程更新移动模式；状态栏内部负责切到主线程。 */
    fun updateMovementMode(mode: NHMovementMode) {
        post {
            movementMode = mode
            requestRedraw()
        }
    }

    fun initStatus(store: NHStatusStore) {
        this.store = store
        store.onStatusChanged = { requestRedraw() }
        statusInit = true
        valueCache.clear()
        renderMovementMode()
        requestRedraw()    }

    /** 状态有变化：切到主线程并合并，同一轮消息循环内最多刷新一次 */
    fun requestRedraw() = refresher.request()

    private fun render() {
        if (!statusInit) return
        rows.forEach { rowFields ->
            rowFields.forEach { field ->
                val textView = fieldViews[field] ?: return@forEach
                val spannable = fieldSpannable(field)
                if (spannable.isBlank()) {
                    textView.visibility = GONE
                    return@forEach
                }
                textView.visibility = VISIBLE
                val signature = valueSignature(field, spannable)
                if (valueCache[field] == signature)
                    return@forEach
                valueCache[field] = signature
                textView.text = spannable
            }
        }
        renderMovementMode()
    }

    /** 渲染一个字段（和原来 SurfaceView 版本保持一致）。 */
    private fun fieldSpannable(field: NHStatusField): Spannable {
        return when (field) {
            NHStatusField.HP -> {
                val hp = valueSpannable(store.hitPoints)
                val hpMax = valueSpannable(store.maxHitPoints)
                SpannableStringBuilder(hp).append(hpMax)
            }
            NHStatusField.ENE -> {
                val pw = valueSpannable(store.power)
                val pwMax = valueSpannable(store.maxPower)
                SpannableStringBuilder(pw).append(pwMax)
            }
            NHStatusField.XP -> {
                val xp = valueSpannable(store.expLevel)
                val exp = valueSpannable(store.expPoints)
                val hd = valueSpannable(store.hitDice)
                if (xp.isEmpty())
                    hd
                else
                    SpannableStringBuilder(xp).append(exp)
            }
            NHStatusField.CONDITION -> buildConditions()
            NHStatusField.TITLE ->
                // 标题同时作为 HP 条：按当前血量百分比给前段字符上色
                buildTitleWithHpBar(valueSpannable(store.title))
            else -> valueSpannable(store[field])
        }
    }

    private fun valueSpannable(value: NHStatus): Spannable {
        if (value.isEmpty)
            return SpannableString("")
        // Core status formats include a leading space for terminal alignment.
        // Android lays each field out as its own view, so drop it here.
        return NHString(value.text.trimStart(), value.attr, value.color).toSpannableString()
    }

    private fun newFieldView(gap: Int): TextView = TextView(context).apply {
        // 字号来自 dimens（px，与原来 TextPaint 的 42px 一致）
        setTextSize(
            TypedValue.COMPLEX_UNIT_PX,
            resources.getDimension(R.dimen.status_text_size)
        )
        isSingleLine = true
        includeFontPadding = false
        setLineSpacing(0f, 1f)
        layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            .apply { marginEnd = gap }
    }

    private fun renderMovementMode() {
        if (!statusInit)
            return
        if (store.title.isEmpty) {
            movementModeView.visibility = GONE
            return
        }
        movementModeView.visibility = VISIBLE
        val text = when (movementMode) {
            NHMovementMode.RUN -> NHString(
                context.getString(R.string.run_mode_run),
                colorIdx = NHColor.CLR_GREEN.ordinal
            )
            NHMovementMode.TRAVEL -> NHString(
                context.getString(R.string.run_mode_travel),
                colorIdx = NHColor.CLR_GREEN.ordinal
            )
            NHMovementMode.WALK -> NHString(
                context.getString(R.string.run_mode_walk),
                colorIdx = NHColor.CLR_WHITE.ordinal
            )
        }
        movementModeView.text = text.toSpannableString()
    }

    private fun buildConditions(): Spannable {
        val conditions = SpannableStringBuilder("")
        store.conditionList.forEach {
            conditions.append(valueSpannable(it))
            conditions.append(" ")
        }
        return conditions
    }

    /** HP 条：前 percent% 的字符用血量颜色，剩余部分用浅灰 */
    private fun buildTitleWithHpBar(titleSpannable: Spannable): Spannable {
        val hp = store.hitPoints
        val title = SpannableStringBuilder(titleSpannable)
        val percent = hp.percent
        val barEnd = title.length * percent / 100
        title.setSpan(
            BackgroundColorSpan(NHColor.fromInt(hp.color).toColor()), 0, barEnd,
            Spannable.SPAN_EXCLUSIVE_INCLUSIVE
        )
        title.setSpan(
            BackgroundColorSpan(Color.argb(200, 220, 220, 220)), barEnd, title.length,
            Spannable.SPAN_EXCLUSIVE_INCLUSIVE
        )
        return title
    }

    /** 值签名：文本 + 颜色；文本相同但颜色变化时也要更新 */
    private fun valueSignature(field: NHStatusField, spannable: Spannable): String {
        val fg = spannable.getSpans(0, spannable.length, ForegroundColorSpan::class.java)
            .joinToString(",") { it.foregroundColor.toString() }
        val bg = spannable.getSpans(0, spannable.length, BackgroundColorSpan::class.java)
            .joinToString(",") { it.backgroundColor.toString() }
        return if (field == NHStatusField.TITLE)
            spannable.toString() + "|" + store.hitPoints.percent + "|$fg|$bg"
        else
            "$spannable|$fg|$bg"
    }
}
