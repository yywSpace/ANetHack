package com.yywspace.anethack

import android.app.Activity
import android.os.Handler
import android.widget.Toast
import com.yywspace.anethack.command.NHCommandController
import com.yywspace.anethack.command.NHPosCommand
import com.yywspace.anethack.databinding.ActivityNethackBinding
import com.yywspace.anethack.entity.NHStatus
import com.yywspace.anethack.gameapi.NHWindowManager
import com.yywspace.anethack.window.NHWMessage
import com.yywspace.anethack.gamedata.NHItemDialog
import com.yywspace.anethack.gamedata.NHMonsterDialog
import com.yywspace.anethack.gamedata.NHPriceIDialog
import com.yywspace.anethack.gameview.map.NHMapWorld
import com.yywspace.anethack.log.AppLog
import com.yywspace.anethack.sound.NHSound
import com.yywspace.anethack.window.NHEmbeddedDialog
import com.yywspace.anethack.window.NHExtendChoose
import com.yywspace.anethack.window.NHPlayerChoose
import com.yywspace.anethack.window.NHQuestion
import com.yywspace.anethack.window.NHSpellMenu
import com.yywspace.anethack.window.NHWMap
import com.yywspace.anethack.window.NHWMenu
import com.yywspace.anethack.window.NHWStatus
import com.yywspace.anethack.window.NHWText
import com.yywspace.anethack.window.NHWindow
import com.yywspace.anethack.window.NHWindowType
import java.util.concurrent.CopyOnWriteArrayList


