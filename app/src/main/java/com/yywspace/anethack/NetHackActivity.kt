package com.yywspace.anethack

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.yywspace.anethack.command.NHCommandParser
import com.yywspace.anethack.command.NHKeyCommand
import com.yywspace.anethack.databinding.ActivityNethackBinding
import com.yywspace.anethack.entity.NHColor
import com.yywspace.anethack.gameapi.GameSessionViewModel
import com.yywspace.anethack.gameapi.menu.NHMenuWindow
import com.yywspace.anethack.gameapi.NHInteraction
import com.yywspace.anethack.gameapi.message.NHMessageWindow
import com.yywspace.anethack.gamedata.GameData
import com.yywspace.anethack.gamedata.NHItemDialog
import com.yywspace.anethack.gamedata.NHMonsterDialog
import com.yywspace.anethack.gamedata.NHPriceIDialog
import com.yywspace.anethack.gameview.NHTextDialog
import com.yywspace.anethack.gameview.choose.NHExtendChoose
import com.yywspace.anethack.gameview.choose.NHPlayerChoose
import com.yywspace.anethack.gameview.dialog.NHEmbeddedDialog
import com.yywspace.anethack.gameview.map.NHMapDialog
import com.yywspace.anethack.gameview.menu.NHMenuDialog
import com.yywspace.anethack.gameview.menu.NHSpellMenuDialog
import com.yywspace.anethack.gameview.message.NHMessageHistoryDialog
import com.yywspace.anethack.gameview.question.NHQuestion
import com.yywspace.anethack.keybord.KeyboardVibrate
import com.yywspace.anethack.setting.SettingsActivity
import com.yywspace.anethack.theme.AppTheme


class NetHackActivity : AppCompatActivity() {
    private val gameSession: GameSessionViewModel by viewModels()
    private lateinit var nethack:NetHack
    private lateinit var handler:Handler
    private lateinit var binding: ActivityNethackBinding
    private lateinit var priceIDialog: NHPriceIDialog
    private lateinit var monsterDialog: NHMonsterDialog
    private lateinit var itemDialog: NHItemDialog
    private lateinit var dialogs: NHEmbeddedDialog
    private var isKeyboardShow = false
    private lateinit var playerChoose: NHPlayerChoose
    private lateinit var question: NHQuestion
    private lateinit var extCmdChoose: NHExtendChoose
    private lateinit var menuDialog: NHMenuDialog

    override fun onCreate(savedInstanceState: Bundle?) {
        AppTheme.applyTheme(this)
        super.onCreate(savedInstanceState)
        binding = ActivityNethackBinding.inflate(layoutInflater)
        setContentView(binding.root)
        handler = Handler(Looper.getMainLooper())
        dialogs = NHEmbeddedDialog(binding.dialogContainer)
        nethack = gameSession.game
        playerChoose = NHPlayerChoose(nethack, dialogs)
        question = NHQuestion(nethack, dialogs)
        extCmdChoose = NHExtendChoose(nethack, dialogs)
        itemDialog = NHItemDialog(this, nethack)
        priceIDialog = NHPriceIDialog(this, nethack, itemDialog)
        monsterDialog = NHMonsterDialog(this, nethack)
        menuDialog = NHMenuDialog(priceIDialog, itemDialog)
        initWindowCallbacks()
        restoreSessionUi()
        AppTheme.applyGameBars(this, nethack.prefs.immersiveMode)
        // 后台预热资料（monsters.json 约 400KB），避免第一次弹窗/消息列表卡在主线程
        Thread { GameData.ensureLoaded(applicationContext) }.start()
        initKeyboard()
        initCommandInputs()
        initMapSafeArea()
        AssetStartupController(
            this,
            binding.assetLoadingStub
        ) {
            nethack.run()
        }.start()
        AppUpdateChecker.checkAutomatically(this)
    }

