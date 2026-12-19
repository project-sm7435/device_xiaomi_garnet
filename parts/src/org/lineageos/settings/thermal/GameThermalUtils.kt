package org.lineageos.settings.thermal

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemProperties
import android.os.UserHandle
import android.provider.MediaStore
import android.telecom.DefaultDialerManager
import android.util.Log
import androidx.preference.PreferenceManager
import org.lineageos.settings.R
import java.util.concurrent.ConcurrentHashMap

object GameThermalUtils {

    private const val TAG = "GameThermalUtils"

    const val KEY_THERMAL_MODE = "game_thermal_mode"
    const val MODE_AUTO = "auto"
    const val MODE_NORMAL = "normal"
    const val MODE_PERFORMANCE = "performance"
    const val MODE_BROWSER = "browser"
    const val MODE_CAMERA = "camera"
    const val MODE_DIALER = "dialer"
    const val MODE_GAMING = "gaming"
    const val MODE_NAVIGATION = "navigation"
    const val MODE_STREAMING = "streaming"
    const val MODE_VIDEO = "video"

    const val PROFILE_DEFAULT = "0"
    const val PROFILE_PERFORMANCE = "1"
    const val PROFILE_BROWSER = "2"
    const val PROFILE_CAMERA = "3"
    const val PROFILE_DIALER = "4"
    const val PROFILE_GAMING = "5"
    const val PROFILE_NAVIGATION = "6"
    const val PROFILE_STREAMING = "7"
    const val PROFILE_VIDEO = "8"

    private const val PREF_APP_PROFILE_PREFIX = "app_profile_v2_"
    private const val KEY_GAMING_APPS = "game_thermal_packages"
    private const val KEY_EXCLUDED_APPS = "game_thermal_excluded"
    private const val PROP_THERMAL_GAMING = "sys.thermal.gaming"

    private const val GMAPS_PACKAGE = "com.google.android.apps.maps"
    private const val GMEET_PACKAGE = "com.google.android.apps.tachyon"

    private val BENCHMARK_PREFIXES = arrayOf(
        "com.primatelabs.geekbench",
        "com.antutu.",
        "com.futuremark.dmandroid",
        "com.futuremark.pcmark"
    )

    private val sDetectedCache = ConcurrentHashMap<String, String>()

    fun getMode(context: Context): String = MODE_AUTO

    fun setMode(context: Context, mode: String) {
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putString(KEY_THERMAL_MODE, mode)
            .commit()
    }

    fun normalizeProfile(profile: String?): String = when (profile) {
        PROFILE_PERFORMANCE,
        PROFILE_BROWSER,
        PROFILE_CAMERA,
        PROFILE_DIALER,
        PROFILE_GAMING,
        PROFILE_NAVIGATION,
        PROFILE_STREAMING,
        PROFILE_VIDEO -> profile
        else -> PROFILE_DEFAULT
    }

    fun getActiveProfile(): String =
        normalizeProfile(SystemProperties.get(PROP_THERMAL_GAMING, PROFILE_DEFAULT))

    fun setThermalProfile(profile: String?) {
        val target = normalizeProfile(profile)
        val current = SystemProperties.get(PROP_THERMAL_GAMING, PROFILE_DEFAULT)
        if (target != current) {
            Log.d(TAG, "Switching $PROP_THERMAL_GAMING -> $target")
            SystemProperties.set(PROP_THERMAL_GAMING, target)
        }
    }

    fun profileForMode(mode: String?): String = when (mode) {
        MODE_PERFORMANCE -> PROFILE_PERFORMANCE
        MODE_BROWSER -> PROFILE_BROWSER
        MODE_CAMERA -> PROFILE_CAMERA
        MODE_DIALER -> PROFILE_DIALER
        MODE_GAMING -> PROFILE_GAMING
        MODE_NAVIGATION -> PROFILE_NAVIGATION
        MODE_STREAMING -> PROFILE_STREAMING
        MODE_VIDEO -> PROFILE_VIDEO
        else -> PROFILE_DEFAULT
    }

