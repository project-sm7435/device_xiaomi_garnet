/*
 * Copyright (C) 2025 kenway215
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

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.Log
import org.lineageos.settings.gamebar.GameBarSettingsActivity
import org.lineageos.settings.gamebar.GameBarTileService

class TileHandlerActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val incoming = intent
        if (incoming == null || TileService.ACTION_QS_TILE_PREFERENCES != incoming.action) {
            Log.e(TAG, "Invalid or null intent received")
            finish()
            return
        }

        val qsTile = incoming.getParcelableExtra(Intent.EXTRA_COMPONENT_NAME, ComponentName::class.java)
        if (qsTile == null) {
            Log.e(TAG, "No QS tile component found in intent")
            finish()
            return
        }

        val qsName = qsTile.className
        val targetIntent = Intent()

        // Check if the tile is mapped to an activity
        val mappedActivity = TILE_ACTIVITY_MAP[qsName]
        if (mappedActivity != null) {
            targetIntent.setClass(this, mappedActivity)
            Log.d(TAG, "Launching settings activity for QS tile: $qsName")
        } else {
            // Default: Open app settings for the QS tile's package
            val packageName = qsTile.packageName
            targetIntent.action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            targetIntent.data = Uri.fromParts("package", packageName, null)
            Log.d(TAG, "Opening app info for package: $packageName")
        }

        // Ensure proper navigation behavior
        targetIntent.addFlags(
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                Intent.FLAG_ACTIVITY_NEW_TASK
        )

        startActivity(targetIntent)
        finish()
    }

    companion object {
        private const val TAG = "TileHandlerActivity"

        // Map QS Tile services to their corresponding activity
        private val TILE_ACTIVITY_MAP: Map<String, Class<*>> = mapOf(
            GameBarTileService::class.java.name to GameBarSettingsActivity::class.java
        )
    }
}
