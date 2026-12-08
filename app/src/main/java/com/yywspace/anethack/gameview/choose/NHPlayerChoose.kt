package com.yywspace.anethack.gameview.choose

import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.yywspace.anethack.NetHack
import com.yywspace.anethack.gameview.dialog.NHDialogButtons
import com.yywspace.anethack.R
import com.yywspace.anethack.command.NHPlayerChooseCommand
import com.yywspace.anethack.entity.NHPlayer
import com.yywspace.anethack.gameview.dialog.NHEmbeddedDialog
import com.yywspace.anethack.log.AppLog


class NHPlayerChoose(val nh: NetHack) {
    private var nameSize = 0
    lateinit var saves: Array<String>
    var players: MutableList<NHPlayer> = mutableListOf()

    fun askName(nameSize: Int, saves: Array<String>) {
        this.nameSize = nameSize
        this.saves = saves
        saves.distinct().forEach {
            // 名字后面跟的是存档里记录的 playmode（'\t' 分隔，见 and_askname()）
            val name = it.substringBefore('\t')
            val playMod = when (it.substringAfter('\t', "").firstOrNull()) {
                'D' -> PLAY_MOD_WIZARD
                'X' -> PLAY_MOD_DISCOVER
                else -> PLAY_MOD_NORMAL
            }
            if(name.startsWith("$PLAY_MOD_WIZARD-")) {
                players.add(0, NHPlayer(name, playMod))
            }else {
                players.add(NHPlayer(name, playMod))
            }
        }
        if (players.isEmpty())
            showNewPlayer()
        else
            showPlayerList(players)
    }

    fun waitForPlayerChoose():Array<String> {
        val cmd = nh.command.waitForAnyCommand<NHPlayerChooseCommand>()
        AppLog.d("NHPlayerChoose", "player=${cmd.player}")
        return cmd.toInfoArray()
    }

    private fun finishPlayerChoose(player:NHPlayer) {
        nh.command.sendCommand(NHPlayerChooseCommand(player))
    }


    private fun showPlayerList(players: List<NHPlayer>) {
        nh.runOnUi { _, context ->
            nh.dialogs.show(
                TAG_PLAYER_LIST,
                createPlayerListView(context, players),
                NHEmbeddedDialog.Options(outsideTouchable = true, dim = false)
            )
        }
    }

    private fun createPlayerListView(context: android.content.Context, players: List<NHPlayer>): View =
        View.inflate(context, R.layout.dialog_player_choose, null).apply {
            findViewById<RecyclerView>(R.id.player_choose_list).apply {
                layoutManager = LinearLayoutManager(context)
                adapter = NHPlayerChooseAdapter(players).apply {
                    onPlayerAddClick = {
                        showNewPlayer()
                    }
                }
            }
            findViewById<NHDialogButtons>(R.id.player_choose_buttons).apply {
                visibility = View.VISIBLE
                leftButton.apply {
                    visibility = View.VISIBLE
                    text = context.getString(R.string.dialog_cancel)
                    setOnClickListener {
                        // 交给游戏线程退出，避免 UI 线程直接 nh_terminate
                        nh.dialogs.dismiss(TAG_PLAYER_LIST)
                        nh.command.sendCommand(NHPlayerChooseCommand(NHPlayer("", "")))
                    }
                }
                rightButton.apply {
                    visibility = View.VISIBLE
                    text = context.getString(R.string.dialog_confirm)
                    setOnClickListener {
                        val first = players.firstOrNull { item -> item.isSelected }
                            ?: return@setOnClickListener
                        nh.dialogs.dismiss(TAG_PLAYER_LIST)
                        finishPlayerChoose(first)
                    }
                }
            }
        }

    /** 明暗主题切换：由本类按当前状态重建 */
    fun onThemeChanged() {
        if (!nh.dialogs.isShowing(TAG_PLAYER_LIST) &&
            !nh.dialogs.isShowing(TAG_NAME_INPUT))
            return
        nh.dialogs.dismiss(TAG_PLAYER_LIST)
        nh.dialogs.dismiss(TAG_NAME_INPUT)
        if (players.isEmpty())
            showNewPlayer()
        else
            showPlayerList(players)
    }

    private fun showNewPlayer() {
        nh.runOnUi { _, context ->
            val view = createNameInputView(
                context,
                onConfirm = { player ->
                    nh.dialogs.dismiss(TAG_NAME_INPUT)
                    nh.dialogs.dismiss(TAG_PLAYER_LIST)
                    finishPlayerChoose(player)
                },
                onCancel = {
                    if (players.isEmpty())
                        nh.command.sendCommand(NHPlayerChooseCommand(NHPlayer("", "")))
                    else
                        showPlayerList(players)
                    nh.dialogs.dismiss(TAG_NAME_INPUT)
                }
            )
            nh.dialogs.show(
                TAG_NAME_INPUT, view, NHEmbeddedDialog.Options(outsideTouchable = true, dim = false)
            )
        }
    }

