package org.lineageos.settings.resolution

import android.content.Intent
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.util.TypedValue
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import com.android.settingslib.widget.FooterPreference
import com.android.settingslib.widget.LayoutPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class SmartResolutionFragment : SettingsBasePreferenceFragment() {

    private lateinit var mGlobalPref: Preference
    private lateinit var mPerAppPref: Preference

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

        mGlobalPref = Preference(context).apply {
            key = "smart_resolution_global"
            isPersistent = false
            setTitle(R.string.smart_resolution_global_title)
            setOnPreferenceClickListener {
                showGlobalResolutionDialog()
                true
            }
        }
        screen.addPreference(mGlobalPref)

        mPerAppPref = Preference(context).apply {
            key = "smart_resolution_per_app"
            setTitle(R.string.smart_resolution_per_app_title)
            setOnPreferenceClickListener {
                startActivity(Intent(context, PerAppResolutionActivity::class.java))
                true
            }
        }
        screen.addPreference(mPerAppPref)

        val footer = FooterPreference(context).apply {
            key = "smart_resolution_footer"
            setTitle(R.string.smart_resolution_footer)
        }
        screen.addPreference(footer)

        updatePreferencesState()
    }

    override fun onResume() {
        super.onResume()
        if (::mGlobalPref.isInitialized && ::mPerAppPref.isInitialized) {
            updatePreferencesState()
        }
    }

    private fun showGlobalResolutionDialog() {
        val context = requireContext()
        val modes = SmartResolutionUtils.ALL_GLOBAL_MODES
        val currentMode = SmartResolutionUtils.getGlobalResolution(context)
        val checkedIndex = modes.indexOf(currentMode).coerceAtLeast(0)

        val typedValue = TypedValue()
        context.theme.resolveAttribute(android.R.attr.textColorSecondary, typedValue, true)
        val secondaryColor = if (typedValue.resourceId != 0) {
            context.getColor(typedValue.resourceId)
        } else {
            typedValue.data
        }

        val items = Array<CharSequence>(modes.size) { i ->
            val mode = modes[i]
            val title = getString(SmartResolutionUtils.getGlobalTitleRes(mode))
            val desc = getString(SmartResolutionUtils.getGlobalDescRes(mode))
            SpannableStringBuilder(title).apply {
                append("\n")
                val start = length
                append(desc)
                setSpan(RelativeSizeSpan(0.85f), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(secondaryColor), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

        AlertDialog.Builder(context)
            .setTitle(R.string.smart_resolution_global_title)
            .setSingleChoiceItems(items, checkedIndex) { dialog, which ->
                val selectedMode = modes[which]
                dialog.dismiss()
                if (selectedMode != currentMode) {
                    SmartResolutionUtils.setGlobalResolution(context, selectedMode)
                    updatePreferencesState()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun updatePreferencesState() {
        val context = preferenceManager.context
        val currentMode = SmartResolutionUtils.getGlobalResolution(context)
        mGlobalPref.setSummary(SmartResolutionUtils.getGlobalTitleRes(currentMode))

        val isGlobalActive = currentMode != SmartResolutionUtils.GLOBAL_NATIVE
        mPerAppPref.isEnabled = !isGlobalActive
        mPerAppPref.setSummary(
            if (isGlobalActive) {
                R.string.smart_resolution_per_app_paused_summary
            } else {
                R.string.smart_resolution_per_app_summary
            }
        )
    }
}
