package com.yywspace.anethack.gameview.map

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toDrawable
import com.google.android.material.chip.ChipGroup
import com.yywspace.anethack.NHTileSet
import com.yywspace.anethack.R
import com.yywspace.anethack.SharedPreferencesUtils
import com.yywspace.anethack.gameapi.map.NHMapStore
import com.yywspace.anethack.gameapi.map.NHMapTile
import com.yywspace.anethack.gameview.dialog.NHDialog
import com.yywspace.anethack.gameview.dialog.NHDialogButton
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 长按小地图后显示的整图弹窗。
 *
 * 按小地图相同的字符比例绘制整张地图；地图下方显示可配置的符号图例。
 * 点击图例会在整图内高亮并循环定位匹配格；点击某一格后关闭弹窗并回调坐标。
 */
class NHMapDialog(
    private val context: Context,
    private val store: NHMapStore,
    private val immersive: Boolean,
    private val onTileSelected: (Int, Int) -> Unit
) {
    private var mapView: NHMapMinimapView? = null
    private var mapScroll: HorizontalScrollView? = null
    private var legendEntries: List<LegendEntry> = emptyList()
    private var legendStatus: TextView? = null
    private var selectedLegend: LegendEntry? = null
    private var selectedLegendIndex = 0

    private data class LegendEntry(
        val symbol: Char,
        val label: String?,
        val matches: List<NHMapTile>,
        val isPlayer: Boolean = false,
        var chip: TextView? = null
    )

    fun show() {
        val map = NHMapMinimapView(context).apply {
            fullMap = true
            bind(store)
        }
        mapView = map
        val scroll = HorizontalScrollView(context).apply {
            isFillViewport = false
            setBackgroundColor(Color.BLACK)
            addView(map)
        }
        mapScroll = scroll

        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        page.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        val legendEntries = mutableListOf<LegendEntry>()
        playerLegendEntry()?.let { legendEntries.add(it) }
        legendEntries += parseLegendEntries(SharedPreferencesUtils(context).userMapLegendEntries)
            .mapNotNull { (symbol, label) ->
                val matches = visibleMatches(symbol)
                if (matches.isEmpty()) null
                else LegendEntry(symbol, label, matches)
            }
        if (legendEntries.isNotEmpty()) {
            this.legendEntries = legendEntries
            page.addView(
                buildLegend(),
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
        val content = ScrollView(context).apply {
            isFillViewport = false
            addView(page)
        }

        lateinit var dialog: NHDialog
        map.onTileClick = { x, y ->
            dialog.dismiss()
            onTileSelected(x, y)
        }
        dialog = NHDialog(
            context = context,
            content = content,
            title = context.getString(R.string.map_title),
            rightButton = NHDialogButton(context.getString(R.string.dialog_confirm)),
            immersive = immersive,
            // 地图使用更宽的内容区；窗口左右 16dp 外边距和其他弹窗保持一致。
            horizontalContentPadding = 0
        )
        dialog.show()
        dialog.window?.setBackgroundDrawable(Color.BLACK.toDrawable())
        // 打开后把玩家所在列滚到视口中央。
        centerOnTile(store.player.x, store.player.y, smooth = false)
    }

    private fun parseLegendEntries(value: String?): List<Pair<Char, String?>> {
        if (value.isNullOrBlank())
            return emptyList()
        val entries = linkedMapOf<Char, String?>()
        for (part in value.split(',', '，', '\n', ';', '；')) {
            val token = part.trim()
            if (token.isEmpty())
                continue
            val separator = token.indexOfFirst { it == ':' || it == '＝' || it == '=' || it == '：' }
            if (separator > 0) {
                val symbolPart = token.substring(0, separator).trim()
                if (symbolPart.length == 1) {
                    entries[symbolPart[0]] = token.substring(separator + 1).trim().ifEmpty { null }
                    continue
                }
            }
            token.asSequence().filterNot { it.isWhitespace() }.forEach { entries[it] = null }
        }
        return entries.map { it.key to it.value }
    }

    private fun visibleMatches(symbol: Char): List<NHMapTile> {
        val player = store.player
        return store.getTileList(symbol)
            .filter { it.glyph >= 0 && it.overlay and NHTileSet.MG_UNEXPL == 0 }
            .sortedWith(
                compareBy<NHMapTile> { abs(it.x - player.x) + abs(it.y - player.y) }
                    .thenBy { it.y }
                    .thenBy { it.x }
            )
    }

    private fun playerLegendEntry(): LegendEntry? {
        val player = store.player
        if (player.x !in 0 until store.width || player.y !in 0 until store.height)
            return null
        val tile = store.getTile(player.x, player.y)
        if (tile.glyph < 0 || tile.overlay and NHTileSet.MG_UNEXPL != 0)
            return null
        return LegendEntry(
            symbol = '@',
            label = context.getString(R.string.map_legend_you),
            matches = listOf(tile),
            isPlayer = true
        )
    }

    private fun buildLegend(): View {
        val secondaryColor = ContextCompat.getColor(context, R.color.app_text_secondary)
        val textColor = ContextCompat.getColor(context, R.color.app_text)
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(8), dp(2), dp(4))
        }
        header.addView(TextView(context).apply {
            text = context.getString(R.string.map_legend_title)
            setTextColor(secondaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        legendStatus = TextView(context).apply {
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        header.addView(legendStatus)

        val chips = ChipGroup(context).apply {
            isSingleLine = false
            chipSpacingHorizontal = dp(8)
            chipSpacingVertical = dp(8)
        }
        for (entry in legendEntries) {
            val chip = TextView(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTypeface(Typeface.DEFAULT_BOLD)
                setPadding(dp(11), dp(6), dp(11), dp(6))
                minHeight = dp(32)
            }.also { chip ->
                chip.setOnClickListener { selectLegend(entry) }
            }
            entry.chip = chip
            chips.addView(chip)
        }
        updateLegendChips()

        val legendHorizontalPadding =
            context.resources.getDimensionPixelSize(R.dimen.dialog_content_padding)
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(legendHorizontalPadding, 0, legendHorizontalPadding, 0)
            addView(
                header,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            addView(
                chips,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
    }

    private fun legendName(entry: LegendEntry): String =
        if (entry.isPlayer) entry.label ?: entry.symbol.toString()
        else entry.label?.let { "${entry.symbol} $it" } ?: entry.symbol.toString()

    private fun chipText(entry: LegendEntry, countText: String): String {
        val label = entry.label
        return if (label.isNullOrEmpty()) {
            "${entry.symbol}  $countText"
        } else {
            "${entry.symbol}  $label  $countText"
        }
    }

    private fun updateLegendChips() {
        val accentColor = ContextCompat.getColor(context, R.color.command_pad_accent)
        val chipColor = ContextCompat.getColor(context, R.color.info_chip)
        val contentColor = ContextCompat.getColor(context, R.color.app_background)
        val textColor = ContextCompat.getColor(context, R.color.app_text)
        for (entry in legendEntries) {
            val chip = entry.chip ?: continue
            val selected = entry === selectedLegend
            val countText = if (selected) {
                "${selectedLegendIndex + 1}/${entry.matches.size}"
            } else {
                entry.matches.size.toString()
            }
            chip.text = chipText(entry, countText)
            chip.background = roundedBackground(if (selected) accentColor else chipColor)
            chip.setTextColor(if (selected) contentColor else textColor)
        }
        legendStatus?.text = selectedLegend?.let { entry ->
            context.getString(
                R.string.map_legend_position,
                legendName(entry),
                selectedLegendIndex + 1,
                entry.matches.size
            )
        } ?: ""
    }

    private fun selectLegend(entry: LegendEntry) {
        if (entry.matches.isEmpty())
            return
        if (selectedLegend !== entry) {
            selectedLegend = entry
            selectedLegendIndex = 0
        } else {
            selectedLegendIndex = (selectedLegendIndex + 1) % entry.matches.size
        }
        val tile = entry.matches[selectedLegendIndex]
        mapView?.setHighlightedTile(tile)
        updateLegendChips()
        centerOnTile(tile.x, tile.y, smooth = true)
    }

    private fun centerOnTile(x: Int, y: Int, smooth: Boolean) {
        if (x < 0 || y < 0)
            return
        val map = mapView ?: return
        val scroll = mapScroll ?: return
        scroll.post {
            val cellW = map.width.toFloat() / store.width.coerceAtLeast(1)
            if (cellW <= 0f)
                return@post
            val target = ((x + 0.5f) * cellW - scroll.width / 2f)
                .roundToInt()
                .coerceAtLeast(0)
            if (smooth)
                scroll.smoothScrollTo(target, 0)
            else
                scroll.scrollTo(target, 0)
        }
    }

    private fun roundedBackground(color: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(14).toFloat()
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).roundToInt()
}
