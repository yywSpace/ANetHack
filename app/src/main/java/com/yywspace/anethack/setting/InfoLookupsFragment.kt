package com.yywspace.anethack.setting

import android.os.Bundle
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.preference.CheckBoxPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.yywspace.anethack.R
import com.yywspace.anethack.SharedPreferencesUtils
import com.yywspace.anethack.entity.NHMenuItem

/** “Information lookups” 子设置页。 */
class InfoLookupsFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.info_lookups_preferences, rootKey)
        findPreference<CheckBoxPreference>("itemInfo")
            ?.setOnPreferenceChangeListener { _, _ ->
                view?.post { updateMenuActionsState() }
                true
            }
        findPreference<CheckBoxPreference>("priceId")
            ?.setOnPreferenceChangeListener { _, _ ->
                view?.post { updateMenuActionsState() }
                true
            }
        findPreference<Preference>("menuActions")?.setOnPreferenceClickListener {
            showMenuActionsDialog()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        (activity as? androidx.appcompat.app.AppCompatActivity)
            ?.supportActionBar?.title = getString(R.string.pref_info_lookups)
        updateMenuActionsState()
    }

    private fun updateMenuActionsState() {
        val itemInfo = findPreference<CheckBoxPreference>("itemInfo")
        val priceId = findPreference<CheckBoxPreference>("priceId")
        val menuActions = findPreference<Preference>("menuActions")
        val itemEnabled = itemInfo?.isChecked == true
        val priceEnabled = priceId?.isChecked == true

        // 外层查询关掉后，对应 action 从已保存集合中移除，并保持不可选。
        val prefs = SharedPreferencesUtils(requireContext())
        val cleaned = prefs.menuActions.filter { key ->
            key == NHMenuItem.MenuActionKey.AMOUNT.key
                || (key == NHMenuItem.MenuActionKey.ITEM.key && itemEnabled)
                || (key == NHMenuItem.MenuActionKey.PRICE.key && priceEnabled)
        }.toMutableSet()
        if (cleaned != prefs.menuActions)
            prefs.menuActions = cleaned

        menuActions?.isEnabled = itemEnabled || priceEnabled
        menuActions?.summary = menuActionsSummary()
    }

    private fun menuActionsSummary(): String {
        val selected = SharedPreferencesUtils(requireContext()).menuActions
        val labels = mutableListOf(getString(R.string.pref_menu_action_amount))
        if (NHMenuItem.MenuActionKey.ITEM.key in selected)
            labels.add(getString(R.string.pref_menu_action_item))
        if (NHMenuItem.MenuActionKey.PRICE.key in selected)
            labels.add(getString(R.string.pref_menu_action_price))
        return buildString {
            append("Actions shown when long-pressing a menu item: ")
            append(labels.joinToString(", "))
        }
    }

    private fun showMenuActionsDialog() {
        val prefs = SharedPreferencesUtils(requireContext())
        val selected = prefs.menuActions
        val itemEnabled = findPreference<CheckBoxPreference>("itemInfo")?.isChecked == true
        val priceEnabled = findPreference<CheckBoxPreference>("priceId")?.isChecked == true
        val padding = (20 * resources.displayMetrics.density).toInt()
        val content = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding / 2, padding, 0)
        }

        val amount = CheckBox(requireContext()).apply {
            text = getString(R.string.pref_menu_action_amount)
            isChecked = true
            isEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val item = CheckBox(requireContext()).apply {
            text = getString(R.string.pref_menu_action_item)
            isChecked = itemEnabled && NHMenuItem.MenuActionKey.ITEM.key in selected
            isEnabled = itemEnabled
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val price = CheckBox(requireContext()).apply {
            text = getString(R.string.pref_menu_action_price)
            isChecked = priceEnabled && NHMenuItem.MenuActionKey.PRICE.key in selected
            isEnabled = priceEnabled
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        content.addView(amount)
        content.addView(item)
        content.addView(price)

        AlertDialog.Builder(requireContext())
            .setTitle(R.string.pref_menu_actions)
            .setView(content)
            .setPositiveButton(R.string.dialog_confirm) { _, _ ->
                val result = mutableSetOf(NHMenuItem.MenuActionKey.AMOUNT.key)
                if (itemEnabled && item.isChecked)
                    result.add(NHMenuItem.MenuActionKey.ITEM.key)
                if (priceEnabled && price.isChecked)
                    result.add(NHMenuItem.MenuActionKey.PRICE.key)
                prefs.menuActions = result
                updateMenuActionsState()
            }
            .setNegativeButton(R.string.dialog_cancel, null)
            .show()
    }
}
