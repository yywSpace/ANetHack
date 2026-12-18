package com.yywspace.anethack

import android.content.Context
import android.os.Handler
import android.widget.Toast
import com.yywspace.anethack.command.NHCommandController
import com.yywspace.anethack.command.NHExtendCommand
import com.yywspace.anethack.command.NHKeyCommand
import com.yywspace.anethack.command.NHLineCommand
import com.yywspace.anethack.command.NHPlayerChooseCommand
import com.yywspace.anethack.command.NHPosCommand
import com.yywspace.anethack.gameapi.NHInteraction
import com.yywspace.anethack.gameapi.NHSession
import com.yywspace.anethack.gameapi.NHWindowType
import com.yywspace.anethack.gameapi.map.NHMapStore
import com.yywspace.anethack.gameapi.menu.NHMenuEntry
import com.yywspace.anethack.gameapi.menu.NHMenuSelectMode
import com.yywspace.anethack.gamedata.CoreText
import com.yywspace.anethack.gameview.menu.NHMenuCommandResolver
import com.yywspace.anethack.gameview.menu.toRow
import com.yywspace.anethack.log.AppLog
import com.yywspace.anethack.sound.NHSound


// 大量方法是被 native 层（JNI）回调的，Kotlin 侧看不到调用点
@Suppress("unused")
class NetHack(
    val handler: Handler, val context: Context,
    private val netHackDir: String, val session: NHSession) {
    private var sound: NHSound = NHSound(this)
    private var nextWinId = 0

    val tileSet = NHTileSet(this)
    val command = NHCommandController()
    val prefs by lazy { SharedPreferencesUtils(context) }

    /** 当前地图世界状态；没有地图窗口时返回 null。 */
    val mapStore: NHMapStore?
        get() = session.windows.mapWindow?.store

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
                session.finish()
                AppLog.i(TAG, "killing app process after native exit")
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }, "NetHackMain")
        gameThread = thread
        thread.start()
    }
    private external fun runNetHack(path: String): Int

    private fun createWindow(type: Int): Int {
        val winType = NHWindowType.fromInt(type)
        val wid = nextWinId++
        if (winType != NHWindowType.NHW_PERMINVENT)
            session.windows.create(wid, winType)
        return wid
    }
    private fun displayWindow(wid: Int, blocking: Boolean) {
        session.windows.display(wid, blocking)
    }

    private fun clearWindow(wid: Int) {
        session.windows.clear(wid)
    }

    private fun destroyWindow(wid: Int) {
        session.windows.destroy(wid)
    }
    fun curs(wid:Int, x:Int, y:Int) {
        session.windows.mapWindow(wid)?.setCursor(x, y)
    }

    fun clipAround(cx:Int, cy:Int, ux:Int, uy:Int) {
        session.windows.mapWindow?.setPlayer(ux, uy)
    }
    fun putString(wid: Int, attr: Int, msg: String, color: Int) {
        try {
            session.windows.appendLine(
                wid, msg, attr, color,
                command.lastConsumedCommand
            )
        }catch (e:Exception) {
            handler.post {
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun updateStatus(data: IntArray, texts: Array<String>) {
        session.windows.statusWindow?.update(data, texts)
    }

    private fun printTile(wid: Int, x: Int, y: Int, tile: Int, ch: Int, col: Int, special: Int) {
        session.windows.mapWindow(wid)?.putTile(
            x, y, tile, ch, col, special
        )
    }
    private fun rawPrint(attr: Int, msg: String) {
        AppLog.w(TAG, "raw print: $msg")
        session.messages.appendSystemMessage(attr, msg)
    }

    fun getMessageHistory(idx:Int):String? {
        return session.messages.messageAt(idx)
    }

    fun putMessageHistory(msg:String, restoring:Boolean) {
        if (restoring)
            session.messages.restoreMessage(msg)
    }

    fun askName(nameSize: Int, saves: Array<String>):Array<String> {
        AppLog.d(TAG, "askName(nameSize:$nameSize, saves:${saves.contentToString()})")
        val interaction = NHInteraction.PlayerChoose(nameSize, saves.toList())
        val cmd = session.interactions.withInteraction(interaction) {
            command.waitForAnyCommand<NHPlayerChooseCommand>()
        }
        val result = cmd.toInfoArray()
        return if (result.isEmpty() || result[0].isEmpty()) emptyArray() else result
    }
    fun showExtCmdMenu(extCmdList: Array<String>): Int {
        val queued = command.findAnyCommand<NHExtendCommand>()
        // 长按 Meta/Ctrl 发送的是裸 #，解析后的扩展命令没有名称。
        if (queued != null && queued.name.isNotEmpty()) {
            for (i in extCmdList.indices step 2) {
                if (i + 1 < extCmdList.size && queued.name == extCmdList[i])
                    return i / 2
            }
        }
        val interaction = NHInteraction.ExtCmd(extCmdList.toList())
        return session.interactions.withInteraction(interaction) {
            command.waitForAnyCommand<NHExtendCommand>().idx
        }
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
        session.windows.menuWindow(wid)?.start(behavior)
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
        preselected: Boolean,
        isObject: Boolean
    ) {
        // winid window,  const glyph_info * glyph, const union any * identifier, char accelerator, char groupacc, int attr, int clr, const char *str, unsigned int itemflags
        session.windows.menuWindow(window)?.add(
            NHMenuEntry(
                glyph, flags, identifier, accelerator, groupAcc,
                text, attr, clr, preselected, isObject
            )
        )
    }

    private fun endMenu(wid: Int, prompt: String) {
        AppLog.d(TAG, "endMenu(wid:$wid, title:$prompt)")
        session.windows.menuWindow(wid)?.end(prompt)
    }

    private fun selectMenu(wid: Int, how: Int): LongArray {
        val menuWindow = session.windows.menuWindow(wid) ?: return LongArray(0)
        val queued = command.findMenuCommand()
        if (queued != null) {
            val rows = menuWindow.menu.items.map { it.toRow() }
            NHMenuCommandResolver.resolve(
                this, rows, queued, NHMenuSelectMode.fromHow(how)
            )?.let {
                AppLog.d(TAG, "selectMenu(auto, wid:$wid, how:$how) -> ${it.joinToString()}")
                // 自动选择不会走 UI 的 select()，这里按旧逻辑结束这次菜单。
                menuWindow.clear()
                return it
            }
        }
        if (menuWindow.onMenuRequest != null) {
            val result = menuWindow.select(how)
            AppLog.d(TAG, "selectMenu(wid:$wid, how:$how) -> ${result.joinToString()}")
            return result
        }
        return LongArray(0)
    }

    fun ynFunction(question: String, choices: String, ynNumber:LongArray, def: Char):Char {
        if (CoreText.isDirectionQuestion(question)) {
            return command.waitForCommand()!!.key
        }
        command.findAnyCommand<NHKeyCommand>()?.let {
            return it.key
        }
        val interaction = NHInteraction.Question(
            question, choices, ynNumber.toList(), def, null, 0
        )
        return session.interactions.withInteraction(interaction) {
            command.waitForAnyCommand<com.yywspace.anethack.command.NHAnswerCommand>().key
        }
    }

    fun getLine(question: String, input: String, bufSize: Int):String {
        command.findAnyCommand<NHLineCommand>()?.let {
            return it.line
        }
        val interaction = NHInteraction.Question(
            question, "", emptyList(), ' ', input, bufSize
        )
        return session.interactions.withInteraction(interaction) {
            command.waitForAnyCommand<NHLineCommand>().line
        }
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

}
