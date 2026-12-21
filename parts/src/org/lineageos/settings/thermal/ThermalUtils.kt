/*
 * Copyright (C) 2020 The LineageOS Project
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

package org.lineageos.settings.thermal

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.UserHandle
import android.provider.MediaStore
import android.telecom.DefaultDialerManager
import androidx.preference.PreferenceManager
import com.android.settingslib.applications.AppUtils
import org.lineageos.settings.R
import org.lineageos.settings.utils.FileUtils

class ThermalUtils internal constructor(private val mContext: Context) {

    private val mSharedPrefs: SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(mContext)

    private fun writeValue(profiles: String) {
        mSharedPrefs.edit().putString(THERMAL_CONTROL, profiles).apply()
    }

    private fun getValue(): String {
        var value = mSharedPrefs.getString(THERMAL_CONTROL, null)
        if (value.isNullOrEmpty()) {
            value = "$THERMAL_BENCHMARK:$THERMAL_BROWSER:$THERMAL_CAMERA:" +
                "$THERMAL_DIALER:$THERMAL_GAMING:$THERMAL_NAVIGATION:" +
                "$THERMAL_STREAMING:$THERMAL_VIDEO:$THERMAL_DEFAULT"
            writeValue(value)
        }
        return value
    }

    internal fun writePackage(packageName: String?, mode: Int) {
        if (packageName == null) return
        var value = getValue()
        value = value.replace("$packageName,", "")
        val modes = value.split(":").toMutableList()
        while (modes.size < PROFILE_COUNT) {
            modes.add("")
        }

        when (mode) {
            STATE_BENCHMARK -> modes[0] = modes[0] + "$packageName,"
            STATE_BROWSER -> modes[1] = modes[1] + "$packageName,"
            STATE_CAMERA -> modes[2] = modes[2] + "$packageName,"
            STATE_DIALER -> modes[3] = modes[3] + "$packageName,"
            STATE_GAMING -> modes[4] = modes[4] + "$packageName,"
            STATE_NAVIGATION -> modes[5] = modes[5] + "$packageName,"
            STATE_STREAMING -> modes[6] = modes[6] + "$packageName,"
            STATE_VIDEO -> modes[7] = modes[7] + "$packageName,"
            STATE_DEFAULT -> modes[8] = modes[8] + "$packageName,"
        }

        val finalString = modes.take(PROFILE_COUNT).joinToString(":")
        writeValue(finalString)
    }

    internal fun getStateForPackage(packageName: String?): Int {
        if (packageName == null) return STATE_DEFAULT
        val value = getValue()
        val modes = value.split(":")
        val token = "$packageName,"
        return when {
            modes.size > 0 && modes[0].contains(token) -> STATE_BENCHMARK
            modes.size > 1 && modes[1].contains(token) -> STATE_BROWSER
            modes.size > 2 && modes[2].contains(token) -> STATE_CAMERA
            modes.size > 3 && modes[3].contains(token) -> STATE_DIALER
            modes.size > 4 && modes[4].contains(token) -> STATE_GAMING
            modes.size > 5 && modes[5].contains(token) -> STATE_NAVIGATION
            modes.size > 6 && modes[6].contains(token) -> STATE_STREAMING
            modes.size > 7 && modes[7].contains(token) -> STATE_VIDEO
            modes.size > 8 && modes[8].contains(token) -> STATE_DEFAULT
            else -> getDefaultStateForPackage(packageName)
        }
    }

    internal fun setDefaultThermalProfile() {
        FileUtils.writeLine(THERMAL_SCONFIG, THERMAL_STATE_MAP[STATE_DEFAULT] ?: "0")
    }

    internal fun setThermalProfile(packageName: String) {
        val state = getStateForPackage(packageName)
        FileUtils.writeLine(THERMAL_SCONFIG, THERMAL_STATE_MAP[state] ?: "0")
    }

    private fun getDefaultStateForPackage(packageName: String): Int {
        when (packageName) {
            GMAPS_PACKAGE -> return STATE_NAVIGATION
            GMEET_PACKAGE -> return STATE_STREAMING
        }

        val pm = mContext.packageManager
        val appInfo = try {
            pm.getApplicationInfo(packageName, 0)
        } catch (e: PackageManager.NameNotFoundException) {
            return STATE_DEFAULT
        }

        when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> return STATE_GAMING
            ApplicationInfo.CATEGORY_VIDEO -> return STATE_VIDEO
            ApplicationInfo.CATEGORY_MAPS -> return STATE_NAVIGATION
        }

        return when {
            AppUtils.isBrowserApp(mContext, packageName, UserHandle.myUserId()) -> STATE_BROWSER
            packageName == DefaultDialerManager.getDefaultDialerApplication(mContext) -> STATE_DIALER
            isCameraApp(packageName) -> STATE_CAMERA
            else -> STATE_DEFAULT
        }
    }

    private fun isCameraApp(packageName: String): Boolean {
        val cameraIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            .setPackage(packageName)
        val list = mContext.packageManager.queryIntentActivitiesAsUser(
            cameraIntent, PackageManager.MATCH_ALL, UserHandle.myUserId()
        )
        return list.any { it.activityInfo != null }
    }

    companion object {
        private const val THERMAL_CONTROL = "thermal_control_v2"

        internal const val STATE_DEFAULT = 0
        internal const val STATE_BENCHMARK = 1
        internal const val STATE_BROWSER = 2
        internal const val STATE_CAMERA = 3
        internal const val STATE_DIALER = 4
        internal const val STATE_GAMING = 5
        internal const val STATE_NAVIGATION = 6
        internal const val STATE_STREAMING = 7
        internal const val STATE_VIDEO = 8

        // Number of profiles (STATE_DEFAULT..STATE_VIDEO)
        internal const val PROFILE_COUNT = 9

        private val THERMAL_STATE_MAP = mapOf(
            STATE_DEFAULT to "0",
            STATE_BENCHMARK to "10",
            STATE_BROWSER to "11",
            STATE_CAMERA to "12",
            STATE_DIALER to "8",
            STATE_GAMING to "9",
            STATE_NAVIGATION to "19",
            STATE_STREAMING to "14",
            STATE_VIDEO to "21"
        )

        private const val THERMAL_BENCHMARK = "thermal.benchmark="
        private const val THERMAL_BROWSER = "thermal.browser="
        private const val THERMAL_CAMERA = "thermal.camera="
        private const val THERMAL_DIALER = "thermal.dialer="
        private const val THERMAL_GAMING = "thermal.gaming="
        private const val THERMAL_NAVIGATION = "thermal.navigation="
        private const val THERMAL_STREAMING = "thermal.streaming="
        private const val THERMAL_VIDEO = "thermal.video="
        private const val THERMAL_DEFAULT = "thermal.default="

        private const val THERMAL_SCONFIG = "/sys/class/thermal/thermal_message/sconfig"

        private const val GMAPS_PACKAGE = "com.google.android.apps.maps"
        private const val GMEET_PACKAGE = "com.google.android.apps.tachyon"

        @JvmStatic
        fun startService(context: Context) {
            context.startServiceAsUser(
                Intent(context, ThermalService::class.java),
                UserHandle.CURRENT
            )
        }

        internal fun getProfileNameRes(state: Int): Int = when (state) {
            STATE_BENCHMARK -> R.string.thermal_benchmark
            STATE_BROWSER -> R.string.thermal_browser
            STATE_CAMERA -> R.string.thermal_camera
            STATE_DIALER -> R.string.thermal_dialer
            STATE_GAMING -> R.string.thermal_gaming
            STATE_NAVIGATION -> R.string.thermal_navigation
            STATE_STREAMING -> R.string.thermal_streaming
            STATE_VIDEO -> R.string.thermal_video
            else -> R.string.thermal_default
        }

        internal fun getProfileDescRes(state: Int): Int = when (state) {
            STATE_BENCHMARK -> R.string.thermal_benchmark_desc
            STATE_BROWSER -> R.string.thermal_browser_desc
            STATE_CAMERA -> R.string.thermal_camera_desc
            STATE_DIALER -> R.string.thermal_dialer_desc
            STATE_GAMING -> R.string.thermal_gaming_desc
            STATE_NAVIGATION -> R.string.thermal_navigation_desc
            STATE_STREAMING -> R.string.thermal_streaming_desc
            STATE_VIDEO -> R.string.thermal_video_desc
            else -> R.string.thermal_default_desc
        }
    }
}
