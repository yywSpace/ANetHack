package com.yywspace.anethack.keybord

import android.content.ClipData
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.DragEvent
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.yywspace.anethack.R
import com.yywspace.anethack.gameview.dialog.NHDialog
import com.yywspace.anethack.gameview.dialog.NHDialogButton

/**
 * 命令面板编辑视图：所见即所得。
 *
 * - 左侧分类可在分类栏内拖动排序；
 * - 右侧命令可在当前分类内拖动排序；
 * - 不足一页时用空白占位格补足 4×5；
 * - 编辑时显示全部分类和全部行，不限制为游戏中的 4 行。
 */
class NHCommandPadEditorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {
    private companion object {
        const val COLUMNS = 5
        const val MIN_ROWS = 4
        const val GAP_DP = 2
    }

    private val categoryRail = LinearLayout(context)
    private val pageContainer = FrameLayout(context)

    private var categories: MutableList<CommandCategory> = mutableListOf()
    private var selectedCategory = 0
    private var dragCategoryIndex = -1
    private var dragCommandIndex = -1

    var onCategoryChanged: ((title: String, commandCount: Int, rowCount: Int, enabled: Boolean) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        setBackgroundColor(ContextCompat.getColor(context, R.color.app_background))

        categoryRail.orientation = VERTICAL
        categoryRail.setPadding(0, dp(1), 0, dp(1))
        categoryRail.setBackgroundColor(ContextCompat.getColor(context, R.color.app_background))
        addView(
            categoryRail,
            LayoutParams(dp(54), LayoutParams.WRAP_CONTENT)
        )
        addView(
            pageContainer,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        )
    }

    fun setCategories(categories: List<CommandCategory>) {
        this.categories = categories
            .map { it.copy(commands = normalizeSlots(it.commands.toMutableList())) }
            .toMutableList()
        if (selectedCategory !in this.categories.indices)
            selectedCategory = 0
        render()
    }

    fun reload() {
        setCategories(CommandStore.readCommandPad(context))
    }

