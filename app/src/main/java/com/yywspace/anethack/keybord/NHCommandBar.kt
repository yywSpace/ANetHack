package com.yywspace.anethack.keybord

import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.yywspace.anethack.R

class NHCommandBar @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {
    var onCommand: ((String) -> Unit)? = null

    private var editing = false
    private var commandScroller: View? = null
    private val divider: View
    private val keyboardSwitch: ImageView
    private val settingsSwitch: ImageView

    private var entries = mutableListOf<CommandEntry>()

    init {
        orientation = HORIZONTAL
        isClickable = true
        // 命令栏整体的左右留白（含右侧固定的键盘/设置图标）
        val edge = resources.getDimensionPixelSize(R.dimen.command_bar_panel_padding)
        setPaddingRelative(edge, 0, edge, 0)
        LayoutInflater.from(context).inflate(R.layout.view_command_bar, this, true)
        divider = findViewById(R.id.command_divider)
        keyboardSwitch = findViewById(R.id.keyboard_switch)
        settingsSwitch = findViewById(R.id.settings_switch)
        keyboardSwitch.setOnClickListener { onCommand?.invoke(KEYBOARD_COMMAND) }
        settingsSwitch.setOnClickListener { onCommand?.invoke(SETTING_COMMAND) }
    }

    /** 重新从本地配置文件读命令并渲染（默认值由 CommandStore 负责从 assets 复制） */
    fun reloadCommands() {
        entries = CommandStore.readBar(context).toMutableList()
        // 重建滚动容器前记住横向位置，编辑完命令后不要跳回最左边
        val previousScrollX = commandScroller?.scrollX ?: 0
        commandScroller?.let { removeView(it) }
        val scroller = createRow(entries)
        addView(scroller, 0, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        commandScroller = scroller
        scroller.post { scroller.scrollTo(previousScrollX, 0) }
    }

    /** 编辑模式下点击按钮直接编辑，右侧的键盘/设置图标保持显示。 */
    fun setEditing(enabled: Boolean) {
        editing = enabled
        reloadCommands()
    }

    /** 一行命令按钮 + 横向滚动容器。 */
    private fun createRow(entries: List<CommandEntry>): HorizontalScrollView {
        val line = LinearLayout(context).apply { orientation = HORIZONTAL }
        entries.forEach { entry ->
            val chip = createChip(line)
            chip.text = entry.label
            chip.setOnClickListener {
                if (editing) showEditDialog(entry) else onCommand?.invoke(entry.command)
            }
            chip.setOnLongClickListener {
                if (!editing) showEditDialog(entry)
                true
            }
            line.addView(chip)
        }
        val add = createChip(line)
        add.text = context.getString(R.string.command_bar_add)
        add.setOnClickListener { showEditDialog(null) }
        line.addView(add)
        return HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = OVER_SCROLL_NEVER
            addView(line)
        }
    }

    private fun createChip(parent: ViewGroup): TextView =
        LayoutInflater.from(context).inflate(R.layout.item_command, parent, false) as TextView

    /** 切换面板按钮当前显示的图标：键盘图标或"命令面板"图标 */
    fun setSwitchIcon(isKeyboardIcon: Boolean) {
        keyboardSwitch.setImageResource(
            if (isKeyboardIcon) R.drawable.ic_keyboard else R.drawable.ic_grid
        )
        keyboardSwitch.contentDescription = context.getString(
            if (isKeyboardIcon) R.string.command_bar_keyboard_switch else R.string.command_bar_command_pad
        )
    }

    /**
     * 切换深浅色后重新上色，并重建按钮。
     *
     * 按钮里的 `@color/...` 是 inflate 时解析的，Activity 没重建就还是旧颜色，
     * 所以上色和重建放在一起，调用方只需要调这一个方法。
     */
    fun refreshTheme() {
        setBackgroundColor(ContextCompat.getColor(context, R.color.app_background))
        divider.setBackgroundColor(ContextCompat.getColor(context, R.color.app_divider))
        val tint = ContextCompat.getColor(context, R.color.app_text)
        keyboardSwitch.imageTintList = ColorStateList.valueOf(tint)
        settingsSwitch.imageTintList = ColorStateList.valueOf(tint)
        reloadCommands()
    }

    /** 编辑已有条目；[entry] 为 null 时表示新增（输入框留空） */
    private fun showEditDialog(entry: CommandEntry?) {
        CommandEntryDialog.show(
            context = context,
            entry = entry,
            immersive = !editing,
            onSave = { saveEntry(entry, it) },
            onDelete = if (entry == null) null else ({ deleteEntry(entry) })
        )
    }

    /** 删除条目并保存 */
    private fun deleteEntry(entry: CommandEntry) {
        entries.remove(entry)
        CommandStore.writeBar(context, entries)
        reloadCommands()
    }

    /** 替换（entry 非空）或追加（entry 为空）条目，然后保存 */
    private fun saveEntry(oldEntry: CommandEntry?, newEntry: CommandEntry) {
        if (oldEntry == null) {
            entries.add(newEntry)
        } else {
            val index = entries.indexOf(oldEntry)
            if (index >= 0) entries[index] = newEntry else entries.add(newEntry)
        }
        CommandStore.writeBar(context, entries)
        reloadCommands()
    }

    companion object {
        /** 图标触发的内部命令：键盘/面板切换、打开设置 */
        const val KEYBOARD_COMMAND = "Keyboard"
        const val SETTING_COMMAND = "Setting"
    }
}
