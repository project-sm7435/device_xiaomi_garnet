package org.lineageos.settings.touch

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.UserHandle
import android.util.Log
import androidx.preference.PreferenceManager
import org.lineageos.settings.utils.FileUtils

object TouchUtils {
    private const val TAG = "TouchUtils"

    const val KEY_GAME_MODE = "touch_game_mode"
    const val KEY_AUTO_BOOST = "touch_auto_boost"
    const val KEY_PER_APP_BOOST = "touch_per_app_boost"
    const val KEY_BOOST_APPS = "touch_boost_apps"
    const val KEY_SUPER_RES = "touch_super_resolution"
    const val KEY_EDGE_MODE = "touch_edge_mode"
    const val KEY_POCKET_MODE = "touch_pocket_mode"

    const val NODE_BUMP_RATE = "/sys/class/touch/touch_dev/bump_sample_rate"
    const val NODE_GAME_MODE = "/proc/touchpanel/game_mode"
    const val NODE_SUPER_RES = "/proc/touchpanel/super_resolution"
    const val NODE_EDGE_MODE = "/proc/touchpanel/edge_mode"
    const val NODE_POCKET_MODE = "/proc/touchpanel/pocket_mode"

    fun isGameModeSupported(): Boolean =
        FileUtils.fileExists(NODE_BUMP_RATE) || FileUtils.fileExists(NODE_GAME_MODE)

    fun isSuperResSupported(): Boolean = FileUtils.fileExists(NODE_SUPER_RES)

    fun isEdgeModeSupported(): Boolean = FileUtils.fileExists(NODE_EDGE_MODE)

    fun isPocketModeSupported(): Boolean = FileUtils.fileExists(NODE_POCKET_MODE)

    fun setGameMode(enabled: Boolean) {
        val value = if (enabled) "1" else "0"
        if (FileUtils.fileExists(NODE_BUMP_RATE)) {
            FileUtils.writeLine(NODE_BUMP_RATE, value)
        } else if (FileUtils.fileExists(NODE_GAME_MODE)) {
            FileUtils.writeLine(NODE_GAME_MODE, value)
        }
    }

    fun setSuperResolution(enabled: Boolean) {
        if (FileUtils.fileExists(NODE_SUPER_RES)) {
            FileUtils.writeLine(NODE_SUPER_RES, if (enabled) "1" else "0")
        }
    }

    fun setEdgeMode(mode: String) {
        if (FileUtils.fileExists(NODE_EDGE_MODE)) {
            FileUtils.writeLine(NODE_EDGE_MODE, mode)
        }
    }

    fun setPocketMode(enabled: Boolean) {
        if (FileUtils.fileExists(NODE_POCKET_MODE)) {
            FileUtils.writeLine(NODE_POCKET_MODE, if (enabled) "1" else "0")
        }
    }

    fun isGamePackage(context: Context, packageName: String?): Boolean {
        if (packageName.isNullOrEmpty()) return false
        return try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            info.category == ApplicationInfo.CATEGORY_GAME ||
                (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun isMasterGameModeEnabled(context: Context): Boolean {
        return PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean(KEY_GAME_MODE, false)
    }

    fun isSuperResEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean(KEY_SUPER_RES, false)

    fun getEdgeMode(context: Context): String =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getString(KEY_EDGE_MODE, "0") ?: "0"

    fun isTargetGameOrApp(context: Context, packageName: String?): Boolean {
        if (packageName.isNullOrEmpty()) return false
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val selectedApps = prefs.getStringSet(KEY_BOOST_APPS, emptySet()) ?: emptySet()
        if (selectedApps.contains(packageName)) {
            return true
        }
        return isGamePackage(context, packageName)
    }

    fun shouldBoostForPackage(context: Context, packageName: String?): Boolean {
        if (!isTargetGameOrApp(context, packageName)) return false
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return prefs.getBoolean(KEY_GAME_MODE, false) ||
            prefs.getBoolean(KEY_AUTO_BOOST, true)
    }

    fun startService(context: Context) {
        if (isGameModeSupported() || isSuperResSupported() || isEdgeModeSupported()) {
            context.startServiceAsUser(
                Intent(context, TouchMonitorService::class.java),
                UserHandle.CURRENT
            )
        }
    }

    fun restorePreferences(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val pocketMode = prefs.getBoolean(KEY_POCKET_MODE, false)

        Log.d(TAG, "Restoring touch prefs: pocket=$pocketMode (game features armed for games only)")

        // Always-On: Pocket mode only
        setPocketMode(pocketMode)

        // Game-Gated: Reset to OFF at boot; TouchMonitorService enables them in-game
        setGameMode(false)
        setSuperResolution(false)
        setEdgeMode("0")

        startService(context)
    }
}
