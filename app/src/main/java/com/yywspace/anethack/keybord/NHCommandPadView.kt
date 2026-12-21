package com.yywspace.anethack.keybord

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.yywspace.anethack.R

/**
 * 常驻命令面板：左侧分类，右侧每个分类一个独立命令页。
 *
 * 每个分类页只创建一次，切换分类只切换可见性，因此各分类的滚动位置天然保留。
 */
class NHCommandPadView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {
    private companion object {
        const val COLUMNS = 5
        const val VISIBLE_ROWS = 4
    }

    private val categoryRail = LinearLayout(context)
    private val categoryScroll = ScrollView(context)
    private val pageContainer = FrameLayout(context)

    private var sourceCategories: List<CommandCategory> = emptyList()
    private var categories: List<CommandCategory> = emptyList()
    private val pages = mutableListOf<ScrollView>()
    private var selectedCategory = 0

    var onCommand: ((CommandEntry) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        // 底部内边距放在滚动视口外，避免 4 行视口露出第 5 行的上边缘。
        setPadding(0, 0, 0, panelVerticalPaddingPx)
        setBackgroundColor(ContextCompat.getColor(context, R.color.app_background))

        categoryRail.orientation = VERTICAL
        categoryRail.setPadding(0, dp(1), 0, dp(1))
        categoryRail.setBackgroundColor(ContextCompat.getColor(context, R.color.app_background))
        categoryScroll.isVerticalScrollBarEnabled = false
        categoryScroll.addView(
            categoryRail,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        addView(
            categoryScroll,
            LayoutParams(dp(54), LayoutParams.MATCH_PARENT)
        )
        addView(
            pageContainer,
            LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
        )
    }

    /** 主题切换后重新上色并读取文件。 */
    fun refreshTheme() {
        setBackgroundColor(ContextCompat.getColor(context, R.color.app_background))
        categoryRail.setBackgroundColor(ContextCompat.getColor(context, R.color.app_background))
        reload()
    }

    /** 重新从 command_pad.json 读取分类和命令。 */
    fun reload() {
        sourceCategories = CommandStore.readCommandPad(context)
        setCategories(sourceCategories)
    }

    fun setCategories(categories: List<CommandCategory>) {
        sourceCategories = categories
        this.categories = categories.filter { it.enabled && it.commands.isNotEmpty() }
        if (selectedCategory !in this.categories.indices)
            selectedCategory = 0
        rebuildPages()
        rebuildRail()
        showSelectedPage()
        requestLayout()
    }

    private fun rebuildPages() {
        pageContainer.removeAllViews()
        pages.clear()
        categories.forEach { category ->
            val scroll = ScrollView(context).apply {
                isVerticalScrollBarEnabled = false
            }
            val grid = GridLayout(context).apply {
                columnCount = COLUMNS
                val verticalInset = panelVerticalPaddingPx
                setPadding(dp(1), verticalInset, dp(1), 0)
            }
            val displayRows = mutableListOf<List<Pair<Int, CommandEntry>>>()
            var rowStart = 0
            while (rowStart < category.commands.size) {
                val row = mutableListOf<Pair<Int, CommandEntry>>()
                for (column in 0 until COLUMNS) {
                    val index = rowStart + column
                    row.add(
                        index to (
                            if (index < category.commands.size) category.commands[index]
                            else CommandEntry("", "")
                        )
                    )
                }
                if (row.any { it.second.label.isNotEmpty() || it.second.command.isNotEmpty() })
                    displayRows.add(row)
                rowStart += COLUMNS
            }
            displayRows.forEachIndexed { displayRow, rowEntries ->
                rowEntries.forEachIndexed { column, (slotIndex, entry) ->
                    val emptySlot = entry.label.isEmpty() && entry.command.isEmpty()
                    val chip = LayoutInflater.from(context)
                        .inflate(R.layout.item_command_pad, grid, false) as TextView
                    chip.text = if (emptySlot) "" else entry.label
                    chip.textSize = 11f
                    chip.setPadding(dp(2), 0, dp(2), 0)
                    chip.isSingleLine = false
                    chip.maxLines = 2
                    chip.ellipsize = TextUtils.TruncateAt.END
                    if (emptySlot) {
                        chip.alpha = 0.45f
                        chip.isClickable = false
                        chip.isFocusable = false
                        chip.setOnLongClickListener {
                            showAddEntryDialog(category, slotIndex)
                            true
                        }
                    } else {
                        chip.setOnClickListener { onCommand?.invoke(entry) }
                        chip.setOnLongClickListener {
                            showEditEntryDialog(category, entry)
                            true
                        }
                    }
                    grid.addView(
                        chip,
                        GridLayout.LayoutParams(
                            GridLayout.spec(displayRow, GridLayout.TOP),
                            GridLayout.spec(column, 1f)
                        ).apply {
                            width = 0
                            height = rowHeightPx
                            setMargins(rowGapPx, rowGapPx, rowGapPx, rowGapPx)
                        }
                    )
                }
            }
            scroll.addView(
                grid,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                )
            )
            pages.add(scroll)
            pageContainer.addView(
                scroll,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
    }

    private fun showAddEntryDialog(category: CommandCategory, targetIndex: Int?) {
        CommandEntryDialog.show(
            context = context,
            entry = null,
            immersive = true,
            onSave = {
                if (targetIndex != null) category.commands[targetIndex] = it
                else category.commands.add(it)
                saveCommandPad()
            }
        )
    }

    private fun showEditEntryDialog(category: CommandCategory, entry: CommandEntry) {
        CommandEntryDialog.show(
            context = context,
            entry = entry,
            immersive = true,
            onSave = { newEntry ->
                val index = category.commands.indexOf(entry)
                if (index >= 0) category.commands[index] = newEntry
                saveCommandPad()
            },
            onDelete = {
                category.commands.remove(entry)
                saveCommandPad()
            }
        )
    }

    private fun saveCommandPad() {
        CommandStore.writeCommandPad(context, sourceCategories)
        reload()
    }

    private fun rebuildRail() {
        categoryRail.removeAllViews()
        categories.forEachIndexed { index, category ->
            val selected = index == selectedCategory
            val item = TextView(context).apply {
                text = category.title
                    ?: context.getString(R.string.command_pad_category_fallback, index + 1)
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(
                    ContextCompat.getColor(
                        context,
                        if (selected) R.color.command_pad_accent
                        else R.color.app_text_secondary
                    )
                )
                if (selected) {
                    setBackgroundResource(R.drawable.bg_command_pad_tab_selected)
                    setTypeface(typeface, Typeface.BOLD)
                } else {
                    setBackgroundColor(Color.TRANSPARENT)
                    setTypeface(typeface, Typeface.NORMAL)
                }
                isSelected = selected
                setOnClickListener {
                    if (index != selectedCategory) {
                        selectedCategory = index
                        rebuildRail()
                        showSelectedPage()
                    }
                }
            }
            categoryRail.addView(
                item,
                LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    rowHeightPx
                ).apply {
                    setMargins(0, rowGapPx, 0, rowGapPx)
                }
            )
        }
    }

    private fun showSelectedPage() {
        pages.forEachIndexed { index, page ->
            page.visibility = if (index == selectedCategory) VISIBLE else GONE
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // 命令面板是 4 行高的滚动视口，与默认键盘等高；不能由全部子内容撑开。
        // 没有可显示的启用分类时高度归零，不留下空白面板。
        val height = if (categories.isEmpty()) 0 else commandPadHeightPx
        val heightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        super.onMeasure(widthMeasureSpec, heightSpec)
    }

    /** 前 4 行按键自然撑出的视口高度，与键盘 4 行高度使用同一组尺寸。 */
    private val commandPadHeightPx: Int
        get() = rowHeightPx * VISIBLE_ROWS +
                rowGapPx * VISIBLE_ROWS * 2 +
                panelVerticalPaddingPx * 2

    /** 与键盘按键使用同一个行高，panel 的 padding 负责对齐总高度。 */
    private val rowHeightPx: Int
        get() = resources.getDimensionPixelSize(R.dimen.command_item_height)

    private val rowGapPx: Int
        get() = resources.getDimensionPixelSize(R.dimen.command_item_gap)

    private val panelVerticalPaddingPx: Int
        get() = resources.getDimensionPixelSize(R.dimen.command_item_spacing)

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
}
