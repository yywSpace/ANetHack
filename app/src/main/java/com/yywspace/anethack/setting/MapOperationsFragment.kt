package com.yywspace.anethack.setting

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.yywspace.anethack.R
import java.io.File

/** “Map interactions & follow” 子设置页。 */
class MapOperationsFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.map_operations_preferences, rootKey)
        findPreference<Preference>("mapSystemBindings")?.setOnPreferenceClickListener {
            openConfigFile()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        (activity as? AppCompatActivity)?.supportActionBar?.title =
            getString(R.string.pref_map_operations)
    }

    private fun openConfigFile() {
        val context = requireContext()
        val file = File(context.filesDir, "nethackdir/.nethackrc")
        startActivity(
            Intent(context, ConfigEditActivity::class.java)
                .putExtra(ConfigEditActivity.EXTRA_PATH, file.absolutePath)
        )
    }
}
