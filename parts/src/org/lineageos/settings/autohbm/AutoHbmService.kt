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

import android.app.KeyguardManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.IBinder
import android.os.PowerManager
import androidx.preference.PreferenceManager
import org.lineageos.settings.Constants
import org.lineageos.settings.utils.FileUtils
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

class AutoHbmService : Service() {

    private lateinit var mExecutorService: ExecutorService
    private var mSensorManager: SensorManager? = null
    private var mLightSensor: Sensor? = null

    private lateinit var mSharedPrefs: SharedPreferences
    private var mLastManualBrightness = FALLBACK_BRIGHTNESS
    private var mIsAutoBrightnessEnabled = false

    fun activateLightSensorRead() {
        submit {
            mSensorManager = applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            mLightSensor = mSensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
            mSensorManager?.registerListener(
                mSensorEventListener,
                mLightSensor,
                SensorManager.SENSOR_DELAY_NORMAL
            )
        }
    }

    fun deactivateLightSensorRead() {
        submit {
            mSensorManager?.unregisterListener(mSensorEventListener)
            mAutoHbmActive = false
            restoreBrightness()
        }
    }

    private fun setBrightnessDirectly(brightness: Int) {
        FileUtils.writeValue(Constants.NODE_BRIGHTNESS, brightness.toString())
    }

    private fun restoreBrightness() {
        if (!mIsAutoBrightnessEnabled) {
            setBrightnessDirectly(
                if (mLastManualBrightness > 0) mLastManualBrightness else FALLBACK_BRIGHTNESS
            )
        }
    }

    private fun isCurrentlyEnabled(): Boolean {
        val fileValue = FileUtils.getFileValue(Constants.NODE_BRIGHTNESS, "0")
        return fileValue.toIntOrNull() == MAX_BRIGHTNESS
    }

    internal val mSensorEventListener = object : SensorEventListener {
        private var mCrossedThreshold = false
        private var mCrossedThresholdTime = 0L
        private var mLastTriggerTime = 0L

        @Suppress("DEPRECATION")
        override fun onSensorChanged(event: SensorEvent) {
            val lux = event.values[0]
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val keyguardShowing = km?.inKeyguardRestrictedInputMode() == true
            val luxThreshold = mSharedPrefs.getInt(Constants.KEY_AUTO_HBM_THRESHOLD, 20000)
            val timeToEnableHbm = mSharedPrefs.getInt(Constants.KEY_AUTO_HBM_ENABLE_TIME, 0)
            val timeToDisableHbm = mSharedPrefs.getInt(Constants.KEY_AUTO_HBM_DISABLE_TIME, 1)

            if (lux > luxThreshold) {
                if (!mCrossedThreshold) {
                    mCrossedThreshold = true
                    mCrossedThresholdTime = System.currentTimeMillis()
                } else {
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - mCrossedThresholdTime >= timeToEnableHbm * 1000L &&
                        (!mAutoHbmActive || !isCurrentlyEnabled()) &&
                        !keyguardShowing
                    ) {
                        mAutoHbmActive = true
                        saveCurrentBrightness()
                        setBrightnessDirectly(MAX_BRIGHTNESS)
                        mLastTriggerTime = currentTime
                    }
                }
            } else {
                mCrossedThreshold = false

                if (mAutoHbmActive) {
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - mLastTriggerTime >= timeToDisableHbm * 1000L) {
                        mAutoHbmActive = false
                        restoreBrightness()
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            // do nothing
        }
    }

    private fun saveCurrentBrightness() {
        mLastManualBrightness = try {
            val fileValue = FileUtils.getFileValue(
                Constants.NODE_BRIGHTNESS,
                FALLBACK_BRIGHTNESS.toString()
            )
            fileValue.toInt()
        } catch (e: NumberFormatException) {
            FALLBACK_BRIGHTNESS
        }
        mIsAutoBrightnessEnabled = mSharedPrefs.getBoolean("auto_brightness", false)
    }

    private val mScreenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> activateLightSensorRead()
                Intent.ACTION_SCREEN_OFF -> deactivateLightSensorRead()
            }
        }
    }

    override fun onCreate() {
        mExecutorService = Executors.newSingleThreadExecutor()
        val screenStateFilter = IntentFilter(Intent.ACTION_SCREEN_ON).apply {
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        registerReceiver(mScreenStateReceiver, screenStateFilter)
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(applicationContext)
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm?.isInteractive == true) {
            activateLightSensorRead()
        }
    }

    private fun submit(runnable: Runnable): Future<*> = mExecutorService.submit(runnable)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(mScreenStateReceiver)
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm?.isInteractive == true) {
            deactivateLightSensorRead()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val MAX_BRIGHTNESS = 4000
        private const val FALLBACK_BRIGHTNESS = 200
        private var mAutoHbmActive = false
    }
}
