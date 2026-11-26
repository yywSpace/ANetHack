package com.yywspace.anethack.window

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.yywspace.anethack.NetHack
import androidx.core.content.ContextCompat
import com.yywspace.anethack.R
import com.yywspace.anethack.command.NHCommand
import com.yywspace.anethack.command.NHKeyCommand
import com.yywspace.anethack.command.NHMenuCommand
import com.yywspace.anethack.entity.NHMenuItem
import com.yywspace.anethack.entity.NHString
import com.yywspace.anethack.gamedata.GameData
import com.yywspace.anethack.gamedata.MenuLink


class NHWMenu(wid: Int, type:NHWindowType, private val nh: NetHack) : NHWindow(wid, type) {
    var title: String = ""
    var behavior: Long = -1
    val nhMenuItems = ArrayList<NHMenuItem>()
    var selectMode: SelectMode = SelectMode.PickNone
    private var menuAdapter:NHWMenuAdapter? = null
    private var menuList:RecyclerView? = null
    private val textList = mutableListOf<NHString>()
    private var selectedAll = false

    /** 价格鉴定开关：关掉后菜单里的价格段不再加链接样式（无下划线、不可点击） */
    val priceIdEnabled: Boolean get() = nh.prefs.priceId


    fun startMenu(behavior: Long) {
        this.behavior = behavior
    }

    fun addMenu(
        glyph: Int,
        flags: Int,
        identifier: Long,
        accelerator: Char,
        groupAcc: Char,
        attr: Int,
        clr: Int,
        text: String,
        preselected: Boolean
    ) {
        if (text.isEmpty())
            return
        nhMenuItems.add(
            NHMenuItem(
                glyph, flags, identifier,
                accelerator, groupAcc, NHString(text, attr, clr), preselected
            )
        )
    }

    fun endMenu(prompt: String?) {
        title = prompt ?: ""
    }

    fun selectMenu(how: Int): LongArray {
        val queued = nh.command.findMenuCommand()
        val resolved = resolveCommand(
            nh, nhMenuItems, queued, SelectMode.fromInt(how)
        )
        if (resolved != null) {
            textList.clear()
            nhMenuItems.clear()
            return resolved
        }
        selectMode = SelectMode.fromInt(how)
        showMenu()
        var menuCommand = nh.command.waitForAnyCommand<NHMenuCommand>()
        // 只接受属于本菜单(wid)的命令。上一个菜单的异步残留命令（dismissMenu
        // 回调里发送）即使 identifier 与本菜单条目巧合相同（如连续两个动作菜单
        // 都用小整数动作码），也会因为 wid 不匹配被丢弃。
        while (menuCommand.wid != wid) {
            menuCommand = nh.command.waitForAnyCommand<NHMenuCommand>()
        }
        return menuCommand.selectedItems.toLongArray()
    }


    private fun showMenu() {
        nh.runOnUi { _, context ->
            val menuView = initMenuView(context)
            nh.dialogs.show(TAG_MENU, menuView)
        }
    }

