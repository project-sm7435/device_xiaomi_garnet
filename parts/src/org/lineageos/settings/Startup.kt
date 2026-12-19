/*
 * Copyright (C) 2024 The LineageOS Project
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
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.lineageos.settings.autohbm.AutoHbmActivity
import org.lineageos.settings.autohbm.AutoHbmFragment
import org.lineageos.settings.autohbm.AutoHbmTileService
import org.lineageos.settings.utils.ComponentUtils

class Startup : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.d(TAG, "onReceive called with action: $action")

        if (Intent.ACTION_BOOT_COMPLETED == action || Intent.ACTION_REBOOT == action) {
            // Adding a delay before applying the settings
            Handler(Looper.getMainLooper()).postDelayed({
                Log.d(TAG, "Applying saved settings...")
                applyAutoHbmSettings(context)
            }, 5000L) // Delay of 5 seconds
        }
    }

    private fun applyAutoHbmSettings(context: Context) {
        Log.d(TAG, "Applying Auto HBM settings...")
        AutoHbmFragment.toggleAutoHbmService(context)

        ComponentUtils.toggleComponent(
            context,
            AutoHbmActivity::class.java,
            true
        )

        ComponentUtils.toggleComponent(
            context,
            AutoHbmTileService::class.java,
            true
        )
        Log.d(TAG, "Auto HBM settings applied")
    }

    companion object {
        private const val TAG = "Startup"
    }
}
