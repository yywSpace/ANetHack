package com.yywspace.anethack.gamedata

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import androidx.core.content.ContextCompat.getSystemService
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import com.yywspace.anethack.NetHack
import com.yywspace.anethack.R
import com.yywspace.anethack.databinding.DialogPriceIdentifyBinding
import com.yywspace.anethack.gameview.menu.NHMenuRow
import com.yywspace.anethack.gameview.dialog.NHDialog
import com.yywspace.anethack.gameview.dialog.NHDialogButton

class NHPriceIDialog(
    val context: Context,
    val nh: NetHack,
    private val itemDialog: NHItemDialog?
) {

    private lateinit var typeAdapter: ArrayAdapter<String>
    private lateinit var surchargeAdapter: ArrayAdapter<String>
    private lateinit var idModeAdapter: ArrayAdapter<String>

    private var pending: PricePrefill? = null

    private val objListAdapter = NHPriceObjListAdapter()
    private lateinit var binding: DialogPriceIdentifyBinding
    private val priceID = NHPriceID(context)
    private var isShowing = false

    init {
        initAdapter()
        initView()
    }

    private fun initAdapter() {
        val types = priceID.getObjTypes()
        typeAdapter = ArrayAdapter(
            context,
            android.R.layout.simple_list_item_1,
            types
        )
        surchargeAdapter = ArrayAdapter(
            context,
            android.R.layout.simple_list_item_1,
            Surcharge.entries.map { context.getString(it.labelRes) }
        )
        idModeAdapter = ArrayAdapter(
            context,
            android.R.layout.simple_list_item_1,
            PriceMode.entries.map { context.getString(it.labelRes) }
        )
        objListAdapter.onItemClick = { item ->
            itemDialog?.showItem(item.name, item.itemClass)
        }
    }

    @Suppress("UsePropertyAccessSyntax")
    private fun initView() {
        val view = View.inflate(context, R.layout.dialog_price_identify, null)
        binding = DialogPriceIdentifyBinding.bind(view)

        binding.objTypeInput.setAdapter(typeAdapter)
        binding.objSurchargeInput.setAdapter(surchargeAdapter)
        binding.objIdModInput.setAdapter(idModeAdapter)

        binding.objTypeInput.setText(typeAdapter.getItem(0), false)
        binding.objSurchargeInput.setText(context.getString(Surcharge.NONE.labelRes), false)
        binding.objIdModInput.setText(context.getString(PriceMode.BASE.labelRes), false)

        binding.priceSubmitBtn.setOnClickListener {
            hideSoftKeyboard()
            binding.objFilterPanel.clearFocus()
            queryObjList()
        }
        binding.objList.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = objListAdapter
            addItemDecoration(DividerItemDecoration(context, DividerItemDecoration.VERTICAL))
        }
    }

    private fun surchargeOf(value: String?): Surcharge? =
        Surcharge.entries.firstOrNull {
            context.getString(it.labelRes).equals(value, ignoreCase = true)
        }

    /** 兼容价格段的本地化文字、界面标签和内部解析键。 */
    private fun modeOf(value: String?): PriceMode? =
        PriceMode.entries.firstOrNull {
            it.quoteKey == value ||
                context.getString(it.labelRes).equals(value, ignoreCase = true)
        }

    private fun hideSoftKeyboard() {
        val imm = getSystemService(context, InputMethodManager::class.java) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.root.windowToken, 0)
    }

    private fun queryObjList() {
        val price = binding.objPriceInput.text?.toString().orEmpty()
        val query = PriceQuery(
            type = binding.objTypeInput.text?.toString().orEmpty(),
            mode = modeOf(binding.objIdModInput.text?.toString()) ?: PriceMode.BASE,
            surcharge = surchargeOf(binding.objSurchargeInput.text?.toString()) ?: Surcharge.NONE,
            price = price,
            charisma = binding.roleCharismaInput.text?.toString()?.toIntOrNull() ?: 0
        )
        objListAdapter.submitList(priceID.search(query))
    }

    /** 从菜单价格段打开：价格和方向来自 quote，类型来自菜单标题。 */
    fun showFromQuote(menuItem: NHMenuRow, quote: String) {
        if (!nh.prefs.priceId)
            return
        val mode = when (CoreText.priceKind(quote)) {
            CoreText.PriceKind.BUY -> PriceMode.BUY
            CoreText.PriceKind.SELL -> PriceMode.SELL
            null -> null
        }
        pending = PricePrefill(
            type = priceID.parseObjType(menuItem.title.value),
            mode = mode,
            price = CoreText.priceAmount(quote).ifEmpty { null }
        )
        showPriceIDialog()
    }

    fun showFromMessages() {
        val messageList = nh.session.messages.recentMessages(5)
        for ((text) in messageList) {
            val info = priceID.tradeInfoOf(text) ?: continue
            pending = PricePrefill(
                type = info.itemType,
                mode = modeOf(info.mode),
                price = info.price
            )
            break
        }
        showPriceIDialog()
    }

    private fun showPriceIDialog() {
        if (isShowing)
            return
        isShowing = true

        pending?.let { prefill ->
            prefill.type?.takeIf { it.isNotBlank() }?.let {
                binding.objTypeInput.setText(it, false)
            }
            prefill.mode?.let {
                binding.objIdModInput.setText(context.getString(it.labelRes), false)
            }
            prefill.price?.let {
                binding.objPriceInput.setText(it)
            }
        }
        pending = null

        binding.root.apply {
            if (parent != null)
                (parent as ViewGroup).removeView(this)
        }

        binding.roleCharismaInput.setText(nh.session.status.charisma.realText)

        val dialog = NHDialog(
            context = context,
            title = context.getString(R.string.pride_id_title),
            content = binding.root,
            rightButton = NHDialogButton(
                text = context.getString(R.string.dialog_confirm),
                onClick = { objListAdapter.submitList(emptyList()) }
            ),
            immersive = nh.prefs.immersiveMode
        )
        dialog.setOnDismissListener { isShowing = false }
        queryObjList()
        dialog.show()
    }
}
