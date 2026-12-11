package org.lineageos.settings.touch;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.UserHandle;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.utils.FileUtils;

import java.util.HashSet;
import java.util.Set;

public final class TouchUtils {
    private static final String TAG = "TouchUtils";

    public static final String KEY_GAME_MODE = "touch_game_mode";
    public static final String KEY_AUTO_BOOST = "touch_auto_boost";
    public static final String KEY_PER_APP_BOOST = "touch_per_app_boost";
    public static final String KEY_BOOST_APPS = "touch_boost_apps";
    public static final String KEY_SUPER_RES = "touch_super_resolution";
    public static final String KEY_EDGE_MODE = "touch_edge_mode";
    public static final String KEY_POCKET_MODE = "touch_pocket_mode";

    public static final String NODE_BUMP_RATE = "/sys/class/touch/touch_dev/bump_sample_rate";
    public static final String NODE_GAME_MODE = "/proc/touchpanel/game_mode";
    public static final String NODE_SUPER_RES = "/proc/touchpanel/super_resolution";
    public static final String NODE_EDGE_MODE = "/proc/touchpanel/edge_mode";
    public static final String NODE_POCKET_MODE = "/proc/touchpanel/pocket_mode";

    private TouchUtils() {}

    public static boolean isGameModeSupported() {
        return FileUtils.fileExists(NODE_BUMP_RATE) || FileUtils.fileExists(NODE_GAME_MODE);
    }

    public static boolean isSuperResSupported() {
        return FileUtils.fileExists(NODE_SUPER_RES);
    }

    public static boolean isEdgeModeSupported() {
        return FileUtils.fileExists(NODE_EDGE_MODE);
    }

    public static boolean isPocketModeSupported() {
        return FileUtils.fileExists(NODE_POCKET_MODE);
    }

    public static void setGameMode(boolean enabled) {
        String val = enabled ? "1" : "0";
        if (FileUtils.fileExists(NODE_BUMP_RATE)) {
            FileUtils.writeLine(NODE_BUMP_RATE, val);
        } else if (FileUtils.fileExists(NODE_GAME_MODE)) {
            FileUtils.writeLine(NODE_GAME_MODE, val);
        }
    }

    public static void setSuperResolution(boolean enabled) {
        if (FileUtils.fileExists(NODE_SUPER_RES)) {
            FileUtils.writeLine(NODE_SUPER_RES, enabled ? "1" : "0");
        }
    }

    public static void setEdgeMode(String mode) {
        if (FileUtils.fileExists(NODE_EDGE_MODE)) {
            FileUtils.writeLine(NODE_EDGE_MODE, mode);
        }
    }

    public static void setPocketMode(boolean enabled) {
        if (FileUtils.fileExists(NODE_POCKET_MODE)) {
            FileUtils.writeLine(NODE_POCKET_MODE, enabled ? "1" : "0");
        }
    }

    public static boolean isGamePackage(Context context, String packageName) {
        if (packageName == null || packageName.isEmpty()) return false;
        try {
            ApplicationInfo info = context.getPackageManager().getApplicationInfo(packageName, 0);
            return info.category == ApplicationInfo.CATEGORY_GAME
                    || (info.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public static boolean shouldBoostForPackage(Context context, String packageName) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (prefs.getBoolean(KEY_GAME_MODE, false)) {
            return true;
        }
        if (!prefs.getBoolean(KEY_AUTO_BOOST, true)) {
            return false;
        }
        Set<String> selectedApps = prefs.getStringSet(KEY_BOOST_APPS, new HashSet<>());
        if (selectedApps.contains(packageName)) {
            return true;
        }
        return isGamePackage(context, packageName);
    }

    public static void startService(Context context) {
        if (isGameModeSupported()) {
            context.startServiceAsUser(new Intent(context, TouchMonitorService.class),
                    UserHandle.CURRENT);
        }
    }

    public static void restorePreferences(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        boolean gameMode = prefs.getBoolean(KEY_GAME_MODE, false);
        boolean superRes = prefs.getBoolean(KEY_SUPER_RES, true);
        String edgeMode = prefs.getString(KEY_EDGE_MODE, "0");
        boolean pocketMode = prefs.getBoolean(KEY_POCKET_MODE, false);

        Log.d(TAG, "Restoring touch prefs: game=" + gameMode + " superRes=" + superRes
                + " edge=" + edgeMode + " pocket=" + pocketMode);

        setGameMode(gameMode);
        setSuperResolution(superRes);
        setEdgeMode(edgeMode);
        setPocketMode(pocketMode);
        startService(context);
    }
}