    fun getProfileNameRes(profile: String?): Int = when (normalizeProfile(profile)) {
        PROFILE_PERFORMANCE -> R.string.thermal_benchmark
        PROFILE_BROWSER -> R.string.thermal_browser
        PROFILE_CAMERA -> R.string.thermal_camera
        PROFILE_DIALER -> R.string.thermal_dialer
        PROFILE_GAMING -> R.string.thermal_gaming
        PROFILE_NAVIGATION -> R.string.thermal_navigation
        PROFILE_STREAMING -> R.string.thermal_streaming
        PROFILE_VIDEO -> R.string.thermal_video
        else -> R.string.thermal_default
    }

    fun getProfileDescRes(profile: String?): Int = when (normalizeProfile(profile)) {
        PROFILE_PERFORMANCE -> R.string.thermal_benchmark_desc
        PROFILE_BROWSER -> R.string.thermal_browser_desc
        PROFILE_CAMERA -> R.string.thermal_camera_desc
        PROFILE_DIALER -> R.string.thermal_dialer_desc
        PROFILE_GAMING -> R.string.thermal_gaming_desc
        PROFILE_NAVIGATION -> R.string.thermal_navigation_desc
        PROFILE_STREAMING -> R.string.thermal_streaming_desc
        PROFILE_VIDEO -> R.string.thermal_video_desc
        else -> R.string.thermal_default_desc
    }

    fun getProfileRank(profile: String?): Int = when (normalizeProfile(profile)) {
        PROFILE_PERFORMANCE -> 0
        PROFILE_GAMING -> 1
        PROFILE_CAMERA -> 2
        PROFILE_STREAMING -> 3
        PROFILE_VIDEO -> 4
        PROFILE_NAVIGATION -> 5
        PROFILE_BROWSER -> 6
        PROFILE_DIALER -> 7
        else -> 8
    }

