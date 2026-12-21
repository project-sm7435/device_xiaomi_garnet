/*
 * Copyright (C) 2015 The CyanogenMod Project
 *               2017-2019 The LineageOS Project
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

package org.lineageos.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.util.Log
import android.view.Display
import android.view.Display.HdrCapabilities
import org.lineageos.settings.thermal.ThermalUtils
import org.lineageos.settings.touch.TouchUtils

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (DEBUG) Log.i(TAG, "Received intent: $action")
        when (action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> onLockedBootCompleted(context)
            Intent.ACTION_BOOT_COMPLETED -> onBootCompleted(context)
        }
    }

    companion object {
        private const val DEBUG = false
        private const val TAG = "XiaomiParts"

        private fun onLockedBootCompleted(context: Context) {
            ThermalUtils.startService(context)
            overrideHdrTypes(context)
            TouchUtils.restorePreferences(context)
        }

        private fun overrideHdrTypes(context: Context) {
            // Override HDR types to enable Dolby Vision
            val dm = context.getSystemService(DisplayManager::class.java)
            dm?.overrideHdrTypes(
                Display.DEFAULT_DISPLAY,
                intArrayOf(HdrCapabilities.HDR_TYPE_DOLBY_VISION)
            )
        }

        private fun onBootCompleted(context: Context) {
        }
    }
}
