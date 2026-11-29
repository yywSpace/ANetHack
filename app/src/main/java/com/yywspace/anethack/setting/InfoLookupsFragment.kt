package com.yywspace.anethack.setting

import android.os.Bundle
import androidx.preference.PreferenceFragmentCompat
import com.yywspace.anethack.R

/** “Information lookups” 子设置页。 */
class InfoLookupsFragment : PreferenceFragmentCompat() {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.info_lookups_preferences, rootKey)
    }

    override fun onResume() {
        super.onResume()
        (activity as? androidx.appcompat.app.AppCompatActivity)
            ?.supportActionBar?.title = getString(R.string.pref_info_lookups)
    }
}
