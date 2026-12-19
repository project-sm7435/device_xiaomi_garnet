package org.lineageos.settings.thermal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import androidx.preference.Preference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class GameThermalFragment : SettingsBasePreferenceFragment() {

    private var mStatusPref: Preference? = null
    private var mBatteryTempC = Float.NaN
    private var mReceiverRegistered = false

    private val mBatteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateFromBatteryIntent(intent)
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.game_thermal_settings, rootKey)

        val context = requireContext()
        if (GameThermalUtils.MODE_AUTO != GameThermalUtils.getMode(context)) {
            GameThermalUtils.setMode(context, GameThermalUtils.MODE_AUTO)
            GameThermalUtils.startService(context)
        }

        mStatusPref = findPreference(KEY_STATUS)
        updateStatusSummary()
    }

    override fun onResume() {
        super.onResume()
        if (!mReceiverRegistered) {
            val sticky = requireContext().registerReceiver(
                mBatteryReceiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            mReceiverRegistered = true
            if (sticky != null) {
                updateFromBatteryIntent(sticky)
            }
        }
        updateStatusSummary()
    }

    override fun onPause() {
        super.onPause()
        if (mReceiverRegistered) {
            requireContext().unregisterReceiver(mBatteryReceiver)
            mReceiverRegistered = false
        }
    }

    private fun updateFromBatteryIntent(intent: Intent?) {
        if (intent == null) return
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
        if (tempTenths > 0) {
            mBatteryTempC = tempTenths / 10f
            updateStatusSummary()
        }
    }

    private fun updateStatusSummary() {
        val statusPref = mStatusPref
        if (statusPref == null || !isAdded) return
        val profileName = getString(
            GameThermalUtils.getProfileNameRes(GameThermalUtils.getActiveProfile())
        )
        statusPref.summary = if (!mBatteryTempC.isNaN()) {
            getString(R.string.game_thermal_status_with_temp, profileName, mBatteryTempC)
        } else {
            profileName
        }
    }

    companion object {
        private const val KEY_STATUS = "game_thermal_status"
    }
}