    private fun dismissMenu(onDismiss:(()->Unit) ?= null) {
        // 同时关闭，防止打开窗口后切换窗口模式导致旧窗口无法关闭
        nh.runOnUi { _, _ ->
            nh.dialogs.dismiss(TAG_MENU)
            textList.clear()
            nhMenuItems.clear()
            onDismiss?.invoke()
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun initMenuView(context: Context): View {
        val menuView = createMenuView(context)
        if (menuAdapter == null) {
            // 视图可能是其他窗口实例创建的，本实例首次使用补挂自己的 adapter（数据/回调绑定本实例）
            menuAdapter = NHWMenuAdapter(this, nh.tileSet).apply {
                onItemClick = { _, _, item ->
                    if (selectMode == SelectMode.PickOne) {
                        dismissMenu {
                            nh.command.sendCommand(NHMenuCommand(item.accelerator, mutableListOf(item.identifier, item.selectedCount), wid))
                        }
                    }
                }
                onItemLongClick = { _, position, item ->
                    showItemActions(context, item, position, this)
                }
                onItemAmountLongClick = { _, position, item ->
                    showAmountPickerDialog(context, item, position, this)
                }
                // 点击大括号价格文本（如 "sell 67"）→ 打开价格鉴定弹窗并预填
                onPriceQuoteClick = { menuItem, quote ->
                    nh.priceIDialog?.showFromQuote(menuItem, quote)
                }
            }
        }
        menuList = menuView.findViewById(R.id.menu_item_list)
        // 静态视图被多个窗口实例共享，每次打开都确保当前实例的 adapter 挂载
        // （防止残留其他实例已清空数据的 adapter，导致列表空白）
        if (menuList?.adapter !== menuAdapter) {
            menuList?.adapter = menuAdapter
        }

        menuAdapter?.notifyDataSetChanged()
        menuList?.scrollToPosition(0)
        menuView.findViewById<TextView>(R.id.menu_title)?.apply {
            if (title.isEmpty())
                visibility = View.GONE
            else {
                visibility = View.VISIBLE
                text = title
            }
        }
        configureButtons(menuView)
        return menuView
    }

    /** 创建弹窗视图（含 RecyclerView 配置） */
    private fun createMenuView(context: Context): View {
        return View.inflate(context, R.layout.dialog_menu, null).apply {
            findViewById<RecyclerView>(R.id.menu_item_list)?.layoutManager =
                object : LinearLayoutManager(context) {
                    override fun onLayoutChildren(
                        recycler: RecyclerView.Recycler?,
                        state: RecyclerView.State?
                    ) {
                        try {
                            super.onLayoutChildren(recycler, state)
                        } catch (e: IndexOutOfBoundsException) {
                            e.printStackTrace()
                        }
                    }
                }
        }
    }

    /** 每次打开菜单时按 selectMode 配置底部按钮（可见性/文案/行为） */
    @SuppressLint("NotifyDataSetChanged")
    private fun configureButtons(menuView: View) {
        selectedAll = false
        menuView.findViewById<MaterialButton>(R.id.menu_btn_1)?.apply {
            visibility = View.VISIBLE
            setText(R.string.dialog_cancel)
            setOnClickListener {
                // 27:Key ESC
                dismissMenu {
                    nh.command.sendCommand(NHMenuCommand(27.toChar(), mutableListOf(-1), wid))
                }
            }
        }
        when (selectMode) {
            SelectMode.PickMany -> {
                menuView.findViewById<MaterialButton>(R.id.menu_btn_2)?.apply {
                    visibility = View.VISIBLE
                    setText(R.string.dialog_select_all)
                    setOnClickListener {
                        if (!selectedAll) {
                            setText(R.string.dialog_clear_all)
                            nhMenuItems.forEach {
                                if (!it.isHeader())
                                    it.isSelected = true
                            }
                        } else {
                            setText(R.string.dialog_select_all)
                            nhMenuItems.forEach {
                                it.isSelected = false
                            }
                        }
                        menuAdapter?.notifyDataSetChanged()
                        selectedAll = !selectedAll
                    }
                }
                menuView.findViewById<MaterialButton>(R.id.menu_btn_3)?.apply {
                    visibility = View.VISIBLE
                    setText(R.string.dialog_confirm)
                    setOnClickListener {
                        val selectedItems = nhMenuItems.filter {
                            it.isSelected && !it.isHeader() && !it.isHint()
                        }
                        if (selectedItems.isEmpty())
                            return@setOnClickListener
                        val selectList = mutableListOf<Long>()
                        selectedItems.forEach { item ->
                            selectList.add(item.identifier)
                            selectList.add(item.selectedCount)
                        }
                        // 13:Key Enter
                        dismissMenu {
                            nh.command.sendCommand(NHMenuCommand(13.toChar(), selectList, wid))
                        }
                    }
                }
            }
            SelectMode.PickOne -> {
                menuView.findViewById<MaterialButton>(R.id.menu_btn_2)?.visibility = View.INVISIBLE
                menuView.findViewById<MaterialButton>(R.id.menu_btn_3)?.visibility = View.INVISIBLE
            }
            else -> {
                menuView.findViewById<MaterialButton>(R.id.menu_btn_1)?.visibility = View.INVISIBLE
                menuView.findViewById<MaterialButton>(R.id.menu_btn_2)?.visibility = View.INVISIBLE
                menuView.findViewById<MaterialButton>(R.id.menu_btn_3)?.apply {
                    visibility = View.VISIBLE
                    setText(R.string.dialog_confirm)
                    setOnClickListener {
                        // 27:Key ESC
                        dismissMenu {
                            nh.command.sendCommand(NHMenuCommand(27.toChar(), mutableListOf(-1), wid))
                        }
                    }
                }
            }
        }
    }
    /** 长按菜单项：数量、具体物品、类别全部或价格鉴定。 */
    private fun showItemActions(
        context: Context,
        menuItem: NHMenuItem,
        position: Int,
        adapter: NHWMenuAdapter
    ) {
        val actions = mutableListOf<MenuAction>()

        if (menuItem.count >= 0) {
            actions += MenuAction(context.getString(R.string.menu_long_press_amount)) {
                showAmountPickerDialog(context, menuItem, position, adapter)
            }
        }

        val lookup = if (nh.prefs.itemInfo)
            GameData.lookupItemsForTitle(menuItem.title.value)
        else
            null
        if (lookup != null) {
            if (lookup.specific.isNotEmpty()) {
                actions += MenuAction(context.getString(R.string.menu_long_press_info)) {
                    showItemGroup(lookup.specific)
                }
            }
            if (lookup.category.isNotEmpty()) {
                actions += MenuAction(
                    context.getString(R.string.menu_long_press_category, lookup.type.lowercase())
                ) {
                    showItemGroup(lookup.category)
                }
            }
        }

        if (nh.prefs.priceId) {
            MenuLink.priceQuotes(context, menuItem.priceQuote).forEach { quote ->
                actions += MenuAction(priceActionLabel(context, quote)) {
                    nh.priceIDialog?.showFromQuote(menuItem, quote)
                }
            }
        }

        if (actions.isEmpty()) {
            Toast.makeText(
                context,
                R.string.menu_item_info_not_found,
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        if (actions.size == 1) {
            actions.first().action()
            return
        }

        lateinit var dialog: NHDialog
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        actions.forEach { action ->
            val out = android.util.TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackground, out, true)
            val item = LayoutInflater.from(context)
                .inflate(android.R.layout.simple_list_item_1, list, false) as TextView
            item.text = action.title
            item.setTextColor(ContextCompat.getColor(context, R.color.app_text))
            item.setBackgroundResource(out.resourceId)
            item.setOnClickListener {
                action.action()
                dialog.dismiss()
            }
            list.addView(item)
        }
        dialog = NHDialog(
            context = context,
            content = list,
            title = menuItem.title.toString(),
            rightButton = NHDialogButton(context.getString(R.string.dialog_confirm)),
            immersive = nh.prefs.immersiveMode
        )
        dialog.show()
    }

    private fun priceActionLabel(context: Context, quote: String): String {
        val parts = quote.split(" ", limit = 2)
        val amount = parts.getOrNull(1).orEmpty()
        val buy = context.getString(R.string.price_quote_buy)
        val sell = context.getString(R.string.price_quote_sell)
        return when {
            parts.firstOrNull()?.equals(buy, ignoreCase = true) == true ->
                context.getString(R.string.menu_long_press_price_buy, amount)
            parts.firstOrNull()?.equals(sell, ignoreCase = true) == true ->
                context.getString(R.string.menu_long_press_price_sell, amount)
            else -> context.getString(R.string.menu_long_press_price, quote)
        }
    }

    private data class MenuAction(
        val title: String,
        val action: () -> Unit
    )

    /** 单个物品直接打开详情，多个物品才打开列表。 */
    private fun showItemGroup(items: List<com.yywspace.anethack.gamedata.Item>) {
        if (items.size == 1) {
            nh.itemDialog?.showItem(items.first().name, items.first().itemClass)
        } else {
            nh.itemDialog?.showItems(items)
        }
    }

    private fun showAmountPickerDialog(
        context: Context, parentItem: NHMenuItem,
        parentPosition: Int, parentAdapter: NHWMenuAdapter
    ) {
        if (parentItem.count < 0) return
        val dialogView = View.inflate(context, R.layout.dialog_amount_selecter, null)
        val amountPicker = dialogView.findViewById<NumberPicker>(R.id.item_amount_picker).apply {
            minValue = 1
            maxValue = parentItem.count
            value = parentItem.selectedCount
                .takeIf { it > 0 }
                ?.coerceAtMost(parentItem.count.toLong())
                ?.toInt()
                ?: 1
        }
        val title = context.resources.getString(
            R.string.item_amount_select,
            parentItem.title.toString()
        )
        val dialog = NHDialog(
            context = context,
            content = dialogView,
            title = title,
            leftButton = NHDialogButton(context.getString(R.string.dialog_cancel)),
            rightButton = NHDialogButton(
                text = context.getString(R.string.dialog_confirm),
                onClick = {
                    amountPicker.requestFocus()
                    parentItem.selectedCount = amountPicker.value.toLong()
                    if (selectMode == SelectMode.PickMany) {
                        parentItem.isSelected = true
                    }
                    parentAdapter.notifyItemChanged(parentPosition)
                }
            ),
            immersive = nh.prefs.immersiveMode
        )
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(false)
        dialog.show()
    }

    enum class SelectMode {
        PickNone, PickOne, PickMany;

        companion object {
            fun fromInt(i: Int): SelectMode {
                if (i == 2) return PickMany
                return if (i == 1) PickOne else PickNone
            }
        }
    }

    override fun curs(x: Int, y: Int) {

    }

    override fun displayWindow(blocking: Boolean) {
        NHWText.showDialog(
            nh,
            NHWText.buildContent(textList.map { it.toString() }, nh.prefs.textReflow),
            blocking
        )
    }

    override fun clearWindow(isRogueLevel: Int) {
    }

    override fun destroyWindow() {
    }

    override fun putString(attr: Int, msg: String, color: Int) {
        textList.add(NHString(msg, attr))
    }

    /** 明暗主题切换，打开的菜单是按旧配色 inflate 的，按当前数据重建一次 */
    fun onThemeChanged() {
        nh.runOnUi { _, _ ->
            if (nh.dialogs.isShowing(TAG_MENU))
                showMenu()
        }
    }

    companion object {
        private const val TAG_MENU = "menu"

        /** 普通菜单和法术菜单共用的自动化命令解析。 */
        fun resolveCommand(
            nh: NetHack,
            items: List<NHMenuItem>,
            command: NHCommand?,
            selectMode: SelectMode
        ): LongArray? {
            when (command) {
                is NHKeyCommand -> {
                    val selected = items.filter {
                            !it.isHeader() && !it.isHint() &&
                                it.accelerator == command.key
                        }.flatMap {
                            listOf(
                                it.identifier,
                                if (command.numberPrefix > 0) command.numberPrefix.toLong()
                                else it.selectedCount
                            )
                        }
                    if (selected.isNotEmpty())
                        return selected.toLongArray()
                }
                is NHMenuCommand -> {
                    val pattern = command.pattern
                    if (pattern != null) {
                        val hit = items.firstOrNull { item ->
                            !item.isHeader() && !item.isHint() &&
                                matchesPattern(pattern, item.title.value)
                        }
                        if (hit == null) {
                            if (selectMode != SelectMode.PickMany)
                                nh.runOnUi { _, context ->
                                    Toast.makeText(context,
                                        context.getString(R.string.menu_match_not_found, pattern),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        } else if (selectMode == SelectMode.PickMany) {
                            hit.isSelected = true
                        } else {
                            return longArrayOf(hit.identifier, hit.selectedCount)
                        }
                    }
                }
                else -> {}
            }
            return null
        }

        private fun matchesPattern(pattern: String, text: String): Boolean =
            try {
                Regex(pattern).containsMatchIn(text)
            } catch (_: Exception) {
                text.contains(pattern, ignoreCase = true)
            }
    }
}
