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

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.preference.PreferenceManager
import org.lineageos.settings.Constants
import org.lineageos.settings.R
import org.lineageos.settings.utils.FileUtils

class HbmTileService : TileService() {

    private var mLastManualBrightness = FALLBACK_BRIGHTNESS
    private var mIsAutoBrightnessEnabled = false
    private lateinit var mNotificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        mNotificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        setupNotificationChannel()
    }

    override fun onStartListening() {
        super.onStartListening()
        val sharedPrefs = PreferenceManager.getDefaultSharedPreferences(this)
        val isAutoHbmEnabled = sharedPrefs.getBoolean(Constants.KEY_AUTO_HBM, false)
        mIsAutoBrightnessEnabled = isSystemAutoBrightnessEnabled()
        val isHbmEnabled = isCurrentlyEnabled()
        updateTile(isAutoHbmEnabled, mIsAutoBrightnessEnabled, isHbmEnabled)
    }

    override fun onClick() {
        super.onClick()
        val sharedPrefs = PreferenceManager.getDefaultSharedPreferences(this)
        val isAutoHbmEnabled = sharedPrefs.getBoolean(Constants.KEY_AUTO_HBM, false)
        mIsAutoBrightnessEnabled = isSystemAutoBrightnessEnabled()

        if (isAutoHbmEnabled || mIsAutoBrightnessEnabled) {
            // Do nothing if Auto HBM or Auto Brightness is enabled
            return
        }

        val isHbmEnabled = isCurrentlyEnabled()
        if (isHbmEnabled) {
            restoreBrightness()
            cancelHbmNotification()
        } else {
            saveCurrentBrightness()
            setBrightnessDirectly(MAX_BRIGHTNESS)
            showHbmNotification()
        }
        updateTile(isAutoHbmEnabled, mIsAutoBrightnessEnabled, !isHbmEnabled)
    }

    private fun updateTile(
        isAutoHbmEnabled: Boolean,
        isAutoBrightnessEnabled: Boolean,
        isHbmEnabled: Boolean
    ) {
        val tile = qsTile ?: return
        if (isAutoHbmEnabled || isAutoBrightnessEnabled) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.label = getString(R.string.tile_auto_hbm_or_brightness_enabled)
            tile.subtitle = null
        } else {
            tile.state = if (isHbmEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = getString(R.string.tile_hbm)
            tile.subtitle = if (isHbmEnabled) getString(R.string.tile_hbm_on) else getString(R.string.tile_hbm_off)
        }
        tile.updateTile()
    }

    private fun setBrightnessDirectly(brightness: Int) {
        FileUtils.writeValue(Constants.NODE_BRIGHTNESS, brightness.toString())
    }

    private fun restoreBrightness() {
        if (mIsAutoBrightnessEnabled) return
        setBrightnessDirectly(
            if (mLastManualBrightness > 0) mLastManualBrightness else FALLBACK_BRIGHTNESS
        )
    }

    private fun isCurrentlyEnabled(): Boolean {
        val fileValue = FileUtils.getFileValue(Constants.NODE_BRIGHTNESS, "0")
        return fileValue.toIntOrNull() == MAX_BRIGHTNESS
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
    }

    private fun isSystemAutoBrightnessEnabled(): Boolean {
        return try {
            Settings.System.getInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        } catch (e: Settings.SettingNotFoundException) {
            false
        }
    }

    private fun setupNotificationChannel() {
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            getString(R.string.hbm_mode_title),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            isBlockable = true
        }
        mNotificationManager.createNotificationChannel(channel)
    }

    private fun showHbmNotification() {
        val intent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.hbm_mode_title))
            .setContentText(getString(R.string.hbm_mode_notification))
            .setSmallIcon(R.drawable.ic_auto_hbm_tile)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setFlag(Notification.FLAG_NO_CLEAR, true)
            .build()
        mNotificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun cancelHbmNotification() {
        mNotificationManager.cancel(NOTIFICATION_ID)
    }

    companion object {
        private const val MAX_BRIGHTNESS = 4000
        private const val FALLBACK_BRIGHTNESS = 200
        private const val NOTIFICATION_CHANNEL_ID = "hbm_tile_service_channel"
        private const val NOTIFICATION_ID = 2
    }
}