    private fun isBrowserApp(context: Context, packageName: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("http://"))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(packageName)
        val list = context.packageManager.queryIntentActivitiesAsUser(
            intent,
            PackageManager.MATCH_ALL or PackageManager.GET_RESOLVED_FILTER,
            UserHandle.myUserId()
        )
        for (info in list) {
            val filter = info.filter
            if (filter != null &&
                filter.hasAction(Intent.ACTION_VIEW) &&
                filter.hasCategory(Intent.CATEGORY_BROWSABLE) &&
                (filter.hasDataScheme("http") || filter.hasDataScheme("https")) &&
                filter.countDataAuthorities() == 0 &&
                filter.countDataPaths() == 0
            ) {
                return true
            }
        }
        return false
    }

    private fun isCameraApp(context: Context, packageName: String): Boolean {
        val cameraIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            .setPackage(packageName)
        val list = context.packageManager.queryIntentActivitiesAsUser(
            cameraIntent,
            PackageManager.MATCH_ALL,
            UserHandle.myUserId()
        )
        return list.any { it.activityInfo != null }
    }

    private fun isBenchmarkPackage(pkg: String): Boolean =
        BENCHMARK_PREFIXES.any { pkg.startsWith(it) }

    fun detectDefaultProfile(context: Context?, info: ApplicationInfo?, pkg: String?): String {
        if (pkg.isNullOrEmpty()) return PROFILE_DEFAULT

        if (isBenchmarkPackage(pkg)) {
            sDetectedCache[pkg] = PROFILE_PERFORMANCE
            return PROFILE_PERFORMANCE
        }

        when (pkg) {
            GMAPS_PACKAGE -> {
                sDetectedCache[pkg] = PROFILE_NAVIGATION
                return PROFILE_NAVIGATION
            }
            GMEET_PACKAGE -> {
                sDetectedCache[pkg] = PROFILE_STREAMING
                return PROFILE_STREAMING
            }
        }

        if (info == null) {
            sDetectedCache[pkg] = PROFILE_DEFAULT
            return PROFILE_DEFAULT
        }

        val detected = when (info.category) {
            ApplicationInfo.CATEGORY_GAME -> PROFILE_GAMING
            ApplicationInfo.CATEGORY_VIDEO -> PROFILE_VIDEO
            ApplicationInfo.CATEGORY_MAPS -> PROFILE_NAVIGATION
            else -> when {
                context != null && isBrowserApp(context, pkg) -> PROFILE_BROWSER
                context != null && pkg == DefaultDialerManager.getDefaultDialerApplication(context) -> PROFILE_DIALER
                context != null && isCameraApp(context, pkg) -> PROFILE_CAMERA
                else -> PROFILE_DEFAULT
            }
        }

        sDetectedCache[pkg] = detected
        return detected
    }

    fun detectDefaultProfile(context: Context, pkg: String?): String {
        if (pkg.isNullOrEmpty()) return PROFILE_DEFAULT
        sDetectedCache[pkg]?.let { return it }

        if (isBenchmarkPackage(pkg)) {
            sDetectedCache[pkg] = PROFILE_PERFORMANCE
            return PROFILE_PERFORMANCE
        }
        when (pkg) {
            GMAPS_PACKAGE -> {
                sDetectedCache[pkg] = PROFILE_NAVIGATION
                return PROFILE_NAVIGATION
            }
            GMEET_PACKAGE -> {
                sDetectedCache[pkg] = PROFILE_STREAMING
                return PROFILE_STREAMING
            }
        }
        val info = try {
            context.packageManager.getApplicationInfo(pkg, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            sDetectedCache[pkg] = PROFILE_DEFAULT
            return PROFILE_DEFAULT
        }
        return detectDefaultProfile(context, info, pkg)
    }

    fun getAppProfile(context: Context, packageName: String?): String {
        if (packageName.isNullOrEmpty()) return PROFILE_DEFAULT
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val explicitKey = PREF_APP_PROFILE_PREFIX + packageName
        if (prefs.contains(explicitKey)) {
            return normalizeProfile(prefs.getString(explicitKey, PROFILE_DEFAULT))
        }
        val legacyExcluded = prefs.getStringSet(KEY_EXCLUDED_APPS, emptySet()) ?: emptySet()
        if (legacyExcluded.contains(packageName)) {
            return PROFILE_DEFAULT
        }
        val legacyGaming = prefs.getStringSet(KEY_GAMING_APPS, emptySet()) ?: emptySet()
        if (legacyGaming.contains(packageName)) {
            return PROFILE_GAMING
        }
        return detectDefaultProfile(context, packageName)
    }

    fun setAppProfile(context: Context, packageName: String?, profile: String?) {
        if (packageName.isNullOrEmpty()) return
        val normalized = normalizeProfile(profile)
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putString(PREF_APP_PROFILE_PREFIX + packageName, normalized)
            .apply()
    }

    fun invalidateCache(packageName: String?) {
        if (!packageName.isNullOrEmpty()) {
            sDetectedCache.remove(packageName)
        }
    }

    fun onPackageRemoved(context: Context, packageName: String?) {
        if (packageName.isNullOrEmpty()) return
        sDetectedCache.remove(packageName)
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val editor = prefs.edit()
        var changed = false

        val explicitKey = PREF_APP_PROFILE_PREFIX + packageName
        if (prefs.contains(explicitKey)) {
            editor.remove(explicitKey)
            changed = true
        }
        val gaming = HashSet(prefs.getStringSet(KEY_GAMING_APPS, emptySet()) ?: emptySet())
        if (gaming.remove(packageName)) {
            editor.putStringSet(KEY_GAMING_APPS, gaming)
            changed = true
        }
        val excluded = HashSet(prefs.getStringSet(KEY_EXCLUDED_APPS, emptySet()) ?: emptySet())
        if (excluded.remove(packageName)) {
            editor.putStringSet(KEY_EXCLUDED_APPS, excluded)
            changed = true
        }
        if (changed) {
            editor.apply()
        }
    }

    fun applyForPackage(context: Context, foregroundPkg: String?, screenOn: Boolean) {
        val mode = getMode(context)
        when {
            !screenOn || MODE_NORMAL == mode -> setThermalProfile(PROFILE_DEFAULT)
            MODE_AUTO == mode -> setThermalProfile(getAppProfile(context, foregroundPkg))
            else -> setThermalProfile(profileForMode(mode))
        }
    }

    fun startService(context: Context) {
        context.startServiceAsUser(
            Intent(context, GameThermalService::class.java),
            UserHandle.CURRENT
        )
    }
}
