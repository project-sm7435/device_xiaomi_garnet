package org.lineageos.settings.thermal;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Bundle;

import androidx.preference.Preference;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

public class GameThermalFragment extends SettingsBasePreferenceFragment {

    private static final String KEY_STATUS = "game_thermal_status";

    private Preference mStatusPref;
    private float mBatteryTempC = Float.NaN;
    private boolean mReceiverRegistered = false;

    private final BroadcastReceiver mBatteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateFromBatteryIntent(intent);
        }
    };

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.game_thermal_settings, rootKey);

        Context context = requireContext();
        if (!GameThermalUtils.MODE_AUTO.equals(GameThermalUtils.getMode(context))) {
            GameThermalUtils.setMode(context, GameThermalUtils.MODE_AUTO);
            GameThermalUtils.startService(context);
        }

        mStatusPref = findPreference(KEY_STATUS);
        updateStatusSummary();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!mReceiverRegistered) {
            Intent sticky = requireContext().registerReceiver(
                    mBatteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            mReceiverRegistered = true;
            if (sticky != null) {
                updateFromBatteryIntent(sticky);
            }
        }
        updateStatusSummary();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mReceiverRegistered) {
            requireContext().unregisterReceiver(mBatteryReceiver);
            mReceiverRegistered = false;
        }
    }

    private void updateFromBatteryIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        int tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
        if (tempTenths > 0) {
            mBatteryTempC = tempTenths / 10f;
            updateStatusSummary();
        }
    }

    private void updateStatusSummary() {
        if (mStatusPref == null || !isAdded()) {
            return;
        }
        String profileName = getString(
                GameThermalUtils.getProfileNameRes(GameThermalUtils.getActiveProfile()));
        if (!Float.isNaN(mBatteryTempC)) {
            mStatusPref.setSummary(getString(
                    R.string.game_thermal_status_with_temp, profileName, mBatteryTempC));
        } else {
            mStatusPref.setSummary(profileName);
        }
    }
}
