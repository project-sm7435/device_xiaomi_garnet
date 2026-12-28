package org.lineageos.settings.resolution

import android.app.ActivityManager
import android.app.compat.PackageOverride
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.RemoteException
import android.os.ServiceManager
import android.os.UserHandle
import android.provider.Settings
import android.util.ArrayMap
import android.util.Log
import android.view.Display
import android.view.WindowManagerGlobal
import com.android.internal.compat.CompatibilityOverrideConfig
import com.android.internal.compat.IPlatformCompat
import org.lineageos.settings.R
import org.lineageos.settings.thermal.ThermalUtils
import kotlin.math.roundToInt

object SmartResolutionUtils {

    private const val TAG = "SmartResolutionUtils"
    private const val PREFS_NAME = "smart_resolution_prefs"
    private const val KEY_PREFIX = "scale_"
    private const val KEY_GLOBAL_MODE = "global_resolution_mode"

    private const val NATIVE_WIDTH = 1220
    private const val NATIVE_HEIGHT = 2712

    const val GLOBAL_NATIVE = "native"
    const val GLOBAL_FHD = "fhd"
    const val GLOBAL_HD = "hd"

    val ALL_GLOBAL_MODES = arrayOf(
        GLOBAL_NATIVE, GLOBAL_FHD, GLOBAL_HD
    )

    const val SCALE_NATIVE = "100"
    const val SCALE_90 = "90"
    const val SCALE_80 = "80"
    const val SCALE_70 = "70"
    const val SCALE_60 = "60"
    const val SCALE_50 = "50"

    val ALL_SCALES = arrayOf(
        SCALE_NATIVE, SCALE_90, SCALE_80, SCALE_70, SCALE_60, SCALE_50
    )

    // AOSP PlatformCompat downscale change IDs
    private const val CHANGE_DOWNSCALED = 168419799L
    private const val CHANGE_DOWNSCALE_90 = 182811243L
    private const val CHANGE_DOWNSCALE_80 = 176926753L
    private const val CHANGE_DOWNSCALE_70 = 176926829L
    private const val CHANGE_DOWNSCALE_60 = 176926771L
    private const val CHANGE_DOWNSCALE_50 = 176926741L

    private val ALL_SCALE_IDS = longArrayOf(
        CHANGE_DOWNSCALE_90,
        CHANGE_DOWNSCALE_80,
        CHANGE_DOWNSCALE_70,
        CHANGE_DOWNSCALE_60,
        CHANGE_DOWNSCALE_50
    )

    @Suppress("DEPRECATION")
    fun isGame(context: Context, info: ApplicationInfo?, pkg: String): Boolean {
        if (info != null && (info.category == ApplicationInfo.CATEGORY_GAME ||
                    (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0)) {
            return true
        }
        return ThermalUtils(context).getStateForPackage(pkg) == ThermalUtils.STATE_GAMING
    }

    fun getGlobalResolution(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_GLOBAL_MODE, GLOBAL_NATIVE) ?: GLOBAL_NATIVE
    }

    fun isGlobalOverrideActive(context: Context): Boolean {
        return getGlobalResolution(context) != GLOBAL_NATIVE
    }

    fun setGlobalResolution(context: Context, mode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previousMode = prefs.getString(KEY_GLOBAL_MODE, GLOBAL_NATIVE) ?: GLOBAL_NATIVE
        if (previousMode == mode) return

        val wm = WindowManagerGlobal.getWindowManagerService()
        if (wm == null) {
            Log.e(TAG, "IWindowManager service unavailable")
            return
        }

        val savedApps = getAllConfiguredApps(context)

        try {
            if (mode == GLOBAL_NATIVE) {
                wm.clearForcedDisplaySize(Display.DEFAULT_DISPLAY)
                wm.clearForcedDisplayDensityForUser(Display.DEFAULT_DISPLAY, UserHandle.USER_CURRENT)

                for ((pkg, scale) in savedApps) {
                    applyCompatScale(context, pkg, scale)
                }
            } else {
                if (previousMode == GLOBAL_NATIVE) {
                    for (pkg in savedApps.keys) {
                        applyCompatScale(context, pkg, SCALE_NATIVE)
                    }
                }

                val (targetW, targetH) = when (mode) {
                    GLOBAL_FHD -> 1080 to 2400
                    GLOBAL_HD -> 720 to 1600
                    else -> NATIVE_WIDTH to NATIVE_HEIGHT
                }
                val baseDensity = wm.getInitialDisplayDensity(Display.DEFAULT_DISPLAY)
                val targetDensity = (baseDensity * (targetW.toFloat() / NATIVE_WIDTH.toFloat())).roundToInt()

                wm.setForcedDisplaySize(Display.DEFAULT_DISPLAY, targetW, targetH)
                wm.setForcedDisplayDensityForUser(Display.DEFAULT_DISPLAY, targetDensity, UserHandle.USER_CURRENT)
            }

            prefs.edit().putString(KEY_GLOBAL_MODE, mode).apply()
            refreshDefaultIme(context)
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to apply global resolution mode $mode", e)
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission denied applying global resolution mode $mode", e)
        }
    }

