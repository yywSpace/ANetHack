package com.yywspace.anethack.gameview.menu

import android.content.Context
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yywspace.anethack.NetHack
import com.yywspace.anethack.R
import com.yywspace.anethack.gameapi.menu.NHMenuRequest
import com.yywspace.anethack.gameapi.menu.NHMenuSelectMode
import com.yywspace.anethack.gamedata.CoreText
import com.yywspace.anethack.gamedata.NHPriceIDialog
import com.yywspace.anethack.gamedata.NHItemDialog
import com.yywspace.anethack.gamedata.GameData
import com.yywspace.anethack.gamedata.MenuLink
import com.yywspace.anethack.gameview.dialog.NHDialog
import com.yywspace.anethack.gameview.dialog.NHDialogButtons
import com.yywspace.anethack.gameview.dialog.NHDialogButton
import com.yywspace.anethack.gameview.dialog.NHEmbeddedDialog

/** 菜单请求 UI，复用旧菜单布局和 Adapter。 */
class NHMenuDialog(
    private val priceIDialog: NHPriceIDialog?,
    private val itemDialog: NHItemDialog?
) {
    private companion object {
        const val TAG_MENU = "menu"
    }

    fun show(
        nh: NetHack,
        context: Context,
        dialogs: NHEmbeddedDialog,
        request: NHMenuRequest
    ) {
        val view = View.inflate(context, R.layout.dialog_menu, null)
        val title = buildString {
            append(request.menu.title)
            request.menu.text.forEach {
                if (isNotEmpty()) append('\n')
                append(it.text)
            }
        }
        view.findViewById<TextView>(R.id.menu_title).apply {
            text = title
            visibility = if (title.isEmpty()) View.GONE else View.VISIBLE
        }

        val rows = request.menu.items.map { it.toRow() }
        val adapter = NHMenuAdapter(rows, request.mode, nh.tileSet, nh.prefs.priceId)
        view.findViewById<RecyclerView>(R.id.menu_item_list).apply {
            layoutManager = LinearLayoutManager(context)
            val firstIsHeader = request.mode != NHMenuSelectMode.NONE &&
                rows.firstOrNull()?.isHeader() == true
            if (title.isEmpty() && !firstIsHeader) {
                val top = resources.getDimensionPixelSize(R.dimen.menu_list_top_inset)
                setPadding(paddingLeft, top, paddingRight, paddingBottom)
            }
            this.adapter = adapter
        }

        var finished = false
        fun finish(action: () -> Unit) {
            if (finished) return
            finished = true
            dialogs.dismiss(TAG_MENU)
            action()
        }

        adapter.onItemClick = { _, _, row ->
            if (request.mode != NHMenuSelectMode.ANY)
                finish { request.select(longArrayOf(row.identifier, row.selectedCount)) }
        }
        adapter.onItemLongClick = { _, position, row ->
            showItemActions(context, nh, row, position, adapter, request.mode)
        }
        adapter.onItemAmountLongClick = { _, position, row ->
            showAmountPickerDialog(context, nh, row, position, adapter, request.mode)
        }
        adapter.onPriceQuoteClick = { row, quote ->
            priceIDialog?.showFromQuote(row, quote)
        }

        val buttons = view.findViewById<NHDialogButtons>(R.id.menu_buttons)
        buttons.visibility = View.VISIBLE
        buttons.leftButton.apply {
            visibility = View.VISIBLE
            text = context.getString(R.string.dialog_cancel)
            setOnClickListener { finish { request.cancel() } }
        }
        var selectedAll = false
        buttons.middleButton.apply {
            if (request.mode == NHMenuSelectMode.ANY) {
                visibility = View.VISIBLE
                text = context.getString(R.string.dialog_select_all)
                setOnClickListener {
                    selectedAll = !selectedAll
                    rows.forEach {
                        if (!it.isHeader() && !it.isHint())
                            it.isSelected = selectedAll
                    }
                    text = context.getString(
                        if (selectedAll) R.string.dialog_clear_all else R.string.dialog_select_all
                    )
                    buttons.refreshButtonWeights()
                    adapter.notifyItemRangeChanged(0, rows.size)
                }
            } else {
                visibility = View.GONE
            }
        }
        buttons.rightButton.apply {
            if (request.mode == NHMenuSelectMode.ANY) {
                visibility = View.VISIBLE
                text = context.getString(R.string.dialog_confirm)
                setOnClickListener {
                    finish {
                        request.select(
                            rows.filter { it.isSelected && !it.isHeader() && !it.isHint() }
                                .flatMap { listOf(it.identifier, it.selectedCount) }
                                .toLongArray()
                        )
                    }
                }
            } else {
                visibility = View.GONE
            }
        }
        buttons.refreshButtonWeights()
        dialogs.show(TAG_MENU, view, NHEmbeddedDialog.Options(outsideTouchable = false))
    }

    private fun showItemActions(
        context: Context,
        nh: NetHack,
        menuItem: NHMenuRow,
        position: Int,
        adapter: NHMenuAdapter,
        mode: NHMenuSelectMode
    ) {
        val actions = mutableListOf<MenuAction>()
        val enabledActions = nh.prefs.menuActions

        if (menuItem.count > 1) {
            actions += MenuAction(context.getString(R.string.menu_long_press_amount)) {
                showAmountPickerDialog(context, nh, menuItem, position, adapter, mode)
            }
        }

        val lookup = if (nh.prefs.itemInfo)
            GameData.lookupItemsForTitle(menuItem.title.value)
        else
            null
        if (lookup != null && MenuActionKey.ITEM.key in enabledActions) {
            if (lookup.specific.isNotEmpty()) {
                actions += MenuAction(context.getString(R.string.menu_long_press_info)) {
                    showItemGroup(lookup.specific)
                }
            }
            if (lookup.category.isNotEmpty()) {
                actions += MenuAction(
                    context.getString(R.string.menu_long_press_category, lookup.type)
                ) {
                    showItemGroup(lookup.category)
                }
            }
        }

        if (nh.prefs.priceId && MenuActionKey.PRICE.key in enabledActions) {
            MenuLink.priceQuotes(context, menuItem.priceQuote).forEach { quote ->
                actions += MenuAction(priceActionLabel(context, quote)) {
                    priceIDialog?.showFromQuote(menuItem, quote)
                }
            }
        }

        if (actions.isEmpty())
            return
        if (actions.size == 1) {
            actions.first().action()
            return
        }

        lateinit var dialog: NHDialog
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        actions.forEach { action ->
            val out = TypedValue()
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
        val amount = CoreText.priceAmount(quote)
        return when (CoreText.priceKind(quote)) {
            CoreText.PriceKind.BUY ->
                context.getString(R.string.menu_long_press_price_buy, amount)
            CoreText.PriceKind.SELL ->
                context.getString(R.string.menu_long_press_price_sell, amount)
            null -> context.getString(R.string.menu_long_press_price, quote)
        }
    }

    private fun showItemGroup(items: List<com.yywspace.anethack.gamedata.Item>) {
        if (items.size == 1)
            itemDialog?.showItem(items.first().name, items.first().itemClass)
        else
            itemDialog?.showItems(items)
    }

    private fun showAmountPickerDialog(
        context: Context,
        nh: NetHack,
        parentItem: NHMenuRow,
        parentPosition: Int,
        parentAdapter: NHMenuAdapter,
        mode: NHMenuSelectMode
    ) {
        if (parentItem.count <= 1) return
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
        val title = context.resources.getString(R.string.item_amount_select, parentItem.title.toString())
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
                    if (mode == NHMenuSelectMode.ANY)
                        parentItem.isSelected = true
                    parentAdapter.notifyItemChanged(parentPosition)
                }
            ),
            immersive = nh.prefs.immersiveMode
        )
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(false)
        dialog.show()
    }

    private data class MenuAction(val title: String, val action: () -> Unit)
}
