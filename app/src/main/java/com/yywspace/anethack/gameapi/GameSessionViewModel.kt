package com.yywspace.anethack.gameapi

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import com.yywspace.anethack.NetHack
import java.io.File

/**
 * 跨 Activity 重建保留游戏会话和 native 游戏线程。
 *
 * UI 仍然由当前 Activity 创建和绑定，重建时重新绑定。
 */
class GameSessionViewModel(application: Application) : AndroidViewModel(application) {
    val session = NHSession()
    val game = NetHack(
        Handler(Looper.getMainLooper()),
        application,
        File(application.filesDir, "nethackdir").path,
        session
    )
}
