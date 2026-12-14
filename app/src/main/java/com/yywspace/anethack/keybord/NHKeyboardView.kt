package com.yywspace.anethack.keybord

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.yywspace.anethack.R

/** 键盘容器：标准字母/符号/Ctrl/Meta 布局。 */
class NHKeyboardView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {
    private val standardView = NHStandardKeyboardView(context)

    var onKeyPress: ((key: KeyboardLayout.Key) -> Unit)? = null
        set(value) {
            field = value
            standardView.onKeyPress = value
        }

    var onSpecialKeyLongPress: ((key: KeyboardLayout.Key) -> Unit)? = null
        set(value) {
            field = value
            standardView.onSpecialKeyLongPress = value
        }

    init {
        addView(
            standardView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        )
    }

    fun applyTheme() {
        setBackgroundColor(ContextCompat.getColor(context, R.color.app_background))
        standardView.applyTheme()
    }
}
