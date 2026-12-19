package org.lineageos.settings.thermal

import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import com.android.settingslib.widget.LayoutPreference
import com.android.settingslib.widget.SelectorWithWidgetPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class AppThermalProfileFragment : SettingsBasePreferenceFragment() {

    private var mPackageName: String? = null
    private val mProfilePrefs = mutableListOf<SelectorWithWidgetPreference>()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        val intent = requireActivity().intent
        mPackageName = intent.getStringExtra(EXTRA_PACKAGE_NAME)
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL)
        if (!appLabel.isNullOrEmpty()) {
            requireActivity().title = appLabel
        }

        val screen = preferenceManager.createPreferenceScreen(context)
        preferenceScreen = screen

        // App icon + name header
        val header = LayoutPreference(context, R.layout.thermal_app_header).apply {
            key = "thermal_app_header"
            isSelectable = false
        }
        val iconView = header.findViewById<ImageView>(R.id.app_icon)
        val nameView = header.findViewById<TextView>(R.id.app_name)
        if (nameView != null && appLabel != null) {
            nameView.text = appLabel
        }
        val pkgName = mPackageName
        if (iconView != null && pkgName != null) {
            try {
                iconView.setImageDrawable(context.packageManager.getApplicationIcon(pkgName))
            } catch (_: PackageManager.NameNotFoundException) {
            }
        }
        screen.addPreference(header)

        // 9 profile radio cards
        val entries = resources.getStringArray(R.array.game_thermal_app_profile_entries)
        val values = resources.getStringArray(R.array.game_thermal_app_profile_values)
        val currentProfile = pkgName?.let { GameThermalUtils.getAppProfile(context, it) } ?: values[0]

        mProfilePrefs.clear()
        val count = minOf(values.size, entries.size)
        for (i in 0 until count) {
            val value = values[i]
            val pref = SelectorWithWidgetPreference(context).apply {
                key = "profile_$value"
                title = entries[i]
                setSummary(GameThermalUtils.getProfileDescRes(value))
                isChecked = value == currentProfile
                setOnClickListener { p ->
                    mPackageName?.let { GameThermalUtils.setAppProfile(context, it, value) }
                    for (item in mProfilePrefs) {
                        item.isChecked = item === p
                    }
                }
            }
            mProfilePrefs.add(pref)
            screen.addPreference(pref)
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "package_name"
        const val EXTRA_APP_LABEL = "app_label"
    }
}
