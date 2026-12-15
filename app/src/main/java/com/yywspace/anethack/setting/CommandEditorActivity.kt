package com.yywspace.anethack.setting

import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.yywspace.anethack.R
import com.yywspace.anethack.databinding.ActivityCommandEditorBinding
import com.yywspace.anethack.keybord.CommandStore
import com.yywspace.anethack.theme.AppTheme

/** 底部命令栏编辑页：直接复用游戏内的 NHCommandBar。 */
class CommandEditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCommandEditorBinding
    private var updatingCategoryHeader = false

    /** 导出到用户选的文件 */
    private val createDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) exportTo(uri) }

    /** 从用户选的文件导入 */
    private val openDocument = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) importFrom(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppTheme.applyTheme(this)
        super.onCreate(savedInstanceState)
        binding = ActivityCommandEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)
        AppTheme.applyNormalSystemBars(this)

        setSupportActionBar(binding.editorToolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.commandBar.setEditing(true)
        binding.commandBar.refreshTheme()
        binding.commandPadEditor.onCategoryChanged = { title, commandCount, rowCount, enabled ->
            binding.categoryHeaderTitle.text = title
            binding.categoryHeaderStats.text = getString(
                R.string.command_editor_category_stats,
                commandCount,
                rowCount
            )
            updatingCategoryHeader = true
            binding.categoryEnabledSwitch.isChecked = enabled
            updatingCategoryHeader = false
        }
        binding.categoryEnabledSwitch.setOnCheckedChangeListener { _, checked ->
            if (!updatingCategoryHeader) {
                binding.commandPadEditor.setSelectedCategoryEnabled(checked)
            }
        }
        binding.renameCategoryButton.setOnClickListener {
            binding.commandPadEditor.renameSelectedCategory()
        }
        binding.deleteCategoryButton.setOnClickListener {
            binding.commandPadEditor.deleteSelectedCategory()
        }
        binding.commandPadEditor.setCategories(CommandStore.readCommandPad(this))
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.command_editor_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> {
                finish()
                return true
            }
            R.id.command_editor_import -> openDocument.launch(
                arrayOf("application/json", "text/plain", "*/*")
            )
            R.id.command_editor_export -> createDocument.launch("anh_commands.json")
            R.id.command_editor_reset_defaults -> confirmResetDefaults()
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    private fun toast(resId: Int) =
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()

    private fun confirmResetDefaults() {
        AlertDialog.Builder(this)
            .setTitle(R.string.command_editor_reset_defaults)
            .setMessage(R.string.command_editor_reset_defaults_message)
            .setNegativeButton(R.string.dialog_cancel, null)
            .setPositiveButton(R.string.dialog_confirm) { _, _ -> resetToDefaults() }
            .show()
    }

    private fun resetToDefaults() {
        CommandStore.writeBar(this, CommandStore.readDefaultBar(this))
        CommandStore.writeCommandPad(this, CommandStore.readDefaultCommandPad(this))
        binding.commandBar.reloadCommands()
        binding.commandPadEditor.reload()
        toast(R.string.command_editor_reset_done)
    }

    /** 导出当前命令栏和命令面板。 */
    private fun exportTo(uri: Uri) {
        runCatching {
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(
                    CommandStore.exportJson(
                        bar = CommandStore.readBar(this),
                        commandPad = CommandStore.readCommandPad(this)
                    ).toByteArray()
                )
            }
        }.onSuccess { toast(R.string.command_editor_exported) }
            .onFailure { toast(R.string.command_editor_export_failed) }
    }

    /** 导入并替换当前命令栏和命令面板。 */
    private fun importFrom(uri: Uri) {
        val text = runCatching {
            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        val config = text?.let { CommandStore.importJson(it) }
        if (config == null) {
            toast(R.string.command_editor_import_failed)
            return
        }
        val importedBar = config.bar.orEmpty()
        CommandStore.writeBar(this, importedBar)
        config.commandPad?.let { CommandStore.writeCommandPad(this, it) }
        binding.commandBar.reloadCommands()
        binding.commandPadEditor.reload()
        Toast.makeText(
            this,
            getString(
                R.string.command_editor_imported,
                importedBar.size,
                config.commandPad?.size ?: 0
            ),
            Toast.LENGTH_SHORT
        ).show()
    }
}
