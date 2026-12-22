package com.yywspace.anethack.gameview.dialog

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.yywspace.anethack.R

data class NHDialogButton(
    val text: CharSequence,
    val dismissOnClick: Boolean = true,
    val onClick: (() -> Unit)? = null
)

/** 系统弹窗：负责创建标题/内容/按钮，并交给容器排版。 */
class NHDialog(
    context: Context,
    private val content: View,
    private val title: CharSequence? = null,
    private val leftButton: NHDialogButton? = null,
    private val middleButton: NHDialogButton? = null,
    private val rightButton: NHDialogButton? = null,
    private val immersive: Boolean = false,
    /** 覆盖内容区左右内边距；null 时使用全局 dialog_content_padding。 */
    private val horizontalContentPadding: Int? = null
) : Dialog(context) {

    init {
        setCanceledOnTouchOutside(true)
        if (immersive) {
            setOnShowListener { hideSystemBars() }
        }
    }

    override fun show() {
        if (immersive) {
            window?.setFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            )
        }
        super.show()
    }

    private fun hideSystemBars() {
        window?.apply {
            val controller = WindowCompat.getInsetsController(this, decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        }
    }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val horizontalMargin = context.resources.getDimensionPixelSize(R.dimen.dialog_horizontal_margin)
        val contentView = content
        val contentPadding = horizontalContentPadding
            ?: context.resources.getDimensionPixelSize(R.dimen.dialog_content_padding)
        contentView.setPadding(contentPadding, 0, contentPadding, 0)

        val container = DialogContentLayout(context).apply {
            flexibleChild = contentView
        }

        title?.let {
            container.addView(TextView(context).apply {
                text = it
                setTextColor(ContextCompat.getColor(context, R.color.app_text))
                setTextAppearance(
                    com.google.android.material.R.style.TextAppearance_MaterialComponents_Headline6
                )
                val h = context.resources.getDimensionPixelSize(R.dimen.dialog_title_padding_horizontal)
                val v = context.resources.getDimensionPixelSize(R.dimen.dialog_title_padding_vertical)
                setPadding(h, v, h, v)
            })
        }

        container.addView(contentView, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        val buttons = NHDialogButtons(context).apply {
            setButtons(
                this@NHDialog.leftButton,
                this@NHDialog.middleButton,
                this@NHDialog.rightButton
            ) { button ->
                button.onClick?.invoke()
                if (button.dismissOnClick)
                    dismiss()
            }
        }
        container.addView(buttons)

        setContentView(container)
        window?.apply {
            setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            setLayout(
                context.resources.displayMetrics.widthPixels - horizontalMargin * 2,
                WindowManager.LayoutParams.WRAP_CONTENT
            )
        }
    }
}
