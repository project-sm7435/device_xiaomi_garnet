package org.lineageos.settings.resolution

import android.content.Intent
import android.os.Bundle
import androidx.preference.Preference
import com.android.settingslib.widget.FooterPreference
import com.android.settingslib.widget.LayoutPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class SmartResolutionFragment : SettingsBasePreferenceFragment() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = preferenceManager.context
        val screen = preferenceManager.createPreferenceScreen(context).apply {
            setTitle(R.string.smart_resolution_title)
        }
        preferenceScreen = screen

        val previewPref = LayoutPreference(context, R.layout.resolution_hero_banner).apply {
            key = "smart_resolution_preview"
            isSelectable = false
        }
        screen.addPreference(previewPref)

        val perAppPref = Preference(context).apply {
            key = "smart_resolution_per_app"
            setTitle(R.string.smart_resolution_per_app_title)
            setSummary(R.string.smart_resolution_per_app_summary)
            setOnPreferenceClickListener {
                startActivity(Intent(context, PerAppResolutionActivity::class.java))
                true
            }
        }
        screen.addPreference(perAppPref)

        val footer = FooterPreference(context).apply {
            key = "smart_resolution_footer"
            setTitle(R.string.smart_resolution_footer)
        }
        screen.addPreference(footer)
    }
}