    fun getGlobalTitleRes(mode: String): Int = when (mode) {
        GLOBAL_FHD -> R.string.smart_resolution_global_fhd_title
        GLOBAL_HD -> R.string.smart_resolution_global_hd_title
        else -> R.string.smart_resolution_global_native_title
    }

    fun getGlobalDescRes(mode: String): Int = when (mode) {
        GLOBAL_FHD -> R.string.smart_resolution_global_fhd_desc
        GLOBAL_HD -> R.string.smart_resolution_global_hd_desc
        else -> R.string.smart_resolution_global_native_desc
    }

    fun getAllConfiguredApps(context: Context): Map<String, String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val result = mutableMapOf<String, String>()
        for ((key, value) in prefs.all) {
            if (key.startsWith(KEY_PREFIX) && value is String && value != SCALE_NATIVE) {
                result[key.removePrefix(KEY_PREFIX)] = value
            }
        }
        return result
    }

    fun getAppScale(context: Context, packageName: String): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_PREFIX + packageName, SCALE_NATIVE) ?: SCALE_NATIVE
    }

    fun setAppScale(context: Context, packageName: String, scale: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (SCALE_NATIVE == scale) {
            prefs.edit().remove(KEY_PREFIX + packageName).apply()
        } else {
            prefs.edit().putString(KEY_PREFIX + packageName, scale).apply()
        }
        if (!isGlobalOverrideActive(context)) {
            applyCompatScale(context, packageName, scale)
        }
    }

    private fun applyCompatScale(context: Context, packageName: String, scale: String) {
        val compat = IPlatformCompat.Stub.asInterface(
            ServiceManager.getService(Context.PLATFORM_COMPAT_SERVICE)
        )
        if (compat == null) {
            Log.e(TAG, "IPlatformCompat service unavailable")
            return
        }

        val targetId = getChangeIdForScale(scale)
        val enable = PackageOverride.Builder().setEnabled(true).build()
        val disable = PackageOverride.Builder().setEnabled(false).build()

        val overrides: MutableMap<Long, PackageOverride> = ArrayMap()
        overrides[CHANGE_DOWNSCALED] = if (targetId != 0L) enable else disable
        for (id in ALL_SCALE_IDS) {
            overrides[id] = if (id == targetId) enable else disable
        }

        try {
            compat.putOverridesOnReleaseBuilds(CompatibilityOverrideConfig(overrides), packageName)
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to apply resolution scale $scale for $packageName", e)
            return
        } catch (e: SecurityException) {
            Log.e(TAG, "Failed to apply resolution scale $scale for $packageName", e)
            return
        }

        try {
            val am = context.getSystemService(ActivityManager::class.java)
            am?.forceStopPackage(packageName)
            refreshDefaultIme(context, packageName)
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not force-stop $packageName", e)
        }
    }

    private fun getChangeIdForScale(scale: String): Long = when (scale) {
        SCALE_90 -> CHANGE_DOWNSCALE_90
        SCALE_80 -> CHANGE_DOWNSCALE_80
        SCALE_70 -> CHANGE_DOWNSCALE_70
        SCALE_60 -> CHANGE_DOWNSCALE_60
        SCALE_50 -> CHANGE_DOWNSCALE_50
        else -> 0L
    }

    fun getScaleTitleRes(scale: String): Int = when (scale) {
        SCALE_90 -> R.string.smart_resolution_scale_90_title
        SCALE_80 -> R.string.smart_resolution_scale_80_title
        SCALE_70 -> R.string.smart_resolution_scale_70_title
        SCALE_60 -> R.string.smart_resolution_scale_60_title
        SCALE_50 -> R.string.smart_resolution_scale_50_title
        else -> R.string.smart_resolution_scale_100_title
    }

    fun getScaleDescRes(scale: String): Int = when (scale) {
        SCALE_90 -> R.string.smart_resolution_scale_90_desc
        SCALE_80 -> R.string.smart_resolution_scale_80_desc
        SCALE_70 -> R.string.smart_resolution_scale_70_desc
        SCALE_60 -> R.string.smart_resolution_scale_60_desc
        SCALE_50 -> R.string.smart_resolution_scale_50_desc
        else -> R.string.smart_resolution_scale_100_desc
    }

    fun refreshDefaultIme(context: Context, excludePackage: String? = null) {
        try {
            val defaultIme = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            )?.substringBefore("/")
            if (!defaultIme.isNullOrEmpty() && defaultIme != excludePackage) {
                val am = context.getSystemService(ActivityManager::class.java)
                am?.forceStopPackage(defaultIme)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not force-stop default IME", e)
        }
    }
}