// 大量方法是被 native 层（JNI）回调的，Kotlin 侧看不到调用点
@Suppress("unused")
class NetHack(
    val handler: Handler, val context: Activity,
    val binding: ActivityNethackBinding, private val netHackDir:String) {
    private val windows = CopyOnWriteArrayList<NHWindow>()
    val gameWindows = NHWindowManager()
    private var question: NHQuestion = NHQuestion(this)
    private var sound: NHSound = NHSound(this)
    private var playerChoose: NHPlayerChoose = NHPlayerChoose(this)
    private var extCmdChoose: NHExtendChoose = NHExtendChoose(this)
    private var nextWinId = 0

    val tileSet = NHTileSet(this)
    val command = NHCommandController()
    /** 价格鉴定弹窗（NetHackActivity 初始化后设置），菜单点击价格引用时打开 */
    var priceIDialog: NHPriceIDialog? = null
    /** 怪物信息弹窗（NetHackActivity 初始化后设置），消息里点怪物名时打开 */
    var monsterDialog: NHMonsterDialog? = null
    /** 物品信息弹窗（NetHackActivity 初始化后设置） */
    var itemDialog: NHItemDialog? = null
    val prefs by lazy { SharedPreferencesUtils(context) }
    /** Activity 内嵌对话框统一入口 */
    val dialogs = NHEmbeddedDialog(binding.dialogContainer)

    /** 明暗主题切换，丢弃按旧配色创建并缓存的对话框 */
    fun onThemeChanged() {
        playerChoose.onThemeChanged()
        // 仍打开的菜单按新配色重建
        windows.forEach { (it as? NHWMenu)?.onThemeChanged() }
    }

    val status:NHStatus
        get() =
            if (hasWindow(NHWindowType.NHW_STATUS))
                getWStatus().status
            else NHStatus(context)
    /** 当前地图世界状态；没有地图窗口时返回 null。 */
    val mapWorld: NHMapWorld?
        get() = windows.filterIsInstance<NHWMap>().lastOrNull()?.world

    companion object {
        private const val TAG = "NetHack"

        init {
            // native 库只加载一次；失败要在启动阶段暴露，而不是等到线程里
            System.loadLibrary("NetHack")
        }
    }

    /** 主循环是否在运行 */
    val isRunning: Boolean
        get() = gameThread?.isAlive == true

    @Volatile
    private var gameThread: Thread? = null

    fun run() {
        // 线程不能重复 start；已经在跑就直接返回
        if (gameThread?.isAlive == true) return
        val thread = Thread({
            AppLog.i(TAG, "start native process")
            val status = try {
                runNetHack(netHackDir)
            } catch (t: Throwable) {
                AppLog.e(TAG, "native process failed", t)
                -1
            }
            AppLog.i(TAG, "native main returned, status=$status")
            handler.post {
                AppLog.i(TAG, "native main returned on main thread, status=$status")
                if (!context.isFinishing) context.finish()
                AppLog.i(TAG, "killing app process after native exit")
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }, "NetHackMain")
        gameThread = thread
        thread.start()
    }

    private external fun runNetHack(path: String): Int

    private fun createWindow(type: Int): Int {
        AppLog.d(TAG, "createWindow(type:$type)")
        val winType = NHWindowType.fromInt(type)
        val wid: Int = nextWinId++
        when (winType) {
            NHWindowType.NHW_MESSAGE ->
                gameWindows.create(wid, winType)
            NHWindowType.NHW_STATUS -> {
                windows.add(NHWStatus(wid,winType, this))
            }
            NHWindowType.NHW_MAP -> {
                windows.add(NHWMap(wid,winType, this))
            }
            NHWindowType.NHW_MENU -> {
                windows.add(NHWMenu(wid,winType, this))
            }
            NHWindowType.NHW_TEXT -> {
                windows.add(NHWText(wid,winType,this))
            }
            NHWindowType.NHW_PERMINVENT -> {
                // windows.add(NHWPermInvent(wid, NHWindowType.NHW_PERMINVENT))
            }
        }
        return wid
    }
    private fun isNHWMessage(wid: Int): Boolean =
        gameWindows.get(wid) is NHWMessage

    private fun displayWindow(wid: Int, blocking: Boolean) {
        if (isNHWMessage(wid)) {
            gameWindows.display(wid, blocking)
            return
        }
        getWindow(wid).displayWindow(blocking)
    }

    private fun clearWindow(wid: Int) {
        AppLog.d(TAG, "clearWindow(wid:$wid)")
        if (isNHWMessage(wid)) {
            gameWindows.clear(wid)
            return
        }
        getWindow(wid).clearWindow()
    }

    private fun destroyWindow(wid: Int) {
        AppLog.d(TAG, "destroyWindow(wid:$wid)")
        if (isNHWMessage(wid)) {
            gameWindows.destroy(wid)
            return
        }
        val window = getWindow(wid)
        window.destroyWindow()
        windows.remove(window)
    }
    fun curs(wid:Int, x:Int, y:Int) {
        if (isNHWMessage(wid))
            return
        getWindow(wid).curs(x, y)
    }

    fun clipAround(cx:Int, cy:Int, ux:Int, uy:Int) {
        getWMap().clipAround(cx, cy, ux, uy)
    }
    fun putString(wid: Int, attr: Int, msg: String, color: Int) {
        try {
            if (isNHWMessage(wid)) {
                gameWindows.appendLine(
                    wid, msg, attr, color,
                    command.lastConsumedCommand
                )
                return
            }
            getWindow(wid).putString(attr, msg, color)
        }catch (e:Exception) {
            runOnUi { _, context ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun updateStatus(data: IntArray, texts: Array<String>) {
        getWStatus().updateStatus(data, texts)
    }

    private fun printTile(wid: Int, x: Int, y: Int, tile: Int, ch: Int, col: Int, special: Int) {
        (getWindow(wid) as NHWMap).printTile(x, y, tile, ch, col, special)
    }
    private fun rawPrint(attr: Int, msg: String) {
        try {
            val window = gameWindows.messageWindow
                ?: throw RuntimeException("no message window found")
            window.appendSystemMessage(attr, msg)
        }catch (e:Exception) {
            runOnUi { _, context ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun getMessageHistory(idx:Int):String? {
        return gameWindows.messageWindow?.messageAt(idx)
    }

    fun putMessageHistory(msg:String, restoring:Boolean) {
        if (restoring)
            gameWindows.messageWindow?.restoreMessage(msg)
    }

    fun askName(nameSize: Int, saves: Array<String>):Array<String> {
        AppLog.d(TAG, "askName(nameSize:$nameSize, saves:${saves.contentToString()})")
        playerChoose.askName(nameSize, saves)
        val result = playerChoose.waitForPlayerChoose()
        return if (result.isEmpty() || result[0].isEmpty()) emptyArray() else result
    }
    fun showExtCmdMenu(extCmdList: Array<String>):Int {
        return extCmdChoose.waitForExtCmdChoose(extCmdList)
    }

    fun requireKeyCommand(timeoutMs: Int): Int {
        val cmd = command.waitForCommand(timeoutMs) ?: return -1
        return cmd.key.code
    }

    fun requirePosKeyCommand(event: IntArray, timeoutMs: Int): Int {
        val cmd = command.waitForCommand(timeoutMs) ?: return -1
        if (cmd is NHPosCommand) {
            event[0] = cmd.x
            event[1] = cmd.y
            event[2] = cmd.mod
        }
        return cmd.key.code
    }

    private fun startMenu(wid: Int, behavior:Long) {
        AppLog.d(TAG, "startMenu(wid:$wid, behavior:$behavior)")
        getWMenu(wid).startMenu(behavior)
    }

    private fun addMenu(
        window: Int,
        glyph: Int,
        flags: Int,
        identifier: Long,
        accelerator: Char,
        groupAcc: Char,
        attr: Int,
        clr:Int,
        text: String,
        preselected: Boolean
    ) {
        getWMenu(window).addMenu(glyph, flags, identifier, accelerator, groupAcc, attr, clr, text, preselected)
        // winid window,  const glyph_info * glyph, const union any * identifier, char accelerator, char groupacc, int attr, int clr, const char *str, unsigned int itemflags
    }

    private fun endMenu(wid: Int, prompt: String) {
        AppLog.d(TAG, "endMenu(wid:$wid, title:$prompt)")
        getWMenu(wid).endMenu(prompt)
    }

    private fun selectMenu(wid: Int, how: Int): LongArray {
        val nhMenu = getWMenu(wid)
        if (Regex(context.getString(R.string.menu_header_spells)).matches(nhMenu.title)) {
            return NHSpellMenu.select(this, nhMenu, how)
        }
        val result = nhMenu.selectMenu(how)
        AppLog.d(TAG, "selectMenu(wid:$wid, how:$how) -> ${result.joinToString()}")
        return result
    }

    fun ynFunction(question: String, choices: String, ynNumber:LongArray, def: Char):Char {
        if (question.startsWith(context.resources.getString(R.string.menu_header_direction))) {
            return command.waitForCommand()!!.key
        }
        return this.question.answerSelectQuestion(question, choices, ynNumber, def)
    }

    fun getLine(question: String, input: String, bufSize: Int):String {
        return this.question.answerInputQuestion(question, input, bufSize)
    }

    private fun delayOutput() {
        try {
            // let the map thread draw each step of a run, a beam or an
            // explosion before the game continues
            Thread.sleep(15)
        } catch (e: InterruptedException) {
            e.printStackTrace()
        }
    }
    fun initNHSound(){
        sound.initNHSound()
    }
    fun exitNHSound(reason:String){
        sound.exitNHSound(reason)
    }

    fun soundAchievement(ach1:Int, ach2:Int, repeat:Int) {
        sound.soundAchievement(ach1, NHSound.AchievementsS2.fromInt(ach2), repeat)
    }

    fun soundEffect(soundName:String, desc:String, seid:Int, volume:Int) {
        sound.soundEffect(soundName, desc, seid, volume)
    }

    fun heroPlayNotes(instrument:Int, notes:String, volume:Int) {
        sound.heroPlayNotes(NHSound.Instruments.fromInt(instrument), notes, volume)
    }

    fun playUserSound(filename:String, volume:Int, idx:Int) {
        sound.playUserSound(filename, volume, idx)
    }

    fun soundAmbience(ambienceId:Int, ambienceAction:Int, heroProximity:Int) {
        sound.soundAmbience(
            NHSound.Ambiences.fromInt(ambienceId),
            NHSound.AmbienceActions.fromInt(ambienceAction),
            heroProximity
        )
    }

    fun soundVerbal(text:String, gender:Int, tone:Int, vol:Int, moreInfo:Int) {
        sound.soundVerbal(text, gender, tone, vol, moreInfo)
    }

    private fun getWindow(wid:Int): NHWindow {
        for (window in windows)
            if(window.wid == wid)
                return window
        throw RuntimeException("no window found for wid: $wid")
    }

    private fun getWMenu(wid:Int): NHWMenu {
        val window = getWindow(wid)
        if(window is NHWMenu)
            return getWindow(wid) as NHWMenu
        throw RuntimeException("no menu found for wid: $wid")
    }

    private fun getWStatus(): NHWStatus {
        for (window in windows) {
            if(window is NHWStatus)
                return window
        }
        throw RuntimeException("no status window found")
    }

     private fun getWMap(): NHWMap {
        for (window in windows) {
            if(window is NHWMap)
                return window
        }
         throw RuntimeException("no map window found")
    }


    private fun hasWindow(type: NHWindowType):Boolean {
        for (window in windows) {
            if (window.type == type)
                return true
        }
        return false
    }
    fun runOnUi(runUi: ((binding:ActivityNethackBinding, context:Activity) -> Unit)) {
        handler.post {
            runUi.invoke(binding, context)
        }
    }
}
