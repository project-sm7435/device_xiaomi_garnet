/*
 * Copyright (C) 2025 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.autohbm

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.UserHandle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.widget.CompoundButton
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import com.android.settingslib.widget.MainSwitchPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.UsageProgressBarPreference
import org.lineageos.settings.Constants
import org.lineageos.settings.CustomSeekBarPreference
import org.lineageos.settings.R
import org.lineageos.settings.utils.TileUtils

class AutoHbmFragment :
    SettingsBasePreferenceFragment(),
    CompoundButton.OnCheckedChangeListener,
    SensorEventListener,
    Preference.OnPreferenceChangeListener {

    private var mAutoHbmThresholdPreference: CustomSeekBarPreference? = null
    private var mAutoHbmSwitch: MainSwitchPreference? = null
    private var mSensorManager: SensorManager? = null
    private var mLightSensor: Sensor? = null
    private var mCurrentLuxLevelPreference: UsageProgressBarPreference? = null
    private var mCurrentLux = 0

    @Suppress("DEPRECATION")
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.auto_hbm, rootKey)
        setHasOptionsMenu(true)

        val context = requireContext()
        val sharedPrefs = PreferenceManager.getDefaultSharedPreferences(context)

        mAutoHbmSwitch = findPreference(Constants.KEY_AUTO_HBM)
        mAutoHbmSwitch?.apply {
            isChecked = sharedPrefs.getBoolean(Constants.KEY_AUTO_HBM, false)
            addOnSwitchChangeListener(this@AutoHbmFragment)
        }

        mAutoHbmThresholdPreference = findPreference(Constants.KEY_AUTO_HBM_THRESHOLD)
        mAutoHbmThresholdPreference?.onPreferenceChangeListener = this

        mCurrentLuxLevelPreference = findPreference(Constants.KEY_CURRENT_LUX_LEVEL)

        mSensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        mLightSensor = mSensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

        toggleAutoHbmPreferencesVisibility(mAutoHbmSwitch?.isChecked == true)
    }

    @Suppress("DEPRECATION")
    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.auto_hbm_menu, menu)
    }

    @Suppress("DEPRECATION")
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return if (item.itemId == R.id.add_tile) {
            TileUtils.requestAddTileService(
                requireContext(),
                AutoHbmTileService::class.java,
                R.string.auto_hbm_title,
                R.drawable.ic_auto_hbm_tile
            )
            true
        } else {
            super.onOptionsItemSelected(item)
        }
    }

    override fun onResume() {
        super.onResume()
        if (mAutoHbmSwitch?.isChecked == true) {
            mSensorManager?.registerListener(this, mLightSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onPause() {
        super.onPause()
        if (mAutoHbmSwitch?.isChecked == true) {
            mSensorManager?.unregisterListener(this)
        }
    }

    override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
        val context = requireContext()
        val sharedPrefs = PreferenceManager.getDefaultSharedPreferences(context)
        sharedPrefs.edit().putBoolean(Constants.KEY_AUTO_HBM, isChecked).apply()
        toggleAutoHbmService(context)
        toggleAutoHbmPreferencesVisibility(isChecked)

        if (isChecked) {
            mSensorManager?.registerListener(this, mLightSensor, SensorManager.SENSOR_DELAY_NORMAL)
        } else {
            mSensorManager?.unregisterListener(this)
        }
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
        if (preference === mAutoHbmThresholdPreference && mCurrentLuxLevelPreference != null) {
            val threshold = newValue as Int
            updateCurrentLuxLevelPreference(mCurrentLux, threshold)
            return true
        }
        return false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val context = context ?: return
        val sharedPrefs = PreferenceManager.getDefaultSharedPreferences(context)
        if (event.sensor.type == Sensor.TYPE_LIGHT && mCurrentLuxLevelPreference != null) {
            mCurrentLux = event.values[0].toInt()
            val threshold = sharedPrefs.getInt(Constants.KEY_AUTO_HBM_THRESHOLD, 20000)
            updateCurrentLuxLevelPreference(mCurrentLux, threshold)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Do nothing
    }

    private fun updateCurrentLuxLevelPreference(currentLux: Int, threshold: Int) {
        mCurrentLuxLevelPreference?.apply {
            setUsageSummary(currentLux.toString())
            setTotalSummary(threshold.toString())

            if (currentLux >= threshold) {
                setPercent(100L, 100L)
            } else {
                setPercent(currentLux.toLong(), threshold.toLong())
            }
        }
    }

    private fun toggleAutoHbmPreferencesVisibility(show: Boolean) {
        for (prefKey in AUTO_HBM_PREFERENCES) {
            findPreference<Preference>(prefKey)?.isVisible = show
        }
    }

    companion object {
        private val AUTO_HBM_PREFERENCES = arrayOf(
            Constants.KEY_AUTO_HBM_THRESHOLD,
            Constants.KEY_AUTO_HBM_ENABLE_TIME,
            Constants.KEY_AUTO_HBM_DISABLE_TIME,
            Constants.KEY_CURRENT_LUX_LEVEL
        )

        private var mAutoHbmServiceEnabled = false

        fun toggleAutoHbmService(context: Context) {
            val isAutoHbmEnabled = PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(Constants.KEY_AUTO_HBM, false)

            if (isAutoHbmEnabled && !mAutoHbmServiceEnabled) {
                startAutoHbmService(context)
            } else if (!isAutoHbmEnabled && mAutoHbmServiceEnabled) {
                stopAutoHbmService(context)
            }
        }

        private fun startAutoHbmService(context: Context) {
            context.startServiceAsUser(
                Intent(context, AutoHbmService::class.java),
                UserHandle.CURRENT
            )
            mAutoHbmServiceEnabled = true
        }

        private fun stopAutoHbmService(context: Context) {
            mAutoHbmServiceEnabled = false
            context.stopServiceAsUser(
                Intent(context, AutoHbmService::class.java),
                UserHandle.CURRENT
            )
        }
    }
}
