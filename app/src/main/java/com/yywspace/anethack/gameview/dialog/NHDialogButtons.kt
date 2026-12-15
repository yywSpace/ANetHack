package com.yywspace.anethack.gameview.dialog

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.google.android.material.button.MaterialButton
import com.yywspace.anethack.R

/**
 * 弹窗底部的左/中/右三个按钮。
 *
 * 三个槽位始终等宽，空槽不放置按钮但保留位置；按钮在槽位内按最小宽度
 * 左/中/右对齐，保证中文短标签也有足够的点击区域。
 */
class NHDialogButtons @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    val leftButton: MaterialButton
    val middleButton: MaterialButton
    val rightButton: MaterialButton
    private val leftSlot: FrameLayout
    private val middleSlot: FrameLayout
    private val rightSlot: FrameLayout

    private var onButtonClick: ((NHDialogButton) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val padding = resources.getDimensionPixelSize(R.dimen.dialog_button_padding)
        setPadding(padding, padding, padding, padding)

        leftButton = addSlot(Gravity.START)
        leftSlot = leftButton.parent as FrameLayout
        middleButton = addSlot(Gravity.CENTER_HORIZONTAL)
        middleSlot = middleButton.parent as FrameLayout
        rightButton = addSlot(Gravity.END)
        rightSlot = rightButton.parent as FrameLayout
        setButtons(null, null, null)
    }

    /**
     * 绑定三个按钮；点击后先执行 [onButtonClick]，再由回调决定是否关闭弹窗。
     */
    fun setButtons(
        left: NHDialogButton? = null,
        middle: NHDialogButton? = null,
        right: NHDialogButton? = null,
        onButtonClick: ((NHDialogButton) -> Unit)? = null
    ) {
        this.onButtonClick = onButtonClick
        bind(leftButton, left)
        bind(middleButton, middle)
        bind(rightButton, right)
        refreshButtonWeights()
        visibility = if (left == null && middle == null && right == null)
            GONE else VISIBLE
    }

    private fun addSlot(gravity: Int): MaterialButton {
        val gap = resources.getDimensionPixelSize(R.dimen.dialog_button_gap) / 2
        val slot = FrameLayout(context).apply {
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = gap
                marginEnd = gap
            }
        }
        val button = LayoutInflater.from(context)
            .inflate(R.layout.dialog_button, slot, false) as MaterialButton
        slot.addView(
            button,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                gravity
            )
        )
        addView(slot)
        return button
    }

    private fun bind(button: MaterialButton, model: NHDialogButton?) {
        if (model == null) {
            button.visibility = GONE
            button.setOnClickListener(null)
            return
        }
        button.visibility = VISIBLE
        button.text = model.text
        button.setOnClickListener {
            onButtonClick?.invoke(model)
        }
    }

    /** 按按钮文字宽度分配槽位，长文案自动获得更多空间。 */
    fun refreshButtonWeights() {
        val base = resources.getDimension(R.dimen.dialog_button_min_width)
        setSlotWeight(leftSlot, weightFor(leftButton, base))
        setSlotWeight(middleSlot, weightFor(middleButton, base))
        setSlotWeight(rightSlot, weightFor(rightButton, base))
    }

    private fun weightFor(button: MaterialButton, base: Float): Float {
        if (button.visibility != VISIBLE) return 1f
        val textWidth = button.paint.measureText(button.text?.toString().orEmpty())
        val desired = maxOf(
            base,
            textWidth + button.paddingLeft + button.paddingRight +
                resources.getDimension(R.dimen.dialog_button_gap)
        )
        return (desired / base).coerceAtLeast(1f)
    }

    private fun setSlotWeight(slot: FrameLayout, weight: Float) {
        val params = slot.layoutParams as? LayoutParams ?: return
        if (params.weight != weight) {
            params.weight = weight
            slot.layoutParams = params
        }
    }
}