    /** 当前 Activity 的 UI Host、会话回调和窗口回调统一在这里初始化。 */
    private fun bindSessionCallbacks() {
        val interactionListener: (NHInteraction?) -> Unit = { interaction ->
            when (interaction) {
                is NHInteraction.PlayerChoose ->
                    playerChoose.askName(interaction.nameSize, interaction.saves.toTypedArray())
                is NHInteraction.Question ->
                    if (interaction.input != null)
                        question.showInput(
                            interaction.question, interaction.input, interaction.bufSize
                        )
                    else
                        question.showSelect(
                            interaction.question, interaction.choices,
                            interaction.ynNumber.toLongArray(), interaction.def
                        )
                is NHInteraction.ExtCmd ->
                    extCmdChoose.show(interaction.commands.toTypedArray())
                null -> Unit
            }
        }

        nethack.session.bindCallbacks(
            onInteraction = interactionListener,
            onMovementModeChanged = { mode ->
                binding.statusView.updateMovementMode(mode)
            },
            onFinished = {
                if (!isFinishing) finish()
            }
        )
    }

    private fun initWindowCallbacks() {
        initNHMessageWindow()
        initStatusWindow()
        initMenuWindow()
        initTextWindow()
        initMapWindow()
    }

    /** Activity 重建后统一恢复窗口绑定和当前 interaction。 */
    private fun restoreSessionUi() {
        replaySessionWindows()
        bindSessionCallbacks()
    }

    /** Activity 重建后，把仍然存在的窗口重新绑定到新的 View。 */
    private fun replaySessionWindows() {
        nethack.session.windows.mapWindow?.let { window ->
            binding.mapView.initMap(nethack, window.store)
            binding.minimapView.bind(window.store)
        }
        nethack.session.windows.statusWindow?.let { window ->
            binding.statusView.initStatus(window.store)
        }
        nethack.session.windows.messageWindow?.let { window ->
            binding.messageView.initMessage(
                window.store,
                NHColor.fromInt(nethack.prefs.messageNewColor)
            )
        }
        nethack.session.windows.menuWindows.forEach { bindMenuWindow(it) }
    }

    private fun bindMenuWindow(window: NHMenuWindow) {
        window.onMenuRequest = { request ->
            runOnUiThread {
                if (NHSpellMenuDialog.isSpellMenu(request.menu.title))
                    NHSpellMenuDialog.show(this, dialogs, request)
                else
                    menuDialog.show(nethack, this, dialogs, request)
            }
        }
    }

    private fun initMenuWindow() {
        nethack.session.windows.onMenuWindowCreated = { window ->
            bindMenuWindow(window)
        }

        nethack.session.windows.onMenuWindowDisplayed = { window, blocking ->
            if (window.menu.text.isNotEmpty()) {
                runOnUiThread {
                    NHTextDialog.show(
                        this,
                        dialogs,
                        NHTextDialog.buildContent(
                            window.menu.text.map { it.text },
                            nethack.prefs.textReflow
                        ),
                        blocking
                    ) { nethack.command.sendCommand(NHKeyCommand(27.toChar())) }
                }
            }
        }
    }

    private fun initTextWindow() {
        nethack.session.windows.onTextWindowDisplayed = { window, blocking ->
            runOnUiThread {
                NHTextDialog.show(
                    this,
                    dialogs,
                    NHTextDialog.buildContent(
                        window.snapshot().map { it.text },
                        nethack.prefs.textReflow
                    ),
                    blocking
                ) { nethack.command.sendCommand(NHKeyCommand(27.toChar())) }
            }
        }
    }

    private fun initMapWindow() {
        nethack.session.windows.onMapWindowCreated = { window ->
            runOnUiThread {
                binding.mapView.initMap(nethack, window.store)
                binding.minimapView.bind(window.store)
            }
        }
        nethack.session.windows.onMapWindowDisplayed = onDisplay@{ window, _ ->
            runOnUiThread {
                val frame = window.store.buildFrame() ?: return@runOnUiThread
                window.store.applyFrame(frame)
                binding.mapView.enqueueFrame(frame)
                binding.minimapView.refresh()
            }
        }
        nethack.session.windows.onMapWindowCleared = {
            runOnUiThread {
                binding.mapView.enqueueClear()
                binding.minimapView.refresh()
            }
        }
    }

    private fun initStatusWindow() {
        nethack.session.windows.onStatusWindowCreated = { window ->
            runOnUiThread {
                binding.statusView.initStatus(window.store)
            }
        }
    }