    private fun createNameInputView(
        context: android.content.Context,
        onConfirm: (NHPlayer) -> Unit,
        onCancel: () -> Unit
    ): View {
        val view = View.inflate(context, R.layout.dialog_player_choose_input, null)
        val input = view.findViewById<EditText>(R.id.player_input)
        // 首字符是数字时替换成 '_'，避免存档名里 UID 和名字粘连。
        input.filters = arrayOf(InputFilter { source, start, end, _, dstart, _ ->
            buildString {
                for (i in start until end) {
                    val c = source[i]
                    val position = dstart + (i - start)
                    append(if (position == 0 && c.isDigit()) '_' else c)
                }
            }
        })
        val playModG = view.findViewById<RadioGroup>(R.id.play_mod_radio_group)

        playModG.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId == R.id.play_mod_wizard) {
                // wizard 模式默认填入 wizard，但仍允许用户修改
                input.setText(PLAY_MOD_WIZARD)
            } else if (input.text.toString() == PLAY_MOD_WIZARD) {
                input.setText("")
            }
        }

        val inputButtons = view.findViewById<NHDialogButtons>(R.id.player_input_buttons).apply {
            visibility = View.VISIBLE
        }
        inputButtons.rightButton.apply {
            visibility = View.VISIBLE
            text = context.getString(R.string.dialog_confirm)
            setOnClickListener {
                val playMod = when (playModG.checkedRadioButtonId) {
                R.id.play_mod_normal -> PLAY_MOD_NORMAL
                R.id.play_mod_discover -> PLAY_MOD_DISCOVER
                R.id.play_mod_wizard -> PLAY_MOD_WIZARD
                else -> PLAY_MOD_NORMAL
            }
            val player = input.text.toString()
            if (player.isEmpty())
                return@setOnClickListener
            if (player.length >= nameSize) {
                Toast.makeText(
                    context,
                    context.getString(R.string.player_name_too_long, player),
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
                onConfirm(NHPlayer(player, playMod))
            }
        }
        inputButtons.leftButton.apply {
            visibility = View.VISIBLE
            text = context.getString(R.string.dialog_cancel)
            setOnClickListener { onCancel() }
        }
        return view
    }

    private class NHPlayerChooseAdapter(val players:List<NHPlayer>): RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        var onItemClick:((view: View, index:Int, item:NHPlayer)->Unit)? = null
        var onPlayerAddClick:((view: View)->Unit)? = null

        class PlayerViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val itemPlayer : TextView = view.findViewById(R.id.item_player)
            val itemPlayMod : TextView = view.findViewById(R.id.item_play_mod)
            val itemCheckbox : CheckBox = view.findViewById(R.id.item_checkbox)
        }

        class PlayerAddViewHolder(view: View) : RecyclerView.ViewHolder(view)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {

            return if(viewType == ITEM_PLAYER) {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.dialog_player_choose_item, parent, false)
                PlayerViewHolder(view)
            }else {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.dialog_player_choose_item_add, parent, false)
                PlayerAddViewHolder(view)
            }
        }

        override fun getItemViewType(position: Int): Int {
            return if(position == players.size)
                ITEM_ADD
            else
                ITEM_PLAYER
        }

        override fun getItemCount(): Int {
            return players.size + 1
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {

            when(getItemViewType(position)) {
                ITEM_PLAYER -> {
                    val player = players[position]
                    (holder as PlayerViewHolder).apply {
                        itemPlayer.text = player.player
                        itemPlayMod.text = when (player.playMod) {
                            PLAY_MOD_WIZARD -> itemPlayMod.context.getString(R.string.play_mod_wizard)
                            PLAY_MOD_DISCOVER -> itemPlayMod.context.getString(R.string.play_mod_discover)
                            else -> itemPlayMod.context.getString(R.string.play_mod_normal)
                        }
                        itemCheckbox.isChecked = player.isSelected
                        itemView.setOnClickListener {
                            for((i, p) in players.withIndex()) {
                                if (p.isSelected) {
                                    p.isSelected = false
                                    notifyItemChanged(i)
                                    break
                                }
                            }
                            itemCheckbox.isChecked = true
                            player.isSelected = true
                            onItemClick?.invoke(it, position, player)
                        }
                    }
                }
                ITEM_ADD -> {
                    (holder as PlayerAddViewHolder).apply {
                        itemView.setOnClickListener {
                            onPlayerAddClick?.invoke(it)
                        }
                    }

                }
            }

        }
        companion object {
            const val ITEM_ADD = 0
            const val ITEM_PLAYER = 1
        }
    }

    companion object {
        private const val TAG_PLAYER_LIST = "player_list"
        private const val TAG_NAME_INPUT = "name_input"

        const val PLAY_MOD_WIZARD = "wizard"
        const val PLAY_MOD_DISCOVER = "discover"
        const val PLAY_MOD_NORMAL = "normal"
    }

}