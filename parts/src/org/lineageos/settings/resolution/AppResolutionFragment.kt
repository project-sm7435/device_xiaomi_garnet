package org.lineageos.settings.resolution

import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import com.android.settingslib.widget.LayoutPreference
import com.android.settingslib.widget.SelectorWithWidgetPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class AppResolutionFragment : SettingsBasePreferenceFragment() {

    private var mPackageName: String? = null
    private val mScalePrefs = mutableListOf<SelectorWithWidgetPreference>()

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

        val header = LayoutPreference(context, R.layout.thermal_app_header).apply {
            key = "resolution_app_header"
            isSelectable = false
        }
        val iconView = header.findViewById<ImageView>(R.id.thermal_app_icon)
        val nameView = header.findViewById<TextView>(R.id.thermal_app_name)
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

        val currentScale = pkgName?.let { SmartResolutionUtils.getAppScale(context, it) }
            ?: SmartResolutionUtils.SCALE_NATIVE

        mScalePrefs.clear()
        for (scale in SmartResolutionUtils.ALL_SCALES) {
            val pref = SelectorWithWidgetPreference(context).apply {
                key = "resolution_scale_$scale"
                isPersistent = false
                setTitle(SmartResolutionUtils.getScaleTitleRes(scale))
                setSummary(SmartResolutionUtils.getScaleDescRes(scale))
                isChecked = scale == currentScale
                setOnClickListener { p ->
                    mPackageName?.let { SmartResolutionUtils.setAppScale(context, it, scale) }
                    for (item in mScalePrefs) {
                        item.isChecked = item === p
                    }
                }
            }
            mScalePrefs.add(pref)
            screen.addPreference(pref)
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "package_name"
        const val EXTRA_APP_LABEL = "app_label"
    }
}
