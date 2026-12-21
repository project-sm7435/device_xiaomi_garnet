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

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.preference.PreferenceManager
import org.lineageos.settings.Constants
import org.lineageos.settings.R

class AutoHbmTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val sharedPrefs = PreferenceManager.getDefaultSharedPreferences(this)
        updateTile(sharedPrefs.getBoolean(Constants.KEY_AUTO_HBM, false))
    }

    override fun onStopListening() {
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val sharedPrefs = PreferenceManager.getDefaultSharedPreferences(this)
        val enabled = !sharedPrefs.getBoolean(Constants.KEY_AUTO_HBM, false)
        sharedPrefs.edit().putBoolean(Constants.KEY_AUTO_HBM, enabled).commit()
        AutoHbmFragment.toggleAutoHbmService(this)
        updateTile(enabled)
    }

    private fun updateTile(enabled: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_auto_hbm)
        tile.subtitle = if (enabled) getString(R.string.tile_hbm_on) else getString(R.string.tile_hbm_off)
        tile.updateTile()
    }
}
