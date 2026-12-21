package org.lineageos.settings.charging

import android.os.Bundle
import android.os.SystemProperties
import android.widget.CompoundButton
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.MainSwitchPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class ChargingSettingsFragment :
    SettingsBasePreferenceFragment(),
    CompoundButton.OnCheckedChangeListener,
    Preference.OnPreferenceChangeListener {

    private var mSmartSwitch: MainSwitchPreference? = null
    private var mEmergencySwitch: SwitchPreferenceCompat? = null
    private var mHeavyLoadSwitch: SwitchPreferenceCompat? = null
    private var mNightSwitch: SwitchPreferenceCompat? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.charging_settings, rootKey)

        val smartEnabled = SystemProperties.getBoolean(PROP_SMART, true)
        val emergencyEnabled = SystemProperties.getBoolean(PROP_EMERGENCY, true)
        val heavyLoadEnabled = SystemProperties.getBoolean(PROP_HEAVY_LOAD, true)
        val nightEnabled = SystemProperties.getBoolean(PROP_NIGHT, true)

        mSmartSwitch = findPreference<MainSwitchPreference>(KEY_SMART)?.apply {
            isChecked = smartEnabled
            addOnSwitchChangeListener(this@ChargingSettingsFragment)
        }

        mEmergencySwitch = findPreference<SwitchPreferenceCompat>(KEY_EMERGENCY)?.apply {
            isChecked = emergencyEnabled
            isEnabled = smartEnabled
            onPreferenceChangeListener = this@ChargingSettingsFragment
        }

        mHeavyLoadSwitch = findPreference<SwitchPreferenceCompat>(KEY_HEAVY_LOAD)?.apply {
            isChecked = heavyLoadEnabled
            isEnabled = smartEnabled
            onPreferenceChangeListener = this@ChargingSettingsFragment
        }

        mNightSwitch = findPreference<SwitchPreferenceCompat>(KEY_NIGHT)?.apply {
            isChecked = nightEnabled
            isEnabled = smartEnabled
            onPreferenceChangeListener = this@ChargingSettingsFragment
        }
    }

    override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
        SystemProperties.set(PROP_SMART, if (isChecked) "1" else "0")
        mEmergencySwitch?.isEnabled = isChecked
        mHeavyLoadSwitch?.isEnabled = isChecked
        mNightSwitch?.isEnabled = isChecked
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
        val enabled = newValue as Boolean
        val prop = when (preference.key) {
            KEY_EMERGENCY -> PROP_EMERGENCY
            KEY_HEAVY_LOAD -> PROP_HEAVY_LOAD
            KEY_NIGHT -> PROP_NIGHT
            else -> return false
        }
        SystemProperties.set(prop, if (enabled) "1" else "0")
        return true
    }

    companion object {
        private const val KEY_SMART = "charging_smart"
        private const val KEY_EMERGENCY = "charging_emergency"
        private const val KEY_HEAVY_LOAD = "charging_heavy_load"
        private const val KEY_NIGHT = "charging_night"

        private const val PROP_SMART = "persist.sys.garnet.charging.smart"
        private const val PROP_EMERGENCY = "persist.sys.garnet.charging.emergency"
        private const val PROP_HEAVY_LOAD = "persist.sys.garnet.charging.heavy_load"
        private const val PROP_NIGHT = "persist.sys.garnet.charging.night"
    }
}
