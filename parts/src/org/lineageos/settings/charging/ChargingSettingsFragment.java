package org.lineageos.settings.charging;

import android.os.Bundle;
import android.os.SystemProperties;
import android.widget.CompoundButton;

import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

public class ChargingSettingsFragment extends SettingsBasePreferenceFragment
        implements CompoundButton.OnCheckedChangeListener,
        Preference.OnPreferenceChangeListener {

    private static final String KEY_SMART = "charging_smart";
    private static final String KEY_EMERGENCY = "charging_emergency";
    private static final String KEY_HEAVY_LOAD = "charging_heavy_load";
    private static final String KEY_NIGHT = "charging_night";

    private static final String PROP_SMART = "persist.sys.garnet.charging.smart";
    private static final String PROP_EMERGENCY = "persist.sys.garnet.charging.emergency";
    private static final String PROP_HEAVY_LOAD = "persist.sys.garnet.charging.heavy_load";
    private static final String PROP_NIGHT = "persist.sys.garnet.charging.night";

    private MainSwitchPreference mSmartSwitch;
    private SwitchPreferenceCompat mEmergencySwitch;
    private SwitchPreferenceCompat mHeavyLoadSwitch;
    private SwitchPreferenceCompat mNightSwitch;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.charging_settings, rootKey);

        boolean smartEnabled = SystemProperties.getBoolean(PROP_SMART, true);
        boolean emergencyEnabled = SystemProperties.getBoolean(PROP_EMERGENCY, true);
        boolean heavyLoadEnabled = SystemProperties.getBoolean(PROP_HEAVY_LOAD, true);
        boolean nightEnabled = SystemProperties.getBoolean(PROP_NIGHT, true);

        mSmartSwitch = findPreference(KEY_SMART);
        if (mSmartSwitch != null) {
            mSmartSwitch.setChecked(smartEnabled);
            mSmartSwitch.addOnSwitchChangeListener(this);
        }

        mEmergencySwitch = findPreference(KEY_EMERGENCY);
        if (mEmergencySwitch != null) {
            mEmergencySwitch.setChecked(emergencyEnabled);
            mEmergencySwitch.setEnabled(smartEnabled);
            mEmergencySwitch.setOnPreferenceChangeListener(this);
        }

        mHeavyLoadSwitch = findPreference(KEY_HEAVY_LOAD);
        if (mHeavyLoadSwitch != null) {
            mHeavyLoadSwitch.setChecked(heavyLoadEnabled);
            mHeavyLoadSwitch.setEnabled(smartEnabled);
            mHeavyLoadSwitch.setOnPreferenceChangeListener(this);
        }

        mNightSwitch = findPreference(KEY_NIGHT);
        if (mNightSwitch != null) {
            mNightSwitch.setChecked(nightEnabled);
            mNightSwitch.setEnabled(smartEnabled);
            mNightSwitch.setOnPreferenceChangeListener(this);
        }
    }

    @Override
    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
        SystemProperties.set(PROP_SMART, isChecked ? "1" : "0");
        if (mEmergencySwitch != null) mEmergencySwitch.setEnabled(isChecked);
        if (mHeavyLoadSwitch != null) mHeavyLoadSwitch.setEnabled(isChecked);
        if (mNightSwitch != null) mNightSwitch.setEnabled(isChecked);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        boolean enabled = (Boolean) newValue;
        String key = preference.getKey();
        if (KEY_EMERGENCY.equals(key)) {
            SystemProperties.set(PROP_EMERGENCY, enabled ? "1" : "0");
            return true;
        } else if (KEY_HEAVY_LOAD.equals(key)) {
            SystemProperties.set(PROP_HEAVY_LOAD, enabled ? "1" : "0");
            return true;
        } else if (KEY_NIGHT.equals(key)) {
            SystemProperties.set(PROP_NIGHT, enabled ? "1" : "0");
            return true;
        }
        return false;
    }
}
