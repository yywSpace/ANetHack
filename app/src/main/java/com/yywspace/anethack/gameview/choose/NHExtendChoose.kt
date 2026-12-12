package com.yywspace.anethack.gameview.choose

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.widget.SearchView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yywspace.anethack.NetHack
import com.yywspace.anethack.R
import com.yywspace.anethack.command.NHExtendCommand
import com.yywspace.anethack.gameview.dialog.NHDialogButton
import com.yywspace.anethack.gameview.dialog.NHDialogButtons
import com.yywspace.anethack.gameview.dialog.NHEmbeddedDialog


class NHExtendChoose(
    val nh: NetHack,
    private val dialogs: NHEmbeddedDialog
) {
    private companion object {
        const val TAG_EXT_CMD = "ext_cmd"
    }

    private lateinit var extCmdList: Array<String>
    private var commandList: MutableList<NHExtCmd> = mutableListOf()
    private fun showExtCmdDialog(commandList: MutableList<NHExtCmd>) {
        dialogs.show(TAG_EXT_CMD) { context ->
            val adapter = NHExtCmdAdapter(commandList).apply {
                onItemClick = { _, _, item ->
                    finishExtCmdChoose(item.idx)
                    dialogs.dismiss(TAG_EXT_CMD)
                }
            }
            View.inflate(context, R.layout.dialog_extend_command, null).apply {
                findViewById<TextView>(R.id.ext_cmd_title).text =
                    context.getString(R.string.ext_cmd_select)
                findViewById<RecyclerView>(R.id.ext_cmd_list).apply {
                    layoutManager = LinearLayoutManager(context)
                    this.adapter = adapter
                }
                findViewById<SearchView>(R.id.ext_cmd_search).apply {
                    setOnClickListener {
                        isIconified = false
                    }
                    setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                        override fun onQueryTextChange(queryText: String?): Boolean {
                            adapter.filter(queryText ?: "")
                            return true
                        }

                        override fun onQueryTextSubmit(queryText: String?): Boolean {
                            adapter.filter(queryText ?: "")
                            return true
                        }
                    })
                }
                findViewById<NHDialogButtons>(R.id.ext_cmd_buttons).setButtons(
                    left = NHDialogButton(
                        text = context.getString(R.string.dialog_cancel)
                    ),
                    onButtonClick = {
                        finishExtCmdChoose(-1)
                        dialogs.dismiss(TAG_EXT_CMD)
                    }
                )
            }
        }
    }

    /** 显示扩展命令选择 */
    fun show(extCmdList: Array<String>) {
        this.extCmdList = extCmdList
        commandList.clear()
        for (i in extCmdList.indices step 2) {
            if (extCmdList[i].isEmpty()
                || extCmdList[i + 1].isEmpty()
                || extCmdList[i] == "#")
                continue
            commandList.add(NHExtCmd(i / 2, extCmdList[i], extCmdList[i + 1]))
        }
        showExtCmdDialog(commandList)
    }

    private fun finishExtCmdChoose(idx:Int) {
        nh.command.sendCommand(NHExtendCommand(idx))
    }

    private class NHExtCmdAdapter(val commandList: List<NHExtCmd>): RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        var onItemClick:((view: View, index:Int, item: NHExtCmd)->Unit)? = null
        var filteredCmdList: MutableList<NHExtCmd> = commandList.toMutableList()
        class ExtCmdViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val itemCommandDesc : TextView = view.findViewById(R.id.item_command_desc)
            val itemCommand : TextView = view.findViewById(R.id.item_command)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.dialog_extend_command_item, parent, false)
                return ExtCmdViewHolder(view)
        }

        @SuppressLint("NotifyDataSetChanged")
        fun filter(keyword: String) {
            if (keyword.isEmpty()) {
                filteredCmdList = commandList.toMutableList()
            } else {
                val titleMatches = commandList.filter {
                    it.name.contains(keyword, ignoreCase = true)
                }
                val descMatches = commandList.filter {
                    !it.name.contains(keyword, ignoreCase = true) &&
                        it.desc.contains(keyword, ignoreCase = true)
                }
                filteredCmdList = (titleMatches + descMatches).toMutableList()
            }
            notifyDataSetChanged()
        }

        override fun getItemCount(): Int {
            return filteredCmdList.size
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val cmd = filteredCmdList[position]
            (holder as ExtCmdViewHolder).apply {
                itemCommand.text = cmd.name
                itemCommandDesc.text = cmd.desc
                itemView.setOnClickListener {
                    onItemClick?.invoke(it,position, cmd)
                }
            }
        }
    }
}