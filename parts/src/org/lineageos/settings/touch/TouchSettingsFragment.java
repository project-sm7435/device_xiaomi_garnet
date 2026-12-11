package org.lineageos.settings.touch;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.CompoundButton;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

public class TouchSettingsFragment extends SettingsBasePreferenceFragment
        implements CompoundButton.OnCheckedChangeListener, Preference.OnPreferenceChangeListener {

    private SharedPreferences mPrefs;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.touch_settings, rootKey);
        mPrefs = PreferenceManager.getDefaultSharedPreferences(requireContext());

        MainSwitchPreference gameMode = findPreference(TouchUtils.KEY_GAME_MODE);
        if (gameMode != null) {
            if (!TouchUtils.isGameModeSupported()) {
                getPreferenceScreen().removePreference(gameMode);
            } else {
                gameMode.setChecked(mPrefs.getBoolean(TouchUtils.KEY_GAME_MODE, false));
                gameMode.addOnSwitchChangeListener(this);
            }
        }

        SwitchPreferenceCompat superRes = findPreference(TouchUtils.KEY_SUPER_RES);
        if (superRes != null) {
            if (!TouchUtils.isSuperResSupported()) {
                getPreferenceScreen().removePreference(superRes);
            } else {
                superRes.setChecked(mPrefs.getBoolean(TouchUtils.KEY_SUPER_RES, true));
                superRes.setOnPreferenceChangeListener(this);
            }
        }

        ListPreference edgeMode = findPreference(TouchUtils.KEY_EDGE_MODE);
        if (edgeMode != null) {
            if (!TouchUtils.isEdgeModeSupported()) {
                getPreferenceScreen().removePreference(edgeMode);
            } else {
                edgeMode.setValue(mPrefs.getString(TouchUtils.KEY_EDGE_MODE, "0"));
                edgeMode.setOnPreferenceChangeListener(this);
            }
        }

        SwitchPreferenceCompat pocketMode = findPreference(TouchUtils.KEY_POCKET_MODE);
        if (pocketMode != null) {
            if (!TouchUtils.isPocketModeSupported()) {
                getPreferenceScreen().removePreference(pocketMode);
            } else {
                pocketMode.setChecked(mPrefs.getBoolean(TouchUtils.KEY_POCKET_MODE, false));
                pocketMode.setOnPreferenceChangeListener(this);
            }
        }
    }

    @Override
    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
        mPrefs.edit().putBoolean(TouchUtils.KEY_GAME_MODE, isChecked).apply();
        TouchUtils.setGameMode(isChecked);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        String key = preference.getKey();
        if (TouchUtils.KEY_SUPER_RES.equals(key)) {
            boolean enabled = (Boolean) newValue;
            mPrefs.edit().putBoolean(TouchUtils.KEY_SUPER_RES, enabled).apply();
            TouchUtils.setSuperResolution(enabled);
            return true;
        } else if (TouchUtils.KEY_EDGE_MODE.equals(key)) {
            String mode = (String) newValue;
            mPrefs.edit().putString(TouchUtils.KEY_EDGE_MODE, mode).apply();
            TouchUtils.setEdgeMode(mode);
            return true;
        } else if (TouchUtils.KEY_POCKET_MODE.equals(key)) {
            boolean enabled = (Boolean) newValue;
            mPrefs.edit().putBoolean(TouchUtils.KEY_POCKET_MODE, enabled).apply();
            TouchUtils.setPocketMode(enabled);
            return true;
        }
        return false;
    }
}