    private fun initNHMessageWindow() {
        nethack.session.windows.onMessageWindowCreated = { window ->
            runOnUiThread {
                binding.messageView.apply {
                    onMonsterClick = { match ->
                        if (match.monsters.size == 1)
                            monsterDialog.showMonster(match.monsters.first())
                        else
                            monsterDialog.showMonsters(match.monsters)
                    }
                    onItemClick = { match ->
                        if (match.items.size == 1)
                            itemDialog.showItem(
                                match.items.first().name,
                                match.items.first().itemClass
                            )
                        else
                            itemDialog.showItems(match.items)
                    }
                    onMessageLongClick = { showMessageHistory(window) }
                    initMessage(
                        window.store,
                        NHColor.fromInt(nethack.prefs.messageNewColor)
                    )
                }
                window.store.onMessage = {
                    binding.messageView.onNewMessage()
                }
            }
        }
        nethack.session.windows.onMessageWindowDisplayed = { _, blocking ->
            if (blocking) {
                runOnUiThread {
                    if (isFinishing) return@runOnUiThread
                    binding.messageView.expand()
                    // 自动触发的阻塞消息改用展开消息栏展示，并立即解除核心等待。
                    nethack.command.sendCommand(NHKeyCommand(27.toChar()))
                }
            }
        }
    }

    private fun showMessageHistory(window: NHMessageWindow) {
        if (isFinishing) return
        NHMessageHistoryDialog.show(
            this,
            window.store,
            nethack.prefs.immersiveMode,
            NHColor.fromInt(nethack.prefs.messageNewColor),
            onMonsterClick = { match ->
                if (match.monsters.size == 1)
                    monsterDialog.showMonster(match.monsters.first())
                else
                    monsterDialog.showMonsters(match.monsters)
            },
            onItemClick = { match ->
                if (match.items.size == 1)
                    itemDialog.showItem(
                        match.items.first().name,
                        match.items.first().itemClass
                    )
                else
                    itemDialog.showItems(match.items)
            },
            onDismiss = {
                nethack.command.sendCommand(NHKeyCommand(27.toChar()))
            }
        )
    }

