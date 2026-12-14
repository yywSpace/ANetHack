package com.yywspace.anethack.keybord

import android.content.Context
import com.yywspace.anethack.AssetsUtils

/** 键盘布局的读取入口：标准布局和模板都来自 assets。 */
object KeyboardStore {
    private const val LETTER = "keyboard_letter.json"
    private const val UPPER_LETTER = "keyboard_upper_letter.json"
    private const val SYMBOL = "keyboard_symbol.json"
    private const val CTRL = "keyboard_ctrl.json"
    private const val META = "keyboard_meta.json"
    private const val TEMPLATE = "keyboard_view_template.json"

    // ---------------- 标准布局（assets） ----------------
    fun readLetter(context: Context): KeyboardLayout = readAssetLayout(context, LETTER)

    fun readUpperLetter(context: Context): KeyboardLayout = readAssetLayout(context, UPPER_LETTER)

    fun readSymbol(context: Context): KeyboardLayout = readAssetLayout(context, SYMBOL)

    fun readCtrl(context: Context): KeyboardLayout = readAssetLayout(context, CTRL)

    fun readMeta(context: Context): KeyboardLayout = readAssetLayout(context, META)

    /** 键盘网格模板：决定每一行有多少格、每个格占多少列 */
    fun readTemplate(context: Context): KeyboardLayout = readAssetLayout(context, TEMPLATE)

    private fun readAssetLayout(context: Context, fileName: String): KeyboardLayout =
        KeyboardLayout.fromJson(AssetsUtils.readText(context, "keyboard/$fileName").orEmpty())
}
