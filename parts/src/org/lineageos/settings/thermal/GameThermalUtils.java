package org.lineageos.settings.thermal;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.MediaStore;
import android.telecom.DefaultDialerManager;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.R;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class GameThermalUtils {

    private static final String TAG = "GameThermalUtils";

    public static final String KEY_THERMAL_MODE = "game_thermal_mode";
    public static final String MODE_AUTO = "auto";
    public static final String MODE_NORMAL = "normal";
    public static final String MODE_PERFORMANCE = "performance";
    public static final String MODE_BROWSER = "browser";
    public static final String MODE_CAMERA = "camera";
    public static final String MODE_DIALER = "dialer";
    public static final String MODE_GAMING = "gaming";
    public static final String MODE_NAVIGATION = "navigation";
    public static final String MODE_STREAMING = "streaming";
    public static final String MODE_VIDEO = "video";

    public static final String PROFILE_DEFAULT = "0";
    public static final String PROFILE_PERFORMANCE = "1";
    public static final String PROFILE_BROWSER = "2";
    public static final String PROFILE_CAMERA = "3";
    public static final String PROFILE_DIALER = "4";
    public static final String PROFILE_GAMING = "5";
    public static final String PROFILE_NAVIGATION = "6";
    public static final String PROFILE_STREAMING = "7";
    public static final String PROFILE_VIDEO = "8";

    private static final String PREF_APP_PROFILE_PREFIX = "app_profile_v2_";
    private static final String KEY_GAMING_APPS = "game_thermal_packages";
    private static final String KEY_EXCLUDED_APPS = "game_thermal_excluded";
    private static final String PROP_THERMAL_GAMING = "sys.thermal.gaming";

    private static final String GMAPS_PACKAGE = "com.google.android.apps.maps";
    private static final String GMEET_PACKAGE = "com.google.android.apps.tachyon";

    private static final String[] BENCHMARK_PREFIXES = {
            "com.primatelabs.geekbench",
            "com.antutu.",
            "com.futuremark.dmandroid",
            "com.futuremark.pcmark"
    };

    private static final Map<String, String> sDetectedCache = new ConcurrentHashMap<>();

    private GameThermalUtils() {}

    public static String getMode(Context context) {
        return MODE_AUTO;
    }

    public static void setMode(Context context, String mode) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putString(KEY_THERMAL_MODE, mode)
                .commit();
    }

    public static String normalizeProfile(String profile) {
        if (profile == null) {
            return PROFILE_DEFAULT;
        }
        switch (profile) {
            case PROFILE_PERFORMANCE:
            case PROFILE_BROWSER:
            case PROFILE_CAMERA:
            case PROFILE_DIALER:
            case PROFILE_GAMING:
            case PROFILE_NAVIGATION:
            case PROFILE_STREAMING:
            case PROFILE_VIDEO:
                return profile;
            default:
                return PROFILE_DEFAULT;
        }
    }

    public static String getActiveProfile() {
        return normalizeProfile(SystemProperties.get(PROP_THERMAL_GAMING, PROFILE_DEFAULT));
    }

    public static void setThermalProfile(String profile) {
        String target = normalizeProfile(profile);
        String current = SystemProperties.get(PROP_THERMAL_GAMING, PROFILE_DEFAULT);
        if (!target.equals(current)) {
            Log.d(TAG, "Switching " + PROP_THERMAL_GAMING + " -> " + target);
            SystemProperties.set(PROP_THERMAL_GAMING, target);
        }
    }

    public static String profileForMode(String mode) {
        if (mode == null) {
            return PROFILE_DEFAULT;
        }
        switch (mode) {
            case MODE_PERFORMANCE: return PROFILE_PERFORMANCE;
            case MODE_BROWSER:     return PROFILE_BROWSER;
            case MODE_CAMERA:      return PROFILE_CAMERA;
            case MODE_DIALER:      return PROFILE_DIALER;
            case MODE_GAMING:      return PROFILE_GAMING;
            case MODE_NAVIGATION:  return PROFILE_NAVIGATION;
            case MODE_STREAMING:   return PROFILE_STREAMING;
            case MODE_VIDEO:       return PROFILE_VIDEO;
            default:               return PROFILE_DEFAULT;
        }
    }

    public static int getProfileNameRes(String profile) {
        switch (normalizeProfile(profile)) {
            case PROFILE_PERFORMANCE: return R.string.thermal_benchmark;
            case PROFILE_BROWSER:     return R.string.thermal_browser;
            case PROFILE_CAMERA:      return R.string.thermal_camera;
            case PROFILE_DIALER:      return R.string.thermal_dialer;
            case PROFILE_GAMING:      return R.string.thermal_gaming;
            case PROFILE_NAVIGATION:  return R.string.thermal_navigation;
            case PROFILE_STREAMING:   return R.string.thermal_streaming;
            case PROFILE_VIDEO:       return R.string.thermal_video;
            default:                  return R.string.thermal_default;
        }
    }

    public static int getProfileDescRes(String profile) {
        switch (normalizeProfile(profile)) {
            case PROFILE_PERFORMANCE: return R.string.thermal_benchmark_desc;
            case PROFILE_BROWSER:     return R.string.thermal_browser_desc;
            case PROFILE_CAMERA:      return R.string.thermal_camera_desc;
            case PROFILE_DIALER:      return R.string.thermal_dialer_desc;
            case PROFILE_GAMING:      return R.string.thermal_gaming_desc;
            case PROFILE_NAVIGATION:  return R.string.thermal_navigation_desc;
            case PROFILE_STREAMING:   return R.string.thermal_streaming_desc;
            case PROFILE_VIDEO:       return R.string.thermal_video_desc;
            default:                  return R.string.thermal_default_desc;
        }
    }


    public static int getProfileRank(String profile) {
        switch (normalizeProfile(profile)) {
            case PROFILE_PERFORMANCE: return 0;
            case PROFILE_GAMING:      return 1;
            case PROFILE_CAMERA:      return 2;
            case PROFILE_STREAMING:   return 3;
            case PROFILE_VIDEO:       return 4;
            case PROFILE_NAVIGATION:  return 5;
            case PROFILE_BROWSER:     return 6;
            case PROFILE_DIALER:      return 7;
            default:                  return 8;
        }
    }

    private static boolean isBrowserApp(Context context, String packageName) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("http://"))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(packageName);
        List<ResolveInfo> list = context.getPackageManager().queryIntentActivitiesAsUser(
                intent,
                PackageManager.MATCH_ALL | PackageManager.GET_RESOLVED_FILTER,
                UserHandle.myUserId());
        for (ResolveInfo info : list) {
            if (info.filter != null
                    && info.filter.hasAction(Intent.ACTION_VIEW)
                    && info.filter.hasCategory(Intent.CATEGORY_BROWSABLE)
                    && (info.filter.hasDataScheme("http") || info.filter.hasDataScheme("https"))
                    && info.filter.countDataAuthorities() == 0
                    && info.filter.countDataPaths() == 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCameraApp(Context context, String packageName) {
        Intent cameraIntent = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                .setPackage(packageName);
        List<ResolveInfo> list = context.getPackageManager().queryIntentActivitiesAsUser(
                cameraIntent, PackageManager.MATCH_ALL, UserHandle.myUserId());
        for (ResolveInfo info : list) {
            if (info.activityInfo != null) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBenchmarkPackage(String pkg) {
        for (String prefix : BENCHMARK_PREFIXES) {
            if (pkg.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    public static String detectDefaultProfile(Context context, ApplicationInfo info, String pkg) {
        if (pkg == null || pkg.isEmpty()) {
            return PROFILE_DEFAULT;
        }

        if (isBenchmarkPackage(pkg)) {
            sDetectedCache.put(pkg, PROFILE_PERFORMANCE);
            return PROFILE_PERFORMANCE;
        }

        String detected = PROFILE_DEFAULT;

        switch (pkg) {
            case GMAPS_PACKAGE:
                detected = PROFILE_NAVIGATION;
                sDetectedCache.put(pkg, detected);
                return detected;
            case GMEET_PACKAGE:
                detected = PROFILE_STREAMING;
                sDetectedCache.put(pkg, detected);
                return detected;
        }

        if (info == null) {
            sDetectedCache.put(pkg, PROFILE_DEFAULT);
            return PROFILE_DEFAULT;
        }

        switch (info.category) {
            case ApplicationInfo.CATEGORY_GAME:
                detected = PROFILE_GAMING;
                break;
            case ApplicationInfo.CATEGORY_VIDEO:
                detected = PROFILE_VIDEO;
                break;
            case ApplicationInfo.CATEGORY_MAPS:
                detected = PROFILE_NAVIGATION;
                break;
            default:
                if (context != null && isBrowserApp(context, pkg)) {
                    detected = PROFILE_BROWSER;
                } else if (context != null && pkg.equals(
                        DefaultDialerManager.getDefaultDialerApplication(context))) {
                    detected = PROFILE_DIALER;
                } else if (context != null && isCameraApp(context, pkg)) {
                    detected = PROFILE_CAMERA;
                } else {
                    detected = PROFILE_DEFAULT;
                }
                break;
        }

        sDetectedCache.put(pkg, detected);
        return detected;
    }

    public static String detectDefaultProfile(Context context, String pkg) {
        if (pkg == null || pkg.isEmpty()) {
            return PROFILE_DEFAULT;
        }
        String cached = sDetectedCache.get(pkg);
        if (cached != null) {
            return cached;
        }
        if (isBenchmarkPackage(pkg)) {
            sDetectedCache.put(pkg, PROFILE_PERFORMANCE);
            return PROFILE_PERFORMANCE;
        }
        switch (pkg) {
            case GMAPS_PACKAGE:
                sDetectedCache.put(pkg, PROFILE_NAVIGATION);
                return PROFILE_NAVIGATION;
            case GMEET_PACKAGE:
                sDetectedCache.put(pkg, PROFILE_STREAMING);
                return PROFILE_STREAMING;
        }
        ApplicationInfo info = null;
        try {
            info = context.getPackageManager().getApplicationInfo(pkg, 0);
        } catch (PackageManager.NameNotFoundException ignored) {
            sDetectedCache.put(pkg, PROFILE_DEFAULT);
            return PROFILE_DEFAULT;
        }
        return detectDefaultProfile(context, info, pkg);
    }

    public static String getAppProfile(Context context, String packageName) {
        if (packageName == null || packageName.isEmpty()) {
            return PROFILE_DEFAULT;
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        String explicitKey = PREF_APP_PROFILE_PREFIX + packageName;
        if (prefs.contains(explicitKey)) {
            return normalizeProfile(prefs.getString(explicitKey, PROFILE_DEFAULT));
        }
        Set<String> legacyExcluded = prefs.getStringSet(KEY_EXCLUDED_APPS, Collections.emptySet());
        if (legacyExcluded.contains(packageName)) {
            return PROFILE_DEFAULT;
        }
        Set<String> legacyGaming = prefs.getStringSet(KEY_GAMING_APPS, Collections.emptySet());
        if (legacyGaming.contains(packageName)) {
            return PROFILE_GAMING;
        }
        return detectDefaultProfile(context, packageName);
    }

    public static void setAppProfile(Context context, String packageName, String profile) {
        if (packageName == null || packageName.isEmpty()) {
            return;
        }
        String normalized = normalizeProfile(profile);
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putString(PREF_APP_PROFILE_PREFIX + packageName, normalized)
                .apply();
    }

    public static void invalidateCache(String packageName) {
        if (packageName != null && !packageName.isEmpty()) {
            sDetectedCache.remove(packageName);
        }
    }

    public static void onPackageRemoved(Context context, String packageName) {
        if (packageName == null || packageName.isEmpty()) {
            return;
        }
        sDetectedCache.remove(packageName);
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor editor = prefs.edit();
        boolean changed = false;

        String explicitKey = PREF_APP_PROFILE_PREFIX + packageName;
        if (prefs.contains(explicitKey)) {
            editor.remove(explicitKey);
            changed = true;
        }
        Set<String> gaming = new HashSet<>(prefs.getStringSet(KEY_GAMING_APPS, Collections.emptySet()));
        if (gaming.remove(packageName)) {
            editor.putStringSet(KEY_GAMING_APPS, gaming);
            changed = true;
        }
        Set<String> excluded = new HashSet<>(prefs.getStringSet(KEY_EXCLUDED_APPS, Collections.emptySet()));
        if (excluded.remove(packageName)) {
            editor.putStringSet(KEY_EXCLUDED_APPS, excluded);
            changed = true;
        }
        if (changed) {
            editor.apply();
        }
    }

    public static void applyForPackage(Context context, String foregroundPkg, boolean screenOn) {
        String mode = getMode(context);
        if (!screenOn || MODE_NORMAL.equals(mode)) {
            setThermalProfile(PROFILE_DEFAULT);
        } else if (MODE_AUTO.equals(mode)) {
            setThermalProfile(getAppProfile(context, foregroundPkg));
        } else {
            setThermalProfile(profileForMode(mode));
        }
    }

    public static void startService(Context context) {
        context.startServiceAsUser(
                new Intent(context, GameThermalService.class), UserHandle.CURRENT);
    }
}