    /** 地图固定铺满，顶部/底部覆盖层的高度决定镜头和指示符的安全区 */
    private fun initMapSafeArea() {
        binding.statusMessageBar.addOnLayoutChangeListener {
            _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (!binding.messageView.isExpanded &&
                bottom - top != oldBottom - oldTop
            ) {
                binding.mapView.setTopSafeInset(binding.statusMessageBar.height)
            }
            // 小地图在右上角，始终位于状态/消息栏下方
            binding.minimapView.translationY = binding.statusMessageBar.height.toFloat()
        }
        binding.bottomControls.addOnLayoutChangeListener {
            _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) {
                binding.mapView.setBottomSafeInset(binding.bottomControls.height)
            }
        }
        binding.minimapView.minimapEnabled = nethack.prefs.showMinimap
        binding.minimapView.setOnLongClickListener {
            showFullMapDialog()
            true
        }
        // 小地图拦截长按用于打开整图；普通点击则把屏幕坐标转成主地图本地坐标，再复用主地图的点击逻辑，实现“点击穿透”
        binding.minimapView.onTapThrough = { rawX, rawY ->
            val location = IntArray(2)
            binding.mapView.getLocationOnScreen(location)
            binding.mapView.tapAtScreen(
                rawX - location[0],
                rawY - location[1]
            )
        }
    }

    /** 长按小地图：按小地图相同的字符比例显示整张地图。 */
    private fun showFullMapDialog() {
        val store = nethack.mapStore ?: return
        NHMapDialog(
            context = this,
            store = store,
            immersive = nethack.prefs.immersiveMode
        ) { x, y ->
            binding.mapView.focusTile(x, y)
        }.show()
    }

    override fun onDestroy() {
        nethack.session.clearCallbacks()
        dialogs.clear()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        AppTheme.applyGameBars(this, nethack.prefs.immersiveMode)
        KeyboardVibrate.bind(this)
        KeyboardVibrate.enabled = nethack.prefs.keyboardVibrate
        binding.minimapView.minimapEnabled = nethack.prefs.showMinimap
        binding.minimapView.visibility =
            if (nethack.prefs.showMinimap) View.VISIBLE else View.GONE
        initCommandInputs()
        // 从设置返回：贴图/视口可能已变化，主动重绘一次
        binding.mapView.requestRedraw()
    }

    private fun initKeyboard() {
        binding.keyboardView.apply {
            onKeyPress = {
                if (nethack.isRunning && it.label.isNotEmpty())
                    processKeyPress(it.command)
            }
            onSpecialKeyLongPress = {
                when(it.label) {
                    // 长按空格：清除移动状态并把视角居中到角色
                    "Space" -> {
                        binding.mapView.resetMovementMode()
                        binding.mapView.centerPlayerInScreen()
                    }
                    "Meta", "Ctrl" ->
                        processKeyPress("#")
                }
            }
            visibility = View.GONE
        }


    }

    private fun processKeyPress(cmd:String) {
        if (cmd.isEmpty()) return
        when (cmd) {
            KEYBOARD_COMMAND -> cycleCommandPanel()
            CENTER_COMMAND -> {
                binding.mapView.centerPlayerInScreen()
            }
            SETTING_COMMAND -> {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
            PRICE_ID_COMMAND -> {
                priceIDialog.showFromMessages()
            }
            MONSTER_LOOKUP_COMMAND -> {
                monsterDialog.showMonsterList()
            }
            ITEM_LOOKUP_COMMAND -> {
                itemDialog.showItems()
            }
            else -> {
                if (cmd == ESC_COMMAND)
                    binding.mapView.resetMovementMode()
                if(nethack.isRunning) {
                    NHCommandParser.parseNHCommand(cmd).forEach {
                        nethack.command.sendCommand(it)
                    }
                }
            }
        }
    }

    /** 命令栏与命令面板初始化：回调一致，刷新入口也一致 */
    private fun initCommandInputs() {
        binding.commandBar.apply {
            onCommand = { processKeyPress(it) }
            refreshTheme()
        }
        binding.commandPad.apply {
            onCommand = { processKeyPress(it.command) }
            refreshTheme()
        }
        binding.commandBar.setSwitchIcon(isKeyboardIcon = !commandPadVisible)
    }

    /** 底部命令栏上的面板状态：命令面板是否由键盘切换而来 */
    private var commandPadVisible = true

    /**
     * 面板按钮：一个按钮在键盘与命令面板之间切换。
     *
     * 图标跟着"当前显示的是哪个面板"走：
     * - 什么都没展开 / 键盘展开 → 显示键盘图标；
     * - 命令面板展开 → 显示命令面板图标。
     */
    private fun cycleCommandPanel() {
        when {
            isKeyboardShow -> {
                // 键盘 → 命令面板
                isKeyboardShow = false
                binding.keyboardView.visibility = View.GONE
                binding.commandPad.visibility = View.VISIBLE
                commandPadVisible = true
            }
            commandPadVisible -> {
                // 命令面板 → 键盘
                commandPadVisible = false
                binding.commandPad.visibility = View.GONE
                isKeyboardShow = true
                binding.keyboardView.visibility = View.VISIBLE
            }
            else -> {
                // 都收起 → 先打开键盘
                isKeyboardShow = true
                binding.keyboardView.visibility = View.VISIBLE
            }
        }
        binding.commandBar.setSwitchIcon(isKeyboardIcon = !commandPadVisible)
    }

    companion object {
        /** 固定在命令栏右侧、不参与横向滚动的两个命令 */
        private const val KEYBOARD_COMMAND = "Keyboard"
        private const val SETTING_COMMAND = "Setting"
        /** 键盘/命令面板的 ESC，发送给核心前先清除 travel 意图 */
        private const val ESC_COMMAND = "27"
        /** 把地图视角移到角色身上 */
        private const val CENTER_COMMAND = "Center"
        /** 价格鉴定弹窗（从最近消息解析交易信息） */
        private const val PRICE_ID_COMMAND = "PriceID"
        /** 怪物信息弹窗 */
        private const val MONSTER_LOOKUP_COMMAND = "Monster"
        /** 物品资料弹窗 */
        private const val ITEM_LOOKUP_COMMAND = "Item"
    }

}