    private fun render() {
        rebuildRail()
        rebuildPage()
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
                alpha = if (category.enabled) 1f else 0.55f
                setOnClickListener {
                    if (index != selectedCategory) {
                        selectedCategory = index
                        render()
                    }
                }
                setOnLongClickListener {
                    startCategoryDrag(index, this)
                    true
                }
                setOnDragListener { _, event ->
                    handleCategoryDrop(index, event)
                }
            }
            categoryRail.addView(
                item,
                LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    rowHeightPx()
                ).apply {
                    setMargins(0, dp(1), 0, dp(1))
                }
            )
        }
        categoryRail.addView(
            TextView(context).apply {
                text = "+"
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(context, R.color.app_text_secondary))
                setBackgroundColor(Color.TRANSPARENT)
                setOnClickListener { showCategoryDialog(null) }
            },
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                rowHeightPx()
            ).apply {
                setMargins(0, dp(1), 0, dp(1))
            }
        )
    }

    private fun startCategoryDrag(index: Int, view: View) {
        dragCategoryIndex = index
        dragCommandIndex = -1
        view.startDragAndDrop(
            ClipData.newPlainText("category", view.contentDescription ?: ""),
            DragShadowBuilder(view),
            null,
            0
        )
    }

    private fun handleCategoryDrop(index: Int, event: DragEvent): Boolean {
        when (event.action) {
            DragEvent.ACTION_DROP -> {
                val from = dragCategoryIndex
                dragCategoryIndex = -1
                if (from >= 0 && from != index) {
                    val moved = categories.removeAt(from)
                    categories.add(index.coerceIn(0, categories.size), moved)
                    selectedCategory = index.coerceIn(0, categories.size - 1)
                    post {
                        render()
                        persist()
                    }
                }
            }
            DragEvent.ACTION_DRAG_ENDED -> dragCategoryIndex = -1
        }
        return true
    }

    private fun rebuildPage() {
        pageContainer.removeAllViews()
        if (selectedCategory !in categories.indices) return
        val commands = categories[selectedCategory].commands
        val page = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(1), dp(1), dp(1), dp(1))
        }
        for (rowStart in commands.indices step COLUMNS) {
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                isBaselineAligned = false
            }
            for (column in 0 until COLUMNS) {
                val index = rowStart + column
                val isCommand = index < commands.size &&
                    (commands[index].label.isNotEmpty() || commands[index].command.isNotEmpty())
                val chip: TextView = LayoutInflater.from(context)
                    .inflate(R.layout.item_command_pad, row, false) as TextView
                if (isCommand) {
                    val entry = commands[index]
                    chip.text = entry.label
                    chip.setOnClickListener { editCommand(index) }
                    chip.setOnLongClickListener {
                        startCommandDrag(index, chip)
                        true
                    }
                } else {
                    chip.text = context.getString(R.string.command_bar_add)
                    chip.alpha = 0.45f
                    chip.setOnClickListener { editCommand(index) }
                    chip.setOnLongClickListener {
                        startPlaceholderDrag(index, chip)
                        true
                    }
                }
                chip.textSize = 11f
                chip.setPadding(dp(2), 0, dp(2), 0)
                chip.isSingleLine = false
                chip.maxLines = 2
                chip.ellipsize = TextUtils.TruncateAt.END
                chip.setOnDragListener { _, event -> handleCommandDrop(index, event) }
                row.addView(
                    chip,
                    LayoutParams(0, rowHeightPx(), 1f).apply {
                        setMargins(dp(1), dp(1), dp(1), dp(1))
                    }
                )
            }
            page.addView(
                row,
                LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT
                )
            )
        }
        pageContainer.addView(
            LinearLayout(context).apply {
                orientation = VERTICAL
                addView(page)
                val buttonRow = LinearLayout(context).apply {
                    orientation = HORIZONTAL
                }
                val addButton = TextView(context).apply {
                    text = context.getString(R.string.command_editor_add_row)
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(ContextCompat.getColor(context, R.color.app_text_secondary))
                    setPadding(0, dp(8), 0, dp(8))
                    setOnClickListener { addRow() }
                }
                val deleteButton = TextView(context).apply {
                    text = context.getString(R.string.command_editor_delete_row)
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(ContextCompat.getColor(context, R.color.app_text_secondary))
                    setPadding(0, dp(8), 0, dp(8))
                    isEnabled = commands.size > MIN_ROWS * COLUMNS
                    alpha = if (isEnabled) 1f else 0.35f
                    setOnClickListener { deleteLastRow() }
                }
                buttonRow.addView(
                    addButton,
                    LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
                )
                buttonRow.addView(
                    deleteButton,
                    LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
                )
                addView(
                    buttonRow,
                    LayoutParams(
                        LayoutParams.MATCH_PARENT,
                        LayoutParams.WRAP_CONTENT
                    )
                )
            },
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        notifyCategoryChanged()
    }

    fun renameSelectedCategory() {
        if (selectedCategory in categories.indices) showCategoryDialog(selectedCategory)
    }

    private fun notifyCategoryChanged() {
        val category = categories.getOrNull(selectedCategory) ?: return
        val commandCount = category.commands.count {
            it.label.isNotEmpty() || it.command.isNotEmpty()
        }
        val title = category.title
            ?: context.getString(R.string.command_pad_category_fallback, selectedCategory + 1)
        onCategoryChanged?.invoke(title, commandCount, category.commands.size / COLUMNS, category.enabled)
    }

    fun setSelectedCategoryEnabled(enabled: Boolean) {
        if (selectedCategory !in categories.indices) return
        categories[selectedCategory] = categories[selectedCategory].copy(enabled = enabled)
        render()
        persist()
    }

    private fun startCommandDrag(index: Int, view: View) {
        dragCommandIndex = index
        dragCategoryIndex = -1
        view.startDragAndDrop(
            ClipData.newPlainText("command", view.contentDescription ?: ""),
            DragShadowBuilder(view),
            null,
            0
        )
    }

    private fun startPlaceholderDrag(index: Int, view: View) {
        dragCommandIndex = index
        dragCategoryIndex = -1
        view.startDragAndDrop(
            ClipData.newPlainText("placeholder", ""),
            DragShadowBuilder(view),
            null,
            0
        )
    }

    private fun handleCommandDrop(targetIndex: Int, event: DragEvent): Boolean {
        when (event.action) {
            DragEvent.ACTION_DROP -> {
                val from = dragCommandIndex
                dragCommandIndex = -1
                if (selectedCategory in categories.indices) {
                    val commands = categories[selectedCategory].commands
                    if (from in commands.indices && targetIndex in commands.indices && from != targetIndex) {
                        val moved = commands[from]
                        commands[from] = commands[targetIndex]
                        commands[targetIndex] = moved
                        post {
                            rebuildPage()
                            persist()
                        }
                    }
                }
            }
            DragEvent.ACTION_DRAG_ENDED -> {
                dragCommandIndex = -1
            }
        }
        return true
    }

    /** [index] 为 null 表示在当前分类末尾新增，指向占位格时替换该格。 */
    private fun editCommand(index: Int?) {
        if (selectedCategory !in categories.indices) return
        val commands = categories[selectedCategory].commands
        val targetIndex = index?.takeIf { it in commands.indices }
        val entry = targetIndex?.let { commands[it] }
        val editing = entry != null && (entry.label.isNotEmpty() || entry.command.isNotEmpty())
        CommandEntryDialog.show(
            context = context,
            entry = if (editing) entry else null,
            immersive = false,
            onSave = { newEntry ->
                if (targetIndex != null) commands[targetIndex] = newEntry
                else commands.add(newEntry)
                afterCommandsChanged()
            },
            onDelete = if (editing) ({
                if (targetIndex != null) commands[targetIndex] = CommandEntry("", "")
                afterCommandsChanged()
            }) else null
        )
    }

    private fun afterCommandsChanged() {
        rebuildPage()
        persist()
    }

    private fun showCategoryDialog(categoryIndex: Int?) {
        if (categoryIndex != null && categoryIndex !in categories.indices) return
        val category = categoryIndex?.let { categories.getOrNull(it) }
        CommandCategoryDialog.showName(
            context = context,
            initialName = category?.title,
            titleRes = if (categoryIndex == null)
                R.string.command_editor_add_category
            else R.string.command_editor_rename_category
        ) { title ->
            if (categoryIndex == null) {
                categories.add(
                    CommandCategory(
                        enabled = true,
                        title = title,
                        commands = MutableList(MIN_ROWS * COLUMNS) {
                            CommandEntry("", "")
                        }
                    )
                )
                selectedCategory = categories.lastIndex
            } else {
                val selected = categories[categoryIndex]
                categories[categoryIndex] = selected.copy(title = title)
            }
            render()
            persist()
        }
    }

    fun deleteSelectedCategory() {
        if (selectedCategory !in categories.indices) return
        if (categories.size <= 1) {
            Toast.makeText(context, R.string.command_editor_category_last, Toast.LENGTH_SHORT).show()
            return
        }
        val category = categories[selectedCategory]
        CommandCategoryDialog.showDelete(context, category.title.orEmpty()) {
            categories.removeAt(selectedCategory)
            selectedCategory = selectedCategory.coerceIn(0, categories.lastIndex)
            render()
            persist()
        }
    }

    private fun addRow() {
        if (selectedCategory !in categories.indices) return
        repeat(COLUMNS) {
            categories[selectedCategory].commands.add(CommandEntry("", ""))
        }
        rebuildPage()
        persist()
    }

    private fun deleteLastRow() {
        if (selectedCategory !in categories.indices) return
        val commands = categories[selectedCategory].commands
        if (commands.size <= MIN_ROWS * COLUMNS) return
        val rowStart = commands.size - COLUMNS
        val hasCommands = commands.subList(rowStart, commands.size).any {
            it.label.isNotEmpty() || it.command.isNotEmpty()
        }
        if (!hasCommands) {
            repeat(COLUMNS) {
                if (commands.isNotEmpty()) commands.removeAt(commands.size - 1)
            }
            rebuildPage()
            persist()
            return
        }
        lateinit var dialog: NHDialog
        dialog = NHDialog(
            context = context,
            content = TextView(context).apply {
                text = context.getString(R.string.command_editor_delete_row_message)
                setPadding(24, 8, 24, 8)
            },
            title = context.getString(R.string.command_editor_delete_row),
            leftButton = NHDialogButton(context.getString(R.string.dialog_cancel)),
            rightButton = NHDialogButton(
                text = context.getString(R.string.dialog_confirm),
                onClick = {
                    repeat(COLUMNS) {
                        if (commands.isNotEmpty()) commands.removeAt(commands.size - 1)
                    }
                    rebuildPage()
                    persist()
                    dialog.dismiss()
                }
            )
        )
        dialog.show()
    }

    private fun persist() {
        CommandStore.writeCommandPad(context, categories)
    }

    private fun normalizeSlots(commands: MutableList<CommandEntry>): MutableList<CommandEntry> {
        val target = maxOf(MIN_ROWS * COLUMNS, ((commands.size + COLUMNS - 1) / COLUMNS) * COLUMNS)
        while (commands.size < target) commands.add(CommandEntry("", ""))
        return commands
    }

    private val keyboardHeightPx: Int
        get() {
            val keyHeight = resources.getDimensionPixelSize(R.dimen.command_item_height)
            val keyGap = resources.getDimensionPixelSize(R.dimen.command_item_gap)
            return 4 * keyHeight + 8 * keyGap + dp(4)
        }

    private fun rowHeightPx(): Int {
        val available = keyboardHeightPx - dp(4) - dp(GAP_DP) * (MIN_ROWS - 1)
        return (available / MIN_ROWS).coerceAtLeast(1)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
}
